package vg.nat.rover

import org.junit.Assert.assertEquals
import org.junit.Test

class DrawerPagingTest {
    @Test fun emptyDrawerStillHasOnePage() {
        assertEquals(1, pageCount(0, 20))
    }

    @Test fun pageCountRoundsUpAtPageBoundaries() {
        assertEquals(1, pageCount(20, 20))
        assertEquals(2, pageCount(21, 20))
        assertEquals(2, pageCount(40, 20))
        assertEquals(3, pageCount(41, 20))
    }

    @Test fun pagingStopsAtEitherEnd() {
        assertEquals(0, movePage(0, -1, 3))
        assertEquals(1, movePage(0, 1, 3))
        assertEquals(2, movePage(2, 1, 3))
    }

    @Test fun pageClampsWhenAppsAreRemoved() {
        assertEquals(0, movePage(4, 0, 1))
    }
}
