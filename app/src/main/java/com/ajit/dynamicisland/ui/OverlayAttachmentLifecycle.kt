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
        // Release each ownership flag only after WindowManager confirms removal. If removal throws,
        // retain ownership so a later detach() can retry instead of silently leaking an overlay.
        if (touchAttached) {
            try {
                removeTouch()
                touchAttached = false
            } catch (_: Exception) {
                // Keep touchAttached=true; caller may retry teardown.
            }
        }
        if (drawingAttached) {
            try {
                removeDrawing()
                drawingAttached = false
            } catch (_: Exception) {
                // Keep drawingAttached=true; caller may retry teardown.
            }
        }
    }
}