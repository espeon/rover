package vg.nat.rover

import android.content.pm.LauncherApps
import android.os.Process
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Rule
import org.junit.Test

class DrawerTypographyTest {
    @get:Rule val compose = createComposeRule()

    @Test fun headerHasClearerHierarchyThanAppLabels() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val app = context.getSystemService(LauncherApps::class.java).getActivityList(null, Process.myUserHandle())
            .firstOrNull { it.label.toString() != "Apps" }
        assumeTrue("This device needs a launchable app", app != null)
        val settings = AppSettings()
        compose.setContent { Drawer(listOf(app!!), 0, settings, "", {}, {}, {}, {}, {}) }
        val header = compose.onNodeWithText("Apps").getUnclippedBoundsInRoot()
        val label = compose.onNodeWithText(app!!.displayLabel(settings), useUnmergedTree = true).getUnclippedBoundsInRoot()
        assertTrue((header.bottom - header.top).value > (label.bottom - label.top).value)
    }
}
