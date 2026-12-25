package com.ajit.dynamicisland.ui

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.content.Context
import android.graphics.PixelFormat
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.view.Gravity
import android.view.HapticFeedbackConstants
import android.view.MotionEvent
import android.view.VelocityTracker
import android.view.View
import android.view.ViewConfiguration
import android.view.WindowManager
import android.widget.FrameLayout
import com.ajit.dynamicisland.sdk.EdgeBarContract as C
import kotlin.math.abs
import kotlin.math.roundToInt

internal enum class EdgeBarGesture { OPEN, DISMISS, TAP, NONE }

/**
 * Horizontal offset is the actual gap from the selected display edge.
 * WindowManager's START/END gravity already anchors the handle to that edge,
 * so adding the gesture edge-inset here incorrectly prevents it from reaching
 * the screen border even when the position slider is at zero.
 */
internal fun edgeBarHandleOffsetDp(displayWidthDp: Float, handleWidthDp: Int, requestedOffsetDp: Int): Int {
    val maxOffset = (displayWidthDp - handleWidthDp).toInt().coerceAtLeast(0)
    return requestedOffsetDp.coerceIn(0, maxOffset)
}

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
    val haptics: Boolean = false,
    val handleHeightDp: Int = 180,
    val handleWidthDp: Int = 48,
    val pillWidth: Int = 4,
    val pillColor: String = "#FFFFFFFF",
    val pillOpacity: Int = 100,
    val pillStyle: String = "rounded",
    val showPill: Boolean = true,
    val yFraction: Float = 0.5f,
    val horizontalOffsetDp: Int = 0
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
                haptics = bundle.getBoolean(C.G_HAPTICS, false),
                handleHeightDp = bundle.getInt(C.G_HANDLE_HEIGHT_DP, 180).coerceIn(48, 520),
                handleWidthDp = bundle.getInt(C.G_HANDLE_WIDTH_DP, 48).coerceIn(40, 72),
                pillWidth = bundle.getInt(C.G_PILL_WIDTH, 4).coerceIn(1, 10),
                pillColor = bundle.getString(C.G_PILL_COLOR, "#FFFFFFFF"),
                pillOpacity = bundle.getInt(C.G_OPACITY, 100).coerceIn(0, 100),
                pillStyle = bundle.getString(C.G_PILL_STYLE, "rounded"),
                showPill = bundle.getBoolean(C.G_SHOW_PILL, true),
                yFraction = bundle.getFloat(C.G_Y_FRACTION, 0.5f).coerceIn(0.05f, 0.95f),
                horizontalOffsetDp = bundle.getInt(C.G_X_OFFSET_DP, 0).coerceIn(0, 96)
            )
        }
    }
}

/** Pure classifier using native touch-slop and fling thresholds supplied by the View. */
internal object EdgeBarGestureClassifier {
    fun classify(
        dx: Float,
        dy: Float,
        velocityX: Float,
        elapsedMs: Long,
        density: Float,
        touchSlopPx: Float,
        minimumFlingVelocityPxPerSecond: Float,
        settings: EdgeBarGestureSettings,
        fromRight: Boolean
    ): EdgeBarGesture {
        if (elapsedMs < 0L || elapsedMs > settings.maxDurationMs) return EdgeBarGesture.NONE
        val distance = settings.swipeDistanceDp * density
        val inward = if (fromRight) dx < 0f else dx > 0f
        val horizontalDirection = abs(dx) > abs(dy) * settings.angleRatio
        val movedBeyondTapSlop = abs(dx) >= touchSlopPx * 2f
        val distanceSwipe = abs(dx) >= distance
        val velocityMatchesDirection = velocityX == 0f || (velocityX < 0f) == (dx < 0f)
        val fastFlick = velocityMatchesDirection &&
            abs(velocityX) >= minimumFlingVelocityPxPerSecond && movedBeyondTapSlop
        val horizontal = horizontalDirection && (distanceSwipe || fastFlick)
        return when {
            horizontal && inward -> EdgeBarGesture.OPEN
            horizontal && !inward -> EdgeBarGesture.DISMISS
            abs(dx) <= touchSlopPx && abs(dy) <= touchSlopPx -> EdgeBarGesture.TAP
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
    private val wm = serviceContext.getSystemService(WindowManager::class.java)
    private val density = serviceContext.resources.displayMetrics.density
    private fun dp(value: Int) = (value * density).roundToInt()

    private data class TouchState(
        var downX: Float = 0f,
        var downY: Float = 0f,
        var downAt: Long = 0L,
        var velocityTracker: VelocityTracker? = null,
        var cancelled: Boolean = false
    )
    private data class Handle(val view: FrameLayout, val glyph: EdgeBarHandleGlyphView, val params: WindowManager.LayoutParams, val fromRight: Boolean, val touch: TouchState = TouchState())
    private val handles = mutableMapOf<Boolean, Handle>()
    private var enabled = false
    private var available = false
    private var settings = EdgeBarGestureSettings()

    fun setEnabled(value: Boolean) {
        enabled = value
        refreshAttachment()
    }

    fun setAvailable(value: Boolean) {
        available = value
        refreshAttachment()
    }

    fun setConfig(bundle: Bundle?) {
        settings = EdgeBarGestureSettings.from(bundle)
        refreshAttachment()
    }

    fun detach() {
        handles.keys.toList().forEach(::removeHandle)
    }

    private fun removeHandle(side: Boolean) {
        val handle = handles.remove(side) ?: return
        handle.touch.velocityTracker?.recycle()
        handle.touch.velocityTracker = null
        handle.view.animate().cancel()
        runCatching { wm.removeView(handle.view) }
    }

    private fun horizontalOffsetDp(): Int {
        val density = serviceContext.resources.displayMetrics.density.coerceAtLeast(0.1f)
        val displayWidthDp = serviceContext.resources.displayMetrics.widthPixels / density
        val handleWidthDp = maxOf(settings.handleSizeDp, settings.handleWidthDp)
        return edgeBarHandleOffsetDp(displayWidthDp, handleWidthDp, settings.horizontalOffsetDp)
    }

    private fun refreshAttachment() {
        val shouldAttach = enabled && available && settings.enabled
        val wantedSides = when (settings.side) {
            C.SIDE_LEFT -> setOf(false)
            C.SIDE_BOTH -> setOf(false, true)
            else -> setOf(true)
        }
        if (!shouldAttach) {
            detach()
            return
        }
        handles.keys.filter { it !in wantedSides }.toList().forEach(::removeHandle)
        wantedSides.forEach { fromRight ->
            val existing = handles[fromRight]
            if (existing == null) {
                val handle = createHandle(fromRight)
                try {
                    wm.addView(handle.view, handle.params)
                    handles[fromRight] = handle
                } catch (_: Exception) {
                    // Accessibility overlay can be unavailable during service teardown; a later
                    // settings/module update retries attachment without crashing the service.
                }
            } else {
                existing.params.x = dp(horizontalOffsetDp())
                existing.params.width = dp(maxOf(settings.handleSizeDp, settings.handleWidthDp))
                existing.params.height = dp(settings.handleHeightDp)
                existing.params.y = ((settings.yFraction - 0.5f) * serviceContext.resources.displayMetrics.heightPixels).roundToInt()
                existing.glyph.update(settings, existing.fromRight)
                runCatching { wm.updateViewLayout(existing.view, existing.params) }
            }
        }
    }

    private fun createHandle(fromRight: Boolean): Handle {
        val touch = TouchState()
        val glyph = EdgeBarHandleGlyphView(serviceContext).apply { update(settings, fromRight) }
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
            addView(glyph, FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT
            ))
        }
        val params = WindowManager.LayoutParams(
            dp(maxOf(settings.handleSizeDp, settings.handleWidthDp)), dp(settings.handleHeightDp),
            WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                WindowManager.LayoutParams.FLAG_HARDWARE_ACCELERATED,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = (if (fromRight) Gravity.END else Gravity.START) or Gravity.CENTER_VERTICAL
            x = dp(horizontalOffsetDp())
            y = ((settings.yFraction - 0.5f) * serviceContext.resources.displayMetrics.heightPixels).roundToInt()
            title = if (fromRight) "DynamicIslandEdgeBarHandleRight" else "DynamicIslandEdgeBarHandleLeft"
        }
        return Handle(view, glyph, params, fromRight, touch)
    }

    private fun onTouch(view: View, touch: TouchState, fromRight: Boolean, event: MotionEvent): Boolean {
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                touch.velocityTracker?.recycle()
                touch.velocityTracker = VelocityTracker.obtain().also { it.addMovement(event) }
                touch.downX = event.rawX
                touch.downY = event.rawY
                touch.downAt = event.eventTime
                touch.cancelled = false
                view.animate().cancel()
                view.animate().scaleX(0.94f).scaleY(0.98f).setDuration(85L).start()
                view.parent?.requestDisallowInterceptTouchEvent(true)
                return true
            }
            MotionEvent.ACTION_MOVE -> {
                touch.velocityTracker?.addMovement(event)
                return true
            }
            MotionEvent.ACTION_POINTER_DOWN, MotionEvent.ACTION_POINTER_UP -> {
                // A second pointer makes this edge gesture ambiguous; do not dispatch an action.
                touch.cancelled = true
                return true
            }
            MotionEvent.ACTION_UP -> {
                val tracker = touch.velocityTracker
                tracker?.addMovement(event)
                tracker?.computeCurrentVelocity(1000)
                val velocityX = tracker?.xVelocity ?: 0f
                val touchSlop = ViewConfiguration.get(serviceContext).scaledTouchSlop.toFloat()
                val minFlingVelocity = ViewConfiguration.get(serviceContext).scaledMinimumFlingVelocity.toFloat()
                val gesture = if (touch.cancelled) {
                    EdgeBarGesture.NONE
                } else {
                    EdgeBarGestureClassifier.classify(
                        dx = event.rawX - touch.downX,
                        dy = event.rawY - touch.downY,
                        velocityX = velocityX,
                        elapsedMs = event.eventTime - touch.downAt,
                        density = density,
                        touchSlopPx = touchSlop,
                        minimumFlingVelocityPxPerSecond = minFlingVelocity,
                        settings = settings,
                        fromRight = fromRight
                    )
                }
                tracker?.recycle()
                touch.velocityTracker = null
                touch.cancelled = false
                view.animate().cancel()
                view.animate().scaleX(1f).scaleY(1f).setDuration(125L).start()
                when (gesture) {
                    EdgeBarGesture.OPEN -> { performAction(settings.inwardAction); feedback(view) }
                    EdgeBarGesture.DISMISS -> { performAction(settings.outwardAction); feedback(view) }
                    EdgeBarGesture.TAP -> view.performClick()
                    EdgeBarGesture.NONE -> Unit
                }
                return true
            }
            MotionEvent.ACTION_CANCEL -> {
                touch.velocityTracker?.recycle()
                touch.velocityTracker = null
                touch.cancelled = false
                view.animate().cancel()
                view.animate().scaleX(1f).scaleY(1f).setDuration(125L).start()
                return true
            }
        }
        touch.velocityTracker?.addMovement(event)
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


/** Host-owned glyph renderer; appearance values are sanitized by EdgeBarContract before use. */
private class EdgeBarHandleGlyphView(context: Context) : View(context) {
    private val density = resources.displayMetrics.density
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val rect = RectF()
    private var style = "rounded"
    private var color = Color.WHITE
    private var opacity = 100
    private var thicknessDp = 4
    private var visible = true
    private var fromRight = true

    fun update(settings: EdgeBarGestureSettings, right: Boolean) {
        style = settings.pillStyle
        color = runCatching { Color.parseColor(settings.pillColor) }.getOrDefault(Color.WHITE)
        opacity = settings.pillOpacity
        thicknessDp = (1.5f + settings.pillWidth.coerceIn(1, 10) * 0.8f).toInt().coerceAtLeast(2)
        visible = settings.showPill
        fromRight = right
        invalidate()
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        if (!visible || opacity <= 0) return
        val widthPx = (thicknessDp * density).coerceAtLeast(2f * density)
        val x = if (fromRight) width - widthPx else 0f
        val inset = if (style == "minimal" || style == "capsule") 2f * density else 0f
        rect.set(x + if (fromRight) 0f else inset, inset, x + widthPx - if (fromRight) inset else 0f, height - inset)
        val alpha = (Color.alpha(color) * opacity / 100f).toInt().coerceIn(0, 255)
        val effective = Color.argb(alpha, Color.red(color), Color.green(color), Color.blue(color))
        val radius = if (style == "minimal" || style == "capsule") widthPx / 2f else (widthPx * 0.8f).coerceAtLeast(2f * density)

        if (style == "glow") {
            for (step in 3 downTo 1) {
                paint.style = Paint.Style.FILL
                paint.color = Color.argb((alpha * (0.10f * (4 - step))).toInt(), Color.red(color), Color.green(color), Color.blue(color))
                val spread = step * 2f * density
                val glow = RectF(rect.left - if (fromRight) spread else 0f, rect.top - spread, rect.right + if (fromRight) 0f else spread, rect.bottom + spread)
                canvas.drawRoundRect(glow, radius + spread, radius + spread, paint)
            }
        }
        paint.style = if (style == "arc") Paint.Style.STROKE else Paint.Style.FILL
        paint.strokeWidth = (widthPx * 0.85f).coerceAtLeast(2f * density)
        paint.strokeCap = Paint.Cap.ROUND
        paint.color = effective
        if (style == "arc") {
            val arc = RectF(if (fromRight) width - widthPx * 2f else -widthPx, rect.top, if (fromRight) width + widthPx else widthPx * 2f, rect.bottom)
            canvas.drawArc(arc, if (fromRight) 90f else 270f, 180f, false, paint)
        } else {
            canvas.drawRoundRect(rect, radius, radius, paint)
        }
    }
}
