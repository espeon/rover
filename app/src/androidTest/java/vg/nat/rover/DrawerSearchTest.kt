package vg.nat.rover

import android.content.pm.LauncherApps
import android.os.Process
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.graphics.toPixelMap
import org.junit.Assert.assertEquals
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assume.assumeTrue
import org.junit.Rule
import org.junit.Test

class DrawerSearchTest {
    @get:Rule val compose = createComposeRule()

    @Test fun focusedSearchDoesNotRedrawWhileIdle() {
        var draws = 0
        compose.setContent {
            var query by remember { mutableStateOf("") }
            Box(Modifier.fillMaxSize().drawWithContent { draws++; drawContent() }) {
                Drawer(emptyList(), 0, AppSettings(), query, { query = it }, {}, {}, {}, {})
            }
        }
        compose.onNodeWithContentDescription("Search apps").performClick().performTextInput("test")
        Thread.sleep(1500)
        compose.waitForIdle()
        val before = draws
        Thread.sleep(1200)
        compose.waitForIdle()
        assertEquals(before, draws)
    }

    @Test fun focusedSearchHasNoVisibleBlinkingCursor() {
        compose.setContent {
            var query by remember { mutableStateOf("") }
            Drawer(emptyList(), 0, AppSettings(), query, { query = it }, {}, {}, {}, {})
        }
        val field = compose.onNodeWithContentDescription("Search apps")
        field.performClick().performTextInput("test")
        Thread.sleep(1000)
        val first = field.captureToImage().toPixelMap()
        Thread.sleep(700)
        val second = field.captureToImage().toPixelMap()
        assertEquals(first.width, second.width)
        assertEquals(first.height, second.height)
        for (y in 0 until first.height) for (x in 0 until first.width) assertEquals(first[x, y], second[x, y])
    }

    @Test fun letterIndexJumpsToTheFirstPageContainingThatLetter() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val apps = context.getSystemService(LauncherApps::class.java).getActivityList(null, Process.myUserHandle()).take(6)
        assumeTrue("This device needs six launchable apps", apps.size == 6)
        val labels = apps.mapIndexed { index, app -> app.key() to "${('A'.code + index).toChar()} app" }.toMap()
        val settings = AppSettings(labels = labels, columns = 2, rows = 2)
        compose.setContent {
            var page by remember { androidx.compose.runtime.mutableIntStateOf(0) }
            Drawer(apps, page, settings, "", {}, {}, {}, {}, { page = it })
        }
        compose.onNodeWithText("1 / 2").assertIsDisplayed()
        compose.onNodeWithText("E").performClick()
        compose.onNodeWithText("2 / 2").assertIsDisplayed()
        compose.onNodeWithText("E app").assertIsDisplayed()
    }

    @Test fun searchFindsHiddenRenamedAppsAndHidesTheLetterIndex() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val apps = context.getSystemService(LauncherApps::class.java).getActivityList(null, Process.myUserHandle()).take(2)
        assumeTrue("This device needs two launchable apps", apps.size == 2)
        val settings = AppSettings(hidden = setOf(apps[0].key()), labels = mapOf(apps[0].key() to "Café"),
            search = SearchOptions(includeHidden = true))
        compose.setContent {
            var query by remember { mutableStateOf("") }
            val visible = filterDrawerApps(apps, settings, query)
            Drawer(visible, 0, settings, query, { query = it }, {}, {}, {}, {})
        }
        compose.onNodeWithText("Café").assertDoesNotExist()
        compose.onNodeWithContentDescription("Search apps").performClick().performTextInput("cafe")
        compose.onNodeWithText("Café").assertIsDisplayed()
        compose.onNodeWithContentDescription("Letter index").assertDoesNotExist()
    }
}
