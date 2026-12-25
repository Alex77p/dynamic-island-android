package com.ajit.dynamicisland.ui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class OverlayAttachmentLifecycleTest {
    @Test fun failedDrawingPartialCleanupRetainsOwnershipForDetachRetry() {
        val lifecycle = OverlayAttachmentLifecycle()

        val failure = lifecycle.attachDrawing(
            add = { throw IllegalStateException("partial drawing add") },
            cleanupPartial = { throw IllegalStateException("drawing removal failed") },
        )

        assertNotNull(failure)
        assertTrue(lifecycle.drawingAttached)
        lifecycle.detach(removeTouch = {}, removeDrawing = {})
        assertFalse(lifecycle.drawingAttached)
    }

    @Test fun failedTouchPartialCleanupRetainsOwnershipForDetachRetry() {
        val lifecycle = OverlayAttachmentLifecycle()
        lifecycle.attachDrawing(add = {}, cleanupPartial = {})

        val failure = lifecycle.attachTouch(
            add = { throw IllegalStateException("partial touch add") },
            cleanupPartial = { throw IllegalStateException("touch removal failed") },
        )

        assertNotNull(failure)
        assertTrue(lifecycle.touchAttached)
        lifecycle.detach(removeTouch = {}, removeDrawing = {})
        assertFalse(lifecycle.touchAttached)
        assertFalse(lifecycle.drawingAttached)
    }

    @Test fun drawingAttachFailureCleansPartialWindowAndAllowsRetry() {
        val lifecycle = OverlayAttachmentLifecycle()
        var cleanupCount = 0

        val failure = lifecycle.attachDrawing(
            add = { throw IllegalStateException("simulated addView failure") },
            cleanupPartial = { cleanupCount++ },
        )

        assertNotNull(failure)
        assertEquals(1, cleanupCount)
        assertFalse(lifecycle.drawingAttached)
        assertFalse(lifecycle.touchAttached)

        assertNull(lifecycle.attachDrawing(add = {}, cleanupPartial = { cleanupCount++ }))
        assertTrue(lifecycle.drawingAttached)
    }

    @Test fun failedTouchAttachCleansPartialWindowAndCanBeRetried() {
        val lifecycle = OverlayAttachmentLifecycle()
        assertNull(lifecycle.attachDrawing(add = {}, cleanupPartial = {}))
        var partialTouchCleanup = 0

        val failure = lifecycle.attachTouch(
            add = { throw IllegalStateException("simulated touch addView failure") },
            cleanupPartial = { partialTouchCleanup++ },
        )

        assertNotNull(failure)
        assertEquals(1, partialTouchCleanup)
        assertTrue(lifecycle.drawingAttached)
        assertFalse(lifecycle.touchAttached)

        assertNull(lifecycle.attachTouch(add = {}, cleanupPartial = { partialTouchCleanup++ }))
        assertTrue(lifecycle.touchAttached)
    }

    @Test fun detachRemovesTouchBeforeDrawingAndIsIdempotent() {
        val lifecycle = OverlayAttachmentLifecycle()
        lifecycle.attachDrawing(add = {}, cleanupPartial = {})
        lifecycle.attachTouch(add = {}, cleanupPartial = {})
        val removals = mutableListOf<String>()

        lifecycle.detach(
            removeTouch = { removals += "touch" },
            removeDrawing = { removals += "drawing" },
        )
        lifecycle.detach(
            removeTouch = { removals += "touch-again" },
            removeDrawing = { removals += "drawing-again" },
        )

        assertEquals(listOf("touch", "drawing"), removals)
        assertFalse(lifecycle.drawingAttached)
        assertFalse(lifecycle.touchAttached)
    }

    @Test fun detachAfterTouchFailureRemovesOnlyDrawingWindow() {
        val lifecycle = OverlayAttachmentLifecycle()
        lifecycle.attachDrawing(add = {}, cleanupPartial = {})
        lifecycle.attachTouch(
            add = { throw IllegalStateException("touch unavailable") },
            cleanupPartial = {},
        )
        val removals = mutableListOf<String>()

        lifecycle.detach(
            removeTouch = { removals += "touch" },
            removeDrawing = { removals += "drawing" },
        )

        assertEquals(listOf("drawing"), removals)
        assertFalse(lifecycle.drawingAttached)
    }

    @Test fun failedTouchRemovalRetainsOwnershipAndCanBeRetried() {
        val lifecycle = OverlayAttachmentLifecycle()
        lifecycle.attachDrawing(add = {}, cleanupPartial = {})
        lifecycle.attachTouch(add = {}, cleanupPartial = {})
        var attempts = 0

        lifecycle.detach(
            removeTouch = {
                attempts++
                if (attempts == 1) throw IllegalStateException("transient removeView failure")
            },
            removeDrawing = {},
        )

        assertTrue(lifecycle.touchAttached)
        assertFalse(lifecycle.drawingAttached)

        lifecycle.detach(removeTouch = { attempts++ }, removeDrawing = {})
        assertEquals(2, attempts)
        assertFalse(lifecycle.touchAttached)
    }

    @Test fun orphanedTouchWindowMustBeRemovedBeforeDrawingCanBeReattached() {
        val lifecycle = OverlayAttachmentLifecycle()
        lifecycle.attachDrawing(add = {}, cleanupPartial = {})
        lifecycle.attachTouch(add = {}, cleanupPartial = {})

        // Simulate touch removal failing while drawing removal succeeds.
        lifecycle.detach(
            removeTouch = { throw IllegalStateException("transient touch remove failure") },
            removeDrawing = {},
        )
        assertFalse(lifecycle.drawingAttached)
        assertTrue(lifecycle.touchAttached)

        var attempts = 0
        assertFalse(lifecycle.detachOrphanedTouch {
            attempts++
            throw IllegalStateException("touch still attached")
        })
        assertTrue(lifecycle.touchAttached)

        assertTrue(lifecycle.detachOrphanedTouch { attempts++ })
        assertEquals(2, attempts)
        assertFalse(lifecycle.touchAttached)
        assertNull(lifecycle.attachDrawing(add = {}, cleanupPartial = {}))
        assertTrue(lifecycle.drawingAttached)
    }

    @Test fun failedDrawingRemovalRetainsOwnershipAndCanBeRetried() {
        val lifecycle = OverlayAttachmentLifecycle()
        lifecycle.attachDrawing(add = {}, cleanupPartial = {})
        var attempts = 0

        lifecycle.detach(
            removeTouch = {},
            removeDrawing = {
                attempts++
                if (attempts == 1) throw IllegalStateException("transient removeView failure")
            },
        )

        assertTrue(lifecycle.drawingAttached)
        lifecycle.detach(removeTouch = {}, removeDrawing = { attempts++ })
        assertEquals(2, attempts)
        assertFalse(lifecycle.drawingAttached)
    }

    @Test fun touchWindowCannotAttachBeforeDrawingWindow() {
        val lifecycle = OverlayAttachmentLifecycle()

        val failure = lifecycle.attachTouch(add = {}, cleanupPartial = {})

        assertNull(failure)
        assertFalse(lifecycle.touchAttached)
    }
}