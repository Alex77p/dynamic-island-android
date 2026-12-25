package com.ajit.dynamicisland.sdk

import android.os.Bundle
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class EdgeBarContractTest {
    @Test fun acceptsAndNormalizesValidEntries() {
        val payload = EdgeBarPayload.create(
            listOf(EdgeBarEntry("mail", "com.example.mail", "Mail", EdgeBarContract.MODE_WIDE)),
            enabled = true
        )
        val validated = EdgeBarContract.validate(payload)
        assertNotNull(validated)
        assertEquals(EdgeBarContract.PAYLOAD_VERSION, validated!!.getInt(EdgeBarContract.K_VERSION))
        assertTrue(validated.getBoolean(EdgeBarContract.K_ENABLED))
        @Suppress("DEPRECATION")
        val entries = validated.getParcelableArrayList<Bundle>(EdgeBarContract.K_ENTRIES)!!
        assertEquals(1, entries.size)
        assertEquals("com.example.mail", entries[0].getString(EdgeBarContract.K_PACKAGE))
    }

    @Test fun defaultsEdgeBarToDisabledWhenEnabledFlagIsMissing() {
        val payload = EdgeBarPayload.create(listOf(EdgeBarEntry("mail", "com.example.mail", "Mail")))
        assertFalse(EdgeBarContract.validate(payload)!!.getBoolean(EdgeBarContract.K_ENABLED))
    }

    @Test fun rejectsUnknownVersionAndUnknownLaunchMode() {
        val wrongVersion = Bundle().apply { putInt(EdgeBarContract.K_VERSION, 99) }
        assertNull(EdgeBarContract.validate(wrongVersion))

        val invalid = EdgeBarPayload.create(listOf(EdgeBarEntry("mail", "com.example.mail", "Mail")))
        @Suppress("DEPRECATION")
        val entries = invalid.getParcelableArrayList<Bundle>(EdgeBarContract.K_ENTRIES)!!
        entries[0].putString(EdgeBarContract.K_LAUNCH_MODE, "force_freeform")
        assertNull(EdgeBarContract.validate(invalid))
    }

    @Test fun rejectsDuplicatePackagesAndMalformedPackageNames() {
        assertThrows(IllegalArgumentException::class.java) {
            EdgeBarPayload.create(
                listOf(
                    EdgeBarEntry("one", "com.example.app", "One"),
                    EdgeBarEntry("two", "com.example.app", "Two"),
                )
            )
        }
        val malformed = EdgeBarPayload.create(listOf(EdgeBarEntry("bad", "com.example.app", "App")))
        @Suppress("DEPRECATION")
        malformed.getParcelableArrayList<Bundle>(EdgeBarContract.K_ENTRIES)!![0]
            .putString(EdgeBarContract.K_PACKAGE, "not a package")
        assertNull(EdgeBarContract.validate(malformed))
    }

    @Test fun clampsAndNormalizesAppearanceValues() {
        val payload = EdgeBarPayload.create(
            listOf(EdgeBarEntry("mail", "com.example.mail", "Mail")),
            enabled = true,
            gestureConfig = Bundle().apply {
                putInt(EdgeBarContract.G_HANDLE_HEIGHT_DP, 9999)
                putInt(EdgeBarContract.G_HANDLE_WIDTH_DP, 2)
                putInt(EdgeBarContract.G_PILL_WIDTH, 99)
                putString(EdgeBarContract.G_PILL_COLOR, "not-a-color")
                putInt(EdgeBarContract.G_OPACITY, -1)
                putString(EdgeBarContract.G_PILL_STYLE, "unknown")
                putFloat(EdgeBarContract.G_Y_FRACTION, 4f)
                putInt(EdgeBarContract.G_X_OFFSET_DP, 999)
            }
        )
        val config = EdgeBarContract.validate(payload)!!.getBundle(EdgeBarContract.K_GESTURE)!!
        assertEquals(520, config.getInt(EdgeBarContract.G_HANDLE_HEIGHT_DP))
        assertEquals(40, config.getInt(EdgeBarContract.G_HANDLE_WIDTH_DP))
        assertEquals(10, config.getInt(EdgeBarContract.G_PILL_WIDTH))
        assertEquals("#FFFFFFFF", config.getString(EdgeBarContract.G_PILL_COLOR))
        assertEquals(0, config.getInt(EdgeBarContract.G_OPACITY))
        assertEquals("rounded", config.getString(EdgeBarContract.G_PILL_STYLE))
        assertEquals(0.95f, config.getFloat(EdgeBarContract.G_Y_FRACTION), 0.001f)
        assertEquals(96, config.getInt(EdgeBarContract.G_X_OFFSET_DP))
    }

    @Test fun rejectsPayloadsOverEntryLimit() {
        assertThrows(IllegalArgumentException::class.java) {
            EdgeBarPayload.create((0..EdgeBarContract.MAX_ENTRIES).map {
                EdgeBarEntry("app$it", "com.example.app$it", "App $it")
            })
        }
    }
}
