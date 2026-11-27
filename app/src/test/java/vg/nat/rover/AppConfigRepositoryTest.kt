package vg.nat.rover

import java.io.File
import org.junit.Assert.assertEquals
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Assert.assertThrows
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class AppConfigRepositoryTest {
    @get:Rule val temp = TemporaryFolder()

    @Test fun versionOneMigratesWithoutLosingSettingsOrUnknownFields() {
        val file = File(temp.root, "config.json")
        file.writeText("""{"schemaVersion":1,"theme":{"fonts":{"pinned":{"font":"fonts/my-font.ttf"}},"background":{"image":"images/my-image.png"},"future":42},"apps":{"pinnedPages":[["pkg/.A"]]},"input":{"swipeThresholdDp":80}}""")
        val repository = AppConfigRepository(file)
        assertEquals(2, repository.snapshot().getValue("schemaVersion").jsonPrimitive.content.toInt())
        assertEquals(listOf(listOf("pkg/.A")), repository.state.value.pinnedPages)
        assertEquals("fonts/my-font.ttf", repository.state.value.fonts.getValue(TextElement.PINNED).font)
        assertEquals("images/my-image.png", repository.state.value.backgroundOptions.image)
        assertEquals(80, repository.state.value.swipeThresholdDp)
        repository.updateSetting(SettingKey.PINNED_SIDE, kotlinx.serialization.json.JsonPrimitive("right"))
        val restored = AppConfigRepository(file)
        assertEquals("right", restored.state.value.side)
        assertEquals("42", restored.snapshot().getValue("theme").jsonObject.getValue("future").jsonPrimitive.content)
        assertEquals(2, Json.parseToJsonElement(file.readText()).jsonObject.getValue("schemaVersion").jsonPrimitive.content.toInt())
    }

    @Test fun importingVersionOneConfigMigratesIt() {
        val file = File(temp.root, "config.json")
        val repository = AppConfigRepository(file)
        val old = Json.parseToJsonElement("""{"schemaVersion":1,"apps":{"pinnedPages":[["pkg/.A"]]}}""").jsonObject
        repository.replace(old)
        assertEquals(listOf(listOf("pkg/.A")), AppConfigRepository(file).state.value.pinnedPages)
        assertEquals(2, Json.parseToJsonElement(file.readText()).jsonObject.getValue("schemaVersion").jsonPrimitive.content.toInt())
    }

    @Test fun pinsHiddenAppsAndRenamesSurviveRestart() {
        val file = File(temp.root, "config.json")
        val repository = AppConfigRepository(file)
        repository.update { it.copy(pinnedPages = listOf(listOf("pkg/.A", "pkg/.B")), hidden = setOf("pkg/.C"), labels = mapOf("pkg/.A" to "books")) }
        val restored = AppConfigRepository(file).state.value
        assertEquals(listOf(listOf("pkg/.A", "pkg/.B")), restored.pinnedPages)
        assertEquals(setOf("pkg/.C"), restored.hidden)
        assertEquals(mapOf("pkg/.A" to "books"), restored.labels)
    }

    @Test fun updatingAppsPreservesOtherSettingsAndOverrides() {
        val file = File(temp.root, "config.json")
        file.writeText("""{"schemaVersion":1,"theme":{"custom":42},"input":{"swipeThresholdDp":80},"apps":{"pinnedPages":[[]],"hidden":[],"overrides":{"pkg/.A":{"iconMode":"grayscale"}}}}""")
        val repository = AppConfigRepository(file)
        repository.update { it.copy(labels = mapOf("pkg/.A" to "books")) }
        val root = Json.parseToJsonElement(file.readText()).jsonObject
        assertEquals("42", root.getValue("theme").jsonObject.getValue("custom").jsonPrimitive.content)
        assertEquals("80", root.getValue("input").jsonObject.getValue("swipeThresholdDp").jsonPrimitive.content)
        val override = root.getValue("apps").jsonObject.getValue("overrides").jsonObject.getValue("pkg/.A").jsonObject
        assertEquals("grayscale", override.getValue("iconMode").jsonPrimitive.content)
        assertEquals("books", AppConfigRepository(file).state.value.labels["pkg/.A"])
    }

    @Test fun corruptCurrentConfigRecoversTheLastGoodVersion() {
        val file = File(temp.root, "config.json")
        val repository = AppConfigRepository(file)
        repository.update { it.copy(pinnedPages = listOf(listOf("pkg/.A"))) }
        repository.update { it.copy(pinnedPages = listOf(listOf("pkg/.B"))) }
        file.writeText("not json")
        assertEquals(listOf(listOf("pkg/.A")), AppConfigRepository(file).state.value.pinnedPages)
    }

    @Test fun changedLauncherComponentKeepsItsOverridesAndHiddenStatus() {
        val file = File(temp.root, "config.json")
        file.writeText("""{"schemaVersion":1,"apps":{"pinnedPages":[["pkg/.Old"]],"hidden":["pkg/.Old"],"overrides":{"pkg/.Old":{"label":"books","iconMode":"grayscale"}}}}""")
        val repository = AppConfigRepository(file)
        repository.remapComponents(mapOf("pkg/.Old" to "pkg/.New"))
        val restored = AppConfigRepository(file).state.value
        assertEquals(listOf(listOf("pkg/.New")), restored.pinnedPages)
        assertEquals(setOf("pkg/.New"), restored.hidden)
        assertEquals("books", restored.labels["pkg/.New"])
        val apps = Json.parseToJsonElement(file.readText()).jsonObject.getValue("apps").jsonObject
        val overrides = apps.getValue("overrides").jsonObject
        assertEquals("grayscale", overrides.getValue("pkg/.New").jsonObject.getValue("iconMode").jsonPrimitive.content)
        assertEquals(false, overrides.containsKey("pkg/.Old"))
    }

    @Test fun newerConfigIsNeverOverwritten() {
        val file = File(temp.root, "config.json")
        val future = """{"schemaVersion":3,"apps":{}}"""
        file.writeText(future)
        val repository = AppConfigRepository(file)
        assertThrows(java.io.IOException::class.java) {
            repository.update { it.copy(hidden = setOf("pkg/.A")) }
        }
        assertEquals(future, file.readText())
    }

    @Test fun failedWriteDoesNotChangeThePublishedState() {
        val parent = File(temp.root, "not-a-directory").apply { writeText("file") }
        val repository = AppConfigRepository(File(parent, "config.json"))
        assertThrows(java.io.IOException::class.java) {
            repository.update { it.copy(hidden = setOf("pkg/.A")) }
        }
        assertEquals(emptySet<String>(), repository.state.value.hidden)
    }

    @Test fun missingAndCorruptFilesFallBackToEmptyDefaults() {
        val file = File(temp.root, "config.json")
        assertEquals(listOf(emptyList<String>()), AppConfigRepository(file).state.value.pinnedPages)
        file.writeText("{")
        File(temp.root, "config.json.bak").writeText("{")
        assertEquals(listOf(emptyList<String>()), AppConfigRepository(file).state.value.pinnedPages)
    }
}
