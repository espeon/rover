package vg.nat.rover

import android.app.ActivityOptions
import android.content.Intent
import android.content.ComponentName
import android.net.Uri
import android.provider.Settings
import android.content.pm.LauncherActivityInfo
import android.content.pm.LauncherApps
import android.content.pm.PackageManager
import android.os.Bundle
import android.os.Process
import android.view.KeyEvent
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.IndicationNodeFactory
import androidx.compose.foundation.interaction.InteractionSource
import androidx.compose.foundation.background
import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.ContentDrawScope
import androidx.compose.ui.node.DrawModifierNode
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.text.Collator
import kotlin.math.abs

private object NoIndication : IndicationNodeFactory {
    override fun create(interactionSource: InteractionSource): androidx.compose.ui.Modifier.Node = NoIndicationNode()
    override fun equals(other: Any?) = other === this
    override fun hashCode() = 0
}

private class NoIndicationNode : androidx.compose.ui.Modifier.Node(), DrawModifierNode {
    override fun ContentDrawScope.draw() = drawContent()
}

class HomeActivity : ComponentActivity() {
    private val launcherApps by lazy { getSystemService(LauncherApps::class.java) }
    private val config by lazy { AppConfigRepository(java.io.File(filesDir, "config.json")) }
    private var apps by mutableStateOf<List<LauncherActivityInfo>>(emptyList())
    private var drawerOpen by mutableStateOf(false)
    private var page by mutableIntStateOf(0)
    private var error by mutableStateOf<String?>(null)
    private var pinnedPage by mutableIntStateOf(0)
    private var menuApp by mutableStateOf<LauncherActivityInfo?>(null)
    private var menuPinned by mutableStateOf(false)
    private var renaming by mutableStateOf(false)
    private var choosingPage by mutableStateOf(false)
    private var showingHidden by mutableStateOf(false)
    private var hiddenPage by mutableIntStateOf(0)
    private val callback = object : LauncherApps.Callback() {
        override fun onPackageAdded(packageName: String, user: android.os.UserHandle) = refreshApps()
        override fun onPackageRemoved(packageName: String, user: android.os.UserHandle) {
            refreshApps()
            if (user == Process.myUserHandle()) removeUninstalledPins(packageName)
        }
        override fun onPackageChanged(packageName: String, user: android.os.UserHandle) = refreshApps()
        override fun onPackagesAvailable(packageNames: Array<out String>, user: android.os.UserHandle, replacing: Boolean) = refreshApps()
        override fun onPackagesUnavailable(packageNames: Array<out String>, user: android.os.UserHandle, replacing: Boolean) = refreshApps()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        overridePendingTransition(0, 0)
        setContent {
            CompositionLocalProvider(LocalIndication provides NoIndication) {
                val settings by config.state.collectAsState()
                val drawerApps = remember(apps, settings) {
                    val collator = Collator.getInstance()
                    apps.filter { it.key() !in settings.hidden }.sortedWith { a, b ->
                        collator.compare(a.displayLabel(settings), b.displayLabel(settings))
                    }
                }
                BackHandler {
                    if (showingHidden) showingHidden = false else if (menuApp != null) closeMenu() else if (drawerOpen) closeDrawer() else error = null
                }
                val threshold = with(LocalDensity.current) { 64.dp.toPx() }
                val focusRequester = remember { FocusRequester() }
                LaunchedEffect(Unit) { focusRequester.requestFocus() }
                Box(
                    Modifier.fillMaxSize().background(Color.White).windowInsetsPadding(WindowInsets.safeDrawing)
                        .onPreviewKeyEvent { event ->
                            val key = event.nativeKeyEvent
                            if (drawerOpen && menuApp == null && !showingHidden && (key.keyCode == KeyEvent.KEYCODE_PAGE_DOWN || key.keyCode == KeyEvent.KEYCODE_PAGE_UP)) {
                                if (key.action == KeyEvent.ACTION_DOWN && key.repeatCount == 0) {
                                    changePage(if (key.keyCode == KeyEvent.KEYCODE_PAGE_DOWN) 1 else -1)
                                }
                                true
                            } else false
                        }
                        .focusRequester(focusRequester).focusable()
                        .pointerInput(drawerOpen, threshold, menuApp, showingHidden) {
                            awaitEachGesture {
                                val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                                var position = down.position
                                var handled = false
                                do {
                                    val event = awaitPointerEvent(PointerEventPass.Initial)
                                    val change = event.changes.firstOrNull { it.id == down.id } ?: break
                                    position = change.position
                                    val dx = position.x - down.position.x
                                    val dy = position.y - down.position.y
                                    if (menuApp == null && !showingHidden && !handled && maxOf(abs(dx), abs(dy)) >= threshold) {
                                        handled = true
                                        if (drawerOpen) {
                                            if (abs(dx) > abs(dy)) changePage(if (dx < 0) 1 else -1)
                                            else if (dy > 0) closeDrawer()
                                        } else if (abs(dy) > abs(dx) && dy < 0) {
                                            openDrawer()
                                        } else if (abs(dx) > abs(dy)) {
                                            changePinnedPage(if (dx < 0) 1 else -1)
                                        }
                                        change.consume()
                                    } else if (handled) {
                                        change.consume()
                                    }
                                } while (event.changes.any { it.pressed })
                            }
                        }
                ) {
                    if (drawerOpen) {
                        Drawer(drawerApps, page, settings, ::launchApp, { app -> openMenu(app, pinned = false) }) {
                            hiddenPage = 0
                            showingHidden = true
                        }
                    } else {
                        Home(settings.pinnedPages, pinnedPage, apps, settings, { pinnedPage = it }, ::launchApp) { app ->
                            openMenu(app, pinned = true)
                        }
                    }
                    if (showingHidden) {
                        val hidden = settings.hidden.sortedBy { key -> apps.firstOrNull { it.key() == key }?.displayLabel(settings) ?: key }
                        val pages = pageCount(hidden.size, 6)
                        val actions = buildList<Pair<String, () -> Unit>> {
                            hidden.drop(hiddenPage * 6).take(6).forEach { key ->
                                val label = apps.firstOrNull { it.key() == key }?.displayLabel(settings) ?: key
                                add(label to { updateApps { it.unhide(key) }; showingHidden = false })
                            }
                            if (hiddenPage > 0) add("Previous page" to { hiddenPage-- })
                            if (hiddenPage + 1 < pages) add("Next page" to { hiddenPage++ })
                        }
                        ActionOverlay("Hidden apps", actions) { showingHidden = false }
                    }
                    menuApp?.let { app ->
                        when {
                            renaming -> RenameOverlay(app.displayLabel(settings), { label ->
                                updateApps { current ->
                                    current.copy(labels = if (label.isEmpty()) current.labels - app.key() else current.labels + (app.key() to label))
                                }
                                closeMenu()
                            }, ::closeMenu)
                            choosingPage -> ActionOverlay("Move to page", settings.pinnedPages.indices.map { index ->
                                "Page ${index + 1}" to { updateApps { it.moveToPage(app.key(), index) }; closeMenu() }
                            }, ::closeMenu)
                            else -> ActionOverlay(app.displayLabel(settings), menuActions(app), ::closeMenu)
                        }
                    }
                    error?.let { message ->
                        BasicText(message, Modifier.align(Alignment.BottomCenter).padding(16.dp),
                            style = TextStyle(color = Color.Black, fontSize = 16.sp))
                    }
                }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        launcherApps.registerCallback(callback)
        refreshApps()
    }

    override fun onPause() {
        launcherApps.unregisterCallback(callback)
        super.onPause()
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        closeMenu()
        showingHidden = false
        closeDrawer()
        pinnedPage = 0
    }

    private fun refreshApps() {
        val collator = Collator.getInstance()
        apps = launcherApps.getActivityList(null, Process.myUserHandle())
            .sortedWith { a, b -> collator.compare(a.label.toString(), b.label.toString()) }
        page = movePage(page, 0, pageCount(visibleAppCount(), PAGE_SIZE))
        val available = apps.associateBy { it.key() }
        val replacements = apps.groupBy { it.componentName.packageName }
        val current = config.state.value
        val replacementsByKey = current.pinnedPages.flatten().mapNotNull { key ->
            if (key in available) null else {
                val component = ComponentName.unflattenFromString(key)
                if (component == null || activityExists(component)) null
                else replacements[component.packageName]?.firstOrNull()?.key()?.let { key to it }
            }
        }.toMap()
        if (replacementsByKey.isNotEmpty()) saveApps { config.remapComponents(replacementsByKey) }
    }

    private fun visibleAppCount(): Int = apps.count { it.key() !in config.state.value.hidden }
    private fun openDrawer() { error = null; page = 0; drawerOpen = true }
    private fun closeDrawer() { drawerOpen = false; page = 0 }
    private fun changePage(offset: Int) { page = movePage(page, offset, pageCount(visibleAppCount(), PAGE_SIZE)) }
    private fun changePinnedPage(offset: Int) { pinnedPage = movePage(pinnedPage, offset, config.state.value.pinnedPages.size) }
    private fun openMenu(app: LauncherActivityInfo, pinned: Boolean) { menuApp = app; menuPinned = pinned }
    private fun closeMenu() { menuApp = null; renaming = false; choosingPage = false }

    private fun updateApps(transform: (AppSettings) -> AppSettings) = saveApps { config.update(transform) }

    private fun saveApps(save: () -> Unit) {
        try {
            save()
            pinnedPage = movePage(pinnedPage, 0, config.state.value.pinnedPages.size)
            page = movePage(page, 0, pageCount(visibleAppCount(), PAGE_SIZE))
        } catch (_: java.io.IOException) {
            error = "Unable to save changes"
        }
    }

    private fun activityExists(component: ComponentName): Boolean = try {
        packageManager.getActivityInfo(component, PackageManager.ComponentInfoFlags.of(PackageManager.MATCH_DISABLED_COMPONENTS.toLong()))
        true
    } catch (_: PackageManager.NameNotFoundException) {
        false
    }

    private fun removeUninstalledPins(packageName: String) {
        try {
            packageManager.getPackageInfo(packageName, PackageManager.PackageInfoFlags.of(PackageManager.MATCH_DISABLED_COMPONENTS.toLong()))
            return
        } catch (_: PackageManager.NameNotFoundException) {
            // The package is no longer installed.
        }
        val current = config.state.value
        val filtered = current.pinnedPages.map { page -> page.filterNot { ComponentName.unflattenFromString(it)?.packageName == packageName } }
        if (filtered != current.pinnedPages) updateApps { it.copy(pinnedPages = reflowPinnedPages(filtered, it.itemsPerPage)) }
    }

    private fun menuActions(app: LauncherActivityInfo): List<Pair<String, () -> Unit>> = buildList {
        val key = app.key()
        if (menuPinned) {
            add("Unpin" to { updateApps { it.unpin(key) }; closeMenu() })
            add("Move earlier" to { updateApps { it.move(key, -1) }; closeMenu() })
            add("Move later" to { updateApps { it.move(key, 1) }; closeMenu() })
            if (config.state.value.pinnedPages.size > 1) add("Move to page…" to { choosingPage = true })
        } else {
            add("Pin" to { updateApps { it.pin(key) }; closeMenu() })
            add("Hide" to { updateApps { it.hide(key) }; closeMenu() })
        }
        add("Rename" to { renaming = true })
        add("App info" to {
            closeMenu()
            val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:${app.componentName.packageName}"))
            startActivity(intent, ActivityOptions.makeCustomAnimation(this@HomeActivity, 0, 0).toBundle())
        })
    }

    private fun launchApp(app: LauncherActivityInfo) {
        closeMenu()
        closeDrawer()
        try {
            launcherApps.startMainActivity(app.componentName, Process.myUserHandle(), null,
                ActivityOptions.makeCustomAnimation(this, 0, 0).toBundle())
        } catch (_: SecurityException) {
            error = "Unable to open app"
            refreshApps()
        } catch (_: android.content.ActivityNotFoundException) {
            error = "App is no longer available"
            refreshApps()
        }
    }
}
