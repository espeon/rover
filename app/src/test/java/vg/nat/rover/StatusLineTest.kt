package vg.nat.rover

import java.time.Instant
import java.time.ZoneId
import java.util.Locale
import org.junit.Assert.assertEquals
import org.junit.Test

class StatusLineTest {
    @Test fun timeAndBatteryAreObservedOnlyWhenVisibleFeaturesNeedThem() {
        val widget = AppSettings(widgetEnabled = true, status = StatusOptions(enabled = false))
        assertEquals(true, needsTimeUpdates(widget))
        assertEquals(true, needsBatteryUpdates(widget))
        val dateOnly = widget.copy(widgetEnabled = false, status = StatusOptions(enabled = true, items = listOf("date")))
        assertEquals(true, needsTimeUpdates(dateOnly))
        assertEquals(false, needsBatteryUpdates(dateOnly))
        val batteryOnly = dateOnly.copy(status = StatusOptions(enabled = true, items = listOf("battery")))
        assertEquals(false, needsTimeUpdates(batteryOnly))
        assertEquals(true, needsBatteryUpdates(batteryOnly))
        val hidden = batteryOnly.copy(status = StatusOptions(enabled = false))
        assertEquals(false, needsTimeUpdates(hidden))
        assertEquals(false, needsBatteryUpdates(hidden))
    }
    @Test fun formatsItemsInTheConfiguredOrder() {
        val status = StatusOptions(enabled = true, items = listOf("battery", "clock", "date"),
            clockPattern = "HH:mm", datePattern = "yyyy-MM-dd", separator = " | ")
        val time = Instant.parse("2026-11-27T18:05:00Z")
        assertEquals("42% | 12:05 | 2026-11-27", formatStatus(status, time, ZoneId.of("America/Chicago"), Locale.US, 42))
    }

    @Test fun invalidPatternsFallBackWithoutCrashing() {
        val status = StatusOptions(enabled = true, items = listOf("clock", "date"), clockPattern = "'", datePattern = "'")
        val time = Instant.parse("2026-11-27T18:05:00Z")
        assertEquals("18:05  ·  Fri 27 Nov", formatStatus(status, time, ZoneId.of("UTC"), Locale.US, null))
    }

    @Test fun missingBatteryIsOmittedAndPercentChangesAreIntegerBased() {
        val status = StatusOptions(enabled = true, items = listOf("battery"))
        assertEquals("", formatStatus(status, Instant.EPOCH, ZoneId.of("UTC"), Locale.US, null))
        assertEquals(42, batteryPercent(425, 1000))
        assertEquals(null, batteryPercent(-1, 100))
        assertEquals(null, batteryPercent(1, 0))
    }
}
