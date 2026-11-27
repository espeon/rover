package vg.nat.rover

import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class BackupTest {
    @get:Rule val temp = TemporaryFolder()

    @Test fun versionOneBackupRestoresWithMigration() {
        val root = temp.newFolder()
        val file = File(root, "config.json")
        val repository = AppConfigRepository(file)
        val backup = RoverBackup(repository, AssetStore(File(root, "assets")))
        val old = archive("config.json" to """{"schemaVersion":1,"apps":{"pinnedPages":[["pkg/.A"]]},"theme":{"pinned":{"side":"right"}}}""")
        backup.import(old.inputStream(), themeOnly = false)
        assertEquals("right", repository.state.value.side)
        assertEquals(listOf(listOf("pkg/.A")), repository.state.value.pinnedPages)
        assertEquals(2, kotlinx.serialization.json.Json.parseToJsonElement(file.readText()).jsonObject.getValue("schemaVersion").jsonPrimitive.content.toInt())
    }

    @Test fun exportResetAndImportRestoresConfigAndReferencedAssets() {
        val root = temp.newFolder()
        val config = AppConfigRepository(File(root, "config.json"))
        val assets = AssetStore(File(root, "assets"))
        val font = assets.import("font data".byteInputStream(), "fonts", "ttf")
        val image = assets.import("image data".byteInputStream(), "images", "png")
        assets.import("unused".byteInputStream(), "images", "png")
        config.updateFont(TextElement.PINNED, TypographyField.FONT, JsonPrimitive(font))
        config.updateSetting(SettingKey.BACKGROUND_IMAGE, JsonPrimitive(image))
        config.updateSetting(SettingKey.BACKGROUND_TYPE, JsonPrimitive("image"))
        config.update { it.copy(pinnedPages = listOf(listOf("pkg/.Book"))) }
        val backup = RoverBackup(config, assets)
        val archive = ByteArrayOutputStream().also(backup::export).toByteArray()
        val entries = ZipInputStream(archive.inputStream()).use { zip ->
            buildSet { while (true) { val entry = zip.nextEntry ?: break; add(entry.name) } }
        }
        assertEquals(setOf("config.json", font, image), entries)
        backup.reset()
        assertTrue(config.state.value.pinnedPages.flatten().isEmpty())
        assertTrue(assets.resolve(font)!!.isFile)
        backup.import(archive.inputStream(), themeOnly = false)
        assertEquals(listOf(listOf("pkg/.Book")), config.state.value.pinnedPages)
        assertEquals("image", config.state.value.backgroundType)
        assertEquals("font data", assets.resolve(config.state.value.fonts.getValue(TextElement.PINNED).font!!)!!.readText())
        assertEquals("image data", assets.resolve(config.state.value.backgroundOptions.image!!)!!.readText())
        assertEquals(config.state.value, AppConfigRepository(File(root, "config.json")).state.value)
    }

    @Test fun themeOnlyKeepsAppsAndInput() {
        val sourceRoot = temp.newFolder()
        val source = AppConfigRepository(File(sourceRoot, "config.json"))
        val sourceAssets = AssetStore(File(sourceRoot, "assets"))
        val sourceImage = sourceAssets.import("source image".byteInputStream(), "images", "png")
        source.updateAppOverride("source/.App", AppOverrideField.CUSTOM_IMAGE, JsonPrimitive(sourceImage))
        source.updateSetting(SettingKey.PINNED_SIDE, JsonPrimitive("right"))
        source.updateSetting(SettingKey.WIDGET_ENABLED, JsonPrimitive(false))
        source.updateSetting(SettingKey.SWIPE_THRESHOLD, JsonPrimitive(128))
        source.update { it.copy(pinnedPages = listOf(listOf("source/.App"))) }
        val archive = ByteArrayOutputStream().also { RoverBackup(source, sourceAssets).export(it) }.toByteArray()
        val destinationRoot = temp.newFolder()
        val destination = AppConfigRepository(File(destinationRoot, "config.json"))
        val destinationAssets = AssetStore(File(destinationRoot, "assets"))
        val existingImage = destinationAssets.import("existing image".byteInputStream(), "images", "png")
        destination.updateAppOverride("existing/.App", AppOverrideField.CUSTOM_IMAGE, JsonPrimitive(existingImage))
        destination.updateSetting(SettingKey.SWIPE_THRESHOLD, JsonPrimitive(32))
        destination.update { it.copy(pinnedPages = listOf(listOf("existing/.App"))) }
        RoverBackup(destination, destinationAssets).import(archive.inputStream(), themeOnly = true)
        assertEquals("right", destination.state.value.side)
        assertEquals(false, destination.state.value.widgetEnabled)
        assertEquals(32, destination.state.value.swipeThresholdDp)
        assertEquals(listOf(listOf("existing/.App")), destination.state.value.pinnedPages)
        assertEquals(existingImage, destination.state.value.customImages["existing/.App"])
        assertEquals(listOf(File(existingImage).name), File(destinationRoot, "assets/images").list()!!.toList())
    }

    @Test fun invalidArchivesNeverChangeTheCurrentConfig() {
        val root = temp.newFolder()
        val file = File(root, "config.json")
        val config = AppConfigRepository(file)
        config.updateSetting(SettingKey.PINNED_SIDE, JsonPrimitive("right"))
        val before = file.readBytes().toList()
        val backup = RoverBackup(config, AssetStore(File(root, "assets")))
        val complete = archive("config.json" to "{\"schemaVersion\":1}")
        val archives = listOf(
            "not a zip".toByteArray(),
            complete.copyOf(complete.size - 10),
            archive("config.json" to "{bad json"),
            archive("config.json" to "{\"schemaVersion\":3}"),
            archive("config.json" to "{\"schemaVersion\":1}", "../escape" to "bad"),
            archive("config.json" to "{\"schemaVersion\":1,\"theme\":{\"background\":{\"image\":\"images/missing.png\"}}}")
        )
        archives.forEach { data ->
            assertThrows(Exception::class.java) { backup.import(ByteArrayInputStream(data), themeOnly = false) }
            assertEquals(before, file.readBytes().toList())
            assertEquals("right", config.state.value.side)
        }
        assertTrue(!File(root, "escape").exists())
    }

    @Test fun failedConfigSwapRemovesNewAssetsAndKeepsOriginals() {
        val sourceRoot = temp.newFolder()
        val source = AppConfigRepository(File(sourceRoot, "config.json"))
        val sourceAssets = AssetStore(File(sourceRoot, "assets"))
        val font = sourceAssets.import("font".byteInputStream(), "fonts", "ttf")
        source.updateFont(TextElement.PINNED, TypographyField.FONT, JsonPrimitive(font))
        val archive = ByteArrayOutputStream().also { RoverBackup(source, sourceAssets).export(it) }.toByteArray()
        val root = temp.newFolder()
        val file = File(root, "config.json")
        val config = AppConfigRepository(file)
        val assets = AssetStore(File(root, "assets"))
        val original = assets.import("original".byteInputStream(), "fonts", "ttf")
        config.updateFont(TextElement.PINNED, TypographyField.FONT, JsonPrimitive(original))
        val before = file.readText()
        File(root, "config.json.tmp").mkdir()
        assertThrows(Exception::class.java) { RoverBackup(config, assets).import(archive.inputStream(), themeOnly = false) }
        assertEquals(before, file.readText())
        assertEquals(original, config.state.value.fonts.getValue(TextElement.PINNED).font)
        assertEquals(listOf(File(original).name), File(root, "assets/fonts").list()!!.toList())
    }

    @Test fun exportRejectsAConfigFromANewerVersion() {
        val root = temp.newFolder()
        File(root, "config.json").writeText("{\"schemaVersion\":3,\"theme\":{\"future\":true}}")
        val backup = RoverBackup(AppConfigRepository(File(root, "config.json")), AssetStore(File(root, "assets")))
        val failure = assertThrows(java.io.IOException::class.java) { backup.export(ByteArrayOutputStream()) }
        assertTrue(failure.message!!.contains("newer"))
    }

    private fun archive(vararg entries: Pair<String, String>): ByteArray = ByteArrayOutputStream().use { out ->
        ZipOutputStream(out).use { zip -> entries.forEach { (name, value) -> zip.putNextEntry(ZipEntry(name)); zip.write(value.toByteArray()); zip.closeEntry() } }
        out.toByteArray()
    }
}
