package com.ajit.dynamicisland.module.battery

import android.content.Context

/** Module-local charge alert preferences; no system-setting or notification permission is needed. */
object BatteryPrefs {
    private const val FILE = "battery_module_prefs"
    private const val ENABLED = "charge_limit_enabled"
    private const val TARGET = "charge_limit_percent"

    fun alertEnabled(context: Context) = context.getSharedPreferences(FILE, Context.MODE_PRIVATE).getBoolean(ENABLED, false)
    fun targetPercent(context: Context) = context.getSharedPreferences(FILE, Context.MODE_PRIVATE).getInt(TARGET, 80).coerceIn(50, 100)
    fun setAlertEnabled(context: Context, enabled: Boolean) {
        context.getSharedPreferences(FILE, Context.MODE_PRIVATE).edit().putBoolean(ENABLED, enabled).apply()
    }
    fun setTargetPercent(context: Context, percent: Int) {
        context.getSharedPreferences(FILE, Context.MODE_PRIVATE).edit().putInt(TARGET, percent.coerceIn(50, 100)).apply()
    }
}
