package com.ajit.dynamicisland.ui

/**
 * Small, platform-independent state machine for the two overlay windows.
 *
 * WindowManager operations are injected so attach failures, partial cleanup, retry and teardown
 * ordering can be regression-tested without relying on a device-specific WindowManager.
 */
internal class OverlayAttachmentLifecycle {
    var drawingAttached: Boolean = false
        private set
    var touchAttached: Boolean = false
        private set

    fun attachDrawing(add: () -> Unit, cleanupPartial: () -> Unit): Exception? {
        if (drawingAttached) return null
        return try {
            add()
            drawingAttached = true
            null
        } catch (failure: Exception) {
            runCatching(cleanupPartial)
            drawingAttached = false
            failure
        }
    }

    fun attachTouch(add: () -> Unit, cleanupPartial: () -> Unit): Exception? {
        if (!drawingAttached || touchAttached) return null
        return try {
            add()
            touchAttached = true
            null
        } catch (failure: Exception) {
            runCatching(cleanupPartial)
            touchAttached = false
            failure
        }
    }

    fun detach(removeTouch: () -> Unit, removeDrawing: () -> Unit) {
        val hadTouch = touchAttached
        val hadDrawing = drawingAttached
        // Clear ownership before calling WindowManager: repeated or re-entrant detach is harmless.
        touchAttached = false
        drawingAttached = false
        if (hadTouch) runCatching(removeTouch)
        if (hadDrawing) runCatching(removeDrawing)
    }
}