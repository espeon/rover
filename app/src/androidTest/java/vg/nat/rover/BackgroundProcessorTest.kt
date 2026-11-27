package vg.nat.rover

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color
import androidx.test.platform.app.InstrumentationRegistry
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Test

class BackgroundProcessorTest {
    @Test fun fitAndFillAreRenderedOnceAndCachedByTheirSettings() {
        val root = File(InstrumentationRegistry.getInstrumentation().targetContext.cacheDir, "background-test-${System.nanoTime()}")
        try {
            val store = AssetStore(File(root, "assets"))
            val source = Bitmap.createBitmap(10, 10, Bitmap.Config.ARGB_8888).apply { eraseColor(Color.RED) }
            val bytes = java.io.ByteArrayOutputStream().apply { source.compress(Bitmap.CompressFormat.PNG, 100, this) }.toByteArray()
            val path = store.importImage(bytes.inputStream(), "png")
            val processor = BackgroundProcessor(store, File(root, "cache"))
            val fit = BackgroundOptions(image = path, fit = "fit", boostEnabled = false)
            val fitFile = processor.render(fit, 20, 10, Color.WHITE)!!
            assertEquals(fitFile, processor.render(fit, 20, 10, Color.WHITE))
            val firstLoad = processor.load(fit, 20, 10, Color.WHITE)
            org.junit.Assert.assertSame(firstLoad, processor.cached(fit, 20, 10, Color.WHITE))
            val fitImage = BitmapFactory.decodeFile(fitFile.path)
            assertEquals(Color.WHITE, fitImage.getPixel(0, 5))
            assertEquals(Color.RED, fitImage.getPixel(10, 5))
            val fillFile = processor.render(fit.copy(fit = "fill"), 20, 10, Color.WHITE)!!
            assertNotEquals(fitFile, fillFile)
            assertEquals(Color.RED, BitmapFactory.decodeFile(fillFile.path).getPixel(0, 5))
        } finally { root.deleteRecursively() }
    }

    @Test fun posterizationReducesTheNumberOfLevels() {
        val root = File(InstrumentationRegistry.getInstrumentation().targetContext.cacheDir, "background-test-${System.nanoTime()}")
        try {
            val store = AssetStore(File(root, "assets"))
            val source = Bitmap.createBitmap(2, 1, Bitmap.Config.ARGB_8888)
            source.setPixel(0, 0, Color.rgb(100, 100, 100))
            source.setPixel(1, 0, Color.rgb(200, 200, 200))
            val bytes = java.io.ByteArrayOutputStream().apply { source.compress(Bitmap.CompressFormat.PNG, 100, this) }.toByteArray()
            val path = store.importImage(bytes.inputStream(), "png")
            val processor = BackgroundProcessor(store, File(root, "cache"))
            val file = processor.render(BackgroundOptions(image = path, saturation = 1f, contrast = 1f, posterizeLevels = 2), 2, 1, Color.WHITE)!!
            val image = BitmapFactory.decodeFile(file.path)
            assertEquals(Color.BLACK, image.getPixel(0, 0))
            assertEquals(Color.WHITE, image.getPixel(1, 0))
        } finally { root.deleteRecursively() }
    }

    @Test fun missingBackgroundFallsBackWithoutCrashing() {
        val root = File(InstrumentationRegistry.getInstrumentation().targetContext.cacheDir, "background-test-${System.nanoTime()}")
        try {
            val processor = BackgroundProcessor(AssetStore(File(root, "assets")), File(root, "cache"))
            assertNull(processor.render(BackgroundOptions(image = "images/missing.png"), 20, 10, Color.WHITE))
        } finally { root.deleteRecursively() }
    }
}
