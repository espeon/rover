package vg.nat.rover

import java.io.File
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put

internal data class AppSettings(
    val pinnedPages: List<List<String>> = listOf(emptyList()),
    val hidden: Set<String> = emptySet(),
    val labels: Map<String, String> = emptyMap(),
    val side: String = "left",
    val alignment: String = "center",
    val itemsPerPage: Int = 5,
    val itemSpacingDp: Int = 24,
    val edgePaddingDp: Int = 32,
    val pageDotsVisible: Boolean = true,
    val drawerGesture: DrawerGesture = DrawerGesture.UP,
    val columns: Int = 4,
    val rows: Int = 5,
    val cell: String = "iconText",
    val drawerIconSizeDp: Int = 56,
    val pageIndicator: String = "text",
    val background: String = "#FFFFFF",
    val foreground: String = "#000000",
    val accent: String = "#000000",
    val pressedFeedback: String = "invert",
    val swipeThresholdDp: Int = 64,
    val pageNextKeys: List<Int> = listOf(93),
    val pagePrevKeys: List<Int> = listOf(92)
)

internal enum class SettingKey(val path: List<String>) {
    PINNED_SIDE(listOf("theme", "pinned", "side")),
    PINNED_ALIGNMENT(listOf("theme", "pinned", "alignment")),
    ITEMS_PER_PAGE(listOf("theme", "pinned", "itemsPerPage")),
    ITEM_SPACING(listOf("theme", "pinned", "itemSpacingDp")),
    EDGE_PADDING(listOf("theme", "pinned", "edgePaddingDp")),
    PAGE_DOTS(listOf("theme", "pinned", "pageDots", "visible")),
    DRAWER_GESTURE(listOf("theme", "drawer", "openGesture")),
    DRAWER_COLUMNS(listOf("theme", "drawer", "columns")),
    DRAWER_ROWS(listOf("theme", "drawer", "rows")),
    DRAWER_CELL(listOf("theme", "drawer", "cell")),
    DRAWER_ICON_SIZE(listOf("theme", "drawer", "iconSizeDp")),
    PAGE_INDICATOR(listOf("theme", "drawer", "pageIndicator")),
    BACKGROUND(listOf("theme", "colors", "background")),
    FOREGROUND(listOf("theme", "colors", "foreground")),
    ACCENT(listOf("theme", "colors", "accent")),
    PRESSED_FEEDBACK(listOf("theme", "colors", "pressedFeedback")),
    SWIPE_THRESHOLD(listOf("input", "swipeThresholdDp")),
    PAGE_NEXT_KEYS(listOf("input", "pageNextKeys")),
    PAGE_PREV_KEYS(listOf("input", "pagePrevKeys"))
}

internal class AppConfigRepository(private val file: File) {
    private val json = Json { prettyPrint = true }
    private val backup = File(file.parentFile, "${file.name}.bak")
    private fun isNewer(source: File): Boolean = runCatching {
        (json.parseToJsonElement(source.readText()).jsonObject["schemaVersion"]?.jsonPrimitive?.intOrNull ?: 0) > 1
    }.getOrDefault(false)
    private val newerCurrent = isNewer(file)
    private var validCurrent = false
    private var document: JsonObject = read(file)?.also { validCurrent = true }
        ?: read(backup) ?: buildJsonObject { put("schemaVersion", 1) }
    private val mutableState = MutableStateFlow(parseApps(document))
    val state: StateFlow<AppSettings> = mutableState

    fun update(transform: (AppSettings) -> AppSettings) = write(transform, emptyMap())

    fun updateSetting(key: SettingKey, value: kotlinx.serialization.json.JsonElement) {
        fun replace(root: JsonObject, path: List<String>): JsonObject {
            val name = path.first()
            val child = if (path.size == 1) value else replace(root[name] as? JsonObject ?: JsonObject(emptyMap()), path.drop(1))
            return JsonObject(root + (name to child))
        }
        val nextDocument = replace(document, key.path)
        write({ parseApps(nextDocument) }, emptyMap(), nextDocument)
    }

    fun remapComponents(replacements: Map<String, String>) = write({ current ->
        val pins = current.pinnedPages.flatten().map { replacements[it] ?: it }.distinct()
        val hidden = current.hidden.map { replacements[it] ?: it }.toSet()
        val labels = current.labels.toMutableMap()
        replacements.forEach { (old, new) ->
            if (old != new) labels.remove(old)?.let { labels.putIfAbsent(new, it) }
        }
        current.copy(pinnedPages = reflowPinnedPages(listOf(pins), current.itemsPerPage), hidden = hidden, labels = labels)
    }, replacements)

    private fun write(transform: (AppSettings) -> AppSettings, replacements: Map<String, String>, base: JsonObject = document) {
        if (newerCurrent || (!validCurrent && isNewer(backup))) throw java.io.IOException("Config version is newer than this app")
        val next = transform(state.value)
        val apps = (base["apps"] as? JsonObject).orEmpty()
        val existingOverrides = (apps["overrides"] as? JsonObject).orEmpty().toMutableMap()
        replacements.forEach { (old, new) ->
            if (old != new) {
                val previous = (existingOverrides.remove(old) as? JsonObject).orEmpty()
                val destination = (existingOverrides[new] as? JsonObject).orEmpty()
                if (previous.isNotEmpty() || destination.isNotEmpty()) existingOverrides[new] = JsonObject(previous + destination)
            }
        }
        val keys = existingOverrides.keys + state.value.labels.keys + next.labels.keys
        val overrides = buildJsonObject {
            keys.forEach { key ->
                val existing = (existingOverrides[key] as? JsonObject).orEmpty()
                val fields = existing.toMutableMap()
                val label = next.labels[key]
                if (label == null) fields.remove("label") else fields["label"] = JsonPrimitive(label)
                if (fields.isNotEmpty()) put(key, JsonObject(fields))
            }
        }
        val newApps = JsonObject(apps + mapOf(
            "pinnedPages" to JsonArray(next.pinnedPages.map { page -> JsonArray(page.map(::JsonPrimitive)) }),
            "hidden" to JsonArray(next.hidden.map(::JsonPrimitive)),
            "overrides" to overrides
        ))
        val updated = JsonObject(base + ("apps" to newApps))
        val temp = File(file.parentFile, "${file.name}.tmp")
        file.parentFile?.mkdirs()
        temp.outputStream().use { stream ->
            stream.write(json.encodeToString(JsonObject.serializer(), updated).toByteArray(Charsets.UTF_8))
            stream.fd.sync()
        }
        if (validCurrent) {
            val backupTemp = File(file.parentFile, "${backup.name}.tmp")
            Files.copy(file.toPath(), backupTemp.toPath(), StandardCopyOption.REPLACE_EXISTING)
            Files.move(backupTemp.toPath(), backup.toPath(), StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE)
        }
        Files.move(temp.toPath(), file.toPath(), StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE)
        validCurrent = true
        document = updated
        mutableState.value = next
    }

    private fun read(source: File): JsonObject? = runCatching {
        val root = json.parseToJsonElement(source.readText()).jsonObject
        require(root["schemaVersion"]?.jsonPrimitive?.intOrNull == 1)
        parseApps(root)
        root
    }.getOrNull()

    private fun parseApps(root: JsonObject): AppSettings {
        val theme = root["theme"] as? JsonObject
        val pinned = theme?.get("pinned") as? JsonObject
        val side = pinned?.get("side")?.jsonPrimitive?.contentOrNull?.takeIf { it in setOf("left", "right", "top", "bottom", "center") } ?: "left"
        val alignment = pinned?.get("alignment")?.jsonPrimitive?.contentOrNull?.takeIf { it in setOf("start", "center", "end") } ?: "center"
        val itemsPerPage = pinned?.get("itemsPerPage")?.jsonPrimitive?.intOrNull?.coerceIn(1, 8) ?: 5
        val drawer = theme?.get("drawer") as? JsonObject
        val colors = theme?.get("colors") as? JsonObject
        val input = root["input"] as? JsonObject
        fun JsonObject?.string(name: String, default: String, allowed: Set<String>): String =
            this?.get(name)?.jsonPrimitive?.contentOrNull?.takeIf { it in allowed } ?: default
        fun JsonObject?.number(name: String, default: Int, range: IntRange): Int =
            this?.get(name)?.jsonPrimitive?.intOrNull?.coerceIn(range) ?: default
        fun JsonObject?.color(name: String, default: String): String =
            this?.get(name)?.jsonPrimitive?.contentOrNull?.takeIf { it.matches(Regex("#[0-9a-fA-F]{6}")) } ?: default
        fun JsonObject?.keys(name: String, default: List<Int>): List<Int> =
            this?.get(name)?.jsonArray?.mapNotNull { it.jsonPrimitive.intOrNull } ?: default
        val dots = pinned?.get("pageDots") as? JsonObject
        val gesture = when (drawer.string("openGesture", "swipeUp", setOf("swipeUp", "swipeDown", "swipeLeft", "swipeRight"))) {
            "swipeDown" -> DrawerGesture.DOWN
            "swipeLeft" -> DrawerGesture.LEFT
            "swipeRight" -> DrawerGesture.RIGHT
            else -> DrawerGesture.UP
        }
        val apps = (root["apps"] as? JsonObject) ?: JsonObject(emptyMap())
        val pages = apps["pinnedPages"]?.jsonArray?.map { page -> page.jsonArray.map { it.jsonPrimitive.content } }
            ?: listOf(emptyList())
        val hidden = apps["hidden"]?.jsonArray?.map { it.jsonPrimitive.content }?.toSet() ?: emptySet()
        val overrides = (apps["overrides"] as? JsonObject).orEmpty()
        val labels = overrides.mapNotNull { (key, value) ->
            (value as? JsonObject)?.get("label")?.jsonPrimitive?.contentOrNull?.let { key to it }
        }.toMap()
        return AppSettings(
            pinnedPages = reflowPinnedPages(pages, itemsPerPage), hidden = hidden, labels = labels,
            side = side, alignment = alignment, itemsPerPage = itemsPerPage,
            itemSpacingDp = pinned.number("itemSpacingDp", 24, 0..128),
            edgePaddingDp = pinned.number("edgePaddingDp", 32, 0..128),
            pageDotsVisible = dots?.get("visible")?.jsonPrimitive?.booleanOrNull ?: true,
            drawerGesture = gesture, columns = drawer.number("columns", 4, 1..8), rows = drawer.number("rows", 5, 1..10),
            cell = drawer.string("cell", "iconText", setOf("icon", "text", "iconText")),
            drawerIconSizeDp = drawer.number("iconSizeDp", 56, 16..128),
            pageIndicator = drawer.string("pageIndicator", "text", setOf("none", "text", "dots")),
            background = colors.color("background", "#FFFFFF"), foreground = colors.color("foreground", "#000000"),
            accent = colors.color("accent", "#000000"),
            pressedFeedback = colors.string("pressedFeedback", "invert", setOf("none", "invert")),
            swipeThresholdDp = input.number("swipeThresholdDp", 64, 16..256),
            pageNextKeys = input.keys("pageNextKeys", listOf(93)), pagePrevKeys = input.keys("pagePrevKeys", listOf(92))
        )
    }
}
