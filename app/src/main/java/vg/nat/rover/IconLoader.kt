package vg.nat.rover

import android.content.pm.LauncherActivityInfo
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Rect
import android.graphics.Canvas
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.Paint
import android.graphics.drawable.AdaptiveIconDrawable
import android.graphics.drawable.Drawable
import android.util.LruCache

internal fun renderIcon(drawable: Drawable, mode: String, fallback: String, tint: Int, size: Int): Bitmap {
    val icon = drawable.constantState?.newDrawable()?.mutate() ?: drawable.mutate()
    val monochrome = (icon as? AdaptiveIconDrawable)?.monochrome
    val actualMode = if (mode == "monochrome" && monochrome == null) fallback else mode
    val selected = if (actualMode == "monochrome") monochrome!!.mutate().apply { setTint(tint) } else icon
    val bitmap = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(bitmap)
    if (actualMode == "grayscale") {
        val paint = Paint().apply { colorFilter = ColorMatrixColorFilter(ColorMatrix().apply { setSaturation(0f) }) }
        canvas.saveLayer(0f, 0f, size.toFloat(), size.toFloat(), paint)
    }
    selected.setBounds(0, 0, size, size)
    selected.draw(canvas)
    if (actualMode == "grayscale") canvas.restore()
    return bitmap
}

internal class IconLoader(private val assets: AssetStore) {
    private val cache = object : LruCache<String, Bitmap>(16 * 1024 * 1024) {
        override fun sizeOf(key: String, value: Bitmap): Int = value.byteCount
    }

    fun load(app: LauncherActivityInfo, mode: String, fallback: String, tint: Int, size: Int, customImage: String? = null): Bitmap? {
        if (mode == "none") return null
        val file = customImage?.let(assets::resolve)
        val assetVersion = if (file?.isFile == true) file.lastModified() else 0L
        val key = "${app.key()}:$mode:$fallback:$tint:$size:$customImage:$assetVersion"
        return cache[key] ?: run {
            val custom = if (mode == "custom" && file?.isFile == true) {
                val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                BitmapFactory.decodeFile(file.path, bounds)
                var sample = 1
                while (bounds.outWidth / (sample * 2) >= size && bounds.outHeight / (sample * 2) >= size) sample *= 2
                BitmapFactory.decodeFile(file.path, BitmapFactory.Options().apply { inSampleSize = sample })
            } else null
            val rendered = if (custom == null) {
                renderIcon(app.getIcon(0), if (mode == "custom") fallback else mode, fallback, tint, size)
            } else {
                val bitmap = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
                val scale = minOf(size.toFloat() / custom.width, size.toFloat() / custom.height)
                val width = (custom.width * scale).toInt().coerceAtLeast(1)
                val height = (custom.height * scale).toInt().coerceAtLeast(1)
                val left = (size - width) / 2
                val top = (size - height) / 2
                Canvas(bitmap).drawBitmap(custom, null, Rect(left, top, left + width, top + height), Paint(Paint.FILTER_BITMAP_FLAG))
                custom.recycle()
                bitmap
            }
            cache.put(key, rendered)
            rendered
        }
    }

    fun clear() = cache.evictAll()
}
