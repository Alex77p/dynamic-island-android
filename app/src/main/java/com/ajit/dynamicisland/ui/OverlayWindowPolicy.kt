package com.ajit.dynamicisland.ui

import android.view.WindowManager

/**
 * Pure window-flag and retry policy shared by the overlay lifecycle and JVM regression tests.
 */
internal object OverlayWindowPolicy {
    fun shouldRetryTouchWindow(drawingAttached: Boolean, touchAttached: Boolean): Boolean =
        drawingAttached && !touchAttached

    fun drawingFlags(baseFlags: Int, touchable: Boolean, fallback: Boolean, focusable: Boolean = false): Int {
        var flags = if (touchable) {
            baseFlags and WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE.inv()
        } else {
            baseFlags or WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE
        }
        flags = if (focusable) {
            flags and WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE.inv()
        } else {
            flags or WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE
        }
        if (fallback) {
            flags = flags or WindowManager.LayoutParams.FLAG_WATCH_OUTSIDE_TOUCH or
                WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL
        }
        return flags
    }

    fun touchFlags(baseFlags: Int, touchable: Boolean): Int =
        if (touchable) {
            baseFlags and WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE.inv()
        } else {
            baseFlags or WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE
        }
}
