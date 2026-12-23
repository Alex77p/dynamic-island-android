package com.ajit.dynamicisland.service

import android.accessibilityservice.AccessibilityService
import android.content.SharedPreferences
import android.content.res.Configuration
import android.view.KeyEvent
import android.view.accessibility.AccessibilityEvent
import android.view.inputmethod.InputMethodManager
import com.ajit.dynamicisland.core.IslandRepository
import com.ajit.dynamicisland.core.IslandTools
import com.ajit.dynamicisland.core.Prefs
import com.ajit.dynamicisland.core.SystemEventMonitor
import com.ajit.dynamicisland.ui.IslandOverlay
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch

/**
 * Hosts the island window. An accessibility overlay is the only way for a normal app to draw
 * on top of the status bar / lock screen and to know which app is in the foreground.
 * We only listen to window-state changes; no screen content is read.
 */
class IslandAccessibilityService : AccessibilityService() {

    private lateinit var prefs: Prefs
    private var overlay: IslandOverlay? = null
    private var monitor: SystemEventMonitor? = null
    private var scope: CoroutineScope? = null
    private val ignoredPackages = mutableSetOf("com.android.systemui")
    private var consumedKeyCode: Int? = null

    private fun updateKeyFiltering() {
        if (!::prefs.isInitialized) return
        val key = prefs.sp.getInt(Prefs.HARDWARE_KEYS_CODE, KeyEvent.KEYCODE_UNKNOWN)
        val enabled = prefs.sp.getBoolean(Prefs.HARDWARE_KEYS_ENABLED, false) && key in SUPPORTED_KEYS
        val info = serviceInfo ?: return
        val flag = android.accessibilityservice.AccessibilityServiceInfo.FLAG_REQUEST_FILTER_KEY_EVENTS
        val flags = if (enabled) info.flags or flag else info.flags and flag.inv()
        if (flags != info.flags) { info.flags = flags; serviceInfo = info }
        if (!enabled) consumedKeyCode = null
    }

    override fun onKeyEvent(event: KeyEvent): Boolean {
        if (consumedKeyCode == event.keyCode) {
            if (event.action == KeyEvent.ACTION_UP) consumedKeyCode = null
            return event.action == KeyEvent.ACTION_DOWN || event.action == KeyEvent.ACTION_UP
        }
        if (!prefs.sp.getBoolean(Prefs.HARDWARE_KEYS_ENABLED, false)) return false
        val key = prefs.sp.getInt(Prefs.HARDWARE_KEYS_CODE, KeyEvent.KEYCODE_UNKNOWN)
        if (key !in SUPPORTED_KEYS || event.keyCode != key || event.action != KeyEvent.ACTION_DOWN) return false
        consumedKeyCode = key
        if (event.repeatCount == 0) {
            when (prefs.sp.getString(Prefs.HARDWARE_KEYS_ACTION, ACTION_TOGGLE_ISLAND)) {
                ACTION_TOGGLE_ISLAND -> prefs.set(Prefs.ISLAND_ON, !prefs.islandOn)
                ACTION_OPEN_APP -> packageManager.getLaunchIntentForPackage(packageName)?.let {
                    it.addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)
                    runCatching { startActivity(it) }
                }
            }
        }
        return true
    }

    private val prefListener = SharedPreferences.OnSharedPreferenceChangeListener { _, key ->
        when (key) {
            Prefs.ISLAND_ON -> applyOnOff()
            Prefs.HARDWARE_KEYS_ENABLED, Prefs.HARDWARE_KEYS_CODE -> updateKeyFiltering()
            Prefs.NOTE -> {}
            else -> overlay?.onSettingsChanged()
        }
    }

    /** The master switch: remove the island window when off, put it back when on. The service keeps running so this is instant. */
    private fun applyOnOff() {
        if (prefs.islandOn) {
            if (overlay == null) overlay = IslandOverlay(this, prefs) { performGlobalAction(it) }.also { it.attach() }
        } else {
            overlay?.detach(); overlay = null
        }
        IslandToggleTile.refresh(this)
    }

    override fun onServiceConnected() {
        super.onServiceConnected()
        running = true
        prefs = Prefs(this)
        updateKeyFiltering()
        try {
            getSystemService(InputMethodManager::class.java)?.inputMethodList?.forEach { ignoredPackages += it.packageName }
        } catch (_: Exception) {}

        if (prefs.islandOn) overlay = IslandOverlay(this, prefs) { performGlobalAction(it) }.also { it.attach() }
        IslandToggleTile.refresh(this)
        monitor = SystemEventMonitor(this, prefs).also { it.start() }
        IslandTools.restore(this)
        com.ajit.dynamicisland.core.modules.ModuleRegistry.start(this)

        scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate).also { s ->
            s.launch { IslandRepository.activities.collect { overlay?.refresh() } }
            s.launch { IslandRepository.peeks.collect { overlay?.onPeek(it) } }
            s.launch { com.ajit.dynamicisland.core.inbox.InboxStore.version.collect { overlay?.onInboxChanged() } }
            s.launch { com.ajit.dynamicisland.core.modules.ModuleRegistry.tools.collect { overlay?.onSettingsChanged() } }
            s.launch {
                combine(IslandRepository.cameraInUse, IslandRepository.micInUse, IslandRepository.torchOn) { a, b, c -> Triple(a, b, c) }
                    .collect { overlay?.refresh() }
            }
        }
        prefs.sp.registerOnSharedPreferenceChangeListener(prefListener)
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        if (event?.eventType != AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) return
        val pkg = event.packageName?.toString() ?: return
        if (pkg in ignoredPackages) return
        overlay?.setForeground(pkg)
    }

    override fun onInterrupt() {}

    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        overlay?.onSettingsChanged()
    }

    override fun onDestroy() {
        cleanup()
        super.onDestroy()
    }

    private fun cleanup() {
        running = false
        try { prefs.sp.unregisterOnSharedPreferenceChangeListener(prefListener) } catch (_: Exception) {}
        scope?.cancel(); scope = null
        com.ajit.dynamicisland.core.modules.ModuleRegistry.stop()
        monitor?.stop(); monitor = null
        overlay?.detach(); overlay = null
    }

    companion object {
        const val ACTION_TOGGLE_ISLAND = "toggle_island"
        const val ACTION_OPEN_APP = "open_app"
        private val SUPPORTED_KEYS = setOf(KeyEvent.KEYCODE_VOLUME_UP, KeyEvent.KEYCODE_VOLUME_DOWN)

        @Volatile var running = false
            private set
    }
}
