package vg.nat.rover

import android.content.pm.LauncherActivityInfo
import android.content.pm.LauncherApps
import android.os.Bundle
import android.os.Process
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier

class SettingsActivity : ComponentActivity() {
    private val config by lazy { (application as RoverApplication).config }
    private val launcherApps by lazy { getSystemService(LauncherApps::class.java) }
    private var apps by mutableStateOf<List<LauncherActivityInfo>>(emptyList())

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        overridePendingTransition(0, 0)
        setContent {
            val settings by config.state.collectAsState()
            val palette = remember(settings.background, settings.foreground, settings.accent, settings.pressedFeedback) { settings.palette() }
            var error by remember { mutableStateOf(false) }
            CompositionLocalProvider(LocalPalette provides palette, LocalIndication provides NoIndication) {
                Box(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing)) {
                    SettingsScreen(settings, apps, { key, value ->
                        try { config.updateSetting(key, value) } catch (_: java.io.IOException) { error = true }
                    }, { key ->
                        try { config.update { it.unhide(key) } } catch (_: java.io.IOException) { error = true }
                    }, { key, label ->
                        try {
                            config.update { it.copy(labels = if (label.isEmpty()) it.labels - key else it.labels + (key to label)) }
                        } catch (_: java.io.IOException) { error = true }
                    }, ::finish)
                    if (error) ActionOverlay("Unable to save changes", listOf("OK" to { error = false })) { error = false }
                }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        apps = launcherApps.getActivityList(null, Process.myUserHandle())
    }

    override fun finish() {
        super.finish()
        overridePendingTransition(0, 0)
    }
}
