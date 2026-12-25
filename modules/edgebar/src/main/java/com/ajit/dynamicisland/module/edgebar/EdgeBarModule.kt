package com.ajit.dynamicisland.module.edgebar

import android.content.Intent
import android.content.pm.PackageManager
import com.ajit.dynamicisland.sdk.EdgeBarContract
import com.ajit.dynamicisland.sdk.EdgeBarEntry
import com.ajit.dynamicisland.sdk.IslandModuleService

/** Publishes a bounded app list; the host retains all window, gesture and rendering ownership. */
class EdgeBarModule : IslandModuleService() {

    override fun onIslandConnected() {
        publishSelection()
    }

    fun publishSelection() {
        val selected = EdgeBarPrefs.orderedPackages(this).take(EdgeBarContract.MAX_ENTRIES)
        val pm = packageManager
        val entries = selected.mapNotNull { pkg ->
            val launchable = try { pm.getLaunchIntentForPackage(pkg) != null } catch (_: Exception) { false }
            if (!launchable) return@mapNotNull null
            val label = try {
                pm.getApplicationLabel(pm.getApplicationInfo(pkg, 0)).toString().take(EdgeBarContract.MAX_LABEL_LENGTH)
            } catch (_: Exception) { pkg.substringAfterLast('.') }
            EdgeBarEntry(
                id = pkg.take(EdgeBarContract.MAX_ID_LENGTH),
                packageName = pkg,
                label = label.ifBlank { pkg.substringAfterLast('.') },
                launchMode = EdgeBarPrefs.appLaunchMode(this, pkg)
            )
        }
        island.setEdgeBar(entries, EdgeBarPrefs.enabled(this) && (entries.isNotEmpty() || EdgeBarPrefs.tiles(this).isNotEmpty()), EdgeBarPrefs.gestureConfig(this))
        island.setEdgeBarTiles(EdgeBarPrefs.tiles(this))
    }

    companion object {
        fun refresh(context: android.content.Context) {
            (current as? EdgeBarModule)?.publishSelection()
        }
    }
}
