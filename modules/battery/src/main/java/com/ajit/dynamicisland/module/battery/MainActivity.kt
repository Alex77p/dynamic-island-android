package com.ajit.dynamicisland.module.battery

import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.Gravity
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.SeekBar
import android.widget.Switch
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import java.util.Locale

/** Battery dashboard using Droidtools telemetry with module-local charge alert controls. */
class MainActivity : AppCompatActivity() {
    private lateinit var telemetry: LinearLayout
    private val handler = Handler(Looper.getMainLooper())
    private val refresh = object : Runnable {
        override fun run() {
            if (isFinishing) return
            renderTelemetry()
            handler.postDelayed(this, 2_000L)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val scroll = ScrollView(this)
        val content = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(20), dp(24), dp(20), dp(32))
        }
        scroll.addView(content)
        setContentView(scroll)

        content.addView(label("BATTERY", 12f, 0xFF8B95A5.toInt(), true))
        content.addView(label("Battery and charging", 26f, 0xFFF4F6FA.toInt(), true))
        addChargeAlertControls(content)
        telemetry = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        content.addView(telemetry)
        refresh.run()
    }

    override fun onDestroy() {
        handler.removeCallbacks(refresh)
        super.onDestroy()
    }

    private fun addChargeAlertControls(parent: LinearLayout) {
        section(parent, "Charge limit alert")
        val enabled = Switch(this).apply {
            text = "Alert when target charge is reached"
            textSize = 14f
            isChecked = BatteryPrefs.alertEnabled(this@MainActivity)
            setOnCheckedChangeListener { _, checked -> BatteryPrefs.setAlertEnabled(this@MainActivity, checked) }
        }
        parent.addView(enabled)
        val target = BatteryPrefs.targetPercent(this)
        val caption = label("Target charge · $target%", 14f, 0xFFADB6C5.toInt(), false)
        parent.addView(caption)
        val slider = SeekBar(this).apply {
            max = 50
            progress = target - 50
            setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                override fun onProgressChanged(seekBar: SeekBar?, progress: Int, fromUser: Boolean) {
                    val value = progress + 50
                    caption.text = "Target charge · $value%"
                    if (fromUser) BatteryPrefs.setTargetPercent(this@MainActivity, value)
                }
                override fun onStartTrackingTouch(seekBar: SeekBar?) = Unit
                override fun onStopTrackingTouch(seekBar: SeekBar?) = Unit
            })
        }
        parent.addView(slider, LinearLayout.LayoutParams(-1, -2))
        parent.addView(label(
            "The alert appears inside Dynamic Island while the module is connected. It does not stop charging automatically.",
            12f, 0xFF8B95A5.toInt(), false
        ).apply { setPadding(0, dp(4), 0, dp(8)) })
    }

    private fun renderTelemetry() {
        val info = runCatching { BatteryUtils.getDetailedBatteryInfo(this) }.getOrNull()
        telemetry.removeAllViews()
        if (info == null) {
            telemetry.addView(label("Battery information is currently unavailable.", 15f, 0xFFB8C0CC.toInt(), false))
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
        telemetry.addView(label("${info.levelPercent}%", 48f, 0xFFF4F6FA.toInt(), true))
        telemetry.addView(label("${info.statusText} · ${info.pluggedSource}", 15f, 0xFF8B95A5.toInt(), false))
        section(telemetry, "Charging")
        row(telemetry, "Estimated battery-side power", power)
        row(telemetry, "Current", current)
        row(telemetry, "Voltage", voltage)
        section(telemetry, "Battery condition")
        row(telemetry, "Temperature", String.format(Locale.US, "%.1f °C · %.1f °F", info.temperatureC, tempF))
        row(telemetry, "Health", info.healthText)
        row(telemetry, "Chemistry", info.technology)
        section(telemetry, "Capacity")
        row(telemetry, "Charge counter / design", capacity)
        row(telemetry, "Cycle count", info.cycleCount?.toString() ?: "Unavailable")
        telemetry.addView(label(
            "Values depend on Android and device hardware support. Charging power may be estimated when direct measurements are unavailable. The charge alert is not an automatic charging cutoff.",
            12f, 0xFF8B95A5.toInt(), false
        ).apply { setPadding(0, dp(20), 0, 0) })
    }

    private fun section(parent: LinearLayout, title: String) {
        parent.addView(label(title, 18f, 0xFFF4F6FA.toInt(), true).apply { setPadding(0, dp(22), 0, dp(6)) })
    }
    private fun row(parent: LinearLayout, name: String, value: String) {
        val line = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(14), dp(14), dp(14), dp(14))
            setBackgroundColor(0xFF202734.toInt())
        }
        line.addView(label(name, 14f, 0xFFADB6C5.toInt(), false).apply {
            layoutParams = LinearLayout.LayoutParams(0, -2, 1f)
        })
        line.addView(label(value, 14f, 0xFFF4F6FA.toInt(), true))
        parent.addView(line, LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = dp(2) })
    }
    private fun label(value: String, size: Float, color: Int, bold: Boolean) = TextView(this).apply {
        text = value
        textSize = size
        setTextColor(color)
        includeFontPadding = false
        if (bold) setTypeface(typeface, android.graphics.Typeface.BOLD)
    }
    private fun dp(value: Int) = (value * resources.displayMetrics.density).toInt()
}
