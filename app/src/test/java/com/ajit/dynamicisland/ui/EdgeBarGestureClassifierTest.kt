package com.ajit.dynamicisland.ui

import com.ajit.dynamicisland.sdk.EdgeBarContract as C
import org.junit.Assert.assertEquals
import org.junit.Test

class EdgeBarGestureClassifierTest {
    private val defaults = EdgeBarGestureSettings()

    @Test fun inwardSwipeFromRightOpens() {
        assertEquals(EdgeBarGesture.OPEN, EdgeBarGestureClassifier.classify(-120f, 8f, 220L, 2f, defaults, true))
    }

    @Test fun inwardSwipeFromLeftOpens() {
        assertEquals(EdgeBarGesture.OPEN, EdgeBarGestureClassifier.classify(120f, 8f, 220L, 2f, defaults.copy(side = C.SIDE_LEFT), false))
    }

    @Test fun outwardSwipeDismisses() {
        assertEquals(EdgeBarGesture.DISMISS, EdgeBarGestureClassifier.classify(120f, 4f, 240L, 2f, defaults, true))
    }

    @Test fun shortMovementIsTap() {
        assertEquals(EdgeBarGesture.TAP, EdgeBarGestureClassifier.classify(8f, 6f, 180L, 2f, defaults, true))
    }

    @Test fun verticalMovementDoesNotTrigger() {
        assertEquals(EdgeBarGesture.NONE, EdgeBarGestureClassifier.classify(-130f, 150f, 200L, 2f, defaults, true))
    }

    @Test fun durationIsUserConfigurable() {
        val tuned = defaults.copy(maxDurationMs = 1200L)
        assertEquals(EdgeBarGesture.OPEN, EdgeBarGestureClassifier.classify(-100f, 0f, 1100L, 2f, tuned, true))
        assertEquals(EdgeBarGesture.NONE, EdgeBarGestureClassifier.classify(-100f, 0f, 1201L, 2f, tuned, true))
    }

    @Test fun swipeDistanceIsUserConfigurable() {
        val tuned = defaults.copy(swipeDistanceDp = 70)
        assertEquals(EdgeBarGesture.NONE, EdgeBarGestureClassifier.classify(-100f, 0f, 200L, 1f, tuned, true))
        assertEquals(EdgeBarGesture.OPEN, EdgeBarGestureClassifier.classify(-80f, 0f, 200L, 1f, tuned, true))
    }

    @Test fun directionStrictnessIsUserConfigurable() {
        val tuned = defaults.copy(angleRatio = 2f)
        assertEquals(EdgeBarGesture.NONE, EdgeBarGestureClassifier.classify(-100f, 60f, 200L, 1f, tuned, true))
        assertEquals(EdgeBarGesture.OPEN, EdgeBarGestureClassifier.classify(-100f, 40f, 200L, 1f, tuned, true))
    }

    @Test fun slowSwipeDoesNotTrigger() {
        assertEquals(EdgeBarGesture.NONE, EdgeBarGestureClassifier.classify(-140f, 0f, 901L, 2f, defaults, true))
    }
}
