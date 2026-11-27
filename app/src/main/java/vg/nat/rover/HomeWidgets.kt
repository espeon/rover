package vg.nat.rover

import android.content.pm.LauncherActivityInfo
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.SubcomposeLayout
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.IntOffset
import java.time.Instant
import java.time.ZoneId

internal val WidgetHorizontalPadding = 16.dp

@Composable
internal fun HomeWithWidget(settings: AppSettings, page: Int, apps: List<LauncherActivityInfo>, state: StatusState,
    onPage: (Int) -> Unit, onLaunch: (LauncherActivityInfo) -> Unit, onMenu: (LauncherActivityInfo) -> Unit) {
    @Composable fun Pins() = Home(settings.pinnedPages, page, apps, settings, onPage, onLaunch, onMenu)
    if (!settings.widgetEnabled) {
        Pins()
    } else {
        val placement = if (settings.widgetPlacement != "auto") settings.widgetPlacement else when (settings.side) {
            "right" -> "left"; "top" -> "bottom"; "bottom" -> "top"; else -> "right"
        }
        if (placement == "nearAbove" || placement == "nearBelow") {
            Home(settings.pinnedPages, page, apps, settings, onPage, onLaunch, onMenu,
                adjacentWidget = { DateTimeBatteryWidget(settings, state) }, widgetAbove = placement == "nearAbove")
        } else if (placement == "top" || placement == "bottom") {
            SubcomposeLayout(Modifier.fillMaxSize()) { constraints ->
                val widget = subcompose("widget") { DateTimeBatteryWidget(settings, state) }.single()
                    .measure(constraints.copy(minWidth = 0, minHeight = 0))
                val pinsHeight = (constraints.maxHeight - widget.height).coerceAtLeast(0)
                val offset = if (settings.alignment == "center" && settings.side != "top" && settings.side != "bottom") {
                    IntOffset(0, if (placement == "top") -widget.height / 2 else widget.height / 2)
                } else IntOffset.Zero
                val pins = subcompose("pins") {
                    Home(settings.pinnedPages, page, apps, settings, onPage, onLaunch, onMenu, offset)
                }.single().measure(Constraints.fixed(constraints.maxWidth, pinsHeight))
                layout(constraints.maxWidth, constraints.maxHeight) {
                    val widgetX = when (settings.widgetAlignment) {
                        "start" -> 0
                        "end" -> constraints.maxWidth - widget.width
                        else -> (constraints.maxWidth - widget.width) / 2
                    }
                    pins.placeRelative(0, if (placement == "top") widget.height else 0)
                    widget.placeRelative(widgetX, if (placement == "top") 0 else pinsHeight)
                }
            }
        } else {
            val alignment = when (settings.widgetAlignment) {
                "start" -> Alignment.TopCenter; "end" -> Alignment.BottomCenter; else -> Alignment.Center
            }
            BoxWithConstraints(Modifier.fillMaxSize()) {
                val maxWidgetWidth = minOf(maxWidth / 2, 320.dp)
                Row(Modifier.fillMaxSize()) {
                    if (placement == "right") Box(Modifier.weight(1f).fillMaxHeight()) { Pins() }
                    Box(Modifier.widthIn(max = maxWidgetWidth).fillMaxHeight(), contentAlignment = alignment) { DateTimeBatteryWidget(settings, state) }
                    if (placement == "left") Box(Modifier.weight(1f).fillMaxHeight()) { Pins() }
                }
            }
        }
    }
}

@Composable
private fun DateTimeBatteryWidget(settings: AppSettings, state: StatusState) {
    val palette = LocalPalette.current
    val locale = LocalConfiguration.current.locales[0]
    val instant = Instant.ofEpochMilli(state.minuteMillis)
    val zone = ZoneId.systemDefault()
    val clock = formatStatus(settings.status.copy(items = listOf("clock")), instant, zone, locale, state.battery)
    val date = formatStatus(settings.status.copy(items = listOf("date")), instant, zone, locale, state.battery)
    val spec = settings.fonts.getValue(TextElement.STATUS)
    val panel = RoundedCornerShape(14.dp)
    val background = if (settings.widgetBackground == "solid") {
        Modifier.clip(panel).background(palette.background).border(1.dp, palette.foreground, panel)
    } else Modifier
    Column(Modifier.widthIn(max = 320.dp).padding(horizontal = WidgetHorizontalPadding, vertical = 8.dp).then(background)
        .semantics { contentDescription = "Date, time and battery" }.padding(horizontal = WidgetHorizontalPadding, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp), horizontalAlignment = pinnedTextAlignment(settings.side)) {
        BasicText(applyTextCase(clock, spec.letterCase, locale), maxLines = 1, overflow = TextOverflow.Ellipsis,
            style = roverTextStyle(spec, palette.foreground).copy(fontSize = settings.widgetClockSizeSp.sp))
        BasicText(applyTextCase(date, spec.letterCase, locale), maxLines = 1, overflow = TextOverflow.Ellipsis,
            style = roverTextStyle(spec, palette.foreground).copy(fontSize = settings.widgetDetailsSizeSp.sp))
        state.battery?.let { percent ->
            BasicText("$percent%", maxLines = 1, style = roverTextStyle(spec, palette.foreground).copy(fontSize = settings.widgetDetailsSizeSp.sp))
        }
    }
}
