package vg.nat.rover

import android.app.ActivityOptions
import android.content.Intent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.IntentFilter
import android.os.BatteryManager
import android.content.ComponentName
import android.net.Uri
import android.provider.Settings
import android.content.pm.LauncherActivityInfo
import android.content.pm.LauncherApps
import android.content.pm.PackageManager
import android.os.Bundle
import android.os.Process
import android.view.KeyEvent
import android.view.ViewTreeObserver
import androidx.activity.ComponentActivity
import androidx.activity.result.contract.ActivityResultContracts
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonPrimitive
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.IndicationNodeFactory
import androidx.compose.foundation.interaction.InteractionSource
import androidx.compose.foundation.background
import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.union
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
import androidx.compose.ui.graphics.drawscope.ContentDrawScope
import androidx.compose.ui.node.DrawModifierNode
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalCursorBlinkEnabled
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.text.Collator
import kotlin.math.abs

internal object NoIndication : IndicationNodeFactory {
    override fun create(interactionSource: InteractionSource): androidx.compose.ui.Modifier.Node = NoIndicationNode()
    override fun equals(other: Any?) = other === this
    override fun hashCode() = 0
}

private class NoIndicationNode : androidx.compose.ui.Modifier.Node(), DrawModifierNode {
    override fun ContentDrawScope.draw() = drawContent()
}

class HomeActivity : ComponentActivity() {
    private val launcherApps by lazy { getSystemService(LauncherApps::class.java) }
    private val config by lazy { (application as RoverApplication).config }
    private var apps by mutableStateOf<List<LauncherActivityInfo>>(emptyList())
    private var drawerOpen by mutableStateOf(false)
    private var searchQuery by mutableStateOf("")
    private var page by mutableIntStateOf(0)
    private var error by mutableStateOf<String?>(null)
    private var backgroundGeneration by mutableIntStateOf(0)
    private var backgroundPending = false
    private val statusState = StatusState(System.currentTimeMillis())
    private var statusRegistered = false
    private val statusReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            when (intent.action) {
                Intent.ACTION_TIME_TICK -> {
                    val now = System.currentTimeMillis()
                    val items = config.state.value.status.items
                    val zone = java.time.ZoneId.systemDefault()
                    val previousDate = java.time.Instant.ofEpochMilli(statusState.minuteMillis).atZone(zone).toLocalDate()
                    val currentDate = java.time.Instant.ofEpochMilli(now).atZone(zone).toLocalDate()
                    if (config.state.value.widgetEnabled || "clock" in items || previousDate != currentDate) statusState.tick(now)
                }
                Intent.ACTION_BATTERY_CHANGED -> statusState.updateBattery(
                    intent.getIntExtra(BatteryManager.EXTRA_LEVEL, -1), intent.getIntExtra(BatteryManager.EXTRA_SCALE, -1))
            }
        }
    }
    private val backgroundGate = ViewTreeObserver.OnPreDrawListener { !backgroundPending }
    private var pinnedPage by mutableIntStateOf(0)
    private var menuApp by mutableStateOf<LauncherActivityInfo?>(null)
    private var menuPinned by mutableStateOf(false)
    private var renaming by mutableStateOf(false)
    private var choosingPage by mutableStateOf(false)
    private var choosingIconMode by mutableStateOf(false)
    private var choosingDisplay by mutableStateOf(false)
    private var imageTarget: String? = null
    private var imageTargetPinned = false
    private val imports = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val imagePicker = registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        val key = imageTarget
        val pinned = imageTargetPinned
        imageTarget = null
        if (uri != null && key != null) imports.launch {
            try {
                val path = importImageDocument(this@HomeActivity, uri, (application as RoverApplication).assets)
                saveApps {
                    val fields = mutableMapOf<AppOverrideField, kotlinx.serialization.json.JsonElement>(
                        AppOverrideField.CUSTOM_IMAGE to JsonPrimitive(path), AppOverrideField.ICON_MODE to JsonPrimitive("custom")
                    )
                    if (pinned) fields[AppOverrideField.DISPLAY] = JsonPrimitive("image")
                    config.updateAppOverrides(key, fields)
                }
            } catch (failure: java.io.IOException) {
                error = failure.message ?: "Unable to import image"
            } catch (_: SecurityException) {
                error = "Unable to read image"
            } catch (_: IllegalArgumentException) {
                error = "Unable to read image"
            }
        }
    }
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
        window.setDecorFitsSystemWindows(false)
        imageTarget = savedInstanceState?.getString("imageTarget")
        imageTargetPinned = savedInstanceState?.getBoolean("imageTargetPinned") ?: false
        window.decorView.viewTreeObserver.addOnPreDrawListener(backgroundGate)
        overridePendingTransition(0, 0)
        setContent {
            CompositionLocalProvider(LocalIndication provides NoIndication, LocalCursorBlinkEnabled provides false) {
                val settings by config.state.collectAsState()
                val palette = remember(settings.background, settings.foreground, settings.accent, settings.pressedFeedback) { settings.palette() }
                CompositionLocalProvider(LocalPalette provides palette) {
                val locale = androidx.compose.ui.platform.LocalConfiguration.current.locales[0]
                val drawerApps = remember(apps, settings, searchQuery, locale) { filterDrawerApps(apps, settings, searchQuery, locale) }
                BackHandler {
                    if (showingHidden) showingHidden = false else if (menuApp != null) closeMenu() else if (drawerOpen) closeDrawer() else error = null
                }
                val threshold = with(LocalDensity.current) { settings.swipeThresholdDp.dp.toPx() }
                val focusRequester = remember { FocusRequester() }
                LaunchedEffect(drawerOpen, settings.search.enabled, settings.search.autoOpenKeyboard) {
                    if (!drawerOpen || !settings.search.enabled || !settings.search.autoOpenKeyboard) focusRequester.requestFocus()
                }
                Box(
                    Modifier.fillMaxSize().background(palette.background).windowInsetsPadding(WindowInsets.systemBars.union(WindowInsets.displayCutout))
                        .onPreviewKeyEvent { event ->
                            val key = event.nativeKeyEvent
                            if (drawerOpen && menuApp == null && !showingHidden && (key.keyCode in settings.pageNextKeys || key.keyCode in settings.pagePrevKeys)) {
                                if (key.action == KeyEvent.ACTION_DOWN && key.repeatCount == 0) {
                                    changePage(if (key.keyCode in settings.pageNextKeys) 1 else -1)
                                }
                                true
                            } else false
                        }
                        .focusRequester(focusRequester).focusable()
                        .pointerInput(drawerOpen, menuApp, showingHidden) {
                            detectTapGestures(onLongPress = {
                                if (!drawerOpen && menuApp == null && !showingHidden) openSettings()
                            })
                        }
                        .pointerInput(drawerOpen, threshold, menuApp, showingHidden, settings.drawerGesture) {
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
                                        val swipe = if (abs(dx) > abs(dy)) {
                                            if (dx < 0) DrawerGesture.LEFT else DrawerGesture.RIGHT
                                        } else if (dy < 0) DrawerGesture.UP else DrawerGesture.DOWN
                                        when (swipeAction(settings.drawerGesture, drawerOpen, swipe)) {
                                            SwipeAction.OPEN -> openDrawer()
                                            SwipeAction.CLOSE -> closeDrawer()
                                            SwipeAction.NEXT -> if (drawerOpen) changePage(1) else changePinnedPage(1)
                                            SwipeAction.PREVIOUS -> if (drawerOpen) changePage(-1) else changePinnedPage(-1)
                                            SwipeAction.NONE -> Unit
                                        }
                                        change.consume()
                                    } else if (handled) {
                                        change.consume()
                                    }
                                } while (event.changes.any { it.pressed })
                            }
                        }
                ) {
                    if (!drawerOpen) HomeBackground(settings, backgroundGeneration) { generation ->
                        if (backgroundPending && generation == backgroundGeneration) {
                            backgroundPending = false
                            window.decorView.invalidate()
                        }
                    }
                    if (drawerOpen) {
                        Drawer(drawerApps, page, settings, searchQuery, { searchQuery = it; page = 0 }, ::launchApp,
                            { app -> openMenu(app, pinned = false) }, { hiddenPage = 0; showingHidden = true }, ::setDrawerPage)
                    } else if (settings.status.enabled) {
                        Column(Modifier.fillMaxSize()) {
                            if (settings.status.position == "top") StatusView(settings, statusState)
                            Box(Modifier.weight(1f)) {
                                HomeWithWidget(settings, pinnedPage, apps, statusState, { pinnedPage = it }, ::launchApp) { app ->
                                    openMenu(app, pinned = true)
                                }
                            }
                            if (settings.status.position == "bottom") StatusView(settings, statusState)
                        }
                    } else {
                        HomeWithWidget(settings, pinnedPage, apps, statusState, { pinnedPage = it }, ::launchApp) { app ->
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
                            }, onDismiss = ::closeMenu)
                            choosingIconMode -> ActionOverlay("Icon mode", listOf(
                                "Use global setting" to { setOverride(app.key(), AppOverrideField.ICON_MODE, JsonNull) },
                                "Original" to { setOverride(app.key(), AppOverrideField.ICON_MODE, JsonPrimitive("original")) },
                                "Grayscale" to { setOverride(app.key(), AppOverrideField.ICON_MODE, JsonPrimitive("grayscale")) },
                                "Monochrome" to { setOverride(app.key(), AppOverrideField.ICON_MODE, JsonPrimitive("monochrome")) },
                                "Text only" to { setOverride(app.key(), AppOverrideField.ICON_MODE, JsonPrimitive("none")) }
                            )) { closeMenu() }
                            choosingDisplay -> ActionOverlay("Display mode", listOf(
                                "Use global setting" to { setOverride(app.key(), AppOverrideField.DISPLAY, JsonNull) },
                                "Text" to { setOverride(app.key(), AppOverrideField.DISPLAY, JsonPrimitive("text")) },
                                "Icon" to { setOverride(app.key(), AppOverrideField.DISPLAY, JsonPrimitive("icon")) },
                                "Icon and text" to { setOverride(app.key(), AppOverrideField.DISPLAY, JsonPrimitive("iconText")) },
                                "Custom image" to { setOverride(app.key(), AppOverrideField.DISPLAY, JsonPrimitive("image")) }
                            )) { closeMenu() }
                            choosingPage -> ActionOverlay("Move to page", settings.pinnedPages.indices.map { index ->
                                "Page ${index + 1}" to { updateApps { it.moveToPage(app.key(), index) }; closeMenu() }
                            }, onDismiss = ::closeMenu)
                            else -> ActionOverlay(app.displayLabel(settings), menuActions(app), onDismiss = ::closeMenu)
                        }
                    }
                    error?.let { message ->
                        BasicText(message, Modifier.align(Alignment.BottomCenter).padding(16.dp),
                            style = TextStyle(color = palette.foreground, fontSize = 16.sp))
                    }
                }
                }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        backgroundPending = config.state.value.backgroundType == "image" && !drawerOpen
        backgroundGeneration++
        val settings = config.state.value
        val status = settings.status
        if (status.enabled || settings.widgetEnabled) {
            statusState.tick(System.currentTimeMillis())
            val filter = IntentFilter()
            if (needsTimeUpdates(settings)) filter.addAction(Intent.ACTION_TIME_TICK)
            if (needsBatteryUpdates(settings)) filter.addAction(Intent.ACTION_BATTERY_CHANGED)
            if (filter.countActions() > 0) {
                registerReceiver(statusReceiver, filter, Context.RECEIVER_NOT_EXPORTED)
                statusRegistered = true
                if (needsBatteryUpdates(settings)) statusState.readBattery(this)
            }
        }
        launcherApps.registerCallback(callback)
        refreshApps()
    }

    override fun onPause() {
        if (statusRegistered) { unregisterReceiver(statusReceiver); statusRegistered = false }
        launcherApps.unregisterCallback(callback)
        super.onPause()
    }

    override fun onSaveInstanceState(outState: Bundle) {
        imageTarget?.let { outState.putString("imageTarget", it) }
        outState.putBoolean("imageTargetPinned", imageTargetPinned)
        super.onSaveInstanceState(outState)
    }

    override fun onDestroy() {
        window.decorView.viewTreeObserver.removeOnPreDrawListener(backgroundGate)
        imports.cancel()
        super.onDestroy()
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
        (application as RoverApplication).icons.clear()
        pinnedPage = movePage(pinnedPage, 0, config.state.value.pinnedPages.size)
        val collator = Collator.getInstance()
        apps = launcherApps.getActivityList(null, Process.myUserHandle())
            .sortedWith { a, b -> collator.compare(a.label.toString(), b.label.toString()) }
        page = movePage(page, 0, pageCount(visibleAppCount(), config.state.value.columns * config.state.value.rows))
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

    private fun openSettings() {
        startActivity(Intent(this, SettingsActivity::class.java), ActivityOptions.makeCustomAnimation(this, 0, 0).toBundle())
        overridePendingTransition(0, 0)
    }

    private fun visibleAppCount(): Int {
        val settings = config.state.value
        return apps.count { app -> searchIncludes(app.key() in settings.hidden, settings.search.includeHidden, searchQuery) &&
            matchesSearch(searchQuery, app.displayLabel(settings), app.label.toString()) }
    }
    private fun openDrawer() { error = null; searchQuery = ""; page = 0; drawerOpen = true }
    private fun closeDrawer() { drawerOpen = false; searchQuery = ""; page = 0 }
    private val pageRefreshCounter = PageRefreshCounter()
    private val einkRefresher: EinkRefresher = NoOpEinkRefresher
    private fun setDrawerPage(next: Int) {
        val previous = page
        page = next
        if (pageRefreshCounter.changed(previous, next, config.state.value.fullRefreshEveryNPages)) {
            window.decorView.post { einkRefresher.fullRefresh(window.decorView) }
        }
    }
    private fun changePage(offset: Int) { setDrawerPage(movePage(page, offset, pageCount(visibleAppCount(), config.state.value.columns * config.state.value.rows))) }
    private fun changePinnedPage(offset: Int) { pinnedPage = movePage(pinnedPage, offset, config.state.value.pinnedPages.size) }
    private fun openMenu(app: LauncherActivityInfo, pinned: Boolean) { menuApp = app; menuPinned = pinned }
    private fun closeMenu() { menuApp = null; renaming = false; choosingPage = false; choosingIconMode = false; choosingDisplay = false }

    private fun setOverride(key: String, field: AppOverrideField, value: kotlinx.serialization.json.JsonElement) {
        saveApps { config.updateAppOverride(key, field, value) }
        closeMenu()
    }

    private fun updateApps(transform: (AppSettings) -> AppSettings) = saveApps { config.update(transform) }

    private fun saveApps(save: () -> Unit) {
        try {
            save()
            pinnedPage = movePage(pinnedPage, 0, config.state.value.pinnedPages.size)
            page = movePage(page, 0, pageCount(visibleAppCount(), config.state.value.columns * config.state.value.rows))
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
            add("Display mode…" to { choosingDisplay = true })
        } else {
            add("Pin" to { updateApps { it.pin(key) }; closeMenu() })
            if (key in config.state.value.hidden) add("Unhide" to { updateApps { it.unhide(key) }; closeMenu() })
            else add("Hide" to { updateApps { it.hide(key) }; closeMenu() })
        }
        add("Rename" to { renaming = true })
        add("Icon mode…" to { choosingIconMode = true })
        add("Set custom image…" to {
            imageTarget = key
            imageTargetPinned = menuPinned
            closeMenu()
            imagePicker.launch(arrayOf("image/png", "image/jpeg", "image/webp"))
            overridePendingTransition(0, 0)
        })
        if (key in config.state.value.customImages) add("Clear custom image" to {
            val fields = mutableMapOf<AppOverrideField, kotlinx.serialization.json.JsonElement>(AppOverrideField.CUSTOM_IMAGE to JsonNull)
            if (config.state.value.iconModes[key] == "custom") fields[AppOverrideField.ICON_MODE] = JsonNull
            if (config.state.value.displayModes[key] == "image") fields[AppOverrideField.DISPLAY] = JsonNull
            saveApps { config.updateAppOverrides(key, fields) }
            closeMenu()
        })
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
