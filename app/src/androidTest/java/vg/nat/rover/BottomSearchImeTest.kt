package vg.nat.rover

import android.view.WindowInsets
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets as ComposeInsets
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.performClick
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class BottomSearchImeTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()

    @Test fun bottomSearchRemainsAboveTheKeyboard() {
        compose.runOnUiThread {
            compose.activity.window.setDecorFitsSystemWindows(false)
            compose.activity.window.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE)
        }
        compose.setContent {
            var query by remember { mutableStateOf("") }
            Box(Modifier.fillMaxSize().windowInsetsPadding(ComposeInsets.systemBars.union(ComposeInsets.displayCutout))) {
                Drawer(emptyList(), 0, AppSettings(search = SearchOptions(position = "bottom")), query, { query = it }, {}, {}, {}, {})
            }
        }
        compose.onNodeWithContentDescription("Search apps").performClick()
        compose.waitUntil(5000) { compose.activity.window.decorView.rootWindowInsets?.isVisible(WindowInsets.Type.ime()) == true }
        compose.waitForIdle()
        val bottomDp = compose.onNodeWithContentDescription("Search apps").getUnclippedBoundsInRoot().bottom.value
        val density = compose.activity.resources.displayMetrics.density
        val decor = compose.activity.window.decorView
        val keyboardTop = decor.height - decor.rootWindowInsets.getInsets(WindowInsets.Type.ime()).bottom
        assertTrue("Search field must stay above the keyboard", bottomDp * density <= keyboardTop + 2)
    }
}
