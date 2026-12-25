package com.ajit.dynamicisland.module.edgebar

import android.content.Context
import com.ajit.dynamicisland.sdk.EdgeBarContract
import com.ajit.dynamicisland.sdk.EdgeBarTile
import com.ajit.dynamicisland.sdk.EdgeBarTileContract
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment

@RunWith(RobolectricTestRunner::class)
class EdgeBarPrefsTest {
    private lateinit var context: Context

    @Before
    fun setUp() {
        context = RuntimeEnvironment.getApplication()
        context.getSharedPreferences("edge_bar", Context.MODE_PRIVATE)
            .edit().clear().commit()
    }

    @Test
    fun enabledDefaultsToOffAndPersists() {
        assertFalse(EdgeBarPrefs.enabled(context))
        EdgeBarPrefs.setEnabled(context, true)
        assertTrue(EdgeBarPrefs.enabled(context))
    }

    @Test
    fun favoritesPreserveUserDefinedOrderAndRemoveDuplicates() {
        EdgeBarPrefs.setPackages(
            context,
            listOf("com.example.zeta", "com.example.alpha", "com.example.zeta")
        )
        assertEquals(
            listOf("com.example.zeta", "com.example.alpha"),
            EdgeBarPrefs.orderedPackages(context)
        )
    }

    @Test
    fun migratesLegacySetPreferencesDeterministically() {
        context.getSharedPreferences("edge_bar", Context.MODE_PRIVATE).edit()
            .putStringSet("packages", setOf("com.example.zeta", "com.example.alpha"))
            .commit()
        assertEquals(
            listOf("com.example.alpha", "com.example.zeta"),
            EdgeBarPrefs.orderedPackages(context)
        )
    }

    @Test
    fun perAppLaunchModeOverridesGlobalDefault() {
        assertEquals(EdgeBarContract.MODE_STANDARD, EdgeBarPrefs.launchMode(context))
        EdgeBarPrefs.setLaunchMode(context, EdgeBarContract.MODE_WIDE)
        assertEquals(EdgeBarContract.MODE_WIDE, EdgeBarPrefs.appLaunchMode(context, "com.example.app"))

        EdgeBarPrefs.setAppLaunchMode(context, "com.example.app", EdgeBarContract.MODE_WINDOWED)
        assertEquals(EdgeBarContract.MODE_WINDOWED, EdgeBarPrefs.appLaunchMode(context, "com.example.app"))
        assertEquals(EdgeBarContract.MODE_WIDE, EdgeBarPrefs.appLaunchMode(context, "com.example.other"))
    }

    @Test
    fun appearancePreferencesArePublishedForTheHost() {
        val appearance = EdgeBarAppearancePrefs(context)
        appearance.handleHeight = 240
        appearance.handleWidth = 64
        appearance.pillWidth = 7
        appearance.pillColor = "#FF22D3EE"
        appearance.panelOpacity = 72
        appearance.pillStyle = "glow"
        appearance.showPill = false
        appearance.handleYFraction = 0.63f
        appearance.handleHorizontalOffset = 64

        val config = EdgeBarPrefs.gestureConfig(context)
        assertEquals(240, config.getInt(EdgeBarContract.G_HANDLE_HEIGHT_DP))
        assertEquals(64, config.getInt(EdgeBarContract.G_HANDLE_WIDTH_DP))
        assertEquals(7, config.getInt(EdgeBarContract.G_PILL_WIDTH))
        assertEquals("#FF22D3EE", config.getString(EdgeBarContract.G_PILL_COLOR))
        assertEquals(72, config.getInt(EdgeBarContract.G_OPACITY))
        assertEquals("glow", config.getString(EdgeBarContract.G_PILL_STYLE))
        assertFalse(config.getBoolean(EdgeBarContract.G_SHOW_PILL))
        assertEquals(0.63f, config.getFloat(EdgeBarContract.G_Y_FRACTION), 0.001f)
        assertEquals(64, config.getInt(EdgeBarContract.G_X_OFFSET_DP))
    }

    @Test
    fun customTilesPersistInOrderIndependentlyOfAppFavorites() {
        val tiles = (0 until 30).map {
            EdgeBarTile("tile_$it", EdgeBarTileContract.TYPE_SYSTEM, "Panel $it", actionKey = "wifi")
        }
        EdgeBarPrefs.setPackages(context, listOf("com.example.mail"))
        EdgeBarPrefs.setTiles(context, tiles)
        assertEquals(30, EdgeBarPrefs.tiles(context).size)
        assertEquals(tiles, EdgeBarPrefs.tiles(context))
        assertEquals(listOf("com.example.mail"), EdgeBarPrefs.orderedPackages(context))
    }

    @Test
    fun rejectsUnknownLaunchModes() {
        EdgeBarPrefs.setLaunchMode(context, "force_freeform")
        EdgeBarPrefs.setAppLaunchMode(context, "com.example.app", "force_freeform")
        assertEquals(EdgeBarContract.MODE_STANDARD, EdgeBarPrefs.launchMode(context))
        assertEquals(EdgeBarContract.MODE_STANDARD, EdgeBarPrefs.appLaunchMode(context, "com.example.app"))
    }
}
