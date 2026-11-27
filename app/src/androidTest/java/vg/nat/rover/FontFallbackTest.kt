package vg.nat.rover

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.text.TextStyle
import androidx.test.platform.app.InstrumentationRegistry
import java.io.File
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test

class FontFallbackTest {
    @get:Rule val compose = createComposeRule()

    @Test fun deletingAnImportedFontFallsBackOnTheNextRecomposition() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val store = (context.applicationContext as RoverApplication).assets
        val relative = File("/system/fonts/Roboto-Regular.ttf").inputStream().use { store.import(it, "fonts", "ttf") }
        try {
            val spec = TextSpec(font = relative, sizeSp = 28)
            var revision by mutableIntStateOf(0)
            var style: TextStyle? = null
            compose.setContent {
                if (revision >= 0) style = roverTextStyle(spec, Color.Black)
            }
            compose.runOnIdle { assertNotNull(style!!.fontFamily) }
            compose.runOnIdle { store.resolve(relative)!!.delete(); revision++ }
            compose.runOnIdle { assertNull(style!!.fontFamily) }
        } finally { store.resolve(relative)?.delete() }
    }
}
