package vg.nat.rover

import androidx.test.platform.app.InstrumentationRegistry
import android.graphics.Bitmap
import android.graphics.Color
import android.net.Uri
import kotlinx.coroutines.runBlocking
import java.io.ByteArrayInputStream
import java.io.File
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class AssetStoreTest {
    @Test fun importedFontsAreCopiedAndMissingOrCorruptFontsFallBack() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val root = File(context.cacheDir, "asset-test-${System.nanoTime()}")
        try {
            val store = AssetStore(root)
            val bytes = File("/system/fonts/Roboto-Regular.ttf").readBytes()
            val relative = store.import(ByteArrayInputStream(bytes), "fonts", "ttf")
            assertArrayEquals(bytes, store.resolve(relative)!!.readBytes())
            assertNotNull(store.loadFont(relative))
            assertNull(store.loadFont("fonts/missing.ttf"))
            val corrupt = store.import(ByteArrayInputStream(byteArrayOf(1, 2, 3)), "fonts", "ttf")
            assertNull(store.loadFont(corrupt))
        } finally { root.deleteRecursively() }
    }

    @Test fun imageImportCopiesARealDocument() = runBlocking {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val root = File(context.cacheDir, "asset-test-${System.nanoTime()}")
        val source = File(context.cacheDir, "rover-image-${System.nanoTime()}.png")
        try {
            source.outputStream().use { Bitmap.createBitmap(8, 8, Bitmap.Config.ARGB_8888).apply { eraseColor(Color.RED) }
                .compress(Bitmap.CompressFormat.PNG, 100, it) }
            val store = AssetStore(root)
            val relative = importImageDocument(context, Uri.fromFile(source), store)
            org.junit.Assert.assertTrue(store.isValidImage(relative))
            assertArrayEquals(source.readBytes(), store.resolve(relative)!!.readBytes())
        } finally { root.deleteRecursively(); source.delete() }
    }

    @Test fun invalidImageImportFailsWithoutLeavingAFile() {
        val root = File(InstrumentationRegistry.getInstrumentation().targetContext.cacheDir, "asset-test-${System.nanoTime()}")
        try {
            val store = AssetStore(root)
            org.junit.Assert.assertThrows(java.io.IOException::class.java) {
                store.importImage(ByteArrayInputStream(byteArrayOf(1, 2, 3)), "png")
            }
            assertEquals(0, File(root, "images").listFiles()?.size ?: 0)
            org.junit.Assert.assertFalse(store.isValidImage("images/missing.png"))
        } finally { root.deleteRecursively() }
    }

    @Test fun assetPathsCannotEscapeTheAssetsDirectory() {
        val root = File(InstrumentationRegistry.getInstrumentation().targetContext.cacheDir, "asset-test-${System.nanoTime()}")
        try {
            val store = AssetStore(root)
            assertNull(store.resolve("../config.json"))
            assertNull(store.resolve("/etc/passwd"))
            assertEquals(null, store.loadFont("../config.json"))
        } finally { root.deleteRecursively() }
    }
}
