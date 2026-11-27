package vg.nat.rover

import android.content.pm.LauncherApps
import android.os.Process
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.test.platform.app.InstrumentationRegistry
import java.io.File
import kotlinx.serialization.json.JsonPrimitive
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Rule
import org.junit.Test

class LiveSettingsTest {
    @get:Rule val compose = createComposeRule()

    @Test fun changingPinnedSideMovesTheVisibleItemWithoutRecreatingHome() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val app = context.getSystemService(LauncherApps::class.java).getActivityList(null, Process.myUserHandle()).firstOrNull()
        assumeTrue("This device needs a launchable app", app != null)
        val file = File.createTempFile("rover-live-", ".json", context.cacheDir)
        file.delete()
        try {
            val repository = AppConfigRepository(file)
            repository.update { it.pin(app!!.key()) }
            compose.setContent {
                val settings by repository.state.collectAsState()
                Home(settings.pinnedPages, 0, listOf(app!!), settings, {}, {}, {})
            }
            val label = compose.onNodeWithText(app!!.label.toString())
            val before = label.getUnclippedBoundsInRoot().left.value
            compose.runOnIdle { repository.updateSetting(SettingKey.PINNED_SIDE, JsonPrimitive("right")) }
            val after = label.getUnclippedBoundsInRoot().left.value
            assertTrue("Pinned item should move to the right", after > before)
        } finally {
            file.delete()
            File(file.parentFile, "${file.name}.bak").delete()
        }
    }

    @Test fun iconOnlyDrawerItemsRetainTheirAppNamesForAccessibility() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val app = context.getSystemService(LauncherApps::class.java).getActivityList(null, Process.myUserHandle()).firstOrNull()
        assumeTrue("This device needs a launchable app", app != null)
        compose.setContent { Drawer(listOf(app!!), 0, AppSettings(cell = "icon"), "", {}, {}, {}, {}, {}) }
        compose.onNodeWithContentDescription(app!!.label.toString()).assertExists()
    }
}
