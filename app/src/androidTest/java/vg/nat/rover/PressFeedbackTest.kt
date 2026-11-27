package vg.nat.rover

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.ui.Modifier
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.unit.dp
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

class PressFeedbackTest {
    @get:Rule val compose = createComposeRule()

    @Test fun disabledFeedbackLeavesTheSurfaceUnchangedWhilePressed() {
        compose.setContent {
            CompositionLocalProvider(LocalPalette provides RoverPalette(pressedFeedback = false)) {
                Box(Modifier.size(80.dp).background(Color.White).pressable {}.testTag("control"))
            }
        }
        val control = compose.onNodeWithTag("control")
        control.performTouchInput { down(center) }
        assertEquals(Color.White, control.captureToImage().toPixelMap()[10, 10])
        control.performTouchInput { up() }
    }

    @Test fun pressInvertsImmediatelyAndReleaseRestoresTheSurface() {
        var clicks = 0
        compose.setContent {
            Box(Modifier.size(80.dp).background(Color.White).pressable { clicks++ }.testTag("control"))
        }
        val control = compose.onNodeWithTag("control")
        assertEquals(Color.White, control.captureToImage().toPixelMap()[10, 10])
        control.performTouchInput { down(center) }
        assertEquals(Color.Black, control.captureToImage().toPixelMap()[10, 10])
        control.performTouchInput { up() }
        assertEquals(Color.White, control.captureToImage().toPixelMap()[10, 10])
        compose.runOnIdle { assertEquals(1, clicks) }
    }
}
