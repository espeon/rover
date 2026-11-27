package vg.nat.rover

import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.input.key.Key
import android.content.pm.LauncherApps
import android.os.Process
import org.junit.Assume.assumeTrue
import androidx.test.platform.app.InstrumentationRegistry
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

class SettingsScreenTest {
    @get:Rule val compose = createComposeRule()

    @Test fun capturingAKeyRejectsConflictsAndSavesAnAvailableKey() {
        val file = File.createTempFile("rover-settings-", ".json", InstrumentationRegistry.getInstrumentation().targetContext.cacheDir)
        file.delete()
        try {
            val repository = AppConfigRepository(file)
            compose.setContent {
                val settings by repository.state.collectAsState()
                SettingsScreen(settings, emptyList(), repository::updateSetting, {}, { _, _ -> }, {})
            }
            compose.onNodeWithText("Input").performClick()
            compose.onNodeWithText("Next page key").performClick()
            compose.onRoot().performKeyInput { keyDown(Key.PageUp); keyUp(Key.PageUp) }
            compose.onNodeWithText("That key is already assigned to the other direction.").assertIsDisplayed()
            compose.onRoot().performKeyInput { keyDown(Key.A); keyUp(Key.A) }
            assertEquals(listOf(android.view.KeyEvent.KEYCODE_A), AppConfigRepository(file).state.value.pageNextKeys)
        } finally {
            file.delete()
            File(file.parentFile, "${file.name}.bak").delete()
        }
    }

    @Test fun colorChoicesShowSwatchesAndPersistTheSelectedColor() {
        val file = File.createTempFile("rover-settings-", ".json", InstrumentationRegistry.getInstrumentation().targetContext.cacheDir)
        file.delete()
        try {
            val repository = AppConfigRepository(file)
            compose.setContent {
                val settings by repository.state.collectAsState()
                SettingsScreen(settings, emptyList(), repository::updateSetting, {}, { _, _ -> }, {})
            }
            compose.onNodeWithText("Colors").performClick()
            compose.onNodeWithText("Accent").performClick()
            compose.onNodeWithContentDescription("Red swatch", useUnmergedTree = true).assertIsDisplayed()
            compose.onNodeWithText("Red").performClick()
            assertEquals("#C00000", AppConfigRepository(file).state.value.accent)
        } finally {
            file.delete()
            File(file.parentFile, "${file.name}.bak").delete()
        }
    }

    @Test fun renamingFromAppSettingsPersistsTheNewLabel() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val app = context.getSystemService(LauncherApps::class.java).getActivityList(null, Process.myUserHandle()).firstOrNull()
        assumeTrue("This device needs a launchable app", app != null)
        val file = File.createTempFile("rover-settings-", ".json", context.cacheDir)
        file.delete()
        try {
            val repository = AppConfigRepository(file)
            compose.setContent {
                val settings by repository.state.collectAsState()
                SettingsScreen(settings, listOf(app!!), repository::updateSetting, {}, { key, label ->
                    repository.update { it.copy(labels = if (label.isEmpty()) it.labels - key else it.labels + (key to label)) }
                }, {})
            }
            compose.onNodeWithText("Apps").performClick()
            compose.onNodeWithText("App names").performClick()
            compose.onNodeWithText(app!!.label.toString()).performClick()
            compose.onNode(hasSetTextAction()).performTextReplacement("my app")
            compose.onNodeWithText("Save").performClick()
            assertEquals("my app", AppConfigRepository(file).state.value.labels[app.key()])
        } finally {
            file.delete()
            File(file.parentFile, "${file.name}.bak").delete()
        }
    }

    @Test fun changingDrawerColumnsPersistsAndUpdatesTheScreen() {
        val file = File.createTempFile("rover-settings-", ".json", InstrumentationRegistry.getInstrumentation().targetContext.cacheDir)
        file.delete()
        try {
            val repository = AppConfigRepository(file)
            compose.setContent {
                val settings by repository.state.collectAsState()
                SettingsScreen(settings, emptyList(), repository::updateSetting, {}, { _, _ -> }, {})
            }
            compose.onNodeWithText("Drawer").performClick()
            compose.onNodeWithText("Columns").performClick()
            compose.onNodeWithText("3").performClick()
            compose.onNodeWithText("3", useUnmergedTree = true).assertIsDisplayed()
            assertEquals(3, AppConfigRepository(file).state.value.columns)
        } finally {
            file.delete()
            File(file.parentFile, "${file.name}.bak").delete()
        }
    }
}
