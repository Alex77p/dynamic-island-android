package com.ajit.dynamicisland.debug

import android.app.Activity
import android.content.Intent
import android.os.Bundle
import android.view.Gravity
import android.view.WindowInsets
import android.view.ViewGroup
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView
import com.ajit.dynamicisland.service.IslandAccessibilityService

/**
 * Debug-variant-only visual test surface. It displays the host renderer with the host app's
 * own icon/label. Gesture testing is opt-in and changes only this debug app's local preference.
 */
class EdgeBarPreviewActivity : Activity() {
    private lateinit var status: TextView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val content = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            val density = resources.displayMetrics.density
            val horizontal = (24 * density).toInt()
            val baseTop = (24 * density).toInt()
            val bottom = (24 * density).toInt()
            setPadding(horizontal, baseTop, horizontal, bottom)
            setOnApplyWindowInsetsListener { view, insets ->
                val topInset = insets.getInsets(WindowInsets.Type.statusBars()).top
                val bottomInset = insets.getInsets(WindowInsets.Type.navigationBars()).bottom
                view.setPadding(horizontal, baseTop + topInset, horizontal, bottom + bottomInset)
                insets
            }
        }
        content.addView(TextView(this).apply {
            text = "Edge Bar · Renderer Preview"
            textSize = 22f
        }, params())
        content.addView(TextView(this).apply {
            text = "Debug build only. This previews the host-owned panel using this app's icon and label. Enable the separate gesture test to attach an inset handle; tap to toggle, swipe inward to open, and swipe outward to dismiss."
            textSize = 14f
            setPadding(0, 16, 0, 20)
        }, params())
        status = TextView(this).apply { text = serviceStatus(); textSize = 14f }
        content.addView(status, params())
        content.addView(button("Show renderer preview") { _ ->
            val shown = IslandAccessibilityService.showEdgeBarDebugPreview()
            status.text = if (shown) "Preview requested. Check the screen edge." else
                "Renderer unavailable. Enable the Dynamic Island accessibility service and turn the Island on, then retry."
        }, params())
        content.addView(button("Hide / restore module entries") { _ ->
            val restored = IslandAccessibilityService.restoreEdgeBarEntries()
            status.text = if (restored) "Preview cleared; real module entries restored." else
                "Renderer unavailable. Enable the service and turn the Island on first."
        }, params())
        val gestureButton = button(gestureButtonLabel()) { button ->
            val enabled = !gesturesEnabled()
            IslandAccessibilityService.setEdgeBarGesturesEnabled(this, enabled)
            button.text = gestureButtonLabel()
            status.text = if (enabled) {
                "Gesture test enabled. Show the preview, then swipe inward from the inset handle. Swipe outward or tap the handle to dismiss."
            } else {
                "Gesture test disabled. No edge handle is attached."
            }
        }
        content.addView(gestureButton, params())
        content.addView(button("Open accessibility settings") { _ ->
            startActivity(Intent(android.provider.Settings.ACTION_ACCESSIBILITY_SETTINGS))
        }, params())
        setContentView(content)
    }

    private fun gesturesEnabled(): Boolean = getSharedPreferences(
        "island", MODE_PRIVATE
    ).getBoolean(IslandAccessibilityService.EDGE_BAR_GESTURES_ENABLED, false)

    private fun gestureButtonLabel(): String =
        if (gesturesEnabled()) "DISABLE EDGE GESTURE TEST" else "ENABLE EDGE GESTURE TEST"

    private fun serviceStatus(): String = if (IslandAccessibilityService.running) {
        "Accessibility service connected. The Island must also be switched on."
    } else {
        "Accessibility service is not connected. Enable it in Android Accessibility settings."
    }

    private fun button(label: String, action: (Button) -> Unit) = Button(this).apply {
        text = label
        setOnClickListener { action(this) }
    }

    private fun params() = LinearLayout.LayoutParams(
        ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT
    ).apply { bottomMargin = 12 }
}
