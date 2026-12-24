package com.ajit.dynamicisland.module.battery

import android.content.Context
import android.media.RingtoneManager
import android.os.Handler
import android.os.Looper
import android.os.PowerManager
import android.provider.Settings
import com.ajit.dynamicisland.sdk.IslandCard
import com.ajit.dynamicisland.sdk.IslandContract
import com.ajit.dynamicisland.sdk.IslandModuleService
import com.ajit.dynamicisland.sdk.IslandTile
import com.ajit.dynamicisland.sdk.ModuleTool
import kotlin.math.roundToInt

/** Reuses Droidtools battery telemetry and publishes host-rendered battery surfaces. */
class BatteryModule : IslandModuleService() {
    override val tools get() = listOf(
        ModuleTool("battery_details", "Battery details", android.R.drawable.ic_lock_idle_charging, MainActivity::class.java)
    )
    override val mainActivity: Class<*> get() = MainActivity::class.java

    private val handler = Handler(Looper.getMainLooper())
    private var chargeAlertFiredForSession = false
    private var saverReminderFired = false

    private val refresh = object : Runnable {
        override fun run() {
            if (!island.isConnected) return
            publishSnapshot()
            handler.postDelayed(this, REFRESH_MS)
        }
    }

    override fun onIslandConnected() {
        handler.removeCallbacks(refresh)
        refresh.run()
    }

    override fun onDestroy() {
        handler.removeCallbacks(refresh)
        restoreBrightness()
        restoreScreenTimeout()
        super.onDestroy()
    }

    override fun onIslandDisconnected() {
        handler.removeCallbacks(refresh)
        restoreBrightness()
        restoreScreenTimeout()
        island.remove("battery_status")
        island.remove("battery_charge_limit")
        island.remove("battery_saver_reminder")
        island.removeTile()
    }

    private fun publishSnapshot() {
        val info = runCatching { BatteryUtils.getDetailedBatteryInfo(this) }.getOrNull() ?: return
        val compact = "${info.levelPercent}%${if (info.isCharging) " · Charging" else ""}"
        val detail = buildString {
            append(info.statusText)
            append(" · ")
            append(info.pluggedSource)
            info.wattage?.let { append(" · est. ${"%.1f".format(java.util.Locale.US, it)} W") }
        }
        island.post(
            IslandCard.Builder(this, "battery_status")
                .title("Battery ${info.levelPercent}%")
                .text(detail)
                .compact(compact)
                .icon(android.graphics.drawable.Icon.createWithResource(this, android.R.drawable.ic_lock_idle_charging))
                .accent(if (info.isCharging) 0xFF30D158.toInt() else 0xFF0A84FF.toInt())
                .progress(info.levelPercent / 100f)
                .tapActivity(MainActivity::class.java)
                .build()
        )
        island.postTile(
            IslandTile.Builder(this)
                .title("Battery ${info.levelPercent}%")
                .text(detail)
                .icon(android.R.drawable.ic_lock_idle_charging)
                .tapActivity(MainActivity::class.java)
                .build()
        )
        evaluateChargeAlert(info)
        evaluateBatterySaverReminder(info)
        evaluateBrightnessReduction(info)
        evaluateShortTimeout()
    }

    private fun evaluateChargeAlert(info: BatteryUtils.DetailedBatteryInfo) {
        val target = BatteryPrefs.targetPercent(this)
        if (!info.isCharging || info.levelPercent <= target - 2) chargeAlertFiredForSession = false
        if (!BatteryPrefs.alertEnabled(this) || !info.isCharging ||
            info.levelPercent < target || chargeAlertFiredForSession) return

        chargeAlertFiredForSession = true
        island.post(
            IslandCard.Builder(this, "battery_charge_limit")
                .style(IslandContract.STYLE_ALERT)
                .title("Charge target reached")
                .text("Battery is at ${info.levelPercent}% · target ${target}%")
                .compact("Charge target reached")
                .accent(0xFFFF9F0A.toInt())
                .peek()
                .expiresIn(12_000L)
                .tapActivity(MainActivity::class.java)
                .build()
        )
        if (BatteryPrefs.alertSoundEnabled(this)) {
            runCatching {
                RingtoneManager.getRingtone(this, RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION))?.play()
            }
        }
    }

    private fun evaluateBatterySaverReminder(info: BatteryUtils.DetailedBatteryInfo) {
        val target = BatteryPrefs.autoSaverThreshold(this)
        if (info.isCharging || info.levelPercent > target + 2) saverReminderFired = false
        if (!BatteryPrefs.autoSaverReminderEnabled(this) || info.isCharging ||
            info.levelPercent > target || saverReminderFired) return

        val pm = getSystemService(Context.POWER_SERVICE) as? PowerManager
        if (pm?.isPowerSaveMode == true) return
        saverReminderFired = true
        island.post(
            IslandCard.Builder(this, "battery_saver_reminder")
                .style(IslandContract.STYLE_ALERT)
                .title("Battery Saver suggested")
                .text("Battery is at ${info.levelPercent}%. Tap to review Battery Saver.")
                .compact("Battery Saver suggested")
                .accent(0xFFFF9F0A.toInt())
                .peek()
                .expiresIn(15_000L)
                .tapActivity(MainActivity::class.java)
                .build()
        )
    }

    private fun evaluateBrightnessReduction(info: BatteryUtils.DetailedBatteryInfo) {
        val shouldDim = BatteryPrefs.brightnessReductionEnabled(this) &&
            !info.isCharging && info.levelPercent <= BatteryPrefs.brightnessThreshold(this)
        if (!Settings.System.canWrite(this)) return
        if (!shouldDim) {
            restoreBrightness()
            return
        }
        if (BatteryPrefs.savedBrightness(this) < 0) {
            val resolver = contentResolver
            val brightness = runCatching { Settings.System.getInt(resolver, Settings.System.SCREEN_BRIGHTNESS) }.getOrNull() ?: return
            val mode = runCatching { Settings.System.getInt(resolver, Settings.System.SCREEN_BRIGHTNESS_MODE) }.getOrDefault(Settings.System.SCREEN_BRIGHTNESS_MODE_MANUAL)
            BatteryPrefs.saveBrightness(this, brightness, mode)
        }
        val baseline = BatteryPrefs.savedBrightness(this)
        if (baseline < 0) return
        val reduction = BatteryPrefs.brightnessReductionPercent(this)
        val target = (baseline * (100 - reduction) / 100f).roundToInt().coerceIn(5, 255)
        runCatching {
            Settings.System.putInt(contentResolver, Settings.System.SCREEN_BRIGHTNESS_MODE, Settings.System.SCREEN_BRIGHTNESS_MODE_MANUAL)
            Settings.System.putInt(contentResolver, Settings.System.SCREEN_BRIGHTNESS, target)
        }
    }

    private fun restoreBrightness() {
        if (!Settings.System.canWrite(this)) return
        val brightness = BatteryPrefs.savedBrightness(this)
        if (brightness < 0) return
        runCatching {
            val mode = BatteryPrefs.savedBrightnessMode(this)
            Settings.System.putInt(contentResolver, Settings.System.SCREEN_BRIGHTNESS, brightness)
            if (mode >= 0) Settings.System.putInt(contentResolver, Settings.System.SCREEN_BRIGHTNESS_MODE, mode)
        }
        BatteryPrefs.clearBrightness(this)
    }

    private fun evaluateShortTimeout() {
        if (!Settings.System.canWrite(this)) return
        if (!BatteryPrefs.shortTimeoutEnabled(this)) {
            restoreScreenTimeout()
            return
        }
        if (BatteryPrefs.savedTimeout(this) < 0) {
            val current = runCatching {
                Settings.System.getInt(contentResolver, Settings.System.SCREEN_OFF_TIMEOUT, 60_000)
            }.getOrDefault(60_000)
            BatteryPrefs.saveTimeout(this, current)
        }
        runCatching {
            Settings.System.putInt(contentResolver, Settings.System.SCREEN_OFF_TIMEOUT, 15_000)
        }
    }

    private fun restoreScreenTimeout() {
        if (!Settings.System.canWrite(this)) return
        val saved = BatteryPrefs.savedTimeout(this)
        if (saved < 0) return
        runCatching { Settings.System.putInt(contentResolver, Settings.System.SCREEN_OFF_TIMEOUT, saved) }
        BatteryPrefs.clearTimeout(this)
    }

    companion object { private const val REFRESH_MS = 60_000L }
}
