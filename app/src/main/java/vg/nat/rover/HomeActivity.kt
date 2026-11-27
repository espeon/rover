package vg.nat.rover

import android.app.ActivityOptions
import android.content.Intent
import android.content.pm.LauncherActivityInfo
import android.content.pm.LauncherApps
import android.graphics.Bitmap
import android.graphics.Canvas
import android.os.Bundle
import android.os.Process
import android.view.KeyEvent
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.compose.foundation.Image
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.IndicationNodeFactory
import androidx.compose.foundation.interaction.InteractionSource
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.ContentDrawScope
import androidx.compose.ui.node.DrawModifierNode
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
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

private const val COLUMNS = 4
private const val ROWS = 5
private const val PAGE_SIZE = COLUMNS * ROWS

class HomeActivity : ComponentActivity() {
    private val launcherApps by lazy { getSystemService(LauncherApps::class.java) }
    private var apps by mutableStateOf<List<LauncherActivityInfo>>(emptyList())
    private var drawerOpen by mutableStateOf(false)
    private var page by mutableIntStateOf(0)
    private var error by mutableStateOf<String?>(null)
    private val callback = object : LauncherApps.Callback() {
        override fun onPackageAdded(packageName: String, user: android.os.UserHandle) = refreshApps()
        override fun onPackageRemoved(packageName: String, user: android.os.UserHandle) = refreshApps()
        override fun onPackageChanged(packageName: String, user: android.os.UserHandle) = refreshApps()
        override fun onPackagesAvailable(packageNames: Array<out String>, user: android.os.UserHandle, replacing: Boolean) = refreshApps()
        override fun onPackagesUnavailable(packageNames: Array<out String>, user: android.os.UserHandle, replacing: Boolean) = refreshApps()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        overridePendingTransition(0, 0)
        setContent {
            CompositionLocalProvider(LocalIndication provides NoIndication) {
                BackHandler { if (drawerOpen) closeDrawer() else error = null }
                val threshold = with(LocalDensity.current) { 64.dp.toPx() }
                val focusRequester = remember { FocusRequester() }
                LaunchedEffect(Unit) { focusRequester.requestFocus() }
                Box(
                    Modifier.fillMaxSize().background(Color.White).windowInsetsPadding(WindowInsets.safeDrawing)
                        .onPreviewKeyEvent { event ->
                            val key = event.nativeKeyEvent
                            if (drawerOpen && (key.keyCode == KeyEvent.KEYCODE_PAGE_DOWN || key.keyCode == KeyEvent.KEYCODE_PAGE_UP)) {
                                if (key.action == KeyEvent.ACTION_DOWN && key.repeatCount == 0) {
                                    changePage(if (key.keyCode == KeyEvent.KEYCODE_PAGE_DOWN) 1 else -1)
                                }
                                true
                            } else false
                        }
                        .focusRequester(focusRequester).focusable()
                        .pointerInput(drawerOpen, threshold) {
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
                                    if (!handled && maxOf(abs(dx), abs(dy)) >= threshold) {
                                        handled = true
                                        if (drawerOpen) {
                                            if (abs(dx) > abs(dy)) changePage(if (dx < 0) 1 else -1)
                                            else if (dy > 0) closeDrawer()
                                        } else if (abs(dy) > abs(dx) && dy < 0) {
                                            openDrawer()
                                        }
                                        change.consume()
                                    } else if (handled) {
                                        change.consume()
                                    }
                                } while (event.changes.any { it.pressed })
                            }
                        }
                ) {
                    if (drawerOpen) Drawer(apps, page, ::launchApp)
                    else BasicText(
                        "swipe up to open apps",
                        Modifier.align(Alignment.Center),
                        style = TextStyle(color = Color.Black, fontSize = 18.sp)
                    )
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
        closeDrawer()
    }

    private fun refreshApps() {
        val collator = Collator.getInstance()
        apps = launcherApps.getActivityList(null, Process.myUserHandle())
            .sortedWith { a, b -> collator.compare(a.label.toString(), b.label.toString()) }
        page = movePage(page, 0, pageCount(apps.size, PAGE_SIZE))
    }

    private fun openDrawer() { error = null; page = 0; drawerOpen = true }
    private fun closeDrawer() { drawerOpen = false; page = 0 }
    private fun changePage(offset: Int) { page = movePage(page, offset, pageCount(apps.size, PAGE_SIZE)) }

    private fun launchApp(app: LauncherActivityInfo) {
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

@androidx.compose.runtime.Composable
private fun Drawer(apps: List<LauncherActivityInfo>, page: Int, onLaunch: (LauncherActivityInfo) -> Unit) {
    val visibleApps = apps.drop(page * PAGE_SIZE).take(PAGE_SIZE)
    Column(Modifier.fillMaxSize().padding(horizontal = 12.dp, vertical = 16.dp)) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.SpaceEvenly) {
            repeat(ROWS) { row ->
                Row(Modifier.fillMaxWidth().weight(1f), horizontalArrangement = Arrangement.SpaceEvenly) {
                    repeat(COLUMNS) { column ->
                        val app = visibleApps.getOrNull(row * COLUMNS + column)
                        Box(Modifier.weight(1f).fillMaxSize(), contentAlignment = Alignment.Center) {
                            if (app != null) AppCell(app, onLaunch)
                        }
                    }
                }
            }
        }
        BasicText("${page + 1} / ${pageCount(apps.size, PAGE_SIZE)}", Modifier.fillMaxWidth(),
            style = TextStyle(color = Color.Black, fontSize = 16.sp, textAlign = TextAlign.Center))
    }
}

@androidx.compose.runtime.Composable
private fun AppCell(app: LauncherActivityInfo, onLaunch: (LauncherActivityInfo) -> Unit) {
    val icon = remember(app) {
        runCatching {
            val drawable = app.getBadgedIcon(0)
            val bitmap = Bitmap.createBitmap(112, 112, Bitmap.Config.ARGB_8888)
            drawable.setBounds(0, 0, bitmap.width, bitmap.height)
            drawable.draw(Canvas(bitmap))
            bitmap.asImageBitmap()
        }.getOrNull()
    }
    Column(
        Modifier.fillMaxSize().clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) { onLaunch(app) }
            .padding(4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        if (icon != null) Image(icon, contentDescription = null, Modifier.size(56.dp).aspectRatio(1f))
        BasicText(app.label.toString(), Modifier.fillMaxWidth(), maxLines = 1, overflow = TextOverflow.Ellipsis,
            style = TextStyle(color = Color.Black, fontSize = 16.sp, textAlign = TextAlign.Center))
    }
}
