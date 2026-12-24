package com.ajit.dynamicisland.module.battery

import android.content.Context
import org.robolectric.RuntimeEnvironment
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class BatteryModuleTest {
    private val context: Context = RuntimeEnvironment.getApplication()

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
    fun powerSavingPreferencesUseSafeDefaultsAndClampRanges() {
        context.getSharedPreferences("battery_module_prefs", Context.MODE_PRIVATE).edit().clear().commit()
        assertFalse(BatteryPrefs.autoSaverReminderEnabled(context))
        assertEquals(20, BatteryPrefs.autoSaverThreshold(context))
        assertFalse(BatteryPrefs.brightnessReductionEnabled(context))
        assertEquals(20, BatteryPrefs.brightnessThreshold(context))
        assertEquals(25, BatteryPrefs.brightnessReductionPercent(context))
        assertFalse(BatteryPrefs.shortTimeoutEnabled(context))

        BatteryPrefs.setAutoSaverThreshold(context, 90)
        BatteryPrefs.setBrightnessThreshold(context, 1)
        BatteryPrefs.setBrightnessReductionPercent(context, 90)
        assertEquals(50, BatteryPrefs.autoSaverThreshold(context))
        assertEquals(5, BatteryPrefs.brightnessThreshold(context))
        assertEquals(60, BatteryPrefs.brightnessReductionPercent(context))
    }

    @Test
    fun batteryTelemetryReturnsASnapshotWithoutCrashing() {
        val snapshot = BatteryUtils.getDetailedBatteryInfo(context)
        assertNotNull(snapshot)
        assertEquals(true, snapshot.levelPercent in 0..100)
        assertNotNull(snapshot.statusText)
    }
}
