package com.ajit.dynamicisland.module.edgebar

import android.content.Context

/**
 * Minimal Edge Bar-owned preference adapter for the Smart Edge preview component.
 * Only appearance fields used by the preview are retained; no Smart Edge service,
 * automation, accessibility, notification, or root preference dependencies are imported.
 */
class EdgeBarAppearancePrefs(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences("edge_bar", Context.MODE_PRIVATE)

    var panelSide: String
        get() = prefs.getString(KEY_SIDE, SIDE_RIGHT) ?: SIDE_RIGHT
        set(value) { if (value in setOf(SIDE_LEFT, SIDE_RIGHT, SIDE_BOTH)) prefs.edit().putString(KEY_SIDE, value).apply() }

    var handleHeight: Int
        get() = prefs.getInt(KEY_HANDLE_HEIGHT, 180)
        set(value) { prefs.edit().putInt(KEY_HANDLE_HEIGHT, value.coerceIn(48, 520)).apply() }

    var handleWidth: Int
        get() = prefs.getInt(KEY_HANDLE_WIDTH, 48)
        set(value) { prefs.edit().putInt(KEY_HANDLE_WIDTH, value.coerceIn(40, 72)).apply() }

    var pillWidth: Int
        get() = prefs.getInt(KEY_PILL_WIDTH, 4)
        set(value) { prefs.edit().putInt(KEY_PILL_WIDTH, value.coerceIn(1, 10)).apply() }

    var pillColor: String
        get() = prefs.getString(KEY_PILL_COLOR, "#FFFFFFFF") ?: "#FFFFFFFF"
        set(value) { prefs.edit().putString(KEY_PILL_COLOR, value).apply() }

    var panelOpacity: Int
        get() = prefs.getInt(KEY_PANEL_OPACITY, 100)
        set(value) { prefs.edit().putInt(KEY_PANEL_OPACITY, value.coerceIn(0, 100)).apply() }

    var pillStyle: String
        get() = prefs.getString(KEY_PILL_STYLE, PILL_STYLE_ROUNDED) ?: PILL_STYLE_ROUNDED
        set(value) { if (value in PILL_STYLES) prefs.edit().putString(KEY_PILL_STYLE, value).apply() }

    var showPill: Boolean
        get() = prefs.getBoolean(KEY_SHOW_PILL, true)
        set(value) { prefs.edit().putBoolean(KEY_SHOW_PILL, value).apply() }

    var handleYFraction: Float
        get() = prefs.getFloat(KEY_Y_FRACTION, 0.5f)
        set(value) { prefs.edit().putFloat(KEY_Y_FRACTION, value.coerceIn(0.05f, 0.95f)).apply() }

    var handleHorizontalOffset: Int
        get() = prefs.getInt(KEY_HORIZONTAL_OFFSET, 0).coerceIn(0, 96)
        set(value) { prefs.edit().putInt(KEY_HORIZONTAL_OFFSET, value.coerceIn(0, 96)).apply() }

    var handleYFractionLandscape: Float
        get() = prefs.getFloat(KEY_Y_FRACTION_LANDSCAPE, 0.5f)
        set(value) { prefs.edit().putFloat(KEY_Y_FRACTION_LANDSCAPE, value.coerceIn(0.05f, 0.95f)).apply() }

    var handleVerticalOffset: Int
        get() = prefs.getInt(KEY_VERTICAL_OFFSET, 0)
        set(value) { prefs.edit().putInt(KEY_VERTICAL_OFFSET, value.coerceIn(-1000, 1000)).apply() }

    companion object {
        const val SIDE_RIGHT = "right"
        const val SIDE_LEFT = "left"
        const val SIDE_BOTH = "both"
        const val PILL_STYLE_ROUNDED = "rounded"
        const val PILL_STYLE_ARC = "arc"
        private val PILL_STYLES = setOf("rounded", "arc", "glow", "minimal", "capsule")

        private const val KEY_SIDE = "gesture_side"
        private const val KEY_HANDLE_HEIGHT = "appearance_handle_height"
        private const val KEY_HANDLE_WIDTH = "handle_size"
        private const val KEY_PILL_WIDTH = "appearance_pill_width"
        private const val KEY_PILL_COLOR = "appearance_pill_color"
        private const val KEY_PANEL_OPACITY = "appearance_opacity"
        private const val KEY_PILL_STYLE = "appearance_pill_style"
        private const val KEY_SHOW_PILL = "appearance_show_pill"
        private const val KEY_Y_FRACTION = "appearance_y_fraction"
        private const val KEY_HORIZONTAL_OFFSET = "appearance_horizontal_offset"
        private const val KEY_Y_FRACTION_LANDSCAPE = "appearance_y_fraction_landscape"
        private const val KEY_VERTICAL_OFFSET = "appearance_vertical_offset"
    }
}
