package com.ajit.dynamicisland.module.battery

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class BatteryModuleTest {
    private val context: Context = ApplicationProvider.getApplicationContext()

    @Test
    fun chargeAlertDefaultsToDisabledAtEightyPercent() {
        context.getSharedPreferences("battery_module_prefs", Context.MODE_PRIVATE).edit().clear().commit()
        assertFalse(BatteryPrefs.alertEnabled(context))
        assertEquals(80, BatteryPrefs.targetPercent(context))
    }

    @Test
    fun chargeAlertTargetIsClampedToSupportedRange() {
        BatteryPrefs.setTargetPercent(context, 120)
        assertEquals(100, BatteryPrefs.targetPercent(context))
        BatteryPrefs.setTargetPercent(context, 10)
        assertEquals(50, BatteryPrefs.targetPercent(context))
    }

    @Test
    fun batteryTelemetryReturnsASnapshotWithoutCrashing() {
        val snapshot = BatteryUtils.getDetailedBatteryInfo(context)
        assertNotNull(snapshot)
        assertEquals(true, snapshot.levelPercent in 0..100)
        assertNotNull(snapshot.statusText)
    }
}
