package com.ajit.dynamicisland.ui

import android.content.Context
import android.graphics.PixelFormat
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.util.Log
import android.view.Gravity
import android.view.HapticFeedbackConstants
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.widget.FrameLayout
import com.ajit.dynamicisland.sdk.EdgeBarContract as C
import kotlin.math.abs
import kotlin.math.roundToInt

internal enum class EdgeBarGesture { OPEN, DISMISS, TAP, NONE }

internal data class EdgeBarGestureSettings(
    val enabled: Boolean = true,
    val side: String = C.SIDE_RIGHT,
    val swipeDistanceDp: Int = 44,
    val maxDurationMs: Long = 900L,
    val angleRatio: Float = 1.25f,
    val edgeInsetDp: Int = 32,
    val handleSizeDp: Int = 48,
    val tapAction: String = C.ACTION_TOGGLE,
    val inwardAction: String = C.ACTION_OPEN,
    val outwardAction: String = C.ACTION_DISMISS,
    val haptics: Boolean = false
) {
    companion object {
        fun from(bundle: Bundle?): EdgeBarGestureSettings {
            bundle ?: return EdgeBarGestureSettings()
            return EdgeBarGestureSettings(
                enabled = bundle.getBoolean(C.G_ENABLED, true),
                side = bundle.getString(C.G_SIDE, C.SIDE_RIGHT).takeIf { it in setOf(C.SIDE_RIGHT, C.SIDE_LEFT, C.SIDE_BOTH) } ?: C.SIDE_RIGHT,
                swipeDistanceDp = bundle.getInt(C.G_SWIPE_DISTANCE, 44).coerceIn(24, 120),
                maxDurationMs = bundle.getInt(C.G_MAX_DURATION, 900).coerceIn(250, 1500).toLong(),
                angleRatio = bundle.getFloat(C.G_ANGLE_RATIO, 1.25f).coerceIn(1f, 2.5f),
                edgeInsetDp = bundle.getInt(C.G_EDGE_INSET, 32).coerceIn(8, 64),
                handleSizeDp = bundle.getInt(C.G_HANDLE_SIZE, 48).coerceIn(40, 72),
                tapAction = bundle.getString(C.G_TAP_ACTION, C.ACTION_TOGGLE).takeIf { it in setOf(C.ACTION_NONE, C.ACTION_OPEN, C.ACTION_TOGGLE) } ?: C.ACTION_TOGGLE,
                inwardAction = bundle.getString(C.G_INWARD_ACTION, C.ACTION_OPEN).takeIf { it in setOf(C.ACTION_NONE, C.ACTION_OPEN, C.ACTION_TOGGLE) } ?: C.ACTION_OPEN,
                outwardAction = bundle.getString(C.G_OUTWARD_ACTION, C.ACTION_DISMISS).takeIf { it in setOf(C.ACTION_NONE, C.ACTION_DISMISS, C.ACTION_TOGGLE) } ?: C.ACTION_DISMISS,
                haptics = bundle.getBoolean(C.G_HAPTICS, false)
            )
        }
    }
}

/** Pure classifier: thresholds are user-tunable, bounded by the SDK contract. */
internal object EdgeBarGestureClassifier {
    fun classify(dx: Float, dy: Float, elapsedMs: Long, density: Float, settings: EdgeBarGestureSettings, fromRight: Boolean): EdgeBarGesture {
        if (elapsedMs < 0L || elapsedMs > settings.maxDurationMs) return EdgeBarGesture.NONE
        val distance = settings.swipeDistanceDp * density
        val inward = if (fromRight) dx < 0f else dx > 0f
        val horizontal = abs(dx) >= distance && abs(dx) > abs(dy) * settings.angleRatio
        return when {
            horizontal && inward -> EdgeBarGesture.OPEN
            horizontal && !inward -> EdgeBarGesture.DISMISS
            abs(dx) <= 12f * density && abs(dy) <= 12f * density -> EdgeBarGesture.TAP
            else -> EdgeBarGesture.NONE
        }
    }
}

/**
 * Configurable host-owned gesture surface. The module can tune side, inset, hit target,
 * swipe distance, duration, direction tolerance, action mapping and haptic feedback.
 * It never requests a separate overlay permission; the trusted host service owns these windows.
 */
class EdgeBarGestureController(
    context: Context,
    private val onOpen: () -> Unit,
    private val onToggle: () -> Unit,
    private val onDismiss: () -> Unit
) {
    private val serviceContext = context
    private val tag = "EdgeBarGestureController"
    private val wm = serviceContext.getSystemService(WindowManager::class.java)
    private val density = serviceContext.resources.displayMetrics.density
    private fun dp(value: Int) = (value * density).roundToInt()

    private data class TouchState(var downX: Float = 0f, var downY: Float = 0f, var downAt: Long = 0L)
    private data class Handle(val view: FrameLayout, val params: WindowManager.LayoutParams, val fromRight: Boolean, val touch: TouchState = TouchState())
    private val handles = mutableMapOf<Boolean, Handle>()
    private var enabled = false
    private var available = false
    private var settings = EdgeBarGestureSettings()

    fun setEnabled(value: Boolean) {
        enabled = value
        Log.d(tag, "setEnabled=$value")
        refreshAttachment()
    }

    fun setAvailable(value: Boolean) {
        available = value
        Log.d(tag, "setAvailable=$value")
        refreshAttachment()
    }

    fun setConfig(bundle: Bundle?) {
        settings = EdgeBarGestureSettings.from(bundle)
        Log.d(tag, "setConfig enabled=${settings.enabled} side=${settings.side} insetDp=${settings.edgeInsetDp} widthDp=${settings.handleSizeDp}")
        refreshAttachment()
    }

    fun detach() {
        Log.d(tag, "detach handles=${handles.size}")
        handles.values.forEach { runCatching { wm.removeView(it.view) }.onFailure { error -> Log.w(tag, "removeView failed", error) } }
        handles.clear()
    }

    private fun refreshAttachment() {
        val shouldAttach = enabled && available && settings.enabled
        Log.d(tag, "refresh shouldAttach=$shouldAttach hostEnabled=$enabled appsAvailable=$available gestureEnabled=${settings.enabled} side=${settings.side}")
        val wantedSides = when (settings.side) {
            C.SIDE_LEFT -> setOf(false)
            C.SIDE_BOTH -> setOf(false, true)
            else -> setOf(true)
        }
        if (!shouldAttach) {
            detach()
            return
        }
        handles.keys.filter { it !in wantedSides }.toList().forEach { side ->
            handles.remove(side)?.let { runCatching { wm.removeView(it.view) } }
        }
        wantedSides.forEach { fromRight ->
            val existing = handles[fromRight]
            if (existing == null) {
                val handle = createHandle(fromRight)
                try {
                    wm.addView(handle.view, handle.params)
                    handles[fromRight] = handle
                    Log.i(tag, "handle attached side=${if (fromRight) "right" else "left"}")
                } catch (error: Exception) {
                    Log.e(tag, "handle attach failed side=${if (fromRight) "right" else "left"}", error)
                    // Accessibility overlay can be unavailable during service teardown; a later
                    // settings/module update retries attachment without crashing the service.
                }
            } else {
                existing.params.x = dp(settings.edgeInsetDp)
                existing.params.width = dp(settings.handleSizeDp)
                runCatching { wm.updateViewLayout(existing.view, existing.params) }
            }
        }
    }

    private fun createHandle(fromRight: Boolean): Handle {
        val touch = TouchState()
        lateinit var view: FrameLayout
        view = FrameLayout(serviceContext).apply {
            elevation = dp(8).toFloat()
            contentDescription = "Edge Bar handle. Tap to activate or swipe horizontally."
            isClickable = true
            setOnClickListener {
                performAction(settings.tapAction)
                feedback(this)
            }
            setOnTouchListener { _, event -> onTouch(this, touch, fromRight, event) }
            addView(View(serviceContext).apply {
                background = GradientDrawable().apply {
                    shape = GradientDrawable.RECTANGLE
                    setColor(0xD9FFFFFF.toInt())
                    cornerRadius = dp(3).toFloat()
                }
            }, FrameLayout.LayoutParams(dp(4), dp(28), Gravity.CENTER))
        }
        val params = WindowManager.LayoutParams(
            dp(settings.handleSizeDp), dp(80),
            WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                WindowManager.LayoutParams.FLAG_HARDWARE_ACCELERATED,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = (if (fromRight) Gravity.END else Gravity.START) or Gravity.CENTER_VERTICAL
            x = dp(settings.edgeInsetDp)
            title = if (fromRight) "DynamicIslandEdgeBarHandleRight" else "DynamicIslandEdgeBarHandleLeft"
        }
        return Handle(view, params, fromRight, touch)
    }

    private fun onTouch(view: View, touch: TouchState, fromRight: Boolean, event: MotionEvent): Boolean {
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                touch.downX = event.rawX
                touch.downY = event.rawY
                touch.downAt = event.eventTime
                view.parent?.requestDisallowInterceptTouchEvent(true)
                return true
            }
            MotionEvent.ACTION_UP -> {
                val gesture = EdgeBarGestureClassifier.classify(
                    event.rawX - touch.downX,
                    event.rawY - touch.downY,
                    event.eventTime - touch.downAt,
                    density,
                    settings,
                    fromRight
                )
                when (gesture) {
                    EdgeBarGesture.OPEN -> { performAction(settings.inwardAction); feedback(view) }
                    EdgeBarGesture.DISMISS -> { performAction(settings.outwardAction); feedback(view) }
                    EdgeBarGesture.TAP -> view.performClick()
                    EdgeBarGesture.NONE -> Unit
                }
                return true
            }
            MotionEvent.ACTION_CANCEL -> return true
        }
        return true
    }

    private fun performAction(action: String) {
        when (action) {
            C.ACTION_OPEN -> onOpen()
            C.ACTION_TOGGLE -> onToggle()
            C.ACTION_DISMISS -> onDismiss()
        }
    }

    private fun feedback(view: View) {
        if (settings.haptics) view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
    }
}
