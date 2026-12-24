package com.ajit.dynamicisland.module.battery

import android.os.Handler
import android.os.Looper
import com.ajit.dynamicisland.sdk.IslandCard
import com.ajit.dynamicisland.sdk.IslandModuleService
import com.ajit.dynamicisland.sdk.IslandContract
import com.ajit.dynamicisland.sdk.IslandTile
import com.ajit.dynamicisland.sdk.ModuleTool

/** Publishes battery telemetry through host-rendered SDK surfaces; no overlay or privileged access. */
class BatteryModule : IslandModuleService() {
    override val tools get() = listOf(
        ModuleTool("battery_details", "Battery details", android.R.drawable.ic_lock_idle_charging, MainActivity::class.java)
    )
    override val mainActivity: Class<*> get() = MainActivity::class.java

    private val handler = Handler(Looper.getMainLooper())
    private var chargeAlertFiredForSession = false
    private val refresh = object : Runnable {
        override fun run() {
            if (!island.isConnected) return
            publishSnapshot()
            handler.postDelayed(this, REFRESH_MS)
        }
    }

    override fun onIslandConnected() {
        handler.removeCallbacks(refresh)
        refresh.run()
    }

    override fun onIslandDisconnected() {
        handler.removeCallbacks(refresh)
        island.remove("battery_status")
        island.removeTile()
    }

    private fun publishSnapshot() {
        val info = runCatching { BatteryUtils.getDetailedBatteryInfo(this) }.getOrNull() ?: return
        val compact = "${info.levelPercent}%${if (info.isCharging) " · Charging" else ""}"
        val detail = buildString {
            append(info.statusText)
            append(" · ")
            append(info.pluggedSource)
            info.wattage?.let { append(" · est. ${"%.1f".format(java.util.Locale.US, it)} W") }
        }
        island.post(
            IslandCard.Builder(this, "battery_status")
                .title("Battery ${info.levelPercent}%")
                .text(detail)
                .compact(compact)
                .icon(android.graphics.drawable.Icon.createWithResource(this, android.R.drawable.ic_lock_idle_charging))
                .accent(if (info.isCharging) 0xFF30D158.toInt() else 0xFF0A84FF.toInt())
                .progress(info.levelPercent / 100f)
                .tapActivity(MainActivity::class.java)
                .build()
        )
        val alertEnabled = BatteryPrefs.alertEnabled(this)
        val alertTarget = BatteryPrefs.targetPercent(this)
        if (!info.isCharging || info.levelPercent <= alertTarget - 2) {
            chargeAlertFiredForSession = false
        } else if (alertEnabled && info.levelPercent >= alertTarget && !chargeAlertFiredForSession) {
            chargeAlertFiredForSession = true
            island.post(
                IslandCard.Builder(this, "battery_charge_limit")
                    .style(IslandContract.STYLE_ALERT)
                    .title("Charge limit reached")
                    .text("Battery is at ${info.levelPercent}% · target ${alertTarget}%")
                    .compact("Charge target reached")
                    .accent(0xFFFF9F0A.toInt())
                    .peek()
                    .expiresIn(12_000L)
                    .tapActivity(MainActivity::class.java)
                    .build()
            )
        }
        island.postTile(
            IslandTile.Builder(this)
                .title("Battery ${info.levelPercent}%")
                .text(detail)
                .icon(android.R.drawable.ic_lock_idle_charging)
                .tapActivity(MainActivity::class.java)
                .build()
        )
    }

    companion object { private const val REFRESH_MS = 60_000L }
}
