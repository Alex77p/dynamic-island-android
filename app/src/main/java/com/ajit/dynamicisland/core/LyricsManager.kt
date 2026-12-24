package com.ajit.dynamicisland.core

import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.util.concurrent.Executors

data class SyncedLyricLine(val timeMs: Long, val text: String)

/** Embedded LRC first; optional online lookup is strictly opt-in. */
object LyricsManager {
    private val cache = LinkedHashMap<String, List<SyncedLyricLine>>(50, 0.75f, true)
    private val executor = Executors.newSingleThreadExecutor()
    private val pending = HashSet<String>()
    private val timestamp = Regex("""\[(\d{1,3}):(\d{2})(?:[.:](\d{1,3}))?]""")

    @Synchronized
    fun load(title: String, artist: String?, durationMs: Long, embeddedLrc: String?,
             allowOnline: Boolean, onLoaded: () -> Unit): List<SyncedLyricLine> {
        val embedded = parseLrc(embeddedLrc)
        if (embedded.isNotEmpty()) return embedded
        val key = "${title.trim().lowercase()}::${artist.orEmpty().trim().lowercase()}"
        cache[key]?.let { return it }
        if (allowOnline && title.isNotBlank() && key !in pending) {
            pending += key
            executor.execute {
                val result = fetch(title, artist.orEmpty(), durationMs)
                synchronized(this) {
                    cache[key] = result
                    if (cache.size > 50) cache.remove(cache.keys.first())
                    pending.remove(key)
                }
                onLoaded()
            }
        }
        return emptyList()
    }

    fun currentLine(lines: List<SyncedLyricLine>, positionMs: Long): SyncedLyricLine? {
        if (lines.isEmpty()) return null
        val target = (positionMs + 120L).coerceAtLeast(0L)
        var low = 0; var high = lines.lastIndex; var found = -1
        while (low <= high) {
            val mid = (low + high) ushr 1
            if (lines[mid].timeMs <= target) { found = mid; low = mid + 1 } else high = mid - 1
        }
        if (found >= 0) return lines[found].takeIf { it.text.isNotBlank() }
        return lines.firstOrNull()?.takeIf { it.timeMs - target <= 3500L && it.text.isNotBlank() }
    }

    fun parseLrc(content: String?): List<SyncedLyricLine> {
        if (content.isNullOrBlank()) return emptyList()
        val out = ArrayList<SyncedLyricLine>()
        content.lineSequence().forEach { raw ->
            val matches = timestamp.findAll(raw).toList()
            if (matches.isEmpty()) return@forEach
            val textStart = matches.last().range.last + 1
            val lyric = raw.substring(textStart).replace(Regex("""<\d{1,3}:\d{2}(?:[.:]\d{1,3})?>"""), "").trim()
            matches.forEach inner@ { m ->
                val min = m.groupValues[1].toLongOrNull() ?: return@inner
                val sec = m.groupValues[2].toLongOrNull() ?: return@inner
                val fraction = m.groupValues[3]
                val ms = when (fraction.length) { 1 -> fraction.toLong()*100L; 2 -> fraction.toLong()*10L; 3 -> fraction.toLong(); else -> 0L }
                out += SyncedLyricLine(min*60_000L + sec*1_000L + ms, lyric)
            }
        }
        return out.sortedBy { it.timeMs }
    }

    private fun fetch(title: String, artist: String, durationMs: Long): List<SyncedLyricLine> {
        if (artist.isBlank()) return emptyList()
        val et = URLEncoder.encode(title, "UTF-8")
        val ea = URLEncoder.encode(artist, "UTF-8")
        val duration = if (durationMs > 2_000L) "&duration=${durationMs/1000L}" else ""
        val exact = request("https://lrclib.net/api/get?track_name=$et&artist_name=$ea$duration")
        if (!exact.isNullOrBlank()) {
            val parsed = runCatching { parseLrc(JSONObject(exact).optString("syncedLyrics")) }.getOrDefault(emptyList())
            if (parsed.isNotEmpty()) return parsed
        }
        val query = URLEncoder.encode("$title $artist", "UTF-8")
        val result = request("https://lrclib.net/api/search?q=$query") ?: return emptyList()
        return runCatching {
            val arr = JSONArray(result)
            var best = emptyList<SyncedLyricLine>(); var bestDiff = Long.MAX_VALUE
            for (i in 0 until arr.length()) {
                val item = arr.optJSONObject(i) ?: continue
                val parsed = parseLrc(item.optString("syncedLyrics"))
                if (parsed.isEmpty()) continue
                val itemDuration = (item.optDouble("duration",0.0)*1000).toLong()
                val diff = if (durationMs > 0L) kotlin.math.abs(itemDuration-durationMs) else 0L
                if (diff < bestDiff) { bestDiff = diff; best = parsed }
            }
            best
        }.getOrDefault(emptyList())
    }

    private fun request(url: String): String? {
        var connection: HttpURLConnection? = null
        return try {
            connection = (URL(url).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"; connectTimeout = 4000; readTimeout = 4000
                setRequestProperty("Accept","application/json")
                setRequestProperty("User-Agent","AlexSefer-DynamicIsland/1.0")
            }
            if (connection.responseCode in 200..299) connection.inputStream.bufferedReader().use { it.readText() } else null
        } catch (_: Exception) { null } finally { connection?.disconnect() }
    }
}
