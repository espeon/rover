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
private fun choices(vararg values: Pair<String, JsonElement>) = values.map { Choice(it.first, it.second) }
private fun strings(vararg values: Pair<String, String>) = choices(*values.map { it.first to JsonPrimitive(it.second) }.toTypedArray())
private fun numbers(range: IntRange) = range.map { Choice(it.toString(), JsonPrimitive(it)) }

@Composable
internal fun SettingsScreen(settings: AppSettings, apps: List<LauncherActivityInfo>,
    onUpdate: (SettingKey, JsonElement) -> Unit, onUnhide: (String) -> Unit,
    onRename: (String, String) -> Unit, onClose: () -> Unit) {
    var section by remember { mutableStateOf<String?>(null) }
    var options by remember { mutableStateOf<Choices?>(null) }
    var editingColor by remember { mutableStateOf<SettingKey?>(null) }
    var capturing by remember { mutableStateOf<SettingKey?>(null) }
    var captureError by remember { mutableStateOf<String?>(null) }
    var hiddenPage by remember { mutableIntStateOf(0) }
    var appPage by remember { mutableIntStateOf(0) }
    var renamingApp by remember { mutableStateOf<LauncherActivityInfo?>(null) }
    val palette = LocalPalette.current
    val focusRequester = remember { FocusRequester() }
    LaunchedEffect(Unit) { focusRequester.requestFocus() }
    BackHandler {
        when {
            renamingApp != null -> renamingApp = null
            editingColor != null -> editingColor = null
            options != null -> options = null
            capturing != null -> { capturing = null; captureError = null }
            section == "Hidden apps" || section == "App names" -> section = "Apps"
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
                    .pressable { if (section == null) onClose() else if (section == "Hidden apps" || section == "App names") section = "Apps" else section = null }.padding(10.dp),
                    style = TextStyle(color = palette.foreground, fontSize = 16.sp))
                BasicText(section ?: "Settings", Modifier.padding(start = 16.dp),
                    style = TextStyle(color = palette.foreground, fontSize = 22.sp, fontWeight = FontWeight.Medium))
            }
            Box(Modifier.fillMaxWidth().padding(top = 8.dp, bottom = 12.dp).height(1.dp).background(palette.foreground))
            when (section) {
                null -> listOf("Layout", "Drawer", "Colors", "Input", "Apps").forEach { name ->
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
                "Input" -> {
                    SettingsRow("Swipe threshold", "${settings.swipeThresholdDp} dp") { options = Choices("Swipe threshold", SettingKey.SWIPE_THRESHOLD,
                        (2..16).map { Choice("${it * 16} dp", JsonPrimitive(it * 16)) }) }
                    SettingsRow("Next page key", settings.pageNextKeys.joinToString()) { capturing = SettingKey.PAGE_NEXT_KEYS }
                    SettingsRow("Previous page key", settings.pagePrevKeys.joinToString()) { capturing = SettingKey.PAGE_PREV_KEYS }
                }
                "Apps" -> {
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
        options?.let { menu ->
            val actions = menu.choices.map { choice -> choice.label to { onUpdate(menu.key, choice.value); options = null } }.toMutableList()
            if (menu.key in listOf(SettingKey.BACKGROUND, SettingKey.FOREGROUND, SettingKey.ACCENT)) {
                actions.add("Custom hex…" to { editingColor = menu.key; options = null })
            }
            val swatches = if (menu.key in listOf(SettingKey.BACKGROUND, SettingKey.FOREGROUND, SettingKey.ACCENT)) {
                menu.choices.associate { choice -> choice.label to Color(android.graphics.Color.parseColor((choice.value as JsonPrimitive).content)) }
            } else emptyMap()
            ActionOverlay(menu.title, actions, swatches) { options = null }
        }
        renamingApp?.let { app ->
            RenameOverlay(app.displayLabel(settings), { label -> onRename(app.key(), label); renamingApp = null }) { renamingApp = null }
        }
        editingColor?.let { key ->
            val value = when (key) { SettingKey.BACKGROUND -> settings.background; SettingKey.FOREGROUND -> settings.foreground; else -> settings.accent }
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
                .padding(8.dp).focusRequester(requester), singleLine = true, cursorBrush = SolidColor(Color.Transparent),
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
