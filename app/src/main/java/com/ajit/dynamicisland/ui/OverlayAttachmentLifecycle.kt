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
            // If partial cleanup also fails, retain ownership so detach() can retry removal.
            drawingAttached = runCatching(cleanupPartial).isFailure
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
            // If partial cleanup also fails, retain ownership so detach() can retry removal.
            touchAttached = runCatching(cleanupPartial).isFailure
            failure
        }
    }

    /**
     * Removes a touch window left behind after its drawing window was successfully detached.
     * A failed removal keeps ownership so a later attach/detach attempt can retry safely.
     */
    fun detachOrphanedTouch(removeTouch: () -> Unit): Boolean {
        if (!touchAttached) return true
        return try {
            removeTouch()
            touchAttached = false
            true
        } catch (_: Exception) {
            false
        }
    }

    fun detach(removeTouch: () -> Unit, removeDrawing: () -> Unit) {
        // Release each ownership flag only after WindowManager confirms removal. If removal throws,
        // retain ownership so a later detach() can retry instead of silently leaking an overlay.
        detachOrphanedTouch(removeTouch)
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