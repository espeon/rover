package vg.nat.rover

import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onRoot
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

class MenuLayoutTest {
    @get:Rule val compose = createComposeRule()

    @Test fun menuUsesEightyPercentOfAvailableWidth() {
        compose.setContent { ActionOverlay("App", listOf("Pin" to {}), {}) }
        val root = compose.onRoot().getUnclippedBoundsInRoot()
        val panel = compose.onNodeWithTag("menu-panel").getUnclippedBoundsInRoot()
        val rootWidth = (root.right - root.left).value
        val panelWidth = (panel.right - panel.left).value
        assertEquals(rootWidth * 0.8f, panelWidth, 1f)
    }
}
