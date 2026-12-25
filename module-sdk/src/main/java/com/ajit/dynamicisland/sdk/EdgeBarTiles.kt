package com.ajit.dynamicisland.sdk

import android.os.Bundle
import android.os.SystemClock

/** Independent custom tile model; app launcher entries retain their existing 12-item contract. */
data class EdgeBarTile(
    val id: String,
    val type: String,
    val label: String,
    val packageName: String? = null,
    val actionKey: String? = null,
) {
    internal fun toBundle() = Bundle().apply {
        putString(EdgeBarTileContract.K_ID, id)
        putString(EdgeBarTileContract.K_TYPE, type)
        putString(EdgeBarTileContract.K_LABEL, label)
        packageName?.let { putString(EdgeBarTileContract.K_PACKAGE, it) }
        actionKey?.let { putString(EdgeBarTileContract.K_ACTION, it) }
    }
}

/**
 * Page-based Binder transport. The UI and persisted collection have no fixed tile-count cap;
 * page and item bounds protect individual transactions and malformed cross-process payloads.
 */
object EdgeBarTileContract {
    const val TYPE_APP = "app"
    const val TYPE_SYSTEM = "system"
    const val TYPE_AUTOMATION = "automation"
    const val AUTOMATION_BRIDGE_PACKAGE = "com.ajit.dynamicisland.module.automation"
    const val AUTOMATION_BRIDGE_TOOL_A = "bridge:a"
    const val AUTOMATION_BRIDGE_TOOL_B = "bridge:b"

    /** Resolve only the two trigger IDs currently exposed by Automation Bridge. */
    fun automationBridgeToolId(actionKey: String?): String? = when (actionKey) {
        AUTOMATION_BRIDGE_TOOL_A -> "a"
        AUTOMATION_BRIDGE_TOOL_B -> "b"
        else -> null
    }
    const val PAGE_SIZE = 24
    const val MAX_PAGES = 4096
    const val K_ID = "tileId"
    const val K_TYPE = "tileType"
    const val K_LABEL = "tileLabel"
    const val K_PACKAGE = "tilePackage"
    const val K_ACTION = "tileAction"
    private const val K_VERSION = "tilePayloadVersion"
    private const val K_REVISION = "tileRevision"
    private const val K_PAGE = "tilePage"
    private const val K_PAGE_COUNT = "tilePageCount"
    private const val K_ITEMS = "tileItems"
    private val systemActions = setOf("internet", "wifi", "nfc", "volume", "battery", "display", "sound")

    fun createPages(tiles: List<EdgeBarTile>, revision: Long = SystemClock.elapsedRealtimeNanos()): List<Bundle> {
        require(tiles.map { it.id }.distinct().size == tiles.size) { "Duplicate tile IDs" }
        val pages = tiles.chunked(PAGE_SIZE).ifEmpty { listOf(emptyList()) }
        require(pages.size <= MAX_PAGES) { "Tile collection exceeds transport safety limits" }
        return pages.mapIndexed { index, page ->
            val raw = Bundle().apply {
                putInt(K_VERSION, 1)
                putLong(K_REVISION, revision)
                putInt(K_PAGE, index)
                putInt(K_PAGE_COUNT, pages.size)
                putParcelableArrayList(K_ITEMS, ArrayList(page.map { it.toBundle() }))
            }
            requireNotNull(validate(raw)) { "Invalid tile page" }
        }
    }

    fun validate(payload: Bundle?): Bundle? {
        if (payload == null || payload.getInt(K_VERSION, -1) != 1) return null
        val revision = payload.getLong(K_REVISION, -1L)
        val page = payload.getInt(K_PAGE, -1)
        val count = payload.getInt(K_PAGE_COUNT, -1)
        if (revision < 0 || count !in 1..MAX_PAGES || page !in 0 until count) return null
        @Suppress("DEPRECATION")
        val items = payload.getParcelableArrayList<Bundle>(K_ITEMS) ?: return null
        if (items.size > PAGE_SIZE) return null
        val ids = HashSet<String>()
        val normalized = ArrayList<Bundle>(items.size)
        for (item in items) {
            val id = item.getString(K_ID)?.takeIf { it.matches(Regex("[A-Za-z0-9_-]{1,64}")) && ids.add(it) } ?: return null
            val type = item.getString(K_TYPE) ?: return null
            val label = item.getString(K_LABEL)?.takeIf { it.isNotBlank() && it.length <= EdgeBarContract.MAX_LABEL_LENGTH } ?: return null
            val pkg = item.getString(K_PACKAGE)
            val action = item.getString(K_ACTION)
            when (type) {
                TYPE_APP -> if (pkg == null || !pkg.matches(Regex("[A-Za-z0-9_]+(\\.[A-Za-z0-9_]+)+")) || action != null) return null
                TYPE_SYSTEM -> if (pkg != null || action == null || action !in systemActions) return null
                TYPE_AUTOMATION -> if (pkg != null || automationBridgeToolId(action) == null) return null
                else -> return null
            }
            normalized += Bundle().apply {
                putString(K_ID, id); putString(K_TYPE, type); putString(K_LABEL, label)
                pkg?.let { putString(K_PACKAGE, it) }; action?.let { putString(K_ACTION, it) }
            }
        }
        return Bundle().apply {
            putInt(K_VERSION, 1); putLong(K_REVISION, revision)
            putInt(K_PAGE, page); putInt(K_PAGE_COUNT, count)
            putParcelableArrayList(K_ITEMS, normalized)
        }
    }

    fun revision(page: Bundle) = page.getLong(K_REVISION)
    fun pageIndex(page: Bundle) = page.getInt(K_PAGE)
    fun pageCount(page: Bundle) = page.getInt(K_PAGE_COUNT)

    fun read(page: Bundle): List<EdgeBarTile> {
        @Suppress("DEPRECATION")
        val items = page.getParcelableArrayList<Bundle>(K_ITEMS) ?: return emptyList()
        return items.mapNotNull { item ->
            val id = item.getString(K_ID) ?: return@mapNotNull null
            val type = item.getString(K_TYPE) ?: return@mapNotNull null
            val label = item.getString(K_LABEL) ?: return@mapNotNull null
            EdgeBarTile(id, type, label, item.getString(K_PACKAGE), item.getString(K_ACTION))
        }
    }
}
