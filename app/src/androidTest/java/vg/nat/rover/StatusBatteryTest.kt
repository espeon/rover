package vg.nat.rover

import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class StatusBatteryTest {
    @Test fun initialBatteryValueIsAvailableWithoutWaitingForAChange() {
        val state = StatusState(0)
        state.readBattery(InstrumentationRegistry.getInstrumentation().targetContext)
        assertNotNull(state.battery)
        assertTrue(state.battery!! in 0..100)
    }
}
