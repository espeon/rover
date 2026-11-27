package vg.nat.rover

import java.io.File
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.jsonObject
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class SettingsRepositoryTest {
    @get:Rule val temp = TemporaryFolder()

    @Test fun defaultsMatchTheVersionOneSchema() {
        val settings = AppConfigRepository(File(temp.root, "config.json")).state.value
        assertEquals("left", settings.side)
        assertEquals("center", settings.alignment)
        assertEquals(5, settings.itemsPerPage)
        assertEquals(24, settings.itemSpacingDp)
        assertEquals(32, settings.edgePaddingDp)
        assertEquals(true, settings.pageDotsVisible)
        assertEquals(DrawerGesture.UP, settings.drawerGesture)
        assertEquals(4, settings.columns)
        assertEquals(5, settings.rows)
        assertEquals("iconText", settings.cell)
        assertEquals("text", settings.pageIndicator)
        assertEquals("#FFFFFF", settings.background)
        assertEquals("#000000", settings.foreground)
        assertEquals("#000000", settings.accent)
        assertEquals("invert", settings.pressedFeedback)
        assertEquals(64, settings.swipeThresholdDp)
        assertEquals(listOf(93), settings.pageNextKeys)
        assertEquals(listOf(92), settings.pagePrevKeys)
        assertEquals(true, settings.search.enabled)
        assertEquals("top", settings.search.position)
        assertEquals(false, settings.search.autoOpenKeyboard)
        assertEquals(false, settings.search.includeHidden)
        assertEquals(true, settings.search.launchOnEnter)
        assertEquals(true, settings.letterIndex.enabled)
        assertEquals("right", settings.letterIndex.side)
        assertEquals(false, settings.status.enabled)
        assertEquals(true, settings.widgetEnabled)
        assertEquals("top", settings.widgetPlacement)
        assertEquals("solid", settings.widgetBackground)
        assertEquals("center", settings.widgetAlignment)
        assertEquals(32, settings.widgetClockSizeSp)
        assertEquals(16, settings.widgetDetailsSizeSp)
    }

    @Test fun widgetAppearanceAndPlacementSurviveRestart() {
        val file = File(temp.root, "config.json")
        val repository = AppConfigRepository(file)
        repository.updateSettings(mapOf(
            SettingKey.WIDGET_PLACEMENT to JsonPrimitive("bottom"),
            SettingKey.WIDGET_ALIGNMENT to JsonPrimitive("end"),
            SettingKey.WIDGET_BACKGROUND to JsonPrimitive("none"),
            SettingKey.WIDGET_CLOCK_SIZE to JsonPrimitive(48),
            SettingKey.WIDGET_DETAILS_SIZE to JsonPrimitive(20)
        ))
        val settings = AppConfigRepository(file).state.value
        assertEquals("bottom", settings.widgetPlacement)
        assertEquals("end", settings.widgetAlignment)
        assertEquals("none", settings.widgetBackground)
        assertEquals(48, settings.widgetClockSizeSp)
        assertEquals(20, settings.widgetDetailsSizeSp)
    }

    @Test fun adjacentWidgetPlacementSurvivesRestart() {
        val file = File(temp.root, "config.json")
        val repository = AppConfigRepository(file)
        repository.updateSetting(SettingKey.WIDGET_PLACEMENT, JsonPrimitive("nearAbove"))
        assertEquals("nearAbove", AppConfigRepository(file).state.value.widgetPlacement)
        repository.updateSetting(SettingKey.WIDGET_PLACEMENT, JsonPrimitive("nearBelow"))
        assertEquals("nearBelow", AppConfigRepository(file).state.value.widgetPlacement)
    }

    @Test fun widgetVisibilityPersistsWithoutChangingThePinnedLayout() {
        val file = File(temp.root, "config.json")
        val repository = AppConfigRepository(file)
        repository.updateSetting(SettingKey.PINNED_SIDE, JsonPrimitive("right"))
        repository.updateSetting(SettingKey.WIDGET_ENABLED, JsonPrimitive(false))
        val restored = AppConfigRepository(file).state.value
        assertEquals(false, restored.widgetEnabled)
        assertEquals("right", restored.side)
        repository.updateSetting(SettingKey.WIDGET_ENABLED, JsonPrimitive(true))
        assertEquals(true, AppConfigRepository(file).state.value.widgetEnabled)
    }

    @Test fun settingChangeSurvivesRestartAndPreservesOtherConfig() {
        val file = File(temp.root, "config.json")
        file.writeText("""{"schemaVersion":1,"theme":{"pinned":{"side":"left"},"future":42},"apps":{"pinnedPages":[["pkg/.A"]]},"input":{"swipeThresholdDp":64}}""")
        val repository = AppConfigRepository(file)
        repository.updateSetting(SettingKey.PINNED_SIDE, JsonPrimitive("right"))
        assertEquals("right", repository.state.value.side)
        assertEquals("right", AppConfigRepository(file).state.value.side)
        assertEquals(listOf(listOf("pkg/.A")), repository.state.value.pinnedPages)
        assertEquals("42", Json.parseToJsonElement(file.readText()).jsonObject.getValue("theme").jsonObject.getValue("future").toString())
    }

    @Test fun reducingItemsPerPageReflowsPinsWithoutChangingTheirOrder() {
        val file = File(temp.root, "config.json")
        val repository = AppConfigRepository(file)
        repository.update { it.copy(pinnedPages = listOf(listOf("a", "b", "c", "d", "e"), listOf("f"))) }
        repository.updateSetting(SettingKey.ITEMS_PER_PAGE, JsonPrimitive(2))
        assertEquals(listOf(listOf("a", "b"), listOf("c", "d"), listOf("e", "f")), repository.state.value.pinnedPages)
        assertEquals(repository.state.value, AppConfigRepository(file).state.value)
    }

    @Test fun concurrentSettingsChangesDoNotOverwriteEachOther() {
        repeat(30) { iteration ->
            val repository = AppConfigRepository(File(temp.newFolder(), "config.json"))
            val start = java.util.concurrent.CountDownLatch(1)
            val pool = java.util.concurrent.Executors.newFixedThreadPool(2)
            try {
                val first = pool.submit { start.await(); repository.updateSetting(SettingKey.PINNED_SIDE, JsonPrimitive("right")) }
                val second = pool.submit { start.await(); repository.updateSetting(SettingKey.DRAWER_COLUMNS, JsonPrimitive(6)) }
                start.countDown()
                first.get()
                second.get()
                assertEquals("iteration $iteration", "right", repository.state.value.side)
                assertEquals("iteration $iteration", 6, repository.state.value.columns)
            } finally { pool.shutdownNow() }
        }
    }
}
