package com.ajit.dynamicisland.module.edgebar

import android.content.Intent
import android.content.pm.PackageManager
import android.os.Bundle
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.SeekBar
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.appcompat.widget.SwitchCompat
import com.ajit.dynamicisland.sdk.EdgeBarContract
import com.ajit.dynamicisland.sdk.EdgeBarTile
import com.ajit.dynamicisland.sdk.EdgeBarTileContract
import com.google.android.material.button.MaterialButton
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.google.android.material.card.MaterialCardView

/** Settings-only screen. It is launched by the host's Modules tab and has no app-drawer entry. */
class MainActivity : AppCompatActivity() {
    private lateinit var content: LinearLayout
    private lateinit var enabledSwitch: SwitchCompat
    private lateinit var appsSummary: TextView
    private lateinit var modeSummary: TextView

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
            "When enabled, the host displays a small edge handle. Tap or swipe inward to open the panel; swipe outward, tap outside, or use the close control to dismiss it. The foreground app keeps normal Back behavior.",
            13f, 0xFF9EA8B8.toInt(), false
        ).apply { setPadding(0, dp(8), 0, dp(4)) })

        val apps = section("Apps")
        appsSummary = text("", 14f, 0xFFADB6C5.toInt(), false)
        apps.addView(appsSummary)
        apps.addView(button("Choose apps") { chooseApps() }, matchWrap().apply { topMargin = dp(12) })
        apps.addView(button("Reorder favorites") { reorderFavorites() }, matchWrap().apply { topMargin = dp(8) })

        val customTiles = section("Custom tiles")
        val tileSummary = text("", 14f, 0xFFADB6C5.toInt(), false)
        customTiles.addView(tileSummary)
        tileSummary.text = "${EdgeBarPrefs.tiles(this).size} custom tiles · independent of the 12-app launcher limit"
        customTiles.addView(button("Add custom tile") { chooseCustomTile() }, matchWrap().apply { topMargin = dp(10) })
        customTiles.addView(button("Manage custom tiles") { manageCustomTiles() }, matchWrap().apply { topMargin = dp(8) })

        val behavior = section("App opening")
        modeSummary = text("", 14f, 0xFFADB6C5.toInt(), false)
        behavior.addView(modeSummary)
        behavior.addView(button("Default launch mode") { chooseLaunchMode() }, matchWrap().apply { topMargin = dp(12) })

        behavior.addView(button("Configure per-app launch modes") { configurePerAppModes() }, matchWrap().apply { topMargin = dp(8) })
        val appearance = section("Handle appearance")
        val preview = EdgeHandlePreviewView(this).apply {
            contentDescription = "Live preview of the edge handle appearance"
            importantForAccessibility = android.view.View.IMPORTANT_FOR_ACCESSIBILITY_YES
        }
        appearance.addView(preview, LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT, dp(250)
        ).apply { bottomMargin = dp(12) })
        val appearancePrefs = EdgeBarAppearancePrefs(this)
        appearance.addView(button("Handle side · ${appearancePrefs.panelSide}") {
            val labels = arrayOf("Right", "Left", "Both")
            val values = arrayOf(EdgeBarAppearancePrefs.SIDE_RIGHT, EdgeBarAppearancePrefs.SIDE_LEFT, EdgeBarAppearancePrefs.SIDE_BOTH)
            MaterialAlertDialogBuilder(this).setTitle("Handle side")
                .setSingleChoiceItems(labels, values.indexOf(appearancePrefs.panelSide).coerceAtLeast(0)) { dialog, which ->
                    appearancePrefs.panelSide = values[which]
                    EdgeBarModule.refresh(this)
                    render()
                    dialog.dismiss()
                }.setNegativeButton("Cancel", null).show()
        }, matchWrap())
        addAppearanceSlider(appearance, "Handle height", appearancePrefs.handleHeight, 48, 520, "dp") { appearancePrefs.handleHeight = it; preview.refreshPreview(); EdgeBarModule.refresh(this) }
        addAppearanceSlider(appearance, "Touch-zone width", appearancePrefs.handleWidth, 40, 72, "dp") { appearancePrefs.handleWidth = it; EdgeBarPrefs.setGestureInt(this, EdgeBarContract.G_HANDLE_SIZE, it); preview.refreshPreview(); EdgeBarModule.refresh(this) }
        addAppearanceSlider(appearance, "Pill thickness", appearancePrefs.pillWidth, 1, 10, "") { appearancePrefs.pillWidth = it; preview.refreshPreview(); EdgeBarModule.refresh(this) }
        addAppearanceSlider(appearance, "Opacity", appearancePrefs.panelOpacity, 0, 100, "%") { appearancePrefs.panelOpacity = it; preview.refreshPreview(); EdgeBarModule.refresh(this) }
        addAppearanceSlider(appearance, "Vertical position", (appearancePrefs.handleYFraction * 100).toInt(), 5, 95, "%") { appearancePrefs.handleYFraction = it / 100f; preview.refreshPreview(); EdgeBarModule.refresh(this) }
        addAppearanceSlider(appearance, "Horizontal position", appearancePrefs.handleHorizontalOffset, 0, 96, "dp") { appearancePrefs.handleHorizontalOffset = it; preview.refreshPreview(); EdgeBarModule.refresh(this) }
        appearance.addView(button("Pill style · ${appearancePrefs.pillStyle}") {
            val labels = arrayOf("Rounded", "Arc", "Glow", "Minimal", "Capsule")
            val values = arrayOf("rounded", "arc", "glow", "minimal", "capsule")
            MaterialAlertDialogBuilder(this).setTitle("Pill style")
                .setSingleChoiceItems(labels, values.indexOf(appearancePrefs.pillStyle).coerceAtLeast(0)) { dialog, which ->
                    appearancePrefs.pillStyle = values[which]
                    EdgeBarModule.refresh(this)
                    render()
                    dialog.dismiss()
                }.setNegativeButton("Cancel", null).show()
        }, matchWrap().apply { topMargin = dp(8) })
        appearance.addView(button("Pill color · ${appearancePrefs.pillColor}") {
            val labels = arrayOf("White", "Blue", "Cyan", "Purple", "Green", "Amber")
            val values = arrayOf("#FFFFFFFF", "#FF60A5FA", "#FF22D3EE", "#FFA78BFA", "#FF4ADE80", "#FFFBBF24")
            MaterialAlertDialogBuilder(this).setTitle("Pill color")
                .setItems(labels) { _, which ->
                    appearancePrefs.pillColor = values[which]
                    EdgeBarModule.refresh(this)
                    render()
                }.show()
        }, matchWrap().apply { topMargin = dp(8) })
        appearance.addView(SwitchCompat(this).apply {
            text = "Show pill"
            isChecked = appearancePrefs.showPill
            setOnCheckedChangeListener { _, checked ->
                appearancePrefs.showPill = checked
                preview.refreshPreview()
                EdgeBarModule.refresh(this@MainActivity)
            }
        }, matchWrap().apply { topMargin = dp(8) })

        val gestures = section("Gesture lab")
        val gestureConfig = EdgeBarPrefs.gestureConfig(this)
        gestures.addView(SwitchCompat(this).apply {
            text = "Enable gesture handle"
            isChecked = gestureConfig.getBoolean(EdgeBarContract.G_ENABLED, true)
            setOnCheckedChangeListener { _, checked -> saveGestureBoolean(EdgeBarContract.G_ENABLED, checked) }
        }, matchWrap().apply { topMargin = dp(8) })
        gestures.addView(button("Choose active edge") {
            chooseGestureValue("Handle placement", arrayOf("Right edge", "Left edge", "Both edges"),
                arrayOf(EdgeBarContract.SIDE_RIGHT, EdgeBarContract.SIDE_LEFT, EdgeBarContract.SIDE_BOTH), EdgeBarContract.G_SIDE)
        }, matchWrap().apply { topMargin = dp(8) })
        addSlider(gestures, "Swipe distance", gestureConfig.getInt(EdgeBarContract.G_SWIPE_DISTANCE, 44), 24, 120, "dp", EdgeBarContract.G_SWIPE_DISTANCE)
        addSlider(gestures, "Maximum swipe duration", gestureConfig.getInt(EdgeBarContract.G_MAX_DURATION, 900), 250, 1500, "ms", EdgeBarContract.G_MAX_DURATION)
        addSlider(gestures, "Direction strictness", (gestureConfig.getFloat(EdgeBarContract.G_ANGLE_RATIO, 1.25f) * 100).toInt(), 100, 250, "x100", EdgeBarContract.G_ANGLE_RATIO)
        addSlider(gestures, "Edge inset", gestureConfig.getInt(EdgeBarContract.G_EDGE_INSET, 32), 8, 64, "dp", EdgeBarContract.G_EDGE_INSET)
        gestures.addView(button("Customize tap action") {
            chooseGestureValue("Tap action", arrayOf("Toggle panel", "Open panel", "Do nothing"),
                arrayOf(EdgeBarContract.ACTION_TOGGLE, EdgeBarContract.ACTION_OPEN, EdgeBarContract.ACTION_NONE), EdgeBarContract.G_TAP_ACTION)
        }, matchWrap().apply { topMargin = dp(8) })
        gestures.addView(button("Customize inward swipe") {
            chooseGestureValue("Inward swipe", arrayOf("Open panel", "Toggle panel", "Do nothing"),
                arrayOf(EdgeBarContract.ACTION_OPEN, EdgeBarContract.ACTION_TOGGLE, EdgeBarContract.ACTION_NONE), EdgeBarContract.G_INWARD_ACTION)
        }, matchWrap().apply { topMargin = dp(8) })
        gestures.addView(button("Customize outward swipe") {
            chooseGestureValue("Outward swipe", arrayOf("Dismiss panel", "Toggle panel", "Do nothing"),
                arrayOf(EdgeBarContract.ACTION_DISMISS, EdgeBarContract.ACTION_TOGGLE, EdgeBarContract.ACTION_NONE), EdgeBarContract.G_OUTWARD_ACTION)
        }, matchWrap().apply { topMargin = dp(8) })
        gestures.addView(SwitchCompat(this).apply {
            text = "Haptic feedback"
            isChecked = gestureConfig.getBoolean(EdgeBarContract.G_HAPTICS, false)
            setOnCheckedChangeListener { _, checked -> saveGestureBoolean(EdgeBarContract.G_HAPTICS, checked) }
        }, matchWrap().apply { topMargin = dp(8) })

        content.addView(text(
            "Privacy & compatibility", 17f, 0xFFF4F6FA.toInt(), true
        ).apply { setPadding(dp(2), dp(22), 0, dp(8)) })
        content.addView(text(
            "Edge Bar does not request overlay, accessibility, notification, or broad package permissions. The Dynamic Island host owns rendering and the gesture surface. Windowed and Wide request Android freeform bounds; Split-screen is a half-width freeform tile, not Android's native split-screen. Android and the target app can reject or ignore these requests. Non-resizable apps may still open full-screen unless the OS allows forced resizing. Last Used repeats the last accepted launch-mode request for each app; Android may still ignore freeform window hints.",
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
        val appItems = discoverLaunchableApps()
        if (appItems.isEmpty()) {
            Toast.makeText(this, "No launchable apps were found.", Toast.LENGTH_LONG).show()
            return
        }
        val selected = EdgeBarPrefs.orderedPackages(this).toMutableList()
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

    private fun reorderFavorites() {
        val favorites = EdgeBarPrefs.orderedPackages(this).toMutableList()
        if (favorites.size < 2) {
            Toast.makeText(this, "Choose at least two apps to reorder.", Toast.LENGTH_SHORT).show()
            return
        }
        val labels = discoverLaunchableApps().associate { it.packageName to it.label }

        fun showOrder() {
            MaterialAlertDialogBuilder(this)
                .setTitle("Reorder favorites")
                .setItems(favorites.mapIndexed { index, pkg ->
                    "${index + 1}. ${labels[pkg] ?: pkg}"
                }.toTypedArray()) { _, index ->
                    val pkg = favorites[index]
                    val actions = arrayOf("Move to top", "Move up", "Move down", "Move to bottom")
                    MaterialAlertDialogBuilder(this)
                        .setTitle(labels[pkg] ?: pkg)
                        .setItems(actions) { _, action ->
                            val from = favorites.indexOf(pkg)
                            val to = when (action) {
                                0 -> 0
                                1 -> (from - 1).coerceAtLeast(0)
                                2 -> (from + 1).coerceAtMost(favorites.lastIndex)
                                else -> favorites.lastIndex
                            }
                            if (from != to) {
                                favorites.removeAt(from)
                                favorites.add(to, pkg)
                                EdgeBarPrefs.setPackages(this, favorites)
                                EdgeBarModule.refresh(this)
                            }
                            showOrder()
                        }
                        .setNegativeButton("Cancel", null)
                        .show()
                }
                .setPositiveButton("Done", null)
                .show()
        }
        showOrder()
    }

    private fun chooseCustomTile() {
        MaterialAlertDialogBuilder(this).setTitle("Add custom tile")
            .setItems(arrayOf("App shortcut", "System settings panel", "Automation trigger")) { _, which ->
                when (which) { 0 -> chooseTileApp(); 1 -> chooseSystemTile(); 2 -> createAutomationTile() }
            }.show()
    }

    private fun saveCustomTile(tile: EdgeBarTile) {
        EdgeBarPrefs.setTiles(this, EdgeBarPrefs.tiles(this) + tile)
        EdgeBarModule.refresh(this)
        Toast.makeText(this, "Custom tile added", Toast.LENGTH_SHORT).show()
        render()
    }

    private fun chooseTileApp() {
        val apps = discoverLaunchableApps()
        if (apps.isEmpty()) return
        MaterialAlertDialogBuilder(this).setTitle("Choose shortcut app")
            .setItems(apps.map { it.label }.toTypedArray()) { _, index ->
                val app = apps[index]
                saveCustomTile(EdgeBarTile(java.util.UUID.randomUUID().toString().replace("-", ""),
                    EdgeBarTileContract.TYPE_APP, app.label.take(EdgeBarContract.MAX_LABEL_LENGTH), app.packageName))
            }.show()
    }

    private fun chooseSystemTile() {
        val labels = arrayOf("Internet controls", "Wi-Fi settings", "NFC settings", "Volume settings", "Battery settings", "Display settings", "Sound settings")
        val actions = arrayOf("internet", "wifi", "nfc", "volume", "battery", "display", "sound")
        MaterialAlertDialogBuilder(this).setTitle("Choose system panel")
            .setItems(labels) { _, index ->
                saveCustomTile(EdgeBarTile(java.util.UUID.randomUUID().toString().replace("-", ""),
                    EdgeBarTileContract.TYPE_SYSTEM, labels[index], actionKey = actions[index]))
            }.show()
    }

    private fun createAutomationTile() {
        val input = android.widget.EditText(this).apply { hint = "Routine identifier"; setSingleLine(true) }
        MaterialAlertDialogBuilder(this).setTitle("Automation trigger")
            .setMessage("Enter the routine identifier used by your automation integration.")
            .setView(input)
            .setPositiveButton("Add") { _, _ ->
                val routine = input.text.toString().trim()
                if (!routine.matches(Regex("[A-Za-z0-9_.:-]{1,96}"))) {
                    Toast.makeText(this, "Invalid routine identifier.", Toast.LENGTH_LONG).show()
                    return@setPositiveButton
                }
                saveCustomTile(EdgeBarTile(java.util.UUID.randomUUID().toString().replace("-", ""),
                    EdgeBarTileContract.TYPE_AUTOMATION, "Automation · $routine".take(EdgeBarContract.MAX_LABEL_LENGTH),
                    actionKey = routine))
            }.setNegativeButton("Cancel", null).show()
    }

    private fun manageCustomTiles() {
        val tiles = EdgeBarPrefs.tiles(this).toMutableList()
        if (tiles.isEmpty()) {
            Toast.makeText(this, "No custom tiles added yet.", Toast.LENGTH_SHORT).show()
            return
        }
        fun showList() {
            MaterialAlertDialogBuilder(this).setTitle("Manage custom tiles")
                .setItems(tiles.mapIndexed { index, tile -> "${index + 1}. ${tile.label}" }.toTypedArray()) { _, index ->
                    val tile = tiles[index]
                    MaterialAlertDialogBuilder(this).setTitle(tile.label)
                        .setItems(arrayOf("Move up", "Move down", "Remove")) { _, action ->
                            when (action) {
                                0 -> if (index > 0) { tiles.removeAt(index); tiles.add(index - 1, tile) }
                                1 -> if (index < tiles.lastIndex) { tiles.removeAt(index); tiles.add(index + 1, tile) }
                                2 -> tiles.removeAt(index)
                            }
                            EdgeBarPrefs.setTiles(this, tiles)
                            EdgeBarModule.refresh(this)
                            showList()
                        }.setNegativeButton("Cancel", null).show()
                }.setPositiveButton("Done", null).show()
        }
        showList()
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


    private fun addSlider(parent: LinearLayout, label: String, value: Int, min: Int, max: Int, unit: String, key: String) {
        val caption = text(label + " · " + value + " " + unit, 13f, 0xFFADB6C5.toInt(), false)
        parent.addView(caption, matchWrap().apply { topMargin = dp(12) })
        val slider = SeekBar(this).apply {
            this.max = max - min
            progress = value.coerceIn(min, max) - min
            setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                override fun onProgressChanged(seekBar: SeekBar?, progress: Int, fromUser: Boolean) {
                    val actual = min + progress
                    caption.text = label + " · " + actual + " " + unit
                    if (fromUser) {
                        if (key == EdgeBarContract.G_ANGLE_RATIO) EdgeBarPrefs.setGestureFloat(this@MainActivity, key, actual / 100f)
                        else EdgeBarPrefs.setGestureInt(this@MainActivity, key, actual)
                    }
                }
                override fun onStartTrackingTouch(seekBar: SeekBar?) {}
                override fun onStopTrackingTouch(seekBar: SeekBar?) { EdgeBarModule.refresh(this@MainActivity) }
            })
        }
        parent.addView(slider, matchWrap())
    }

    private fun addAppearanceSlider(
        parent: LinearLayout, label: String, value: Int, min: Int, max: Int, unit: String,
        onChanged: (Int) -> Unit
    ) {
        val caption = text("$label · $value $unit", 13f, 0xFFADB6C5.toInt(), false)
        parent.addView(caption, matchWrap().apply { topMargin = dp(12) })
        val slider = SeekBar(this).apply {
            this.max = max - min
            progress = value.coerceIn(min, max) - min
            setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                override fun onProgressChanged(seekBar: SeekBar?, progress: Int, fromUser: Boolean) {
                    val actual = min + progress
                    caption.text = "$label · $actual $unit"
                    if (fromUser) onChanged(actual)
                }
                override fun onStartTrackingTouch(seekBar: SeekBar?) {}
                override fun onStopTrackingTouch(seekBar: SeekBar?) {}
            })
        }
        parent.addView(slider, matchWrap())
    }

    private fun saveGestureBoolean(key: String, value: Boolean) {
        EdgeBarPrefs.setGestureBoolean(this, key, value)
        EdgeBarModule.refresh(this)
    }

    private fun chooseGestureValue(title: String, labels: Array<String>, values: Array<String>, key: String) {
        val current = EdgeBarPrefs.gestureConfig(this).getString(key, values.first())
        MaterialAlertDialogBuilder(this).setTitle(title).setSingleChoiceItems(labels, values.indexOf(current).coerceAtLeast(0)) { dialog, which ->
            EdgeBarPrefs.setGestureString(this, key, values[which])
            EdgeBarModule.refresh(this)
            render()
            dialog.dismiss()
        }.setNegativeButton("Cancel", null).show()
    }

    private fun configurePerAppModes() {
        val apps = discoverLaunchableApps()
        if (apps.isEmpty()) {
            Toast.makeText(this, "No launchable apps were found.", Toast.LENGTH_LONG).show()
            return
        }
        MaterialAlertDialogBuilder(this).setTitle("Choose an app")
            .setItems(apps.map { it.label }.toTypedArray()) { _, index ->
                val selected = apps[index]
                val modes = arrayOf("Standard", "Windowed", "Wide", "Split-screen", "Last Used")
                val values = arrayOf(EdgeBarContract.MODE_STANDARD, EdgeBarContract.MODE_WINDOWED,
                    EdgeBarContract.MODE_WIDE, EdgeBarContract.MODE_SPLIT_SCREEN, EdgeBarContract.MODE_LAST_USED)
                val current = values.indexOf(EdgeBarPrefs.appLaunchMode(this, selected.packageName)).coerceAtLeast(0)
                MaterialAlertDialogBuilder(this).setTitle("Choose launch mode")
                    .setSingleChoiceItems(modes, current) { dialog, which ->
                        EdgeBarPrefs.setAppLaunchMode(this, selected.packageName, values[which])
                        EdgeBarModule.refresh(this)
                        dialog.dismiss()
                    }.setNegativeButton("Cancel", null).show()
            }.setNegativeButton("Cancel", null).show()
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
