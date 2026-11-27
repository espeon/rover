package vg.nat.rover

import android.content.pm.LauncherApps
import android.os.Process
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.background
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.unit.dp
import org.junit.Assert.assertEquals
import androidx.test.platform.app.InstrumentationRegistry
import java.time.Instant
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Rule
import org.junit.Test

class HomeWidgetTest {
    @get:Rule val compose = createComposeRule()

    @Test fun widgetShowsBatteryAndUpdatesOnlyWhenItChanges() {
        val state = StatusState(Instant.parse("2026-11-27T18:05:00Z").toEpochMilli())
        state.updateBattery(42, 100)
        compose.setContent { HomeWithWidget(AppSettings(), 0, emptyList(), state, {}, {}, {}) }
        compose.onNodeWithContentDescription("Date, time and battery").assertIsDisplayed()
        compose.onNodeWithText("42%").assertIsDisplayed()
        compose.runOnIdle { state.updateBattery(43, 100) }
        compose.onNodeWithText("43%").assertIsDisplayed()
        compose.onNodeWithText("42%").assertDoesNotExist()
    }

    @Test fun widgetDoesNotRedrawForUnchangedMinuteOrBattery() {
        val state = StatusState(Instant.parse("2026-11-27T18:05:01Z").toEpochMilli())
        var draws = 0
        state.updateBattery(42, 100)
        compose.setContent {
            Box(Modifier.fillMaxSize().drawWithContent { draws++; drawContent() }) {
                HomeWithWidget(AppSettings(), 0, emptyList(), state, {}, {}, {})
            }
        }
        compose.waitForIdle()
        val before = draws
        compose.runOnIdle {
            state.tick(Instant.parse("2026-11-27T18:05:59Z").toEpochMilli())
            state.updateBattery(429, 1000)
        }
        compose.waitForIdle()
        assertEquals(before, draws)
    }

    @Test fun widgetAndRightPinnedAppsHaveSeparateSpace() = assertSeparateSpace("right", "auto")
    @Test fun widgetAndLeftPinnedAppsHaveSeparateSpace() = assertSeparateSpace("left", "auto")
    @Test fun widgetAndTopPinnedAppsHaveSeparateSpace() = assertSeparateSpace("top", "auto")
    @Test fun widgetAndBottomPinnedAppsHaveSeparateSpace() = assertSeparateSpace("bottom", "auto")
    @Test fun widgetAndCenteredPinnedAppsHaveSeparateSpace() = assertSeparateSpace("center", "auto")
    @Test fun defaultWidgetSitsAboveRightPinnedApps() = assertSeparateSpace("right", "top")
    @Test fun widgetCanSitBelowRightPinnedApps() = assertSeparateSpace("right", "bottom")
    @Test fun widgetCanSitOnTheRightOfRightPinnedApps() = assertSeparateSpace("right", "right")

    @Test fun widgetKeepsCenteredPinsInTheirOriginalPositionWhenThereIsRoom() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val app = context.getSystemService(LauncherApps::class.java).getActivityList(null, Process.myUserHandle()).firstOrNull()
        assumeTrue("This device needs a launchable app", app != null)
        var settings by mutableStateOf(AppSettings(side = "right", widgetEnabled = false, pinnedPages = listOf(listOf(app!!.key()))))
        compose.setContent { HomeWithWidget(settings, 0, listOf(app), StatusState(0), {}, {}, {}) }
        fun pinCenter() = compose.onNodeWithText(app.displayLabel(settings)).getUnclippedBoundsInRoot().let { (it.top + it.bottom) / 2 }
        val originalCenter = pinCenter()
        compose.runOnIdle { settings = settings.copy(widgetEnabled = true) }
        assertEquals(originalCenter.value, pinCenter().value, 1f)
    }

    @Test fun aLargeWidgetDoesNotOverlapThePins() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val apps = context.getSystemService(LauncherApps::class.java).getActivityList(null, Process.myUserHandle()).take(4)
        assumeTrue("This device needs four launchable apps", apps.size == 4)
        val defaults = AppSettings()
        val fonts = defaults.fonts + (TextElement.PINNED to defaults.fonts.getValue(TextElement.PINNED).copy(sizeSp = 40))
        val settings = defaults.copy(side = "right", widgetAlignment = "end", widgetClockSizeSp = 80,
            widgetDetailsSizeSp = 40, pinnedPages = listOf(apps.map { it.key() }), fonts = fonts)
        compose.setContent { HomeWithWidget(settings, 0, apps, StatusState(0), {}, {}, {}) }
        val widget = compose.onNodeWithContentDescription("Date, time and battery").getUnclippedBoundsInRoot()
        val firstPin = compose.onNodeWithText(apps.first().displayLabel(settings)).getUnclippedBoundsInRoot()
        assertTrue(firstPin.top >= widget.bottom)
        apps.forEach { compose.onNodeWithText(it.displayLabel(settings)).assertIsDisplayed() }
    }

    @Test fun widgetCanSitImmediatelyAboveCenteredPins() = assertAdjacentToPins("nearAbove")
    @Test fun widgetCanSitImmediatelyBelowCenteredPins() = assertAdjacentToPins("nearBelow")

    private fun assertAdjacentToPins(placement: String) {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val app = context.getSystemService(LauncherApps::class.java).getActivityList(null, Process.myUserHandle()).firstOrNull()
        assumeTrue("This device needs a launchable app", app != null)
        var settings by mutableStateOf(AppSettings(side = "right", widgetEnabled = false, pinnedPages = listOf(listOf(app!!.key()))))
        compose.setContent { HomeWithWidget(settings, 0, listOf(app), StatusState(0), {}, {}, {}) }
        fun pin() = compose.onNodeWithText(app.displayLabel(settings)).getUnclippedBoundsInRoot()
        val original = pin()
        compose.runOnIdle { settings = settings.copy(widgetEnabled = true, widgetPlacement = placement, widgetAlignment = "end") }
        val widget = compose.onNodeWithContentDescription("Date, time and battery").getUnclippedBoundsInRoot()
        val pin = pin()
        assertEquals(original.top.value, pin.top.value, 1f)
        val gap = if (placement == "nearAbove") pin.top - widget.bottom else widget.top - pin.bottom
        assertTrue(gap >= 0.dp && gap <= 32.dp)
    }

    @Test fun nearbyWidgetMovesStartAlignedPinsOnlyWhenNeeded() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val app = context.getSystemService(LauncherApps::class.java).getActivityList(null, Process.myUserHandle()).firstOrNull()
        assumeTrue("This device needs a launchable app", app != null)
        val settings = AppSettings(side = "right", alignment = "start", widgetPlacement = "nearAbove",
            pinnedPages = listOf(listOf(app!!.key())))
        compose.setContent { HomeWithWidget(settings, 0, listOf(app), StatusState(0), {}, {}, {}) }
        val widget = compose.onNodeWithContentDescription("Date, time and battery").getUnclippedBoundsInRoot()
        val pin = compose.onNodeWithText(app.displayLabel(settings)).getUnclippedBoundsInRoot()
        assertTrue(widget.bottom <= pin.top)
    }

    @Test fun adjacentWidgetKeepsTheSameStartPaddingAsTheTopPlacement() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val app = context.getSystemService(LauncherApps::class.java).getActivityList(null, Process.myUserHandle()).firstOrNull()
        assumeTrue("This device needs a launchable app", app != null)
        val state = StatusState(Instant.parse("2026-11-27T18:05:00Z").toEpochMilli())
        val time = formatStatus(StatusOptions(items = listOf("clock")), Instant.ofEpochMilli(state.minuteMillis),
            java.time.ZoneId.systemDefault(), java.util.Locale.getDefault(), null)
        var settings by mutableStateOf(AppSettings(side = "left", widgetPlacement = "top", widgetAlignment = "start",
            widgetBackground = "none", widgetClockSizeSp = 64, widgetDetailsSizeSp = 24, pinnedPages = listOf(listOf(app!!.key()))))
        compose.setContent { HomeWithWidget(settings, 0, listOf(app), state, {}, {}, {}) }
        val originalLeft = compose.onNodeWithText(time).getUnclippedBoundsInRoot().left
        compose.runOnIdle { settings = settings.copy(widgetPlacement = "nearAbove") }
        val adjacentLeft = compose.onNodeWithText(time).getUnclippedBoundsInRoot().left
        assertEquals(originalLeft.value, adjacentLeft.value, 1f)
    }

    @Test fun nearbyWidgetStaysClearOfPageDots() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val apps = context.getSystemService(LauncherApps::class.java).getActivityList(null, Process.myUserHandle()).take(6)
        assumeTrue("This device needs six launchable apps", apps.size == 6)
        val settings = AppSettings(side = "right", alignment = "end", widgetPlacement = "nearBelow", itemsPerPage = 2,
            pinnedPages = apps.map { it.key() }.chunked(2))
        compose.setContent { HomeWithWidget(settings, 0, apps, StatusState(0), {}, {}, {}) }
        val pin = compose.onNodeWithText(apps[1].displayLabel(settings)).getUnclippedBoundsInRoot()
        val widget = compose.onNodeWithContentDescription("Date, time and battery").getUnclippedBoundsInRoot()
        val dots = compose.onNodeWithContentDescription("Page 1 of 3").getUnclippedBoundsInRoot()
        assertTrue(pin.bottom <= widget.top)
        assertTrue(widget.bottom <= dots.top)
    }

    private fun assertSeparateSpace(side: String, placement: String) {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val app = context.getSystemService(LauncherApps::class.java).getActivityList(null, Process.myUserHandle()).firstOrNull()
        assumeTrue("This device needs a launchable app", app != null)
        val settings = AppSettings(side = side, widgetPlacement = placement, pinnedPages = listOf(listOf(app!!.key())))
        compose.setContent { HomeWithWidget(settings, 0, listOf(app), StatusState(0), {}, {}, {}) }
        val widget = compose.onNodeWithContentDescription("Date, time and battery").getUnclippedBoundsInRoot()
        val pin = compose.onNodeWithText(app.displayLabel(settings)).getUnclippedBoundsInRoot()
        val position = if (placement != "auto") placement else when (side) {
            "right" -> "left"; "top" -> "bottom"; "bottom" -> "top"; else -> "right"
        }
        assertTrue(when (position) {
            "left" -> widget.right <= pin.left
            "top" -> widget.bottom <= pin.top
            "bottom" -> pin.bottom <= widget.top
            else -> pin.right <= widget.left
        })
    }

    @Test fun transparentWidgetShowsTheBackgroundBehindIt() {
        var settings by mutableStateOf(AppSettings())
        compose.setContent {
            Box(Modifier.fillMaxSize().background(Color.Red)) {
                HomeWithWidget(settings, 0, emptyList(), StatusState(0), {}, {}, {})
            }
        }
        val widget = compose.onNodeWithContentDescription("Date, time and battery")
        val solid = widget.captureToImage().toPixelMap()
        compose.runOnIdle { settings = settings.copy(widgetBackground = "none") }
        val transparent = widget.captureToImage().toPixelMap()
        val x = solid.width - 30
        val y = solid.height / 2
        assertEquals(Color.White, solid[x, y])
        assertEquals(Color.Red, transparent[x, y])
    }

    @Test fun widgetTextSizesChangeIndependently() {
        val state = StatusState(Instant.parse("2026-11-27T18:05:00Z").toEpochMilli())
        state.updateBattery(42, 100)
        val time = formatStatus(StatusOptions(items = listOf("clock")), Instant.ofEpochMilli(state.minuteMillis),
            java.time.ZoneId.systemDefault(), java.util.Locale.getDefault(), state.battery)
        var settings by mutableStateOf(AppSettings())
        compose.setContent { HomeWithWidget(settings, 0, emptyList(), state, {}, {}, {}) }
        fun height(text: String) = compose.onNodeWithText(text).getUnclippedBoundsInRoot().let { it.bottom - it.top }
        val clockBefore = height(time)
        val batteryBefore = height("42%")
        compose.runOnIdle { settings = settings.copy(widgetClockSizeSp = 48) }
        assertTrue(height(time) > clockBefore)
        assertEquals(batteryBefore.value, height("42%").value, 0.01f)
        compose.runOnIdle { settings = settings.copy(widgetDetailsSizeSp = 24) }
        assertTrue(height("42%") > batteryBefore)
    }

    @Test fun widgetAlignmentMovesItAlongItsEdge() {
        var settings by mutableStateOf(AppSettings(widgetAlignment = "start"))
        compose.setContent { HomeWithWidget(settings, 0, emptyList(), StatusState(0), {}, {}, {}) }
        val widget = compose.onNodeWithContentDescription("Date, time and battery")
        val left = widget.getUnclippedBoundsInRoot().left
        compose.runOnIdle { settings = settings.copy(widgetAlignment = "end") }
        assertTrue(widget.getUnclippedBoundsInRoot().left > left)
    }

    @Test fun hidingTheWidgetLeavesThePinnedAppAvailable() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val app = context.getSystemService(LauncherApps::class.java).getActivityList(null, Process.myUserHandle()).firstOrNull()
        assumeTrue("This device needs a launchable app", app != null)
        val settings = AppSettings(widgetEnabled = false, pinnedPages = listOf(listOf(app!!.key())))
        compose.setContent { HomeWithWidget(settings, 0, listOf(app), StatusState(0), {}, {}, {}) }
        compose.onNodeWithContentDescription("Date, time and battery").assertDoesNotExist()
        compose.onNodeWithText(app.displayLabel(settings)).assertIsDisplayed()
    }
}
