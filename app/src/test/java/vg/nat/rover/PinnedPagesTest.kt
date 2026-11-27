package vg.nat.rover

import org.junit.Assert.assertEquals
import org.junit.Test

class PinnedPagesTest {
    @Test fun emptyPinsKeepOnePage() {
        assertEquals(listOf(emptyList<String>()), reflowPinnedPages(emptyList(), 5))
    }

    @Test fun pinsReflowInOrderWhenPageSizeChanges() {
        val pages = listOf(listOf("a", "b", "c"), listOf("d", "e", "f", "g"))
        assertEquals(listOf(listOf("a", "b", "c", "d", "e"), listOf("f", "g")), reflowPinnedPages(pages, 5))
        assertEquals(listOf(listOf("a", "b"), listOf("c", "d"), listOf("e", "f"), listOf("g")), reflowPinnedPages(pages, 2))
    }

    @Test fun emptyPagesAreCompacted() {
        val pages = listOf(listOf("a"), emptyList(), listOf("b"))
        assertEquals(listOf(listOf("a", "b")), reflowPinnedPages(pages, 5))
    }

    @Test fun pagingAxisIsPerpendicularToDrawerGesture() {
        assertEquals(GestureAxis.HORIZONTAL, pagingAxis(DrawerGesture.UP))
        assertEquals(GestureAxis.HORIZONTAL, pagingAxis(DrawerGesture.DOWN))
        assertEquals(GestureAxis.VERTICAL, pagingAxis(DrawerGesture.LEFT))
        assertEquals(GestureAxis.VERTICAL, pagingAxis(DrawerGesture.RIGHT))
    }

    @Test fun movingItemsStopsAtTheEndsAndPreservesOrder() {
        assertEquals(listOf("a", "b", "c"), movePinnedItem(listOf("a", "b", "c"), "a", -1))
        assertEquals(listOf("a", "c", "b"), movePinnedItem(listOf("a", "b", "c"), "b", 1))
        assertEquals(listOf("a", "b", "c"), movePinnedItem(listOf("a", "b", "c"), "c", 1))
        assertEquals(listOf("a", "b", "c"), movePinnedItem(listOf("a", "b", "c"), "missing", 1))
    }
}
