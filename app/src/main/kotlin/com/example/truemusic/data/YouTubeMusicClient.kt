package com.example.truemusic.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.security.MessageDigest
import java.util.concurrent.TimeUnit

class YouTubeMusicClient(
    @Volatile var cookie: String = "",
    @Volatile var accountName: String = ""
) {
    private val http = OkHttpClient.Builder()
        .connectTimeout(8, TimeUnit.SECONDS)
        .readTimeout(20, TimeUnit.SECONDS)
        .build()

    val isConnected: Boolean get() = extractSapisid(cookie).isNotBlank()

    fun updateAuth(newCookie: String, name: String = "") {
        val cookieMap = linkedMapOf<String, String>()
        newCookie.split(';').forEach { part ->
            val idx = part.indexOf('=')
            if (idx > 0) {
                val k = part.substring(0, idx).trim()
                val v = part.substring(idx + 1).trim()
                if (k.isNotBlank() && v.isNotBlank()) cookieMap[k] = v
            }
        }
        cookie = cookieMap.entries.joinToString("; ") { "${it.key}=${it.value}" }
        if (name.isNotBlank()) accountName = name
    }

    private fun extractSapisid(raw: String): String {
        if (raw.isBlank()) return ""
        val parts = raw.split(';').map { it.trim() }
        for (key in listOf("__Secure-3PAPISID=", "SAPISID=", "__Secure-1PAPISID=")) {
            parts.firstOrNull { it.startsWith(key) }?.let {
                return it.substringAfter('=').trim()
            }
        }
        return ""
    }

    private fun sapisidHashHeader(): String? {
        val sid = extractSapisid(cookie)
        if (sid.isBlank()) return null
        val ts = System.currentTimeMillis() / 1000L
        val digest = MessageDigest.getInstance("SHA-1")
            .digest("$ts $sid https://music.youtube.com".toByteArray())
            .joinToString("") { "%02x".format(it) }
        return "SAPISIDHASH ${ts}_$digest"
    }

    private fun webContext(): JSONObject = JSONObject().put(
        "client",
        JSONObject()
            .put("clientName", "WEB_REMIX")
            .put("clientVersion", "1.20250101.01.00")
            .put("hl", "en")
            .put("gl", "IN")
    )

    private suspend fun postInnerTube(endpoint: String, body: JSONObject, auth: Boolean = true): JSONObject =
        withContext(Dispatchers.IO) {
            fun buildReq(useAuth: Boolean): Request {
                val reqB = Request.Builder()
                    .url("https://music.youtube.com/youtubei/v1/$endpoint?prettyPrint=false")
                    .header("Content-Type", "application/json")
                    .header("Origin", "https://music.youtube.com")
                    .header("Referer", "https://music.youtube.com/")
                    .header("X-Origin", "https://music.youtube.com")
                    .header("User-Agent", "Mozilla/5.0 (Linux; Android 15; Pixel 8a) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Mobile Safari/537.36")
                    .post(body.toString().toRequestBody("application/json".toMediaType()))
                if (useAuth && cookie.isNotBlank()) {
                    reqB.header("Cookie", cookie)
                    reqB.header("X-Goog-AuthUser", "0")
                    sapisidHashHeader()?.let { reqB.header("Authorization", it) }
                }
                return reqB.build()
            }
            val useAuth = auth && cookie.isNotBlank()
            http.newCall(buildReq(useAuth)).execute().use { resp ->
                if ((resp.code == 401 || resp.code == 403) && useAuth) {
                    resp.close()
                    http.newCall(buildReq(false)).execute().use { guestResp ->
                        val gText = guestResp.body?.string().orEmpty()
                        if (!guestResp.isSuccessful) throw IllegalStateException("YTM HTTP ${guestResp.code}")
                        return@withContext JSONObject(gText)
                    }
                }
                val text = resp.body?.string().orEmpty()
                if (!resp.isSuccessful) throw IllegalStateException("YTM HTTP ${resp.code}")
                JSONObject(text)
            }
        }

    data class YtmShelf(
        val title: String,
        val tracks: List<Track>
    )

    suspend fun fetchHomeShelves(): List<YtmShelf> {
        val shelves = mutableListOf<YtmShelf>()
        for (browseId in listOf("FEmusic_home", "FEmusic_explore")) {
            runCatching {
                val payload = JSONObject()
                    .put("context", webContext())
                    .put("browseId", browseId)
                val root = postInnerTube("browse", payload, auth = isConnected)
                extractShelvesFromTree(root, shelves)
            }
        }
        return shelves.filter { it.tracks.isNotEmpty() }.distinctBy { it.title }
    }

    private fun extractShelvesFromTree(node: Any?, out: MutableList<YtmShelf>) {
        when (node) {
            is JSONObject -> {
                val carousel = node.optJSONObject("musicCarouselShelfRenderer")
                if (carousel != null) {
                    val header = carousel.optJSONObject("header")
                        ?.optJSONObject("musicCarouselShelfBasicHeaderRenderer")
                        ?.optJSONObject("title")
                        ?.optJSONArray("runs")
                        ?.optJSONObject(0)
                        ?.optString("text")
                        .orEmpty()
                    val tracks = extractTracksFromTree(carousel.optJSONArray("contents")).distinctBy { it.id }
                    if (header.isNotBlank() && tracks.isNotEmpty()) {
                        out.add(YtmShelf(header, tracks))
                    }
                    return
                }
                val shelf = node.optJSONObject("musicShelfRenderer")
                if (shelf != null) {
                    val header = shelf.optJSONObject("title")
                        ?.optJSONArray("runs")
                        ?.optJSONObject(0)
                        ?.optString("text")
                        .orEmpty()
                    val tracks = extractTracksFromTree(shelf.optJSONArray("contents")).distinctBy { it.id }
                    if (header.isNotBlank() && tracks.isNotEmpty()) {
                        out.add(YtmShelf(header, tracks))
                    }
                    return
                }
                val keys = node.keys()
                while (keys.hasNext()) {
                    extractShelvesFromTree(node.opt(keys.next()), out)
                }
            }
            is JSONArray -> {
                for (i in 0 until node.length()) {
                    extractShelvesFromTree(node.opt(i), out)
                }
            }
        }
    }

    suspend fun searchSongs(query: String): List<Track> {
        if (query.isBlank()) return emptyList()
        val payload = JSONObject()
            .put("context", webContext())
            .put("query", query)
            .put("params", "EgWKAQIIAWoKEAMQBBAJEAoQBQ%3D%3D")
        val root = postInnerTube("search", payload, auth = isConnected)
        return extractTracksFromTree(root).distinctBy { it.id }
    }

    suspend fun fetchLikedSongs(): List<Track> {
        if (!isConnected) return emptyList()
        val payload = JSONObject()
            .put("context", webContext())
            .put("browseId", "FEmusic_liked_videos")
        val root = postInnerTube("browse", payload, auth = true)
        return extractTracksFromTree(root).map { it.copy(starred = true) }.distinctBy { it.id }
    }

    suspend fun resolveStreamUrl(videoId: String): String? = withContext(Dispatchers.IO) {
        val cleanId = videoId.removePrefix("ytm:")
        val clients = listOf(
            "ANDROID_MUSIC" to "7.29.52",
            "IOS_MUSIC" to "7.29.51"
        )
        for ((cName, cVer) in clients) {
            try {
                val payload = JSONObject()
                    .put(
                        "context",
                        JSONObject().put(
                            "client",
                            JSONObject()
                                .put("clientName", cName)
                                .put("clientVersion", cVer)
                                .put("hl", "en")
                                .put("gl", "IN")
                        )
                    )
                    .put("videoId", cleanId)
                val reqB = Request.Builder()
                    .url("https://music.youtube.com/youtubei/v1/player?prettyPrint=false")
                    .header("Content-Type", "application/json")
                    .header("User-Agent", "com.google.android.apps.youtube.music/$cVer (Linux; U; Android 15)")
                    .post(payload.toString().toRequestBody("application/json".toMediaType()))
                if (cookie.isNotBlank()) {
                    reqB.header("Cookie", cookie)
                    sapisidHashHeader()?.let { reqB.header("Authorization", it) }
                }
                http.newCall(reqB.build()).execute().use { resp ->
                    if (!resp.isSuccessful) return@use
                    val root = JSONObject(resp.body?.string().orEmpty())
                    val streaming = root.optJSONObject("streamingData") ?: return@use
                    val formats = streaming.optJSONArray("adaptiveFormats") ?: JSONArray()
                    var bestUrl: String? = null
                    var bestBitrate = -1
                    for (i in 0 until formats.length()) {
                        val f = formats.getJSONObject(i)
                        val mime = f.optString("mimeType")
                        val url = f.optString("url")
                        if (mime.startsWith("audio/") && url.isNotBlank()) {
                            val br = f.optInt("bitrate", 0)
                            val preferMp4Bonus = if (mime.contains("mp4")) 50000 else 0
                            if (br + preferMp4Bonus > bestBitrate) {
                                bestBitrate = br + preferMp4Bonus
                                bestUrl = url
                            }
                        }
                    }
                    if (bestUrl != null) return@withContext bestUrl
                }
            } catch (_: Exception) {}
        }
        null
    }

    private fun extractTracksFromTree(node: Any?): List<Track> {
        val out = mutableListOf<Track>()
        when (node) {
            is JSONObject -> {
                node.optJSONObject("musicResponsiveListItemRenderer")?.let { item ->
                    parseResponsiveItem(item)?.let { out.add(it) }
                }
                node.optJSONObject("musicTwoRowItemRenderer")?.let { item ->
                    parseTwoRowItem(item)?.let { out.add(it) }
                }
                val keys = node.keys()
                while (keys.hasNext()) {
                    val k = keys.next()
                    if (k != "musicResponsiveListItemRenderer" && k != "musicTwoRowItemRenderer") {
                        out.addAll(extractTracksFromTree(node.opt(k)))
                    }
                }
            }
            is JSONArray -> {
                for (i in 0 until node.length()) {
                    out.addAll(extractTracksFromTree(node.opt(i)))
                }
            }
        }
        return out
    }

    private fun parseResponsiveItem(item: JSONObject): Track? {
        var videoId = item.optJSONObject("playlistItemData")?.optString("videoId").orEmpty()
        if (videoId.isBlank()) {
            videoId = item.optJSONObject("overlay")
                ?.optJSONObject("musicItemThumbnailOverlayRenderer")
                ?.optJSONObject("content")
                ?.optJSONObject("musicPlayButtonRenderer")
                ?.optJSONObject("playNavigationEndpoint")
                ?.optJSONObject("watchEndpoint")
                ?.optString("videoId").orEmpty()
        }
        if (videoId.isBlank()) return null

        val flex = item.optJSONArray("flexColumns") ?: return null
        val title = readRuns(flex.optJSONObject(0)) ?: return null
        val subRuns = flex.optJSONObject(1)
            ?.optJSONObject("musicResponsiveListItemFlexColumnRenderer")
            ?.optJSONObject("text")
            ?.optJSONArray("runs")
        val subTexts = buildList {
            if (subRuns != null) {
                for (i in 0 until subRuns.length()) {
                    val t = subRuns.optJSONObject(i)?.optString("text")?.trim().orEmpty()
                    if (t.isNotBlank() && t != "•" && !t.equals("Song", true) && !t.equals("Video", true)) {
                        add(t)
                    }
                }
            }
        }
        val artist = subTexts.firstOrNull() ?: "YouTube Music"
        val durText = subTexts.lastOrNull { it.contains(":") }
        val durationSec = durText?.let { parseDurationSec(it) } ?: 0
        val album = subTexts.getOrNull(1)?.takeIf { !it.contains(":") } ?: "YouTube Music"

        val thumbs = item.optJSONObject("thumbnail")
            ?.optJSONObject("musicThumbnailRenderer")
            ?.optJSONObject("thumbnail")
            ?.optJSONArray("thumbnails")
        val rawThumb = thumbs?.optJSONObject(thumbs.length() - 1)?.optString("url")
            ?.replace(Regex("=w\\d+-h\\d+"), "=w1080-h1080")
            ?.takeIf { it.isNotBlank() }

        return Track(
            id = "ytm:$videoId",
            title = title,
            artist = artist,
            album = album,
            coverArt = rawThumb,
            durationSec = durationSec,
            starred = false
        )
    }

    private fun parseTwoRowItem(item: JSONObject): Track? {
        val nav = item.optJSONObject("navigationEndpoint")
        val overlayEp = item.optJSONObject("thumbnailOverlay")
            ?.optJSONObject("musicItemThumbnailOverlayRenderer")
            ?.optJSONObject("content")
            ?.optJSONObject("musicPlayButtonRenderer")
            ?.optJSONObject("playNavigationEndpoint")
        val videoId = nav?.optJSONObject("watchEndpoint")?.optString("videoId")?.takeIf { it.isNotBlank() }
            ?: overlayEp?.optJSONObject("watchEndpoint")?.optString("videoId")?.takeIf { it.isNotBlank() }
            ?: return null

        val title = item.optJSONObject("title")?.optJSONArray("runs")?.optJSONObject(0)?.optString("text")?.trim()
            ?.takeIf { it.isNotBlank() } ?: return null
        val subRuns = item.optJSONObject("subtitle")?.optJSONArray("runs")
        val subTexts = buildList {
            if (subRuns != null) {
                for (i in 0 until subRuns.length()) {
                    val t = subRuns.optJSONObject(i)?.optString("text")?.trim().orEmpty()
                    if (t.isNotBlank() && t != "•" && !t.equals("Song", true) && !t.equals("Video", true)) add(t)
                }
            }
        }
        val artist = subTexts.firstOrNull() ?: "YouTube Music"
        val thumbs = item.optJSONObject("thumbnailRenderer")
            ?.optJSONObject("musicThumbnailRenderer")
            ?.optJSONObject("thumbnail")
            ?.optJSONArray("thumbnails")
        val rawThumb = thumbs?.optJSONObject((thumbs.length() - 1).coerceAtLeast(0))?.optString("url")
            ?.takeIf { it.isNotBlank() }
        return Track(
            id = "ytm:$videoId",
            title = title,
            artist = artist,
            album = "YouTube Music",
            coverArt = rawThumb,
            durationSec = 0,
            starred = false
        )
    }

    private fun readRuns(col: JSONObject?): String? {
        val runs = col?.optJSONObject("musicResponsiveListItemFlexColumnRenderer")
            ?.optJSONObject("text")
            ?.optJSONArray("runs") ?: return null
        val sb = StringBuilder()
        for (i in 0 until runs.length()) {
            sb.append(runs.optJSONObject(i)?.optString("text").orEmpty())
        }
        return sb.toString().trim().takeIf { it.isNotBlank() }
    }

    private fun parseDurationSec(text: String): Int {
        val parts = text.split(':').mapNotNull { it.trim().toIntOrNull() }
        return when (parts.size) {
            2 -> parts[0] * 60 + parts[1]
            3 -> parts[0] * 3600 + parts[1] * 60 + parts[2]
            else -> 0
        }
    }

    suspend fun fetchSponsorBlockSegments(trackId: String): List<Pair<Long, Long>> = withContext(Dispatchers.IO) {
        val vid = trackId.removePrefix("ytm:").trim()
        if (vid.isBlank() || trackId == vid) return@withContext emptyList()
        runCatching {
            val url = "https://sponsor.ajay.app/api/skipSegments?videoID=$vid&categories=[%22music_offtopic%22,%22sponsor%22,%22intro%22,%22outro%22]"
            val req = Request.Builder().url(url).build()
            http.newCall(req).execute().use { r ->
                if (!r.isSuccessful) return@use emptyList()
                val arr = JSONArray(r.body?.string().orEmpty())
                buildList {
                    for (i in 0 until arr.length()) {
                        val seg = arr.getJSONObject(i).optJSONArray("segment") ?: continue
                        if (seg.length() >= 2) {
                            val startMs = (seg.getDouble(0) * 1000.0).toLong()
                            val endMs = (seg.getDouble(1) * 1000.0).toLong()
                            if (endMs > startMs + 500L) add(startMs to endMs)
                        }
                    }
                }
            }
        }.getOrDefault(emptyList())
    }
}
