package vg.nat.rover

import android.content.pm.LauncherActivityInfo
import android.graphics.Bitmap
import android.graphics.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

internal const val COLUMNS = 4
internal const val ROWS = 5
internal const val PAGE_SIZE = COLUMNS * ROWS

internal fun LauncherActivityInfo.key(): String = componentName.flattenToString()
internal fun LauncherActivityInfo.displayLabel(settings: AppSettings): String = settings.labels[key()] ?: label.toString()

@Composable
internal fun Home(pages: List<List<String>>, currentPage: Int, apps: List<LauncherActivityInfo>, settings: AppSettings,
    onPage: (Int) -> Unit, onLaunch: (LauncherActivityInfo) -> Unit, onMenu: (LauncherActivityInfo) -> Unit) {
    val appsByKey = remember(apps) { apps.associateBy { it.key() } }
    val page = pages.getOrElse(currentPage) { emptyList() }
    Box(Modifier.fillMaxSize()) {
        val placement = when (settings.side) {
            "right" -> when (settings.alignment) { "start" -> Alignment.TopEnd; "end" -> Alignment.BottomEnd; else -> Alignment.CenterEnd }
            "top" -> when (settings.alignment) { "start" -> Alignment.TopStart; "end" -> Alignment.TopEnd; else -> Alignment.TopCenter }
            "bottom" -> when (settings.alignment) { "start" -> Alignment.BottomStart; "end" -> Alignment.BottomEnd; else -> Alignment.BottomCenter }
            "center" -> when (settings.alignment) { "start" -> Alignment.TopCenter; "end" -> Alignment.BottomCenter; else -> Alignment.Center }
            else -> when (settings.alignment) { "start" -> Alignment.TopStart; "end" -> Alignment.BottomStart; else -> Alignment.CenterStart }
        }
        val visible = page.mapNotNull { appsByKey[it] }
        val bottomPadding = if (pages.size > 1) 72.dp else 32.dp
        if (settings.side == "top" || settings.side == "bottom") {
            Row(Modifier.align(placement).padding(start = 32.dp, end = 32.dp, top = 32.dp, bottom = bottomPadding), horizontalArrangement = Arrangement.spacedBy(24.dp)) {
                visible.forEach { app -> PinnedLabel(app, settings, onLaunch, onMenu, Modifier.weight(1f, fill = false)) }
            }
        } else {
            Column(Modifier.align(placement).padding(start = 32.dp, end = 32.dp, top = 32.dp, bottom = bottomPadding), verticalArrangement = Arrangement.spacedBy(24.dp)) {
                visible.forEach { app -> PinnedLabel(app, settings, onLaunch, onMenu) }
            }
        }
        if (pages.size > 1) {
            Row(Modifier.align(Alignment.BottomCenter).padding(16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                pages.indices.forEach { index ->
                    Canvas(Modifier.size(48.dp).clip(CircleShape).pressable { onPage(index) }
                        .semantics { contentDescription = "Page ${index + 1} of ${pages.size}"; selected = index == currentPage }) {
                        drawCircle(Color.Black, radius = if (index == currentPage) 4.dp.toPx() else 3.dp.toPx())
                    }
                }
            }
        }
        if (pages.all { it.isEmpty() }) {
            BasicText("swipe up to open apps", Modifier.align(Alignment.Center),
                style = TextStyle(color = Color.Black, fontSize = 18.sp))
        }
    }
}

@Composable
private fun PinnedLabel(app: LauncherActivityInfo, settings: AppSettings, onLaunch: (LauncherActivityInfo) -> Unit,
    onMenu: (LauncherActivityInfo) -> Unit, modifier: Modifier = Modifier) {
    BasicText(app.displayLabel(settings), modifier.clip(RoundedCornerShape(4.dp))
        .pressable(onLongClick = { onMenu(app) }) { onLaunch(app) }.padding(vertical = 4.dp),
        maxLines = 1, overflow = TextOverflow.Ellipsis,
        style = TextStyle(color = Color.Black, fontSize = 28.sp))
}

@Composable
internal fun Drawer(apps: List<LauncherActivityInfo>, page: Int, settings: AppSettings,
    onLaunch: (LauncherActivityInfo) -> Unit, onMenu: (LauncherActivityInfo) -> Unit, onHidden: () -> Unit) {
    val visibleApps = apps.drop(page * PAGE_SIZE).take(PAGE_SIZE)
    Column(Modifier.fillMaxSize().padding(horizontal = 24.dp, vertical = 20.dp)) {
        Row(Modifier.fillMaxWidth().padding(bottom = 8.dp), verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween) {
            BasicText("Apps", Modifier.padding(start = 4.dp),
                style = TextStyle(color = Color.Black, fontSize = 20.sp, fontWeight = FontWeight.Medium))
            if (settings.hidden.isNotEmpty()) {
                BasicText("Hidden apps", Modifier.clip(RoundedCornerShape(6.dp)).pressable { onHidden() }.padding(12.dp),
                    style = TextStyle(color = Color.Black, fontSize = 16.sp))
            }
        }
        if (apps.isEmpty()) {
            Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                BasicText("No visible apps. Open Hidden apps to restore them.", style = TextStyle(color = Color.Black, fontSize = 18.sp))
            }
        } else Column(Modifier.weight(1f), verticalArrangement = Arrangement.SpaceEvenly) {
            repeat(ROWS) { row ->
                Row(Modifier.fillMaxWidth().weight(1f), horizontalArrangement = Arrangement.SpaceEvenly) {
                    repeat(COLUMNS) { column ->
                        val app = visibleApps.getOrNull(row * COLUMNS + column)
                        Box(Modifier.weight(1f).fillMaxHeight(), contentAlignment = Alignment.Center) {
                            if (app != null) AppCell(app, settings, onLaunch, onMenu)
                        }
                    }
                }
            }
        }
        BasicText("${page + 1} / ${pageCount(apps.size, PAGE_SIZE)}", Modifier.fillMaxWidth(),
            style = TextStyle(color = Color.Black, fontSize = 16.sp, textAlign = TextAlign.Center))
    }
}

@Composable
private fun AppCell(app: LauncherActivityInfo, settings: AppSettings, onLaunch: (LauncherActivityInfo) -> Unit,
    onMenu: (LauncherActivityInfo) -> Unit) {
    val icon = remember(app) {
        runCatching {
            val drawable = app.getBadgedIcon(0)
            val bitmap = Bitmap.createBitmap(112, 112, Bitmap.Config.ARGB_8888)
            drawable.setBounds(0, 0, bitmap.width, bitmap.height)
            drawable.draw(Canvas(bitmap))
            bitmap.asImageBitmap()
        }.getOrNull()
    }
    Column(
        Modifier.fillMaxSize().clip(RoundedCornerShape(8.dp))
            .pressable(onLongClick = { onMenu(app) }) { onLaunch(app) }.padding(4.dp),
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center
    ) {
        if (icon != null) Image(icon, contentDescription = null, Modifier.size(56.dp).aspectRatio(1f))
        BasicText(app.displayLabel(settings), Modifier.fillMaxWidth(), maxLines = 1, overflow = TextOverflow.Ellipsis,
            style = TextStyle(color = Color.Black, fontSize = 16.sp, textAlign = TextAlign.Center))
    }
}

@Composable
internal fun ActionOverlay(title: String, actions: List<Pair<String, () -> Unit>>, onDismiss: () -> Unit) {
    Box(Modifier.fillMaxSize().clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) { onDismiss() },
        contentAlignment = Alignment.Center) {
        val panel = RoundedCornerShape(14.dp)
        Column(Modifier.testTag("menu-panel").fillMaxWidth(0.8f).clip(panel).background(Color.White).border(1.dp, Color.Black, panel)
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {}) {
            BasicText(title, Modifier.padding(horizontal = 16.dp, vertical = 12.dp), maxLines = 1, overflow = TextOverflow.Ellipsis,
                style = TextStyle(color = Color.Black, fontSize = 20.sp, fontWeight = FontWeight.Medium, letterSpacing = (-0.2).sp))
            Box(Modifier.fillMaxWidth().height(1.dp).background(Color.Black))
            Column(Modifier.padding(horizontal = 8.dp, vertical = 4.dp)) {
                actions.forEach { (label, action) ->
                    Box(Modifier.fillMaxWidth().heightIn(min = 48.dp).clip(RoundedCornerShape(6.dp)).pressable { action() }
                        .padding(horizontal = 8.dp, vertical = 6.dp), contentAlignment = Alignment.CenterStart) {
                        BasicText(label, style = TextStyle(color = Color.Black, fontSize = 18.sp), maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
            }
        }
    }
}

@Composable
internal fun RenameOverlay(initial: String, onSave: (String) -> Unit, onDismiss: () -> Unit) {
    var value by remember(initial) { mutableStateOf(initial) }
    val requester = remember { FocusRequester() }
    val keyboard = LocalSoftwareKeyboardController.current
    LaunchedEffect(Unit) { requester.requestFocus(); keyboard?.show() }
    Box(Modifier.fillMaxSize().clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) { onDismiss() },
        contentAlignment = Alignment.TopCenter) {
        val panel = RoundedCornerShape(14.dp)
        Column(Modifier.padding(top = 48.dp).widthIn(max = 360.dp).fillMaxWidth(0.95f).clip(panel).background(Color.White).border(1.dp, Color.Black, panel)
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {}.padding(16.dp)) {
            BasicText("Rename app", style = TextStyle(color = Color.Black, fontSize = 20.sp, fontWeight = FontWeight.Medium))
            BasicTextField(value, { value = it }, Modifier.fillMaxWidth().padding(vertical = 16.dp).border(1.dp, Color.Black)
                .padding(8.dp).focusRequester(requester), singleLine = true, cursorBrush = SolidColor(Color.Transparent),
                textStyle = TextStyle(color = Color.Black, fontSize = 18.sp),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                keyboardActions = KeyboardActions(onDone = { onSave(value.trim()) }))
            Row(horizontalArrangement = Arrangement.spacedBy(24.dp)) {
                BasicText("Save", Modifier.clip(RoundedCornerShape(6.dp)).pressable { onSave(value.trim()) }.padding(12.dp),
                    style = TextStyle(color = Color.Black, fontSize = 18.sp, fontWeight = FontWeight.Medium))
                BasicText("Cancel", Modifier.clip(RoundedCornerShape(6.dp)).pressable { onDismiss() }.padding(12.dp),
                    style = TextStyle(color = Color.Black, fontSize = 18.sp))
            }
        }
    }
}
