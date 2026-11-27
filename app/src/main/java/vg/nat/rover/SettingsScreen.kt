package vg.nat.rover

import android.content.pm.LauncherActivityInfo
import android.view.KeyEvent
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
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
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonPrimitive

private data class Choice(val label: String, val value: JsonElement)
private data class Choices(val title: String, val key: SettingKey, val choices: List<Choice>)
private data class FontChoices(val title: String, val element: TextElement, val field: TypographyField, val choices: List<Choice>)
private fun choices(vararg values: Pair<String, JsonElement>) = values.map { Choice(it.first, it.second) }
private fun strings(vararg values: Pair<String, String>) = choices(*values.map { it.first to JsonPrimitive(it.second) }.toTypedArray())
private fun numbers(range: IntRange) = range.map { Choice(it.toString(), JsonPrimitive(it)) }

@Composable
internal fun SettingsScreen(settings: AppSettings, apps: List<LauncherActivityInfo>,
    onUpdate: (SettingKey, JsonElement) -> Unit, onUnhide: (String) -> Unit,
    onRename: (String, String) -> Unit, onClose: () -> Unit,
    onFontUpdate: (TextElement, TypographyField, JsonElement) -> Unit, onImportFont: (TextElement) -> Unit,
    onImportBackground: () -> Unit, onExport: () -> Unit, onImport: (Boolean) -> Unit, onReset: () -> Unit) {
    var section by remember { mutableStateOf<String?>(null) }
    var options by remember { mutableStateOf<Choices?>(null) }
    var fontOptions by remember { mutableStateOf<FontChoices?>(null) }
    var fontElement by remember { mutableStateOf<TextElement?>(null) }
    var choosingFont by remember { mutableStateOf(false) }
    var editingColor by remember { mutableStateOf<SettingKey?>(null) }
    var editingText by remember { mutableStateOf<SettingKey?>(null) }
    var capturing by remember { mutableStateOf<SettingKey?>(null) }
    var captureError by remember { mutableStateOf<String?>(null) }
    var hiddenPage by remember { mutableIntStateOf(0) }
    var appPage by remember { mutableIntStateOf(0) }
    var renamingApp by remember { mutableStateOf<LauncherActivityInfo?>(null) }
    var backupChoice by remember { mutableStateOf<String?>(null) }
    val palette = LocalPalette.current
    val focusRequester = remember { FocusRequester() }
    LaunchedEffect(Unit) { focusRequester.requestFocus() }
    BackHandler {
        when {
            backupChoice != null -> backupChoice = null
            renamingApp != null -> renamingApp = null
            choosingFont -> choosingFont = false
            fontOptions != null -> fontOptions = null
            fontElement != null -> fontElement = null
            editingColor != null -> editingColor = null
            editingText != null -> editingText = null
            options != null -> options = null
            capturing != null -> { capturing = null; captureError = null }
            section == "Hidden apps" || section == "App names" -> section = "Apps"
            section == "Search" || section == "Letter index" -> section = "Drawer"
            section != null -> section = null
            else -> onClose()
        }
    }
    Box(Modifier.fillMaxSize().background(palette.background).onPreviewKeyEvent { event ->
        val target = capturing
        val key = event.nativeKeyEvent
        if (target != null && key.action == KeyEvent.ACTION_DOWN && key.repeatCount == 0) {
            val other = if (target == SettingKey.PAGE_NEXT_KEYS) settings.pagePrevKeys else settings.pageNextKeys
            when {
                key.keyCode == KeyEvent.KEYCODE_BACK -> { capturing = null; captureError = null }
                key.keyCode in other -> captureError = "That key is already assigned to the other direction."
                else -> { onUpdate(target, JsonArray(listOf(JsonPrimitive(key.keyCode)))); capturing = null; captureError = null }
            }
            true
        } else target != null
    }.focusRequester(focusRequester).focusable()) {
        Column(Modifier.fillMaxSize().padding(horizontal = 24.dp, vertical = 16.dp)) {
            Row(Modifier.fillMaxWidth().heightIn(min = 48.dp), verticalAlignment = Alignment.CenterVertically) {
                BasicText(if (section == null) "Close" else "‹ Settings", Modifier.clip(RoundedCornerShape(6.dp))
                    .pressable { if (fontElement != null) fontElement = null else if (section == null) onClose() else if (section == "Hidden apps" || section == "App names") section = "Apps" else if (section == "Search" || section == "Letter index") section = "Drawer" else section = null }.padding(10.dp),
                    style = TextStyle(color = palette.foreground, fontSize = 16.sp))
                BasicText(fontElement?.key?.replaceFirstChar { it.uppercase() } ?: section ?: "Settings", Modifier.padding(start = 16.dp),
                    style = TextStyle(color = palette.foreground, fontSize = 22.sp, fontWeight = FontWeight.Medium))
            }
            Box(Modifier.fillMaxWidth().padding(top = 8.dp, bottom = 12.dp).height(1.dp).background(palette.foreground))
            when (section) {
                null -> listOf("Layout", "Drawer", "Typography", "Colors", "Background", "Icons", "Status line", "Widgets", "Input", "Apps", "Backup").forEach { name ->
                    SettingsRow(name, "›") { section = name }
                }
                "Layout" -> {
                    SettingsRow("Pinned side", settings.side) { options = Choices("Pinned side", SettingKey.PINNED_SIDE,
                        strings("Left" to "left", "Right" to "right", "Top" to "top", "Bottom" to "bottom", "Center" to "center")) }
                    SettingsRow("Alignment", settings.alignment) { options = Choices("Alignment", SettingKey.PINNED_ALIGNMENT,
                        strings("Start" to "start", "Center" to "center", "End" to "end")) }
                    SettingsRow("Items per page", settings.itemsPerPage.toString()) { options = Choices("Items per page", SettingKey.ITEMS_PER_PAGE, numbers(1..8)) }
                    SettingsRow("Item spacing", "${settings.itemSpacingDp} dp") { options = Choices("Item spacing", SettingKey.ITEM_SPACING, numbers(0..8).map { Choice("${it.label.toInt() * 8} dp", JsonPrimitive(it.label.toInt() * 8)) }) }
                    SettingsRow("Edge padding", "${settings.edgePaddingDp} dp") { options = Choices("Edge padding", SettingKey.EDGE_PADDING, numbers(0..8).map { Choice("${it.label.toInt() * 8} dp", JsonPrimitive(it.label.toInt() * 8)) }) }
                    SettingsRow("Page dots", if (settings.pageDotsVisible) "On" else "Off") { onUpdate(SettingKey.PAGE_DOTS, JsonPrimitive(!settings.pageDotsVisible)) }
                    SettingsRow("Pinned display", settings.pinnedDisplay) { options = Choices("Pinned display", SettingKey.PINNED_DISPLAY,
                        strings("Text" to "text", "Icon" to "icon", "Icon and text" to "iconText")) }
                    SettingsRow("Pinned icon size", "${settings.pinnedIconSizeDp} dp") { options = Choices("Pinned icon size", SettingKey.PINNED_ICON_SIZE,
                        (2..10).map { Choice("${it * 8} dp", JsonPrimitive(it * 8)) }) }
                    SettingsRow("Pinned text size", "${settings.fonts.getValue(TextElement.PINNED).sizeSp} sp") {
                        fontOptions = FontChoices("Pinned text size", TextElement.PINNED, TypographyField.SIZE,
                            (3..16).map { Choice("${it * 4} sp", JsonPrimitive(it * 4)) })
                    }
                }
                "Drawer" -> {
                    SettingsRow("Open gesture", settings.drawerGesture.name.lowercase()) { options = Choices("Open gesture", SettingKey.DRAWER_GESTURE,
                        strings("Swipe up" to "swipeUp", "Swipe down" to "swipeDown", "Swipe left" to "swipeLeft", "Swipe right" to "swipeRight")) }
                    SettingsRow("Columns", settings.columns.toString()) { options = Choices("Columns", SettingKey.DRAWER_COLUMNS, numbers(1..8)) }
                    SettingsRow("Rows", settings.rows.toString()) { options = Choices("Rows", SettingKey.DRAWER_ROWS, numbers(1..10)) }
                    SettingsRow("App display", settings.cell) { options = Choices("App display", SettingKey.DRAWER_CELL,
                        strings("Icon and text" to "iconText", "Icon" to "icon", "Text" to "text")) }
                    SettingsRow("Icon size", "${settings.drawerIconSizeDp} dp") { options = Choices("Icon size", SettingKey.DRAWER_ICON_SIZE,
                        (2..10).map { Choice("${it * 8} dp", JsonPrimitive(it * 8)) }) }
                    SettingsRow("Page indicator", settings.pageIndicator) { options = Choices("Page indicator", SettingKey.PAGE_INDICATOR,
                        strings("None" to "none", "Text" to "text", "Dots" to "dots")) }
                    SettingsRow("Search", "›") { section = "Search" }
                    SettingsRow("Letter index", "›") { section = "Letter index" }
                }
                "Search" -> {
                    SettingsRow("Show search", if (settings.search.enabled) "On" else "Off") { onUpdate(SettingKey.SEARCH_ENABLED, JsonPrimitive(!settings.search.enabled)) }
                    SettingsRow("Position", settings.search.position) { options = Choices("Position", SettingKey.SEARCH_POSITION,
                        strings("Top" to "top", "Bottom" to "bottom")) }
                    SettingsRow("Open keyboard automatically", if (settings.search.autoOpenKeyboard) "On" else "Off") {
                        onUpdate(SettingKey.SEARCH_AUTO_KEYBOARD, JsonPrimitive(!settings.search.autoOpenKeyboard))
                    }
                    SettingsRow("Include hidden apps", if (settings.search.includeHidden) "On" else "Off") {
                        onUpdate(SettingKey.SEARCH_INCLUDE_HIDDEN, JsonPrimitive(!settings.search.includeHidden))
                    }
                    SettingsRow("Open first result on Enter", if (settings.search.launchOnEnter) "On" else "Off") {
                        onUpdate(SettingKey.SEARCH_LAUNCH_ON_ENTER, JsonPrimitive(!settings.search.launchOnEnter))
                    }
                }
                "Letter index" -> {
                    SettingsRow("Show letter index", if (settings.letterIndex.enabled) "On" else "Off") { onUpdate(SettingKey.INDEX_ENABLED, JsonPrimitive(!settings.letterIndex.enabled)) }
                    SettingsRow("Side", settings.letterIndex.side) { options = Choices("Side", SettingKey.INDEX_SIDE,
                        strings("Left" to "left", "Right" to "right")) }
                }
                "Typography" -> {
                    val element = fontElement
                    if (element == null) TextElement.entries.forEach { item ->
                        SettingsRow(item.key.replaceFirstChar { it.uppercase() }, "›") { fontElement = item }
                    } else {
                        val spec = settings.fonts.getValue(element)
                        val application = androidx.compose.ui.platform.LocalContext.current.applicationContext as RoverApplication
                        val fontFile = spec.font?.let(application.assets::resolve)
                        val version = if (fontFile?.isFile == true) fontFile.lastModified() else 0L
                        val available = remember(spec.font, version) { spec.font == null || application.assets.loadFont(spec.font) != null }
                        val fontLabel = when { spec.font == null -> "System"; available -> "Imported"; else -> "Missing or invalid" }
                        SettingsRow("Font", fontLabel) { choosingFont = true }
                        SettingsRow("Size", "${spec.sizeSp} sp") { fontOptions = FontChoices("Size", element, TypographyField.SIZE,
                            (3..16).map { Choice("${it * 4} sp", JsonPrimitive(it * 4)) }) }
                        SettingsRow("Weight", spec.weight.toString()) { fontOptions = FontChoices("Weight", element, TypographyField.WEIGHT,
                            (1..9).map { Choice("${it * 100}", JsonPrimitive(it * 100)) }) }
                        SettingsRow("Italic", if (spec.italic) "On" else "Off") { onFontUpdate(element, TypographyField.ITALIC, JsonPrimitive(!spec.italic)) }
                        SettingsRow("Letter spacing", "${spec.letterSpacingEm} em") { fontOptions = FontChoices("Letter spacing", element, TypographyField.LETTER_SPACING,
                            (-5..5).map { val spacing = it / 50f; Choice("$spacing em", JsonPrimitive(spacing)) }) }
                        SettingsRow("Case", spec.letterCase) { fontOptions = FontChoices("Case", element, TypographyField.CASE,
                            strings("As written" to "asIs", "Lowercase" to "lower", "Uppercase" to "upper", "Title case" to "title")) }
                    }
                }
                "Colors" -> {
                    fun colorChoices(title: String, key: SettingKey) {
                        options = Choices(title, key, strings("White" to "#FFFFFF", "Black" to "#000000", "Red" to "#C00000",
                            "Blue" to "#0047AB", "Green" to "#006B3C", "Yellow" to "#FFDB00"))
                    }
                    SettingsRow("Background", settings.background) { colorChoices("Background", SettingKey.BACKGROUND) }
                    SettingsRow("Foreground", settings.foreground) { colorChoices("Foreground", SettingKey.FOREGROUND) }
                    SettingsRow("Accent", settings.accent) { colorChoices("Accent", SettingKey.ACCENT) }
                    SettingsRow("Press feedback", settings.pressedFeedback) { options = Choices("Press feedback", SettingKey.PRESSED_FEEDBACK,
                        strings("Invert" to "invert", "None" to "none")) }
                }
                "Background" -> {
                    val background = settings.backgroundOptions
                    val application = androidx.compose.ui.platform.LocalContext.current.applicationContext as RoverApplication
                    val file = background.image?.let(application.assets::resolve)
                    val version = if (file?.isFile == true) file.lastModified() else 0L
                    val valid = remember(background.image, version) { application.assets.isValidImage(background.image) }
                    val imageLabel = when { background.image == null -> "None"; valid -> "Imported"; else -> "Missing or invalid" }
                    SettingsRow("Background type", settings.backgroundType) { options = Choices("Background type", SettingKey.BACKGROUND_TYPE,
                        strings("Solid" to "solid", "Image" to "image")) }
                    SettingsRow("Choose image", imageLabel) { onImportBackground() }
                    SettingsRow("Image fit", background.fit) { options = Choices("Image fit", SettingKey.BACKGROUND_FIT,
                        strings("Fill" to "fill", "Fit" to "fit", "Center" to "center")) }
                    SettingsRow("Boost", if (background.boostEnabled) "On" else "Off") { onUpdate(SettingKey.BOOST_ENABLED, JsonPrimitive(!background.boostEnabled)) }
                    SettingsRow("Saturation", background.saturation.toString()) { options = Choices("Saturation", SettingKey.BOOST_SATURATION,
                        listOf(0f, 0.5f, 1f, 1.2f, 1.4f, 1.6f, 2f, 2.5f, 3f).map { Choice(it.toString(), JsonPrimitive(it)) }) }
                    SettingsRow("Contrast", background.contrast.toString()) { options = Choices("Contrast", SettingKey.BOOST_CONTRAST,
                        listOf(0.5f, 0.8f, 1f, 1.2f, 1.4f, 1.6f, 2f, 2.5f, 3f).map { Choice(it.toString(), JsonPrimitive(it)) }) }
                    SettingsRow("Posterize", if (background.posterizeLevels == 0) "Off" else background.posterizeLevels.toString()) {
                        options = Choices("Posterize", SettingKey.POSTERIZE_LEVELS,
                            listOf(0, 2, 3, 4, 6, 8, 16).map { Choice(if (it == 0) "Off" else it.toString(), JsonPrimitive(it)) })
                    }
                    SettingsRow("Overlay color", background.scrimColor) { options = Choices("Overlay color", SettingKey.SCRIM_COLOR,
                        strings("White" to "#FFFFFF", "Black" to "#000000", "Red" to "#C00000", "Blue" to "#0047AB", "Green" to "#006B3C", "Yellow" to "#FFDB00")) }
                    SettingsRow("Overlay opacity", "${(background.scrimOpacity * 100).toInt()}%") { options = Choices("Overlay opacity", SettingKey.SCRIM_OPACITY,
                        listOf(0f, 0.25f, 0.5f, 0.75f, 1f).map { Choice("${(it * 100).toInt()}%", JsonPrimitive(it)) }) }
                }
                "Icons" -> {
                    SettingsRow("Icon mode", settings.iconMode) { options = Choices("Icon mode", SettingKey.ICON_MODE,
                        strings("Original" to "original", "Grayscale" to "grayscale", "Monochrome" to "monochrome")) }
                    SettingsRow("Monochrome fallback", settings.monochromeFallback) { options = Choices("Monochrome fallback", SettingKey.ICON_FALLBACK,
                        strings("Original" to "original", "Grayscale" to "grayscale")) }
                    SettingsRow("Tint", settings.iconTint) { options = Choices("Tint", SettingKey.ICON_TINT,
                        strings("Foreground" to "foreground", "Accent" to "accent")) }
                }
                "Status line" -> {
                    val status = settings.status
                    fun toggle(item: String) {
                        val items = if (item in status.items) status.items - item else status.items + item
                        onUpdate(SettingKey.STATUS_ITEMS, JsonArray(items.map(::JsonPrimitive)))
                    }
                    SettingsRow("Show status line", if (status.enabled) "On" else "Off") { onUpdate(SettingKey.STATUS_ENABLED, JsonPrimitive(!status.enabled)) }
                    SettingsRow("Position", status.position) { options = Choices("Position", SettingKey.STATUS_POSITION,
                        strings("Top" to "top", "Bottom" to "bottom")) }
                    SettingsRow("Alignment", status.alignment) { options = Choices("Alignment", SettingKey.STATUS_ALIGNMENT,
                        strings("Start" to "start", "Center" to "center", "End" to "end")) }
                    listOf("clock", "date", "battery").forEach { item ->
                        SettingsRow(item.replaceFirstChar { it.uppercase() }, if (item in status.items) "On" else "Off") { toggle(item) }
                    }
                    val orders = listOf(listOf("clock", "date", "battery"), listOf("clock", "battery", "date"),
                        listOf("date", "clock", "battery"), listOf("date", "battery", "clock"),
                        listOf("battery", "clock", "date"), listOf("battery", "date", "clock"))
                        .map { order -> order.filter { it in status.items } }.distinct()
                    SettingsRow("Order", status.items.joinToString(" · ")) { options = Choices("Order", SettingKey.STATUS_ITEMS,
                        orders.map { order -> Choice(order.joinToString(" · "), JsonArray(order.map(::JsonPrimitive))) }) }
                    SettingsRow("Clock format", status.clockPattern) { options = Choices("Clock format", SettingKey.STATUS_CLOCK_PATTERN,
                        strings("24-hour" to "HH:mm", "12-hour" to "h:mm a")) }
                    SettingsRow("Date format", status.datePattern) { options = Choices("Date format", SettingKey.STATUS_DATE_PATTERN,
                        strings("Day month" to "EEE d MMM", "ISO date" to "yyyy-MM-dd")) }
                    SettingsRow("Separator", status.separator) { options = Choices("Separator", SettingKey.STATUS_SEPARATOR,
                        strings("Dot" to "  ·  ", "Space" to "  ", "Bar" to "  |  ")) }
                }
                "Widgets" -> {
                    SettingsRow("Date, time and battery", if (settings.widgetEnabled) "On" else "Off") {
                        onUpdate(SettingKey.WIDGET_ENABLED, JsonPrimitive(!settings.widgetEnabled))
                    }
                    val widgetPlacementLabel = when (settings.widgetPlacement) {
                        "nearAbove" -> "Above app list"; "nearBelow" -> "Below app list"; else -> settings.widgetPlacement
                    }
                    SettingsRow("Placement", widgetPlacementLabel) { options = Choices("Widget placement", SettingKey.WIDGET_PLACEMENT,
                        strings("Above apps" to "top", "Below apps" to "bottom", "Just above apps" to "nearAbove", "Just below apps" to "nearBelow",
                            "Left" to "left", "Right" to "right", "Automatic" to "auto")) }
                    SettingsRow("Alignment", settings.widgetAlignment) { options = Choices("Widget alignment", SettingKey.WIDGET_ALIGNMENT,
                        strings("Start" to "start", "Center" to "center", "End" to "end")) }
                    SettingsRow("Background", settings.widgetBackground) { options = Choices("Widget background", SettingKey.WIDGET_BACKGROUND,
                        strings("Solid" to "solid", "None" to "none")) }
                    SettingsRow("Clock size", "${settings.widgetClockSizeSp} sp") { options = Choices("Clock size", SettingKey.WIDGET_CLOCK_SIZE,
                        listOf(24, 28, 32, 36, 40, 48, 56, 64, 72, 80, 96).map { Choice("$it sp", JsonPrimitive(it)) }) }
                    SettingsRow("Details size", "${settings.widgetDetailsSizeSp} sp") { options = Choices("Details size", SettingKey.WIDGET_DETAILS_SIZE,
                        listOf(12, 14, 16, 18, 20, 24, 28, 32, 40, 48).map { Choice("$it sp", JsonPrimitive(it)) }) }
                }
                "Input" -> {
                    SettingsRow("Swipe threshold", "${settings.swipeThresholdDp} dp") { options = Choices("Swipe threshold", SettingKey.SWIPE_THRESHOLD,
                        (2..16).map { Choice("${it * 16} dp", JsonPrimitive(it * 16)) }) }
                    SettingsRow("Next page key", settings.pageNextKeys.joinToString()) { capturing = SettingKey.PAGE_NEXT_KEYS }
                    SettingsRow("Previous page key", settings.pagePrevKeys.joinToString()) { capturing = SettingKey.PAGE_PREV_KEYS }
                    SettingsRow("Full refresh every", if (settings.fullRefreshEveryNPages == 0) "Off" else "${settings.fullRefreshEveryNPages} pages") {
                        options = Choices("Full refresh every", SettingKey.FULL_REFRESH_INTERVAL,
                            listOf(Choice("Off", JsonPrimitive(0))) + (1..10).map { Choice("${it} pages", JsonPrimitive(it)) })
                    }
                    BasicText("This build uses the device's refresh settings.", Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        style = TextStyle(color = palette.foreground, fontSize = 14.sp))
                }
                "Backup" -> {
                    SettingsRow("Export backup", "›", onExport)
                    SettingsRow("Import backup", "›") { backupChoice = "import" }
                    SettingsRow("Reset to defaults", "›") { backupChoice = "reset" }
                }
                "Apps" -> {
                    val application = androidx.compose.ui.platform.LocalContext.current.applicationContext as RoverApplication
                    val invalidImages = remember(settings.customImages, apps) {
                        settings.customImages.count { (_, image) -> !application.assets.isValidImage(image) }
                    }
                    if (invalidImages > 0) BasicText("$invalidImages custom image(s) missing or invalid", Modifier.padding(12.dp),
                        style = TextStyle(color = palette.foreground, fontSize = 16.sp))
                    SettingsRow("Hidden apps", settings.hidden.size.toString()) { hiddenPage = 0; section = "Hidden apps" }
                    SettingsRow("App names", apps.size.toString()) { appPage = 0; section = "App names" }
                }
                "App names" -> {
                    val sorted = apps.sortedBy { it.displayLabel(settings) }
                    sorted.drop(appPage * 8).take(8).forEach { app ->
                        SettingsRow(app.displayLabel(settings), "Rename") { renamingApp = app }
                    }
                    if (appPage > 0) SettingsRow("Previous page", "‹") { appPage-- }
                    if ((appPage + 1) * 8 < sorted.size) SettingsRow("Next page", "›") { appPage++ }
                }
                "Hidden apps" -> {
                    val hidden = settings.hidden.sortedBy { key -> apps.firstOrNull { it.key() == key }?.displayLabel(settings) ?: key }
                    if (hidden.isEmpty()) BasicText("No hidden apps", Modifier.padding(12.dp), style = TextStyle(color = palette.foreground, fontSize = 18.sp))
                    hidden.drop(hiddenPage * 8).take(8).forEach { key ->
                        val label = apps.firstOrNull { it.key() == key }?.displayLabel(settings) ?: key
                        SettingsRow(label, "Unhide") { onUnhide(key); hiddenPage = 0 }
                    }
                    if (hiddenPage > 0) SettingsRow("Previous page", "‹") { hiddenPage-- }
                    if ((hiddenPage + 1) * 8 < hidden.size) SettingsRow("Next page", "›") { hiddenPage++ }
                }
            }
        }
        if (backupChoice == "import") {
            ActionOverlay("Import backup", listOf(
                "Theme only" to { backupChoice = null; onImport(true) },
                "Everything" to { backupChoice = null; onImport(false) },
                "Cancel" to { backupChoice = null }
            )) { backupChoice = null }
        }
        if (backupChoice == "reset") {
            ActionOverlay("Reset to defaults?", listOf(
                "Reset" to { backupChoice = null; onReset() },
                "Cancel" to { backupChoice = null }
            )) { backupChoice = null }
        }
        options?.let { menu ->
            val actions = menu.choices.map { choice -> choice.label to { onUpdate(menu.key, choice.value); options = null } }.toMutableList()
            if (menu.key in listOf(SettingKey.BACKGROUND, SettingKey.FOREGROUND, SettingKey.ACCENT, SettingKey.ICON_TINT, SettingKey.SCRIM_COLOR)) {
                actions.add("Custom hex…" to { editingColor = menu.key; options = null })
            }
            if (menu.key in listOf(SettingKey.STATUS_CLOCK_PATTERN, SettingKey.STATUS_DATE_PATTERN, SettingKey.STATUS_SEPARATOR)) {
                actions.add("Custom…" to { editingText = menu.key; options = null })
            }
            val swatches = if (menu.key in listOf(SettingKey.BACKGROUND, SettingKey.FOREGROUND, SettingKey.ACCENT, SettingKey.SCRIM_COLOR)) {
                menu.choices.associate { choice -> choice.label to Color(android.graphics.Color.parseColor((choice.value as JsonPrimitive).content)) }
            } else emptyMap()
            ActionOverlay(menu.title, actions, swatches) { options = null }
        }
        renamingApp?.let { app ->
            RenameOverlay(app.displayLabel(settings), { label -> onRename(app.key(), label); renamingApp = null }) { renamingApp = null }
        }
        fontOptions?.let { menu ->
            ActionOverlay(menu.title, menu.choices.map { choice -> choice.label to {
                onFontUpdate(menu.element, menu.field, choice.value); fontOptions = null
            } }) { fontOptions = null }
        }
        if (choosingFont && fontElement != null) {
            val element = fontElement!!
            ActionOverlay("Font", listOf(
                "Import font…" to { choosingFont = false; onImportFont(element) },
                "Use system font" to { choosingFont = false; onFontUpdate(element, TypographyField.FONT, kotlinx.serialization.json.JsonNull) }
            )) { choosingFont = false }
        }
        editingText?.let { key ->
            val value = when (key) { SettingKey.STATUS_CLOCK_PATTERN -> settings.status.clockPattern; SettingKey.STATUS_DATE_PATTERN -> settings.status.datePattern; else -> settings.status.separator }
            TextValueOverlay(if (key == SettingKey.STATUS_SEPARATOR) "Separator" else "Date and time pattern", value,
                validate = { text -> key == SettingKey.STATUS_SEPARATOR || runCatching { java.time.format.DateTimeFormatter.ofPattern(text) }.isSuccess },
                onSave = { text -> onUpdate(key, JsonPrimitive(text)); editingText = null }, onDismiss = { editingText = null })
        }
        editingColor?.let { key ->
            val value = when (key) {
                SettingKey.BACKGROUND -> settings.background
                SettingKey.FOREGROUND -> settings.foreground
                SettingKey.ICON_TINT -> settings.iconTint.takeIf { it.startsWith("#") } ?: settings.foreground
                SettingKey.SCRIM_COLOR -> settings.backgroundOptions.scrimColor
                else -> settings.accent
            }
            ColorOverlay(value, { color -> onUpdate(key, JsonPrimitive(color.uppercase())); editingColor = null }) { editingColor = null }
        }
        if (capturing != null) {
            ActionOverlay(captureError ?: "Press the button to assign", listOf("Cancel" to { capturing = null; captureError = null })) {
                capturing = null; captureError = null
            }
        }
    }
}

@Composable
private fun SettingsRow(label: String, value: String, onClick: () -> Unit) {
    val palette = LocalPalette.current
    Row(Modifier.fillMaxWidth().heightIn(min = 52.dp).clip(RoundedCornerShape(6.dp)).pressable { onClick() }
        .padding(horizontal = 12.dp, vertical = 8.dp), horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically) {
        BasicText(label, Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis,
            style = TextStyle(color = palette.foreground, fontSize = 18.sp))
        BasicText(value, Modifier.padding(start = 12.dp), maxLines = 1,
            style = TextStyle(color = palette.foreground, fontSize = 16.sp))
    }
}

@Composable
private fun ColorOverlay(initial: String, onSave: (String) -> Unit, onDismiss: () -> Unit) {
    val palette = LocalPalette.current
    var value by remember(initial) { mutableStateOf(initial) }
    val requester = remember { FocusRequester() }
    val keyboard = LocalSoftwareKeyboardController.current
    val valid = value.matches(Regex("#[0-9a-fA-F]{6}"))
    LaunchedEffect(Unit) { requester.requestFocus(); keyboard?.show() }
    Box(Modifier.fillMaxSize().clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) { onDismiss() },
        contentAlignment = Alignment.TopCenter) {
        val panel = RoundedCornerShape(14.dp)
        Column(Modifier.padding(top = 48.dp).widthIn(max = 360.dp).fillMaxWidth(0.95f).clip(panel)
            .background(palette.background).border(1.dp, palette.foreground, panel)
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {}.padding(16.dp)) {
            BasicText("Color", style = TextStyle(color = palette.foreground, fontSize = 20.sp, fontWeight = FontWeight.Medium))
            BasicTextField(value, { value = it }, Modifier.fillMaxWidth().padding(vertical = 16.dp).border(1.dp, palette.foreground)
                .padding(8.dp).focusRequester(requester), singleLine = true, cursorBrush = SolidColor(Color.Unspecified),
                textStyle = TextStyle(color = palette.foreground, fontSize = 18.sp), keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Ascii))
            if (!valid) BasicText("Use #RRGGBB.", style = TextStyle(color = palette.foreground, fontSize = 16.sp))
            Row(horizontalArrangement = Arrangement.spacedBy(24.dp)) {
                if (valid) BasicText("Save", Modifier.clip(RoundedCornerShape(6.dp)).pressable { onSave(value) }.padding(12.dp),
                    style = TextStyle(color = palette.foreground, fontSize = 18.sp, fontWeight = FontWeight.Medium))
                BasicText("Cancel", Modifier.clip(RoundedCornerShape(6.dp)).pressable { onDismiss() }.padding(12.dp),
                    style = TextStyle(color = palette.foreground, fontSize = 18.sp))
            }
        }
    }
}

@Composable
private fun TextValueOverlay(title: String, initial: String, validate: (String) -> Boolean,
    onSave: (String) -> Unit, onDismiss: () -> Unit) {
    val palette = LocalPalette.current
    var value by remember(initial) { mutableStateOf(initial) }
    val focus = remember { FocusRequester() }
    val keyboard = LocalSoftwareKeyboardController.current
    val valid = validate(value)
    LaunchedEffect(Unit) { focus.requestFocus(); keyboard?.show() }
    Box(Modifier.fillMaxSize().clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) { onDismiss() },
        contentAlignment = Alignment.TopCenter) {
        val panel = RoundedCornerShape(14.dp)
        Column(Modifier.padding(top = 48.dp).widthIn(max = 360.dp).fillMaxWidth(0.95f).clip(panel)
            .background(palette.background).border(1.dp, palette.foreground, panel)
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {}.padding(16.dp)) {
            BasicText(title, style = TextStyle(color = palette.foreground, fontSize = 20.sp, fontWeight = FontWeight.Medium))
            BasicTextField(value, { value = it }, Modifier.fillMaxWidth().padding(vertical = 16.dp).border(1.dp, palette.foreground)
                .padding(8.dp).focusRequester(focus), singleLine = true, cursorBrush = SolidColor(Color.Unspecified),
                textStyle = TextStyle(color = palette.foreground, fontSize = 18.sp))
            if (!valid) BasicText("Enter a valid date and time pattern.", style = TextStyle(color = palette.foreground, fontSize = 16.sp))
            Row(horizontalArrangement = Arrangement.spacedBy(24.dp)) {
                if (valid) BasicText("Save", Modifier.clip(RoundedCornerShape(6.dp)).pressable { onSave(value) }.padding(12.dp),
                    style = TextStyle(color = palette.foreground, fontSize = 18.sp, fontWeight = FontWeight.Medium))
                BasicText("Cancel", Modifier.clip(RoundedCornerShape(6.dp)).pressable { onDismiss() }.padding(12.dp),
                    style = TextStyle(color = palette.foreground, fontSize = 18.sp))
            }
        }
    }
}
