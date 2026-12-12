package com.example.truemusic.ui

import android.app.Application
import android.content.ComponentName
import android.content.Context
import android.graphics.Bitmap
import android.graphics.drawable.BitmapDrawable
import android.net.Uri
import androidx.compose.ui.graphics.Color
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.Player
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import androidx.palette.graphics.Palette
import coil.ImageLoader
import coil.request.ImageRequest
import coil.request.SuccessResult
import com.example.truemusic.data.*
import com.example.truemusic.player.AudioEffectsManager
import com.example.truemusic.player.PlaybackService
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.util.UUID
import org.json.JSONArray
import org.json.JSONObject

enum class NavTab { HOME, LIBRARY, LIKED, DOWNLOADS }
enum class LibTab { SONGS, ALBUMS, ARTISTS, PLAYLISTS }
enum class SortMode { TITLE, ARTIST, RECENT, DURATION, MIX }
enum class SheetTab { UP_NEXT, LYRICS, DEVICES }

data class TrueMusicUiState(
    val isLoggedIn: Boolean = false,
    val loginError: String? = null,
    val isConnecting: Boolean = false,
    val serverUrl: String = "http://100.83.26.115:4535",
    val username: String = "shreyas",
    val navTab: NavTab = NavTab.HOME,
    val startPage: NavTab = NavTab.HOME,
    val libTab: LibTab = LibTab.SONGS,
    val sortMode: SortMode = SortMode.TITLE,
    val query: String = "",
    val songs: List<Track> = emptyList(),
    val albums: List<Album> = emptyList(),
    val recentAlbums: List<Album> = emptyList(),
    val frequentAlbums: List<Album> = emptyList(),
    val newestAlbums: List<Album> = emptyList(),
    val artists: List<Artist> = emptyList(),
    val playlists: List<Playlist> = emptyList(),
    val favorites: List<Track> = emptyList(),
    val downloadedIds: Set<String> = emptySet(),
    val downloadingIds: Set<String> = emptySet(),
    val subTitle: String? = null,
    val subTracks: List<Track>? = null,
    val queue: List<Track> = emptyList(),
    val currentIndex: Int = -1,
    val isPlaying: Boolean = false,
    val positionMs: Long = 0L,
    val durationMs: Long = 0L,
    val shuffleEnabled: Boolean = false,
    val repeatEnabled: Boolean = false,
    val playbackSpeed: Float = 1.0f,
    val crossfadeSec: Int = 0,
    val loopAMs: Long? = null,
    val loopBMs: Long? = null,
    val sleepMode: String = "off",
    val sleepRemainingSec: Int = 0,
    val dynamicColor: Color = Color(0xFF26262E),
    val dynamicSecondaryColor: Color = Color(0xFF141418),
    val sheetOpen: Boolean = false,
    val sheetTab: SheetTab = SheetTab.UP_NEXT,
    val lyrics: List<LyricLine> = emptyList(),
    val plainLyrics: String = "",
    val lyricChoices: List<LyricChoice> = emptyList(),
    val showLyricPicker: Boolean = false,
    val activeLyricIdx: Int = -1,
    val syncDevices: List<SyncDevice> = emptyList(),
    val eqEnabled: Boolean = false,
    val eqBands: List<Int> = listOf(0, 0, 0, 0, 0),
    val eqFreqsHz: List<Int> = listOf(60, 230, 910, 3600, 14000),
    val eqBass: Int = 0,
    val isLoadingLibrary: Boolean = false,
    val libraryError: String? = null,
    val ytmConnected: Boolean = false,
    val ytmAccountName: String = "",
    val ytmLiked: List<Track> = emptyList(),
    val ytmSearchResults: List<Track> = emptyList(),
    val isSearchingYtm: Boolean = false,
    val ytmShelves: List<YouTubeMusicClient.YtmShelf> = emptyList(),
    val isLoadingYtmHome: Boolean = false,
    val sourceFilter: String = "ALL",
    val dynamicThemeEnabled: Boolean = true,
    val showOfflineBadge: Boolean = true,
    val keepScreenOn: Boolean = false,
    val wavySeekbarEnabled: Boolean = true,
    val doubleTapSeekSec: Int = 10,
    val recSpeedDial: Boolean = true,
    val recRecent: Boolean = true,
    val recFreq: Boolean = true,
    val recNewest: Boolean = true,
    val recQuickPicks: Boolean = true,
    val deviceSyncEnabled: Boolean = true,
    val trackInsights: TrackInsights? = null,
    val isLoadingInsights: Boolean = false,
    val isSwitchingSource: Boolean = false,
    val artworkStyle: String = "Rounded Square",
    val backdropIntensity: String = "Balanced",
    val titleMarquee: Boolean = true,
    val lyricsCentered: Boolean = false,
    val lyricsFontSize: String = "Medium",
    val accentColorName: String = "YTM Red",
    val fadeOnPause: Boolean = true,
    val sleepFadeOut: Boolean = true,
    val stereoBalance: Float = 0f,
    val monoAudio: Boolean = false,
    val audioFocusDuck: Boolean = false,
    val autoplayEnabled: Boolean = true,
    val autoplaySourceMode: String = "Same Source Only",
    val persistentQueue: Boolean = true,
    val swipeAction: String = "Play Next",
    val hapticsMode: String = "Subtle",
    val networkMode: String = "Auto",
    val storageCapGb: String = "5 GB",
    val preloadNext: Boolean = true,
    val offlineBytesUsed: Long = 0L,
    val onRepeatTracks: List<Track> = emptyList(),
    val rediscoverTracks: List<Track> = emptyList(),
    val smartMixTracks: List<Track> = emptyList(),
    val noSkipTracks: List<Track> = emptyList(),
    val unheardTracks: List<Track> = emptyList(),
    val homeQuickPicks: List<Track> = emptyList(),
    val homeSpeedDial: List<Album> = emptyList(),
    val sponsorBlockEnabled: Boolean = true,
    val rememberTrackPos: Boolean = true,
    val miniplayerDynamic: Boolean = true,
    val statsSummary: UserTasteEngine.StatsSummary? = null,
    val missingAlbumTracks: List<Track> = emptyList(),
    val currentOpenAlbum: Album? = null,
    val addingTrackIds: Set<String> = emptySet(),
    val fetchMissingArt: Boolean = true,
    val completeAlbumEnabled: Boolean = true,
    val smartArtCache: Boolean = true,
    val stagedArtCount: Int = 0,
    val isRescanningArt: Boolean = false,
    val artScanProgress: String = "",
    val duplicateGroups: List<List<Track>> = emptyList(),
    val coverOverrides: Map<String, String> = emptyMap(),
    val settingsRev: Int = 0,
    val toastMsg: String? = null
) {
    val currentTrack: Track? get() = queue.getOrNull(currentIndex)
}

class TrueMusicViewModel(app: Application) : AndroidViewModel(app) {
    private val prefs = app.getSharedPreferences("truemusic_prefs", Context.MODE_PRIVATE)
    private val offlineDir = File(app.filesDir, "offline").apply { mkdirs() }

    val deviceId: String = prefs.getString("device_id", null) ?: UUID.randomUUID().toString().take(10).also {
        prefs.edit().putString("device_id", it).apply()
    }
    val deviceName: String = "Pixel 8a"

    private var config = ServerConfig(
        url = prefs.getString("url", "http://100.83.26.115:4535") ?: "http://100.83.26.115:4535",
        fallbackUrl = "http://192.168.10.100:4535",
        username = prefs.getString("user", "shreyas") ?: "shreyas",
        password = prefs.getString("pass", "") ?: ""
    )
    val client = NavidromeClient(config)
    val ytmClient = YouTubeMusicClient(
        cookie = prefs.getString("ytm_cookie", "") ?: "",
        accountName = prefs.getString("ytm_account", "") ?: ""
    )
    val tasteEngine = UserTasteEngine(prefs)
    private val launchSeed = System.currentTimeMillis()
    private val imageLoader = ImageLoader(app)
    private val artStagingDir = File(app.filesDir, "art_staging").apply { mkdirs() }
    private val artCacheDir = File(app.cacheDir, "art_cache").apply { mkdirs() }
    private val ytmStreamCache = mutableMapOf<String, String>()
    private var ytmSearchJob: Job? = null
    private var prevTrackForStats: Track? = null
    private var prevTrackStartMs: Long = 0L
    private var lastAutoplayTrackId: String? = null
    private var activeSponsorSegments: List<Pair<Long, Long>> = emptyList()
    private var lastSkippedSegEndMs: Long = -1L

    private val savedStart = runCatching { NavTab.valueOf(prefs.getString("start_page", "HOME") ?: "HOME") }.getOrDefault(NavTab.HOME)
    private val savedCrossfade = prefs.getInt("crossfade_sec", 0)

    private val _progress = MutableStateFlow(0L to 0L)
    val progress: StateFlow<Pair<Long, Long>> = _progress.asStateFlow()

    private val _ui = MutableStateFlow(
        TrueMusicUiState(
            isLoggedIn = config.password.isNotBlank(),
            serverUrl = config.url,
            username = config.username,
            navTab = savedStart,
            startPage = savedStart,
            crossfadeSec = savedCrossfade,
            downloadedIds = scanOfflineIds(),
            ytmConnected = ytmClient.isConnected,
            ytmAccountName = ytmClient.accountName,
            dynamicThemeEnabled = prefs.getBoolean("ytm_dynamic_theme", true),
            showOfflineBadge = prefs.getBoolean("ytm_offline_badge", true),
            keepScreenOn = prefs.getBoolean("ytm_keep_screen_on", false),
            wavySeekbarEnabled = prefs.getBoolean("ytm_wavy_seekbar", true),
            doubleTapSeekSec = (prefs.getString("ytm_seek_sec", "10s") ?: "10s").removeSuffix("s").toIntOrNull() ?: 10,
            recSpeedDial = prefs.getBoolean("ytm_rec_speed_dial", true),
            recRecent = prefs.getBoolean("ytm_rec_recent", true),
            recFreq = prefs.getBoolean("ytm_rec_freq", true),
            recNewest = prefs.getBoolean("ytm_rec_newest", true),
            recQuickPicks = prefs.getBoolean("ytm_rec_quick_picks", true),
            deviceSyncEnabled = prefs.getBoolean("ytm_device_sync", true),
            artworkStyle = prefs.getString("ytm_artwork_style", "Rounded Square") ?: "Rounded Square",
            backdropIntensity = prefs.getString("ytm_backdrop_intensity", "Balanced") ?: "Balanced",
            titleMarquee = prefs.getBoolean("ytm_title_marquee", true),
            lyricsCentered = prefs.getBoolean("ytm_lyrics_centered", false),
            lyricsFontSize = prefs.getString("ytm_lyrics_font_size", "Medium") ?: "Medium",
            accentColorName = prefs.getString("ytm_accent_color", "YTM Red") ?: "YTM Red",
            fadeOnPause = prefs.getBoolean("ytm_fade_pause", true),
            sleepFadeOut = prefs.getBoolean("ytm_sleep_fade", true),
            stereoBalance = prefs.getFloat("ytm_stereo_balance", 0f),
            monoAudio = prefs.getBoolean("ytm_mono_audio", false),
            audioFocusDuck = prefs.getBoolean("ytm_audio_focus_duck", false),
            autoplayEnabled = prefs.getBoolean("ytm_autoplay", true),
            autoplaySourceMode = prefs.getString("ytm_autoplay_source", "Same Source Only") ?: "Same Source Only",
            persistentQueue = prefs.getBoolean("ytm_persistent_queue", true),
            swipeAction = prefs.getString("ytm_swipe_action", "Play Next") ?: "Play Next",
            hapticsMode = prefs.getString("ytm_haptics", "Subtle") ?: "Subtle",
            networkMode = prefs.getString("ytm_network_mode", "Auto") ?: "Auto",
            storageCapGb = prefs.getString("ytm_storage_cap", "5 GB") ?: "5 GB",
            preloadNext = prefs.getBoolean("ytm_preload_next", true),
            fetchMissingArt = prefs.getBoolean("ytm_fetch_missing_art", true),
            completeAlbumEnabled = prefs.getBoolean("ytm_complete_album", true),
            smartArtCache = prefs.getBoolean("ytm_smart_art_cache", true),
            sponsorBlockEnabled = prefs.getBoolean("ytm_sponsorblock", true),
            rememberTrackPos = prefs.getBoolean("ytm_remember_pos", true),
            miniplayerDynamic = prefs.getBoolean("ytm_miniplayer_dynamic", true),
            stagedArtCount = artStagingDir.listFiles()?.size ?: 0,
            offlineBytesUsed = computeOfflineBytes()
        )
    )
    val ui: StateFlow<TrueMusicUiState> = _ui.asStateFlow()

    private var controller: MediaController? = null
    private var sleepEndsAtMs: Long = 0L

    init {
        client.networkMode = _ui.value.networkMode
        loadCoverOverrides()
        loadLibraryCache()
        connectPlayer()
        startTimers()
        if (config.password.isNotBlank()) {
            loadLibrary()
        }
    }

    private fun isOnUnmeteredWifi(): Boolean {
        val cm = getApplication<Application>().getSystemService(Context.CONNECTIVITY_SERVICE) as? android.net.ConnectivityManager ?: return true
        val net = cm.activeNetwork ?: return false
        val caps = cm.getNetworkCapabilities(net) ?: return false
        return caps.hasCapability(android.net.NetworkCapabilities.NET_CAPABILITY_NOT_METERED)
    }

    private fun parseBitrateKbps(label: String): Int = when {
        label.startsWith("128") -> 128
        label.startsWith("192") -> 192
        label.startsWith("320") -> 320
        else -> 0
    }

    private fun activeStreamBitrateKbps(): Int {
        val key = if (isOnUnmeteredWifi()) "ytm_wifi_quality" else "ytm_cell_quality"
        return parseBitrateKbps(prefs.getString(key, "Original") ?: "Original")
    }

    private fun downloadBitrateKbps(): Int =
        parseBitrateKbps(prefs.getString("ytm_dl_quality", "Original") ?: "Original")

    private fun computeOfflineBytes(): Long =
        offlineDir.listFiles()?.sumOf { it.length() } ?: 0L

    private fun scanOfflineIds(): Set<String> =
        offlineDir.listFiles()?.filter { it.extension == "m4a" && it.length() > 0 }?.map { it.nameWithoutExtension }?.toSet() ?: emptySet()

    private fun buildMediaItem(t: Track, resolvedUri: String? = null): MediaItem {
        val localFile = File(offlineDir, "${t.id}.m4a")
        val uri = when {
            resolvedUri != null -> Uri.parse(resolvedUri)
            localFile.exists() && localFile.length() > 0 -> Uri.fromFile(localFile)
            t.id.startsWith("ytm:") -> Uri.parse(ytmStreamCache[t.id] ?: "about:blank")
            else -> Uri.parse(client.streamUrl(t.id, activeStreamBitrateKbps()))
        }
        val cover = client.coverUrl(t.coverArt ?: t.id, 1200)
        return MediaItem.Builder()
            .setMediaId(t.id)
            .setUri(uri)
            .setMediaMetadata(
                MediaMetadata.Builder()
                    .setTitle(t.title)
                    .setArtist(t.artist)
                    .setAlbumTitle(t.album)
                    .apply { if (cover != null) setArtworkUri(Uri.parse(cover)) }
                    .build()
            )
            .build()
    }

    private fun connectPlayer() {
        val ctx = getApplication<Application>()
        val token = SessionToken(ctx, ComponentName(ctx, PlaybackService::class.java))
        val future = MediaController.Builder(ctx, token).buildAsync()
        future.addListener({
            val ctrl = future.get()
            controller = ctrl
            val savedRep = prefs.getBoolean("ytm_repeat_enabled", false)
            val savedShuf = prefs.getBoolean("ytm_shuffle_enabled", false)
            ctrl.repeatMode = if (savedRep) Player.REPEAT_MODE_ONE else Player.REPEAT_MODE_OFF
            ctrl.shuffleModeEnabled = savedShuf
            _ui.update { it.copy(repeatEnabled = savedRep, shuffleEnabled = savedShuf) }
            ctrl.addListener(object : Player.Listener {
                override fun onIsPlayingChanged(isPlaying: Boolean) {
                    _ui.update { it.copy(isPlaying = isPlaying) }
                    pushSync()
                }
                override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
                    val idx = ctrl.currentMediaItemIndex
                    if (idx in _ui.value.queue.indices) {
                        if (_ui.value.sleepMode == "eot" && reason == Player.MEDIA_ITEM_TRANSITION_REASON_AUTO) {
                            ctrl.pause()
                            _ui.update { it.copy(sleepMode = "off", sleepRemainingSec = 0) }
                        }
                        _ui.update { it.copy(currentIndex = idx, loopAMs = null, loopBMs = null) }
                        onTrackChanged(_ui.value.queue[idx])
                    }
                }
                override fun onPlaybackStateChanged(playbackState: Int) {
                    _ui.update { it.copy(durationMs = ctrl.duration.coerceAtLeast(0L)) }
                    if (playbackState == Player.STATE_ENDED && _ui.value.autoplayEnabled && !_ui.value.repeatEnabled) {
                        onAutoplayQueueEnd()
                    }
                }
            })
            if (_ui.value.persistentQueue && _ui.value.queue.isEmpty()) {
                restorePersistentQueue()
            }
        }, { it.run() })
    }

    private fun startTimers() {
        viewModelScope.launch {
            while (true) {
                delay(250)
                val ctrl = controller
                if (ctrl != null && ctrl.isPlaying) {
                    val pos = ctrl.currentPosition.coerceAtLeast(0L)
                    val dur = ctrl.duration.coerceAtLeast(0L)

                    // A-B Loop enforcement
                    val a = _ui.value.loopAMs
                    val b = _ui.value.loopBMs
                    if (a != null && b != null && b > a + 500 && pos >= b) {
                        ctrl.seekTo(a)
                    }

                    // SponsorBlock non-music segment auto-skip
                    if (_ui.value.sponsorBlockEnabled && activeSponsorSegments.isNotEmpty()) {
                        for ((segStart, segEnd) in activeSponsorSegments) {
                            if (pos in segStart until (segEnd - 400L) && lastSkippedSegEndMs != segEnd) {
                                lastSkippedSegEndMs = segEnd
                                ctrl.seekTo(segEnd)
                                showToast("SponsorBlock skipped non-music segment")
                                break
                            }
                        }
                    }

                    // Remember track position for tracks >= 2 minutes
                    val curTrack = _ui.value.currentTrack
                    if (_ui.value.rememberTrackPos && curTrack != null && curTrack.durationSec >= 120 && pos > 5000L) {
                        prefs.edit().putLong("last_pos_${curTrack.id}", pos).apply()
                    }

                    // Smooth Crossfade volume envelope
                    val cfMs = _ui.value.crossfadeSec * 1000L
                    if (cfMs > 0 && dur > cfMs * 2) {
                        val vol = when {
                            pos < cfMs -> (pos.toFloat() / cfMs).coerceIn(0.15f, 1f)
                            dur - pos < cfMs -> ((dur - pos).toFloat() / cfMs).coerceIn(0.15f, 1f)
                            else -> 1f
                        }
                        ctrl.volume = vol
                    } else if (ctrl.volume < 0.99f) {
                        ctrl.volume = 1f
                    }

                    // Sleep timer countdown
                    var remSec = 0
                    if (sleepEndsAtMs > 0L) {
                        val diff = ((sleepEndsAtMs - System.currentTimeMillis()) / 1000L).toInt()
                        if (diff <= 0) {
                            ctrl.pause()
                            ctrl.volume = 1f
                            sleepEndsAtMs = 0L
                            _ui.update { it.copy(sleepMode = "off", sleepRemainingSec = 0) }
                        } else {
                            remSec = diff
                            if (_ui.value.sleepFadeOut && diff <= 15) {
                                ctrl.volume = (diff / 15f).coerceIn(0.05f, 1f)
                            }
                        }
                    }

                    _progress.value = pos to dur
                    val activeLrc = computeActiveLyric(pos, _ui.value.lyrics)
                    val cur = _ui.value
                    if (activeLrc != cur.activeLyricIdx || remSec != cur.sleepRemainingSec) {
                        _ui.update { it.copy(activeLyricIdx = activeLrc, sleepRemainingSec = remSec) }
                    }
                }
            }
        }
        viewModelScope.launch {
            while (true) {
                delay(2500)
                if (_ui.value.isLoggedIn && _ui.value.deviceSyncEnabled) {
                    val (devs, cmds) = client.pollSync(deviceId)
                    _ui.update { it.copy(syncDevices = devs) }
                    cmds.forEach { cmd ->
                        when (cmd) {
                            "pause" -> controller?.pause()
                            "play" -> controller?.play()
                            "next" -> controller?.seekToNextMediaItem()
                            "prev" -> controller?.seekToPreviousMediaItem()
                        }
                    }
                }
            }
        }
    }

    fun login(url: String, username: String, password: String) {
        viewModelScope.launch {
            _ui.update { it.copy(isConnecting = true, loginError = null) }
            val newCfg = ServerConfig(
                url = url.trim().ifBlank { "http://100.83.26.115:4535" },
                fallbackUrl = "http://192.168.10.100:4535",
                username = username.trim(),
                password = password
            )
            client.updateConfig(newCfg)
            try {
                client.ping()
                config = newCfg
                prefs.edit()
                    .putString("url", newCfg.url)
                    .putString("user", newCfg.username)
                    .putString("pass", newCfg.password)
                    .apply()
                _ui.update { it.copy(isLoggedIn = true, isConnecting = false, serverUrl = newCfg.url, username = newCfg.username) }
                loadLibrary()
            } catch (e: Exception) {
                _ui.update { it.copy(isConnecting = false, loginError = e.message ?: "Connection failed") }
            }
        }
    }

    fun logout() {
        controller?.stop()
        prefs.edit().remove("pass").apply()
        _ui.update { TrueMusicUiState(isLoggedIn = false, serverUrl = config.url, username = config.username) }
    }

    fun loadLibrary() {
        viewModelScope.launch {
            if (_ui.value.songs.isEmpty()) {
                _ui.update { it.copy(isLoadingLibrary = true, libraryError = null) }
            }
            try {
                val hiddenIds = loadHiddenTrackIds()
                val songsDef = async {
                    (client.fetchAllSongs() + loadAddedTracks()).distinctBy { it.id }.filterNot { it.id in hiddenIds }
                }
                val recentDef = async { runCatching { client.fetchAlbums("recent", 20) }.getOrDefault(emptyList()) }
                val freqDef = async { runCatching { client.fetchAlbums("frequent", 20) }.getOrDefault(emptyList()) }
                val newestDef = async { runCatching { client.fetchAlbums("newest", 20) }.getOrDefault(emptyList()) }
                val albumsDef = async { runCatching { client.fetchAlbums("alphabeticalByName", 500) }.getOrDefault(emptyList()) }
                val artistsDef = async { runCatching { client.fetchArtists() }.getOrDefault(emptyList()) }
                val playlistsDef = async { runCatching { client.fetchPlaylists() }.getOrDefault(emptyList()) }
                val favsDef = async { runCatching { client.fetchFavorites() }.getOrDefault(emptyList()) }

                // Non-blocking YTM liked + home shelves fetch so slow YTM never stalls Home load
                launch {
                    val shelves = runCatching { ytmClient.fetchHomeShelves() }.getOrDefault(emptyList())
                    val ytmFavs = if (ytmClient.isConnected) runCatching { ytmClient.fetchLikedSongs() }.getOrDefault(emptyList()) else emptyList()
                    _ui.update { it.copy(ytmShelves = shelves, ytmLiked = ytmFavs) }
                    if (ytmFavs.isNotEmpty()) refreshTasteShelves()
                }

                val songs = songsDef.await()
                val recent = recentDef.await()
                val freq = freqDef.await()
                val newest = newestDef.await()
                val albums = albumsDef.await()
                _ui.update {
                    it.copy(
                        songs = songs,
                        downloadedIds = scanOfflineIds(),
                        albums = albums,
                        recentAlbums = recent,
                        frequentAlbums = freq,
                        newestAlbums = newest,
                        artists = artistsDef.await(),
                        playlists = playlistsDef.await(),
                        favorites = favsDef.await(),
                        isLoadingLibrary = false,
                        libraryError = null
                    )
                }
                refreshTasteShelves()
                saveLibraryCache()
                flushPendingArtRelay()
                if (_ui.value.smartArtCache) cacheSmartAlbumArt()
            } catch (e: Exception) {
                android.util.Log.e("TrueMusic", "loadLibrary failed", e)
                _ui.update {
                    it.copy(
                        isLoadingLibrary = false,
                        libraryError = e.message ?: "Failed to connect to Navidrome"
                    )
                }
            }
        }
    }

    fun clearOfflineCache() {
        viewModelScope.launch(Dispatchers.IO) {
            offlineDir.listFiles()?.forEach { it.delete() }
            _ui.update { it.copy(downloadedIds = emptySet()) }
            showToast("Cleared offline cache")
        }
    }

    fun getSettingBool(key: String, default: Boolean = false): Boolean = prefs.getBoolean("ytm_$key", default)
    fun setSettingBool(key: String, value: Boolean) {
        prefs.edit().putBoolean("ytm_$key", value).apply()
        PlaybackService.applyAudioSettings(getApplication())
        _ui.update {
            it.copy(
                dynamicThemeEnabled = prefs.getBoolean("ytm_dynamic_theme", true),
                showOfflineBadge = prefs.getBoolean("ytm_offline_badge", true),
                keepScreenOn = prefs.getBoolean("ytm_keep_screen_on", false),
                wavySeekbarEnabled = prefs.getBoolean("ytm_wavy_seekbar", true),
                recSpeedDial = prefs.getBoolean("ytm_rec_speed_dial", true),
                recRecent = prefs.getBoolean("ytm_rec_recent", true),
                recFreq = prefs.getBoolean("ytm_rec_freq", true),
                recNewest = prefs.getBoolean("ytm_rec_newest", true),
                recQuickPicks = prefs.getBoolean("ytm_rec_quick_picks", true),
                deviceSyncEnabled = prefs.getBoolean("ytm_device_sync", true),
                titleMarquee = prefs.getBoolean("ytm_title_marquee", true),
                lyricsCentered = prefs.getBoolean("ytm_lyrics_centered", false),
                fadeOnPause = prefs.getBoolean("ytm_fade_pause", true),
                sleepFadeOut = prefs.getBoolean("ytm_sleep_fade", true),
                monoAudio = prefs.getBoolean("ytm_mono_audio", false),
                audioFocusDuck = prefs.getBoolean("ytm_audio_focus_duck", false),
                autoplayEnabled = prefs.getBoolean("ytm_autoplay", true),
                persistentQueue = prefs.getBoolean("ytm_persistent_queue", true),
                preloadNext = prefs.getBoolean("ytm_preload_next", true),
                fetchMissingArt = prefs.getBoolean("ytm_fetch_missing_art", true),
                completeAlbumEnabled = prefs.getBoolean("ytm_complete_album", true),
                smartArtCache = prefs.getBoolean("ytm_smart_art_cache", true),
                sponsorBlockEnabled = prefs.getBoolean("ytm_sponsorblock", true),
                rememberTrackPos = prefs.getBoolean("ytm_remember_pos", true),
                miniplayerDynamic = prefs.getBoolean("ytm_miniplayer_dynamic", true),
                settingsRev = it.settingsRev + 1
            )
        }
        if (key == "smart_dl" && value) {
            _ui.value.favorites.filter { it.id !in _ui.value.downloadedIds }.take(25).forEach { downloadTrack(it) }
        }
    }
    fun getSettingStr(key: String, default: String): String = prefs.getString("ytm_$key", default) ?: default
    fun setSettingStr(key: String, value: String) {
        prefs.edit().putString("ytm_$key", value).apply()
        if (key == "network_mode") client.networkMode = value
        _ui.update {
            it.copy(
                doubleTapSeekSec = (prefs.getString("ytm_seek_sec", "10s") ?: "10s").removeSuffix("s").toIntOrNull() ?: 10,
                artworkStyle = prefs.getString("ytm_artwork_style", "Rounded Square") ?: "Rounded Square",
                backdropIntensity = prefs.getString("ytm_backdrop_intensity", "Balanced") ?: "Balanced",
                lyricsFontSize = prefs.getString("ytm_lyrics_font_size", "Medium") ?: "Medium",
                accentColorName = prefs.getString("ytm_accent_color", "YTM Red") ?: "YTM Red",
                autoplaySourceMode = prefs.getString("ytm_autoplay_source", "Same Source Only") ?: "Same Source Only",
                swipeAction = prefs.getString("ytm_swipe_action", "Play Next") ?: "Play Next",
                hapticsMode = prefs.getString("ytm_haptics", "Subtle") ?: "Subtle",
                networkMode = prefs.getString("ytm_network_mode", "Auto") ?: "Auto",
                storageCapGb = prefs.getString("ytm_storage_cap", "5 GB") ?: "5 GB",
                settingsRev = it.settingsRev + 1
            )
        }
        if (key == "def_speed") {
            val spd = value.removeSuffix("x").toFloatOrNull() ?: 1.0f
            controller?.setPlaybackSpeed(spd)
            _ui.update { it.copy(playbackSpeed = spd) }
        }
        if (key == "storage_cap") enforceStorageCap()
    }

    fun updateServerUrls(primaryUrl: String, fallbackUrl: String) {
        val u = primaryUrl.trim().ifBlank { config.url }
        val f = fallbackUrl.trim().ifBlank { config.fallbackUrl }
        config = config.copy(url = u, fallbackUrl = f)
        client.updateConfig(config)
        prefs.edit().putString("url", u).apply()
        _ui.update { it.copy(serverUrl = u) }
        showToast("Server URL updated")
        loadLibrary()
    }

    fun connectYouTubeMusic(cookie: String, accountName: String = "YouTube Music") {
        ytmClient.updateAuth(cookie, accountName)
        prefs.edit()
            .putString("ytm_cookie", cookie.trim())
            .putString("ytm_account", accountName.ifBlank { "YouTube Music" })
            .apply()
        _ui.update { it.copy(ytmConnected = ytmClient.isConnected, ytmAccountName = ytmClient.accountName) }
        if (ytmClient.isConnected) {
            showToast("YouTube Music connected")
            viewModelScope.launch {
                val liked = runCatching { ytmClient.fetchLikedSongs() }.getOrDefault(emptyList())
                _ui.update { it.copy(ytmLiked = liked) }
            }
        } else {
            showToast("Missing SAPISID cookie — sign in again")
        }
    }

    fun disconnectYouTubeMusic() {
        ytmClient.updateAuth("", "")
        prefs.edit().remove("ytm_cookie").remove("ytm_account").apply()
        _ui.update { it.copy(ytmConnected = false, ytmAccountName = "", ytmLiked = emptyList(), ytmSearchResults = emptyList()) }
        showToast("Disconnected YouTube Music")
    }

    fun setSourceFilter(src: String) {
        _ui.update { it.copy(sourceFilter = src) }
        if (src == "YTM" && _ui.value.ytmShelves.isEmpty() && !_ui.value.isLoadingYtmHome) {
            loadYtmHome()
        }
    }

    fun loadYtmHome() {
        viewModelScope.launch {
            _ui.update { it.copy(isLoadingYtmHome = true) }
            val shelves = runCatching { ytmClient.fetchHomeShelves() }.getOrDefault(emptyList())
            _ui.update { it.copy(ytmShelves = shelves, isLoadingYtmHome = false) }
        }
    }

    fun searchYouTubeMusic(query: String) {
        ytmSearchJob?.cancel()
        if (query.isBlank()) {
            _ui.update { it.copy(ytmSearchResults = emptyList(), isSearchingYtm = false) }
            return
        }
        ytmSearchJob = viewModelScope.launch {
            delay(350)
            _ui.update { it.copy(isSearchingYtm = true) }
            val res = runCatching { ytmClient.searchSongs(query) }.getOrDefault(emptyList())
            _ui.update { it.copy(ytmSearchResults = res, isSearchingYtm = false) }
        }
    }

    fun playList(tracks: List<Track>, startIndex: Int, shuffle: Boolean = false, startAtMs: Long = 0L) {
        val ctrl = controller ?: return
        if (tracks.isEmpty()) return
        val filtered = if (prefs.getBoolean("ytm_stream_wifi_only", false) && !isOnUnmeteredWifi()) {
            val dlIds = _ui.value.downloadedIds
            val cached = tracks.filter { it.id in dlIds }
            if (cached.isEmpty()) {
                showToast("Wi-Fi only streaming enabled (not cached offline)")
                return
            }
            cached
        } else tracks
        val q = if (shuffle) filtered.shuffled() else filtered
        val idx = if (shuffle) 0 else startIndex.coerceIn(0, q.lastIndex)

        _ui.update { it.copy(queue = q, currentIndex = idx, shuffleEnabled = shuffle, loopAMs = null, loopBMs = null) }
        val target = q[idx]
        val effectiveStartMs = if (startAtMs == 0L && _ui.value.rememberTrackPos && target.durationSec >= 120) {
            val saved = prefs.getLong("last_pos_${target.id}", 0L)
            if (saved > 5000L && saved < (target.durationSec * 1000L - 10_000L)) saved else 0L
        } else startAtMs
        if (q.any { it.id.startsWith("ytm:") && ytmStreamCache[it.id] == null }) {
            viewModelScope.launch {
                if (target.id.startsWith("ytm:") && ytmStreamCache[target.id] == null) {
                    val resolved = ytmClient.resolveStreamUrl(target.id)
                    if (resolved != null) ytmStreamCache[target.id] = resolved
                }
                ctrl.setMediaItems(q.map { buildMediaItem(it) }, idx, effectiveStartMs)
                ctrl.prepare()
                ctrl.play()
                onTrackChanged(target)
                // Resolve remaining YTM tracks in background
                q.forEachIndexed { i, t ->
                    if (i != idx && t.id.startsWith("ytm:") && ytmStreamCache[t.id] == null) {
                        val u = ytmClient.resolveStreamUrl(t.id)
                        if (u != null) {
                            ytmStreamCache[t.id] = u
                            ctrl.replaceMediaItem(i, buildMediaItem(t, u))
                        }
                    }
                }
            }
        } else {
            ctrl.setMediaItems(q.map { buildMediaItem(it) }, idx, effectiveStartMs)
            ctrl.prepare()
            ctrl.play()
            onTrackChanged(target)
        }
    }

    fun playNext(track: Track) {
        val ctrl = controller
        val curQueue = _ui.value.queue.toMutableList()
        if (curQueue.isEmpty() || _ui.value.currentIndex < 0) {
            playList(listOf(track), 0)
            return
        }
        val insertIdx = (_ui.value.currentIndex + 1).coerceAtMost(curQueue.size)
        curQueue.add(insertIdx, track)
        _ui.update { it.copy(queue = curQueue) }
        ctrl?.addMediaItem(insertIdx, buildMediaItem(track))
        showToast("Playing next: ${track.title}")
    }

    fun addToQueue(track: Track) {
        val ctrl = controller
        val curQueue = _ui.value.queue.toMutableList()
        if (curQueue.isEmpty() || _ui.value.currentIndex < 0) {
            playList(listOf(track), 0)
            return
        }
        curQueue.add(track)
        _ui.update { it.copy(queue = curQueue) }
        ctrl?.addMediaItem(buildMediaItem(track))
        showToast("Added to queue: ${track.title}")
    }

    fun moveQueueItem(from: Int, to: Int) {
        val curQueue = _ui.value.queue.toMutableList()
        if (from !in curQueue.indices || to !in curQueue.indices || from == to) return
        val item = curQueue.removeAt(from)
        curQueue.add(to, item)
        val curIdx = _ui.value.currentIndex
        val newCurIdx = when {
            curIdx == from -> to
            from < curIdx && to >= curIdx -> curIdx - 1
            from > curIdx && to <= curIdx -> curIdx + 1
            else -> curIdx
        }
        _ui.update { it.copy(queue = curQueue, currentIndex = newCurIdx) }
        controller?.moveMediaItem(from, to)
    }

    fun removeFromQueue(idx: Int) {
        val curQueue = _ui.value.queue.toMutableList()
        if (idx !in curQueue.indices || curQueue.size <= 1) return
        curQueue.removeAt(idx)
        val curIdx = _ui.value.currentIndex
        val newCurIdx = if (idx < curIdx) curIdx - 1 else curIdx.coerceAtMost(curQueue.lastIndex)
        _ui.update { it.copy(queue = curQueue, currentIndex = newCurIdx) }
        controller?.removeMediaItem(idx)
    }

    private fun onTrackChanged(track: Track) {
        val pauseHistory = prefs.getBoolean("ytm_pause_history", false)
        val scrobble = prefs.getBoolean("ytm_scrobble", true)
        val prev = prevTrackForStats
        if (!pauseHistory && prev != null && prev.id != track.id) {
            val listenedMs = (System.currentTimeMillis() - prevTrackStartMs).coerceAtLeast(0L)
            val durMs = prev.durationSec * 1000L
            if (listenedMs >= 45_000L || (durMs > 0 && listenedMs >= durMs * 0.6f)) {
                tasteEngine.recordComplete(prev.id)
            } else if (listenedMs < 15_000L) {
                tasteEngine.recordSkip(prev.id)
            }
        }
        prevTrackForStats = track
        prevTrackStartMs = System.currentTimeMillis()
        if (!pauseHistory) {
            tasteEngine.recordPlay(track.id)
            if (scrobble) {
                viewModelScope.launch { client.scrobble(track.id) }
            }
        }
        activeSponsorSegments = emptyList()
        lastSkippedSegEndMs = -1L
        if (_ui.value.sponsorBlockEnabled && track.id.startsWith("ytm:")) {
            viewModelScope.launch {
                val segs = ytmClient.fetchSponsorBlockSegments(track.id)
                if (_ui.value.currentTrack?.id == track.id) {
                    activeSponsorSegments = segs
                }
            }
        }
        _ui.update { it.copy(trackInsights = null) }
        pushSync()
        extractDynamicColor(track)
        loadLyricsFor(track)
        refreshTasteShelves()
        savePersistentQueue()
        if (_ui.value.preloadNext) {
            val nextTrack = _ui.value.queue.getOrNull(_ui.value.currentIndex + 1)
            if (nextTrack != null && nextTrack.id.startsWith("ytm:") && ytmStreamCache[nextTrack.id] == null) {
                viewModelScope.launch {
                    val u = ytmClient.resolveStreamUrl(nextTrack.id)
                    if (u != null) ytmStreamCache[nextTrack.id] = u
                }
            }
        }
    }

    private fun extractDynamicColor(track: Track) {
        val url = client.coverUrl(track.coverArt ?: track.id, 256) ?: return
        viewModelScope.launch {
            val req = ImageRequest.Builder(getApplication()).data(url).allowHardware(false).build()
            val res = imageLoader.execute(req)
            if (res is SuccessResult) {
                val bmp: Bitmap? = (res.drawable as? BitmapDrawable)?.bitmap
                if (bmp != null) {
                    val (c1, c2) = withContext(Dispatchers.Default) {
                        val pal = Palette.from(bmp).generate()
                        val p1 = Color(pal.getDarkVibrantColor(pal.getVibrantColor(0xFF282832.toInt())))
                        val p2 = Color(pal.getDarkMutedColor(pal.getMutedColor(0xFF121216.toInt())))
                        p1 to p2
                    }
                    _ui.update { it.copy(dynamicColor = c1, dynamicSecondaryColor = c2) }
                }
            }
        }
    }

    private fun loadLyricsFor(track: Track) {
        viewModelScope.launch {
            _ui.update { it.copy(lyrics = emptyList(), plainLyrics = "", lyricChoices = emptyList(), activeLyricIdx = -1, showLyricPicker = false) }
            val choices = client.fetchLyrics(track)
            if (_ui.value.currentTrack?.id != track.id) return@launch
            _ui.update { it.copy(lyricChoices = choices) }
            choices.firstOrNull()?.let { applyLyricChoice(it) }
        }
    }

    fun applyLyricChoice(choice: LyricChoice) {
        val parsed = mutableListOf<LyricLine>()
        val regex = Regex("^\\[(\\d+):(\\d+(?:\\.\\d+)?)\\]\\s*(.*)$")
        choice.syncedLyrics?.lines()?.forEach { line ->
            val m = regex.matchEntire(line)
            if (m != null) {
                val min = m.groupValues[1].toLongOrNull() ?: 0L
                val sec = m.groupValues[2].toDoubleOrNull() ?: 0.0
                val txt = m.groupValues[3].trim()
                if (txt.isNotEmpty()) parsed.add(LyricLine((min * 60_000L) + (sec * 1000L).toLong(), txt))
            }
        }
        _ui.update {
            it.copy(
                lyrics = parsed,
                plainLyrics = choice.plainLyrics.orEmpty(),
                showLyricPicker = false,
                activeLyricIdx = computeActiveLyric(it.positionMs, parsed)
            )
        }
    }

    private fun computeActiveLyric(posMs: Long, list: List<LyricLine>): Int {
        var idx = -1
        for (i in list.indices) {
            if (list[i].timeMs <= posMs + 250) idx = i else break
        }
        return idx
    }

    fun togglePlayPause() {
        val ctrl = controller ?: return
        if (!_ui.value.fadeOnPause) {
            if (ctrl.isPlaying) ctrl.pause() else ctrl.play()
            return
        }
        viewModelScope.launch {
            if (ctrl.isPlaying) {
                for (step in 5 downTo 1) {
                    ctrl.volume = step / 5f
                    delay(40)
                }
                ctrl.pause()
                ctrl.volume = 1f
            } else {
                ctrl.volume = 0.1f
                ctrl.play()
                for (step in 1..5) {
                    ctrl.volume = step / 5f
                    delay(40)
                }
            }
        }
    }

    fun next() = controller?.seekToNextMediaItem()
    fun prev() {
        val ctrl = controller ?: return
        if (ctrl.currentPosition > 3000) ctrl.seekTo(0) else ctrl.seekToPreviousMediaItem()
    }
    fun seekTo(ms: Long) {
        controller?.seekTo(ms)
        _ui.update { it.copy(positionMs = ms) }
        pushSync()
    }
    fun toggleRepeat() {
        val next = !_ui.value.repeatEnabled
        prefs.edit().putBoolean("ytm_repeat_enabled", next).apply()
        controller?.repeatMode = if (next) Player.REPEAT_MODE_ONE else Player.REPEAT_MODE_OFF
        _ui.update { it.copy(repeatEnabled = next) }
    }
    fun toggleShuffle() {
        val next = !_ui.value.shuffleEnabled
        prefs.edit().putBoolean("ytm_shuffle_enabled", next).apply()
        controller?.shuffleModeEnabled = next
        _ui.update { it.copy(shuffleEnabled = next) }
    }

    fun cyclePlaybackSpeed() {
        val speeds = listOf(1.0f, 1.25f, 1.5f, 2.0f, 0.75f)
        val next = speeds[(speeds.indexOf(_ui.value.playbackSpeed) + 1) % speeds.size]
        controller?.setPlaybackSpeed(next)
        _ui.update { it.copy(playbackSpeed = next) }
    }

    fun cycleAbLoop() {
        val pos = _ui.value.positionMs
        val a = _ui.value.loopAMs
        val b = _ui.value.loopBMs
        when {
            a == null -> { _ui.update { it.copy(loopAMs = pos, loopBMs = null) }; showToast("Loop A marked") }
            b == null && pos > a + 500 -> { _ui.update { it.copy(loopBMs = pos) }; controller?.seekTo(a); showToast("A–B Loop active") }
            else -> { _ui.update { it.copy(loopAMs = null, loopBMs = null) }; showToast("A–B Loop cleared") }
        }
    }

    fun cycleSleepTimer() {
        val modes = listOf("off", "eot", "15", "30", "60")
        val next = modes[(modes.indexOf(_ui.value.sleepMode) + 1) % modes.size]
        sleepEndsAtMs = when (next) {
            "15", "30", "60" -> System.currentTimeMillis() + next.toLong() * 60_000L
            else -> 0L
        }
        _ui.update { it.copy(sleepMode = next, sleepRemainingSec = if (sleepEndsAtMs > 0) next.toInt() * 60 else 0) }
        showToast(when (next) { "off" -> "Sleep timer off"; "eot" -> "Stopping at end of track"; else -> "Sleep timer: ${next}m" })
    }

    fun setCrossfade(sec: Int) {
        prefs.edit().putInt("crossfade_sec", sec).apply()
        _ui.update { it.copy(crossfadeSec = sec) }
    }

    fun setStartPage(tab: NavTab) {
        prefs.edit().putString("start_page", tab.name).apply()
        _ui.update { it.copy(startPage = tab) }
    }

    fun syncEqState() {
        _ui.update {
            it.copy(
                eqEnabled = AudioEffectsManager.enabled,
                eqBands = AudioEffectsManager.bandLevels,
                eqFreqsHz = AudioEffectsManager.bandFreqsHz,
                eqBass = AudioEffectsManager.bassStrength
            )
        }
    }
    fun toggleEq(on: Boolean) { AudioEffectsManager.setEnabled(on); syncEqState() }
    fun setEqBand(band: Int, level: Int) { AudioEffectsManager.setBandLevel(band, level); syncEqState() }
    fun applyEqPreset(name: String) { AudioEffectsManager.applyPreset(name); syncEqState() }
    fun setEqBass(strength: Int) { AudioEffectsManager.setBass(strength); syncEqState() }

    fun toggleFavorite(track: Track?) {
        track ?: return
        viewModelScope.launch {
            val isFav = track.starred || _ui.value.favorites.any { it.id == track.id }
            try {
                client.toggleStar(track.id, isFav)
                val updatedFavs = if (isFav) _ui.value.favorites.filterNot { it.id == track.id } else listOf(track.copy(starred = true)) + _ui.value.favorites
                val updatedQueue = _ui.value.queue.map { if (it.id == track.id) it.copy(starred = !isFav) else it }
                _ui.update { it.copy(favorites = updatedFavs, queue = updatedQueue) }
            } catch (_: Exception) {}
        }
    }

    fun downloadTrack(track: Track) {
        if (_ui.value.downloadedIds.contains(track.id) || _ui.value.downloadingIds.contains(track.id)) return
        if (prefs.getBoolean("ytm_dl_wifi_only", true) && !isOnUnmeteredWifi()) {
            showToast("Downloads paused on mobile data")
            return
        }
        viewModelScope.launch {
            _ui.update { it.copy(downloadingIds = it.downloadingIds + track.id) }
            try {
                client.downloadTrack(track, offlineDir, downloadBitrateKbps())
                _ui.update { it.copy(downloadedIds = scanOfflineIds(), downloadingIds = it.downloadingIds - track.id) }
                showToast("Downloaded: ${track.title}")
            } catch (e: Exception) {
                _ui.update { it.copy(downloadingIds = it.downloadingIds - track.id) }
                showToast("Download failed: ${e.message}")
            }
        }
    }

    fun downloadAlbum(album: Album) {
        viewModelScope.launch {
            showToast("Downloading ${album.name}...")
            val tracks = client.fetchAlbumTracks(album.id)
            tracks.forEach { downloadTrack(it) }
        }
    }

    fun removeDownload(track: Track) {
        File(offlineDir, "${track.id}.m4a").delete()
        _ui.update { it.copy(downloadedIds = scanOfflineIds()) }
        showToast("Removed offline copy")
    }

    fun createAndAddPlaylist(name: String, track: Track) {
        viewModelScope.launch {
            try {
                client.createPlaylist(name, track.id)
                val pls = client.fetchPlaylists()
                _ui.update { it.copy(playlists = pls) }
                showToast("Added to $name")
            } catch (_: Exception) {}
        }
    }

    fun addTrackToPlaylist(playlist: Playlist, track: Track) {
        viewModelScope.launch {
            try {
                client.addToPlaylist(playlist.id, track.id)
                val pls = client.fetchPlaylists()
                _ui.update { it.copy(playlists = pls) }
                showToast("Added to ${playlist.name}")
            } catch (_: Exception) {}
        }
    }

    fun openAlbum(album: Album) {
        val instantTracks = _ui.value.songs.filter {
            it.albumId == album.id || it.album.equals(album.name, ignoreCase = true)
        }
        _ui.update {
            it.copy(
                navTab = NavTab.LIBRARY,
                subTitle = album.name,
                subTracks = instantTracks,
                currentOpenAlbum = album,
                missingAlbumTracks = emptyList()
            )
        }
        viewModelScope.launch {
            val serverTracks = runCatching { client.fetchAlbumTracks(album.id) }.getOrDefault(emptyList())
            val added = loadAddedTracks().filter { it.albumId == album.id || it.album.equals(album.name, ignoreCase = true) }
            val merged = (if (serverTracks.isNotEmpty()) serverTracks else instantTracks).plus(added).distinctBy { it.id }
            if (_ui.value.currentOpenAlbum?.id == album.id) {
                _ui.update { it.copy(subTracks = merged) }
            }
            if (_ui.value.fetchMissingArt && album.coverArt == null && !_ui.value.coverOverrides.containsKey(album.id)) {
                val art = client.fetchAlbumArtItunes(album.artist, album.name)
                if (art != null) saveCoverOverride(album.id, art)
            }
            if (_ui.value.completeAlbumEnabled) {
                val missing = client.fetchMissingAlbumTracks(album, merged)
                if (_ui.value.currentOpenAlbum?.id == album.id) {
                    _ui.update { it.copy(missingAlbumTracks = missing) }
                }
            }
        }
    }
    fun openAlbumById(albumId: String?, fallbackName: String) {
        if (albumId.isNullOrBlank()) return
        viewModelScope.launch {
            val tracks = client.fetchAlbumTracks(albumId)
            _ui.update { it.copy(navTab = NavTab.LIBRARY, subTitle = fallbackName, subTracks = tracks, sheetOpen = false) }
        }
    }
    fun openPlaylist(playlist: Playlist) {
        viewModelScope.launch {
            val tracks = client.fetchPlaylistTracks(playlist.id)
            _ui.update { it.copy(navTab = NavTab.LIBRARY, subTitle = playlist.name, subTracks = tracks) }
        }
    }
    fun openArtist(artist: Artist) {
        val tracks = _ui.value.songs.filter { it.artist.contains(artist.name, ignoreCase = true) }
        _ui.update { it.copy(navTab = NavTab.LIBRARY, subTitle = artist.name, subTracks = tracks, sheetOpen = false) }
    }
    fun openArtistByName(name: String) {
        val tracks = _ui.value.songs.filter { it.artist.contains(name, ignoreCase = true) }
        _ui.update { it.copy(navTab = NavTab.LIBRARY, subTitle = name, subTracks = tracks, sheetOpen = false) }
    }
    fun clearSubTracks() = _ui.update { it.copy(subTitle = null, subTracks = null, currentOpenAlbum = null, missingAlbumTracks = emptyList()) }

    fun setNavTab(t: NavTab) = _ui.update { it.copy(navTab = t, subTitle = null, subTracks = null) }
    fun setLibTab(t: LibTab) = _ui.update { it.copy(libTab = t) }
    fun setSortMode(m: SortMode) = _ui.update { it.copy(sortMode = m) }
    fun setQuery(q: String) {
        _ui.update { it.copy(query = q, subTitle = null, subTracks = null) }
        if (_ui.value.sourceFilter != "LOCAL") {
            searchYouTubeMusic(q)
        }
    }
    fun setSheetOpen(open: Boolean) = _ui.update { it.copy(sheetOpen = open) }
    fun setSheetTab(t: SheetTab) = _ui.update { it.copy(sheetTab = t) }
    fun toggleLyricPicker(show: Boolean) = _ui.update { it.copy(showLyricPicker = show) }

    fun showToast(msg: String) {
        _ui.update { it.copy(toastMsg = msg) }
        viewModelScope.launch {
            delay(2200)
            _ui.update { if (it.toastMsg == msg) it.copy(toastMsg = null) else it }
        }
    }

    fun pushSync() {
        if (!_ui.value.isLoggedIn) return
        viewModelScope.launch {
            val st = _ui.value
            client.pushSync(
                deviceId = deviceId,
                deviceName = deviceName,
                playing = st.isPlaying,
                positionSec = st.positionMs / 1000.0,
                track = st.currentTrack,
                queueIds = st.queue.map { it.id },
                idx = st.currentIndex
            )
        }
    }

    fun sendRemoteCommand(targetId: String, action: String) {
        viewModelScope.launch { client.sendCommand(targetId, action) }
    }

    fun handoffFrom(dev: SyncDevice) {
        if (dev.playing) sendRemoteCommand(dev.deviceId, "pause")
        val byId = _ui.value.songs.associateBy { it.id }
        val q = dev.queueIds.mapNotNull { byId[it] }
        val startMs = (dev.positionSec * 1000).toLong()
        if (q.isNotEmpty() && q.getOrNull(dev.idx)?.id == dev.trackId) {
            playList(q, dev.idx, false, startMs)
        } else if (dev.trackId != null) {
            byId[dev.trackId]?.let { playList(listOf(it), 0, false, startMs) }
        }
    }

    fun refreshTasteShelves() {
        val pool = (_ui.value.songs + _ui.value.ytmLiked).distinctBy { it.id }
        val albumPool = (_ui.value.recentAlbums + _ui.value.frequentAlbums + _ui.value.albums).distinctBy { it.id }
        val picks = if (pool.isNotEmpty()) pool.shuffled(kotlin.random.Random(launchSeed)).take(20) else emptyList()
        val dial = if (albumPool.isNotEmpty()) albumPool.shuffled(kotlin.random.Random(launchSeed + 1L)).take(9) else emptyList()
        if (pool.isEmpty() && albumPool.isEmpty()) return
        _ui.update {
            it.copy(
                onRepeatTracks = tasteEngine.onRepeat(pool, 12),
                rediscoverTracks = tasteEngine.rediscover(pool, 12),
                smartMixTracks = tasteEngine.smartMix(pool, 20),
                noSkipTracks = tasteEngine.noSkipBangers(pool, 15),
                unheardTracks = tasteEngine.unheardGems(pool, 15),
                homeQuickPicks = picks,
                homeSpeedDial = dial
            )
        }
    }

    fun refreshStatsSummary() {
        val pool = (_ui.value.songs + _ui.value.ytmLiked).distinctBy { it.id }
        _ui.update { it.copy(statsSummary = tasteEngine.getStatsSummary(pool)) }
    }

    fun loadTrackInsights(track: Track) {
        viewModelScope.launch {
            _ui.update { it.copy(isLoadingInsights = true, trackInsights = null) }
            val insights = runCatching { client.fetchTrackInsights(track) }.getOrNull()
            _ui.update { it.copy(isLoadingInsights = false, trackInsights = insights) }
        }
    }

    fun switchTrackSource(track: Track, toYtm: Boolean) {
        val currentlyYtm = track.id.startsWith("ytm:")
        if (currentlyYtm == toYtm || _ui.value.isSwitchingSource) return
        viewModelScope.launch {
            _ui.update { it.copy(isSwitchingSource = true) }
            val posMs = controller?.currentPosition ?: 0L
            val target: Track? = if (toYtm) {
                val results = runCatching { ytmClient.searchSongs("${track.title} ${track.artist}") }.getOrDefault(emptyList())
                val best = results.firstOrNull()
                if (best != null) {
                    val u = ytmClient.resolveStreamUrl(best.id)
                    if (u != null) ytmStreamCache[best.id] = u
                }
                best
            } else {
                val cleanTitle = track.title.lowercase().trim()
                val cleanArtist = track.artist.lowercase().trim()
                _ui.value.songs.firstOrNull {
                    it.title.lowercase().contains(cleanTitle) &&
                        (cleanArtist.isBlank() || it.artist.lowercase().contains(cleanArtist.substringBefore(",")))
                } ?: _ui.value.songs.firstOrNull { it.title.lowercase().contains(cleanTitle) }
            }
            if (target == null) {
                showToast(if (toYtm) "Not found on YouTube Music" else "Not found on Pi server")
                _ui.update { it.copy(isSwitchingSource = false) }
                return@launch
            }
            val curQueue = _ui.value.queue.toMutableList()
            val idx = _ui.value.currentIndex
            if (idx in curQueue.indices) {
                curQueue[idx] = target
                _ui.update { it.copy(queue = curQueue, isSwitchingSource = false) }
                controller?.replaceMediaItem(idx, buildMediaItem(target))
                controller?.seekTo(idx, posMs.coerceAtLeast(0L))
                controller?.play()
                onTrackChanged(target)
                showToast(if (toYtm) "Switched to YouTube Music" else "Switched to Pi server")
            } else {
                _ui.update { it.copy(isSwitchingSource = false) }
                playList(listOf(target), 0, false, posMs)
            }
        }
    }

    fun applySmoothFlowQueue() {
        val st = _ui.value
        val curIdx = st.currentIndex
        if (st.queue.size <= curIdx + 2 || curIdx < 0) {
            showToast("Need more upcoming tracks for Smooth Flow")
            return
        }
        val head = st.queue.take(curIdx + 1)
        val tail = tasteEngine.smoothFlowOrder(st.queue.drop(curIdx + 1))
        val reordered = head + tail
        _ui.update { it.copy(queue = reordered) }
        val ctrl = controller
        if (ctrl != null) {
            val keepPos = ctrl.currentPosition
            val wasPlaying = ctrl.isPlaying
            ctrl.setMediaItems(reordered.map { buildMediaItem(it) }, curIdx, keepPos)
            ctrl.prepare()
            if (wasPlaying) ctrl.play()
        }
        savePersistentQueue()
        showToast("Queue smoothed for flow")
    }

    private fun onAutoplayQueueEnd() {
        val cur = _ui.value.currentTrack ?: return
        if (lastAutoplayTrackId == cur.id) return
        lastAutoplayTrackId = cur.id
        viewModelScope.launch {
            val mode = _ui.value.autoplaySourceMode
            val isYtm = cur.id.startsWith("ytm:")
            val existingIds = _ui.value.queue.map { it.id }.toSet()
            val candidates = mutableListOf<Track>()

            if (mode == "Mix Pi + YTM" || !isYtm) {
                val piSimilar = runCatching { client.fetchSimilarSongs(cur.id, 10) }.getOrDefault(emptyList())
                candidates += piSimilar
                if (candidates.isEmpty()) {
                    candidates += tasteEngine.smartMix(_ui.value.songs, 10)
                }
            }
            if (mode == "Mix Pi + YTM" || isYtm) {
                val ytmQuery = "${cur.artist.substringBefore(",")} ${cur.title}"
                val ytmRes = runCatching { ytmClient.searchSongs(ytmQuery) }.getOrDefault(emptyList())
                candidates += ytmRes.take(8)
            }

            val additions = candidates.filter { it.id !in existingIds }.distinctBy { it.id }.take(8)
            if (additions.isNotEmpty()) {
                val firstYtm = additions.firstOrNull { it.id.startsWith("ytm:") }
                if (firstYtm != null && ytmStreamCache[firstYtm.id] == null) {
                    ytmClient.resolveStreamUrl(firstYtm.id)?.let { ytmStreamCache[firstYtm.id] = it }
                }
                val newQueue = _ui.value.queue + additions
                val nextIdx = _ui.value.queue.size
                _ui.update { it.copy(queue = newQueue) }
                controller?.addMediaItems(additions.map { buildMediaItem(it) })
                controller?.seekTo(nextIdx, 0L)
                controller?.play()
                showToast("Autoplay radio: +${additions.size} tracks")
            }
        }
    }

    fun triggerPiRescan() {
        viewModelScope.launch {
            val ok = runCatching { client.triggerScan() }.getOrDefault(false)
            showToast(if (ok) "Pi library rescan started" else "Rescan request failed")
        }
    }

    fun setStereoBalance(balance: Float) {
        val b = balance.coerceIn(-1f, 1f)
        prefs.edit().putFloat("ytm_stereo_balance", b).apply()
        PlaybackService.applyAudioSettings(getApplication())
        _ui.update { it.copy(stereoBalance = b) }
    }

    private fun enforceStorageCap() {
        viewModelScope.launch(Dispatchers.IO) {
            val capBytes = when (_ui.value.storageCapGb) {
                "2 GB" -> 2L * 1024 * 1024 * 1024
                "5 GB" -> 5L * 1024 * 1024 * 1024
                "10 GB" -> 10L * 1024 * 1024 * 1024
                else -> Long.MAX_VALUE
            }
            val files = offlineDir.listFiles()?.sortedBy { it.lastModified() }?.toMutableList() ?: mutableListOf()
            var total = files.sumOf { it.length() }
            while (total > capBytes && files.isNotEmpty()) {
                val oldest = files.removeAt(0)
                total -= oldest.length()
                oldest.delete()
            }
            _ui.update { it.copy(downloadedIds = scanOfflineIds(), offlineBytesUsed = computeOfflineBytes()) }
        }
    }

    private fun savePersistentQueue() {
        if (!_ui.value.persistentQueue) return
        val st = _ui.value
        val arr = JSONArray()
        st.queue.take(60).forEach { t ->
            arr.put(JSONObject().apply {
                put("id", t.id)
                put("title", t.title)
                put("artist", t.artist)
                put("album", t.album)
                put("coverArt", t.coverArt ?: "")
                put("durationSec", t.durationSec)
                put("starred", t.starred)
            })
        }
        prefs.edit()
            .putString("ytm_saved_queue", arr.toString())
            .putInt("ytm_saved_queue_idx", st.currentIndex)
            .apply()
    }

    private fun restorePersistentQueue() {
        val raw = prefs.getString("ytm_saved_queue", null) ?: return
        val idx = prefs.getInt("ytm_saved_queue_idx", 0)
        runCatching {
            val arr = JSONArray(raw)
            val list = mutableListOf<Track>()
            for (i in 0 until arr.length()) {
                val o = arr.getJSONObject(i)
                list.add(
                    Track(
                        id = o.getString("id"),
                        title = o.getString("title"),
                        artist = o.getString("artist"),
                        album = o.optString("album", ""),
                        coverArt = o.optString("coverArt", "").ifBlank { null },
                        durationSec = o.optInt("durationSec", 0),
                        starred = o.optBoolean("starred", false)
                    )
                )
            }
            if (list.isNotEmpty()) {
                val safeIdx = idx.coerceIn(0, list.lastIndex)
                _ui.update { it.copy(queue = list, currentIndex = safeIdx) }
                controller?.setMediaItems(list.map { buildMediaItem(it) }, safeIdx, 0L)
                controller?.prepare()
            }
        }
    }

    private fun trackToJson(t: Track) = JSONObject().apply {
        put("id", t.id)
        put("title", t.title)
        put("artist", t.artist)
        put("album", t.album)
        put("coverArt", t.coverArt ?: "")
        put("durationSec", t.durationSec)
        put("starred", t.starred)
    }

    private fun jsonToTrack(o: JSONObject) = Track(
        id = o.getString("id"),
        title = o.getString("title"),
        artist = o.getString("artist"),
        album = o.optString("album", ""),
        coverArt = o.optString("coverArt", "").ifBlank { null },
        durationSec = o.optInt("durationSec", 0),
        starred = o.optBoolean("starred", false)
    )

    private fun albumToJson(a: Album) = JSONObject().apply {
        put("id", a.id)
        put("name", a.name)
        put("artist", a.artist)
        put("coverArt", a.coverArt ?: "")
        put("songCount", a.songCount)
    }

    private fun jsonToAlbum(o: JSONObject) = Album(
        id = o.getString("id"),
        name = o.getString("name"),
        artist = o.getString("artist"),
        coverArt = o.optString("coverArt", "").ifBlank { null },
        songCount = o.optInt("songCount", 0)
    )

    private fun saveLibraryCache() {
        val st = _ui.value
        if (st.songs.isEmpty() && st.albums.isEmpty()) return
        viewModelScope.launch(Dispatchers.IO) {
            runCatching {
                val root = JSONObject().apply {
                    put("songs", JSONArray().apply { st.songs.take(300).forEach { put(trackToJson(it)) } })
                    put("albums", JSONArray().apply { st.albums.take(150).forEach { put(albumToJson(it)) } })
                    put("recentAlbums", JSONArray().apply { st.recentAlbums.forEach { put(albumToJson(it)) } })
                    put("frequentAlbums", JSONArray().apply { st.frequentAlbums.forEach { put(albumToJson(it)) } })
                    put("newestAlbums", JSONArray().apply { st.newestAlbums.forEach { put(albumToJson(it)) } })
                    put("favorites", JSONArray().apply { st.favorites.take(100).forEach { put(trackToJson(it)) } })
                }
                File(getApplication<Application>().filesDir, "library_cache.json").writeText(root.toString())
            }
        }
    }

    private fun loadLibraryCache() {
        runCatching {
            val f1 = File(getApplication<Application>().filesDir, "library_cache.json")
            val f2 = File(getApplication<Application>().cacheDir, "library_cache.json")
            val file = if (f1.exists()) f1 else f2
            if (!file.exists()) return
            val root = JSONObject(file.readText())
            fun parseTracks(key: String): List<Track> {
                val arr = root.optJSONArray(key) ?: return emptyList()
                return (0 until arr.length()).map { jsonToTrack(arr.getJSONObject(it)) }
            }
            fun parseAlbums(key: String): List<Album> {
                val arr = root.optJSONArray(key) ?: return emptyList()
                return (0 until arr.length()).map { jsonToAlbum(arr.getJSONObject(it)) }
            }
            val cachedSongs = parseTracks("songs")
            if (cachedSongs.isNotEmpty()) {
                _ui.update {
                    it.copy(
                        songs = cachedSongs,
                        albums = parseAlbums("albums"),
                        recentAlbums = parseAlbums("recentAlbums"),
                        frequentAlbums = parseAlbums("frequentAlbums"),
                        newestAlbums = parseAlbums("newestAlbums"),
                        favorites = parseTracks("favorites")
                    )
                }
                refreshTasteShelves()
            }
        }
    }

    fun resolveCoverUrl(coverArt: String?, size: Int = 600): String? {
        if (coverArt.isNullOrBlank()) return null
        val effectiveSize = if (prefs.getBoolean("ytm_no_cover_preload", false) && !isOnUnmeteredWifi()) size.coerceAtMost(180) else size
        val safeKey = coverArt.replace(Regex("[^a-zA-Z0-9._-]"), "_")
        val staged = File(artStagingDir, "$safeKey.jpg")
        if (staged.exists() && staged.length() > 0L) return Uri.fromFile(staged).toString()
        val cached = File(artCacheDir, "$safeKey.jpg")
        if (cached.exists() && cached.length() > 0L) return Uri.fromFile(cached).toString()
        _ui.value.coverOverrides[coverArt]?.let { return it }
        if (coverArt.startsWith("http://") || coverArt.startsWith("https://")) return coverArt
        return client.coverUrl(coverArt, effectiveSize)
    }

    fun rescanAllAlbumArtMusicBrainz() {
        if (_ui.value.isRescanningArt) return
        viewModelScope.launch {
            val albums = _ui.value.albums
            if (albums.isEmpty()) {
                showToast("No albums loaded yet")
                return@launch
            }
            _ui.update { it.copy(isRescanningArt = true, artScanProgress = "0/${albums.size}") }
            var fetched = 0
            var relayed = 0
            albums.forEachIndexed { idx, alb ->
                _ui.update { it.copy(artScanProgress = "${idx + 1}/${albums.size}: ${alb.name}") }
                val url = client.fetchAlbumArtMusicBrainz(alb.artist, alb.name)
                if (url != null) {
                    val safeKey = alb.id.replace(Regex("[^a-zA-Z0-9._-]"), "_")
                    val staged = File(artStagingDir, "$safeKey.jpg")
                    if (client.downloadImageToFile(url, staged)) {
                        fetched++
                        saveCoverOverride(alb.id, url)
                        // Also cache a copy if smartArtCache is on
                        if (_ui.value.smartArtCache) {
                            runCatching { staged.copyTo(File(artCacheDir, "$safeKey.jpg"), overwrite = true) }
                        }
                        // Relay to Pi; delete staged copy once Pi confirms
                        if (client.relayArtToPi(alb.id, alb.name, alb.artist, staged)) {
                            staged.delete()
                            relayed++
                        }
                    }
                }
                delay(250) // Polite MusicBrainz rate limit
            }
            _ui.update {
                it.copy(
                    isRescanningArt = false,
                    artScanProgress = "",
                    stagedArtCount = artStagingDir.listFiles()?.size ?: 0
                )
            }
            showToast("Rescanned: $fetched covers ($relayed relayed to Pi)")
        }
    }

    private fun flushPendingArtRelay() {
        val files = artStagingDir.listFiles()?.filter { it.isFile && it.length() > 0 } ?: return
        if (files.isEmpty()) return
        viewModelScope.launch {
            val byId = _ui.value.albums.associateBy { it.id.replace(Regex("[^a-zA-Z0-9._-]"), "_") }
            for (f in files) {
                val alb = byId[f.nameWithoutExtension] ?: continue
                if (client.relayArtToPi(alb.id, alb.name, alb.artist, f)) {
                    f.delete()
                }
            }
            _ui.update { it.copy(stagedArtCount = artStagingDir.listFiles()?.size ?: 0) }
        }
    }

    private fun cacheSmartAlbumArt() {
        viewModelScope.launch(Dispatchers.IO) {
            val priorityTargets = buildList {
                _ui.value.recentAlbums.take(12).forEach { add(it.coverArt ?: it.id) }
                _ui.value.frequentAlbums.take(12).forEach { add(it.coverArt ?: it.id) }
                _ui.value.smartMixTracks.take(15).forEach { add(it.coverArt ?: it.albumId ?: it.id) }
                _ui.value.favorites.take(15).forEach { add(it.coverArt ?: it.albumId ?: it.id) }
            }.distinct()
            for (key in priorityTargets) {
                val safeKey = key.replace(Regex("[^a-zA-Z0-9._-]"), "_")
                val dst = File(artCacheDir, "$safeKey.jpg")
                if (dst.exists() && dst.length() > 0L) continue
                val url = _ui.value.coverOverrides[key] ?: client.coverUrl(key, 600) ?: continue
                client.downloadImageToFile(url, dst)
            }
            // Enforce 80 MB LRU cap on smart art cache
            val files = artCacheDir.listFiles()?.sortedBy { it.lastModified() }?.toMutableList() ?: mutableListOf()
            var total = files.sumOf { it.length() }
            val cap = 80L * 1024 * 1024
            while (total > cap && files.isNotEmpty()) {
                val old = files.removeAt(0)
                total -= old.length()
                old.delete()
            }
        }
    }

    fun analyzeDuplicates() {
        val groups = _ui.value.songs.groupBy { t ->
            val cleanTitle = t.title.lowercase()
                .replace(Regex("\\(.*?\\)|\\[.*?\\]"), "")
                .replace(Regex("[^a-z0-9]"), "")
            val cleanArtist = t.artist.lowercase()
                .substringBefore(",").substringBefore("&")
                .replace(Regex("[^a-z0-9]"), "")
            "$cleanTitle|$cleanArtist"
        }.values.filter { it.size >= 2 }
            .map { cluster ->
                // Sort so best copy is first (starred > local Pi > higher duration)
                cluster.sortedWith(
                    compareByDescending<Track> { it.starred }
                        .thenBy { it.id.startsWith("ytm:") }
                        .thenByDescending { it.durationSec }
                )
            }
        _ui.update { it.copy(duplicateGroups = groups) }
    }

    fun deleteDuplicateTrack(track: Track) {
        viewModelScope.launch {
            File(offlineDir, "${track.id}.m4a").delete()
            val added = loadAddedTracks().filterNot { it.id == track.id }
            saveAddedTracksList(added)
            addHiddenTrackId(track.id)
            client.relayDeleteTrackToPi(track.id)
            _ui.update { st ->
                st.copy(
                    songs = st.songs.filterNot { it.id == track.id },
                    downloadedIds = scanOfflineIds(),
                    offlineBytesUsed = computeOfflineBytes()
                )
            }
            analyzeDuplicates()
            showToast("Removed duplicate: ${track.title}")
        }
    }

    fun autoCleanAllDuplicates() {
        val toRemove = _ui.value.duplicateGroups.flatMap { it.drop(1) }
        if (toRemove.isEmpty()) return
        viewModelScope.launch {
            toRemove.forEach { t ->
                File(offlineDir, "${t.id}.m4a").delete()
                addHiddenTrackId(t.id)
                client.relayDeleteTrackToPi(t.id)
            }
            val removeIds = toRemove.map { it.id }.toSet()
            saveAddedTracksList(loadAddedTracks().filterNot { it.id in removeIds })
            _ui.update { st ->
                st.copy(
                    songs = st.songs.filterNot { it.id in removeIds },
                    downloadedIds = scanOfflineIds(),
                    offlineBytesUsed = computeOfflineBytes()
                )
            }
            analyzeDuplicates()
            showToast("Cleaned ${toRemove.size} duplicate tracks")
        }
    }

    private fun addHiddenTrackId(id: String) {
        val set = loadHiddenTrackIds() + id
        runCatching {
            val arr = JSONArray().apply { set.forEach { put(it) } }
            File(getApplication<Application>().filesDir, "hidden_tracks.json").writeText(arr.toString())
        }
    }

    private fun loadHiddenTrackIds(): Set<String> = runCatching {
        val f = File(getApplication<Application>().filesDir, "hidden_tracks.json")
        if (!f.exists()) return emptySet()
        val arr = JSONArray(f.readText())
        (0 until arr.length()).map { arr.getString(it) }.toSet()
    }.getOrDefault(emptySet())

    private fun saveAddedTracksList(list: List<Track>) {
        runCatching {
            val arr = JSONArray().apply { list.forEach { put(trackToJson(it)) } }
            File(getApplication<Application>().filesDir, "added_tracks.json").writeText(arr.toString())
        }
    }

    fun fetchMissingAlbumArtAll() {
        viewModelScope.launch {
            showToast("Fetching missing album art...")
            var count = 0
            val albums = _ui.value.albums.filter { it.coverArt == null && !_ui.value.coverOverrides.containsKey(it.id) }.take(40)
            for (alb in albums) {
                val url = client.fetchAlbumArtItunes(alb.artist, alb.name)
                if (url != null) {
                    saveCoverOverride(alb.id, url)
                    count++
                }
            }
            val tracks = _ui.value.songs.filter { it.coverArt == null && !_ui.value.coverOverrides.containsKey(it.id) }.take(40)
            for (tr in tracks) {
                val url = client.fetchAlbumArtItunes(tr.artist, tr.album.ifBlank { tr.title })
                if (url != null) {
                    saveCoverOverride(tr.id, url)
                    count++
                }
            }
            showToast(if (count > 0) "Fetched $count missing covers" else "All covers already up to date")
        }
    }

    fun playMissingTrack(track: Track) {
        viewModelScope.launch {
            showToast("Finding ${track.title}...")
            val match = runCatching { ytmClient.searchSongs("${track.title} ${track.artist}").firstOrNull() }.getOrNull()
            if (match != null) {
                playList(listOf(match), 0)
            } else {
                showToast("Could not find stream for ${track.title}")
            }
        }
    }

    fun addMissingTrackToDb(track: Track) {
        if (_ui.value.addingTrackIds.contains(track.id)) return
        viewModelScope.launch {
            _ui.update { it.copy(addingTrackIds = it.addingTrackIds + track.id) }
            val match = runCatching { ytmClient.searchSongs("${track.title} ${track.artist}").firstOrNull() }.getOrNull()
            if (match == null) {
                showToast("Could not find ${track.title} to add")
                _ui.update { it.copy(addingTrackIds = it.addingTrackIds - track.id) }
                return@launch
            }
            val streamUrl = ytmClient.resolveStreamUrl(match.id)
            if (streamUrl == null) {
                showToast("Stream unavailable for ${track.title}")
                _ui.update { it.copy(addingTrackIds = it.addingTrackIds - track.id) }
                return@launch
            }
            val addedTrack = track.copy(
                id = match.id,
                coverArt = track.coverArt ?: match.coverArt,
                durationSec = if (track.durationSec > 0) track.durationSec else match.durationSec
            )
            val dlOk = withContext(Dispatchers.IO) {
                runCatching {
                    val out = File(offlineDir, "${addedTrack.id}.m4a")
                    java.net.URL(streamUrl).openStream().use { inp ->
                        out.outputStream().use { outp -> inp.copyTo(outp) }
                    }
                    out.length() > 0
                }.getOrDefault(false)
            }
            if (dlOk) {
                saveAddedTrack(addedTrack)
                _ui.update { st ->
                    st.copy(
                        songs = (st.songs + addedTrack).distinctBy { it.id },
                        subTracks = st.subTracks?.let { (it + addedTrack).distinctBy { t -> t.id } },
                        missingAlbumTracks = st.missingAlbumTracks.filterNot { it.id == track.id },
                        downloadedIds = scanOfflineIds(),
                        offlineBytesUsed = computeOfflineBytes(),
                        addingTrackIds = st.addingTrackIds - track.id
                    )
                }
                showToast("Added \"${track.title}\" to Sonora DB")
            } else {
                _ui.update { it.copy(addingTrackIds = it.addingTrackIds - track.id) }
                showToast("Download failed for ${track.title}")
            }
        }
    }

    private fun saveCoverOverride(key: String, url: String) {
        val updated = _ui.value.coverOverrides + (key to url)
        _ui.update { it.copy(coverOverrides = updated) }
        viewModelScope.launch(Dispatchers.IO) {
            runCatching {
                val obj = JSONObject()
                updated.forEach { (k, v) -> obj.put(k, v) }
                File(getApplication<Application>().filesDir, "cover_overrides.json").writeText(obj.toString())
            }
        }
    }

    private fun loadCoverOverrides() {
        runCatching {
            val f = File(getApplication<Application>().filesDir, "cover_overrides.json")
            if (!f.exists()) return
            val obj = JSONObject(f.readText())
            val map = mutableMapOf<String, String>()
            obj.keys().forEach { k -> map[k] = obj.getString(k) }
            _ui.update { it.copy(coverOverrides = map) }
        }
    }

    private fun saveAddedTrack(t: Track) {
        val list = (loadAddedTracks() + t).distinctBy { it.id }
        runCatching {
            val arr = JSONArray().apply { list.forEach { put(trackToJson(it)) } }
            File(getApplication<Application>().filesDir, "added_tracks.json").writeText(arr.toString())
        }
    }

    private fun loadAddedTracks(): List<Track> {
        return runCatching {
            val f = File(getApplication<Application>().filesDir, "added_tracks.json")
            if (!f.exists()) return emptyList()
            val arr = JSONArray(f.readText())
            (0 until arr.length()).map { jsonToTrack(arr.getJSONObject(it)) }
        }.getOrDefault(emptyList())
    }
}
