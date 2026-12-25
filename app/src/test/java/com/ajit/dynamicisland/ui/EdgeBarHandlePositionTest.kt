package com.ajit.dynamicisland.ui

import org.junit.Assert.assertEquals
import org.junit.Test

class EdgeBarHandlePositionTest {
    @Test fun zeroOffsetPlacesHandleFlushAgainstSelectedEdge() {
        assertEquals(0, edgeBarHandleOffsetDp(393f, 48, 0))
    }

    @Test fun configuredOffsetIsMeasuredFromScreenEdge() {
        assertEquals(1, edgeBarHandleOffsetDp(393f, 48, 1))
        assertEquals(24, edgeBarHandleOffsetDp(393f, 48, 24))
    }

    @Test fun offsetCannotMoveHandlePastOppositeEdge() {
        assertEquals(345, edgeBarHandleOffsetDp(393f, 48, 500))
        assertEquals(0, edgeBarHandleOffsetDp(40f, 48, 20))
    }
}
