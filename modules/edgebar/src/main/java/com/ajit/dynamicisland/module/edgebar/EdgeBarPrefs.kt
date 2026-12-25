package com.ajit.dynamicisland.module.edgebar

import android.content.Context
import android.os.Bundle
import org.json.JSONArray
import org.json.JSONObject
import com.ajit.dynamicisland.sdk.EdgeBarTile
import com.ajit.dynamicisland.sdk.EdgeBarTileContract
import com.ajit.dynamicisland.sdk.EdgeBarContract

/** Private, durable settings for the independent Edge Bar module. */
object EdgeBarPrefs {
    private const val FILE = "edge_bar"
    private const val KEY_ENABLED = "enabled"
    private const val KEY_PACKAGES = "packages"
    private const val KEY_PACKAGE_ORDER = "package_order"
    private const val KEY_LAUNCH_MODE = "launch_mode"
    private const val KEY_APP_MODES = "app_modes"
    private const val KEY_GESTURE_ENABLED = "gesture_enabled"
    private const val KEY_GESTURE_SIDE = "gesture_side"
    private const val KEY_SWIPE_DISTANCE = "swipe_distance"
    private const val KEY_MAX_DURATION = "max_duration"
    private const val KEY_ANGLE_RATIO = "angle_ratio"
    private const val KEY_EDGE_INSET = "edge_inset"
    private const val KEY_HANDLE_SIZE = "handle_size"
    private const val KEY_TAP_ACTION = "tap_action"
    private const val KEY_INWARD_ACTION = "inward_action"
    private const val KEY_OUTWARD_ACTION = "outward_action"
    private const val KEY_HAPTICS = "haptics"
    private const val KEY_CUSTOM_TILES = "custom_tiles"

    private fun prefs(context: Context) =
        context.applicationContext.getSharedPreferences(FILE, Context.MODE_PRIVATE)

    fun enabled(context: Context): Boolean = prefs(context).getBoolean(KEY_ENABLED, false)

    fun setEnabled(context: Context, enabled: Boolean) {
        prefs(context).edit().putBoolean(KEY_ENABLED, enabled).apply()
    }

    /** Ordered favorites. Existing set-based preferences are migrated deterministically. */
    fun orderedPackages(context: Context): List<String> {
        val p = prefs(context)
        val savedOrder = p.getString(KEY_PACKAGE_ORDER, null)
        if (savedOrder != null) {
            return savedOrder.split('\n').filter { it.isNotBlank() }.distinct()
        }
        return p.getStringSet(KEY_PACKAGES, emptySet()).orEmpty().sorted()
    }

    fun packages(context: Context): Set<String> = orderedPackages(context).toSet()

    fun setPackages(context: Context, packages: Collection<String>) {
        val ordered = packages.filter { it.isNotBlank() }.distinct().take(EdgeBarContract.MAX_ENTRIES)
        prefs(context).edit()
            .putString(KEY_PACKAGE_ORDER, ordered.joinToString("\n"))
            .remove(KEY_PACKAGES)
            .apply()
    }

    /** Ordered custom tiles are stored independently from the legacy 12-app launcher list. */
    fun tiles(context: Context): List<EdgeBarTile> {
        val raw = prefs(context).getString(KEY_CUSTOM_TILES, null) ?: return emptyList()
        return runCatching {
            val array = JSONArray(raw)
            buildList {
                for (index in 0 until array.length()) {
                    val item = array.optJSONObject(index) ?: continue
                    val candidate = EdgeBarTile(
                        item.optString("id"), item.optString("type"), item.optString("label"),
                        item.optString("package").takeIf { it.isNotBlank() },
                        item.optString("action").takeIf { it.isNotBlank() }
                    )
                    if (runCatching { EdgeBarTileContract.createPages(listOf(candidate)); true }.getOrDefault(false)) add(candidate)
                }
            }.distinctBy { it.id }
        }.getOrDefault(emptyList())
    }

    fun setTiles(context: Context, tiles: Collection<EdgeBarTile>) {
        val clean = tiles.distinctBy { it.id }.filter { runCatching { EdgeBarTileContract.createPages(listOf(it)); true }.getOrDefault(false) }
        val array = JSONArray()
        clean.forEach { tile ->
            array.put(JSONObject().apply {
                put("id", tile.id); put("type", tile.type); put("label", tile.label)
                put("package", tile.packageName ?: ""); put("action", tile.actionKey ?: "")
            })
        }
        prefs(context).edit().putString(KEY_CUSTOM_TILES, array.toString()).apply()
    }

    fun launchMode(context: Context): String =
        prefs(context).getString(KEY_LAUNCH_MODE, EdgeBarContract.MODE_STANDARD)
            ?.takeIf { it in EdgeBarContract.launchModes } ?: EdgeBarContract.MODE_STANDARD

    fun setLaunchMode(context: Context, mode: String) {
        if (mode in EdgeBarContract.launchModes) prefs(context).edit().putString(KEY_LAUNCH_MODE, mode).apply()
    }

    fun appLaunchMode(context: Context, pkg: String): String {
        val mapping = prefs(context).getStringSet(KEY_APP_MODES, emptySet()).orEmpty()
        return mapping.firstOrNull { it.startsWith("$pkg=") }?.substringAfter("=")
            ?.takeIf { it in EdgeBarContract.launchModes } ?: launchMode(context)
    }

    fun setAppLaunchMode(context: Context, pkg: String, mode: String) {
        if (mode !in EdgeBarContract.launchModes) return
        val p = prefs(context)
        val updated = p.getStringSet(KEY_APP_MODES, emptySet()).orEmpty()
            .filterNot { it.startsWith("$pkg=") }.toMutableSet()
        updated += "$pkg=$mode"
        p.edit().putStringSet(KEY_APP_MODES, updated).apply()
    }

    fun gestureConfig(context: Context): Bundle {
        val p = prefs(context)
        return Bundle().apply {
            putBoolean(EdgeBarContract.G_ENABLED, p.getBoolean(KEY_GESTURE_ENABLED, true))
            putString(EdgeBarContract.G_SIDE, p.getString(KEY_GESTURE_SIDE, EdgeBarContract.SIDE_RIGHT))
            putInt(EdgeBarContract.G_SWIPE_DISTANCE, p.getInt(KEY_SWIPE_DISTANCE, 44))
            putInt(EdgeBarContract.G_MAX_DURATION, p.getInt(KEY_MAX_DURATION, 900))
            putFloat(EdgeBarContract.G_ANGLE_RATIO, p.getFloat(KEY_ANGLE_RATIO, 1.25f))
            putInt(EdgeBarContract.G_EDGE_INSET, p.getInt(KEY_EDGE_INSET, 32))
            putInt(EdgeBarContract.G_HANDLE_SIZE, p.getInt(KEY_HANDLE_SIZE, 48))
            putString(EdgeBarContract.G_TAP_ACTION, p.getString(KEY_TAP_ACTION, EdgeBarContract.ACTION_TOGGLE))
            putString(EdgeBarContract.G_INWARD_ACTION, p.getString(KEY_INWARD_ACTION, EdgeBarContract.ACTION_OPEN))
            putString(EdgeBarContract.G_OUTWARD_ACTION, p.getString(KEY_OUTWARD_ACTION, EdgeBarContract.ACTION_DISMISS))
            putBoolean(EdgeBarContract.G_HAPTICS, p.getBoolean(KEY_HAPTICS, false))
            val appearance = EdgeBarAppearancePrefs(context)
            putInt(EdgeBarContract.G_HANDLE_HEIGHT_DP, appearance.handleHeight)
            putInt(EdgeBarContract.G_HANDLE_WIDTH_DP, appearance.handleWidth)
            putInt(EdgeBarContract.G_PILL_WIDTH, appearance.pillWidth)
            putString(EdgeBarContract.G_PILL_COLOR, appearance.pillColor)
            putInt(EdgeBarContract.G_OPACITY, appearance.panelOpacity)
            putString(EdgeBarContract.G_PILL_STYLE, appearance.pillStyle)
            putBoolean(EdgeBarContract.G_SHOW_PILL, appearance.showPill)
            putFloat(EdgeBarContract.G_Y_FRACTION, appearance.handleYFraction)
            putInt(EdgeBarContract.G_X_OFFSET_DP, appearance.handleHorizontalOffset)
        }
    }

    fun setGestureInt(context: Context, key: String, value: Int) {
        val prefKey = when (key) {
            EdgeBarContract.G_SWIPE_DISTANCE -> KEY_SWIPE_DISTANCE
            EdgeBarContract.G_MAX_DURATION -> KEY_MAX_DURATION
            EdgeBarContract.G_EDGE_INSET -> KEY_EDGE_INSET
            EdgeBarContract.G_HANDLE_SIZE -> KEY_HANDLE_SIZE
            else -> return
        }
        prefs(context).edit().putInt(prefKey, value).apply()
    }

    fun setGestureFloat(context: Context, key: String, value: Float) {
        if (key == EdgeBarContract.G_ANGLE_RATIO) prefs(context).edit().putFloat(KEY_ANGLE_RATIO, value).apply()
    }

    fun setGestureString(context: Context, key: String, value: String) {
        val pair = when (key) {
            EdgeBarContract.G_SIDE -> KEY_GESTURE_SIDE to setOf(EdgeBarContract.SIDE_RIGHT, EdgeBarContract.SIDE_LEFT, EdgeBarContract.SIDE_BOTH)
            EdgeBarContract.G_TAP_ACTION -> KEY_TAP_ACTION to setOf(EdgeBarContract.ACTION_NONE, EdgeBarContract.ACTION_OPEN, EdgeBarContract.ACTION_TOGGLE)
            EdgeBarContract.G_INWARD_ACTION -> KEY_INWARD_ACTION to setOf(EdgeBarContract.ACTION_NONE, EdgeBarContract.ACTION_OPEN, EdgeBarContract.ACTION_TOGGLE)
            EdgeBarContract.G_OUTWARD_ACTION -> KEY_OUTWARD_ACTION to setOf(EdgeBarContract.ACTION_NONE, EdgeBarContract.ACTION_DISMISS, EdgeBarContract.ACTION_TOGGLE)
            else -> return
        }
        if (value in pair.second) prefs(context).edit().putString(pair.first, value).apply()
    }

    fun setGestureBoolean(context: Context, key: String, value: Boolean) {
        val prefKey = when (key) {
            EdgeBarContract.G_ENABLED -> KEY_GESTURE_ENABLED
            EdgeBarContract.G_HAPTICS -> KEY_HAPTICS
            else -> return
        }
        prefs(context).edit().putBoolean(prefKey, value).apply()
    }
}
