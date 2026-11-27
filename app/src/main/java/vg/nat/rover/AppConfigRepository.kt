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
import kotlinx.serialization.json.floatOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put

internal enum class TextElement(val key: String, val defaultSize: Int, val defaultCase: String = "asIs") {
    PINNED("pinned", 28), DRAWER("drawer", 16), SEARCH("search", 18), STATUS("status", 16), INDEX("index", 14, "upper")
}

internal enum class TypographyField(val key: String) {
    FONT("font"), SIZE("sizeSp"), WEIGHT("weight"), ITALIC("italic"), LETTER_SPACING("letterSpacingEm"), CASE("case")
}

internal enum class AppOverrideField(val key: String) { ICON_MODE("iconMode"), CUSTOM_IMAGE("customImage"), DISPLAY("display") }

internal const val CONFIG_VERSION = 2

internal fun migrateConfig(root: JsonObject): JsonObject {
    val version = root["schemaVersion"]?.jsonPrimitive?.intOrNull
        ?: throw java.io.IOException("Config has no valid version")
    if (version > CONFIG_VERSION) throw java.io.IOException("Config was made with a newer version of rover")
    return when (version) {
        1 -> JsonObject(root + ("schemaVersion" to JsonPrimitive(2)))
        2 -> root
        else -> throw java.io.IOException("Unsupported config version")
    }
}

internal data class TextSpec(
    val font: String? = null, val sizeSp: Int, val weight: Int = 400, val italic: Boolean = false,
    val letterSpacingEm: Float = 0f, val letterCase: String = "asIs"
)

internal data class SearchOptions(
    val enabled: Boolean = true, val position: String = "top", val autoOpenKeyboard: Boolean = false,
    val includeHidden: Boolean = false, val launchOnEnter: Boolean = true
)

internal data class LetterIndexOptions(val enabled: Boolean = true, val side: String = "right")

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
    val pagePrevKeys: List<Int> = listOf(92),
    val fonts: Map<TextElement, TextSpec> = TextElement.entries.associateWith { TextSpec(sizeSp = it.defaultSize, letterCase = it.defaultCase) },
    val pinnedDisplay: String = "text",
    val pinnedIconSizeDp: Int = 48,
    val iconMode: String = "monochrome",
    val monochromeFallback: String = "grayscale",
    val iconTint: String = "foreground",
    val iconModes: Map<String, String> = emptyMap(),
    val customImages: Map<String, String> = emptyMap(),
    val displayModes: Map<String, String> = emptyMap(),
    val backgroundType: String = "solid",
    val backgroundOptions: BackgroundOptions = BackgroundOptions(),
    val search: SearchOptions = SearchOptions(),
    val letterIndex: LetterIndexOptions = LetterIndexOptions(),
    val status: StatusOptions = StatusOptions(),
    val fullRefreshEveryNPages: Int = 0,
    val widgetEnabled: Boolean = true,
    val widgetPlacement: String = "top",
    val widgetAlignment: String = "center",
    val widgetBackground: String = "solid",
    val widgetClockSizeSp: Int = 32,
    val widgetDetailsSizeSp: Int = 16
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
    PAGE_PREV_KEYS(listOf("input", "pagePrevKeys")),
    PINNED_DISPLAY(listOf("theme", "pinned", "display")),
    PINNED_ICON_SIZE(listOf("theme", "pinned", "iconSizeDp")),
    ICON_MODE(listOf("theme", "icons", "mode")),
    ICON_FALLBACK(listOf("theme", "icons", "monochromeFallback")),
    ICON_TINT(listOf("theme", "icons", "tint")),
    BACKGROUND_TYPE(listOf("theme", "background", "type")),
    BACKGROUND_IMAGE(listOf("theme", "background", "image")),
    BACKGROUND_FIT(listOf("theme", "background", "fit")),
    BOOST_ENABLED(listOf("theme", "background", "boost", "enabled")),
    BOOST_SATURATION(listOf("theme", "background", "boost", "saturation")),
    BOOST_CONTRAST(listOf("theme", "background", "boost", "contrast")),
    POSTERIZE_LEVELS(listOf("theme", "background", "boost", "posterizeLevels")),
    SCRIM_COLOR(listOf("theme", "background", "scrim", "color")),
    SCRIM_OPACITY(listOf("theme", "background", "scrim", "opacity")),
    SEARCH_ENABLED(listOf("theme", "drawer", "search", "enabled")),
    SEARCH_POSITION(listOf("theme", "drawer", "search", "position")),
    SEARCH_AUTO_KEYBOARD(listOf("theme", "drawer", "search", "autoOpenKeyboard")),
    SEARCH_INCLUDE_HIDDEN(listOf("theme", "drawer", "search", "includeHidden")),
    SEARCH_LAUNCH_ON_ENTER(listOf("theme", "drawer", "search", "launchOnEnter")),
    INDEX_ENABLED(listOf("theme", "drawer", "letterIndex", "enabled")),
    INDEX_SIDE(listOf("theme", "drawer", "letterIndex", "side")),
    STATUS_ENABLED(listOf("theme", "status", "enabled")),
    STATUS_POSITION(listOf("theme", "status", "position")),
    STATUS_ALIGNMENT(listOf("theme", "status", "alignment")),
    STATUS_ITEMS(listOf("theme", "status", "items")),
    STATUS_CLOCK_PATTERN(listOf("theme", "status", "clockPattern")),
    STATUS_DATE_PATTERN(listOf("theme", "status", "datePattern")),
    STATUS_SEPARATOR(listOf("theme", "status", "separator")),
    FULL_REFRESH_INTERVAL(listOf("eink", "fullRefreshEveryNPages")),
    WIDGET_ENABLED(listOf("theme", "widgets", "enabled")),
    WIDGET_PLACEMENT(listOf("theme", "widgets", "placement")),
    WIDGET_ALIGNMENT(listOf("theme", "widgets", "alignment")),
    WIDGET_BACKGROUND(listOf("theme", "widgets", "background")),
    WIDGET_CLOCK_SIZE(listOf("theme", "widgets", "clockSizeSp")),
    WIDGET_DETAILS_SIZE(listOf("theme", "widgets", "detailsSizeSp"))
}

internal class AppConfigRepository(private val file: File) {
    private val json = Json { prettyPrint = true }
    private val backup = File(file.parentFile, "${file.name}.bak")
    private fun isNewer(source: File): Boolean = runCatching {
        (json.parseToJsonElement(source.readText()).jsonObject["schemaVersion"]?.jsonPrimitive?.intOrNull ?: 0) > CONFIG_VERSION
    }.getOrDefault(false)
    private val newerCurrent = isNewer(file)
    private var validCurrent = false
    private var document: JsonObject = read(file)?.also { validCurrent = true }
        ?: read(backup) ?: buildJsonObject { put("schemaVersion", CONFIG_VERSION) }
    private val mutableState = MutableStateFlow(parseApps(document))
    val state: StateFlow<AppSettings> = mutableState

    @Synchronized fun snapshot(): JsonObject {
        if (newerCurrent || (!validCurrent && isNewer(backup))) throw java.io.IOException("Config version is newer than this app")
        return document
    }

    fun validate(root: JsonObject): AppSettings {
        val migrated = migrateConfig(root)
        return try { parseApps(migrated) } catch (failure: Exception) { throw java.io.IOException("Invalid backup config", failure) }
    }

    @Synchronized fun replace(root: JsonObject) {
        val migrated = migrateConfig(root)
        val next = validate(migrated)
        persist(migrated, next)
    }

    @Synchronized fun update(transform: (AppSettings) -> AppSettings) = write(transform, emptyMap())

    fun updateSetting(key: SettingKey, value: kotlinx.serialization.json.JsonElement) = updateSettings(mapOf(key to value))

    @Synchronized fun updateSettings(values: Map<SettingKey, kotlinx.serialization.json.JsonElement>) {
        val next = values.entries.fold(document) { root, (key, value) -> replacePath(root, key.path, value) }
        write({ parseApps(next) }, emptyMap(), next)
    }

    fun updateFont(element: TextElement, field: TypographyField, value: kotlinx.serialization.json.JsonElement) =
        updatePath(listOf("theme", "fonts", element.key, field.key), value)

    fun updateAppOverride(key: String, field: AppOverrideField, value: kotlinx.serialization.json.JsonElement) =
        updateAppOverrides(key, mapOf(field to value))

    @Synchronized fun updateAppOverrides(key: String, values: Map<AppOverrideField, kotlinx.serialization.json.JsonElement>) {
        val next = values.entries.fold(document) { root, (field, value) ->
            replacePath(root, listOf("apps", "overrides", key, field.key), value)
        }
        write({ parseApps(next) }, emptyMap(), next)
    }

    private fun replacePath(root: JsonObject, path: List<String>, value: kotlinx.serialization.json.JsonElement): JsonObject {
        val name = path.first()
        val child = if (path.size == 1) value else replacePath(root[name] as? JsonObject ?: JsonObject(emptyMap()), path.drop(1), value)
        return JsonObject(root + (name to child))
    }

    @Synchronized private fun updatePath(path: List<String>, value: kotlinx.serialization.json.JsonElement) {
        val nextDocument = replacePath(document, path, value)
        write({ parseApps(nextDocument) }, emptyMap(), nextDocument)
    }

    @Synchronized fun remapComponents(replacements: Map<String, String>) = write({ current ->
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
        persist(updated, next)
    }

    private fun persist(updated: JsonObject, next: AppSettings) {
        if (newerCurrent || (!validCurrent && isNewer(backup))) throw java.io.IOException("Config version is newer than this app")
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
        val root = migrateConfig(json.parseToJsonElement(source.readText()).jsonObject)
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
        val eink = root["eink"] as? JsonObject
        val icons = theme?.get("icons") as? JsonObject
        val backgroundSettings = theme?.get("background") as? JsonObject
        val fontSettings = theme?.get("fonts") as? JsonObject
        val search = drawer?.get("search") as? JsonObject
        val letterIndex = drawer?.get("letterIndex") as? JsonObject
        val status = theme?.get("status") as? JsonObject
        val widgets = theme?.get("widgets") as? JsonObject
        val boost = backgroundSettings?.get("boost") as? JsonObject
        val scrim = backgroundSettings?.get("scrim") as? JsonObject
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
        fun overrideValues(field: String): Map<String, String> = overrides.mapNotNull { (key, value) ->
            (value as? JsonObject)?.get(field)?.jsonPrimitive?.contentOrNull?.let { key to it }
        }.toMap()
        val fonts = TextElement.entries.associateWith { element ->
            val font = fontSettings?.get(element.key) as? JsonObject
            TextSpec(
                font = font?.get("font")?.jsonPrimitive?.contentOrNull,
                sizeSp = font.number("sizeSp", element.defaultSize, 8..96),
                weight = font.number("weight", 400, 100..900),
                italic = font?.get("italic")?.jsonPrimitive?.booleanOrNull ?: false,
                letterSpacingEm = font?.get("letterSpacingEm")?.jsonPrimitive?.floatOrNull?.coerceIn(-0.5f, 0.5f) ?: 0f,
                letterCase = font.string("case", element.defaultCase, setOf("asIs", "lower", "upper", "title"))
            )
        }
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
            pageNextKeys = input.keys("pageNextKeys", listOf(93)), pagePrevKeys = input.keys("pagePrevKeys", listOf(92)),
            fonts = fonts,
            pinnedDisplay = pinned.string("display", "text", setOf("text", "icon", "iconText")),
            pinnedIconSizeDp = pinned.number("iconSizeDp", 48, 16..128),
            iconMode = icons.string("mode", "monochrome", setOf("original", "grayscale", "monochrome")),
            monochromeFallback = icons.string("monochromeFallback", "grayscale", setOf("original", "grayscale")),
            iconTint = icons?.get("tint")?.jsonPrimitive?.contentOrNull?.takeIf { it == "foreground" || it == "accent" || it.matches(Regex("#[0-9a-fA-F]{6}")) } ?: "foreground",
            iconModes = overrideValues("iconMode"), customImages = overrideValues("customImage"), displayModes = overrideValues("display"),
            backgroundType = backgroundSettings.string("type", "solid", setOf("solid", "image")),
            backgroundOptions = BackgroundOptions(
                image = backgroundSettings?.get("image")?.jsonPrimitive?.contentOrNull,
                fit = backgroundSettings.string("fit", "fill", setOf("fill", "fit", "center")),
                boostEnabled = boost?.get("enabled")?.jsonPrimitive?.booleanOrNull ?: true,
                saturation = boost?.get("saturation")?.jsonPrimitive?.floatOrNull?.coerceIn(0f, 3f) ?: 1.4f,
                contrast = boost?.get("contrast")?.jsonPrimitive?.floatOrNull?.coerceIn(0f, 3f) ?: 1.2f,
                posterizeLevels = boost.number("posterizeLevels", 0, 0..16).let { if (it < 2) 0 else it },
                scrimColor = scrim.color("color", "#FFFFFF"),
                scrimOpacity = scrim?.get("opacity")?.jsonPrimitive?.floatOrNull?.coerceIn(0f, 1f) ?: 0f
            ),
            search = SearchOptions(
                enabled = search?.get("enabled")?.jsonPrimitive?.booleanOrNull ?: true,
                position = search.string("position", "top", setOf("top", "bottom")),
                autoOpenKeyboard = search?.get("autoOpenKeyboard")?.jsonPrimitive?.booleanOrNull ?: false,
                includeHidden = search?.get("includeHidden")?.jsonPrimitive?.booleanOrNull ?: false,
                launchOnEnter = search?.get("launchOnEnter")?.jsonPrimitive?.booleanOrNull ?: true
            ),
            letterIndex = LetterIndexOptions(
                enabled = letterIndex?.get("enabled")?.jsonPrimitive?.booleanOrNull ?: true,
                side = letterIndex.string("side", "right", setOf("left", "right"))
            ),
            fullRefreshEveryNPages = eink.number("fullRefreshEveryNPages", 0, 0..100),
            widgetEnabled = widgets?.get("enabled")?.jsonPrimitive?.booleanOrNull ?: true,
            widgetPlacement = widgets.string("placement", "top", setOf("auto", "top", "bottom", "left", "right", "nearAbove", "nearBelow")),
            widgetAlignment = widgets.string("alignment", "center", setOf("start", "center", "end")),
            widgetBackground = widgets.string("background", "solid", setOf("solid", "none")),
            widgetClockSizeSp = widgets.number("clockSizeSp", 32, 16..96),
            widgetDetailsSizeSp = widgets.number("detailsSizeSp", 16, 8..48),
            status = StatusOptions(
                enabled = status?.get("enabled")?.jsonPrimitive?.booleanOrNull ?: false,
                position = status.string("position", "top", setOf("top", "bottom")),
                alignment = status.string("alignment", "start", setOf("start", "center", "end")),
                items = status?.get("items")?.jsonArray?.mapNotNull { it.jsonPrimitive.contentOrNull?.takeIf { item -> item in setOf("clock", "date", "battery") } }?.distinct() ?: listOf("clock", "date", "battery"),
                clockPattern = status?.get("clockPattern")?.jsonPrimitive?.contentOrNull ?: "HH:mm",
                datePattern = status?.get("datePattern")?.jsonPrimitive?.contentOrNull ?: "EEE d MMM",
                separator = status?.get("separator")?.jsonPrimitive?.contentOrNull ?: "  ·  "
            )
        )
    }
}
