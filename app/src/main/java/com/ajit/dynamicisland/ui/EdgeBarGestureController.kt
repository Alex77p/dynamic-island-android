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
        background = GradientDrawable().apply {
            shape = GradientDrawable.RECTANGLE
            setColor(0xB82A303A.toInt())
            cornerRadius = dp(8).toFloat()
            setStroke(dp(1), 0x40FFFFFF)
        }
        elevation = dp(8).toFloat()
        contentDescription = "Edge Bar handle. Tap to toggle or swipe inward to open."
        isClickable = true
        setOnTouchListener { _, event -> onTouch(event) }
        addView(View(serviceContext).apply {
            background = GradientDrawable().apply {
                shape = GradientDrawable.RECTANGLE
                setColor(Color.WHITE)
                cornerRadius = dp(2).toFloat()
            }
        }, FrameLayout.LayoutParams(dp(3), dp(26), Gravity.CENTER))
    }

    private val params = WindowManager.LayoutParams(
        dp(18),
        dp(76),
        WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
        WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
            WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
            WindowManager.LayoutParams.FLAG_HARDWARE_ACCELERATED,
        PixelFormat.TRANSLUCENT
    ).apply {
        gravity = Gravity.END or Gravity.CENTER_VERTICAL
        // Keep the touch target safely inside the display, away from the system-back edge.
        x = dp(12)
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
                val elapsed = event.eventTime - downAt
                val horizontalSwipe = abs(dx) >= dp(44) && abs(dx) > abs(dy) * 1.25f && elapsed <= 900L
                when {
                    horizontalSwipe && dx < 0f -> onToggle()
                    horizontalSwipe && dx > 0f -> onDismiss()
                    abs(dx) < dp(16) && abs(dy) < dp(16) && elapsed <= 900L -> onToggle()
                }
                handle.performClick()
                return true
            }
            MotionEvent.ACTION_CANCEL -> return true
        }
        return true
    }
}
