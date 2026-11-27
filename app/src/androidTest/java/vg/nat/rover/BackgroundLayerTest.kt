package vg.nat.rover

import android.graphics.Bitmap
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.unit.dp
import androidx.test.platform.app.InstrumentationRegistry
import java.io.ByteArrayOutputStream
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

class BackgroundLayerTest {
    @get:Rule val compose = createComposeRule()

    @Test fun importedImageAppearsAsTheHomeBackground() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val application = context.applicationContext as RoverApplication
        val source = Bitmap.createBitmap(8, 8, Bitmap.Config.ARGB_8888).apply { eraseColor(android.graphics.Color.RED) }
        val bytes = ByteArrayOutputStream().apply { source.compress(Bitmap.CompressFormat.PNG, 100, this) }.toByteArray()
        val path = application.assets.importImage(bytes.inputStream(), "png")
        try {
            val settings = AppSettings(backgroundType = "image", backgroundOptions = BackgroundOptions(image = path, boostEnabled = false))
            var ready = false
            compose.setContent {
                Box(Modifier.size(80.dp).background(Color.White).testTag("background")) { HomeBackground(settings, 1) { ready = true } }
            }
            compose.waitUntil(5000) { ready }
            assertEquals(Color.Red, compose.onNodeWithTag("background").captureToImage().toPixelMap()[10, 10])
        } finally { application.assets.resolve(path)?.delete() }
    }
}
