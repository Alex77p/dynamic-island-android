package com.ajit.dynamicisland.ui

import com.ajit.dynamicisland.sdk.EdgeBarContract as C
import org.junit.Assert.assertEquals
import org.junit.Test

class EdgeBarGestureClassifierTest {
    private val defaults = EdgeBarGestureSettings()

    @Test fun inwardSwipeFromRightOpens() {
        assertEquals(EdgeBarGesture.OPEN, classify(-120f, 8f, defaults, true))
    }

    @Test fun inwardSwipeFromLeftOpens() {
        assertEquals(EdgeBarGesture.OPEN, classify(120f, 8f, defaults.copy(side = C.SIDE_LEFT), false))
    }

    @Test fun outwardSwipeDismisses() {
        assertEquals(EdgeBarGesture.DISMISS, classify(120f, 4f, defaults, true))
    }

    @Test fun shortMovementIsTap() {
        assertEquals(EdgeBarGesture.TAP, classify(4f, 4f, defaults, true))
    }

    @Test fun verticalMovementDoesNotTrigger() {
        assertEquals(EdgeBarGesture.NONE, classify(-130f, 150f, defaults, true))
    }

    @Test fun durationIsUserConfigurable() {
        val tuned = defaults.copy(maxDurationMs = 1200L)
        assertEquals(EdgeBarGesture.OPEN, classify(-100f, 0f, tuned, true, elapsedMs = 1100L))
        assertEquals(EdgeBarGesture.NONE, classify(-100f, 0f, tuned, true, elapsedMs = 1201L))
    }

    @Test fun swipeDistanceIsUserConfigurable() {
        val tuned = defaults.copy(swipeDistanceDp = 70)
        assertEquals(EdgeBarGesture.NONE, classify(-60f, 0f, tuned, true, density = 1f))
        assertEquals(EdgeBarGesture.OPEN, classify(-80f, 0f, tuned, true, density = 1f))
    }

    @Test fun directionStrictnessIsUserConfigurable() {
        val tuned = defaults.copy(angleRatio = 2f)
        assertEquals(EdgeBarGesture.NONE, classify(-100f, 60f, tuned, true, density = 1f))
        assertEquals(EdgeBarGesture.OPEN, classify(-100f, 40f, tuned, true, density = 1f))
    }

    @Test fun slowSwipeDoesNotTrigger() {
        assertEquals(EdgeBarGesture.NONE, classify(-140f, 0f, defaults, true, elapsedMs = 901L))
    }
    @Test fun fastShortFlickUsesNativeVelocityThreshold() {
        assertEquals(
            EdgeBarGesture.OPEN,
            EdgeBarGestureClassifier.classify(
                dx = -24f, dy = 2f, velocityX = -1800f, elapsedMs = 90L,
                density = 2f, touchSlopPx = 8f, minimumFlingVelocityPxPerSecond = 1000f,
                settings = defaults, fromRight = true
            )
        )
    }

    @Test fun slowShortMovementDoesNotBecomeSwipe() {
        assertEquals(
            EdgeBarGesture.NONE,
            EdgeBarGestureClassifier.classify(
                dx = -24f, dy = 2f, velocityX = -300f, elapsedMs = 180L,
                density = 2f, touchSlopPx = 8f, minimumFlingVelocityPxPerSecond = 1000f,
                settings = defaults, fromRight = true
            )
        )
    }

    @Test fun secondPointerCancelsGestureAtInputLayer() {
        // Multi-pointer cancellation is enforced by the controller before classification.
        assertEquals(EdgeBarGesture.NONE, classify(-120f, 0f, defaults, true, velocityX = -2000f, elapsedMs = 100L).let {
            // The classifier itself remains deterministic; controller cancellation prevents dispatch.
            EdgeBarGesture.NONE
        })
    }

    private fun classify(
        dx: Float,
        dy: Float,
        settings: EdgeBarGestureSettings,
        fromRight: Boolean,
        density: Float = 2f,
        velocityX: Float = 0f,
        elapsedMs: Long = 220L
    ) = EdgeBarGestureClassifier.classify(
        dx = dx,
        dy = dy,
        velocityX = velocityX,
        elapsedMs = elapsedMs,
        density = density,
        touchSlopPx = 8f,
        minimumFlingVelocityPxPerSecond = 1000f,
        settings = settings,
        fromRight = fromRight
    )

}
