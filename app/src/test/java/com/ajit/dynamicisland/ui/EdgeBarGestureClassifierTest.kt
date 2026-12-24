package com.ajit.dynamicisland.ui

import org.junit.Assert.assertEquals
import org.junit.Test

class EdgeBarGestureClassifierTest {
    @Test fun inwardSwipeOpens() {
        assertEquals(
            EdgeBarGesture.OPEN,
            EdgeBarGestureClassifier.classify(dx = -120f, dy = 8f, elapsedMs = 220L, density = 2f)
        )
    }

    @Test fun outwardSwipeDismisses() {
        assertEquals(
            EdgeBarGesture.DISMISS,
            EdgeBarGestureClassifier.classify(dx = 120f, dy = 4f, elapsedMs = 240L, density = 2f)
        )
    }

    @Test fun shortMovementIsTap() {
        assertEquals(
            EdgeBarGesture.TAP,
            EdgeBarGestureClassifier.classify(dx = 8f, dy = 6f, elapsedMs = 180L, density = 2f)
        )
    }

    @Test fun verticalMovementDoesNotTrigger() {
        assertEquals(
            EdgeBarGesture.NONE,
            EdgeBarGestureClassifier.classify(dx = -130f, dy = 150f, elapsedMs = 200L, density = 2f)
        )
    }

    @Test fun slowSwipeDoesNotTrigger() {
        assertEquals(
            EdgeBarGesture.NONE,
            EdgeBarGestureClassifier.classify(dx = -140f, dy = 0f, elapsedMs = 901L, density = 2f)
        )
    }

    @Test fun subThresholdMovementDoesNotTrigger() {
        assertEquals(
            EdgeBarGesture.NONE,
            EdgeBarGestureClassifier.classify(dx = -60f, dy = 0f, elapsedMs = 200L, density = 2f)
        )
    }
}
