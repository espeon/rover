package vg.nat.rover

import java.io.File
import kotlinx.serialization.json.JsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class AppearanceConfigTest {
    @get:Rule val temp = TemporaryFolder()

    @Test fun appearanceDefaultsMatchTheSchema() {
        val settings = AppConfigRepository(File(temp.root, "config.json")).state.value
        assertEquals("text", settings.pinnedDisplay)
        assertEquals(48, settings.pinnedIconSizeDp)
        assertEquals("monochrome", settings.iconMode)
        assertEquals("grayscale", settings.monochromeFallback)
        assertEquals("foreground", settings.iconTint)
        assertEquals(28, settings.fonts.getValue(TextElement.PINNED).sizeSp)
        assertEquals(16, settings.fonts.getValue(TextElement.DRAWER).sizeSp)
        assertEquals("upper", settings.fonts.getValue(TextElement.INDEX).letterCase)
        assertEquals("solid", settings.backgroundType)
        assertEquals(null, settings.backgroundOptions.image)
        assertEquals("fill", settings.backgroundOptions.fit)
        assertEquals(true, settings.backgroundOptions.boostEnabled)
        assertEquals(1.4f, settings.backgroundOptions.saturation)
        assertEquals(1.2f, settings.backgroundOptions.contrast)
        assertEquals(0, settings.backgroundOptions.posterizeLevels)
    }

    @Test fun selectingBackgroundStoresItsTypeAndImageTogether() {
        val file = File(temp.root, "config.json")
        val repository = AppConfigRepository(file)
        repository.updateSettings(mapOf(SettingKey.BACKGROUND_TYPE to JsonPrimitive("image"), SettingKey.BACKGROUND_IMAGE to JsonPrimitive("images/bg.png")))
        val restored = AppConfigRepository(file).state.value
        assertEquals("image", restored.backgroundType)
        assertEquals("images/bg.png", restored.backgroundOptions.image)
    }

    @Test fun settingACustomImagePreservesTheExistingLabel() {
        val file = File(temp.root, "config.json")
        val repository = AppConfigRepository(file)
        repository.update { it.copy(labels = mapOf("pkg/.A" to "books")) }
        repository.updateAppOverrides("pkg/.A", mapOf(
            AppOverrideField.ICON_MODE to JsonPrimitive("custom"),
            AppOverrideField.CUSTOM_IMAGE to JsonPrimitive("images/icon.png")
        ))
        val restored = AppConfigRepository(file).state.value
        assertEquals("books", restored.labels["pkg/.A"])
        assertEquals("custom", restored.iconModes["pkg/.A"])
        assertEquals("images/icon.png", restored.customImages["pkg/.A"])
    }

    @Test fun fontAndAppOverrideChangesSurviveRestart() {
        val file = File(temp.root, "config.json")
        val repository = AppConfigRepository(file)
        repository.updateFont(TextElement.PINNED, TypographyField.FONT, JsonPrimitive("fonts/test.ttf"))
        repository.updateFont(TextElement.PINNED, TypographyField.SIZE, JsonPrimitive(32))
        repository.updateAppOverride("pkg/.A", AppOverrideField.ICON_MODE, JsonPrimitive("grayscale"))
        val restored = AppConfigRepository(file).state.value
        assertEquals("fonts/test.ttf", restored.fonts.getValue(TextElement.PINNED).font)
        assertEquals(32, restored.fonts.getValue(TextElement.PINNED).sizeSp)
        assertEquals("grayscale", restored.iconModes["pkg/.A"])
    }
}
