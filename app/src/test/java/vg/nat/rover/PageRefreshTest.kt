package vg.nat.rover

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PageRefreshTest {
    @Test fun refreshesAfterTheConfiguredNumberOfActualPageChanges() {
        val pages = PageRefreshCounter()
        assertFalse(pages.changed(0, 0, 2))
        assertFalse(pages.changed(0, 1, 2))
        assertTrue(pages.changed(1, 2, 2))
        assertFalse(pages.changed(2, 1, 2))
        assertTrue(pages.changed(1, 0, 2))
    }

    @Test fun disabledOrChangedIntervalStartsACleanCount() {
        val pages = PageRefreshCounter()
        assertFalse(pages.changed(0, 1, 2))
        assertFalse(pages.changed(1, 2, 0))
        assertFalse(pages.changed(2, 1, 2))
        assertFalse(pages.changed(1, 0, 3))
        assertFalse(pages.changed(0, 1, 3))
        assertTrue(pages.changed(1, 2, 3))
    }
}
