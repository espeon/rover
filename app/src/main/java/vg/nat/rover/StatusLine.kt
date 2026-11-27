package vg.nat.rover

import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.ui.unit.dp
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

internal data class StatusOptions(
    val enabled: Boolean = false,
    val position: String = "top",
    val alignment: String = "start",
    val items: List<String> = listOf("clock", "date", "battery"),
    val clockPattern: String = "HH:mm",
    val datePattern: String = "EEE d MMM",
    val separator: String = "  ·  "
)

internal fun needsTimeUpdates(settings: AppSettings): Boolean =
    settings.widgetEnabled || settings.status.enabled && settings.status.items.any { it == "clock" || it == "date" }

internal fun needsBatteryUpdates(settings: AppSettings): Boolean =
    settings.widgetEnabled || settings.status.enabled && "battery" in settings.status.items

internal fun batteryPercent(level: Int, scale: Int): Int? =
    if (level < 0 || scale <= 0) null else (level.toLong() * 100 / scale).toInt().coerceIn(0, 100)

internal fun formatStatus(options: StatusOptions, time: Instant, zone: ZoneId, locale: Locale, battery: Int?): String {
    fun formatted(pattern: String, fallback: String): String {
        val formatter = try { DateTimeFormatter.ofPattern(pattern, locale) } catch (_: IllegalArgumentException) {
            DateTimeFormatter.ofPattern(fallback, locale)
        }
        return formatter.format(time.atZone(zone))
    }
    return options.items.mapNotNull { item ->
        when (item) {
            "clock" -> formatted(options.clockPattern, "HH:mm")
            "date" -> formatted(options.datePattern, "EEE d MMM")
            "battery" -> battery?.let { "$it%" }
            else -> null
        }
    }.joinToString(options.separator)
}

internal class StatusState(nowMillis: Long) {
    var minuteMillis by androidx.compose.runtime.mutableLongStateOf(nowMillis / 60_000 * 60_000)
        private set
    var battery by androidx.compose.runtime.mutableStateOf<Int?>(null)
        private set

    fun readBattery(context: android.content.Context) {
        val initial = context.registerReceiver(null, android.content.IntentFilter(android.content.Intent.ACTION_BATTERY_CHANGED),
            android.content.Context.RECEIVER_NOT_EXPORTED) ?: return
        updateBattery(initial.getIntExtra(android.os.BatteryManager.EXTRA_LEVEL, -1), initial.getIntExtra(android.os.BatteryManager.EXTRA_SCALE, -1))
    }

    fun tick(nowMillis: Long) { minuteMillis = nowMillis / 60_000 * 60_000 }
    fun updateBattery(level: Int, scale: Int) { batteryPercent(level, scale)?.let { battery = it } }
}

@androidx.compose.runtime.Composable
internal fun StatusView(settings: AppSettings, state: StatusState) {
    val palette = LocalPalette.current
    val locale = androidx.compose.ui.platform.LocalConfiguration.current.locales[0]
    val text = formatStatus(settings.status, Instant.ofEpochMilli(state.minuteMillis), ZoneId.systemDefault(), locale, state.battery)
    val spec = settings.fonts.getValue(TextElement.STATUS)
    val align = when (settings.status.alignment) {
        "center" -> androidx.compose.ui.text.style.TextAlign.Center
        "end" -> androidx.compose.ui.text.style.TextAlign.End
        else -> androidx.compose.ui.text.style.TextAlign.Start
    }
    androidx.compose.foundation.text.BasicText(applyTextCase(text, spec.letterCase, locale),
        androidx.compose.ui.Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 8.dp),
        maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
        style = roverTextStyle(spec, palette.foreground, align))
}
