package com.ajit.dynamicisland.ui

import android.content.Context
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.drawable.GradientDrawable
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.widget.FrameLayout
import kotlin.math.abs
import kotlin.math.roundToInt

internal enum class EdgeBarGesture { OPEN, DISMISS, TAP, NONE }

/** Pure gesture classification keeps direction and threshold behavior independently testable. */
internal object EdgeBarGestureClassifier {
    fun classify(dx: Float, dy: Float, elapsedMs: Long, density: Float): EdgeBarGesture {
        if (elapsedMs < 0L || elapsedMs > 900L) return EdgeBarGesture.NONE
        val horizontalSwipe = abs(dx) >= 44f * density && abs(dx) > abs(dy) * 1.25f
        return when {
            horizontalSwipe && dx < 0f -> EdgeBarGesture.OPEN
            horizontalSwipe && dx > 0f -> EdgeBarGesture.DISMISS
            abs(dx) < 16f * density && abs(dy) < 16f * density -> EdgeBarGesture.TAP
            else -> EdgeBarGesture.NONE
        }
    }
}

/**
 * Small, explicitly enabled host-owned grabber for the Edge Bar.
 *
 * It is inset from the physical display edge so it does not occupy Android's system-back
 * gesture origin. A short tap toggles the panel; a horizontal swipe toward screen center
 * opens it and a swipe back toward the edge dismisses it. The window is non-focusable,
 * so it never captures the system Back key.
 */
class EdgeBarGestureController(
    context: Context,
    private val onOpen: () -> Unit,
    private val onToggle: () -> Unit,
    private val onDismiss: () -> Unit
) {
    private val serviceContext = context
    private val wm = serviceContext.getSystemService(WindowManager::class.java)
    private val density = serviceContext.resources.displayMetrics.density
    private fun dp(value: Float) = (value * density).roundToInt()
    private fun dp(value: Int) = dp(value.toFloat())

    private var enabled = false
    private var available = false
    private var attached = false
    private var downX = 0f
    private var downY = 0f
    private var downAt = 0L

    private val handle = FrameLayout(serviceContext).apply {
        // The transparent hit region is at least 48 dp wide; only the centered pill is visible.
        elevation = dp(8).toFloat()
        contentDescription = "Edge Bar handle. Tap to toggle or swipe inward to open."
        isClickable = true
        setOnClickListener { onToggle() }
        setOnTouchListener { _, event -> onTouch(event) }
        addView(View(serviceContext).apply {
            background = GradientDrawable().apply {
                shape = GradientDrawable.RECTANGLE
                setColor(0xD9FFFFFF.toInt())
                cornerRadius = dp(3).toFloat()
            }
        }, FrameLayout.LayoutParams(dp(4), dp(28), Gravity.CENTER))
    }

    private val params = WindowManager.LayoutParams(
        dp(48),
        dp(80),
        WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
        WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
            WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
            WindowManager.LayoutParams.FLAG_HARDWARE_ACCELERATED,
        PixelFormat.TRANSLUCENT
    ).apply {
        gravity = Gravity.END or Gravity.CENTER_VERTICAL
        // Keep the touch target at least 32 dp inside the display edge, away from the usual system-back start zone.
        x = dp(32)
        title = "DynamicIslandEdgeBarHandle"
    }

    fun setEnabled(value: Boolean) {
        enabled = value
        refreshAttachment()
    }

    fun setAvailable(value: Boolean) {
        available = value
        refreshAttachment()
    }

    fun detach() {
        if (attached) runCatching { wm.removeView(handle) }
        attached = false
    }

    private fun refreshAttachment() {
        val shouldAttach = enabled && available
        if (shouldAttach && !attached) {
            try {
                wm.addView(handle, params)
                attached = true
            } catch (_: Exception) {
                attached = false
            }
        } else if (!shouldAttach) {
            detach()
        }
    }

    private fun onTouch(event: MotionEvent): Boolean {
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                downX = event.rawX
                downY = event.rawY
                downAt = event.eventTime
                handle.parent?.requestDisallowInterceptTouchEvent(true)
                return true
            }
            MotionEvent.ACTION_UP -> {
                val dx = event.rawX - downX
                val dy = event.rawY - downY
                val gesture = EdgeBarGestureClassifier.classify(
                    dx, dy, event.eventTime - downAt, density
                )
                when (gesture) {
                    EdgeBarGesture.OPEN -> onOpen()
                    EdgeBarGesture.DISMISS -> onDismiss()
                    EdgeBarGesture.TAP -> handle.performClick()
                    EdgeBarGesture.NONE -> Unit
                }
                return true
            }
            MotionEvent.ACTION_CANCEL -> return true
        }
        return true
    }
}
