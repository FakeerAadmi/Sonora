package com.example.truemusic.data

import android.net.Uri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.net.URLEncoder
import java.util.concurrent.TimeUnit
import kotlin.math.abs

class NavidromeClient(private var config: ServerConfig) {
    private val http = OkHttpClient.Builder()
        .connectTimeout(2500, TimeUnit.MILLISECONDS)
        .readTimeout(15, TimeUnit.SECONDS)
        .build()

    @Volatile
    var activeBaseUrl: String = config.url.trimEnd('/')
        private set

    @Volatile
    var networkMode: String = "Auto"

    fun updateConfig(newConfig: ServerConfig) {
        config = newConfig
        activeBaseUrl = newConfig.url.trimEnd('/')
    }

    private fun enc(v: String): String = URLEncoder.encode(v, "UTF-8")

    fun buildRestUrl(endpoint: String, params: Map<String, String> = emptyMap(), base: String = activeBaseUrl): String {
        val sb = StringBuilder("$base/rest/$endpoint?u=${enc(config.username)}&p=${enc(config.password)}&v=1.16.1&c=TrueMusicAndroid&f=json")
        params.forEach { (k, v) -> sb.append("&${enc(k)}=${enc(v)}") }
        return sb.toString()
    }

    fun coverUrl(id: String?, size: Int = 1200): String? {
        if (id.isNullOrBlank()) return null
        if (id.startsWith("http://") || id.startsWith("https://")) return id
        return buildRestUrl("getCoverArt", mapOf("id" to id, "size" to size.toString()))
    }

    fun streamUrl(id: String, maxBitRateKbps: Int = 0): String {
        val params = mutableMapOf("id" to id)
        if (maxBitRateKbps > 0) params["maxBitRate"] = maxBitRateKbps.toString()
        return buildRestUrl("stream", params)
    }

    suspend fun scrobble(trackId: String) {
        if (trackId.startsWith("ytm:") || trackId.startsWith("missing:")) return
        runCatching { callSubsonic("scrobble", mapOf("id" to trackId, "submission" to "true")) }
    }

    private suspend fun callSubsonic(endpoint: String, params: Map<String, String> = emptyMap()): JSONObject =
        withContext(Dispatchers.IO) {
            if (networkMode == "Offline-Only") throw IllegalStateException("Offline-Only mode enabled")
            val candidates = when (networkMode) {
                "Tailscale Only" -> listOf(config.url.trimEnd('/'))
                "LAN First" -> listOf("http://192.168.10.101:4535", config.fallbackUrl.trimEnd('/'), config.url.trimEnd('/'))
                else -> listOf(
                    activeBaseUrl,
                    "http://192.168.10.101:4535",
                    config.fallbackUrl.trimEnd('/'),
                    config.url.trimEnd('/')
                )
            }.distinct()
            var lastErr: Exception? = null
            for (base in candidates) {
                if (base.isBlank()) continue
                try {
                    val req = Request.Builder().url(buildRestUrl(endpoint, params, base)).build()
                    http.newCall(req).execute().use { resp ->
                        val body = resp.body?.string().orEmpty()
                        if (!resp.isSuccessful) throw IllegalStateException("HTTP ${resp.code}")
                        val root = JSONObject(body).getJSONObject("subsonic-response")
                        if (root.optString("status") != "ok") {
                            val msg = root.optJSONObject("error")?.optString("message") ?: "Auth failed"
                            throw IllegalStateException(msg)
                        }
                        activeBaseUrl = base
                        return@withContext root
                    }
                } catch (e: Exception) {
                    lastErr = e
                    if (e.message?.contains("Wrong username or password", ignoreCase = true) == true) throw e
                }
            }
            throw (lastErr ?: IllegalStateException("Unable to reach server"))
        }

    suspend fun ping(): Boolean {
        callSubsonic("ping")
        return true
    }

    suspend fun fetchAllSongs(): List<Track> {
        val sr = callSubsonic("search3", mapOf("query" to "", "songCount" to "1000", "albumCount" to "0", "artistCount" to "0"))
        val arr = sr.optJSONObject("searchResult3")?.optJSONArray("song") ?: return emptyList()
        return parseTracks(arr)
    }

    suspend fun fetchAlbums(type: String = "alphabeticalByName", size: Int = 500): List<Album> {
        val sr = callSubsonic("getAlbumList2", mapOf("type" to type, "size" to size.toString()))
        val arr = sr.optJSONObject("albumList2")?.optJSONArray("album") ?: return emptyList()
        return buildList {
            for (i in 0 until arr.length()) {
                val o = arr.getJSONObject(i)
                add(
                    Album(
                        id = o.optString("id"),
                        name = o.optString("name", o.optString("title", "Album")),
                        artist = o.optString("artist", "Various"),
                        coverArt = o.optString("coverArt").takeIf { it.isNotBlank() },
                        songCount = o.optInt("songCount", 0)
                    )
                )
            }
        }
    }

    suspend fun fetchArtists(): List<Artist> {
        val sr = callSubsonic("getArtists")
        val indices = sr.optJSONObject("artists")?.optJSONArray("index") ?: return emptyList()
        return buildList {
            for (i in 0 until indices.length()) {
                val arts = indices.getJSONObject(i).optJSONArray("artist") ?: continue
                for (j in 0 until arts.length()) {
                    val o = arts.getJSONObject(j)
                    add(Artist(o.optString("id"), o.optString("name"), o.optInt("albumCount", 0)))
                }
            }
        }
    }

    suspend fun fetchPlaylists(): List<Playlist> {
        val sr = callSubsonic("getPlaylists")
        val arr = sr.optJSONObject("playlists")?.optJSONArray("playlist") ?: return emptyList()
        return buildList {
            for (i in 0 until arr.length()) {
                val o = arr.getJSONObject(i)
                add(
                    Playlist(
                        id = o.optString("id"),
                        name = o.optString("name", "Playlist"),
                        songCount = o.optInt("songCount", 0),
                        coverArt = o.optString("coverArt").takeIf { it.isNotBlank() }
                    )
                )
            }
        }
    }

    suspend fun fetchPlaylistTracks(playlistId: String): List<Track> {
        val sr = callSubsonic("getPlaylist", mapOf("id" to playlistId))
        val arr = sr.optJSONObject("playlist")?.optJSONArray("entry") ?: return emptyList()
        return parseTracks(arr)
    }

    suspend fun createPlaylist(name: String, songId: String?) {
        val params = mutableMapOf("name" to name)
        if (songId != null) params["songId"] = songId
        callSubsonic("createPlaylist", params)
    }

    suspend fun addToPlaylist(playlistId: String, songId: String) {
        callSubsonic("updatePlaylist", mapOf("playlistId" to playlistId, "songIdToAdd" to songId))
    }

    suspend fun fetchFavorites(): List<Track> {
        val sr = callSubsonic("getStarred2")
        val arr = sr.optJSONObject("starred2")?.optJSONArray("song") ?: return emptyList()
        return parseTracks(arr)
    }

    suspend fun fetchAlbumTracks(albumId: String): List<Track> {
        val sr = callSubsonic("getAlbum", mapOf("id" to albumId))
        val arr = sr.optJSONObject("album")?.optJSONArray("song") ?: return emptyList()
        return parseTracks(arr)
    }

    suspend fun toggleStar(trackId: String, currentlyStarred: Boolean) {
        callSubsonic(if (currentlyStarred) "unstar" else "star", mapOf("id" to trackId))
    }

    suspend fun downloadTrack(track: Track, destDir: File, maxBitRateKbps: Int = 0): File = withContext(Dispatchers.IO) {
        if (!destDir.exists()) destDir.mkdirs()
        val out = File(destDir, "${track.id}.m4a")
        val tmp = File(destDir, "${track.id}.tmp")
        val req = Request.Builder().url(streamUrl(track.id, maxBitRateKbps)).build()
        http.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) throw IllegalStateException("Download failed: HTTP ${resp.code}")
            resp.body!!.byteStream().use { input ->
                tmp.outputStream().use { output -> input.copyTo(output) }
            }
        }
        tmp.renameTo(out)
        out
    }

    private fun parseTracks(arr: JSONArray): List<Track> = buildList {
        for (i in 0 until arr.length()) {
            val o = arr.getJSONObject(i)
            add(
                Track(
                    id = o.optString("id"),
                    title = o.optString("title", "Unknown Track"),
                    artist = o.optString("artist", "Unknown Artist"),
                    album = o.optString("album", ""),
                    albumId = o.optString("albumId").takeIf { it.isNotBlank() },
                    artistId = o.optString("artistId").takeIf { it.isNotBlank() },
                    coverArt = o.optString("coverArt").takeIf { it.isNotBlank() },
                    durationSec = o.optInt("duration", 0),
                    starred = o.has("starred") && !o.isNull("starred"),
                    created = o.optString("created", "")
                )
            )
        }
    }

    /* LRCLIB Live Lyrics */
    suspend fun fetchLyrics(track: Track): List<LyricChoice> = withContext(Dispatchers.IO) {
        val rawTitle = track.title.trim()
        val cleanTitle = rawTitle.replace(Regex("\\(.*?\\)|\\[.*?\\]"), "").trim().ifBlank { rawTitle }
        val firstArtist = track.artist.split(',', '&').firstOrNull()?.trim().orEmpty()
        val dur = track.durationSec

        val choices = mutableListOf<LyricChoice>()
        try {
            val url = Uri.parse("https://lrclib.net/api/get").buildUpon()
                .appendQueryParameter("track_name", rawTitle)
                .appendQueryParameter("artist_name", firstArtist)
                .apply { if (dur > 0) appendQueryParameter("duration", dur.toString()) }
                .build().toString()
            http.newCall(Request.Builder().url(url).build()).execute().use { r ->
                if (r.isSuccessful) {
                    val o = JSONObject(r.body?.string().orEmpty())
                    val s = o.optString("syncedLyrics").takeIf { it.isNotBlank() }
                    val p = o.optString("plainLyrics").takeIf { it.isNotBlank() }
                    if (s != null || p != null) {
                        choices.add(LyricChoice(o.optString("trackName", rawTitle), o.optString("artistName", firstArtist), o.optString("albumName"), o.optInt("duration"), s, p))
                    }
                }
            }
        } catch (_: Exception) {}

        try {
            val url = Uri.parse("https://lrclib.net/api/search").buildUpon()
                .appendQueryParameter("q", "$cleanTitle $firstArtist".trim())
                .build().toString()
            http.newCall(Request.Builder().url(url).build()).execute().use { r ->
                if (r.isSuccessful) {
                    val arr = JSONArray(r.body?.string().orEmpty())
                    val extra = mutableListOf<LyricChoice>()
                    for (i in 0 until arr.length()) {
                        val o = arr.getJSONObject(i)
                        val s = o.optString("syncedLyrics").takeIf { it.isNotBlank() }
                        val p = o.optString("plainLyrics").takeIf { it.isNotBlank() }
                        if (s != null || p != null) {
                            extra.add(LyricChoice(o.optString("trackName", o.optString("name")), o.optString("artistName"), o.optString("albumName"), o.optInt("duration"), s, p))
                        }
                    }
                    extra.sortBy { c ->
                        val diff = if (dur > 0 && c.durationSec > 0) abs(c.durationSec - dur) else 999
                        diff + if (c.syncedLyrics != null) 0 else 20
                    }
                    choices.addAll(extra.take(10))
                }
            }
        } catch (_: Exception) {}
        choices.distinctBy { "${it.name}|${it.durationSec}|${it.syncedLyrics?.take(20)}" }
    }

    /* Cross-Device Sync API */
    suspend fun pushSync(deviceId: String, deviceName: String, playing: Boolean, positionSec: Double, track: Track?, queueIds: List<String>, idx: Int) =
        withContext(Dispatchers.IO) {
            try {
                val payload = JSONObject().apply {
                    put("device_id", deviceId)
                    put("device_name", deviceName)
                    put("playing", playing)
                    put("position", positionSec)
                    put("idx", idx)
                    put("queue_ids", JSONArray(queueIds.take(80)))
                    if (track != null) {
                        put("track", JSONObject().apply {
                            put("id", track.id)
                            put("title", track.title)
                            put("artist", track.artist)
                            put("album", track.album)
                            put("coverArt", track.coverArt)
                            put("duration", track.durationSec)
                        })
                    } else {
                        put("track", JSONObject.NULL)
                    }
                }
                val req = Request.Builder()
                    .url("$activeBaseUrl/api/sync")
                    .post(payload.toString().toRequestBody("application/json".toMediaType()))
                    .build()
                http.newCall(req).execute().close()
            } catch (_: Exception) {}
        }

    suspend fun pollSync(deviceId: String): Pair<List<SyncDevice>, List<String>> = withContext(Dispatchers.IO) {
        try {
            val req = Request.Builder().url("$activeBaseUrl/api/sync?device_id=${enc(deviceId)}").build()
            http.newCall(req).execute().use { r ->
                if (!r.isSuccessful) return@withContext emptyList<SyncDevice>() to emptyList()
                val obj = JSONObject(r.body?.string().orEmpty())
                val devsObj = obj.optJSONObject("devices") ?: JSONObject()
                val devs = mutableListOf<SyncDevice>()
                devsObj.keys().forEach { k ->
                    val d = devsObj.getJSONObject(k)
                    val tr = d.optJSONObject("track")
                    val qArr = d.optJSONArray("queue_ids")
                    val qIds = buildList {
                        if (qArr != null) for (i in 0 until qArr.length()) add(qArr.getString(i))
                    }
                    devs.add(
                        SyncDevice(
                            deviceId = d.optString("device_id", k),
                            deviceName = d.optString("device_name", "Device"),
                            playing = d.optBoolean("playing", false),
                            positionSec = d.optDouble("position", 0.0),
                            trackId = tr?.optString("id"),
                            trackTitle = tr?.optString("title"),
                            trackArtist = tr?.optString("artist"),
                            queueIds = qIds,
                            idx = d.optInt("idx", 0)
                        )
                    )
                }
                val cmdsArr = obj.optJSONArray("commands")
                val cmds = buildList {
                    if (cmdsArr != null) for (i in 0 until cmdsArr.length()) add(cmdsArr.getJSONObject(i).optString("action"))
                }
                devs to cmds
            }
        } catch (_: Exception) {
            emptyList<SyncDevice>() to emptyList()
        }
    }

    suspend fun sendCommand(targetDevice: String, action: String) = withContext(Dispatchers.IO) {
        try {
            val body = JSONObject().apply {
                put("target_device", targetDevice)
                put("action", action)
            }.toString().toRequestBody("application/json".toMediaType())
            http.newCall(Request.Builder().url("$activeBaseUrl/api/command").post(body).build()).execute().close()
        } catch (_: Exception) {}
    }

    suspend fun fetchSimilarSongs(trackId: String, count: Int = 15): List<Track> {
        if (trackId.startsWith("ytm:")) return emptyList()
        val sr = callSubsonic("getSimilarSongs2", mapOf("id" to trackId, "count" to count.toString()))
        val arr = sr.optJSONObject("similarSongs2")?.optJSONArray("song") ?: return emptyList()
        return parseTracks(arr)
    }

    suspend fun triggerScan(): Boolean {
        return try {
            callSubsonic("startScan")
            true
        } catch (_: Exception) {
            false
        }
    }

    suspend fun fetchTrackInsights(track: Track): TrackInsights = withContext(Dispatchers.IO) {
        var format = if (track.id.startsWith("ytm:")) "AAC / OPUS (InnerTube)" else "M4A"
        var bitrate = if (track.id.startsWith("ytm:")) 128 else 0
        var sampleRate = 44100
        var sizeBytes = 0L
        var year = 0
        var genre = ""
        var artistBio = ""
        val similar = mutableListOf<String>()
        val facts = mutableListOf<String>()

        if (!track.id.startsWith("ytm:")) {
            runCatching {
                val sObj = callSubsonic("getSong", mapOf("id" to track.id)).optJSONObject("song")
                if (sObj != null) {
                    format = sObj.optString("suffix", format).uppercase()
                    bitrate = sObj.optInt("bitRate", 0)
                    sampleRate = sObj.optInt("samplingRate", 44100)
                    sizeBytes = sObj.optLong("size", 0L)
                    year = sObj.optInt("year", 0)
                    genre = sObj.optString("genre", "")
                }
            }
            track.artistId?.let { aid ->
                runCatching {
                    val aInfo = callSubsonic("getArtistInfo2", mapOf("id" to aid)).optJSONObject("artistInfo2")
                    if (aInfo != null) {
                        val rawBio = aInfo.optString("biography", "")
                            .replace(Regex("<[^>]+>"), "")
                            .trim()
                        if (rawBio.isNotBlank()) artistBio = rawBio
                        val simArr = aInfo.optJSONArray("similarArtist")
                        if (simArr != null) {
                            for (i in 0 until simArr.length().coerceAtMost(6)) {
                                simArr.optJSONObject(i)?.optString("name")?.takeIf { it.isNotBlank() }?.let { similar.add(it) }
                            }
                        }
                    }
                }
            }
        }

        // Wikipedia REST API for track & artist "Did you know?" trivia
        val primaryArtist = track.artist.split(',', '&').firstOrNull()?.trim().orEmpty()
        val cleanTitle = track.title.replace(Regex("\\(.*?\\)|\\[.*?\\]"), "").trim()
        listOf(cleanTitle to "Track", primaryArtist to "Artist").forEach { (query, tag) ->
            if (query.isBlank()) return@forEach
            runCatching {
                val slug = enc(query.replace(" ", "_"))
                val req = Request.Builder()
                    .url("https://en.wikipedia.org/api/rest_v1/page/summary/$slug")
                    .header("User-Agent", "TrueMusicAndroid/1.3")
                    .build()
                http.newCall(req).execute().use { r ->
                    if (r.isSuccessful) {
                        val o = JSONObject(r.body?.string().orEmpty())
                        val type = o.optString("type")
                        val extract = o.optString("extract").trim()
                        if (type == "standard" && extract.isNotBlank()) {
                            if (tag == "Artist" && artistBio.isBlank()) {
                                artistBio = extract
                            } else {
                                facts.add("$tag Trivia: $extract")
                            }
                        }
                    }
                }
            }
        }

        // iTunes Search API for release date, genre & album notes
        runCatching {
            val q = enc("$cleanTitle $primaryArtist".trim())
            val req = Request.Builder().url("https://itunes.apple.com/search?term=$q&entity=song&limit=1").build()
            http.newCall(req).execute().use { r ->
                if (r.isSuccessful) {
                    val arr = JSONObject(r.body?.string().orEmpty()).optJSONArray("results")
                    if (arr != null && arr.length() > 0) {
                        val item = arr.getJSONObject(0)
                        val relDate = item.optString("releaseDate").take(10)
                        val itGenre = item.optString("primaryGenreName")
                        val colName = item.optString("collectionName")
                        if (genre.isBlank() && itGenre.isNotBlank()) genre = itGenre
                        if (year == 0 && relDate.length >= 4) year = relDate.take(4).toIntOrNull() ?: 0
                        if (relDate.isNotBlank()) {
                            facts.add("Released on $relDate" + if (colName.isNotBlank()) " as part of \"$colName\"." else ".")
                        }
                    }
                }
            }
        }

        TrackInsights(
            format = format,
            bitrateKbps = bitrate,
            sampleRateHz = sampleRate,
            sizeBytes = sizeBytes,
            year = year,
            genre = genre,
            sourceLabel = if (track.id.startsWith("ytm:")) "YouTube Music" else "Local Pi (Navidrome)",
            artistBio = artistBio,
            didYouKnow = facts.distinct(),
            similarArtists = similar.distinct()
        )
    }

    suspend fun fetchAlbumArtMusicBrainz(artist: String, albumOrTitle: String): String? = withContext(Dispatchers.IO) {
        val cleanAlbum = albumOrTitle.trim()
        val cleanArtist = artist.substringBefore(",").substringBefore("&").trim()
        if (cleanAlbum.isBlank()) return@withContext null
        runCatching {
            val q = if (cleanArtist.isNotBlank()) "release:\"$cleanAlbum\" AND artist:\"$cleanArtist\"" else "release:\"$cleanAlbum\""
            val req = Request.Builder()
                .url("https://musicbrainz.org/ws/2/release/?query=${enc(q)}&fmt=json&limit=3")
                .header("User-Agent", "SonoraAndroid/1.2.0 (https://github.com/FakeerAadmi/Sonora)")
                .build()
            http.newCall(req).execute().use { r ->
                if (!r.isSuccessful) return@use null
                val releases = JSONObject(r.body?.string().orEmpty()).optJSONArray("releases") ?: return@use null
                for (i in 0 until releases.length()) {
                    val mbid = releases.getJSONObject(i).optString("id")
                    if (mbid.isBlank()) continue
                    val caaUrl = "https://coverartarchive.org/release/$mbid/front-1200"
                    val headReq = Request.Builder().url(caaUrl).head().build()
                    val ok = runCatching {
                        http.newCall(headReq).execute().use { hr -> hr.isSuccessful || hr.code in 300..399 }
                    }.getOrDefault(false)
                    if (ok) return@use caaUrl
                }
                null
            }
        }.getOrNull() ?: fetchAlbumArtItunes(artist, albumOrTitle)
    }

    suspend fun downloadImageToFile(url: String, dest: File): Boolean = withContext(Dispatchers.IO) {
        runCatching {
            dest.parentFile?.mkdirs()
            val req = Request.Builder()
                .url(url)
                .header("User-Agent", "SonoraAndroid/1.2.0 (https://github.com/FakeerAadmi/Sonora)")
                .build()
            http.newCall(req).execute().use { r ->
                if (!r.isSuccessful) return@use false
                val bytes = r.body?.bytes() ?: return@use false
                if (bytes.size < 1024) return@use false
                dest.writeBytes(bytes)
                true
            }
        }.getOrDefault(false)
    }

    suspend fun relayArtToPi(albumId: String, albumName: String, artist: String, file: File): Boolean = withContext(Dispatchers.IO) {
        if (!file.exists() || file.length() == 0L) return@withContext false
        runCatching {
            val b64 = android.util.Base64.encodeToString(file.readBytes(), android.util.Base64.NO_WRAP)
            val payload = JSONObject().apply {
                put("album_id", albumId)
                put("album", albumName)
                put("artist", artist)
                put("image_base64", b64)
            }
            val req = Request.Builder()
                .url("$activeBaseUrl/api/art-relay")
                .post(payload.toString().toRequestBody("application/json".toMediaType()))
                .build()
            http.newCall(req).execute().use { it.isSuccessful }
        }.getOrDefault(false)
    }

    suspend fun relayDeleteTrackToPi(trackId: String): Boolean = withContext(Dispatchers.IO) {
        runCatching {
            val payload = JSONObject().apply { put("track_id", trackId) }
            val req = Request.Builder()
                .url("$activeBaseUrl/api/delete-track")
                .post(payload.toString().toRequestBody("application/json".toMediaType()))
                .build()
            http.newCall(req).execute().use { it.isSuccessful }
        }.getOrDefault(false)
    }

    suspend fun fetchAlbumArtItunes(artist: String, albumOrTitle: String): String? = withContext(Dispatchers.IO) {
        val term = "$albumOrTitle ${artist.substringBefore(",")}".trim()
        if (term.isBlank()) return@withContext null
        runCatching {
            val req = Request.Builder()
                .url("https://itunes.apple.com/search?term=${enc(term)}&entity=album&limit=1")
                .build()
            http.newCall(req).execute().use { r ->
                if (!r.isSuccessful) return@use null
                val arr = JSONObject(r.body?.string().orEmpty()).optJSONArray("results") ?: return@use null
                if (arr.length() == 0) return@use null
                arr.getJSONObject(0).optString("artworkUrl100")
                    .takeIf { it.isNotBlank() }
                    ?.replace("100x100bb", "1200x1200bb")
            }
        }.getOrNull()
    }

    suspend fun fetchMissingAlbumTracks(album: Album, existingTracks: List<Track>): List<Track> = withContext(Dispatchers.IO) {
        val existingTitles = existingTracks.map {
            it.title.lowercase().replace(Regex("\\(.*?\\)|\\[.*?\\]"), "").trim()
        }.toSet()
        val term = "${album.name} ${album.artist.substringBefore(",")}".trim()
        val out = mutableListOf<Track>()
        runCatching {
            val req = Request.Builder()
                .url("https://itunes.apple.com/search?term=${enc(term)}&entity=song&limit=35")
                .build()
            http.newCall(req).execute().use { r ->
                if (!r.isSuccessful) return@use
                val arr = JSONObject(r.body?.string().orEmpty()).optJSONArray("results") ?: return@use
                val targetAlbum = album.name.lowercase().trim()
                for (i in 0 until arr.length()) {
                    val o = arr.getJSONObject(i)
                    val col = o.optString("collectionName").lowercase()
                    if (!col.contains(targetAlbum) && !targetAlbum.contains(col)) continue
                    val title = o.optString("trackName").trim()
                    if (title.isBlank()) continue
                    val normTitle = title.lowercase().replace(Regex("\\(.*?\\)|\\[.*?\\]"), "").trim()
                    if (normTitle in existingTitles || existingTitles.any { it.contains(normTitle) || normTitle.contains(it) }) continue
                    val art = o.optString("artworkUrl100").replace("100x100bb", "1200x1200bb").ifBlank { null }
                    out.add(
                        Track(
                            id = "missing:${o.optLong("trackId")}",
                            title = title,
                            artist = o.optString("artistName", album.artist),
                            album = o.optString("collectionName", album.name),
                            albumId = album.id,
                            coverArt = art,
                            durationSec = (o.optLong("trackTimeMillis", 0L) / 1000L).toInt()
                        )
                    )
                }
            }
        }
        out.distinctBy { it.title.lowercase() }
    }
}
