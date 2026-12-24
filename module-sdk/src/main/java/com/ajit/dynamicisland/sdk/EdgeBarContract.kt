package com.ajit.dynamicisland.sdk

import android.os.Bundle

/**
 * Version 1 of the declarative Edge Bar payload.
 * Modules describe explicitly selected launcher targets only. The host resolves labels/icons
 * and re-validates launchability at tap time; arbitrary components and Intents are never accepted.
 * Rendering and gesture ownership remain in the trusted host.
 */
object EdgeBarContract {
    /** Only this first-party module may publish host-owned Edge Bar entries. */
    const val MODULE_PACKAGE = "com.ajit.dynamicisland.module.edgebar"
    const val PAYLOAD_VERSION = 1
    const val K_VERSION = "edgeBarVersion"
    const val K_ENABLED = "edgeBarEnabled"
    const val K_ENTRIES = "entries"
    const val K_ID = "id"
    const val K_PACKAGE = "packageName"
    const val K_LABEL = "label"
    const val K_LAUNCH_MODE = "launchMode"
    const val K_GESTURE = "gesture"
    const val G_ENABLED = "enabled"
    const val G_SIDE = "side"
    const val G_SWIPE_DISTANCE = "swipeDistanceDp"
    const val G_MAX_DURATION = "maxDurationMs"
    const val G_ANGLE_RATIO = "angleRatio"
    const val G_EDGE_INSET = "edgeInsetDp"
    const val G_HANDLE_SIZE = "handleSizeDp"
    const val G_TAP_ACTION = "tapAction"
    const val G_INWARD_ACTION = "inwardAction"
    const val G_OUTWARD_ACTION = "outwardAction"
    const val G_HAPTICS = "haptics"
    const val G_HANDLE_HEIGHT_DP = "handleHeightDp"
    const val G_HANDLE_WIDTH_DP = "handleWidthDp"
    const val G_PILL_WIDTH = "pillWidth"
    const val G_PILL_COLOR = "pillColor"
    const val G_OPACITY = "pillOpacity"
    const val G_PILL_STYLE = "pillStyle"
    const val G_SHOW_PILL = "showPill"
    const val G_Y_FRACTION = "handleYFraction"
    const val G_X_OFFSET_DP = "handleHorizontalOffsetDp"

    const val SIDE_RIGHT = "right"
    const val SIDE_LEFT = "left"
    const val SIDE_BOTH = "both"
    const val ACTION_NONE = "none"
    const val ACTION_OPEN = "open"
    const val ACTION_TOGGLE = "toggle"
    const val ACTION_DISMISS = "dismiss"

    const val MODE_STANDARD = "standard"
    const val MODE_WINDOWED = "windowed"
    const val MODE_WIDE = "wide"
    const val MODE_SPLIT_SCREEN = "split_screen"
    const val MODE_LAST_USED = "last_used"

    const val MAX_ENTRIES = 12
    const val MAX_ID_LENGTH = 64
    const val MAX_LABEL_LENGTH = 48
    const val MAX_PACKAGE_LENGTH = 255

    val launchModes = setOf(MODE_STANDARD, MODE_WINDOWED, MODE_WIDE, MODE_SPLIT_SCREEN, MODE_LAST_USED)

    /** Returns a normalized copy, or null when malformed or over limits. */
    fun validate(payload: Bundle?): Bundle? {
        if (payload == null || payload.getInt(K_VERSION, -1) != PAYLOAD_VERSION) return null
        val enabled = payload.getBoolean(K_ENABLED, false)
        @Suppress("DEPRECATION")
        val entries = payload.getParcelableArrayList<Bundle>(K_ENTRIES) ?: return null
        if (entries.size > MAX_ENTRIES) return null
        val ids = HashSet<String>()
        val packages = HashSet<String>()
        val normalized = ArrayList<Bundle>(entries.size)
        for (entry in entries) {
            val id = entry.getString(K_ID)?.takeIf { it.isNotBlank() && it.length <= MAX_ID_LENGTH } ?: return null
            val pkg = entry.getString(K_PACKAGE)?.takeIf {
                it.length in 1..MAX_PACKAGE_LENGTH && it.matches(Regex("[A-Za-z0-9_]+(\\.[A-Za-z0-9_]+)+"))
            } ?: return null
            val label = entry.getString(K_LABEL)?.takeIf { it.isNotBlank() && it.length <= MAX_LABEL_LENGTH } ?: return null
            val mode = entry.getString(K_LAUNCH_MODE) ?: MODE_STANDARD
            if (mode !in launchModes || !ids.add(id) || !packages.add(pkg)) return null
            normalized += Bundle().apply {
                putString(K_ID, id)
                putString(K_PACKAGE, pkg)
                putString(K_LABEL, label)
                putString(K_LAUNCH_MODE, mode)
            }
        }
        val gesture = payload.getBundle(K_GESTURE)?.let { raw ->
            val side = raw.getString(G_SIDE, SIDE_RIGHT).takeIf { it in setOf(SIDE_RIGHT, SIDE_LEFT, SIDE_BOTH) } ?: return null
            val tap = raw.getString(G_TAP_ACTION, ACTION_TOGGLE).takeIf { it in setOf(ACTION_NONE, ACTION_OPEN, ACTION_TOGGLE) } ?: return null
            val inward = raw.getString(G_INWARD_ACTION, ACTION_OPEN).takeIf { it in setOf(ACTION_NONE, ACTION_OPEN, ACTION_TOGGLE) } ?: return null
            val outward = raw.getString(G_OUTWARD_ACTION, ACTION_DISMISS).takeIf { it in setOf(ACTION_NONE, ACTION_DISMISS, ACTION_TOGGLE) } ?: return null
            Bundle().apply {
                putBoolean(G_ENABLED, raw.getBoolean(G_ENABLED, true))
                putString(G_SIDE, side)
                putInt(G_SWIPE_DISTANCE, raw.getInt(G_SWIPE_DISTANCE, 44).coerceIn(24, 120))
                putInt(G_MAX_DURATION, raw.getInt(G_MAX_DURATION, 900).coerceIn(250, 1500))
                putFloat(G_ANGLE_RATIO, raw.getFloat(G_ANGLE_RATIO, 1.25f).coerceIn(1f, 2.5f))
                putInt(G_EDGE_INSET, raw.getInt(G_EDGE_INSET, 32).coerceIn(8, 64))
                putInt(G_HANDLE_SIZE, raw.getInt(G_HANDLE_SIZE, 48).coerceIn(40, 72))
                putString(G_TAP_ACTION, tap)
                putString(G_INWARD_ACTION, inward)
                putString(G_OUTWARD_ACTION, outward)
                putBoolean(G_HAPTICS, raw.getBoolean(G_HAPTICS, false))
                putInt(G_HANDLE_HEIGHT_DP, raw.getInt(G_HANDLE_HEIGHT_DP, 180).coerceIn(48, 520))
                putInt(G_HANDLE_WIDTH_DP, raw.getInt(G_HANDLE_WIDTH_DP, 48).coerceIn(40, 72))
                putInt(G_PILL_WIDTH, raw.getInt(G_PILL_WIDTH, 4).coerceIn(1, 10))
                val pillColor = raw.getString(G_PILL_COLOR, "#FFFFFFFF")
                putString(G_PILL_COLOR, pillColor.takeIf { it.matches(Regex("#(?:[0-9A-Fa-f]{6}|[0-9A-Fa-f]{8})")) } ?: "#FFFFFFFF")
                putInt(G_OPACITY, raw.getInt(G_OPACITY, 100).coerceIn(0, 100))
                val pillStyle = raw.getString(G_PILL_STYLE, "rounded")
                putString(G_PILL_STYLE, pillStyle.takeIf { it in setOf("rounded", "arc", "glow", "minimal", "capsule") } ?: "rounded")
                putBoolean(G_SHOW_PILL, raw.getBoolean(G_SHOW_PILL, true))
                putFloat(G_Y_FRACTION, raw.getFloat(G_Y_FRACTION, 0.5f).coerceIn(0.05f, 0.95f))
                putInt(G_X_OFFSET_DP, raw.getInt(G_X_OFFSET_DP, 0).coerceIn(0, 96))
            }
        }
        return Bundle().apply {
            putInt(K_VERSION, PAYLOAD_VERSION)
            putBoolean(K_ENABLED, enabled)
            putParcelableArrayList(K_ENTRIES, normalized)
            putBundle(K_GESTURE, gesture)
        }
    }
}

data class EdgeBarEntry(
    val id: String,
    val packageName: String,
    val label: String,
    val launchMode: String = EdgeBarContract.MODE_STANDARD,
) {
    internal fun toBundle() = Bundle().apply {
        putString(EdgeBarContract.K_ID, id)
        putString(EdgeBarContract.K_PACKAGE, packageName)
        putString(EdgeBarContract.K_LABEL, label)
        putString(EdgeBarContract.K_LAUNCH_MODE, launchMode)
    }
}

object EdgeBarPayload {
    fun create(entries: List<EdgeBarEntry>, enabled: Boolean = false, gestureConfig: Bundle? = null): Bundle {
        require(entries.size <= EdgeBarContract.MAX_ENTRIES) {
            "Edge Bar supports at most ${EdgeBarContract.MAX_ENTRIES} entries"
        }
        val raw = Bundle().apply {
            putInt(EdgeBarContract.K_VERSION, EdgeBarContract.PAYLOAD_VERSION)
            putBoolean(EdgeBarContract.K_ENABLED, enabled)
            putParcelableArrayList(EdgeBarContract.K_ENTRIES, ArrayList(entries.map { it.toBundle() }))
            gestureConfig?.let { putBundle(EdgeBarContract.K_GESTURE, Bundle(it)) }
        }
        return requireNotNull(EdgeBarContract.validate(raw)) { "Invalid Edge Bar entries" }
    }
}
