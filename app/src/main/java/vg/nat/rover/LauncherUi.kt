package vg.nat.rover

import android.content.pm.LauncherActivityInfo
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
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.imeAnimationTarget
import androidx.compose.foundation.layout.width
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
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.layout.SubcomposeLayout
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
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
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection

internal fun LauncherActivityInfo.key(): String = componentName.flattenToString()
internal fun LauncherActivityInfo.displayLabel(settings: AppSettings): String = settings.labels[key()] ?: label.toString()
internal fun pinnedTextAlignment(side: String): Alignment.Horizontal = when (side) {
    "right" -> Alignment.End
    "center" -> Alignment.CenterHorizontally
    else -> Alignment.Start
}

@Composable
internal fun Home(pages: List<List<String>>, currentPage: Int, apps: List<LauncherActivityInfo>, settings: AppSettings,
    onPage: (Int) -> Unit, onLaunch: (LauncherActivityInfo) -> Unit, onMenu: (LauncherActivityInfo) -> Unit,
    pinnedOffset: IntOffset = IntOffset.Zero, adjacentWidget: (@Composable () -> Unit)? = null, widgetAbove: Boolean = true) {
    val palette = LocalPalette.current
    val appsByKey = remember(apps) { apps.associateBy { it.key() } }
    val displayedPage = movePage(currentPage, 0, pages.size)
    val page = pages.getOrElse(displayedPage) { emptyList() }
    Box(Modifier.fillMaxSize()) {
        val placement = when (settings.side) {
            "right" -> when (settings.alignment) { "start" -> Alignment.TopEnd; "end" -> Alignment.BottomEnd; else -> Alignment.CenterEnd }
            "top" -> when (settings.alignment) { "start" -> Alignment.TopStart; "end" -> Alignment.TopEnd; else -> Alignment.TopCenter }
            "bottom" -> when (settings.alignment) { "start" -> Alignment.BottomStart; "end" -> Alignment.BottomEnd; else -> Alignment.BottomCenter }
            "center" -> when (settings.alignment) { "start" -> Alignment.TopCenter; "end" -> Alignment.BottomCenter; else -> Alignment.Center }
            else -> when (settings.alignment) { "start" -> Alignment.TopStart; "end" -> Alignment.BottomStart; else -> Alignment.CenterStart }
        }
        val adjustedPlacement = remember(placement, pinnedOffset) {
            if (pinnedOffset == IntOffset.Zero) placement else object : Alignment {
                override fun align(size: IntSize, space: IntSize, layoutDirection: LayoutDirection): IntOffset {
                    val original = placement.align(size, space, layoutDirection)
                    return IntOffset((original.x + pinnedOffset.x).coerceIn(0, maxOf(0, space.width - size.width)),
                        (original.y + pinnedOffset.y).coerceIn(0, maxOf(0, space.height - size.height)))
                }
            }
        }
        val visible = page.mapNotNull { appsByKey[it] }
        val edge = settings.edgePaddingDp.dp
        val bottomPadding = if (settings.pageDotsVisible && pages.size > 1) maxOf(edge, 72.dp) else edge
        @Composable fun Pins(modifier: Modifier) {
            if (settings.side == "top" || settings.side == "bottom") {
                Row(modifier.padding(start = edge, end = edge, top = edge, bottom = bottomPadding), horizontalArrangement = Arrangement.spacedBy(settings.itemSpacingDp.dp)) {
                    visible.forEach { app -> PinnedLabel(app, settings, onLaunch, onMenu, Modifier.weight(1f, fill = false)) }
                }
            } else {
                Column(modifier.padding(start = edge, end = edge, top = edge, bottom = bottomPadding),
                    verticalArrangement = Arrangement.spacedBy(settings.itemSpacingDp.dp), horizontalAlignment = pinnedTextAlignment(settings.side)) {
                    visible.forEach { app -> PinnedLabel(app, settings, onLaunch, onMenu) }
                }
            }
        }
        if (adjacentWidget == null || visible.isEmpty()) {
            Pins(Modifier.align(adjustedPlacement))
            if (adjacentWidget != null) Box(Modifier.align(if (widgetAbove) Alignment.TopCenter else Alignment.BottomCenter)) { adjacentWidget() }
        } else {
            SubcomposeLayout(Modifier.fillMaxSize()) { constraints ->
                val width = constraints.maxWidth
                val height = constraints.maxHeight
                val widget = subcompose("widget", adjacentWidget).single().measure(constraints.copy(minWidth = 0, minHeight = 0))
                val gap = 4.dp.roundToPx()
                val topInset = edge.roundToPx()
                val bottomInset = bottomPadding.roundToPx()
                val bottomLimit = if (!widgetAbove && settings.pageDotsVisible && pages.size > 1) {
                    (height - 80.dp.roundToPx()).coerceAtLeast(0)
                } else height
                val available = (bottomLimit - widget.height - gap + if (widgetAbove) topInset else bottomInset).coerceIn(0, height)
                val pins = subcompose("pins") { Pins(Modifier) }.single()
                    .measure(constraints.copy(minWidth = 0, minHeight = 0, maxHeight = available))
                val original = adjustedPlacement.align(IntSize(pins.width, pins.height), IntSize(width, height), layoutDirection)
                val maxY = (height - pins.height).coerceAtLeast(0)
                var pinY = original.y.coerceIn(0, maxY)
                var widgetY = if (widgetAbove) pinY + topInset - widget.height - gap
                    else pinY + pins.height - bottomInset + gap
                if (widgetAbove && widgetY < 0) {
                    pinY = (pinY - widgetY).coerceAtMost(maxY)
                } else if (!widgetAbove && widgetY + widget.height > bottomLimit) {
                    pinY = (pinY - (widgetY + widget.height - bottomLimit)).coerceAtLeast(0)
                }
                widgetY = if (widgetAbove) pinY + topInset - widget.height - gap
                    else pinY + pins.height - bottomInset + gap
                val innerLeft = original.x + topInset
                val innerRight = original.x + pins.width - topInset
                val widgetInset = (WidgetHorizontalPadding * 2).roundToPx()
                val widgetX = when (settings.widgetAlignment) {
                    "start" -> if (layoutDirection == LayoutDirection.Ltr) innerLeft - widgetInset else innerRight - widget.width + widgetInset
                    "end" -> if (layoutDirection == LayoutDirection.Ltr) innerRight - widget.width + widgetInset else innerLeft - widgetInset
                    else -> (innerLeft + innerRight - widget.width) / 2
                }.coerceIn(0, (width - widget.width).coerceAtLeast(0))
                layout(width, height) {
                    pins.place(original.x, pinY)
                    widget.place(widgetX, widgetY.coerceIn(0, (height - widget.height).coerceAtLeast(0)))
                }
            }
        }
        if (settings.pageDotsVisible && pages.size > 1) {
            Row(Modifier.align(Alignment.BottomCenter).padding(16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                pages.indices.forEach { index ->
                    Canvas(Modifier.size(48.dp).clip(CircleShape).pressable { onPage(index) }
                        .semantics { contentDescription = "Page ${index + 1} of ${pages.size}"; selected = index == displayedPage }) {
                        drawCircle(if (index == displayedPage) palette.accent else palette.foreground, radius = if (index == displayedPage) 4.dp.toPx() else 3.dp.toPx())
                    }
                }
            }
        }
        if (pages.all { it.isEmpty() }) {
            BasicText(drawerHint(settings.drawerGesture), Modifier.align(Alignment.Center),
                style = TextStyle(color = palette.foreground, fontSize = 18.sp))
        }
    }
}

@Composable
private fun PinnedLabel(app: LauncherActivityInfo, settings: AppSettings, onLaunch: (LauncherActivityInfo) -> Unit,
    onMenu: (LauncherActivityInfo) -> Unit, modifier: Modifier = Modifier) {
    val palette = LocalPalette.current
    val spec = settings.fonts.getValue(TextElement.PINNED)
    val overrideMode = settings.iconModes[app.key()]
    val display = if (overrideMode == "none") "text" else settings.displayModes[app.key()] ?: settings.pinnedDisplay
    val iconMode = if (display == "image") "custom" else overrideMode ?: settings.iconMode
    val icon = if (display == "text") null else appIcon(app, settings, iconMode, settings.pinnedIconSizeDp)
    val label = applyTextCase(app.displayLabel(settings), spec.letterCase, LocalConfiguration.current.locales[0])
    Row(modifier.clip(RoundedCornerShape(4.dp)).semantics {
        if (display == "icon" || display == "image") contentDescription = label
    }.pressable(onLongClick = { onMenu(app) }) { onLaunch(app) }.padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        if (icon != null) Image(icon, contentDescription = null, Modifier.size(settings.pinnedIconSizeDp.dp))
        if (display == "text" || display == "iconText" || icon == null) {
            BasicText(label, maxLines = 1, overflow = TextOverflow.Ellipsis, style = roverTextStyle(spec, palette.foreground))
        }
    }
}

@Composable
private fun appIcon(app: LauncherActivityInfo, settings: AppSettings, mode: String, sizeDp: Int): androidx.compose.ui.graphics.ImageBitmap? {
    val application = LocalContext.current.applicationContext as RoverApplication
    val size = with(LocalDensity.current) { sizeDp.dp.roundToPx() }.coerceAtLeast(1)
    val image = settings.customImages[app.key()]
    val file = image?.let(application.assets::resolve)
    val assetVersion = if (file?.isFile == true) file.lastModified() else 0L
    val tint = when (settings.iconTint) {
        "accent" -> LocalPalette.current.accent.toArgb()
        "foreground" -> LocalPalette.current.foreground.toArgb()
        else -> android.graphics.Color.parseColor(settings.iconTint)
    }
    return remember(app, mode, settings.monochromeFallback, tint, size, image, assetVersion) {
        runCatching { application.icons.load(app, mode, settings.monochromeFallback, tint, size, image)?.asImageBitmap() }.getOrNull()
    }
}

@Composable
internal fun Drawer(apps: List<LauncherActivityInfo>, page: Int, settings: AppSettings, query: String,
    onQuery: (String) -> Unit, onLaunch: (LauncherActivityInfo) -> Unit, onMenu: (LauncherActivityInfo) -> Unit,
    onHidden: () -> Unit, onPage: (Int) -> Unit) {
    val palette = LocalPalette.current
    val pageSize = settings.columns * settings.rows
    val visibleApps = apps.drop(page * pageSize).take(pageSize)
    val locale = LocalConfiguration.current.locales[0]
    val letters = remember(apps, settings.labels, pageSize, locale) { letterPages(apps.map { it.displayLabel(settings) }, pageSize, locale) }
    val density = LocalDensity.current
    val keyboardTarget = if (settings.search.position == "bottom") with(density) { WindowInsets.imeAnimationTarget.getBottom(density).toDp() } else 0.dp
    Column(Modifier.fillMaxSize().padding(horizontal = 24.dp, vertical = 20.dp).padding(bottom = keyboardTarget)) {
        Row(Modifier.fillMaxWidth().padding(bottom = 8.dp), verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween) {
            BasicText("Apps", Modifier.padding(start = 4.dp),
                style = TextStyle(color = palette.foreground, fontSize = 20.sp, fontWeight = FontWeight.Medium))
            if (settings.hidden.isNotEmpty()) {
                BasicText("Hidden apps", Modifier.clip(RoundedCornerShape(6.dp)).pressable { onHidden() }.padding(12.dp),
                    style = TextStyle(color = palette.foreground, fontSize = 16.sp))
            }
        }
        if (settings.search.enabled && settings.search.position == "top") {
            DrawerSearch(query, settings, onQuery) { apps.firstOrNull()?.let(onLaunch) }
        }
        Row(Modifier.weight(1f).fillMaxWidth()) {
            val showIndex = settings.letterIndex.enabled && query.isBlank() && letters.isNotEmpty()
            if (showIndex && settings.letterIndex.side == "left") LetterIndex(letters, settings, onPage)
            if (apps.isEmpty()) {
                Box(Modifier.weight(1f).fillMaxHeight(), contentAlignment = Alignment.Center) {
                    val message = if (query.isNotBlank()) "No apps found" else if (settings.hidden.isNotEmpty())
                        "No visible apps. Open Hidden apps to restore them." else "No apps available"
                    BasicText(message, style = TextStyle(color = palette.foreground, fontSize = 18.sp))
                }
            } else Column(Modifier.weight(1f).fillMaxHeight(), verticalArrangement = Arrangement.SpaceEvenly) {
                repeat(settings.rows) { row ->
                    Row(Modifier.fillMaxWidth().weight(1f), horizontalArrangement = Arrangement.SpaceEvenly) {
                        repeat(settings.columns) { column ->
                            val app = visibleApps.getOrNull(row * settings.columns + column)
                            Box(Modifier.weight(1f).fillMaxHeight(), contentAlignment = Alignment.Center) {
                                if (app != null) AppCell(app, settings, onLaunch, onMenu)
                            }
                        }
                    }
                }
            }
            if (showIndex && settings.letterIndex.side == "right") LetterIndex(letters, settings, onPage)
        }
        if (settings.search.enabled && settings.search.position == "bottom") {
            DrawerSearch(query, settings, onQuery) { apps.firstOrNull()?.let(onLaunch) }
        }
        when (settings.pageIndicator) {
            "text" -> BasicText("${page + 1} / ${pageCount(apps.size, pageSize)}", Modifier.fillMaxWidth(),
                style = TextStyle(color = palette.foreground, fontSize = 16.sp, textAlign = TextAlign.Center))
            "dots" -> Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center) {
                repeat(pageCount(apps.size, pageSize)) { index ->
                    Canvas(Modifier.size(18.dp)) {
                        drawCircle(if (index == page) palette.accent else palette.foreground, radius = if (index == page) 4.dp.toPx() else 2.dp.toPx())
                    }
                }
            }
        }
    }
}

@Composable
private fun DrawerSearch(query: String, settings: AppSettings, onQuery: (String) -> Unit, onEnter: () -> Unit) {
    val palette = LocalPalette.current
    val focus = remember { FocusRequester() }
    val keyboard = LocalSoftwareKeyboardController.current
    LaunchedEffect(settings.search.autoOpenKeyboard) {
        if (settings.search.autoOpenKeyboard) { focus.requestFocus(); keyboard?.show() }
    }
    BasicTextField(query, onQuery, Modifier.fillMaxWidth().padding(vertical = 8.dp).border(1.dp, palette.foreground, RoundedCornerShape(8.dp))
        .padding(horizontal = 12.dp, vertical = 10.dp).focusRequester(focus).semantics { contentDescription = "Search apps" },
        singleLine = true, cursorBrush = SolidColor(Color.Unspecified),
        textStyle = roverTextStyle(settings.fonts.getValue(TextElement.SEARCH), palette.foreground),
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
        keyboardActions = KeyboardActions(onSearch = { if (settings.search.launchOnEnter) onEnter() }),
        decorationBox = { inner ->
            Box {
                if (query.isEmpty()) BasicText("Search apps", style = roverTextStyle(settings.fonts.getValue(TextElement.SEARCH), palette.foreground))
                inner()
            }
        })
}

@Composable
private fun LetterIndex(letters: Map<String, Int>, settings: AppSettings, onPage: (Int) -> Unit) {
    val palette = LocalPalette.current
    val spec = settings.fonts.getValue(TextElement.INDEX)
    val locale = LocalConfiguration.current.locales[0]
    Column(Modifier.fillMaxHeight().width(32.dp).semantics { contentDescription = "Letter index" },
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.SpaceEvenly) {
        letters.forEach { (letter, page) ->
            Box(Modifier.weight(1f).fillMaxWidth().pressable { onPage(page) }, contentAlignment = Alignment.Center) {
                BasicText(applyTextCase(letter, spec.letterCase, locale), maxLines = 1,
                    style = roverTextStyle(spec, palette.foreground, TextAlign.Center))
            }
        }
    }
}

@Composable
private fun AppCell(app: LauncherActivityInfo, settings: AppSettings, onLaunch: (LauncherActivityInfo) -> Unit,
    onMenu: (LauncherActivityInfo) -> Unit) {
    val palette = LocalPalette.current
    val iconMode = settings.iconModes[app.key()] ?: settings.iconMode
    val icon = if (settings.cell == "text") null else appIcon(app, settings, iconMode, settings.drawerIconSizeDp)
    val spec = settings.fonts.getValue(TextElement.DRAWER)
    val label = applyTextCase(app.displayLabel(settings), spec.letterCase, LocalConfiguration.current.locales[0])
    Column(
        Modifier.fillMaxSize().clip(RoundedCornerShape(8.dp))
            .semantics { if (settings.cell == "icon") contentDescription = label }
            .pressable(onLongClick = { onMenu(app) }) { onLaunch(app) }.padding(4.dp),
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center
    ) {
        if (settings.cell != "text" && icon != null) Image(icon, contentDescription = null, Modifier.size(settings.drawerIconSizeDp.dp).aspectRatio(1f))
        if (settings.cell != "icon" || icon == null) BasicText(label, Modifier.fillMaxWidth(), maxLines = 1, overflow = TextOverflow.Ellipsis,
            style = roverTextStyle(spec, palette.foreground, TextAlign.Center))
    }
}

@Composable
internal fun ActionOverlay(title: String, actions: List<Pair<String, () -> Unit>>, swatches: Map<String, Color> = emptyMap(), onDismiss: () -> Unit) {
    val palette = LocalPalette.current
    Box(Modifier.fillMaxSize().clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) { onDismiss() },
        contentAlignment = Alignment.Center) {
        val panel = RoundedCornerShape(14.dp)
        Column(Modifier.testTag("menu-panel").fillMaxWidth(0.8f).clip(panel).background(palette.background).border(1.dp, palette.foreground, panel)
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {}) {
            BasicText(title, Modifier.padding(horizontal = 16.dp, vertical = 12.dp), maxLines = 1, overflow = TextOverflow.Ellipsis,
                style = TextStyle(color = palette.foreground, fontSize = 20.sp, fontWeight = FontWeight.Medium, letterSpacing = (-0.2).sp))
            Box(Modifier.fillMaxWidth().height(1.dp).background(palette.foreground))
            Column(Modifier.padding(horizontal = 8.dp, vertical = 4.dp)) {
                actions.forEach { (label, action) ->
                    Box(Modifier.fillMaxWidth().heightIn(min = 48.dp).clip(RoundedCornerShape(6.dp)).pressable { action() }
                        .padding(horizontal = 8.dp, vertical = 6.dp), contentAlignment = Alignment.CenterStart) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            swatches[label]?.let { color ->
                                Box(Modifier.padding(end = 12.dp).size(24.dp).background(color).border(1.dp, palette.foreground)
                                    .semantics { contentDescription = "$label swatch" })
                            }
                            BasicText(label, style = TextStyle(color = palette.foreground, fontSize = 18.sp), maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                }
            }
        }
    }
}

@Composable
internal fun RenameOverlay(initial: String, onSave: (String) -> Unit, onDismiss: () -> Unit) {
    val palette = LocalPalette.current
    var value by remember(initial) { mutableStateOf(initial) }
    val requester = remember { FocusRequester() }
    val keyboard = LocalSoftwareKeyboardController.current
    LaunchedEffect(Unit) { requester.requestFocus(); keyboard?.show() }
    Box(Modifier.fillMaxSize().clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) { onDismiss() },
        contentAlignment = Alignment.TopCenter) {
        val panel = RoundedCornerShape(14.dp)
        Column(Modifier.padding(top = 48.dp).widthIn(max = 360.dp).fillMaxWidth(0.95f).clip(panel).background(palette.background).border(1.dp, palette.foreground, panel)
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {}.padding(16.dp)) {
            BasicText("Rename app", style = TextStyle(color = palette.foreground, fontSize = 20.sp, fontWeight = FontWeight.Medium))
            BasicTextField(value, { value = it }, Modifier.fillMaxWidth().padding(vertical = 16.dp).border(1.dp, palette.foreground)
                .padding(8.dp).focusRequester(requester), singleLine = true, cursorBrush = SolidColor(Color.Unspecified),
                textStyle = TextStyle(color = palette.foreground, fontSize = 18.sp),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                keyboardActions = KeyboardActions(onDone = { onSave(value.trim()) }))
            Row(horizontalArrangement = Arrangement.spacedBy(24.dp)) {
                BasicText("Save", Modifier.clip(RoundedCornerShape(6.dp)).pressable { onSave(value.trim()) }.padding(12.dp),
                    style = TextStyle(color = palette.foreground, fontSize = 18.sp, fontWeight = FontWeight.Medium))
                BasicText("Cancel", Modifier.clip(RoundedCornerShape(6.dp)).pressable { onDismiss() }.padding(12.dp),
                    style = TextStyle(color = palette.foreground, fontSize = 18.sp))
            }
        }
    }
}
