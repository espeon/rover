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
    val itemsPerPage: Int = 5
)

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

    fun remapComponents(replacements: Map<String, String>) = write({ current ->
        val pins = current.pinnedPages.flatten().map { replacements[it] ?: it }.distinct()
        val hidden = current.hidden.map { replacements[it] ?: it }.toSet()
        val labels = current.labels.toMutableMap()
        replacements.forEach { (old, new) ->
            if (old != new) labels.remove(old)?.let { labels.putIfAbsent(new, it) }
        }
        current.copy(pinnedPages = reflowPinnedPages(listOf(pins), current.itemsPerPage), hidden = hidden, labels = labels)
    }, replacements)

    private fun write(transform: (AppSettings) -> AppSettings, replacements: Map<String, String>) {
        if (newerCurrent || (!validCurrent && isNewer(backup))) throw java.io.IOException("Config version is newer than this app")
        val next = transform(state.value)
        val apps = (document["apps"] as? JsonObject).orEmpty()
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
        val updated = JsonObject(document + ("apps" to newApps))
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
        val apps = (root["apps"] as? JsonObject) ?: JsonObject(emptyMap())
        val pages = apps["pinnedPages"]?.jsonArray?.map { page -> page.jsonArray.map { it.jsonPrimitive.content } }
            ?: listOf(emptyList())
        val hidden = apps["hidden"]?.jsonArray?.map { it.jsonPrimitive.content }?.toSet() ?: emptySet()
        val overrides = (apps["overrides"] as? JsonObject).orEmpty()
        val labels = overrides.mapNotNull { (key, value) ->
            (value as? JsonObject)?.get("label")?.jsonPrimitive?.contentOrNull?.let { key to it }
        }.toMap()
        return AppSettings(reflowPinnedPages(pages, itemsPerPage), hidden, labels, side, alignment, itemsPerPage)
    }
}
