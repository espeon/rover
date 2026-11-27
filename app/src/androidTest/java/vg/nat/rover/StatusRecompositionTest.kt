package vg.nat.rover

import androidx.compose.runtime.SideEffect
import androidx.compose.ui.test.junit4.createComposeRule
import java.time.Instant
import java.time.ZoneId
import java.util.Locale
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

class StatusRecompositionTest {
    @get:Rule val compose = createComposeRule()

    @Test fun sameMinuteAndSameBatteryPercentDoNotRecompose() {
        val state = StatusState(Instant.parse("2026-11-27T18:05:01Z").toEpochMilli())
        var draws = 0
        compose.setContent {
            formatStatus(StatusOptions(enabled = true), Instant.ofEpochMilli(state.minuteMillis), ZoneId.of("UTC"), Locale.US, state.battery)
            SideEffect { draws++; android.util.Log.i("RoverStatusRecompose", "status recomposition $draws") }
        }
        compose.runOnIdle { state.updateBattery(425, 1000) }
        compose.runOnIdle {
            val afterChange = draws
            state.updateBattery(429, 1000)
            state.updateBattery(-1, 1000)
            state.tick(Instant.parse("2026-11-27T18:05:59Z").toEpochMilli())
            assertEquals(afterChange, draws)
            assertEquals(42, state.battery)
        }
        var beforeTick = 0
        compose.runOnIdle {
            beforeTick = draws
            state.tick(Instant.parse("2026-11-27T18:06:00Z").toEpochMilli())
        }
        compose.runOnIdle { assertEquals(beforeTick + 1, draws) }
    }
}
