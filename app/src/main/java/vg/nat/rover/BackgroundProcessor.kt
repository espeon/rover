package vg.nat.rover

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.Paint
import android.graphics.RectF
import android.util.LruCache
import java.io.File
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import java.security.MessageDigest
import kotlin.math.roundToInt

internal data class BackgroundOptions(
    val image: String? = null,
    val fit: String = "fill",
    val boostEnabled: Boolean = true,
    val saturation: Float = 1.4f,
    val contrast: Float = 1.2f,
    val posterizeLevels: Int = 0,
    val scrimColor: String = "#FFFFFF",
    val scrimOpacity: Float = 0f
)

internal class BackgroundProcessor(private val assets: AssetStore, private val cache: File) {
    private val memory = object : LruCache<String, Bitmap>(32 * 1024 * 1024) {
        override fun sizeOf(key: String, value: Bitmap): Int = value.byteCount
    }

    private fun fingerprint(options: BackgroundOptions, width: Int, height: Int, background: Int): String? {
        val source = options.image?.let(assets::resolve)?.takeIf { it.isFile } ?: return null
        val description = "${source.path}:${source.length()}:${source.lastModified()}:$options:$width:$height:$background"
        return MessageDigest.getInstance("SHA-256").digest(description.toByteArray()).joinToString("") { "%02x".format(it) }
    }

    fun cached(options: BackgroundOptions, width: Int, height: Int, background: Int): Bitmap? =
        fingerprint(options, width, height, background)?.let { memory[it] }

    @Synchronized
    fun load(options: BackgroundOptions, width: Int, height: Int, background: Int): Bitmap? {
        val key = fingerprint(options, width, height, background) ?: return null
        memory[key]?.let { return it }
        val path = render(options, width, height, background) ?: return null
        return BitmapFactory.decodeFile(path.path)?.also { memory.put(key, it) }
    }

    @Synchronized
    fun render(options: BackgroundOptions, width: Int, height: Int, background: Int): File? {
        val source = options.image?.let(assets::resolve)?.takeIf { it.isFile } ?: return null
        if (width <= 0 || height <= 0) return null
        val key = fingerprint(options, width, height, background) ?: return null
        val destination = File(cache, "$key.png")
        if (destination.isFile) {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeFile(destination.path, bounds)
            if (bounds.outWidth == width && bounds.outHeight == height) return destination
            destination.delete()
        }
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(source.path, bounds)
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null
        var sample = 1
        while (bounds.outWidth / (sample * 2) >= width && bounds.outHeight / (sample * 2) >= height) sample *= 2
        val decoded = BitmapFactory.decodeFile(source.path, BitmapFactory.Options().apply { inSampleSize = sample }) ?: return null
        val result = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        try {
            val canvas = Canvas(result)
            canvas.drawColor(background)
            val xScale = width.toFloat() / decoded.width
            val yScale = height.toFloat() / decoded.height
            val scale = when (options.fit) { "fit" -> minOf(xScale, yScale); "center" -> 1f; else -> maxOf(xScale, yScale) }
            val w = decoded.width * scale
            val h = decoded.height * scale
            val dest = RectF((width - w) / 2f, (height - h) / 2f, (width + w) / 2f, (height + h) / 2f)
            val paint = Paint(Paint.FILTER_BITMAP_FLAG)
            if (options.boostEnabled) {
                val saturation = ColorMatrix().apply { setSaturation(options.saturation) }
                val offset = (1f - options.contrast) * 128f
                val contrast = ColorMatrix(floatArrayOf(
                    options.contrast, 0f, 0f, 0f, offset,
                    0f, options.contrast, 0f, 0f, offset,
                    0f, 0f, options.contrast, 0f, offset,
                    0f, 0f, 0f, 1f, 0f
                ))
                saturation.postConcat(contrast)
                paint.colorFilter = ColorMatrixColorFilter(saturation)
            }
            canvas.drawBitmap(decoded, null, dest, paint)
            if (options.boostEnabled && options.posterizeLevels >= 2) {
                val pixels = IntArray(width * height)
                result.getPixels(pixels, 0, width, 0, 0, width, height)
                val steps = options.posterizeLevels - 1
                fun quantize(channel: Int): Int = ((channel / 255f * steps).roundToInt() * 255f / steps).roundToInt()
                pixels.indices.forEach { index ->
                    val pixel = pixels[index]
                    pixels[index] = Color.argb(Color.alpha(pixel), quantize(Color.red(pixel)), quantize(Color.green(pixel)), quantize(Color.blue(pixel)))
                }
                result.setPixels(pixels, 0, width, 0, 0, width, height)
            }
            if (!cache.isDirectory && !cache.mkdirs()) throw java.io.IOException("Unable to create background cache")
            val temp = File(cache, "$key.tmp")
            temp.outputStream().use { stream ->
                if (!result.compress(Bitmap.CompressFormat.PNG, 100, stream)) throw java.io.IOException("Unable to cache background")
                stream.fd.sync()
            }
            Files.move(temp.toPath(), destination.toPath(), StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE)
            return destination
        } finally {
            decoded.recycle()
            result.recycle()
        }
    }
}
