package com.ajit.dynamicisland.sdk

import android.os.Bundle
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class EdgeBarTileContractTest {
    @Test fun paginatesCollectionsBeyondTheLegacyAppLimit() {
        val tiles = (0 until 61).map {
            EdgeBarTile("tile_$it", EdgeBarTileContract.TYPE_SYSTEM, "Wi-Fi $it", actionKey = "wifi")
        }
        val pages = EdgeBarTileContract.createPages(tiles, revision = 42L)
        assertEquals(3, pages.size)
        assertEquals(listOf(24, 24, 13), pages.map { EdgeBarTileContract.read(it).size })
        assertEquals(tiles, pages.flatMap { EdgeBarTileContract.read(it) })
        assertTrue(pages.all { EdgeBarTileContract.validate(it) != null })
    }

    @Test fun acceptsAppSystemAndAutomationTileKinds() {
        val tiles = listOf(
            EdgeBarTile("app1", EdgeBarTileContract.TYPE_APP, "Mail", "com.example.mail"),
            EdgeBarTile("sys1", EdgeBarTileContract.TYPE_SYSTEM, "Wi-Fi", actionKey = "wifi"),
            EdgeBarTile("auto1", EdgeBarTileContract.TYPE_AUTOMATION, "Automation A", actionKey = EdgeBarTileContract.AUTOMATION_BRIDGE_TOOL_A),
            EdgeBarTile("auto2", EdgeBarTileContract.TYPE_AUTOMATION, "Automation B", actionKey = EdgeBarTileContract.AUTOMATION_BRIDGE_TOOL_B)
        )
        assertEquals(tiles, EdgeBarTileContract.read(EdgeBarTileContract.createPages(tiles).single()))
    }

    @Test fun resolvesOnlyTheExistingAutomationBridgeTools() {
        assertEquals("a", EdgeBarTileContract.automationBridgeToolId(EdgeBarTileContract.AUTOMATION_BRIDGE_TOOL_A))
        assertEquals("b", EdgeBarTileContract.automationBridgeToolId(EdgeBarTileContract.AUTOMATION_BRIDGE_TOOL_B))
        assertNull(EdgeBarTileContract.automationBridgeToolId("routine.morning"))
        assertNull(EdgeBarTileContract.automationBridgeToolId("bridge:unknown"))
    }

    @Test fun rejectsMalformedAndUnsupportedTileActions() {
        val malformed = EdgeBarTileContract.createPages(
            listOf(EdgeBarTile("sys1", EdgeBarTileContract.TYPE_SYSTEM, "Wi-Fi", actionKey = "wifi"))
        ).single()
        @Suppress("DEPRECATION")
        val items = malformed.getParcelableArrayList<Bundle>("tileItems")!!
        items[0].putString(EdgeBarTileContract.K_ACTION, "toggle_wifi_directly")
        assertNull(EdgeBarTileContract.validate(malformed))
    }

    @Test fun rejectsDuplicateIdsWithinPage() {
        val page = EdgeBarTileContract.createPages(
            listOf(
                EdgeBarTile("same", EdgeBarTileContract.TYPE_SYSTEM, "Wi-Fi", actionKey = "wifi"),
                EdgeBarTile("other", EdgeBarTileContract.TYPE_SYSTEM, "Sound", actionKey = "sound")
            )
        ).single()
        @Suppress("DEPRECATION")
        val items = page.getParcelableArrayList<Bundle>("tileItems")!!
        items[1].putString(EdgeBarTileContract.K_ID, "same")
        assertNull(EdgeBarTileContract.validate(page))
    }
}
