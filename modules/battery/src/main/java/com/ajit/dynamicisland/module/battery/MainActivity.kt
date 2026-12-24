package com.ajit.dynamicisland.module.battery

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import android.view.Gravity
import android.widget.Button
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.SeekBar
import android.widget.Switch
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import java.util.Locale

/** Battery dashboard, using Droidtools telemetry and the non-privileged power controls we can support. */
class MainActivity : AppCompatActivity() {
    private lateinit var telemetry: LinearLayout
    private lateinit var permissionStatus: TextView
    private val handler = android.os.Handler(android.os.Looper.getMainLooper())
    private val refresh = object : Runnable {
        override fun run() {
            if (isFinishing) return
            renderTelemetry()
            updatePermissionStatus()
            handler.postDelayed(this, 2_000L)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val scroll = ScrollView(this)
        val content = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(20), dp(24), dp(20), dp(32))
            setBackgroundColor(0xFF10151D.toInt())
        }
        scroll.addView(content)
        setContentView(scroll)

        content.addView(label("BATTERY", 12f, 0xFF8B95A5.toInt(), true))
        content.addView(label("Battery and charging", 26f, 0xFFF4F6FA.toInt(), true))
        addChargeAlertControls(content)
        addPowerSavingControls(content)
        telemetry = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        content.addView(telemetry)
        refresh.run()
    }

    override fun onResume() {
        super.onResume()
        updatePermissionStatus()
    }

    override fun onDestroy() {
        handler.removeCallbacks(refresh)
        super.onDestroy()
    }

    private fun addChargeAlertControls(parent: LinearLayout) {
        section(parent, "Charge limit alert")
        addToggle(parent, "Alert when target charge is reached", BatteryPrefs.alertEnabled(this)) {
            BatteryPrefs.setAlertEnabled(this, it)
        }
        addSlider(parent, "Target charge", 50, 100, BatteryPrefs.targetPercent(this), "%") {
            BatteryPrefs.setTargetPercent(this, it)
        }
        addToggle(parent, "Play notification chime", BatteryPrefs.alertSoundEnabled(this)) {
            BatteryPrefs.setAlertSoundEnabled(this, it)
        }
        parent.addView(label(
            "This is an alert only. Android does not let ordinary apps stop charging automatically.",
            12f, 0xFF8B95A5.toInt(), false
        ).apply { setPadding(0, dp(4), 0, 0) })
    }

    private fun addPowerSavingControls(parent: LinearLayout) {
        section(parent, "Power saving")
        addToggle(parent, "Remind me to enable Battery Saver at low charge", BatteryPrefs.autoSaverReminderEnabled(this)) {
            BatteryPrefs.setAutoSaverReminderEnabled(this, it)
        }
        addSlider(parent, "Battery Saver reminder threshold", 5, 50, BatteryPrefs.autoSaverThreshold(this), "%") {
            BatteryPrefs.setAutoSaverThreshold(this, it)
        }
        parent.addView(Button(this).apply {
            text = "Open Android Battery Saver settings"
            setOnClickListener {
                runCatching { startActivity(Intent(Settings.ACTION_BATTERY_SAVER_SETTINGS)) }
                    .onFailure { runCatching { startActivity(Intent(Settings.ACTION_POWER_USAGE_SUMMARY)) } }
            }
        })

        section(parent, "Automatic brightness reduction")
        permissionStatus = label("", 12f, 0xFFFFC66D.toInt(), false)
        parent.addView(permissionStatus)
        parent.addView(Button(this).apply {
            text = "Grant optional system settings access"
            setOnClickListener { requestWriteSettingsAccess() }
        })
        addToggle(parent, "Reduce brightness while discharging below threshold", BatteryPrefs.brightnessReductionEnabled(this), requiresWriteSettings = true) {
            BatteryPrefs.setBrightnessReductionEnabled(this, it)
        }
        addSlider(parent, "Brightness reduction threshold", 5, 50, BatteryPrefs.brightnessThreshold(this), "%") {
            BatteryPrefs.setBrightnessThreshold(this, it)
        }
        addSlider(parent, "Brightness reduction amount", 5, 60, BatteryPrefs.brightnessReductionPercent(this), "%") {
            BatteryPrefs.setBrightnessReductionPercent(this, it)
        }

        section(parent, "Screen timeout")
        addToggle(parent, "Use 15-second screen timeout", BatteryPrefs.shortTimeoutEnabled(this), requiresWriteSettings = true) {
            BatteryPrefs.setShortTimeoutEnabled(this, it)
        }
        parent.addView(label(
            "Brightness and timeout controls need optional Android 'Modify system settings' access. Original brightness and timeout values are saved and restored when the feature is switched off or the module disconnects.",
            12f, 0xFF8B95A5.toInt(), false
        ).apply { setPadding(0, dp(6), 0, 0) })
        parent.addView(label(
            "Droidtools' AOD, animation-scale, global dark-mode, auto-sync and OLED pixel-grid controls are not enabled here: they rely on privileged secure settings, Shizuku or a separate overlay. This module does not silently request those capabilities.",
            12f, 0xFF8B95A5.toInt(), false
        ).apply { setPadding(0, dp(10), 0, 0) })
    }

    private fun updatePermissionStatus() {
        if (!::permissionStatus.isInitialized) return
        permissionStatus.text = if (Settings.System.canWrite(this)) {
            "System settings access: granted."
        } else {
            "System settings access: not granted. Battery monitoring and charge alerts still work."
        }
    }

    private fun requestWriteSettingsAccess() {
        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.M) {
            runCatching {
                startActivity(Intent(Settings.ACTION_MANAGE_WRITE_SETTINGS, Uri.parse("package:$packageName")))
            }
        }
    }

    private fun addToggle(
        parent: LinearLayout,
        title: String,
        initial: Boolean,
        requiresWriteSettings: Boolean = false,
        changed: (Boolean) -> Unit
    ) {
        val toggle = Switch(this).apply {
            text = title
            textSize = 14f
            setTextColor(0xFFF4F6FA.toInt())
            isChecked = initial
            setOnCheckedChangeListener { button, checked ->
                if (checked && requiresWriteSettings && !Settings.System.canWrite(this@MainActivity)) {
                    requestWriteSettingsAccess()
                    button.isChecked = false
                } else {
                    changed(checked)
                }
            }
        }
        parent.addView(toggle, LinearLayout.LayoutParams(-1, -2).apply {
            topMargin = dp(8)
            bottomMargin = dp(8)
        })
    }

    private fun addSlider(
        parent: LinearLayout, title: String, min: Int, max: Int, initial: Int, unit: String,
        changed: (Int) -> Unit
    ) {
        val caption = label("$title · $initial$unit", 13f, 0xFFADB6C5.toInt(), false)
        parent.addView(caption)
        parent.addView(SeekBar(this).apply {
            this.max = max - min
            progress = (initial.coerceIn(min, max) - min)
            setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                override fun onProgressChanged(seekBar: SeekBar?, progress: Int, fromUser: Boolean) {
                    val value = progress + min
                    caption.text = "$title · $value$unit"
                    if (fromUser) changed(value)
                }
                override fun onStartTrackingTouch(seekBar: SeekBar?) = Unit
                override fun onStopTrackingTouch(seekBar: SeekBar?) = Unit
            })
        }, LinearLayout.LayoutParams(-1, -2))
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
            "Values depend on Android and device hardware support. Charging power may be estimated from battery current and voltage; it is not a USB-input wattmeter reading.",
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
