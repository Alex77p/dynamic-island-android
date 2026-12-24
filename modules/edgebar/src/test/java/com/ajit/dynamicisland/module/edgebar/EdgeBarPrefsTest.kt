package com.ajit.dynamicisland.module.edgebar

import android.content.Context
import com.ajit.dynamicisland.sdk.EdgeBarContract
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
    fun rejectsUnknownLaunchModes() {
        EdgeBarPrefs.setLaunchMode(context, "force_freeform")
        EdgeBarPrefs.setAppLaunchMode(context, "com.example.app", "force_freeform")
        assertEquals(EdgeBarContract.MODE_STANDARD, EdgeBarPrefs.launchMode(context))
        assertEquals(EdgeBarContract.MODE_STANDARD, EdgeBarPrefs.appLaunchMode(context, "com.example.app"))
    }
}
