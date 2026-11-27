package vg.nat.rover

import android.content.pm.LauncherApps
import android.os.Process
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.test.platform.app.InstrumentationRegistry
import java.time.Instant
import java.time.ZoneId
import java.util.Locale
import org.junit.Assert.assertEquals
import org.junit.Assume.assumeTrue
import org.junit.Rule
import org.junit.Test

class HomeAlignmentTest {
    @get:Rule val compose = createComposeRule()

    @Test fun rightSideAlignsPinLabelsAtTheirRightEdges() = assertPinAlignment("right")
    @Test fun leftSideAlignsPinLabelsAtTheirLeftEdges() = assertPinAlignment("left")
    @Test fun centerSideCentersPinLabels() = assertPinAlignment("center")

    private fun assertPinAlignment(side: String) {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val apps = context.getSystemService(LauncherApps::class.java).getActivityList(null, Process.myUserHandle()).take(2)
        assumeTrue("This device needs two launchable apps", apps.size == 2)
        val settings = AppSettings(side = side, widgetEnabled = false, pinnedPages = listOf(apps.map { it.key() }),
            labels = mapOf(apps[0].key() to "A", apps[1].key() to "Longer name"))
        compose.setContent { HomeWithWidget(settings, 0, apps, StatusState(0), {}, {}, {}) }
        val first = compose.onNodeWithText("A").getUnclippedBoundsInRoot()
        val second = compose.onNodeWithText("Longer name").getUnclippedBoundsInRoot()
        val firstEdge = when (side) { "right" -> first.right; "center" -> (first.left + first.right) / 2; else -> first.left }
        val secondEdge = when (side) { "right" -> second.right; "center" -> (second.left + second.right) / 2; else -> second.left }
        assertEquals(firstEdge.value, secondEdge.value, 1f)
    }

    @Test fun rightSideAlignsWidgetTextAtTheRightEdge() = assertWidgetAlignment("right")
    @Test fun leftSideAlignsWidgetTextAtTheLeftEdge() = assertWidgetAlignment("left")
    @Test fun centerSideCentersWidgetText() = assertWidgetAlignment("center")

    private fun assertWidgetAlignment(side: String) {
        val state = StatusState(Instant.parse("2026-11-27T18:05:00Z").toEpochMilli())
        state.updateBattery(42, 100)
        val settings = AppSettings(side = side, widgetClockSizeSp = 64, widgetDetailsSizeSp = 16)
        val time = formatStatus(settings.status.copy(items = listOf("clock")), Instant.ofEpochMilli(state.minuteMillis),
            ZoneId.systemDefault(), Locale.getDefault(), state.battery)
        compose.setContent { HomeWithWidget(settings, 0, emptyList(), state, {}, {}, {}) }
        val clock = compose.onNodeWithText(time).getUnclippedBoundsInRoot()
        val battery = compose.onNodeWithText("42%").getUnclippedBoundsInRoot()
        val clockEdge = when (side) { "right" -> clock.right; "center" -> (clock.left + clock.right) / 2; else -> clock.left }
        val batteryEdge = when (side) { "right" -> battery.right; "center" -> (battery.left + battery.right) / 2; else -> battery.left }
        assertEquals(clockEdge.value, batteryEdge.value, 1f)
    }
}
