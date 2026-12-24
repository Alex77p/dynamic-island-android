package com.ajit.dynamicisland.module.battery

import android.content.Context

/** Battery module preferences and reversible system-setting snapshots. */
object BatteryPrefs {
    private const val FILE = "battery_module_prefs"
    private const val ALERT_ENABLED = "charge_limit_enabled"
    private const val ALERT_TARGET = "charge_limit_percent"
    private const val ALERT_SOUND = "charge_limit_sound"
    private const val AUTO_SAVER = "auto_saver_reminder_enabled"
    private const val AUTO_SAVER_TARGET = "auto_saver_reminder_threshold"
    private const val BRIGHTNESS_ENABLED = "brightness_reduction_enabled"
    private const val BRIGHTNESS_TARGET = "brightness_reduction_threshold"
    private const val BRIGHTNESS_AMOUNT = "brightness_reduction_percent"
    private const val SHORT_TIMEOUT = "short_screen_timeout_enabled"
    private const val SAVED_BRIGHTNESS = "saved_brightness"
    private const val SAVED_BRIGHTNESS_MODE = "saved_brightness_mode"
    private const val SAVED_TIMEOUT = "saved_screen_timeout"

    private fun prefs(context: Context) = context.getSharedPreferences(FILE, Context.MODE_PRIVATE)

    fun alertEnabled(context: Context) = prefs(context).getBoolean(ALERT_ENABLED, false)
    fun targetPercent(context: Context) = prefs(context).getInt(ALERT_TARGET, 80).coerceIn(50, 100)
    fun alertSoundEnabled(context: Context) = prefs(context).getBoolean(ALERT_SOUND, true)
    fun setAlertEnabled(context: Context, enabled: Boolean) { prefs(context).edit().putBoolean(ALERT_ENABLED, enabled).apply() }
    fun setTargetPercent(context: Context, percent: Int) { prefs(context).edit().putInt(ALERT_TARGET, percent.coerceIn(50, 100)).apply() }
    fun setAlertSoundEnabled(context: Context, enabled: Boolean) { prefs(context).edit().putBoolean(ALERT_SOUND, enabled).apply() }

    fun autoSaverReminderEnabled(context: Context) = prefs(context).getBoolean(AUTO_SAVER, false)
    fun autoSaverThreshold(context: Context) = prefs(context).getInt(AUTO_SAVER_TARGET, 20).coerceIn(5, 50)
    fun setAutoSaverReminderEnabled(context: Context, enabled: Boolean) { prefs(context).edit().putBoolean(AUTO_SAVER, enabled).apply() }
    fun setAutoSaverThreshold(context: Context, percent: Int) { prefs(context).edit().putInt(AUTO_SAVER_TARGET, percent.coerceIn(5, 50)).apply() }

    fun brightnessReductionEnabled(context: Context) = prefs(context).getBoolean(BRIGHTNESS_ENABLED, false)
    fun brightnessThreshold(context: Context) = prefs(context).getInt(BRIGHTNESS_TARGET, 20).coerceIn(5, 50)
    fun brightnessReductionPercent(context: Context) = prefs(context).getInt(BRIGHTNESS_AMOUNT, 25).coerceIn(5, 60)
    fun setBrightnessReductionEnabled(context: Context, enabled: Boolean) { prefs(context).edit().putBoolean(BRIGHTNESS_ENABLED, enabled).apply() }
    fun setBrightnessThreshold(context: Context, percent: Int) { prefs(context).edit().putInt(BRIGHTNESS_TARGET, percent.coerceIn(5, 50)).apply() }
    fun setBrightnessReductionPercent(context: Context, percent: Int) { prefs(context).edit().putInt(BRIGHTNESS_AMOUNT, percent.coerceIn(5, 60)).apply() }

    fun shortTimeoutEnabled(context: Context) = prefs(context).getBoolean(SHORT_TIMEOUT, false)
    fun setShortTimeoutEnabled(context: Context, enabled: Boolean) { prefs(context).edit().putBoolean(SHORT_TIMEOUT, enabled).apply() }

    fun savedBrightness(context: Context) = prefs(context).getInt(SAVED_BRIGHTNESS, -1)
    fun savedBrightnessMode(context: Context) = prefs(context).getInt(SAVED_BRIGHTNESS_MODE, -1)
    fun saveBrightness(context: Context, brightness: Int, mode: Int) {
        prefs(context).edit().putInt(SAVED_BRIGHTNESS, brightness).putInt(SAVED_BRIGHTNESS_MODE, mode).apply()
    }
    fun clearBrightness(context: Context) { prefs(context).edit().remove(SAVED_BRIGHTNESS).remove(SAVED_BRIGHTNESS_MODE).apply() }

    fun savedTimeout(context: Context) = prefs(context).getInt(SAVED_TIMEOUT, -1)
    fun saveTimeout(context: Context, timeout: Int) { prefs(context).edit().putInt(SAVED_TIMEOUT, timeout).apply() }
    fun clearTimeout(context: Context) { prefs(context).edit().remove(SAVED_TIMEOUT).apply() }
}
