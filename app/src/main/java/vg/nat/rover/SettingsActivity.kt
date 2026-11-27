package vg.nat.rover

import android.content.pm.LauncherActivityInfo
import android.content.pm.LauncherApps
import android.os.Bundle
import android.os.Process
import android.provider.OpenableColumns
import androidx.activity.result.contract.ActivityResultContracts
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalCursorBlinkEnabled

class SettingsActivity : ComponentActivity() {
    private val config by lazy { (application as RoverApplication).config }
    private val launcherApps by lazy { getSystemService(LauncherApps::class.java) }
    private var apps by mutableStateOf<List<LauncherActivityInfo>>(emptyList())
    private var error by mutableStateOf<String?>(null)
    private var fontTarget: TextElement? = null
    private var backupThemeOnly = false
    private var busy by mutableStateOf(false)
    private val backup by lazy { RoverBackup(config, (application as RoverApplication).assets) }
    private val imports = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val exportPicker = registerForActivityResult(ActivityResultContracts.CreateDocument("application/octet-stream")) { uri ->
        if (uri != null) imports.launch {
            busy = true
            try {
                withContext(Dispatchers.IO) {
                    val output = contentResolver.openOutputStream(uri) ?: throw java.io.IOException("Unable to write backup")
                    backup.export(output)
                }
                error = "Backup exported"
            } catch (failure: java.io.IOException) {
                error = failure.message ?: "Unable to export backup"
            } catch (_: SecurityException) {
                error = "Unable to write backup"
            } finally { busy = false }
        }
    }
    private val backupPicker = registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) imports.launch {
            busy = true
            try {
                withContext(Dispatchers.IO) {
                    val input = contentResolver.openInputStream(uri) ?: throw java.io.IOException("Unable to read backup")
                    backup.import(input, backupThemeOnly)
                }
                error = "Backup imported"
            } catch (failure: java.io.IOException) {
                error = failure.message ?: "Unable to import backup"
            } catch (_: SecurityException) {
                error = "Unable to read backup"
            } catch (_: IllegalArgumentException) {
                error = "Invalid backup"
            } finally { busy = false }
        }
    }
    private val fontPicker = registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        val element = fontTarget
        fontTarget = null
        if (uri != null && element != null) imports.launch {
            try {
                val path = withContext(Dispatchers.IO) {
                    val name = contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
                        if (cursor.moveToFirst()) cursor.getString(0) else null
                    }
                    val suffix = name?.substringAfterLast('.', "")?.lowercase(java.util.Locale.ROOT)
                    val extension = when (suffix) {
                        "ttf", "otf" -> suffix
                        else -> when (contentResolver.getType(uri)) {
                            "font/otf", "application/x-font-opentype" -> "otf"
                            "font/ttf", "application/x-font-ttf", "application/font-sfnt" -> "ttf"
                            else -> throw java.io.IOException("Choose a TTF or OTF font file")
                        }
                    }
                    val store = (application as RoverApplication).assets
                    val input = contentResolver.openInputStream(uri) ?: throw java.io.IOException("Unable to read font")
                    val saved = store.import(input, "fonts", extension)
                    if (store.loadFont(saved) == null) {
                        store.resolve(saved)?.delete()
                        throw java.io.IOException("That font file could not be read")
                    }
                    saved
                }
                config.updateFont(element, TypographyField.FONT, kotlinx.serialization.json.JsonPrimitive(path))
            } catch (failure: java.io.IOException) {
                error = failure.message ?: "Unable to import font"
            } catch (_: SecurityException) {
                error = "Unable to read font"
            } catch (_: IllegalArgumentException) {
                error = "Unable to read font"
            }
        }
    }

    private val backgroundPicker = registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) imports.launch {
            try {
                val path = importImageDocument(this@SettingsActivity, uri, (application as RoverApplication).assets)
                config.updateSettings(mapOf(
                    SettingKey.BACKGROUND_TYPE to kotlinx.serialization.json.JsonPrimitive("image"),
                    SettingKey.BACKGROUND_IMAGE to kotlinx.serialization.json.JsonPrimitive(path)
                ))
            } catch (failure: java.io.IOException) {
                error = failure.message ?: "Unable to import image"
            } catch (_: SecurityException) {
                error = "Unable to read image"
            } catch (_: IllegalArgumentException) {
                error = "Unable to read image"
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.setDecorFitsSystemWindows(false)
        fontTarget = savedInstanceState?.getString("fontTarget")?.let { value -> TextElement.entries.firstOrNull { it.key == value } }
        backupThemeOnly = savedInstanceState?.getBoolean("backupThemeOnly") ?: false
        overridePendingTransition(0, 0)
        setContent {
            val settings by config.state.collectAsState()
            val palette = remember(settings.background, settings.foreground, settings.accent, settings.pressedFeedback) { settings.palette() }
            CompositionLocalProvider(LocalPalette provides palette, LocalIndication provides NoIndication, LocalCursorBlinkEnabled provides false) {
                Box(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.systemBars.union(WindowInsets.displayCutout))) {
                    SettingsScreen(settings, apps, { key, value ->
                        try { config.updateSetting(key, value) } catch (_: java.io.IOException) { error = "Unable to save changes" }
                    }, { key ->
                        try { config.update { it.unhide(key) } } catch (_: java.io.IOException) { error = "Unable to save changes" }
                    }, { key, label ->
                        try {
                            config.update { it.copy(labels = if (label.isEmpty()) it.labels - key else it.labels + (key to label)) }
                        } catch (_: java.io.IOException) { error = "Unable to save changes" }
                    }, ::finish, { element, field, value ->
                        try { config.updateFont(element, field, value) } catch (_: java.io.IOException) { error = "Unable to save changes" }
                    }, { element ->
                        fontTarget = element
                        fontPicker.launch(arrayOf("font/*", "application/octet-stream", "application/x-font-ttf", "application/x-font-opentype"))
                        overridePendingTransition(0, 0)
                    }, {
                        backgroundPicker.launch(arrayOf("image/png", "image/jpeg", "image/webp"))
                        overridePendingTransition(0, 0)
                    }, {
                        exportPicker.launch("rover-backup.rover")
                        overridePendingTransition(0, 0)
                    }, { themeOnly ->
                        backupThemeOnly = themeOnly
                        backupPicker.launch(arrayOf("application/zip", "application/octet-stream"))
                        overridePendingTransition(0, 0)
                    }, {
                        try { backup.reset() } catch (_: java.io.IOException) { error = "Unable to reset settings" }
                    })
                    if (busy) {
                        BackHandler { }
                        ActionOverlay("Working…", emptyList()) { }
                    }
                    error?.let { message -> ActionOverlay(message, listOf("OK" to { error = null })) { error = null } }
                }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        apps = launcherApps.getActivityList(null, Process.myUserHandle())
    }

    override fun onSaveInstanceState(outState: Bundle) {
        fontTarget?.let { outState.putString("fontTarget", it.key) }
        outState.putBoolean("backupThemeOnly", backupThemeOnly)
        super.onSaveInstanceState(outState)
    }

    override fun onDestroy() {
        imports.cancel()
        super.onDestroy()
    }

    override fun finish() {
        super.finish()
        overridePendingTransition(0, 0)
    }
}
