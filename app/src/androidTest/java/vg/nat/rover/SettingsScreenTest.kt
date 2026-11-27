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

    @Test fun widgetCanBeHiddenAndShownInSettings() {
        val file = File.createTempFile("rover-settings-", ".json", InstrumentationRegistry.getInstrumentation().targetContext.cacheDir)
        file.delete()
        try {
            val repository = AppConfigRepository(file)
            compose.setContent {
                val settings by repository.state.collectAsState()
                SettingsScreen(settings, emptyList(), repository::updateSetting, {}, { _, _ -> }, {}, repository::updateFont, {}, {}, {}, {}, {})
            }
            compose.onNodeWithText("Widgets").performClick()
            compose.onNodeWithText("Date, time and battery").performClick()
            assertEquals(false, AppConfigRepository(file).state.value.widgetEnabled)
            compose.onNodeWithText("Date, time and battery").performClick()
            assertEquals(true, AppConfigRepository(file).state.value.widgetEnabled)
            compose.onNodeWithText("Placement").performClick()
            compose.onNodeWithText("Below apps").performClick()
            compose.onNodeWithText("Background").performClick()
            compose.onNodeWithText("None").performClick()
            compose.onNodeWithText("Clock size").performClick()
            compose.onNodeWithText("48 sp").performClick()
            val restored = AppConfigRepository(file).state.value
            assertEquals("bottom", restored.widgetPlacement)
            assertEquals("none", restored.widgetBackground)
            assertEquals(48, restored.widgetClockSizeSp)
            compose.onNodeWithText("Placement").performClick()
            compose.onNodeWithText("Just above apps").performClick()
            assertEquals("nearAbove", AppConfigRepository(file).state.value.widgetPlacement)
        } finally {
            file.delete()
            File(file.parentFile, "${file.name}.bak").delete()
        }
    }

    @Test fun backupControlsExportAndRestoreAndConfirmReset() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val directory = java.nio.file.Files.createTempDirectory(context.cacheDir.toPath(), "rover-backup-test-").toFile()
        try {
            val repository = AppConfigRepository(File(directory, "config.json"))
            val backup = RoverBackup(repository, AssetStore(File(directory, "assets")))
            repository.updateSetting(SettingKey.PINNED_SIDE, kotlinx.serialization.json.JsonPrimitive("right"))
            var archive = byteArrayOf()
            compose.setContent {
                val settings by repository.state.collectAsState()
                SettingsScreen(settings, emptyList(), repository::updateSetting, {}, { _, _ -> }, {}, repository::updateFont, {}, {},
                    onExport = { archive = java.io.ByteArrayOutputStream().also(backup::export).toByteArray() },
                    onImport = { themeOnly -> backup.import(archive.inputStream(), themeOnly) }, onReset = backup::reset)
            }
            compose.onNodeWithText("Backup").performClick()
            compose.onNodeWithText("Export backup").performClick()
            compose.onNodeWithText("Reset to defaults").performClick()
            compose.onNodeWithText("Cancel").performClick()
            assertEquals("right", repository.state.value.side)
            compose.onNodeWithText("Reset to defaults").performClick()
            compose.onNodeWithText("Reset", useUnmergedTree = true).performClick()
            assertEquals("left", repository.state.value.side)
            compose.onNodeWithText("Import backup").performClick()
            compose.onNodeWithText("Everything").performClick()
            assertEquals("right", repository.state.value.side)
        } finally {
            directory.deleteRecursively()
        }
    }

    @Test fun searchOptionsAndStatusSettingsPersist() {
        val file = File.createTempFile("rover-settings-", ".json", InstrumentationRegistry.getInstrumentation().targetContext.cacheDir)
        file.delete()
        try {
            val repository = AppConfigRepository(file)
            compose.setContent {
                val settings by repository.state.collectAsState()
                SettingsScreen(settings, emptyList(), repository::updateSetting, {}, { _, _ -> }, {}, repository::updateFont, {}, {}, {}, {}, {})
            }
            compose.onNodeWithText("Drawer").performClick()
            compose.onNodeWithText("Search").performClick()
            compose.onNodeWithText("Include hidden apps").performClick()
            compose.onNodeWithText("Position").performClick()
            compose.onNodeWithText("Bottom").performClick()
            compose.onNodeWithText("‹ Settings").performClick()
            compose.onNodeWithText("‹ Settings").performClick()
            compose.onNodeWithText("Status line").performClick()
            compose.onNodeWithText("Show status line").performClick()
            compose.onNodeWithText("Battery").performClick()
            val restored = AppConfigRepository(file).state.value
            assertEquals(true, restored.search.includeHidden)
            assertEquals("bottom", restored.search.position)
            assertEquals(true, restored.status.enabled)
            assertEquals(listOf("clock", "date"), restored.status.items)
        } finally {
            file.delete()
            File(file.parentFile, "${file.name}.bak").delete()
        }
    }

    @Test fun backgroundFitAndBoostSettingsPersist() {
        val file = File.createTempFile("rover-settings-", ".json", InstrumentationRegistry.getInstrumentation().targetContext.cacheDir)
        file.delete()
        try {
            val repository = AppConfigRepository(file)
            compose.setContent {
                val settings by repository.state.collectAsState()
                SettingsScreen(settings, emptyList(), repository::updateSetting, {}, { _, _ -> }, {}, repository::updateFont, {}, {}, {}, {}, {})
            }
            compose.onNodeWithText("Background").performClick()
            compose.onNodeWithText("Overlay color").assertIsDisplayed()
            compose.onNodeWithText("Overlay opacity").assertIsDisplayed()
            compose.onNodeWithText("Scrim", substring = true).assertDoesNotExist()
            compose.onNodeWithText("Image fit").performClick()
            compose.onNodeWithText("Fit").performClick()
            compose.onNodeWithText("Boost").performClick()
            val restored = AppConfigRepository(file).state.value.backgroundOptions
            assertEquals("fit", restored.fit)
            assertEquals(false, restored.boostEnabled)
        } finally {
            file.delete()
            File(file.parentFile, "${file.name}.bak").delete()
        }
    }

    @Test fun iconModeAndFallbackCanBeChanged() {
        val file = File.createTempFile("rover-settings-", ".json", InstrumentationRegistry.getInstrumentation().targetContext.cacheDir)
        file.delete()
        try {
            val repository = AppConfigRepository(file)
            compose.setContent {
                val settings by repository.state.collectAsState()
                SettingsScreen(settings, emptyList(), repository::updateSetting, {}, { _, _ -> }, {}, repository::updateFont, {}, {}, {}, {}, {})
            }
            compose.onNodeWithText("Icons").performClick()
            compose.onNodeWithText("Icon mode").performClick()
            compose.onNodeWithText("Original").performClick()
            compose.onNodeWithText("Monochrome fallback").performClick()
            compose.onNodeWithText("Original").performClick()
            assertEquals("original", AppConfigRepository(file).state.value.iconMode)
            assertEquals("original", AppConfigRepository(file).state.value.monochromeFallback)
        } finally {
            file.delete()
            File(file.parentFile, "${file.name}.bak").delete()
        }
    }

    @Test fun layoutOffersPinnedIconAndTextSizes() {
        val file = File.createTempFile("rover-settings-", ".json", InstrumentationRegistry.getInstrumentation().targetContext.cacheDir)
        file.delete()
        try {
            val repository = AppConfigRepository(file)
            compose.setContent {
                val settings by repository.state.collectAsState()
                SettingsScreen(settings, emptyList(), repository::updateSetting, {}, { _, _ -> }, {}, repository::updateFont, {}, {}, {}, {}, {})
            }
            compose.onNodeWithText("Layout").performClick()
            compose.onNodeWithText("Pinned icon size").performClick()
            compose.onNodeWithText("64 dp").performClick()
            compose.onNodeWithText("Pinned text size").performClick()
            compose.onNodeWithText("32 sp").performClick()
            val restored = AppConfigRepository(file).state.value
            assertEquals(64, restored.pinnedIconSizeDp)
            assertEquals(32, restored.fonts.getValue(TextElement.PINNED).sizeSp)
        } finally {
            file.delete()
            File(file.parentFile, "${file.name}.bak").delete()
        }
    }

    @Test fun typographySettingsUpdateTheChosenElement() {
        val file = File.createTempFile("rover-settings-", ".json", InstrumentationRegistry.getInstrumentation().targetContext.cacheDir)
        file.delete()
        try {
            val repository = AppConfigRepository(file)
            compose.setContent {
                val settings by repository.state.collectAsState()
                SettingsScreen(settings, emptyList(), repository::updateSetting, {}, { _, _ -> }, {},
                    repository::updateFont, {}, {}, {}, {}, {})
            }
            compose.onNodeWithText("Typography").performClick()
            compose.onNodeWithText("Pinned").performClick()
            compose.onNodeWithText("Size").performClick()
            compose.onNodeWithText("32 sp").performClick()
            assertEquals(32, AppConfigRepository(file).state.value.fonts.getValue(TextElement.PINNED).sizeSp)
            assertEquals(16, AppConfigRepository(file).state.value.fonts.getValue(TextElement.DRAWER).sizeSp)
        } finally {
            file.delete()
            File(file.parentFile, "${file.name}.bak").delete()
        }
    }

    @Test fun capturingAKeyRejectsConflictsAndSavesAnAvailableKey() {
        val file = File.createTempFile("rover-settings-", ".json", InstrumentationRegistry.getInstrumentation().targetContext.cacheDir)
        file.delete()
        try {
            val repository = AppConfigRepository(file)
            compose.setContent {
                val settings by repository.state.collectAsState()
                SettingsScreen(settings, emptyList(), repository::updateSetting, {}, { _, _ -> }, {}, repository::updateFont, {}, {}, {}, {}, {})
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
                SettingsScreen(settings, emptyList(), repository::updateSetting, {}, { _, _ -> }, {}, repository::updateFont, {}, {}, {}, {}, {})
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
                }, {}, repository::updateFont, {}, {}, {}, {}, {})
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
                SettingsScreen(settings, emptyList(), repository::updateSetting, {}, { _, _ -> }, {}, repository::updateFont, {}, {}, {}, {}, {})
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
