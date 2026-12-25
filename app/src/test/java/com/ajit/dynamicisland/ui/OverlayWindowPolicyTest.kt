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

    @Test fun drawingFlagsPreserveFocusableInputStateAcrossFallbackRetry() {
        val base = WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
            WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE or
            WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN

        val focusable = OverlayWindowPolicy.drawingFlags(
            base, touchable = true, fallback = false, focusable = true
        )
        assertEquals(0, focusable and WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE)
        assertEquals(0, focusable and WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE)

        val fallback = OverlayWindowPolicy.drawingFlags(
            base, touchable = true, fallback = true, focusable = true
        )
        assertEquals(0, fallback and WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE)
        assertTrue(fallback and WindowManager.LayoutParams.FLAG_WATCH_OUTSIDE_TOUCH != 0)
        assertTrue(fallback and WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL != 0)

        val nonFocusable = OverlayWindowPolicy.drawingFlags(
            base, touchable = false, fallback = false, focusable = false
        )
        assertTrue(nonFocusable and WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE != 0)
    }

    @Test fun touchWindowRemainsTouchableWhileDrawingWindowIsNotTouchable() {
        val drawingBase = WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE or
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
            WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN
        val touchBase = WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
            WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
            WindowManager.LayoutParams.FLAG_WATCH_OUTSIDE_TOUCH or
            WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL

        val drawing = OverlayWindowPolicy.drawingFlags(
            drawingBase, touchable = false, fallback = false
        )
        val touch = OverlayWindowPolicy.touchFlags(touchBase, touchable = true)

        assertTrue(drawing and WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE != 0)
        assertEquals(0, touch and WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE)
        assertTrue(touch and WindowManager.LayoutParams.FLAG_WATCH_OUTSIDE_TOUCH != 0)
    }
}
