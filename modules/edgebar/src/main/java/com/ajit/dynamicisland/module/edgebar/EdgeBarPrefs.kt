package com.ajit.dynamicisland.module.edgebar

import android.content.Context
import com.ajit.dynamicisland.sdk.EdgeBarContract

/** Private, durable settings for the independent Edge Bar module. */
object EdgeBarPrefs {
    private const val FILE = "edge_bar"
    private const val KEY_ENABLED = "enabled"
    private const val KEY_PACKAGES = "packages"
    private const val KEY_LAUNCH_MODE = "launch_mode"

    private fun prefs(context: Context) =
        context.applicationContext.getSharedPreferences(FILE, Context.MODE_PRIVATE)

    fun enabled(context: Context): Boolean = prefs(context).getBoolean(KEY_ENABLED, false)

    fun setEnabled(context: Context, enabled: Boolean) {
        prefs(context).edit().putBoolean(KEY_ENABLED, enabled).apply()
    }

    fun packages(context: Context): Set<String> =
        prefs(context).getStringSet(KEY_PACKAGES, emptySet())?.toSet() ?: emptySet()

    fun setPackages(context: Context, packages: Set<String>) {
        prefs(context).edit().putStringSet(KEY_PACKAGES, packages.toSet()).apply()
    }

    fun launchMode(context: Context): String =
        prefs(context).getString(KEY_LAUNCH_MODE, EdgeBarContract.MODE_STANDARD)
            ?.takeIf { it in EdgeBarContract.launchModes } ?: EdgeBarContract.MODE_STANDARD

    fun setLaunchMode(context: Context, mode: String) {
        if (mode in EdgeBarContract.launchModes) {
            prefs(context).edit().putString(KEY_LAUNCH_MODE, mode).apply()
        }
    }
}
