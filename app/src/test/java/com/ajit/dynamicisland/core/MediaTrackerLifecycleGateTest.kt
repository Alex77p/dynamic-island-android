package com.ajit.dynamicisland.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class MediaTrackerLifecycleGateTest {
    @Test fun duplicateStartDoesNotCreateAnotherActiveGeneration() {
        val gate = MediaTrackerLifecycleGate()

        val first = gate.start()

        assertTrue(first != null)
        assertNull(gate.start())
        assertTrue(gate.isActive(first!!))
    }

    @Test fun stopInvalidatesCallbacksFromTheActiveGeneration() {
        val gate = MediaTrackerLifecycleGate()
        val generation = gate.start()!!

        assertTrue(gate.stop())
        assertFalse(gate.isActive(generation))
        assertFalse(gate.stop())
    }

    @Test fun restartRejectsCallbacksFromThePreviousGeneration() {
        val gate = MediaTrackerLifecycleGate()
        val first = gate.start()!!

        gate.stop()
        val second = gate.start()!!

        assertNotEquals(first, second)
        assertFalse(gate.isActive(first))
        assertTrue(gate.isActive(second))
    }

    @Test fun stoppingAnInactiveTrackerIsIdempotent() {
        val gate = MediaTrackerLifecycleGate()

        assertFalse(gate.stop())
        val generation = gate.start()!!
        assertEquals(true, gate.isActive(generation))
        assertTrue(gate.stop())
        assertFalse(gate.isActive(generation))
    }
}
