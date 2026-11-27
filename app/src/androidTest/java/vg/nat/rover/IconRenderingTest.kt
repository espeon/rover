package vg.nat.rover

import android.graphics.Color
import android.graphics.Bitmap
import androidx.test.platform.app.InstrumentationRegistry
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import android.content.pm.LauncherApps
import android.os.Process
import org.junit.Assume.assumeTrue
import android.graphics.drawable.AdaptiveIconDrawable
import android.graphics.drawable.ColorDrawable
import org.junit.Assert.assertEquals
import org.junit.Test

class IconRenderingTest {
    @Test fun installedMonochromeLayersRenderWithTheRequestedTint() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val apps = context.getSystemService(LauncherApps::class.java).getActivityList(null, Process.myUserHandle())
        var monochromeCount = 0
        apps.forEach { app ->
            val icon = app.getIcon(0)
            if ((icon as? AdaptiveIconDrawable)?.monochrome != null) {
                monochromeCount++
                val bitmap = renderIcon(icon, "monochrome", "grayscale", Color.BLUE, 32)
                val pixels = IntArray(bitmap.width * bitmap.height)
                bitmap.getPixels(pixels, 0, bitmap.width, 0, 0, bitmap.width, bitmap.height)
                org.junit.Assert.assertTrue("Monochrome icon should contain tinted pixels", pixels.any { Color.alpha(it) > 0 && Color.blue(it) > Color.red(it) })
            }
        }
        android.util.Log.i("RoverIconInventory", "$monochromeCount of ${apps.size} launcher activities provide monochrome icons")
    }

    @Test fun customIconUsesImportedImageAndFallsBackWhenMissing() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val app = context.getSystemService(LauncherApps::class.java).getActivityList(null, Process.myUserHandle()).firstOrNull()
        assumeTrue("This device needs a launchable app", app != null)
        val root = File(context.cacheDir, "icons-${System.nanoTime()}")
        try {
            val store = AssetStore(root)
            val source = Bitmap.createBitmap(20, 20, Bitmap.Config.ARGB_8888).apply { eraseColor(Color.MAGENTA) }
            val bytes = ByteArrayOutputStream().apply { source.compress(Bitmap.CompressFormat.PNG, 100, this) }.toByteArray()
            val path = store.import(ByteArrayInputStream(bytes), "images", "png")
            val loader = IconLoader(store)
            assertEquals(Color.MAGENTA, loader.load(app!!, "custom", "grayscale", Color.BLUE, 40, path)!!.getPixel(20, 20))
            store.resolve(path)!!.delete()
            val fallback = loader.load(app, "custom", "grayscale", Color.BLUE, 40, path)
            org.junit.Assert.assertNotNull(fallback)
        } finally { root.deleteRecursively() }
    }

    @Test fun originalRetainsTheDrawableColor() {
        val bitmap = renderIcon(ColorDrawable(Color.RED), "original", "grayscale", Color.BLUE, 40)
        assertEquals(Color.RED, bitmap.getPixel(20, 20))
    }

    @Test fun grayscaleDesaturatesTheDrawable() {
        val bitmap = renderIcon(ColorDrawable(Color.RED), "grayscale", "original", Color.BLUE, 40)
        val pixel = bitmap.getPixel(20, 20)
        assertEquals(Color.red(pixel), Color.green(pixel))
        assertEquals(Color.green(pixel), Color.blue(pixel))
    }

    @Test fun monochromeUsesAndTintsTheAdaptiveIconLayer() {
        val icon = AdaptiveIconDrawable(ColorDrawable(Color.RED), ColorDrawable(Color.RED), ColorDrawable(Color.BLACK))
        val bitmap = renderIcon(icon, "monochrome", "grayscale", Color.BLUE, 40)
        assertEquals(Color.BLUE, bitmap.getPixel(20, 20))
    }

    @Test fun monochromeFallsBackWhenNoLayerExists() {
        val bitmap = renderIcon(ColorDrawable(Color.RED), "monochrome", "grayscale", Color.BLUE, 40)
        val pixel = bitmap.getPixel(20, 20)
        assertEquals(Color.red(pixel), Color.green(pixel))
        assertEquals(Color.green(pixel), Color.blue(pixel))
    }
}
