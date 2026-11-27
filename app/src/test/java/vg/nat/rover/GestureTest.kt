package vg.nat.rover

import org.junit.Assert.assertEquals
import org.junit.Test

class GestureTest {
    @Test fun openingAndClosingUseOppositeDirections() {
        val pairs = listOf(DrawerGesture.UP to DrawerGesture.DOWN, DrawerGesture.DOWN to DrawerGesture.UP,
            DrawerGesture.LEFT to DrawerGesture.RIGHT, DrawerGesture.RIGHT to DrawerGesture.LEFT)
        pairs.forEach { (open, close) ->
            assertEquals(SwipeAction.OPEN, swipeAction(open, false, open))
            assertEquals(SwipeAction.CLOSE, swipeAction(open, true, close))
            assertEquals(SwipeAction.NONE, swipeAction(open, false, close))
            assertEquals(SwipeAction.NONE, swipeAction(open, true, open))
        }
    }

    @Test fun emptyHomeHintMatchesTheConfiguredDrawerGesture() {
        assertEquals("swipe up to open apps", drawerHint(DrawerGesture.UP))
        assertEquals("swipe down to open apps", drawerHint(DrawerGesture.DOWN))
        assertEquals("swipe left to open apps", drawerHint(DrawerGesture.LEFT))
        assertEquals("swipe right to open apps", drawerHint(DrawerGesture.RIGHT))
    }

    @Test fun pagesUseThePerpendicularAxisOnHomeAndInDrawer() {
        listOf(false, true).forEach { drawer ->
            listOf(DrawerGesture.UP, DrawerGesture.DOWN).forEach { gesture ->
                assertEquals(SwipeAction.NEXT, swipeAction(gesture, drawer, DrawerGesture.LEFT))
                assertEquals(SwipeAction.PREVIOUS, swipeAction(gesture, drawer, DrawerGesture.RIGHT))
            }
            listOf(DrawerGesture.LEFT, DrawerGesture.RIGHT).forEach { gesture ->
                assertEquals(SwipeAction.NEXT, swipeAction(gesture, drawer, DrawerGesture.UP))
                assertEquals(SwipeAction.PREVIOUS, swipeAction(gesture, drawer, DrawerGesture.DOWN))
            }
        }
    }
}
