package com.ajit.dynamicisland.module.battery

import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.Gravity
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import java.util.Locale

/** Read-only detail screen for the Droidtools battery telemetry implementation. */
class MainActivity : AppCompatActivity() {
    private lateinit var content: LinearLayout
    private val handler = Handler(Looper.getMainLooper())
    private val refresh = object : Runnable {
        override fun run() {
            if (isFinishing) return
            render()
            handler.postDelayed(this, 2_000L)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val scroll = ScrollView(this)
        content = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(20), dp(24), dp(20), dp(32))
        }
        scroll.addView(content)
        setContentView(scroll)
        refresh.run()
    }

    override fun onDestroy() {
        handler.removeCallbacks(refresh)
        super.onDestroy()
    }

    private fun render() {
        val info = runCatching { BatteryUtils.getDetailedBatteryInfo(this) }.getOrNull()
        content.removeAllViews()
        content.addView(label("BATTERY", 12f, 0xFF8B95A5.toInt(), true))
        content.addView(label("Battery and charging", 26f, 0xFFF4F6FA.toInt(), true))
        if (info == null) {
            content.addView(label("Battery information is currently unavailable.", 15f, 0xFFB8C0CC.toInt(), false))
            return
        }
        val tempF = info.temperatureC * 9.0 / 5.0 + 32.0
        val voltage = info.voltageVolts?.let { String.format(Locale.US, "%.2f V", it) } ?: "Unavailable"
        val current = info.currentMa?.let { "$it mA" } ?: "Unavailable"
        val power = info.wattage?.let { String.format(Locale.US, "%.1f W", it) } ?: "Unavailable"
        val capacity = when {
            info.chargeCounterMah != null && info.designCapacityMah != null -> "${info.chargeCounterMah} / ${info.designCapacityMah} mAh"
            info.designCapacityMah != null -> "${info.designCapacityMah} mAh design capacity"
            info.chargeCounterMah != null -> "${info.chargeCounterMah} mAh charge counter"
            else -> "Unavailable"
        }
        content.addView(label("${info.levelPercent}%", 48f, 0xFFF4F6FA.toInt(), true))
        content.addView(label("${info.statusText} · ${info.pluggedSource}", 15f, 0xFF8B95A5.toInt(), false))
        section("Charging")
        row("Charging power", power)
        row("Current", current)
        row("Voltage", voltage)
        section("Battery condition")
        row("Temperature", String.format(Locale.US, "%.1f °C · %.1f °F", info.temperatureC, tempF))
        row("Health", info.healthText)
        row("Chemistry", info.technology)
        section("Capacity")
        row("Charge counter / design", capacity)
        row("Cycle count", info.cycleCount?.toString() ?: "Unavailable")
        content.addView(label(
            "Values depend on Android and device hardware support. Charging power is an estimate when the device does not expose direct measurements; unavailable fields are not inferred.",
            12f, 0xFF8B95A5.toInt(), false
        ).apply { setPadding(0, dp(20), 0, 0) })
    }

    private fun section(title: String) {
        content.addView(label(title, 18f, 0xFFF4F6FA.toInt(), true).apply { setPadding(0, dp(22), 0, dp(6)) })
    }
    private fun row(name: String, value: String) {
        val line = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(14), dp(14), dp(14), dp(14))
            setBackgroundColor(0xFF202734.toInt())
        }
        line.addView(label(name, 14f, 0xFFADB6C5.toInt(), false).apply { layoutParams = LinearLayout.LayoutParams(0, -2, 1f) })
        line.addView(label(value, 14f, 0xFFF4F6FA.toInt(), true))
        val lp = LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = dp(2) }
        content.addView(line, lp)
    }
    private fun label(value: String, size: Float, color: Int, bold: Boolean) = TextView(this).apply {
        text = value; textSize = size; setTextColor(color); includeFontPadding = false
        if (bold) setTypeface(typeface, android.graphics.Typeface.BOLD)
    }
    private fun dp(value: Int) = (value * resources.displayMetrics.density).toInt()
}
