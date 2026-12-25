package com.ajit.dynamicisland.core

/**
 * Small, thread-safe lifecycle epoch gate. A callback may mutate tracker state only when it
 * carries the generation created by the currently active start() call.
 */
internal class MediaTrackerLifecycleGate {
    private var generation = 0L
    private var active = false

    @Synchronized
    fun start(): Long? {
        if (active) return null
        active = true
        generation += 1
        return generation
    }

    @Synchronized
    fun stop(): Boolean {
        if (!active) return false
        active = false
        generation += 1
        return true
    }

    @Synchronized
    fun isActive(candidate: Long): Boolean = active && generation == candidate
}
