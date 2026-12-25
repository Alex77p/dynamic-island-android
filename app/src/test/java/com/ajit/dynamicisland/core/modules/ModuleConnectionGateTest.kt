package com.ajit.dynamicisland.core.modules

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ModuleConnectionGateTest {
    @Test fun replacementRejectsCallbacksFromPreviousConnection() {
        val gate = ModuleConnectionGate()
        val oldConnection = Any()
        val replacement = Any()

        gate.install("sample.module", oldConnection)
        assertTrue(gate.isCurrent("sample.module", oldConnection))

        gate.install("sample.module", replacement)

        assertFalse(gate.isCurrent("sample.module", oldConnection))
        assertTrue(gate.isCurrent("sample.module", replacement))
    }

    @Test fun lateCompletionCannotInvalidateOrPublishForReplacement() {
        val gate = ModuleConnectionGate()
        val oldConnection = Any()
        val replacement = Any()
        gate.install("sample.module", oldConnection)
        gate.install("sample.module", replacement)

        // Models a describe() result posted to the main looper after reconnection.
        val acceptOldDescription = gate.isCurrent("sample.module", oldConnection)
        val acceptNewDescription = gate.isCurrent("sample.module", replacement)

        assertFalse(acceptOldDescription)
        assertTrue(acceptNewDescription)
    }

    @Test fun stopInvalidatesPendingCallbacksAndRestartCanInstallNewOwner() {
        val gate = ModuleConnectionGate()
        val beforeStop = Any()
        val afterRestart = Any()
        gate.install("sample.module", beforeStop)

        assertTrue(gate.invalidate("sample.module", beforeStop))
        assertFalse(gate.isCurrent("sample.module", beforeStop))

        gate.install("sample.module", afterRestart)
        assertFalse(gate.isCurrent("sample.module", beforeStop))
        assertTrue(gate.isCurrent("sample.module", afterRestart))
    }

    @Test fun staleDisconnectCannotInvalidateNewerConnection() {
        val gate = ModuleConnectionGate()
        val oldConnection = Any()
        val replacement = Any()
        gate.install("sample.module", oldConnection)
        gate.install("sample.module", replacement)

        assertFalse(gate.invalidate("sample.module", oldConnection))
        assertTrue(gate.isCurrent("sample.module", replacement))
    }

    @Test fun clearingRegistryInvalidatesEveryOutstandingConnection() {
        val gate = ModuleConnectionGate()
        val first = Any()
        val second = Any()
        gate.install("first.module", first)
        gate.install("second.module", second)

        gate.clear()

        assertFalse(gate.isCurrent("first.module", first))
        assertFalse(gate.isCurrent("second.module", second))
    }
}