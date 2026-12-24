package com.ajit.dynamicisland.module.edgebar

import android.content.Intent
import android.content.pm.PackageManager
import android.os.Bundle
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.appcompat.widget.SwitchCompat
import com.ajit.dynamicisland.sdk.EdgeBarContract
import com.google.android.material.button.MaterialButton
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.google.android.material.card.MaterialCardView

/** Settings-only screen. It is launched by the host's Modules tab and has no app-drawer entry. */
class MainActivity : AppCompatActivity() {
    private lateinit var content: LinearLayout
    private lateinit var enabledSwitch: SwitchCompat
    private lateinit var appsSummary: TextView
    private lateinit var modeSummary: TextView
    private val appItems by lazy { discoverLaunchableApps() }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val scroll = ScrollView(this).apply {
            isFillViewport = true
            clipToPadding = false
        }
        content = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(20), dp(24), dp(20), dp(28))
        }
        scroll.addView(content)
        setContentView(scroll)
        render()
    }

    override fun onResume() {
        super.onResume()
        // The host may have finished binding the module while this screen was opening.
        content.postDelayed({ if (!isFinishing) EdgeBarModule.refresh(this) }, 250)
    }

    private fun render() {
        content.removeAllViews()
        content.addView(text("EDGE BAR", 12f, 0xFF7D8798.toInt(), true).apply {
            letterSpacing = .16f
            setPadding(dp(2), dp(4), 0, dp(8))
        })
        content.addView(text("Your apps, one swipe away", 27f, 0xFFF4F6FA.toInt(), true))
        content.addView(text(
            "A clean, host-rendered edge panel. Choose the apps you want; Dynamic Island handles the panel and its gesture surface.",
            14f, 0xFFADB6C5.toInt(), false
        ).apply { setPadding(0, dp(8), 0, dp(20)) })

        val activation = section("Activation")
        enabledSwitch = SwitchCompat(this).apply {
            text = "Enable Edge Bar"
            textSize = 16f
            isChecked = EdgeBarPrefs.enabled(this@MainActivity)
            setOnCheckedChangeListener { _, checked ->
                EdgeBarPrefs.setEnabled(this@MainActivity, checked)
                EdgeBarModule.refresh(this@MainActivity)
                updateSummaries()
            }
        }
        activation.addView(enabledSwitch, matchWrap().apply { topMargin = dp(8) })
        activation.addView(text(
            "When enabled, the host displays a small edge handle. Tap or swipe inward to open the panel; swipe outward to dismiss it. Android Back remains available.",
            13f, 0xFF9EA8B8.toInt(), false
        ).apply { setPadding(0, dp(8), 0, dp(4)) })

        val apps = section("Apps")
        appsSummary = text("", 14f, 0xFFADB6C5.toInt(), false)
        apps.addView(appsSummary)
        apps.addView(button("Choose apps") { chooseApps() }, matchWrap().apply { topMargin = dp(12) })

        val behavior = section("App opening")
        modeSummary = text("", 14f, 0xFFADB6C5.toInt(), false)
        behavior.addView(modeSummary)
        behavior.addView(button("Default launch mode") { chooseLaunchMode() }, matchWrap().apply { topMargin = dp(12) })

        content.addView(text(
            "Privacy & compatibility", 17f, 0xFFF4F6FA.toInt(), true
        ).apply { setPadding(dp(2), dp(22), 0, dp(8)) })
        content.addView(text(
            "Edge Bar does not request overlay, accessibility, notification, or all-apps permissions. The Dynamic Island host owns rendering and gestures. Windowed and Wide request Android freeform bounds; Split-screen requests an adjacent task. Android and the target app can reject or ignore these requests. Non-resizable apps may still open full-screen unless the OS allows forced resizing. Last Used is not implemented yet.",
            13f, 0xFF9EA8B8.toInt(), false
        ))
        updateSummaries()
    }

    private fun updateSummaries() {
        val selected = EdgeBarPrefs.packages(this)
        appsSummary.text = if (selected.isEmpty()) "No apps selected yet · choose up to 12."
            else "${selected.size} of ${EdgeBarContract.MAX_ENTRIES} apps selected"
        modeSummary.text = "Current default: ${modeLabel(EdgeBarPrefs.launchMode(this))}"
    }

    private fun chooseApps() {
        if (appItems.isEmpty()) {
            Toast.makeText(this, "No launchable apps were found.", Toast.LENGTH_LONG).show()
            return
        }
        val selected = EdgeBarPrefs.packages(this).toMutableSet()
        val labels = appItems.map { it.label }.toTypedArray()
        val checked = appItems.map { it.packageName in selected }.toBooleanArray()
        val dialog = MaterialAlertDialogBuilder(this)
            .setTitle("Choose apps · up to 12")
            .setMultiChoiceItems(labels, checked) { d, which, isChecked ->
                val pkg = appItems[which].packageName
                if (isChecked && selected.size >= EdgeBarContract.MAX_ENTRIES) {
                    (d as? androidx.appcompat.app.AlertDialog)?.listView?.setItemChecked(which, false)
                    Toast.makeText(this, "Edge Bar supports up to 12 apps.", Toast.LENGTH_SHORT).show()
                } else if (isChecked) selected += pkg else selected -= pkg
            }
            .setPositiveButton("Save") { _, _ ->
                EdgeBarPrefs.setPackages(this, selected)
                EdgeBarModule.refresh(this)
                updateSummaries()
            }
            .setNegativeButton("Cancel", null)
            .create()
        dialog.show()
    }

    private fun chooseLaunchMode() {
        val modes = arrayOf("Standard", "Windowed", "Wide", "Split-screen", "Last Used")
        val values = arrayOf(
            EdgeBarContract.MODE_STANDARD,
            EdgeBarContract.MODE_WINDOWED,
            EdgeBarContract.MODE_WIDE,
            EdgeBarContract.MODE_SPLIT_SCREEN,
            EdgeBarContract.MODE_LAST_USED
        )
        val current = values.indexOf(EdgeBarPrefs.launchMode(this)).coerceAtLeast(0)
        MaterialAlertDialogBuilder(this)
            .setTitle("Default app opening mode")
            .setSingleChoiceItems(modes, current) { dialog, which ->
                EdgeBarPrefs.setLaunchMode(this, values[which])
                EdgeBarModule.refresh(this)
                updateSummaries()
                dialog.dismiss()
            }
            .setNegativeButton("Cancel", null)
            .show()
    }

    private data class AppItem(val packageName: String, val label: String)

    private fun discoverLaunchableApps(): List<AppItem> {
        val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        @Suppress("DEPRECATION")
        return packageManager.queryIntentActivities(intent, PackageManager.MATCH_ALL)
            .mapNotNull { ri ->
                val ai = ri.activityInfo ?: return@mapNotNull null
                val pkg = ai.packageName
                if (pkg == packageName || pkg == "com.ajit.dynamicisland") return@mapNotNull null
                val label = runCatching { ri.loadLabel(packageManager).toString() }.getOrDefault(pkg)
                AppItem(pkg, label)
            }
            .distinctBy { it.packageName }
            .sortedBy { it.label.lowercase() }
    }

    private fun modeLabel(mode: String): String = when (mode) {
        EdgeBarContract.MODE_WINDOWED -> "Windowed"
        EdgeBarContract.MODE_WIDE -> "Wide"
        EdgeBarContract.MODE_SPLIT_SCREEN -> "Split-screen"
        EdgeBarContract.MODE_LAST_USED -> "Last Used"
        else -> "Standard"
    }

    private fun section(title: String): LinearLayout {
        val card = MaterialCardView(this).apply {
            radius = dp(22).toFloat()
            cardElevation = 0f
            setCardBackgroundColor(0xFF1C222D.toInt())
            strokeWidth = dp(1)
            setStrokeColor(0x263F4A5B)
            useCompatPadding = false
        }
        val inner = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(18), dp(16), dp(18), dp(18))
        }
        inner.addView(text(title, 18f, 0xFFF4F6FA.toInt(), true))
        card.addView(inner)
        content.addView(card, matchWrap().apply { bottomMargin = dp(12) })
        return inner
    }

    private fun button(label: String, action: () -> Unit) =
        MaterialButton(this).apply {
            text = label
            isAllCaps = false
            setOnClickListener { action() }
        }

    private fun text(value: String, size: Float, color: Int, bold: Boolean) =
        TextView(this).apply {
            text = value
            textSize = size
            setTextColor(color)
            if (bold) setTypeface(typeface, android.graphics.Typeface.BOLD)
            includeFontPadding = false
        }

    private fun matchWrap() = LinearLayout.LayoutParams(
        LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT
    )

    private fun dp(value: Int) = (value * resources.displayMetrics.density).toInt()
}
