package com.ajit.dynamicisland.ui

import android.view.WindowManager
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class OverlayWindowPolicyTest {
    @Test fun touchWindowIsRetriedOnlyWhenDrawingWindowSurvivedWithoutIt() {
        assertFalse(OverlayWindowPolicy.shouldRetryTouchWindow(false, false))
        assertTrue(OverlayWindowPolicy.shouldRetryTouchWindow(true, false))
        assertFalse(OverlayWindowPolicy.shouldRetryTouchWindow(true, true))
        assertFalse(OverlayWindowPolicy.shouldRetryTouchWindow(false, true))
    }

    @Test fun drawingFallbackAddsOutsideTouchFlagsAndPreservesTouchableState() {
        val base = WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE or
            WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN

        val hidden = OverlayWindowPolicy.drawingFlags(base, touchable = false, fallback = true)
        assertTrue(hidden and WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE != 0)
        assertTrue(hidden and WindowManager.LayoutParams.FLAG_WATCH_OUTSIDE_TOUCH != 0)
        assertTrue(hidden and WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL != 0)

        val visible = OverlayWindowPolicy.drawingFlags(base, touchable = true, fallback = true)
        assertEquals(0, visible and WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE)
        assertTrue(visible and WindowManager.LayoutParams.FLAG_WATCH_OUTSIDE_TOUCH != 0)
        assertTrue(visible and WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL != 0)
    }

    @Test fun touchWindowInheritsCurrentVisibilityTouchability() {
        val base = WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN
        val hidden = OverlayWindowPolicy.touchFlags(base, touchable = false)
        val visible = OverlayWindowPolicy.touchFlags(base, touchable = true)

        assertTrue(hidden and WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE != 0)
        assertEquals(0, visible and WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE)
    }
}
