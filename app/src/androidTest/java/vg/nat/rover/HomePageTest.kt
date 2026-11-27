package vg.nat.rover

import android.content.Context
import android.content.pm.LauncherApps
import android.os.Process
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assume.assumeTrue
import org.junit.Rule
import org.junit.Test

class HomePageTest {
    @get:Rule val compose = createComposeRule()

    @Test fun restoredFewerPagesShowsTheLastAvailablePage() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val app = context.getSystemService(LauncherApps::class.java).getActivityList(null, Process.myUserHandle()).firstOrNull()
        assumeTrue("This device needs a launchable app", app != null)
        val pages = listOf(listOf(app!!.key()))
        val settings = AppSettings(pinnedPages = pages)
        compose.setContent { Home(pages, 1, listOf(app), settings, {}, {}, {}) }
        compose.onNodeWithText(app.displayLabel(settings)).assertIsDisplayed()
    }

    @Test fun pageDotsSwitchBetweenPinnedApps() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val apps = context.getSystemService(LauncherApps::class.java).getActivityList(null, Process.myUserHandle()).take(7)
        assumeTrue("This device needs at least seven launchable apps", apps.size == 7)
        val pages = apps.map { it.key() }.chunked(5)
        val settings = AppSettings(pinnedPages = pages)
        compose.setContent {
            var page by remember { mutableIntStateOf(0) }
            Home(pages, page, apps, settings, { page = it }, {}, {})
        }
        compose.onNodeWithText(apps.first().displayLabel(settings)).assertIsDisplayed()
        compose.onNodeWithContentDescription("Page 2 of 2").performClick()
        compose.onNodeWithText(apps.last().displayLabel(settings)).assertIsDisplayed()
        compose.onNodeWithContentDescription("Page 1 of 2").performClick()
        compose.onNodeWithText(apps.first().displayLabel(settings)).assertIsDisplayed()
    }
}
