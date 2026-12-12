package com.example.truemusic.data

import android.content.SharedPreferences
import org.json.JSONObject
import java.util.Calendar
import kotlin.math.exp

/**
 * On-device behavioral personalization engine for Smart Mix, Smooth Flow, On Repeat, and Rediscover.
 */
class UserTasteEngine(private val prefs: SharedPreferences) {
    private data class Stats(
        var plays: Int = 0,
        var completes: Int = 0,
        var skips: Int = 0,
        var lastPlayedMs: Long = 0L,
        var todHits: MutableMap<String, Int> = mutableMapOf()
    )

    private val map = mutableMapOf<String, Stats>()

    init {
        load()
    }

    private fun todBucket(): String {
        val hr = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
        return when (hr) {
            in 6..11 -> "morning"
            in 12..16 -> "afternoon"
            in 17..21 -> "evening"
            else -> "night"
        }
    }

    @Synchronized
    private fun load() {
        val raw = prefs.getString("taste_stats_json", null) ?: return
        runCatching {
            val root = JSONObject(raw)
            root.keys().forEach { id ->
                val o = root.getJSONObject(id)
                val tod = mutableMapOf<String, Int>()
                o.optJSONObject("tod")?.let { tObj ->
                    tObj.keys().forEach { k -> tod[k] = tObj.optInt(k, 0) }
                }
                map[id] = Stats(
                    plays = o.optInt("p", 0),
                    completes = o.optInt("c", 0),
                    skips = o.optInt("s", 0),
                    lastPlayedMs = o.optLong("lp", 0L),
                    todHits = tod
                )
            }
        }
    }

    @Synchronized
    private fun save() {
        val root = JSONObject()
        map.entries.take(800).forEach { (id, st) ->
            val o = JSONObject()
                .put("p", st.plays)
                .put("c", st.completes)
                .put("s", st.skips)
                .put("lp", st.lastPlayedMs)
            val tObj = JSONObject()
            st.todHits.forEach { (k, v) -> tObj.put(k, v) }
            o.put("tod", tObj)
            root.put(id, o)
        }
        prefs.edit().putString("taste_stats_json", root.toString()).apply()
    }

    fun recordPlay(trackId: String) {
        val st = map.getOrPut(trackId) { Stats() }
        st.plays++
        st.lastPlayedMs = System.currentTimeMillis()
        val b = todBucket()
        st.todHits[b] = (st.todHits[b] ?: 0) + 1
        save()
    }

    fun recordComplete(trackId: String) {
        val st = map.getOrPut(trackId) { Stats() }
        st.completes++
        save()
    }

    fun recordSkip(trackId: String) {
        val st = map.getOrPut(trackId) { Stats() }
        st.skips++
        save()
    }

    fun smartMix(tracks: List<Track>, limit: Int = 20): List<Track> {
        if (tracks.isEmpty()) return emptyList()
        val now = System.currentTimeMillis()
        val bucket = todBucket()
        // Precompute scores once per track so TimSort comparator is strictly transitive
        return tracks.map { t ->
            val st = map[t.id]
            val plays = st?.plays ?: 0
            val completes = st?.completes ?: 0
            val skips = st?.skips ?: 0
            val compRate = if (plays > 0) completes.toDouble() / plays else 0.5
            val todScore = (st?.todHits?.get(bucket) ?: 0) * 0.6
            val likedBonus = if (t.starred) 1.0 else 0.0
            val skipPenalty = skips * 0.9
            val hoursAgo = if (st != null && st.lastPlayedMs > 0L) (now - st.lastPlayedMs) / 3_600_000.0 else 999.0
            val cooldown = if (hoursAgo < 6.0) 2.5 * exp(-hoursAgo / 3.0) else 0.0
            val score = (1.5 * compRate) + (0.4 * todScore) + likedBonus - skipPenalty - cooldown + (Math.random() * 0.35)
            t to score
        }.sortedByDescending { it.second }.take(limit).map { it.first }
    }

    fun smoothFlowOrder(tracks: List<Track>): List<Track> {
        if (tracks.size <= 2) return tracks
        val remaining = tracks.toMutableList()
        val result = mutableListOf<Track>()
        result.add(remaining.removeAt(0))
        while (remaining.isNotEmpty()) {
            val prev = result.last()
            val prevArtist = prev.artist.lowercase()
            val candidates = remaining.filter { it.artist.lowercase() != prevArtist }.ifEmpty { remaining }
            val next = candidates.minByOrNull { cand ->
                val albumBonus = if (cand.album == prev.album) -30 else 0
                val durDiff = kotlin.math.abs(cand.durationSec - prev.durationSec)
                albumBonus + durDiff
            } ?: remaining.first()
            remaining.remove(next)
            result.add(next)
        }
        return result
    }

    fun onRepeat(tracks: List<Track>, limit: Int = 12): List<Track> {
        val now = System.currentTimeMillis()
        val sevenDaysMs = 7L * 24 * 3600 * 1000
        return tracks.filter { (map[it.id]?.plays ?: 0) >= 2 && (now - (map[it.id]?.lastPlayedMs ?: 0L)) < sevenDaysMs }
            .sortedByDescending { map[it.id]?.plays ?: 0 }
            .take(limit)
    }

    fun rediscover(tracks: List<Track>, limit: Int = 12): List<Track> {
        val now = System.currentTimeMillis()
        val fourteenDaysMs = 14L * 24 * 3600 * 1000
        return tracks.filter {
            val st = map[it.id] ?: return@filter false
            st.completes >= 1 && st.lastPlayedMs > 0L && (now - st.lastPlayedMs) > fourteenDaysMs
        }.sortedByDescending { map[it.id]?.completes ?: 0 }
            .take(limit)
    }

    fun noSkipBangers(tracks: List<Track>, limit: Int = 15): List<Track> {
        return tracks.filter {
            val st = map[it.id] ?: return@filter false
            st.plays >= 2 && st.skips == 0 && st.completes >= 1
        }.sortedByDescending { map[it.id]?.completes ?: 0 }.take(limit)
    }

    fun unheardGems(tracks: List<Track>, limit: Int = 15): List<Track> {
        return tracks.filter { (map[it.id]?.plays ?: 0) == 0 }.shuffled().take(limit)
    }

    data class StatsSummary(
        val totalPlays: Int,
        val totalCompletes: Int,
        val totalSkips: Int,
        val peakHourLabel: String,
        val topArtists: List<Pair<String, Int>>,
        val topTracks: List<Pair<Track, Int>>
    )

    fun getStatsSummary(tracks: List<Track>): StatsSummary {
        var plays = 0
        var completes = 0
        var skips = 0
        val bucketTotals = mutableMapOf<String, Int>()
        map.values.forEach { st ->
            plays += st.plays
            completes += st.completes
            skips += st.skips
            st.todHits.forEach { (b, c) -> bucketTotals[b] = (bucketTotals[b] ?: 0) + c }
        }
        val peakB = bucketTotals.maxByOrNull { it.value }?.key ?: ""
        val peakLabel = when (peakB) {
            "0" -> "Late Night (12 AM – 6 AM)"
            "1" -> "Morning (6 AM – 12 PM)"
            "2" -> "Afternoon (12 PM – 6 PM)"
            "3" -> "Evening (6 PM – 12 AM)"
            else -> "Not enough data yet"
        }
        val byId = tracks.associateBy { it.id }
        val topTracks = map.entries
            .mapNotNull { (id, st) -> byId[id]?.let { it to st.plays } }
            .sortedByDescending { it.second }
            .take(5)
        val artistCounts = mutableMapOf<String, Int>()
        map.forEach { (id, st) ->
            val a = byId[id]?.artist?.substringBefore(",")?.trim()
            if (!a.isNullOrBlank()) artistCounts[a] = (artistCounts[a] ?: 0) + st.plays
        }
        val topArtists = artistCounts.entries.sortedByDescending { it.value }.take(5).map { it.key to it.value }
        return StatsSummary(plays, completes, skips, peakLabel, topArtists, topTracks)
    }
}
