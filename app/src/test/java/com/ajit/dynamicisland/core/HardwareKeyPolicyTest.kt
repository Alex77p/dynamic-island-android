package com.ajit.dynamicisland.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class HardwareKeyPolicyTest {
    @Test fun onlyVolumeKeysAreSupported() {
        assertTrue(HardwareKeyPolicy.isSupportedKey(HardwareKeyPolicy.KEY_VOLUME_UP))
        assertTrue(HardwareKeyPolicy.isSupportedKey(HardwareKeyPolicy.KEY_VOLUME_DOWN))
        assertFalse(HardwareKeyPolicy.isSupportedKey(3))   // Home
        assertFalse(HardwareKeyPolicy.isSupportedKey(26))  // Power
        assertFalse(HardwareKeyPolicy.isSupportedKey(82))  // Menu
    }

    @Test fun disabledMappingPassesThrough() {
        val tracker = HardwareKeyEventTracker()
        val result = tracker.handle(24, HardwareKeyPolicy.ACTION_DOWN, 0, false, 24)
        assertEquals(HardwareKeyEventTracker.Decision(false, false), result)
    }

    @Test fun unsupportedAndUnselectedKeysPassThrough() {
        val tracker = HardwareKeyEventTracker()
        assertEquals(HardwareKeyEventTracker.Decision(false, false),
            tracker.handle(26, HardwareKeyPolicy.ACTION_DOWN, 0, true, 26))
        assertEquals(HardwareKeyEventTracker.Decision(false, false),
            tracker.handle(24, HardwareKeyPolicy.ACTION_DOWN, 0, true, 25))
    }

    @Test fun initialDownTriggersOnceAndRepeatIsConsumedWithoutRetriggering() {
        val tracker = HardwareKeyEventTracker()
        assertEquals(HardwareKeyEventTracker.Decision(true, true),
            tracker.handle(24, HardwareKeyPolicy.ACTION_DOWN, 0, true, 24))
        assertEquals(HardwareKeyEventTracker.Decision(true, false),
            tracker.handle(24, HardwareKeyPolicy.ACTION_DOWN, 1, true, 24))
        assertEquals(HardwareKeyEventTracker.Decision(true, false),
            tracker.handle(24, HardwareKeyPolicy.ACTION_UP, 0, true, 24))
    }

    @Test fun keyUpIsConsumedOnlyForPreviouslyConsumedDown() {
        val tracker = HardwareKeyEventTracker()
        assertEquals(HardwareKeyEventTracker.Decision(false, false),
            tracker.handle(25, HardwareKeyPolicy.ACTION_UP, 0, true, 25))
        tracker.handle(25, HardwareKeyPolicy.ACTION_DOWN, 0, true, 25)
        assertEquals(HardwareKeyEventTracker.Decision(true, false),
            tracker.handle(25, HardwareKeyPolicy.ACTION_UP, 0, true, 25))
        assertEquals(HardwareKeyEventTracker.Decision(false, false),
            tracker.handle(25, HardwareKeyPolicy.ACTION_UP, 0, true, 25))
    }

    @Test fun resetRestoresPassThrough() {
        val tracker = HardwareKeyEventTracker()
        tracker.handle(24, HardwareKeyPolicy.ACTION_DOWN, 0, true, 24)
        tracker.reset()
        assertEquals(HardwareKeyEventTracker.Decision(false, false),
            tracker.handle(24, HardwareKeyPolicy.ACTION_UP, 0, true, 24))
    }
}
