package vg.nat.rover

import org.junit.Assert.assertEquals
import org.junit.Test

class AppSettingsTest {
    @Test fun pinAddsOnceAtEndAndCreatesNewPageWhenFull() {
        val settings = AppSettings(pinnedPages = listOf(listOf("a", "b", "c", "d", "e")))
        assertEquals(listOf(listOf("a", "b", "c", "d", "e"), listOf("f")), settings.pin("f").pinnedPages)
        assertEquals(settings, settings.pin("a"))
    }

    @Test fun unpinCompactsPagesAndKeepsOverrides() {
        val settings = AppSettings(pinnedPages = listOf(listOf("a", "b"), listOf("c")), labels = mapOf("a" to "label"))
        val updated = settings.unpin("a")
        assertEquals(listOf(listOf("b", "c")), updated.pinnedPages)
        assertEquals("label", updated.labels["a"])
    }

    @Test fun pinsRespectConfiguredPageSize() {
        val settings = AppSettings(itemsPerPage = 2, pinnedPages = listOf(listOf("a", "b")))
        assertEquals(listOf(listOf("a", "b"), listOf("c")), settings.pin("c").pinnedPages)
    }

    @Test fun hidingAnAppDoesNotDiscardItsPinOrLabel() {
        val settings = AppSettings(pinnedPages = listOf(listOf("a")), labels = mapOf("a" to "label"))
        assertEquals(settings.copy(hidden = setOf("a")), settings.hide("a"))
    }

    @Test fun unhidingRestoresVisibilityWithoutChangingOtherApps() {
        val settings = AppSettings(hidden = setOf("a", "b"), labels = mapOf("a" to "label"))
        assertEquals(settings.copy(hidden = setOf("b")), settings.unhide("a"))
    }

    @Test fun movingToPagePreservesOrderOfOtherPins() {
        val settings = AppSettings(pinnedPages = listOf(listOf("a", "b", "c", "d", "e"), listOf("f", "g")))
        assertEquals(listOf(listOf("b", "c", "d", "e", "f"), listOf("g", "a")), settings.moveToPage("a", 1).pinnedPages)
    }
}
