package com.ajit.dynamicisland.service

import android.accessibilityservice.AccessibilityService
import android.content.SharedPreferences
import android.content.res.Configuration
import android.view.KeyEvent
import android.view.accessibility.AccessibilityEvent
import android.view.inputmethod.InputMethodManager
import com.ajit.dynamicisland.core.IslandRepository
import com.ajit.dynamicisland.core.HardwareKeyEventTracker
import com.ajit.dynamicisland.core.HardwareKeyPolicy
import com.ajit.dynamicisland.core.IslandTools
import com.ajit.dynamicisland.core.Prefs
import com.ajit.dynamicisland.core.SystemEventMonitor
import com.ajit.dynamicisland.ui.IslandOverlay
import com.ajit.dynamicisland.ui.EdgeBarRenderer
import com.ajit.dynamicisland.ui.EdgeBarGestureController
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch

/**
 * Hosts the island window. An accessibility overlay is the only way for a normal app to draw
 * on top of the status bar / lock screen and to know which app is in the foreground.
 * We listen to window-state changes and, only when explicitly configured, one selected volume key.
 * No screen content is read.
 */
class IslandAccessibilityService : AccessibilityService() {

    private lateinit var prefs: Prefs
    private var overlay: IslandOverlay? = null
    private var edgeBarRenderer: EdgeBarRenderer? = null
    private var edgeBarGestureController: EdgeBarGestureController? = null
    private var monitor: SystemEventMonitor? = null
    private var scope: CoroutineScope? = null
    private val ignoredPackages = mutableSetOf("com.android.systemui")
    private val keyEventTracker = HardwareKeyEventTracker()

    private fun updateKeyFiltering() {
        if (!::prefs.isInitialized) return
        val key = prefs.sp.getInt(Prefs.HARDWARE_KEYS_CODE, KeyEvent.KEYCODE_UNKNOWN)
        val enabled = prefs.sp.getBoolean(Prefs.HARDWARE_KEYS_ENABLED, false) && HardwareKeyPolicy.isSupportedKey(key)
        val info = serviceInfo ?: return
        val flag = android.accessibilityservice.AccessibilityServiceInfo.FLAG_REQUEST_FILTER_KEY_EVENTS
        val flags = if (enabled) info.flags or flag else info.flags and flag.inv()
        if (flags != info.flags) { info.flags = flags; serviceInfo = info }
        if (!enabled) keyEventTracker.reset()
    }

    override fun onKeyEvent(event: KeyEvent): Boolean {
        if (!::prefs.isInitialized) return false
        val key = prefs.sp.getInt(Prefs.HARDWARE_KEYS_CODE, KeyEvent.KEYCODE_UNKNOWN)
        val enabled = prefs.sp.getBoolean(Prefs.HARDWARE_KEYS_ENABLED, false)
        val decision = keyEventTracker.handle(event.keyCode, event.action, event.repeatCount, enabled, key)
        if (!decision.consume) return false

        if (decision.triggerAction) {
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
            EDGE_BAR_GESTURES_ENABLED -> edgeBarGestureController?.setEnabled(prefs.sp.getBoolean(EDGE_BAR_GESTURES_ENABLED, false) || com.ajit.dynamicisland.core.modules.ModuleRegistry.edgeBarEnabled.value)
            Prefs.NOTE -> {}
            else -> overlay?.onSettingsChanged()
        }
    }

    /** The master switch: remove the island window when off, put it back when on. The service keeps running so this is instant. */
    private fun ensureEdgeBar() {
        if (edgeBarRenderer == null) {
            edgeBarRenderer = EdgeBarRenderer(this).also { it.attach() }
        }
        val entries = com.ajit.dynamicisland.core.modules.ModuleRegistry.edgeBarEntries.value
        edgeBarRenderer?.submit(entries)
        if (edgeBarGestureController == null) {
            edgeBarGestureController = EdgeBarGestureController(
                this,
                onToggle = { edgeBarRenderer?.toggle() },
                onDismiss = { edgeBarRenderer?.hide() }
            )
        }
        edgeBarGestureController?.setAvailable(entries.isNotEmpty())
        edgeBarGestureController?.setEnabled(prefs.sp.getBoolean(EDGE_BAR_GESTURES_ENABLED, false) || com.ajit.dynamicisland.core.modules.ModuleRegistry.edgeBarEnabled.value)
    }

    private fun applyOnOff() {
        if (prefs.islandOn) {
            if (overlay == null) overlay = IslandOverlay(this, prefs) { performGlobalAction(it) }.also { it.attach() }
            ensureEdgeBar()
        } else {
            overlay?.detach(); overlay = null
            edgeBarGestureController?.detach(); edgeBarGestureController = null
            edgeBarRenderer?.detach(); edgeBarRenderer = null
        }
        IslandToggleTile.refresh(this)
    }

    override fun onServiceConnected() {
        super.onServiceConnected()
        running = true
        instance = this
        prefs = Prefs(this)
        updateKeyFiltering()
        try {
            getSystemService(InputMethodManager::class.java)?.inputMethodList?.forEach { ignoredPackages += it.packageName }
        } catch (_: Exception) {}

        if (prefs.islandOn) {
            overlay = IslandOverlay(this, prefs) { performGlobalAction(it) }.also { it.attach() }
            ensureEdgeBar()
        }
        IslandToggleTile.refresh(this)
        monitor = SystemEventMonitor(this, prefs).also { it.start() }
        IslandTools.restore(this)
        com.ajit.dynamicisland.core.modules.ModuleRegistry.start(this)

        scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate).also { s ->
            s.launch { IslandRepository.activities.collect { overlay?.refresh() } }
            s.launch { IslandRepository.peeks.collect { overlay?.onPeek(it) } }
            s.launch { com.ajit.dynamicisland.core.inbox.InboxStore.version.collect { overlay?.onInboxChanged() } }
            s.launch { com.ajit.dynamicisland.core.modules.ModuleRegistry.tools.collect { overlay?.onSettingsChanged() } }
            s.launch { com.ajit.dynamicisland.core.modules.ModuleRegistry.edgeBarEntries.collect { entries ->
                edgeBarRenderer?.submit(entries)
                edgeBarGestureController?.setAvailable(entries.isNotEmpty())
                edgeBarGestureController?.setEnabled(prefs.sp.getBoolean(EDGE_BAR_GESTURES_ENABLED, false) || com.ajit.dynamicisland.core.modules.ModuleRegistry.edgeBarEnabled.value)
            } }
            s.launch { com.ajit.dynamicisland.core.modules.ModuleRegistry.edgeBarEnabled.collect { enabled ->
                edgeBarGestureController?.setEnabled(enabled || prefs.sp.getBoolean(EDGE_BAR_GESTURES_ENABLED, false))
            } }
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
        if (instance === this) instance = null
        try { prefs.sp.unregisterOnSharedPreferenceChangeListener(prefListener) } catch (_: Exception) {}
        scope?.cancel(); scope = null
        com.ajit.dynamicisland.core.modules.ModuleRegistry.stop()
        monitor?.stop(); monitor = null
        overlay?.detach(); overlay = null
        edgeBarGestureController?.detach(); edgeBarGestureController = null
        edgeBarRenderer?.detach(); edgeBarRenderer = null
    }

    companion object {
        const val ACTION_TOGGLE_ISLAND = "toggle_island"
        const val ACTION_OPEN_APP = "open_app"
        const val EDGE_BAR_GESTURES_ENABLED = "edge_bar_gestures_enabled"

        @Volatile var running = false
            private set

        @Volatile private var instance: IslandAccessibilityService? = null

        /** Debug-build-only preview entry point; no exported broadcast or production UI route. */
        fun showEdgeBarDebugPreview(): Boolean {
            val service = instance ?: return false
            val shown = service.edgeBarRenderer?.showDebugPreview() ?: false
            service.edgeBarGestureController?.setAvailable(shown)
            return shown
        }

        /** Restore the real module contributions after a visual preview. */
        fun restoreEdgeBarEntries(): Boolean {
            val service = instance ?: return false
            val entries = com.ajit.dynamicisland.core.modules.ModuleRegistry.edgeBarEntries.value
            val renderer = service.edgeBarRenderer ?: return false
            renderer.submit(entries)
            service.edgeBarGestureController?.setAvailable(entries.isNotEmpty())
            return true
        }

        /** Debug UI helper; production UI can expose the same explicit opt-in later. */
        fun setEdgeBarGesturesEnabled(context: android.content.Context, enabled: Boolean) {
            context.applicationContext.getSharedPreferences("island", android.content.Context.MODE_PRIVATE)
                .edit().putBoolean(EDGE_BAR_GESTURES_ENABLED, enabled).apply()
        }
    }
}
