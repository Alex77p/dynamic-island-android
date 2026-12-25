package com.ajit.dynamicisland.ui

import android.content.Context
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.view.Gravity
import android.view.MotionEvent
import android.util.Log
import android.view.View
import android.view.WindowManager
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import androidx.dynamicanimation.animation.DynamicAnimation
import androidx.dynamicanimation.animation.SpringAnimation
import androidx.dynamicanimation.animation.SpringForce
import com.ajit.dynamicisland.sdk.EdgeBarContract
import com.ajit.dynamicisland.sdk.EdgeBarEntry
import com.ajit.dynamicisland.sdk.EdgeBarTile
import com.ajit.dynamicisland.sdk.EdgeBarTileContract
import android.widget.Toast
import kotlin.math.roundToInt

/**
 * Host-owned Edge Bar surface. Modules contribute only bounded package entries; the trusted
 * AccessibilityService owns the accessibility-overlay window and its lifecycle.
 */
class EdgeBarRenderer(context: Context, private val onAutomationTile: (String) -> Boolean = { false }) {
    // Keep the service context for WindowManager: an application context does not carry the
    // AccessibilityService window token needed for TYPE_ACCESSIBILITY_OVERLAY.
    private val serviceContext = context
    private val app = context.applicationContext
    private val wm = serviceContext.getSystemService(WindowManager::class.java)
    private fun dp(value: Float) = (value * app.resources.displayMetrics.density).roundToInt()
    private fun dp(value: Int) = dp(value.toFloat())

    private val root = FrameLayout(app).apply {
        clipChildren = false
        clipToPadding = false
        visibility = View.GONE
        setOnTouchListener { _, event ->
            if (event.actionMasked == MotionEvent.ACTION_OUTSIDE) {
                hide()
                true
            } else false
        }
    }
    private val panel = LinearLayout(app).apply {
        orientation = LinearLayout.VERTICAL
        gravity = Gravity.CENTER_VERTICAL
        setPadding(dp(16), dp(18), dp(16), dp(18))
        background = GradientDrawable(
            GradientDrawable.Orientation.TL_BR,
            intArrayOf(0xF0262A33.toInt(), 0xE6191D25.toInt())
        ).apply {
            cornerRadius = dp(30).toFloat()
            setStroke(dp(1), 0x38FFFFFF)
        }
        elevation = dp(18).toFloat()
        clipToOutline = true
    }
    private val rows = LinearLayout(app).apply {
        orientation = LinearLayout.VERTICAL
    }
    private val scroll = ScrollView(app).apply {
        isFillViewport = false
        clipToPadding = false
        overScrollMode = View.OVER_SCROLL_IF_CONTENT_SCROLLS
        addView(rows, FrameLayout.LayoutParams(
            FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.WRAP_CONTENT
        ))
    }

    private val params = WindowManager.LayoutParams(
        1, 1,
        WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
        WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
            WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE or
            WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
            WindowManager.LayoutParams.FLAG_HARDWARE_ACCELERATED,
        android.graphics.PixelFormat.TRANSLUCENT
    ).apply {
        gravity = Gravity.END or Gravity.CENTER_VERTICAL
        title = "DynamicIslandEdgeBar"
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_NEVER
        }
    }

    private var attached = false
    private var shown = false
    private var panelWidth = dp(288)
    private var motion: SpringAnimation? = null
    private var entries: List<EdgeBarEntry> = emptyList()
    private var customTiles: List<EdgeBarTile> = emptyList()

    init {
        panel.addView(TextView(app).apply {
            text = "APPS"
            textSize = 11f
            letterSpacing = 0.14f
            setTextColor(0xFF9BA5B5.toInt())
            typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
        }, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(22)))
        panel.addView(LinearLayout(app).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            addView(TextView(app).apply {
                text = "Quick access"
                textSize = 21f
                setTextColor(Color.WHITE)
                typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
            }, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.MATCH_PARENT, 1f))
            addView(TextView(app).apply {
                text = "×"
                textSize = 26f
                gravity = Gravity.CENTER
                setTextColor(Color.WHITE)
                contentDescription = "Close Edge Bar"
                isClickable = true
                isFocusable = true
                setOnClickListener { hide() }
            }, LinearLayout.LayoutParams(dp(48), LinearLayout.LayoutParams.MATCH_PARENT))
        }, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(48)))
        panel.addView(View(app).apply {
            setBackgroundColor(0x28FFFFFF)
        }, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(1)).apply {
            topMargin = dp(7); bottomMargin = dp(10)
        })
        panel.addView(scroll, LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT
        ))
        root.addView(panel, FrameLayout.LayoutParams(
            panelWidth, FrameLayout.LayoutParams.WRAP_CONTENT, Gravity.END or Gravity.CENTER_VERTICAL
        ))
        rebuildRows()
    }

    fun attach(): Boolean {
        if (attached) return true
        val metrics = wm.maximumWindowMetrics
        val screenWidth = metrics.bounds.width()
        val screenHeight = metrics.bounds.height()
        val horizontalMargin = dp(8)
        // Never let the panel exceed the available display width, including on compact devices.
        panelWidth = (screenWidth - horizontalMargin * 2).coerceAtLeast(dp(1))
            .coerceAtMost(minOf(dp(304), (screenWidth * 0.84f).roundToInt()))
        val maxPanelHeight = (screenHeight * 0.76f).roundToInt().coerceAtLeast(dp(1))
        // Keep the scroll viewport valid on unusually short displays and compact
        // window bounds. The fixed header may consume most of the available height,
        // but the layout must never receive a negative dimension.
        val scrollViewportHeight = (maxPanelHeight - dp(124)).coerceAtLeast(dp(1))
        scroll.layoutParams = (scroll.layoutParams as LinearLayout.LayoutParams).apply {
            height = scrollViewportHeight
        }
        (panel.layoutParams as FrameLayout.LayoutParams).width = panelWidth
        panel.requestLayout()
        params.width = (panelWidth + horizontalMargin * 2).coerceAtMost(screenWidth)
        // The window matches the panel's actual height rather than spanning the whole display.
        // This keeps taps above/below the panel outside the overlay's touch region.
        params.height = maxPanelHeight
        try {
            // Use the AccessibilityService-backed WindowManager, not applicationContext's.
            wm.addView(root, params)
            attached = true
            root.translationX = panelWidth + dp(24).toFloat()
            return true
        } catch (error: Exception) {
            attached = false
            Log.w(TAG, "Unable to attach Edge Bar accessibility overlay", error)
            return false
        }
    }

    fun submit(value: List<EdgeBarEntry>) {
        val bounded = value.take(EdgeBarContract.MAX_ENTRIES)
        if (entries == bounded) return
        entries = bounded
        rebuildRows()
        if (entries.isEmpty() && customTiles.isEmpty()) hide()
    }
    fun submitTiles(value: List<EdgeBarTile>) {
        if (customTiles == value) return
        customTiles = value
        rebuildRows()
        if (entries.isEmpty() && customTiles.isEmpty()) hide()
    }


    /** Toggle visibility in response to the host-owned handle. */
    fun toggle() { if (shown) hide() else show() }

    /** Called by the gesture controller in milestone 4.3. */
    fun show() {
        if (!attached || shown || (entries.isEmpty() && customTiles.isEmpty())) return
        shown = true
        root.animate().cancel()
        root.visibility = View.VISIBLE
        setTouchEnabled(true)
        root.alpha = 0f
        root.scaleX = 0.985f
        root.scaleY = 0.985f
        root.translationX = panelWidth + dp(24).toFloat()
        motion?.cancel()
        if (reducedMotion()) {
            root.translationX = 0f
            root.animate().alpha(1f).scaleX(1f).scaleY(1f).setDuration(100L).start()
        } else {
            motion = SpringAnimation(root, DynamicAnimation.TRANSLATION_X, 0f).apply {
                spring = SpringForce(0f).apply {
                    stiffness = 520f
                    dampingRatio = 0.88f
                }
                start()
            }
            root.animate().alpha(1f).scaleX(1f).scaleY(1f).setDuration(190L).start()
        }
    }

    /** Called by the gesture controller in milestone 4.3. */
    fun hide() {
        if (!attached || !shown) return
        shown = false
        root.animate().cancel()
        motion?.cancel()
        val target = panelWidth + dp(24).toFloat()
        if (reducedMotion()) {
            root.translationX = target
            root.alpha = 0f
            root.visibility = View.GONE
            setTouchEnabled(false)
        } else {
            motion = SpringAnimation(root, DynamicAnimation.TRANSLATION_X, target).apply {
                spring = SpringForce(target).apply {
                    stiffness = 560f
                    dampingRatio = 0.92f
                }
                addEndListener { _, canceled, _, _ ->
                    if (!canceled && !shown) { root.visibility = View.GONE; setTouchEnabled(false) }
                }
                start()
            }
            root.animate().alpha(0f).scaleX(0.985f).scaleY(0.985f).setDuration(150L).start()
        }
    }

    fun detach() {
        motion?.cancel()
        root.animate().cancel()
        if (attached) runCatching { wm.removeView(root) }
        attached = false
        shown = false
    }

    private fun setTouchEnabled(enabled: Boolean) {
        if (!attached) return
        val notTouchable = WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE
        val notTouchModal = WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL
        val watchOutside = WindowManager.LayoutParams.FLAG_WATCH_OUTSIDE_TOUCH
        params.flags = if (enabled) {
            (params.flags and notTouchable.inv()) or notTouchModal or watchOutside
        } else {
            (params.flags or notTouchable) and notTouchModal.inv() and watchOutside.inv()
        }
        runCatching { wm.updateViewLayout(root, params) }
    }

    /**
     * All non-standard modes use guarded freeform windowing, matching the behavior used by
     * Smart Dock. "Split Screen" is a side-by-side half-display freeform tile (not Android's
     * system split-screen task organizer), which works on OEM builds that expose freeform
     * through the hidden ActivityOptions method.
     */
    private fun launch(entry: EdgeBarEntry) {
        val intent = try { app.packageManager.getLaunchIntentForPackage(entry.packageName) }
            catch (_: Exception) { null }
        if (intent == null) { hide(); return }
        intent.addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)
        val history = app.getSharedPreferences("edge_bar_launch_history", Context.MODE_PRIVATE)
        val requestedMode = entry.launchMode
        val mode = if (requestedMode == EdgeBarContract.MODE_LAST_USED) {
            history.getString(entry.packageName, EdgeBarContract.MODE_STANDARD) ?: EdgeBarContract.MODE_STANDARD
        } else requestedMode
        val launchedMode = try {
            when (mode) {
                EdgeBarContract.MODE_WINDOWED, EdgeBarContract.MODE_WIDE, EdgeBarContract.MODE_SPLIT_SCREEN ->
                    if (launchFreeform(intent, launchBounds(mode))) mode else EdgeBarContract.MODE_STANDARD
                else -> {
                    app.startActivity(intent)
                    EdgeBarContract.MODE_STANDARD
                }
            }
        } catch (error: Exception) {
            Log.w(TAG, "Requested launch mode failed; retrying Standard", error)
            val fallback = app.packageManager.getLaunchIntentForPackage(entry.packageName)
            if (fallback != null) {
                fallback.addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)
                runCatching { app.startActivity(fallback) }
            }
            EdgeBarContract.MODE_STANDARD
        }
        history.edit().putString(entry.packageName, launchedMode).apply()
        hide()
    }

    /**
     * Requests Android's freeform windowing mode with a hidden ActivityOptions method.
     * Reflection may be blocked by Android's hidden-API policy. On rejection, retry Standard
     * once and report false so Last Used records the actual fallback rather than a false success.
     */
    private fun launchFreeform(
        intent: android.content.Intent,
        bounds: android.graphics.Rect
    ): Boolean {
        val options = android.app.ActivityOptions.makeBasic().setLaunchBounds(bounds)
        return try {
            val method = android.app.ActivityOptions::class.java.getMethod(
                "setLaunchWindowingMode", Int::class.javaPrimitiveType
            )
            method.invoke(options, 5) // WINDOWING_MODE_FREEFORM
            app.startActivity(intent, options.toBundle())
            true
        } catch (error: Exception) {
            Log.w(TAG, "Freeform launch request was rejected; retrying Standard", error)
            val fallback = runCatching { app.startActivity(intent) }
            if (fallback.isFailure) throw error
            false
        }
    }

    private fun launchBounds(mode: String): android.graphics.Rect {
        val bounds = wm.maximumWindowMetrics.bounds
        val (widthFraction, heightFraction) = when (mode) {
            EdgeBarContract.MODE_WINDOWED -> 0.76f to 0.72f
            EdgeBarContract.MODE_WIDE -> 0.92f to 0.88f
            EdgeBarContract.MODE_SPLIT_SCREEN -> 0.48f to 0.96f
            else -> 0.76f to 0.72f
        }
        val width = (bounds.width() * widthFraction).toInt().coerceAtMost(bounds.width())
        val height = (bounds.height() * heightFraction).toInt().coerceAtMost(bounds.height())
        val left = if (mode == EdgeBarContract.MODE_SPLIT_SCREEN) bounds.left + dp(8)
            else bounds.left + (bounds.width() - width) / 2
        val top = bounds.top + (bounds.height() - height) / 2
        return android.graphics.Rect(left, top, (left + width).coerceAtMost(bounds.right), top + height)
    }

    private fun reducedMotion(): Boolean =
        !android.animation.ValueAnimator.areAnimatorsEnabled() ||
            runCatching {
                android.provider.Settings.Global.getFloat(
                    app.contentResolver, android.provider.Settings.Global.ANIMATOR_DURATION_SCALE, 1f
                ) == 0f
            }.getOrDefault(false)

    private companion object {
        const val TAG = "EdgeBarRenderer"
    }

    private fun addCustomTileRow(label: String, icon: android.graphics.drawable.Drawable?, glyph: String? = null, action: () -> Unit) {
        val row = LinearLayout(app).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(7), dp(7), dp(8), dp(7))
            background = GradientDrawable().apply { setColor(0x12FFFFFF); cornerRadius = dp(17).toFloat() }
            minimumHeight = dp(62)
            isClickable = true
            isFocusable = true
            setOnClickListener { action() }
        }
        if (icon != null) {
            row.addView(ImageView(app).apply { setImageDrawable(icon); scaleType = ImageView.ScaleType.FIT_CENTER },
                LinearLayout.LayoutParams(dp(42), dp(42)))
        } else {
            row.addView(TextView(app).apply {
                text = glyph ?: "•"; textSize = 22f; gravity = Gravity.CENTER; setTextColor(Color.WHITE)
            }, LinearLayout.LayoutParams(dp(42), dp(42)))
        }
        row.addView(TextView(app).apply {
            text = label; textSize = 15f; setTextColor(Color.WHITE)
            typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
            maxLines = 1; ellipsize = android.text.TextUtils.TruncateAt.END
            setPadding(dp(13), 0, 0, 0)
        }, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))
        rows.addView(row, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(62)).apply {
            topMargin = dp(5); bottomMargin = dp(5)
        })
    }

    private fun openSystemPanel(key: String) {
        val action = when (key) {
            "internet" -> android.provider.Settings.ACTION_WIRELESS_SETTINGS
            "wifi" -> android.provider.Settings.ACTION_WIFI_SETTINGS
            "nfc" -> android.provider.Settings.ACTION_NFC_SETTINGS
            "volume", "sound" -> android.provider.Settings.ACTION_SOUND_SETTINGS
            "battery" -> android.provider.Settings.ACTION_BATTERY_SAVER_SETTINGS
            "display" -> android.provider.Settings.ACTION_DISPLAY_SETTINGS
            else -> null
        } ?: return
        try {
            app.startActivity(android.content.Intent(action).addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK))
            hide()
        } catch (error: Exception) {
            Log.w(TAG, "System settings destination unavailable: $key", error)
            Toast.makeText(app, "This settings page is unavailable on this device.", Toast.LENGTH_SHORT).show()
        }
    }

    private fun rebuildRows() {
        rows.removeAllViews()
        entries.forEach { entry ->
            val launchIntent = try {
                app.packageManager.getLaunchIntentForPackage(entry.packageName)
            } catch (_: Exception) { null }
            if (launchIntent == null) return@forEach
            val label = try {
                app.packageManager.getApplicationLabel(
                    app.packageManager.getApplicationInfo(entry.packageName, 0)
                ).toString()
            } catch (_: Exception) { entry.label }
            val icon = try { app.packageManager.getApplicationIcon(entry.packageName) }
                catch (_: Exception) { null }
            val row = LinearLayout(app).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                setPadding(dp(7), dp(7), dp(8), dp(7))
                background = GradientDrawable().apply {
                    setColor(0x12FFFFFF)
                    cornerRadius = dp(17).toFloat()
                }
                minimumHeight = dp(62)
            }
            val image = ImageView(app).apply {
                setImageDrawable(icon)
                scaleType = ImageView.ScaleType.FIT_CENTER
            }
            row.isClickable = true
            row.isFocusable = true
            row.setOnClickListener { launch(entry) }
            row.addView(image, LinearLayout.LayoutParams(dp(42), dp(42)))
            row.addView(TextView(app).apply {
                text = label.take(48)
                textSize = 15f
                setTextColor(Color.WHITE)
                typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
                maxLines = 1
                ellipsize = android.text.TextUtils.TruncateAt.END
                setPadding(dp(13), 0, 0, 0)
            }, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))
            rows.addView(row, LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, dp(62)
            ).apply {
                topMargin = dp(5); bottomMargin = dp(5)
            })
        }
        if (customTiles.isNotEmpty()) {
            rows.addView(TextView(app).apply {
                text = "CUSTOM TILES"
                textSize = 10f
                letterSpacing = 0.12f
                setTextColor(0xFF9BA5B5.toInt())
                setPadding(dp(5), dp(13), 0, dp(5))
            }, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(30)))
            customTiles.forEach { tile ->
                when (tile.type) {
                    EdgeBarTileContract.TYPE_APP -> {
                        val icon = runCatching { app.packageManager.getApplicationIcon(tile.packageName!!) }.getOrNull()
                        addCustomTileRow(tile.label, icon) {
                            launch(EdgeBarEntry(tile.id, tile.packageName!!, tile.label))
                        }
                    }
                    EdgeBarTileContract.TYPE_SYSTEM -> addCustomTileRow(tile.label, null, "⚙") {
                        openSystemPanel(tile.actionKey.orEmpty())
                    }
                    EdgeBarTileContract.TYPE_AUTOMATION -> addCustomTileRow(tile.label, null, "⚡") {
                        if (!onAutomationTile(tile.actionKey.orEmpty())) {
                            Toast.makeText(app, "Native automation engine will be connected in the automation workstream.", Toast.LENGTH_SHORT).show()
                        } else hide()
                    }
                }
            }
        }
        if (rows.childCount == 0) {
            rows.addView(TextView(app).apply {
                text = "Add apps from your Edge Bar module"
                textSize = 13f
                setTextColor(0xFFB8C0CC.toInt())
                gravity = Gravity.CENTER
                setPadding(0, dp(16), 0, dp(16))
            }, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(64)))
        }
    }
}
