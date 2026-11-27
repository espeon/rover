package vg.nat.rover

import java.io.File
import java.io.IOException
import java.io.InputStream
import java.io.OutputStream
import java.util.zip.ZipEntry
import java.util.zip.CheckedInputStream
import java.util.zip.CRC32
import java.util.zip.ZipOutputStream
import java.util.zip.ZipFile
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.put

internal class RoverBackup(private val config: AppConfigRepository, private val assets: AssetStore) {
    fun export(output: OutputStream) {
        val document = config.snapshot()
        val paths = mutableSetOf<String>()
        rewriteReferences(document, true) { paths.add(it); it }
        ZipOutputStream(output).use { zip ->
            zip.putNextEntry(ZipEntry("config.json"))
            zip.write(document.toString().toByteArray(Charsets.UTF_8))
            zip.closeEntry()
            paths.sorted().forEach { path ->
                requireAssetName(path)
                val file = assets.resolve(path)?.takeIf { it.isFile } ?: throw IOException("A referenced asset is missing: $path")
                zip.putNextEntry(ZipEntry(path))
                file.inputStream().use { it.copyTo(zip) }
                zip.closeEntry()
            }
        }
    }

    fun import(input: InputStream, themeOnly: Boolean) {
        val stage = assets.stagingDirectory()
        val copied = mutableListOf<String>()
        try {
            val files = mutableMapOf<String, File>()
            val archive = File(stage, "archive")
            input.use { source -> archive.outputStream().use { source.copyTo(it) } }
            ZipFile(archive).use { zip ->
                val entries = zip.entries()
                while (entries.hasMoreElements()) {
                    val entry = entries.nextElement()
                    if (entry.isDirectory && entry.name in setOf("fonts/", "images/")) continue
                    if (entry.name != "config.json") requireAssetName(entry.name)
                    if (files.containsKey(entry.name)) throw IOException("Duplicate file in backup")
                    if (entry.size < 0 || entry.size > stage.usableSpace) throw IOException("Not enough space to import backup")
                    if (entry.name == "config.json" && entry.size > 1024 * 1024) throw IOException("Backup config is too large")
                    val target = File(stage, files.size.toString())
                    val checksum = CRC32()
                    CheckedInputStream(zip.getInputStream(entry), checksum).use { source ->
                        target.outputStream().use { output ->
                            val buffer = ByteArray(DEFAULT_BUFFER_SIZE)
                            var total = 0L
                            while (true) {
                                val read = source.read(buffer)
                                if (read < 0) break
                                total += read
                                if (total > entry.size) throw IOException("Damaged file in backup")
                                output.write(buffer, 0, read)
                            }
                        }
                    }
                    if (checksum.value != entry.crc || target.length() != entry.size) throw IOException("Damaged file in backup")
                    files[entry.name] = target
                }
            }
            val configFile = files["config.json"] ?: throw IOException("Backup has no config.json")
            val imported = try { Json.parseToJsonElement(configFile.readText()).jsonObject }
                catch (failure: Exception) { throw IOException("Invalid backup config", failure) }
            config.validate(imported)
            rewriteReferences(imported, true) { path ->
                requireAssetName(path)
                if (files[path] == null) throw IOException("Backup is missing a referenced asset: $path")
                path
            }
            val replacements = mutableMapOf<String, String>()
            val rewritten = rewriteReferences(imported, !themeOnly) { path ->
                replacements.getOrPut(path) {
                    val newPath = files.getValue(path).inputStream().use { source ->
                        assets.import(source, path.substringBefore('/'), path.substringAfterLast('.'))
                    }
                    copied.add(newPath)
                    newPath
                }
            }
            synchronized(config) {
                val next = if (themeOnly) {
                    val current = config.snapshot().toMutableMap()
                    val theme = rewritten["theme"]
                    if (theme == null) current.remove("theme") else current["theme"] = theme
                    JsonObject(current)
                } else rewritten
                config.replace(next)
            }
            copied.clear()
        } finally {
            copied.forEach { assets.resolve(it)?.delete() }
            stage.deleteRecursively()
        }
    }

    fun reset() = config.replace(buildJsonObject { put("schemaVersion", CONFIG_VERSION) })

    private fun requireAssetName(path: String) {
        val valid = Regex("fonts/[A-Za-z0-9_-]+\\.(ttf|otf)|images/[A-Za-z0-9_-]+\\.(png|jpg|webp)")
        if (!valid.matches(path)) throw IOException("Invalid asset path in backup")
    }

    private fun rewriteReferences(root: JsonObject, includeApps: Boolean, rewrite: (String) -> String): JsonObject {
        fun replaceField(parent: JsonObject, field: String): JsonObject {
            val value = parent[field] as? JsonPrimitive ?: return parent
            val path = value.contentOrNull ?: return parent
            if (!value.isString) throw IOException("Invalid asset reference")
            return JsonObject(parent + (field to JsonPrimitive(rewrite(path))))
        }
        fun replaceObject(parent: JsonObject, name: String, transform: (JsonObject) -> JsonObject): JsonObject {
            val child = parent[name] as? JsonObject ?: return parent
            return JsonObject(parent + (name to transform(child)))
        }
        var result = replaceObject(root, "theme") { theme ->
            val fonts = replaceObject(theme, "fonts") { items ->
                JsonObject(items.mapValues { (_, value) -> if (value is JsonObject) replaceField(value, "font") else value })
            }
            replaceObject(fonts, "background") { replaceField(it, "image") }
        }
        if (includeApps) result = replaceObject(result, "apps") { apps ->
            replaceObject(apps, "overrides") { items ->
                JsonObject(items.mapValues { (_, value) -> if (value is JsonObject) replaceField(value, "customImage") else value })
            }
        }
        return result
    }
}
