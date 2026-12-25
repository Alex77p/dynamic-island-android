package com.ajit.dynamicisland.ui

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DismissedActivityRestoreTest {
    @Test fun reverseSwipeRestoresDismissedActivities() {
        assertTrue(shouldRestoreDismissedActivity(1, -1, 1))
        assertTrue(shouldRestoreDismissedActivity(3, 1, -1))
    }

    @Test fun sameDirectionSwipeDoesNotRestore() {
        assertFalse(shouldRestoreDismissedActivity(1, -1, -1))
        assertFalse(shouldRestoreDismissedActivity(1, 1, 1))
    }

    @Test fun noDismissedActivityOrUnknownDirectionDoesNotRestore() {
        assertFalse(shouldRestoreDismissedActivity(0, -1, 1))
        assertFalse(shouldRestoreDismissedActivity(1, null, 1))
        assertFalse(shouldRestoreDismissedActivity(1, -1, 0))
    }
}
