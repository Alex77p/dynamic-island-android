package com.ajit.dynamicisland.core

/**
 * Small, deterministic policy for hardware-key remapping.
 *
 * Only volume up/down are supported in the first release. The event tracker consumes a key-up
 * only when its matching key-down was consumed, and triggers the configured action only once
 * (on the initial down, never on repeats).
 */
object HardwareKeyPolicy {
    const val KEY_VOLUME_UP = 24
    const val KEY_VOLUME_DOWN = 25
    const val ACTION_DOWN = 0
    const val ACTION_UP = 1

    fun isSupportedKey(keyCode: Int): Boolean =
        keyCode == KEY_VOLUME_UP || keyCode == KEY_VOLUME_DOWN
}

internal class HardwareKeyEventTracker {
    data class Decision(val consume: Boolean, val triggerAction: Boolean)
    private var consumedKeyCode: Int? = null

    fun handle(
        keyCode: Int,
        action: Int,
        repeatCount: Int,
        enabled: Boolean,
        configuredKeyCode: Int,
    ): Decision {
        if (consumedKeyCode == keyCode) {
            if (action == HardwareKeyPolicy.ACTION_UP) consumedKeyCode = null
            return Decision(action == HardwareKeyPolicy.ACTION_DOWN || action == HardwareKeyPolicy.ACTION_UP, false)
        }
        if (action != HardwareKeyPolicy.ACTION_DOWN || !enabled ||
            !HardwareKeyPolicy.isSupportedKey(keyCode) || keyCode != configuredKeyCode
        ) return Decision(false, false)

        consumedKeyCode = keyCode
        return Decision(true, repeatCount == 0)
    }

    fun reset() { consumedKeyCode = null }
}
