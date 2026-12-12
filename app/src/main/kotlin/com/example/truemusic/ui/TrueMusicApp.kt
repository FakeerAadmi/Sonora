package com.example.truemusic.ui

import android.annotation.SuppressLint
import android.webkit.CookieManager
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.activity.compose.BackHandler
import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.automirrored.rounded.PlaylistAdd
import androidx.compose.material.icons.automirrored.rounded.PlaylistPlay
import androidx.compose.material.icons.automirrored.rounded.QueueMusic
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.LocalView
import com.example.truemusic.data.TrackInsights
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.lerp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import coil.compose.AsyncImage
import com.example.truemusic.data.Album
import com.example.truemusic.data.Artist
import com.example.truemusic.data.Playlist
import com.example.truemusic.data.SyncDevice
import com.example.truemusic.data.Track
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.roundToInt
import kotlin.math.sin

// Sonora OLED design tokens
private val OledBlack = Color(0xFF030303)
private val SurfaceDark = Color(0xFF141416)
private val SurfaceHigh = Color(0xFF212124)
private val White8 = Color.White.copy(alpha = 0.08f)
private val White12 = Color.White.copy(alpha = 0.12f)
private val White25 = Color.White.copy(alpha = 0.25f)
private val White70 = Color.White.copy(alpha = 0.70f)
private val YtRed = Color(0xFFFF0033)
private val AvatarOrange = Color(0xFFD84315)
private val LocalTrackSwipeHandler = staticCompositionLocalOf<((Track) -> Unit)?> { null }
private val LocalAccentColor = staticCompositionLocalOf { YtRed }

private enum class SettingsPage {
    MAIN, PRO, GENERAL, PLAYBACK, DATA_SAVING, DOWNLOADS, NOTIFICATIONS, PRIVACY, RECOMMENDATIONS, ABOUT
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TrueMusicApp(vm: TrueMusicViewModel) {
    val ui by vm.ui.collectAsState()
    val accentCol = when (ui.accentColorName) {
        "Monochrome White" -> Color.White
        "Mint" -> Color(0xFF4ADE80)
        "Amber" -> Color(0xFFFFB74D)
        "Violet" -> Color(0xFFB388FF)
        else -> YtRed
    }
    val swipeHandler: ((Track) -> Unit)? = when (ui.swipeAction) {
        "Play Next" -> { t -> vm.playNext(t) }
        "Add to Queue" -> { t -> vm.addToQueue(t) }
        else -> null
    }
    CompositionLocalProvider(
        LocalTrackSwipeHandler provides swipeHandler,
        LocalAccentColor provides accentCol
    ) {
    var menuTrack by remember { mutableStateOf<Track?>(null) }
    var playlistTargetTrack by remember { mutableStateOf<Track?>(null) }
    var showEqSheet by remember { mutableStateOf(false) }
    var showAccountMenu by remember { mutableStateOf(false) }
    var showStatsSheet by remember { mutableStateOf(false) }
    var showYtmLogin by remember { mutableStateOf(false) }
    var settingsPage by remember { mutableStateOf<SettingsPage?>(null) }
    var searchExpanded by remember { mutableStateOf(false) }

    val hostView = LocalView.current
    DisposableEffect(ui.keepScreenOn, ui.sheetOpen) {
        hostView.keepScreenOn = ui.keepScreenOn && ui.sheetOpen
        onDispose { hostView.keepScreenOn = false }
    }

    val hasBackTarget = showYtmLogin || showEqSheet || settingsPage != null || showAccountMenu ||
        ui.sheetOpen || ui.subTitle != null || searchExpanded || ui.query.isNotBlank() || ui.navTab != ui.startPage
    BackHandler(enabled = hasBackTarget) {
        when {
            showYtmLogin -> showYtmLogin = false
            showEqSheet -> showEqSheet = false
            settingsPage != null -> settingsPage = if (settingsPage == SettingsPage.MAIN) null else SettingsPage.MAIN
            showAccountMenu -> showAccountMenu = false
            ui.sheetOpen -> vm.setSheetOpen(false)
            ui.subTitle != null -> vm.clearSubTracks()
            searchExpanded || ui.query.isNotBlank() -> {
                searchExpanded = false
                vm.setQuery("")
            }
            ui.navTab != ui.startPage -> vm.setNavTab(ui.startPage)
        }
    }

    if (!ui.isLoggedIn) {
        LoginScreen(
            defaultUrl = ui.serverUrl,
            defaultUser = ui.username,
            isConnecting = ui.isConnecting,
            error = ui.loginError,
            onConnect = { u, usr, pwd -> vm.login(u, usr, pwd) }
        )
        return@CompositionLocalProvider
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(OledBlack)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.systemBars)
        ) {
            // Contextual Sonora Top Bar (56dp)
            YtmTopBar(
                navTab = ui.navTab,
                subTitle = ui.subTitle,
                username = ui.username,
                query = ui.query,
                searchExpanded = searchExpanded,
                isLoading = ui.isLoadingLibrary,
                onToggleSearch = {
                    searchExpanded = !searchExpanded
                    if (!searchExpanded) vm.setQuery("")
                },
                onQueryChange = { vm.setQuery(it) },
                onRefresh = { vm.loadLibrary() },
                onOpenAccount = { showAccountMenu = true }
            )

            // Main Content Area with smooth Crossfade
            Box(modifier = Modifier.weight(1f)) {
                val bottomOverlayPad = if (ui.currentTrack != null && !ui.sheetOpen) 144.dp else 78.dp
                if (ui.subTitle != null) {
                    val subList = ui.subTracks ?: emptyList()
                    SubTrackListView(
                        title = ui.subTitle!!,
                        tracks = subList,
                        missingTracks = ui.missingAlbumTracks,
                        addingTrackIds = ui.addingTrackIds,
                        currentId = ui.currentTrack?.id,
                        downloadedIds = ui.downloadedIds,
                        downloadingIds = ui.downloadingIds,
                        bottomPad = bottomOverlayPad,
                        coverUrl = { vm.resolveCoverUrl(it) },
                        onBack = { vm.clearSubTracks() },
                        onPlay = { idx -> vm.playList(subList, idx) },
                        onPlayMissing = { vm.playMissingTrack(it) },
                        onAddMissing = { vm.addMissingTrackToDb(it) },
                        onShuffle = { vm.playList(subList, 0, shuffle = true) },
                        onDownloadAll = { subList.forEach { vm.downloadTrack(it) } },
                        onMore = { menuTrack = it }
                    )
                } else {
                    Crossfade(
                        targetState = ui.navTab,
                        animationSpec = tween(220),
                        label = "navTabCrossfade"
                    ) { tab ->
                        when (tab) {
                            NavTab.HOME -> HomeFeedScreen(
                                ui = ui,
                                bottomPad = bottomOverlayPad,
                                coverUrl = { vm.resolveCoverUrl(it, 400) },
                                onOpenAlbum = { vm.openAlbum(it) },
                                onPlayTrack = { list, idx -> vm.playList(list, idx) },
                                onShuffleAll = { vm.playList(ui.songs, 0, shuffle = true) },
                                onGoTab = { vm.setNavTab(it) },
                                onSetSource = { vm.setSourceFilter(it) },
                                onRetry = { vm.loadLibrary() },
                                onMore = { menuTrack = it }
                            )
                            NavTab.LIBRARY -> LibraryScreen(
                                ui = ui,
                                bottomPad = bottomOverlayPad,
                                coverUrl = { vm.client.coverUrl(it) },
                                onSetLibTab = { vm.setLibTab(it) },
                                onSetSort = { vm.setSortMode(it) },
                                onPlayTrack = { list, idx -> vm.playList(list, idx) },
                                onOpenAlbum = { vm.openAlbum(it) },
                                onOpenArtist = { vm.openArtist(it) },
                                onOpenPlaylist = { vm.openPlaylist(it) },
                                onMore = { menuTrack = it }
                            )
                            NavTab.LIKED -> LikedScreen(
                                tracks = ui.favorites,
                                currentId = ui.currentTrack?.id,
                                downloadedIds = ui.downloadedIds,
                                downloadingIds = ui.downloadingIds,
                                bottomPad = bottomOverlayPad,
                                coverUrl = { vm.client.coverUrl(it) },
                                onPlay = { idx -> vm.playList(ui.favorites, idx) },
                                onShuffle = { vm.playList(ui.favorites, 0, shuffle = true) },
                                onMore = { menuTrack = it }
                            )
                            NavTab.DOWNLOADS -> DownloadsScreen(
                                songs = ui.songs,
                                downloadedIds = ui.downloadedIds,
                                downloadingIds = ui.downloadingIds,
                                currentId = ui.currentTrack?.id,
                                bottomPad = bottomOverlayPad,
                                coverUrl = { vm.client.coverUrl(it) },
                                onPlay = { list, idx -> vm.playList(list, idx) },
                                onShuffle = { list -> vm.playList(list, 0, shuffle = true) },
                                onMore = { menuTrack = it }
                            )
                        }
                    }
                }
            }
        }

        // Floating Glassy Mini-Player + Floating Pill Bottom Bar (Sonora)
        val navTint by animateColorAsState(
            targetValue = if (ui.currentTrack != null) lerp(Color(0xFF2C2C32), ui.dynamicColor, 0.38f) else Color(0xFF2C2C32),
            animationSpec = tween(550),
            label = "navActiveTint"
        )
        Column(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .windowInsetsPadding(WindowInsets.navigationBars)
                .padding(horizontal = 8.dp, vertical = 6.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            AnimatedVisibility(
                visible = ui.currentTrack != null && !ui.sheetOpen,
                enter = slideInVertically(initialOffsetY = { it / 2 }) + fadeIn(),
                exit = slideOutVertically(targetOffsetY = { it / 2 }) + fadeOut()
            ) {
                ui.currentTrack?.let { cur ->
                    FloatingMiniPlayer(
                        track = cur,
                        isPlaying = ui.isPlaying,
                        progressFlow = vm.progress,
                        dynamicColor = if (ui.dynamicThemeEnabled && ui.miniplayerDynamic) ui.dynamicColor else SurfaceDark,
                        coverUrl = vm.resolveCoverUrl(cur.coverArt, 180),
                        onTap = { vm.setSheetOpen(true) },
                        onTogglePlay = { vm.togglePlayPause() },
                        onNext = { vm.next() },
                        onPrev = { vm.prev() }
                    )
                }
            }

            // Floating Pill Bottom Navigation Bar
            Surface(
                shape = RoundedCornerShape(28.dp),
                color = SurfaceDark.copy(alpha = 0.94f),
                border = BorderStroke(1.dp, White12),
                shadowElevation = 10.dp,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(60.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxSize(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceEvenly
                ) {
                    FloatingNavTab(
                        selected = ui.navTab == NavTab.HOME && ui.subTitle == null,
                        activeTint = navTint,
                        icon = if (ui.navTab == NavTab.HOME && ui.subTitle == null) YtmIcons.HomeFilled else YtmIcons.HomeOutline,
                        label = "Home",
                        onClick = { vm.clearSubTracks(); vm.setNavTab(NavTab.HOME) }
                    )
                    FloatingNavTab(
                        selected = ui.navTab == NavTab.LIBRARY && ui.subTitle == null,
                        activeTint = navTint,
                        icon = if (ui.navTab == NavTab.LIBRARY && ui.subTitle == null) YtmIcons.LibraryFilled else YtmIcons.LibraryOutline,
                        label = "Library",
                        onClick = { vm.clearSubTracks(); vm.setNavTab(NavTab.LIBRARY) }
                    )
                    FloatingNavTab(
                        selected = ui.navTab == NavTab.LIKED && ui.subTitle == null,
                        activeTint = navTint,
                        icon = if (ui.navTab == NavTab.LIKED && ui.subTitle == null) YtmIcons.ThumbUpFilled else YtmIcons.ThumbUpOutline,
                        label = "Liked",
                        onClick = { vm.clearSubTracks(); vm.setNavTab(NavTab.LIKED) }
                    )
                    FloatingNavTab(
                        selected = ui.navTab == NavTab.DOWNLOADS && ui.subTitle == null,
                        activeTint = navTint,
                        icon = Icons.Rounded.DownloadForOffline,
                        label = "Offline",
                        onClick = { vm.clearSubTracks(); vm.setNavTab(NavTab.DOWNLOADS) }
                    )
                }
            }
        }

        // Fullscreen Now Playing Sheet with interactive drag-to-dismiss & morphing UP NEXT drawer
        AnimatedVisibility(
            visible = ui.sheetOpen && ui.currentTrack != null,
            enter = slideInVertically(
                initialOffsetY = { it },
                animationSpec = spring(dampingRatio = 0.88f, stiffness = Spring.StiffnessMediumLow)
            ) + fadeIn(tween(220)),
            exit = slideOutVertically(
                targetOffsetY = { it },
                animationSpec = tween(260)
            ) + fadeOut(tween(200))
        ) {
            ui.currentTrack?.let { current ->
                NowPlayingSheet(
                    ui = ui,
                    track = current,
                    progressFlow = vm.progress,
                    coverUrl = { vm.resolveCoverUrl(it, 1200) },
                    thumbUrl = { vm.resolveCoverUrl(it, 180) },
                    onClose = { vm.setSheetOpen(false) },
                    onDoubleTapSeek = { deltaSec ->
                        val curPos = vm.progress.value.first
                        val dur = vm.progress.value.second
                        val target = (curPos + deltaSec * 1000L).coerceIn(0L, dur.coerceAtLeast(0L))
                        vm.seekTo(target)
                        vm.showToast(if (deltaSec > 0) "+${deltaSec}s" else "${deltaSec}s")
                    },
                    onTogglePlay = { vm.togglePlayPause() },
                    onNext = { vm.next() },
                    onPrev = { vm.prev() },
                    onSeek = { vm.seekTo(it) },
                    onToggleFavorite = { vm.toggleFavorite(current) },
                    onToggleRepeat = { vm.toggleRepeat() },
                    onToggleShuffle = { vm.toggleShuffle() },
                    onCycleSpeed = { vm.cyclePlaybackSpeed() },
                    onCycleAbLoop = { vm.cycleAbLoop() },
                    onCycleSleep = { vm.cycleSleepTimer() },
                    onOpenEq = {
                        vm.syncEqState()
                        showEqSheet = true
                    },
                    onSaveToPlaylist = { playlistTargetTrack = current },
                    onMore = { menuTrack = current },
                    onSelectTab = { vm.setSheetTab(it) },
                    onPlayQueueIdx = { idx -> vm.playList(ui.queue, idx) },
                    onMoveQueue = { from, to -> vm.moveQueueItem(from, to) },
                    onRemoveQueue = { idx -> vm.removeFromQueue(idx) },
                    onOpenLyricsPicker = { vm.toggleLyricPicker(true) },
                    onApplyLyricChoice = { vm.applyLyricChoice(it) },
                    onDismissLyricPicker = { vm.toggleLyricPicker(false) },
                    onHandoff = { vm.handoffFrom(it) },
                    onRemoteCmd = { id, act -> vm.sendRemoteCommand(id, act) },
                    onSwitchSource = { toYtm -> vm.switchTrackSource(current, toYtm) },
                    onOpenInsights = { vm.loadTrackInsights(current) },
                    onSmoothFlow = { vm.applySmoothFlowQueue() },
                    onGoToArtist = {
                        vm.setSheetOpen(false)
                        vm.openArtistByName(current.artist)
                    }
                )
            }
        }

        // YTM Account Menu Overlay
        AnimatedVisibility(
            visible = showAccountMenu && settingsPage == null,
            enter = slideInVertically(initialOffsetY = { it }) + fadeIn(),
            exit = slideOutVertically(targetOffsetY = { it }) + fadeOut()
        ) {
            YtmAccountScreen(
                username = ui.username,
                serverUrl = vm.client.activeBaseUrl,
                ytmConnected = ui.ytmConnected,
                ytmAccountName = ui.ytmAccountName,
                onClose = { showAccountMenu = false },
                onConnectYtm = { showYtmLogin = true },
                onDisconnectYtm = { vm.disconnectYouTubeMusic() },
                onDownloads = {
                    showAccountMenu = false
                    vm.clearSubTracks()
                    vm.setNavTab(NavTab.DOWNLOADS)
                },
                onLiked = {
                    showAccountMenu = false
                    vm.clearSubTracks()
                    vm.setNavTab(NavTab.LIKED)
                },
                onOpenEq = {
                    showAccountMenu = false
                    vm.syncEqState()
                    showEqSheet = true
                },
                onOpenStats = {
                    showAccountMenu = false
                    vm.refreshStatsSummary()
                    showStatsSheet = true
                },
                onOpenSettings = {
                    settingsPage = SettingsPage.MAIN
                },
                onRefresh = {
                    vm.loadLibrary()
                    showAccountMenu = false
                },
                onLogout = {
                    showAccountMenu = false
                    vm.logout()
                }
            )
        }

        // YTM Settings Screen + Sub-pages
        AnimatedVisibility(
            visible = settingsPage != null,
            enter = slideInHorizontally(initialOffsetX = { it }) + fadeIn(),
            exit = slideOutHorizontally(targetOffsetX = { it }) + fadeOut()
        ) {
            settingsPage?.let { page ->
                YtmSettingsScreen(
                    page = page,
                    ui = ui,
                    vm = vm,
                    onNavigate = { settingsPage = it },
                    onBack = {
                        if (page == SettingsPage.MAIN) settingsPage = null
                        else settingsPage = SettingsPage.MAIN
                    },
                    onOpenEq = {
                        vm.syncEqState()
                        showEqSheet = true
                    }
                )
            }
        }

        // Toast Pill Overlay
        if (showStatsSheet) {
            ModalBottomSheet(
                onDismissRequest = { showStatsSheet = false },
                containerColor = Color(0xFF141418),
                contentColor = Color.White
            ) {
                val stats = ui.statsSummary
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 20.dp)
                        .padding(bottom = 28.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Text("Listening Stats", color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.Bold)
                    if (stats == null || stats.totalPlays == 0) {
                        Text("Play a few songs first — Sonora learns your taste locally!", color = White70, fontSize = 14.sp)
                    } else {
                        val compPct = ((stats.totalCompletes * 100f) / stats.totalPlays).toInt().coerceIn(0, 100)
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            Surface(shape = RoundedCornerShape(12.dp), color = SurfaceDark, modifier = Modifier.weight(1f)) {
                                Column(Modifier.padding(14.dp)) {
                                    Text("${stats.totalPlays}", color = Color.White, fontSize = 22.sp, fontWeight = FontWeight.Bold)
                                    Text("Total Plays", color = White70, fontSize = 12.sp)
                                }
                            }
                            Surface(shape = RoundedCornerShape(12.dp), color = SurfaceDark, modifier = Modifier.weight(1f)) {
                                Column(Modifier.padding(14.dp)) {
                                    Text("$compPct%", color = Color(0xFF4ADE80), fontSize = 22.sp, fontWeight = FontWeight.Bold)
                                    Text("Completion Rate", color = White70, fontSize = 12.sp)
                                }
                            }
                        }
                        Surface(shape = RoundedCornerShape(12.dp), color = SurfaceDark, modifier = Modifier.fillMaxWidth()) {
                            Column(Modifier.padding(14.dp)) {
                                Text("Peak Listening Time", color = White70, fontSize = 12.sp)
                                Spacer(Modifier.height(2.dp))
                                Text(stats.peakHourLabel, color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                            }
                        }
                        if (stats.topArtists.isNotEmpty()) {
                            Text("Top Artists", color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                            stats.topArtists.forEachIndexed { idx, (name, cnt) ->
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                    Text("${idx + 1}. $name", color = Color.White, fontSize = 14.sp)
                                    Text("$cnt plays", color = White70, fontSize = 13.sp)
                                }
                            }
                        }
                        if (stats.topTracks.isNotEmpty()) {
                            Text("Top Tracks", color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                            stats.topTracks.forEachIndexed { idx, (tr, cnt) ->
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                    Text("${idx + 1}. ${tr.title}", color = Color.White, fontSize = 14.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                                    Spacer(Modifier.width(8.dp))
                                    Text("$cnt plays", color = White70, fontSize = 13.sp)
                                }
                            }
                        }
                    }
                }
            }
        }
        AnimatedVisibility(
            visible = ui.toastMsg != null,
            enter = fadeIn() + slideInVertically(initialOffsetY = { -it }),
            exit = fadeOut() + slideOutVertically(targetOffsetY = { -it }),
            modifier = Modifier
                .align(Alignment.TopCenter)
                .padding(top = 64.dp)
        ) {
            Surface(
                shape = CircleShape,
                color = Color.White,
                shadowElevation = 8.dp
            ) {
                Text(
                    text = ui.toastMsg ?: "",
                    color = OledBlack,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.padding(horizontal = 18.dp, vertical = 9.dp)
                )
            }
        }
    }

    // 3-Dot Track Action Sheet
    if (menuTrack != null) {
        val t = menuTrack!!
        val isDl = t.id in ui.downloadedIds
        val isDlBusy = t.id in ui.downloadingIds
        TrackOptionsSheet(
            track = t,
            isDownloaded = isDl,
            isDownloading = isDlBusy,
            coverUrl = vm.client.coverUrl(t.coverArt),
            onDismiss = { menuTrack = null },
            onPlayNext = { vm.playNext(t); menuTrack = null },
            onAddToQueue = { vm.addToQueue(t); menuTrack = null },
            onAddToPlaylist = { playlistTargetTrack = t; menuTrack = null },
            onToggleDownload = {
                if (isDl) vm.removeDownload(t) else vm.downloadTrack(t)
                menuTrack = null
            },
            onGoToAlbum = {
                vm.setSheetOpen(false)
                vm.openAlbumById(t.albumId, t.album)
                menuTrack = null
            },
            onGoToArtist = {
                vm.setSheetOpen(false)
                vm.openArtistByName(t.artist)
                menuTrack = null
            },
            onToggleLike = { vm.toggleFavorite(t); menuTrack = null }
        )
    }

    // Playlist Picker Dialog
    if (playlistTargetTrack != null) {
        PlaylistPickerDialog(
            playlists = ui.playlists,
            onDismiss = { playlistTargetTrack = null },
            onSelectPlaylist = { pl ->
                vm.addTrackToPlaylist(pl, playlistTargetTrack!!)
                playlistTargetTrack = null
            },
            onCreatePlaylist = { name ->
                vm.createAndAddPlaylist(name, playlistTargetTrack!!)
                playlistTargetTrack = null
            }
        )
    }

    if (showYtmLogin) {
        YtmLoginWebViewDialog(
            onDismiss = { showYtmLogin = false },
            onCaptured = { cookie, name ->
                showYtmLogin = false
                vm.connectYouTubeMusic(cookie, name)
            }
        )
    }

    // Equalizer Modal Sheet
    if (showEqSheet) {
        EqualizerSheet(
            ui = ui,
            onDismiss = { showEqSheet = false },
            onToggleEq = { vm.toggleEq(it) },
            onBandChange = { b, v -> vm.setEqBand(b, v) },
            onPreset = { vm.applyEqPreset(it) },
            onBassChange = { vm.setEqBass(it) }
        )
    }
    }
}

@Composable
private fun RowScope.FloatingNavTab(
    selected: Boolean,
    activeTint: Color,
    icon: ImageVector,
    label: String,
    onClick: () -> Unit
) {
    Column(
        modifier = Modifier
            .weight(1f)
            .fillMaxHeight()
            .padding(4.dp)
            .clip(RoundedCornerShape(24.dp))
            .background(if (selected) activeTint.copy(alpha = 0.72f) else Color.Transparent)
            .clickable(onClick = onClick),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Icon(
            icon,
            contentDescription = label,
            tint = if (selected) Color.White else White70,
            modifier = Modifier.size(22.dp)
        )
        Spacer(Modifier.height(2.dp))
        Text(
            label,
            color = if (selected) Color.White else White70,
            fontSize = 11.sp,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
            maxLines = 1
        )
    }
}

@Composable
private fun YtmTopBar(
    navTab: NavTab,
    subTitle: String?,
    username: String,
    query: String,
    searchExpanded: Boolean,
    isLoading: Boolean,
    onToggleSearch: () -> Unit,
    onQueryChange: (String) -> Unit,
    onRefresh: () -> Unit,
    onOpenAccount: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(56.dp)
            .padding(horizontal = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        if (searchExpanded) {
            IconButton(onClick = onToggleSearch, modifier = Modifier.size(36.dp)) {
                Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Close search", tint = Color.White)
            }
            OutlinedTextField(
                value = query,
                onValueChange = onQueryChange,
                placeholder = { Text("Search songs, albums, artists...", fontSize = 14.sp, color = White70) },
                singleLine = true,
                trailingIcon = {
                    if (query.isNotEmpty()) {
                        IconButton(onClick = { onQueryChange("") }) {
                            Icon(Icons.Rounded.Close, null, tint = White70, modifier = Modifier.size(18.dp))
                        }
                    }
                },
                shape = CircleShape,
                colors = OutlinedTextFieldDefaults.colors(
                    focusedContainerColor = SurfaceHigh,
                    unfocusedContainerColor = SurfaceDark,
                    focusedBorderColor = White12,
                    unfocusedBorderColor = Color.Transparent,
                    focusedTextColor = Color.White,
                    unfocusedTextColor = Color.White
                ),
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 42.dp)
            )
        } else {
            if (navTab == NavTab.HOME && subTitle == null) {
                Box(
                    modifier = Modifier
                        .size(28.dp)
                        .clip(CircleShape)
                        .background(YtRed),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Rounded.PlayArrow, null, tint = Color.White, modifier = Modifier.size(18.dp))
                }
            }
            val headerTitle = when {
                subTitle != null -> "Music"
                navTab == NavTab.HOME -> "Music"
                navTab == NavTab.LIBRARY -> "Library"
                navTab == NavTab.LIKED -> "Liked Music"
                navTab == NavTab.DOWNLOADS -> "Downloads"
                else -> "Music"
            }
            Text(
                headerTitle,
                color = Color.White,
                fontSize = 22.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = (-0.5).sp,
                modifier = Modifier.weight(1f)
            )
            if (isLoading) {
                CircularProgressIndicator(modifier = Modifier.size(20.dp), color = Color.White, strokeWidth = 2.dp)
            } else {
                IconButton(onClick = onRefresh, modifier = Modifier.size(36.dp)) {
                    Icon(Icons.Rounded.Refresh, contentDescription = "Refresh library", tint = Color.White, modifier = Modifier.size(22.dp))
                }
            }
            IconButton(onClick = onToggleSearch, modifier = Modifier.size(36.dp)) {
                Icon(YtmIcons.Search, contentDescription = "Search", tint = Color.White, modifier = Modifier.size(24.dp))
            }
            Box(
                modifier = Modifier
                    .size(30.dp)
                    .clip(CircleShape)
                    .background(AvatarOrange)
                    .clickable(onClick = onOpenAccount),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    username.firstOrNull()?.uppercase() ?: "S",
                    color = Color.White,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}

@Composable
private fun LoginScreen(
    defaultUrl: String,
    defaultUser: String,
    isConnecting: Boolean,
    error: String?,
    onConnect: (String, String, String) -> Unit
) {
    var url by remember { mutableStateOf(defaultUrl) }
    var user by remember { mutableStateOf(defaultUser) }
    var pwd by remember { mutableStateOf("") }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(OledBlack)
            .padding(28.dp)
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            modifier = Modifier
                .size(68.dp)
                .clip(CircleShape)
                .background(YtRed),
            contentAlignment = Alignment.Center
        ) {
            Icon(Icons.Rounded.MusicNote, null, tint = Color.White, modifier = Modifier.size(38.dp))
        }
        Spacer(Modifier.height(16.dp))
        Text("Sonora", fontSize = 28.sp, fontWeight = FontWeight.Bold, color = Color.White)
        Text("Personal Pi & YouTube Music Client", fontSize = 13.sp, color = White70)
        Spacer(Modifier.height(28.dp))

        OutlinedTextField(
            value = url, onValueChange = { url = it },
            label = { Text("Server URL") }, singleLine = true,
            modifier = Modifier.fillMaxWidth(),
            colors = OutlinedTextFieldDefaults.colors(
                focusedTextColor = Color.White, unfocusedTextColor = Color.White,
                focusedBorderColor = Color.White, unfocusedBorderColor = SurfaceHigh
            )
        )
        Spacer(Modifier.height(12.dp))
        OutlinedTextField(
            value = user, onValueChange = { user = it },
            label = { Text("Username") }, singleLine = true,
            modifier = Modifier.fillMaxWidth(),
            colors = OutlinedTextFieldDefaults.colors(
                focusedTextColor = Color.White, unfocusedTextColor = Color.White,
                focusedBorderColor = Color.White, unfocusedBorderColor = SurfaceHigh
            )
        )
        Spacer(Modifier.height(12.dp))
        OutlinedTextField(
            value = pwd, onValueChange = { pwd = it },
            label = { Text("Password") }, singleLine = true,
            visualTransformation = PasswordVisualTransformation(),
            modifier = Modifier.fillMaxWidth(),
            colors = OutlinedTextFieldDefaults.colors(
                focusedTextColor = Color.White, unfocusedTextColor = Color.White,
                focusedBorderColor = Color.White, unfocusedBorderColor = SurfaceHigh
            )
        )
        if (error != null) {
            Spacer(Modifier.height(12.dp))
            Text(error, color = Color(0xFFFF6B6B), fontSize = 13.sp)
        }
        Spacer(Modifier.height(22.dp))
        Button(
            onClick = { onConnect(url, user, pwd) },
            enabled = !isConnecting,
            shape = CircleShape,
            colors = ButtonDefaults.buttonColors(containerColor = Color.White, contentColor = OledBlack),
            modifier = Modifier
                .fillMaxWidth()
                .height(50.dp)
        ) {
            if (isConnecting) {
                CircularProgressIndicator(modifier = Modifier.size(20.dp), color = OledBlack, strokeWidth = 2.dp)
            } else {
                Text("Connect", fontWeight = FontWeight.Bold, fontSize = 15.sp)
            }
        }
    }
}

@Composable
private fun HomeFeedScreen(
    ui: TrueMusicUiState,
    bottomPad: androidx.compose.ui.unit.Dp,
    coverUrl: (String?) -> String?,
    onOpenAlbum: (Album) -> Unit,
    onPlayTrack: (List<Track>, Int) -> Unit,
    onShuffleAll: () -> Unit,
    onGoTab: (NavTab) -> Unit,
    onSetSource: (String) -> Unit,
    onRetry: () -> Unit,
    onMore: (Track) -> Unit
) {
    val picks = remember(ui.songs, ui.homeQuickPicks, ui.ytmSearchResults, ui.ytmLiked, ui.query, ui.sourceFilter) {
        val localMatches = if (ui.query.isBlank()) ui.songs else ui.songs.filter {
            it.title.contains(ui.query, true) || it.artist.contains(ui.query, true)
        }
        val ytmMatches = if (ui.query.isBlank()) ui.ytmLiked else ui.ytmSearchResults
        when (ui.sourceFilter) {
            "LOCAL" -> if (ui.query.isBlank()) ui.homeQuickPicks.filterNot { it.id.startsWith("ytm:") }.ifEmpty { localMatches }.take(20) else localMatches.take(20)
            "YTM" -> ytmMatches.take(20)
            else -> if (ui.query.isBlank()) ui.homeQuickPicks.ifEmpty { localMatches }.take(16) else (localMatches.take(10) + ytmMatches.take(12))
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(bottom = bottomPad)
    ) {
        item {
            Row(
                modifier = Modifier
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                YtmMoodChip("All", selected = ui.sourceFilter == "ALL") { onSetSource("ALL") }
                YtmMoodChip("Local (Pi)", selected = ui.sourceFilter == "LOCAL") { onSetSource("LOCAL") }
                YtmMoodChip("YouTube Music", selected = ui.sourceFilter == "YTM") { onSetSource("YTM") }
                YtmMoodChip("Shuffle all") { onShuffleAll() }
                YtmMoodChip("Favorites") { onGoTab(NavTab.LIKED) }
                YtmMoodChip("Offline (${ui.downloadedIds.size})") { onGoTab(NavTab.DOWNLOADS) }
                YtmMoodChip("Library (${ui.songs.size})") { onGoTab(NavTab.LIBRARY) }
            }
        }

        if (ui.songs.isEmpty()) {
            item {
                if (ui.isLoadingLibrary) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 48.dp, horizontal = 24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        M3ExpressiveLoader(modifier = Modifier.size(52.dp))
                        Text("Loading your music library...", color = White70, fontSize = 14.sp)
                    }
                } else if (ui.libraryError != null) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = SurfaceDark,
                        border = BorderStroke(1.dp, White12),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp)
                    ) {
                        Column(
                            modifier = Modifier.padding(18.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Text("Couldn't reach Navidrome", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                            Text(ui.libraryError, color = White70, fontSize = 12.sp, textAlign = TextAlign.Center)
                            Button(
                                onClick = onRetry,
                                shape = CircleShape,
                                colors = ButtonDefaults.buttonColors(containerColor = Color.White, contentColor = OledBlack)
                            ) {
                                Text("Retry", fontWeight = FontWeight.SemiBold)
                            }
                        }
                    }
                }
            }
        }

        if (picks.isNotEmpty() && (ui.recQuickPicks || ui.query.isNotBlank())) {
            item {
                YtmSectionHeader(
                    title = if (ui.query.isBlank()) {
                        if (ui.sourceFilter == "YTM") "YouTube Music picks" else "Quick picks"
                    } else "Search results",
                    actionLabel = "Play all",
                    onAction = { onPlayTrack(picks, 0) }
                )
                val columns = remember(picks) { picks.chunked(4) }
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    items(columns) { colTracks ->
                        Column(
                            modifier = Modifier.width(322.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            colTracks.forEach { track ->
                                val globalIdx = picks.indexOf(track).coerceAtLeast(0)
                                YtmCompactTrackRow(
                                    track = track,
                                    isActive = track.id == ui.currentTrack?.id,
                                    isDownloaded = ui.showOfflineBadge && track.id in ui.downloadedIds,
                                    coverUrl = coverUrl(track.coverArt),
                                    onClick = { onPlayTrack(picks, globalIdx) },
                                    onMore = { onMore(track) }
                                )
                            }
                        }
                    }
                }
            }
        }

        val speedDial = ui.homeSpeedDial.ifEmpty { ui.recentAlbums.ifEmpty { ui.albums }.take(9) }
        if (ui.recSpeedDial && speedDial.isNotEmpty() && ui.query.isBlank() && ui.sourceFilter != "YTM") {
            item {
                Spacer(Modifier.height(10.dp))
                YtmSectionHeader(title = "Speed dial", actionLabel = null, onAction = {})
                Column(
                    modifier = Modifier.padding(horizontal = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    speedDial.chunked(3).forEach { rowAlbums ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            rowAlbums.forEach { album ->
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .aspectRatio(1f)
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(SurfaceDark)
                                        .clickable { onOpenAlbum(album) }
                                ) {
                                    AsyncImage(
                                        model = coverUrl(album.coverArt),
                                        contentDescription = album.name,
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier.fillMaxSize()
                                    )
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .align(Alignment.BottomCenter)
                                            .background(Brush.verticalGradient(listOf(Color.Transparent, Color.Black.copy(0.82f))))
                                            .padding(horizontal = 7.dp, vertical = 6.dp)
                                    ) {
                                        Text(
                                            album.name,
                                            color = Color.White,
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            }
                            repeat(3 - rowAlbums.size) {
                                Spacer(Modifier.weight(1f))
                            }
                        }
                    }
                }
            }
        }

        if (ui.recRecent && ui.recentAlbums.isNotEmpty() && ui.query.isBlank() && ui.sourceFilter != "YTM") {
            item { AlbumCarousel("Recently played", ui.recentAlbums, coverUrl, onOpenAlbum) }
        }
        if (ui.recFreq && ui.frequentAlbums.isNotEmpty() && ui.query.isBlank() && ui.sourceFilter != "YTM") {
            item { AlbumCarousel("Most played", ui.frequentAlbums, coverUrl, onOpenAlbum) }
        }
        if (ui.sourceFilter == "YTM" && ui.query.isBlank()) {
            if (ui.ytmLiked.isNotEmpty()) {
                item(key = "ytm_liked_shelf") {
                    Spacer(Modifier.height(10.dp))
                    YtmSectionHeader(title = "Your Liked Music", actionLabel = "Play", onAction = { onPlayTrack(ui.ytmLiked, 0) })
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 16.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        itemsIndexed(ui.ytmLiked.take(25), key = { idx, t -> "yl_${idx}_${t.id}" }) { idx, tr ->
                            Column(
                                modifier = Modifier
                                    .width(136.dp)
                                    .clickable { onPlayTrack(ui.ytmLiked, idx) }
                            ) {
                                AsyncImage(
                                    model = tr.coverArt,
                                    contentDescription = tr.title,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.size(136.dp).clip(RoundedCornerShape(8.dp)).background(SurfaceDark)
                                )
                                Spacer(Modifier.height(6.dp))
                                Text(tr.title, color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text(tr.artist, color = White70, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                        }
                    }
                }
            }
            if (ui.isLoadingYtmHome && ui.ytmShelves.isEmpty()) {
                item {
                    Column(
                        modifier = Modifier.fillMaxWidth().padding(vertical = 48.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        M3ExpressiveLoader(modifier = Modifier.size(48.dp))
                        Text("Loading YouTube Music...", color = White70, fontSize = 14.sp)
                    }
                }
            }
            ui.ytmShelves.forEach { shelf ->
                item(key = "ytm_shelf_${shelf.title}") {
                    Spacer(Modifier.height(10.dp))
                    YtmSectionHeader(title = shelf.title, actionLabel = "Play", onAction = { onPlayTrack(shelf.tracks, 0) })
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 16.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        itemsIndexed(shelf.tracks, key = { idx, t -> "ys_${shelf.title}_${idx}_${t.id}" }) { idx, tr ->
                            Column(
                                modifier = Modifier
                                    .width(136.dp)
                                    .clickable { onPlayTrack(shelf.tracks, idx) }
                            ) {
                                AsyncImage(
                                    model = tr.coverArt,
                                    contentDescription = tr.title,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.size(136.dp).clip(RoundedCornerShape(8.dp)).background(SurfaceDark)
                                )
                                Spacer(Modifier.height(6.dp))
                                Text(tr.title, color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text(tr.artist, color = White70, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                        }
                    }
                }
            }
        }
        if (ui.recNewest && ui.newestAlbums.isNotEmpty() && ui.query.isBlank() && ui.sourceFilter != "YTM") {
            item { AlbumCarousel("Recently added", ui.newestAlbums, coverUrl, onOpenAlbum) }
        }
        if (ui.smartMixTracks.isNotEmpty() && ui.query.isBlank() && ui.sourceFilter != "YTM") {
            item {
                Spacer(Modifier.height(10.dp))
                YtmSectionHeader(title = "Your Smart Mix", actionLabel = "Play", onAction = { onPlayTrack(ui.smartMixTracks, 0) })
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    itemsIndexed(ui.smartMixTracks.take(12), key = { _, t -> "sm_${t.id}" }) { idx, tr ->
                        Column(
                            modifier = Modifier
                                .width(132.dp)
                                .clickable { onPlayTrack(ui.smartMixTracks, idx) }
                        ) {
                            AsyncImage(
                                model = coverUrl(tr.coverArt),
                                contentDescription = tr.title,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.size(132.dp).clip(RoundedCornerShape(8.dp)).background(SurfaceDark)
                            )
                            Spacer(Modifier.height(6.dp))
                            Text(tr.title, color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(tr.artist, color = White70, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                }
            }
        }
        if (ui.onRepeatTracks.isNotEmpty() && ui.query.isBlank() && ui.sourceFilter != "YTM") {
            item {
                Spacer(Modifier.height(10.dp))
                YtmSectionHeader(title = "On repeat", actionLabel = "Play", onAction = { onPlayTrack(ui.onRepeatTracks, 0) })
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    itemsIndexed(ui.onRepeatTracks, key = { _, t -> "rep_${t.id}" }) { idx, tr ->
                        Column(
                            modifier = Modifier
                                .width(132.dp)
                                .clickable { onPlayTrack(ui.onRepeatTracks, idx) }
                        ) {
                            AsyncImage(
                                model = coverUrl(tr.coverArt),
                                contentDescription = tr.title,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.size(132.dp).clip(RoundedCornerShape(8.dp)).background(SurfaceDark)
                            )
                            Spacer(Modifier.height(6.dp))
                            Text(tr.title, color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(tr.artist, color = White70, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                }
            }
        }
        if (ui.rediscoverTracks.isNotEmpty() && ui.query.isBlank() && ui.sourceFilter != "YTM") {
            item {
                Spacer(Modifier.height(10.dp))
                YtmSectionHeader(title = "Rediscover", actionLabel = "Play", onAction = { onPlayTrack(ui.rediscoverTracks, 0) })
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    itemsIndexed(ui.rediscoverTracks, key = { _, t -> "red_${t.id}" }) { idx, tr ->
                        Column(
                            modifier = Modifier
                                .width(132.dp)
                                .clickable { onPlayTrack(ui.rediscoverTracks, idx) }
                        ) {
                            AsyncImage(
                                model = coverUrl(tr.coverArt),
                                contentDescription = tr.title,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.size(132.dp).clip(RoundedCornerShape(8.dp)).background(SurfaceDark)
                            )
                            Spacer(Modifier.height(6.dp))
                            Text(tr.title, color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(tr.artist, color = White70, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                }
            }
        }
        if (ui.noSkipTracks.isNotEmpty() && ui.query.isBlank() && ui.sourceFilter != "YTM") {
            item {
                Spacer(Modifier.height(10.dp))
                YtmSectionHeader(title = "No-skip bangers", actionLabel = "Play", onAction = { onPlayTrack(ui.noSkipTracks, 0) })
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    itemsIndexed(ui.noSkipTracks, key = { _, t -> "nsk_${t.id}" }) { idx, tr ->
                        Column(
                            modifier = Modifier
                                .width(132.dp)
                                .clickable { onPlayTrack(ui.noSkipTracks, idx) }
                        ) {
                            AsyncImage(
                                model = coverUrl(tr.coverArt),
                                contentDescription = tr.title,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.size(132.dp).clip(RoundedCornerShape(8.dp)).background(SurfaceDark)
                            )
                            Spacer(Modifier.height(6.dp))
                            Text(tr.title, color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(tr.artist, color = White70, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                }
            }
        }
        if (ui.unheardTracks.isNotEmpty() && ui.query.isBlank() && ui.sourceFilter != "YTM") {
            item {
                Spacer(Modifier.height(10.dp))
                YtmSectionHeader(title = "Unheard gems", actionLabel = "Play", onAction = { onPlayTrack(ui.unheardTracks, 0) })
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    itemsIndexed(ui.unheardTracks, key = { _, t -> "unh_${t.id}" }) { idx, tr ->
                        Column(
                            modifier = Modifier
                                .width(132.dp)
                                .clickable { onPlayTrack(ui.unheardTracks, idx) }
                        ) {
                            AsyncImage(
                                model = coverUrl(tr.coverArt),
                                contentDescription = tr.title,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.size(132.dp).clip(RoundedCornerShape(8.dp)).background(SurfaceDark)
                            )
                            Spacer(Modifier.height(6.dp))
                            Text(tr.title, color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(tr.artist, color = White70, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun YtmMoodChip(label: String, selected: Boolean = false, onClick: () -> Unit) {
    Surface(
        shape = RoundedCornerShape(8.dp),
        color = if (selected) Color.White else White8,
        border = if (selected) null else BorderStroke(1.dp, White12),
        modifier = Modifier
            .height(34.dp)
            .clickable(onClick = onClick)
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier.padding(horizontal = 13.dp)
        ) {
            Text(
                label,
                color = if (selected) OledBlack else Color.White,
                fontSize = 14.sp,
                fontWeight = FontWeight.Medium
            )
        }
    }
}

@Composable
private fun YtmSectionHeader(title: String, actionLabel: String?, onAction: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = title,
            color = Color.White,
            fontSize = 22.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = (-0.3).sp
        )
        if (actionLabel != null) {
            Surface(
                shape = CircleShape,
                color = Color.Transparent,
                border = BorderStroke(1.dp, White25),
                modifier = Modifier.clickable(onClick = onAction)
            ) {
                Text(
                    actionLabel,
                    color = Color.White,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp)
                )
            }
        }
    }
}

@Composable
private fun YtmCompactTrackRow(
    track: Track,
    isActive: Boolean,
    isDownloaded: Boolean,
    coverUrl: String?,
    onClick: () -> Unit,
    onMore: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(8.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        AsyncImage(
            model = coverUrl,
            contentDescription = track.title,
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .size(52.dp)
                .clip(RoundedCornerShape(4.dp))
                .background(SurfaceDark)
        )
        Column(modifier = Modifier.weight(1f)) {
            Text(
                track.title,
                color = if (isActive) YtRed else Color.White,
                fontSize = 15.sp,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                if (isDownloaded) {
                    Icon(Icons.Rounded.CheckCircle, null, tint = White70, modifier = Modifier.size(13.dp))
                }
                Text(
                    "${track.artist} • ${formatTime(track.durationSec * 1000L)}",
                    color = White70,
                    fontSize = 13.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
        IconButton(onClick = onMore, modifier = Modifier.size(32.dp)) {
            Icon(YtmIcons.MoreVert, contentDescription = "More", tint = White70, modifier = Modifier.size(20.dp))
        }
    }
}

@Composable
private fun AlbumCarousel(
    title: String,
    albums: List<Album>,
    coverUrl: (String?) -> String?,
    onOpenAlbum: (Album) -> Unit
) {
    Column {
        Spacer(Modifier.height(10.dp))
        YtmSectionHeader(title = title, actionLabel = null, onAction = {})
        LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            items(albums, key = { "${title}_${it.id}" }) { album ->
                Column(
                    modifier = Modifier
                        .width(146.dp)
                        .clickable { onOpenAlbum(album) }
                ) {
                    AsyncImage(
                        model = coverUrl(album.coverArt),
                        contentDescription = album.name,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .size(146.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(SurfaceDark)
                    )
                    Spacer(Modifier.height(6.dp))
                    Text(album.name, color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(album.artist, color = White70, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
        }
    }
}

@Composable
private fun LibraryScreen(
    ui: TrueMusicUiState,
    bottomPad: androidx.compose.ui.unit.Dp,
    coverUrl: (String?) -> String?,
    onSetLibTab: (LibTab) -> Unit,
    onSetSort: (SortMode) -> Unit,
    onPlayTrack: (List<Track>, Int) -> Unit,
    onOpenAlbum: (Album) -> Unit,
    onOpenArtist: (Artist) -> Unit,
    onOpenPlaylist: (Playlist) -> Unit,
    onMore: (Track) -> Unit
) {
    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            LibTab.entries.forEach { tab ->
                YtmMoodChip(
                    label = tab.name.lowercase().replaceFirstChar { it.uppercase() },
                    selected = ui.libTab == tab,
                    onClick = { onSetLibTab(tab) }
                )
            }
        }

        when (ui.libTab) {
            LibTab.SONGS -> {
                Row(
                    modifier = Modifier
                        .horizontalScroll(rememberScrollState())
                        .padding(horizontal = 16.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    SortMode.entries.forEach { mode ->
                        val selected = ui.sortMode == mode
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = if (selected) White12 else Color.Transparent,
                            modifier = Modifier.clickable { onSetSort(mode) }
                        ) {
                            Text(
                                mode.name.lowercase().replaceFirstChar { it.uppercase() },
                                color = if (selected) Color.White else White70,
                                fontSize = 12.sp,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                            )
                        }
                    }
                }
                val filtered = remember(ui.songs, ui.query, ui.sortMode) {
                    val q = ui.query.trim()
                    val base = if (q.isEmpty()) ui.songs else ui.songs.filter {
                        it.title.contains(q, true) || it.artist.contains(q, true) || it.album.contains(q, true)
                    }
                    when (ui.sortMode) {
                        SortMode.TITLE -> base.sortedBy { it.title.lowercase() }
                        SortMode.ARTIST -> base.sortedBy { it.artist.lowercase() }
                        SortMode.RECENT -> base.sortedByDescending { it.created }
                        SortMode.DURATION -> base.sortedByDescending { it.durationSec }
                        SortMode.MIX -> base.shuffled()
                    }
                }
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(bottom = bottomPad)
                ) {
                    itemsIndexed(filtered, key = { _, t -> "lib_${t.id}" }) { idx, track ->
                        TrackRow(
                            track = track,
                            isActive = track.id == ui.currentTrack?.id,
                            isDownloaded = track.id in ui.downloadedIds,
                            isDownloading = track.id in ui.downloadingIds,
                            coverUrl = coverUrl(track.coverArt),
                            onClick = { onPlayTrack(filtered, idx) },
                            onMore = { onMore(track) }
                        )
                    }
                }
            }

            LibTab.ALBUMS -> {
                val filteredAlbums = remember(ui.albums, ui.query) {
                    if (ui.query.isBlank()) ui.albums else ui.albums.filter {
                        it.name.contains(ui.query, true) || it.artist.contains(ui.query, true)
                    }
                }
                LazyVerticalGrid(
                    columns = GridCells.Fixed(2),
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = bottomPad),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    items(filteredAlbums, key = { it.id }) { album ->
                        Column(modifier = Modifier.clickable { onOpenAlbum(album) }) {
                            AsyncImage(
                                model = coverUrl(album.coverArt),
                                contentDescription = album.name,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .aspectRatio(1f)
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(SurfaceDark)
                            )
                            Spacer(Modifier.height(6.dp))
                            Text(album.name, color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text("${album.artist} • ${album.songCount} songs", color = White70, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                }
            }

            LibTab.ARTISTS -> {
                val filteredArtists = remember(ui.artists, ui.query) {
                    if (ui.query.isBlank()) ui.artists else ui.artists.filter { it.name.contains(ui.query, true) }
                }
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(bottom = bottomPad)
                ) {
                    items(filteredArtists, key = { it.id }) { artist ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onOpenArtist(artist) }
                                .padding(horizontal = 16.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(48.dp)
                                    .clip(CircleShape)
                                    .background(SurfaceHigh),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(Icons.Rounded.Person, null, tint = White70)
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(artist.name, color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.Medium)
                                Text("${artist.albumCount} albums", color = White70, fontSize = 12.sp)
                            }
                            Icon(Icons.Rounded.ChevronRight, null, tint = White70)
                        }
                    }
                }
            }

            LibTab.PLAYLISTS -> {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(bottom = bottomPad)
                ) {
                    if (ui.playlists.isEmpty()) {
                        item {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(32.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text("No playlists yet. Use ⋮ on any track to create one.", color = White70, fontSize = 13.sp, textAlign = TextAlign.Center)
                            }
                        }
                    }
                    items(ui.playlists, key = { it.id }) { pl ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onOpenPlaylist(pl) }
                                .padding(horizontal = 16.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(48.dp)
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(SurfaceHigh),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(Icons.AutoMirrored.Rounded.PlaylistPlay, null, tint = Color.White)
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(pl.name, color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                                Text("${pl.songCount} songs", color = White70, fontSize = 12.sp)
                            }
                            Icon(Icons.Rounded.ChevronRight, null, tint = White70)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun LikedScreen(
    tracks: List<Track>,
    currentId: String?,
    downloadedIds: Set<String>,
    downloadingIds: Set<String>,
    bottomPad: androidx.compose.ui.unit.Dp,
    coverUrl: (String?) -> String?,
    onPlay: (Int) -> Unit,
    onShuffle: () -> Unit,
    onMore: (Track) -> Unit
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(bottom = bottomPad)
    ) {
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column {
                    Text("${tracks.size} songs", color = White70, fontSize = 13.sp)
                }
                if (tracks.isNotEmpty()) {
                    Button(
                        onClick = onShuffle,
                        shape = CircleShape,
                        colors = ButtonDefaults.buttonColors(containerColor = Color.White, contentColor = OledBlack)
                    ) {
                        Icon(Icons.Rounded.Shuffle, null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Shuffle", fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        }
        itemsIndexed(tracks, key = { _, t -> "fav_${t.id}" }) { idx, track ->
            TrackRow(
                track = track,
                isActive = track.id == currentId,
                isDownloaded = track.id in downloadedIds,
                isDownloading = track.id in downloadingIds,
                coverUrl = coverUrl(track.coverArt),
                onClick = { onPlay(idx) },
                onMore = { onMore(track) }
            )
        }
    }
}

@Composable
private fun DownloadsScreen(
    songs: List<Track>,
    downloadedIds: Set<String>,
    downloadingIds: Set<String>,
    currentId: String?,
    bottomPad: androidx.compose.ui.unit.Dp,
    coverUrl: (String?) -> String?,
    onPlay: (List<Track>, Int) -> Unit,
    onShuffle: (List<Track>) -> Unit,
    onMore: (Track) -> Unit
) {
    val offlineTracks = remember(songs, downloadedIds) {
        songs.filter { it.id in downloadedIds }
    }
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(bottom = bottomPad)
    ) {
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    "${offlineTracks.size} cached" + if (downloadingIds.isNotEmpty()) " • ${downloadingIds.size} downloading" else "",
                    color = White70,
                    fontSize = 13.sp
                )
                if (offlineTracks.isNotEmpty()) {
                    Button(
                        onClick = { onShuffle(offlineTracks) },
                        shape = CircleShape,
                        colors = ButtonDefaults.buttonColors(containerColor = Color.White, contentColor = OledBlack)
                    ) {
                        Icon(Icons.Rounded.Shuffle, null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Shuffle", fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        }
        if (offlineTracks.isEmpty()) {
            item {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(40.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        "No offline tracks yet.\nTap ⋮ on any track or open an album to download.",
                        color = White70,
                        fontSize = 13.sp,
                        textAlign = TextAlign.Center
                    )
                }
            }
        }
        itemsIndexed(offlineTracks, key = { _, t -> "dl_${t.id}" }) { idx, track ->
            TrackRow(
                track = track,
                isActive = track.id == currentId,
                isDownloaded = true,
                isDownloading = track.id in downloadingIds,
                coverUrl = coverUrl(track.coverArt),
                onClick = { onPlay(offlineTracks, idx) },
                onMore = { onMore(track) }
            )
        }
    }
}

@Composable
private fun SubTrackListView(
    title: String,
    tracks: List<Track>,
    missingTracks: List<Track> = emptyList(),
    addingTrackIds: Set<String> = emptySet(),
    currentId: String?,
    downloadedIds: Set<String>,
    downloadingIds: Set<String>,
    bottomPad: androidx.compose.ui.unit.Dp,
    coverUrl: (String?) -> String?,
    onBack: () -> Unit,
    onPlay: (Int) -> Unit,
    onPlayMissing: (Track) -> Unit = {},
    onAddMissing: (Track) -> Unit = {},
    onShuffle: () -> Unit,
    onDownloadAll: () -> Unit,
    onMore: (Track) -> Unit
) {
    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Rounded.ArrowBack, null, tint = Color.White)
            }
            Text(
                title,
                color = Color.White,
                fontSize = 18.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            IconButton(onClick = onDownloadAll) {
                Icon(Icons.Rounded.DownloadForOffline, contentDescription = "Download All", tint = Color.White)
            }
            IconButton(onClick = onShuffle) {
                Icon(Icons.Rounded.Shuffle, contentDescription = "Shuffle", tint = Color.White)
            }
        }
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(bottom = bottomPad)
        ) {
            itemsIndexed(tracks, key = { _, t -> "sub_${t.id}" }) { idx, track ->
                TrackRow(
                    track = track,
                    isActive = track.id == currentId,
                    isDownloaded = track.id in downloadedIds,
                    isDownloading = track.id in downloadingIds,
                    coverUrl = coverUrl(track.coverArt ?: track.albumId ?: track.id),
                    onClick = { onPlay(idx) },
                    onMore = { onMore(track) }
                )
            }
            if (missingTracks.isNotEmpty()) {
                item {
                    Spacer(Modifier.height(14.dp))
                    Text(
                        "Complete the album",
                        color = Color.White,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
                    )
                }
                itemsIndexed(missingTracks, key = { _, t -> "miss_${t.id}" }) { _, mTrack ->
                    val isAdding = mTrack.id in addingTrackIds
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onPlayMissing(mTrack) }
                            .padding(horizontal = 16.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        AsyncImage(
                            model = mTrack.coverArt,
                            contentDescription = mTrack.title,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.size(48.dp).clip(RoundedCornerShape(4.dp)).background(SurfaceDark)
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(mTrack.title, color = Color.White.copy(alpha = 0.88f), fontSize = 14.sp, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text("${mTrack.artist} • ${formatTime(mTrack.durationSec * 1000L)}", color = White70, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                        if (isAdding) {
                            CircularProgressIndicator(modifier = Modifier.size(20.dp), color = Color.White, strokeWidth = 2.dp)
                        } else {
                            Surface(
                                shape = CircleShape,
                                color = White12,
                                modifier = Modifier.clickable { onAddMissing(mTrack) }
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Icon(Icons.Rounded.Add, contentDescription = "Add to database", tint = Color.White, modifier = Modifier.size(16.dp))
                                    Text("Add", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun TrackRow(
    track: Track,
    isActive: Boolean,
    isDownloaded: Boolean,
    isDownloading: Boolean,
    coverUrl: String?,
    onClick: () -> Unit,
    onMore: () -> Unit
) {
    val swipeHandler = LocalTrackSwipeHandler.current
    val swipeScope = rememberCoroutineScope()
    val swipeOffset = remember { Animatable(0f) }
    val haptics = LocalHapticFeedback.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .then(
                if (swipeHandler != null) {
                    Modifier.pointerInput(track.id, swipeHandler) {
                        detectHorizontalDragGestures(
                            onHorizontalDrag = { _, dragAmount ->
                                if (dragAmount > 0 || swipeOffset.value > 0f) {
                                    swipeScope.launch {
                                        swipeOffset.snapTo((swipeOffset.value + dragAmount).coerceIn(0f, 180f))
                                    }
                                }
                            },
                            onDragEnd = {
                                val dx = swipeOffset.value
                                swipeScope.launch {
                                    if (dx > 110f) {
                                        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                        swipeHandler(track)
                                    }
                                    swipeOffset.animateTo(0f, spring(dampingRatio = 0.8f, stiffness = Spring.StiffnessMedium))
                                }
                            },
                            onDragCancel = {
                                swipeScope.launch { swipeOffset.animateTo(0f, spring()) }
                            }
                        )
                    }
                } else Modifier
            )
            .graphicsLayer { translationX = swipeOffset.value }
            .clickable(onClick = onClick)
            .background(if (isActive) White8 else Color.Transparent)
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        AsyncImage(
            model = coverUrl,
            contentDescription = track.title,
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .size(52.dp)
                .clip(RoundedCornerShape(4.dp))
                .background(SurfaceDark)
        )
        Column(modifier = Modifier.weight(1f)) {
            Text(
                track.title,
                color = Color.White,
                fontSize = 15.sp,
                fontWeight = if (isActive) FontWeight.Bold else FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                if (isDownloaded) {
                    Icon(Icons.Rounded.CheckCircle, null, tint = Color(0xFF4ADE80), modifier = Modifier.size(13.dp))
                } else if (isDownloading) {
                    CircularProgressIndicator(modifier = Modifier.size(12.dp), color = White70, strokeWidth = 1.5.dp)
                }
                Text(
                    "${track.artist} • ${formatTime(track.durationSec * 1000L)}",
                    color = White70,
                    fontSize = 13.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
        IconButton(onClick = onMore, modifier = Modifier.size(36.dp)) {
            Icon(YtmIcons.MoreVert, contentDescription = "More", tint = White70, modifier = Modifier.size(20.dp))
        }
    }
}

@Composable
private fun FloatingMiniPlayer(
    track: Track,
    isPlaying: Boolean,
    progressFlow: StateFlow<Pair<Long, Long>>,
    dynamicColor: Color,
    coverUrl: String?,
    onTap: () -> Unit,
    onTogglePlay: () -> Unit,
    onNext: () -> Unit,
    onPrev: () -> Unit
) {
    val bg by animateColorAsState(
        targetValue = lerp(Color(0xFF1A1A1E), dynamicColor, 0.34f).copy(alpha = 0.98f),
        animationSpec = tween(550),
        label = "miniPlayerBg"
    )
    var dragAccum by remember { mutableFloatStateOf(0f) }

    Surface(
        shape = RoundedCornerShape(18.dp),
        color = bg,
        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.22f)),
        shadowElevation = 12.dp,
        modifier = Modifier
            .fillMaxWidth()
            .pointerInput(track.id) {
                detectHorizontalDragGestures(
                    onDragStart = { dragAccum = 0f },
                    onHorizontalDrag = { _, dragAmount -> dragAccum += dragAmount },
                    onDragEnd = {
                        if (dragAccum < -80f) onNext()
                        else if (dragAccum > 80f) onPrev()
                        dragAccum = 0f
                    }
                )
            }
            .clickable(onClick = onTap)
    ) {
        Column {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                AsyncImage(
                    model = coverUrl,
                    contentDescription = track.title,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .size(42.dp)
                        .clip(CircleShape)
                        .background(SurfaceHigh)
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(track.title, color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(track.artist, color = White70, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                IconButton(onClick = onPrev, modifier = Modifier.size(34.dp)) {
                    Icon(YtmIcons.SkipPrevSharp, contentDescription = "Previous", tint = Color.White, modifier = Modifier.size(22.dp))
                }
                IconButton(onClick = onTogglePlay, modifier = Modifier.size(36.dp)) {
                    Icon(
                        if (isPlaying) YtmIcons.PauseSharp else YtmIcons.PlaySharp,
                        contentDescription = "Play/Pause",
                        tint = Color.White,
                        modifier = Modifier.size(26.dp)
                    )
                }
                IconButton(onClick = onNext, modifier = Modifier.size(34.dp)) {
                    Icon(YtmIcons.SkipNextSharp, contentDescription = "Next", tint = Color.White, modifier = Modifier.size(22.dp))
                }
            }
            val progPair by progressFlow.collectAsState()
            val prog = if (progPair.second > 0L) (progPair.first.toFloat() / progPair.second.toFloat()).coerceIn(0f, 1f) else 0f
            LinearProgressIndicator(
                progress = { prog },
                color = Color.White,
                trackColor = White8,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(2.dp)
            )
        }
    }
}

@OptIn(ExperimentalAnimationApi::class, ExperimentalMaterial3Api::class)
@Composable
private fun NowPlayingSheet(
    ui: TrueMusicUiState,
    track: Track,
    progressFlow: StateFlow<Pair<Long, Long>>,
    coverUrl: (String?) -> String?,
    thumbUrl: (String?) -> String?,
    onClose: () -> Unit,
    onDoubleTapSeek: (Int) -> Unit,
    onTogglePlay: () -> Unit,
    onNext: () -> Unit,
    onPrev: () -> Unit,
    onSeek: (Long) -> Unit,
    onToggleFavorite: () -> Unit,
    onToggleRepeat: () -> Unit,
    onToggleShuffle: () -> Unit,
    onCycleSpeed: () -> Unit,
    onCycleAbLoop: () -> Unit,
    onCycleSleep: () -> Unit,
    onOpenEq: () -> Unit,
    onSaveToPlaylist: () -> Unit,
    onMore: () -> Unit,
    onSelectTab: (SheetTab) -> Unit,
    onPlayQueueIdx: (Int) -> Unit,
    onMoveQueue: (Int, Int) -> Unit,
    onRemoveQueue: (Int) -> Unit,
    onOpenLyricsPicker: () -> Unit,
    onApplyLyricChoice: (com.example.truemusic.data.LyricChoice) -> Unit,
    onDismissLyricPicker: () -> Unit,
    onHandoff: (SyncDevice) -> Unit,
    onRemoteCmd: (String, String) -> Unit,
    onSwitchSource: (Boolean) -> Unit,
    onOpenInsights: () -> Unit,
    onSmoothFlow: () -> Unit,
    onGoToArtist: () -> Unit
) {
    val scope = rememberCoroutineScope()
    val haptics = LocalHapticFeedback.current
    fun triggerHaptic() {
        when (ui.hapticsMode) {
            "Crisp" -> haptics.performHapticFeedback(HapticFeedbackType.LongPress)
            "Subtle" -> haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        }
    }
    val artSwipeX = remember { Animatable(0f) }
    val dynPrimary = if (ui.dynamicThemeEnabled) ui.dynamicColor else SurfaceDark
    val dynSec = if (ui.dynamicThemeEnabled) ui.dynamicSecondaryColor else OledBlack
    val intensityFactor = when (ui.backdropIntensity) {
        "Pure OLED" -> 0f
        "Subtle" -> 0.28f
        "Vibrant" -> 0.85f
        else -> 0.55f
    }
    val topColor by animateColorAsState(lerp(OledBlack, dynPrimary, intensityFactor), tween(600), label = "top")
    val midColor by animateColorAsState(lerp(OledBlack, dynSec, intensityFactor * 0.65f), tween(600), label = "mid")

    var showLyricsSheet by remember { mutableStateOf(false) }
    var showDevicesSheet by remember { mutableStateOf(false) }
    var showInsightsSheet by remember { mutableStateOf(false) }

    // 3-Detent Drawer: 0.0f (Full Player) <-> 0.50f (5-Track Half-Detent) <-> 1.0f (Full Queue + Top Mini-Player)
    val drawerAnim = remember { Animatable(0f) }
    val dismissAnim = remember { Animatable(0f) }
    var lastDragDelta by remember { mutableFloatStateOf(0f) }

    BackHandler(enabled = showDevicesSheet || showInsightsSheet || drawerAnim.value > 0.1f) {
        when {
            showDevicesSheet -> showDevicesSheet = false
            showInsightsSheet -> showInsightsSheet = false
            drawerAnim.value > 0.1f -> scope.launch {
                drawerAnim.animateTo(0f, spring(dampingRatio = 0.86f, stiffness = Spring.StiffnessMediumLow))
            }
        }
    }

    val statusTop = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    val navBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .graphicsLayer {
                translationY = dismissAnim.value
            }
            .background(Brush.verticalGradient(listOf(topColor, midColor, OledBlack)))
    ) {
        val screenW = maxWidth
        val screenH = maxHeight
        val density = androidx.compose.ui.platform.LocalDensity.current

        val statusTopPx = with(density) { statusTop.toPx() }
        val artStartTopPx = with(density) { (statusTop + 92.dp).toPx() }
        val artFullH = screenW * 0.96f
        val artStartScale = ((screenW - 36.dp) / screenW).coerceIn(0.85f, 0.95f)

        val controlsStartTop = statusTop + 92.dp + (screenW - 36.dp) + 34.dp
        val controlsMidTop = artFullH - 76.dp
        val controlsStartTopPx = with(density) { controlsStartTop.toPx() }
        val controlsMidTopPx = with(density) { controlsMidTop.toPx() }
        val controlsOverlapLiftPx = with(density) { 54.dp.toPx() }

        // Keep Queue at its original spot and bring album art + controls down to meet it
        val sheetStartTop = (screenH - navBottom - 54.dp).coerceAtLeast(controlsStartTop + 236.dp)
        val sheetMidTop = controlsMidTop + 190.dp
        val sheetEndTop = statusTop + 74.dp

        val sheetStartTopPx = with(density) { sheetStartTop.toPx() }
        val sheetMidTopPx = with(density) { sheetMidTop.toPx() }
        val sheetEndTopPx = with(density) { sheetEndTop.toPx() }
        val dragDenominatorPx = with(density) { (screenH * 0.78f).toPx() }.coerceAtLeast(600f)

        fun snapDrawer(velocityDir: Float) {
            scope.launch {
                if (dismissAnim.value > 200f) {
                    onClose()
                    return@launch
                } else if (dismissAnim.value > 0f) {
                    dismissAnim.animateTo(0f, spring(stiffness = Spring.StiffnessMedium))
                }
                val cur = drawerAnim.value
                val target = when {
                    velocityDir < -6f && cur < 0.50f -> 0.50f
                    velocityDir < -6f && cur >= 0.50f -> 1.0f
                    velocityDir > 6f && cur > 0.50f -> 0.50f
                    velocityDir > 6f && cur <= 0.50f -> 0.0f
                    cur < 0.23f -> 0.0f
                    cur < 0.74f -> 0.50f
                    else -> 1.0f
                }
                drawerAnim.animateTo(target, spring(dampingRatio = 0.86f, stiffness = Spring.StiffnessMediumLow))
            }
        }

        // Gesture Layer on Main Player Canvas (zero recomposition during drag!)
        Box(
            modifier = Modifier
                .fillMaxSize()
                .pointerInput(Unit) {
                    detectVerticalDragGestures(
                        onDragStart = { lastDragDelta = 0f },
                        onVerticalDrag = { _, dragAmount ->
                            lastDragDelta = dragAmount
                            scope.launch {
                                if (dragAmount < 0 && dismissAnim.value <= 1f) {
                                    drawerAnim.snapTo((drawerAnim.value + (-dragAmount / dragDenominatorPx)).coerceIn(0f, 1f))
                                } else if (drawerAnim.value > 0.01f) {
                                    drawerAnim.snapTo((drawerAnim.value - (dragAmount / dragDenominatorPx)).coerceIn(0f, 1f))
                                } else {
                                    dismissAnim.snapTo((dismissAnim.value + dragAmount).coerceAtLeast(0f))
                                }
                            }
                        },
                        onDragEnd = { snapDrawer(lastDragDelta) },
                        onDragCancel = { snapDrawer(0f) }
                    )
                }
        ) {
            // 1) GPU-Transformed Edge-to-Edge Album Art with Legibility Scrims
            val isVinyl = ui.artworkStyle == "Rotating Vinyl" && drawerAnim.value < 0.15f
            val isKenBurns = ui.artworkStyle == "Animated Ken Burns" && drawerAnim.value < 0.15f && ui.isPlaying
            val vinylTransition = rememberInfiniteTransition(label = "vinyl")
            val vinylAngle by vinylTransition.animateFloat(
                initialValue = 0f,
                targetValue = 360f,
                animationSpec = infiniteRepeatable(tween(14000, easing = LinearEasing)),
                label = "vinylSpin"
            )
            val kbZoom by vinylTransition.animateFloat(
                initialValue = 1.0f,
                targetValue = 1.07f,
                animationSpec = infiniteRepeatable(tween(6000, easing = FastOutSlowInEasing), RepeatMode.Reverse),
                label = "kbZoom"
            )
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(artFullH)
                    .graphicsLayer {
                        val p = drawerAnim.value
                        val p1 = (p / 0.50f).coerceIn(0f, 1f)
                        val p2 = ((p - 0.50f) / 0.50f).coerceIn(0f, 1f)
                        val s = (artStartScale + (1f - artStartScale) * p1) * (if (isKenBurns) kbZoom else 1f)
                        scaleX = s
                        scaleY = s
                        transformOrigin = TransformOrigin(0.5f, 0f)
                        translationY = artStartTopPx * (1f - p1) - (48.dp.toPx() * p2)
                        translationX = artSwipeX.value * 0.45f
                        alpha = (1f - p2 * 1.25f).coerceIn(0f, 1f)
                        if (isVinyl && ui.isPlaying) rotationZ = vinylAngle
                    }
                    .clip(if (isVinyl) CircleShape else RoundedCornerShape(if (ui.artworkStyle == "Full Blur") 0.dp else 8.dp))
                    .background(SurfaceDark)
                    .pointerInput(ui.doubleTapSeekSec) {
                        detectTapGestures(
                            onDoubleTap = { offset ->
                                triggerHaptic()
                                if (offset.x < size.width / 2f) onDoubleTapSeek(-ui.doubleTapSeekSec)
                                else onDoubleTapSeek(ui.doubleTapSeekSec)
                            }
                        )
                    }
                    .pointerInput(track.id) {
                        detectHorizontalDragGestures(
                            onHorizontalDrag = { _, dragAmount ->
                                scope.launch { artSwipeX.snapTo((artSwipeX.value + dragAmount).coerceIn(-220f, 220f)) }
                            },
                            onDragEnd = {
                                val dx = artSwipeX.value
                                scope.launch {
                                    if (dx < -95f) {
                                        triggerHaptic()
                                        onNext()
                                    } else if (dx > 95f) {
                                        triggerHaptic()
                                        onPrev()
                                    }
                                    artSwipeX.animateTo(0f, spring(dampingRatio = 0.78f, stiffness = Spring.StiffnessMedium))
                                }
                            },
                            onDragCancel = {
                                scope.launch { artSwipeX.animateTo(0f, spring()) }
                            }
                        )
                    }
            ) {
                AnimatedContent(
                    targetState = track.id,
                    transitionSpec = {
                        (slideInHorizontally { it / 3 } + fadeIn()) togetherWith
                            (slideOutHorizontally { -it / 3 } + fadeOut())
                    },
                    label = "albumArt"
                ) { _ ->
                    AsyncImage(
                        model = coverUrl(track.coverArt),
                        contentDescription = track.title,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                }
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(100.dp)
                        .align(Alignment.TopCenter)
                        .graphicsLayer { alpha = ((drawerAnim.value / 0.50f).coerceIn(0f, 1f)) * 0.50f }
                        .background(Brush.verticalGradient(listOf(Color.Black.copy(0.75f), Color.Transparent)))
                )
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(180.dp)
                        .align(Alignment.BottomCenter)
                        .graphicsLayer { alpha = (drawerAnim.value / 0.50f).coerceIn(0f, 1f) }
                        .background(Brush.verticalGradient(listOf(Color.Transparent, midColor.copy(0.88f), midColor)))
                )
            }

            // 2) Top Bar (Collapse, Headphones/Lyrics pill, More)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = statusTop + 4.dp, start = 12.dp, end = 12.dp)
                    .height(48.dp)
                    .graphicsLayer {
                        val p2 = ((drawerAnim.value - 0.50f) / 0.50f).coerceIn(0f, 1f)
                        alpha = (1f - p2 * 1.5f).coerceIn(0f, 1f)
                    },
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                IconButton(onClick = onClose, modifier = Modifier.size(44.dp)) {
                    Icon(YtmIcons.CollapseDown, contentDescription = "Minimise", tint = Color.White, modifier = Modifier.size(28.dp))
                }
                val isYtmTrack = track.id.startsWith("ytm:")
                Surface(
                    shape = CircleShape,
                    color = White8,
                    modifier = Modifier
                        .width(96.dp)
                        .height(36.dp)
                ) {
                    if (ui.isSwitchingSource) {
                        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            CircularProgressIndicator(modifier = Modifier.size(18.dp), color = Color.White, strokeWidth = 2.dp)
                        }
                    } else {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceEvenly,
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(horizontal = 3.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(30.dp)
                                    .clip(CircleShape)
                                    .background(if (isYtmTrack) White12 else Color.Transparent)
                                    .clickable { onSwitchSource(true) },
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(YtmIcons.YouTubeMusicCircle, contentDescription = "YouTube Music", tint = if (isYtmTrack) Color.White else White70, modifier = Modifier.size(18.dp))
                            }
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(30.dp)
                                    .clip(CircleShape)
                                    .background(if (!isYtmTrack) White12 else Color.Transparent)
                                    .clickable { onSwitchSource(false) },
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(YtmIcons.PiServer, contentDescription = "Pi Server", tint = if (!isYtmTrack) Color.White else White70, modifier = Modifier.size(18.dp))
                            }
                        }
                    }
                }
                IconButton(onClick = onMore, modifier = Modifier.size(44.dp)) {
                    Icon(YtmIcons.MoreVert, contentDescription = "Menu", tint = Color.White, modifier = Modifier.size(24.dp))
                }
            }

            // 3) Compact Top Mini-Player (fades/slides in during Phase B: 0.50 -> 1.0)
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = statusTop + 6.dp, start = 10.dp, end = 10.dp)
                    .graphicsLayer {
                        val p2 = ((drawerAnim.value - 0.50f) / 0.50f).coerceIn(0f, 1f)
                        alpha = ((p2 - 0.10f) / 0.90f).coerceIn(0f, 1f)
                        translationY = (1f - p2) * 28.dp.toPx()
                    }
            ) {
                FloatingMiniPlayer(
                    track = track,
                    isPlaying = ui.isPlaying,
                    progressFlow = progressFlow,
                    dynamicColor = dynPrimary,
                    coverUrl = thumbUrl(track.coverArt),
                    onTap = {
                        if (drawerAnim.value > 0.5f) {
                            scope.launch { drawerAnim.animateTo(0f, spring(dampingRatio = 0.86f, stiffness = Spring.StiffnessMediumLow)) }
                        }
                    },
                    onTogglePlay = onTogglePlay,
                    onNext = onNext,
                    onPrev = onPrev
                )
            }

            // 4) Title, Artist & Fading Action Pills + Overlapping Seekbar/Controls (100% GPU layers)
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = controlsStartTop, start = 20.dp, end = 20.dp)
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    // Title & Artist (glides up smoothly to overlap bottom fade of art)
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .graphicsLayer {
                                val p = drawerAnim.value
                                val p1 = (p / 0.50f).coerceIn(0f, 1f)
                                val p2 = ((p - 0.50f) / 0.50f).coerceIn(0f, 1f)
                                translationY = (controlsMidTopPx - controlsStartTopPx) * p1 - 60.dp.toPx() * p2
                                alpha = (1f - p2 * 1.4f).coerceIn(0f, 1f)
                            }
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(2.dp),
                            modifier = Modifier.clickable {
                                onOpenInsights()
                                showInsightsSheet = true
                            }
                        ) {
                            Text(
                                track.title,
                                color = Color.White,
                                fontSize = 24.sp,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier
                                    .weight(1f, fill = false)
                                    .then(if (ui.titleMarquee) Modifier.basicMarquee() else Modifier)
                            )
                            Icon(YtmIcons.ChevronRight, null, tint = Color.White.copy(alpha = 0.85f), modifier = Modifier.size(22.dp))
                        }
                        Spacer(Modifier.height(2.dp))
                        Text(
                            track.artist,
                            color = Color.White.copy(alpha = 0.75f),
                            fontSize = 16.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.clickable(onClick = onGoToArtist)
                        )
                    }

                    // Action Pills Row (fades out without squeezing!)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(54.dp)
                            .graphicsLayer {
                                val p1 = (drawerAnim.value / 0.50f).coerceIn(0f, 1f)
                                alpha = (1f - p1 * 1.85f).coerceIn(0f, 1f)
                                translationY = (controlsMidTopPx - controlsStartTopPx) * p1 - 14.dp.toPx() * p1
                            }
                            .horizontalScroll(rememberScrollState())
                            .padding(top = 14.dp, bottom = 4.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        ProActionPill(
                            label = if (track.starred) "Liked" else "Like",
                            icon = if (track.starred) YtmIcons.ThumbUpFilled else YtmIcons.ThumbUpOutline,
                            active = track.starred,
                            onClick = onToggleFavorite
                        )
                        ProActionPill(
                            label = "Lyrics",
                            icon = YtmIcons.LyricsQuote,
                            onClick = { showLyricsSheet = true }
                        )
                        ProActionPill(
                            label = "Devices",
                            icon = Icons.Rounded.SpeakerGroup,
                            onClick = { showDevicesSheet = true }
                        )
                        ProActionPill(
                            label = "Save",
                            icon = YtmIcons.SaveQueue,
                            onClick = onSaveToPlaylist
                        )
                        ProActionPill(
                            label = "${ui.playbackSpeed}x",
                            icon = Icons.Rounded.Speed,
                            active = ui.playbackSpeed != 1.0f,
                            onClick = onCycleSpeed
                        )
                        val abLabel = when {
                            ui.loopAMs != null && ui.loopBMs != null -> "A-B On"
                            ui.loopAMs != null -> "Set B"
                            else -> "A-B"
                        }
                        ProActionPill(
                            label = abLabel,
                            icon = Icons.Rounded.Loop,
                            active = ui.loopAMs != null,
                            onClick = onCycleAbLoop
                        )
                        val sleepLabel = if (ui.sleepRemainingSec > 0) {
                            "${ui.sleepRemainingSec / 60}:${(ui.sleepRemainingSec % 60).toString().padStart(2, '0')}"
                        } else if (ui.sleepMode == "eot") {
                            "Track end"
                        } else {
                            "Sleep"
                        }
                        ProActionPill(
                            label = sleepLabel,
                            icon = Icons.Rounded.Bedtime,
                            active = ui.sleepMode != "off",
                            onClick = onCycleSleep
                        )
                        ProActionPill(
                            label = "EQ",
                            icon = Icons.Rounded.Equalizer,
                            active = ui.eqEnabled,
                            onClick = onOpenEq
                        )
                    }

                    // Seekbar + Playback Controls (glides smoothly up over fading pills)
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .graphicsLayer {
                                val p = drawerAnim.value
                                val p1 = (p / 0.50f).coerceIn(0f, 1f)
                                val p2 = ((p - 0.50f) / 0.50f).coerceIn(0f, 1f)
                                translationY = ((controlsMidTopPx - controlsStartTopPx) - controlsOverlapLiftPx) * p1 - 60.dp.toPx() * p2
                                alpha = (1f - p2 * 1.4f).coerceIn(0f, 1f)
                            }
                    ) {
                        NowPlayingSeekSection(
                            progressFlow = progressFlow,
                            isPlaying = ui.isPlaying,
                            wavyEnabled = ui.wavySeekbarEnabled,
                            loopAMs = ui.loopAMs,
                            loopBMs = ui.loopBMs,
                            onSeek = onSeek
                        )

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 10.dp, bottom = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            IconButton(onClick = onToggleShuffle, modifier = Modifier.size(48.dp)) {
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    Icon(
                                        YtmIcons.ShuffleSharp,
                                        contentDescription = "Shuffle",
                                        tint = if (ui.shuffleEnabled) Color.White else Color.White.copy(alpha = 0.80f),
                                        modifier = Modifier.size(26.dp)
                                    )
                                    if (ui.shuffleEnabled) {
                                        Spacer(Modifier.height(2.dp))
                                        Box(Modifier.size(4.dp).clip(CircleShape).background(Color.White))
                                    }
                                }
                            }
                            IconButton(onClick = onPrev, modifier = Modifier.size(54.dp)) {
                                Icon(YtmIcons.SkipPrevSharp, null, tint = Color.White, modifier = Modifier.size(38.dp))
                            }
                            Box(
                                modifier = Modifier
                                    .size(72.dp)
                                    .clip(CircleShape)
                                    .background(Color.White)
                                    .clickable(onClick = onTogglePlay),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    if (ui.isPlaying) YtmIcons.PauseSharp else YtmIcons.PlaySharp,
                                    contentDescription = "Play/Pause",
                                    tint = OledBlack,
                                    modifier = Modifier.size(38.dp)
                                )
                            }
                            IconButton(onClick = onNext, modifier = Modifier.size(54.dp)) {
                                Icon(YtmIcons.SkipNextSharp, null, tint = Color.White, modifier = Modifier.size(38.dp))
                            }
                            IconButton(onClick = onToggleRepeat, modifier = Modifier.size(48.dp)) {
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    Icon(
                                        YtmIcons.RepeatOneSharp,
                                        contentDescription = "Repeat",
                                        tint = if (ui.repeatEnabled) Color.White else Color.White.copy(alpha = 0.80f),
                                        modifier = Modifier.size(26.dp)
                                    )
                                    if (ui.repeatEnabled) {
                                        Spacer(Modifier.height(2.dp))
                                        Box(Modifier.size(4.dp).clip(CircleShape).background(Color.White))
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // 5) Transparent, Seamless Queue-Only Drawer (GPU translationY, zero relayout!)
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = sheetEndTop)
                    .fillMaxHeight()
                    .graphicsLayer {
                        val p = drawerAnim.value
                        val p1 = (p / 0.50f).coerceIn(0f, 1f)
                        val p2 = ((p - 0.50f) / 0.50f).coerceIn(0f, 1f)
                        val topY = if (p <= 0.50f) {
                            sheetStartTopPx + (sheetMidTopPx - sheetStartTopPx) * p1
                        } else {
                            sheetMidTopPx + (sheetEndTopPx - sheetMidTopPx) * p2
                        }
                        translationY = (topY - sheetEndTopPx).coerceAtLeast(0f)
                    }
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(bottom = navBottom)
                ) {
                    // Drag Handle + Queue Header
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .pointerInput(Unit) {
                                detectVerticalDragGestures(
                                    onDragStart = { lastDragDelta = 0f },
                                    onVerticalDrag = { _, dragAmount ->
                                        lastDragDelta = dragAmount
                                        scope.launch {
                                            drawerAnim.snapTo((drawerAnim.value - (dragAmount / dragDenominatorPx)).coerceIn(0f, 1f))
                                        }
                                    },
                                    onDragEnd = { snapDrawer(lastDragDelta) },
                                    onDragCancel = { snapDrawer(0f) }
                                )
                            },
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Spacer(Modifier.height(6.dp))
                        Box(
                            modifier = Modifier
                                .width(38.dp)
                                .height(4.dp)
                                .graphicsLayer { alpha = (1f - drawerAnim.value * 5f).coerceIn(0f, 1f) }
                                .clip(CircleShape)
                                .background(Color.White.copy(alpha = 0.35f))
                        )
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    scope.launch {
                                        val target = if (drawerAnim.value < 0.25f) 0.50f else 0f
                                        drawerAnim.animateTo(target, spring(dampingRatio = 0.86f))
                                    }
                                }
                                .padding(horizontal = 16.dp, vertical = 8.dp)
                        ) {
                            // Centered "Queue" label at 0.0f (fades out as expanded header fades in)
                            Text(
                                "Queue",
                                color = Color.White,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier
                                    .align(Alignment.Center)
                                    .graphicsLayer { alpha = (1f - drawerAnim.value * 5f).coerceIn(0f, 1f) }
                            )
                            // Left "Queue" + Right Smooth Flow & Save icons (fades in smoothly)
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .graphicsLayer { alpha = ((drawerAnim.value - 0.08f) / 0.18f).coerceIn(0f, 1f) },
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text("Queue", color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                    IconButton(onClick = onSmoothFlow, modifier = Modifier.size(34.dp)) {
                                        Icon(Icons.Rounded.AutoAwesome, contentDescription = "Smooth Flow", tint = Color.White, modifier = Modifier.size(20.dp))
                                    }
                                    IconButton(onClick = onSaveToPlaylist, modifier = Modifier.size(34.dp)) {
                                        Icon(YtmIcons.SaveQueue, contentDescription = "Save queue", tint = Color.White, modifier = Modifier.size(22.dp))
                                    }
                                }
                            }
                        }
                    }

                    // Queue List (True split-screen scroll at 0.50f middle detent + 120Hz silky-smooth)
                    val queueListState = rememberLazyListState()
                    val queueNestedScroll = remember {
                        object : NestedScrollConnection {
                            override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
                                // Only expand drawer from 0.0f -> 0.50f when dragging UP from collapsed state;
                                // once at 0.50f middle detent or 1.0f fullscreen, let LazyColumn scroll tracks independently!
                                if (available.y < 0f && drawerAnim.value < 0.45f) {
                                    scope.launch {
                                        drawerAnim.snapTo((drawerAnim.value + (-available.y / dragDenominatorPx)).coerceIn(0f, 0.50f))
                                    }
                                    return Offset(0f, available.y)
                                }
                                // When pulling DOWN at the very top of Queue, collapse drawer smoothly
                                val atTop = queueListState.firstVisibleItemIndex == 0 && queueListState.firstVisibleItemScrollOffset == 0
                                if (available.y > 0f && atTop && drawerAnim.value > 0f) {
                                    scope.launch {
                                        drawerAnim.snapTo((drawerAnim.value - (available.y / dragDenominatorPx)).coerceIn(0f, 1f))
                                    }
                                    return Offset(0f, available.y)
                                }
                                return Offset.Zero
                            }

                            override suspend fun onPreFling(available: androidx.compose.ui.unit.Velocity): androidx.compose.ui.unit.Velocity {
                                val atTop = queueListState.firstVisibleItemIndex == 0 && queueListState.firstVisibleItemScrollOffset == 0
                                if (drawerAnim.value > 0.01f && (drawerAnim.value < 0.45f || (atTop && available.y > 0f))) {
                                    snapDrawer(-available.y / 100f)
                                    return available
                                }
                                return androidx.compose.ui.unit.Velocity.Zero
                            }
                        }
                    }
                    LazyColumn(
                        state = queueListState,
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                            .nestedScroll(queueNestedScroll)
                            .graphicsLayer { alpha = ((drawerAnim.value - 0.06f) / 0.22f).coerceIn(0f, 1f) }
                    ) {
                        itemsIndexed(
                            items = ui.queue,
                            key = { idx, t -> "q_${idx}_${t.id}" },
                            contentType = { _, _ -> "queue_track" }
                        ) { idx, qTrack ->
                            val isCur = idx == ui.currentIndex
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { onPlayQueueIdx(idx) }
                                    .background(if (isCur) White8 else Color.Transparent)
                                    .padding(horizontal = 16.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                AsyncImage(
                                    model = thumbUrl(qTrack.coverArt),
                                    contentDescription = qTrack.title,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier
                                        .size(48.dp)
                                        .clip(RoundedCornerShape(4.dp))
                                        .background(SurfaceDark)
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        qTrack.title,
                                        color = Color.White,
                                        fontSize = 14.sp,
                                        fontWeight = if (isCur) FontWeight.Bold else FontWeight.Medium,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        "${qTrack.artist} • ${formatTime(qTrack.durationSec * 1000L)}",
                                        color = White70,
                                        fontSize = 12.sp,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                var qMenuOpen by remember { mutableStateOf(false) }
                                Box {
                                    IconButton(onClick = { qMenuOpen = true }, modifier = Modifier.size(34.dp)) {
                                        Icon(YtmIcons.DragHandle, contentDescription = "Reorder", tint = White70, modifier = Modifier.size(22.dp))
                                    }
                                    DropdownMenu(
                                        expanded = qMenuOpen,
                                        onDismissRequest = { qMenuOpen = false },
                                        containerColor = SurfaceDark
                                    ) {
                                        if (idx > 0) {
                                            DropdownMenuItem(
                                                text = { Text("Move up", color = Color.White) },
                                                onClick = { qMenuOpen = false; onMoveQueue(idx, idx - 1) }
                                            )
                                        }
                                        if (idx < ui.queue.lastIndex) {
                                            DropdownMenuItem(
                                                text = { Text("Move down", color = Color.White) },
                                                onClick = { qMenuOpen = false; onMoveQueue(idx, idx + 1) }
                                            )
                                        }
                                        if (!isCur) {
                                            DropdownMenuItem(
                                                text = { Text("Remove from queue", color = Color(0xFFFF6B6B)) },
                                                onClick = { qMenuOpen = false; onRemoveQueue(idx) }
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    // Full-Screen Immersive Lyrics Overlay (stays in our dynamic theme)
    AnimatedVisibility(
        visible = showLyricsSheet,
        enter = fadeIn(tween(220)) + slideInVertically { it / 8 },
        exit = fadeOut(tween(180)) + slideOutVertically { it / 8 }
    ) {
        BackHandler(enabled = showLyricsSheet) { showLyricsSheet = false }
        val listState = rememberLazyListState()
        LaunchedEffect(ui.activeLyricIdx) {
            if (ui.activeLyricIdx >= 0) {
                listState.animateScrollToItem((ui.activeLyricIdx - 2).coerceAtLeast(0))
            }
        }
        val lyricFontSize = when (ui.lyricsFontSize) {
            "Compact" -> 18.sp
            "Large" -> 26.sp
            else -> 22.sp
        }
        val lyricAlign = if (ui.lyricsCentered) TextAlign.Center else TextAlign.Start
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Brush.verticalGradient(listOf(topColor, midColor, OledBlack)))
                .windowInsetsPadding(WindowInsets.systemBars)
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                // Compact Immersive Header (Cover + Title + SVG Fix Lyrics + Close)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    IconButton(onClick = { showLyricsSheet = false }, modifier = Modifier.size(40.dp)) {
                        Icon(YtmIcons.CollapseDown, contentDescription = "Close lyrics", tint = Color.White, modifier = Modifier.size(26.dp))
                    }
                    AsyncImage(
                        model = thumbUrl(track.coverArt),
                        contentDescription = track.title,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.size(40.dp).clip(RoundedCornerShape(6.dp)).background(SurfaceDark)
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(track.title, color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(track.artist, color = White70, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    val shareCtx = androidx.compose.ui.platform.LocalContext.current
                    IconButton(
                        onClick = {
                            val snippet = ui.lyrics.getOrNull(ui.activeLyricIdx)?.text
                                ?: ui.plainLyrics.lines().take(3).joinToString("\n")
                            if (snippet.isNotBlank()) {
                                val intent = android.content.Intent(android.content.Intent.ACTION_SEND).apply {
                                    type = "text/plain"
                                    putExtra(android.content.Intent.EXTRA_TEXT, "\"$snippet\"\n— ${track.title} by ${track.artist}")
                                }
                                shareCtx.startActivity(android.content.Intent.createChooser(intent, "Share lyrics"))
                            }
                        },
                        modifier = Modifier.size(40.dp)
                    ) {
                        Icon(Icons.Rounded.Share, contentDescription = "Share lyrics", tint = Color.White, modifier = Modifier.size(20.dp))
                    }
                    IconButton(onClick = onOpenLyricsPicker, modifier = Modifier.size(40.dp)) {
                        Icon(YtmIcons.LyricsSearch, contentDescription = "Select lyrics source", tint = Color.White, modifier = Modifier.size(22.dp))
                    }
                }

                Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                    if (ui.lyrics.isNotEmpty()) {
                        LazyColumn(
                            state = listState,
                            contentPadding = PaddingValues(horizontal = 24.dp, vertical = 32.dp),
                            verticalArrangement = Arrangement.spacedBy(20.dp),
                            modifier = Modifier.fillMaxSize()
                        ) {
                            itemsIndexed(ui.lyrics) { idx, line ->
                                val active = idx == ui.activeLyricIdx
                                Text(
                                    line.text,
                                    color = if (active) Color.White else White70.copy(alpha = 0.36f),
                                    fontSize = if (active) (lyricFontSize.value + 4f).sp else lyricFontSize,
                                    lineHeight = if (active) (lyricFontSize.value + 12f).sp else (lyricFontSize.value + 8f).sp,
                                    fontWeight = if (active) FontWeight.Bold else FontWeight.SemiBold,
                                    textAlign = lyricAlign,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable { onSeek(line.timeMs) }
                                )
                            }
                        }
                    } else if (ui.plainLyrics.isNotBlank()) {
                        Text(
                            ui.plainLyrics,
                            color = Color.White.copy(alpha = 0.88f),
                            fontSize = lyricFontSize,
                            lineHeight = (lyricFontSize.value + 10f).sp,
                            textAlign = lyricAlign,
                            modifier = Modifier
                                .fillMaxSize()
                                .verticalScroll(rememberScrollState())
                                .padding(horizontal = 24.dp, vertical = 28.dp)
                        )
                    } else {
                        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            Text("No lyrics found for this track.", color = White70, fontSize = 15.sp)
                        }
                    }
                }
            }
        }
    }

    // Devices Modal Bottom Sheet (from Devices pill)
    if (showDevicesSheet) {
        ModalBottomSheet(
            onDismissRequest = { showDevicesSheet = false },
            containerColor = SurfaceDark,
            contentColor = Color.White
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
                    .padding(bottom = 28.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text("Connected Devices", color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                if (ui.syncDevices.isEmpty()) {
                    Text("No other active TrueMusic devices found.", color = White70, fontSize = 13.sp, modifier = Modifier.padding(vertical = 12.dp))
                } else {
                    ui.syncDevices.forEach { dev ->
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = SurfaceHigh
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(dev.deviceName, color = Color.White, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                                    Text(
                                        dev.trackTitle ?: "Idle",
                                        color = White70,
                                        fontSize = 12.sp,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                TextButton(onClick = { onHandoff(dev) }) {
                                    Text("Take over", color = Color.White, fontSize = 12.sp)
                                }
                                IconButton(onClick = { onRemoteCmd(dev.deviceId, if (dev.playing) "pause" else "play") }) {
                                    Icon(
                                        if (dev.playing) YtmIcons.PauseSharp else YtmIcons.PlaySharp,
                                        null,
                                        tint = Color.White
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showInsightsSheet) {
        ModalBottomSheet(
            onDismissRequest = { showInsightsSheet = false },
            containerColor = Color(0xFF141418),
            contentColor = Color.White
        ) {
            val ins = ui.trackInsights
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp, vertical = 12.dp)
                    .padding(bottom = 28.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    AsyncImage(
                        model = thumbUrl(track.coverArt),
                        contentDescription = track.title,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.size(56.dp).clip(RoundedCornerShape(8.dp)).background(SurfaceDark)
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(track.title, color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.Bold, maxLines = 2, overflow = TextOverflow.Ellipsis)
                        Text("${track.artist} • ${track.album}", color = White70, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    Surface(shape = CircleShape, color = White12) {
                        Text(
                            if (track.id.startsWith("ytm:")) "YouTube Music" else "Pi Server",
                            color = Color.White,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                        )
                    }
                }

                if (ui.isLoadingInsights) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(vertical = 20.dp),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        CircularProgressIndicator(modifier = Modifier.size(20.dp), color = Color.White, strokeWidth = 2.dp)
                        Spacer(Modifier.width(10.dp))
                        Text("Fetching audio specs & trivia...", color = White70, fontSize = 13.sp)
                    }
                } else if (ins != null) {
                    Text("Audio Specs", color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                    Row(
                        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        val sizeMb = if (ins.sizeBytes > 0) String.format("%.1f MB", ins.sizeBytes / (1024f * 1024f)) else "Stream"
                        listOfNotNull(
                            "Format: ${ins.format.uppercase()}",
                            if (ins.bitrateKbps > 0) "${ins.bitrateKbps} kbps" else null,
                            if (ins.sampleRateHz > 0) "${ins.sampleRateHz / 1000.0} kHz" else null,
                            sizeMb,
                            if (ins.year > 0) "${ins.year}" else null,
                            ins.genre.takeIf { it.isNotBlank() }
                        ).forEach { chip ->
                            Surface(shape = RoundedCornerShape(8.dp), color = SurfaceDark, border = BorderStroke(1.dp, White12)) {
                                Text(chip, color = Color.White, fontSize = 12.sp, modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp))
                            }
                        }
                    }

                    if (ins.didYouKnow.isNotEmpty()) {
                        Surface(shape = RoundedCornerShape(12.dp), color = SurfaceDark, border = BorderStroke(1.dp, White12)) {
                            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Icon(Icons.Rounded.AutoAwesome, null, tint = Color(0xFFFFD54F), modifier = Modifier.size(16.dp))
                                    Text("Did You Know?", color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                                }
                                ins.didYouKnow.forEach { fact ->
                                    Text("• $fact", color = White70, fontSize = 13.sp, lineHeight = 19.sp)
                                }
                            }
                        }
                    }

                    if (ins.artistBio.isNotBlank()) {
                        Surface(shape = RoundedCornerShape(12.dp), color = SurfaceDark, border = BorderStroke(1.dp, White12)) {
                            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text("About ${track.artist}", color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                                Text(ins.artistBio, color = White70, fontSize = 13.sp, lineHeight = 19.sp)
                            }
                        }
                    }

                    if (ins.similarArtists.isNotEmpty()) {
                        Text("Similar Artists", color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                        Row(
                            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            ins.similarArtists.forEach { sim ->
                                Surface(shape = CircleShape, color = White12) {
                                    Text(sim, color = Color.White, fontSize = 12.sp, modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp))
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (ui.showLyricPicker) {
        AlertDialog(
            onDismissRequest = onDismissLyricPicker,
            containerColor = SurfaceDark,
            title = { Text("Choose Lyrics", color = Color.White) },
            text = {
                LazyColumn(modifier = Modifier.heightIn(max = 320.dp)) {
                    items(ui.lyricChoices) { ch ->
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onApplyLyricChoice(ch) }
                                .padding(vertical = 8.dp)
                        ) {
                            Text(ch.name, color = Color.White, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                            Text("${ch.artist} • ${ch.album} (${ch.durationSec}s)", color = White70, fontSize = 12.sp)
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = onDismissLyricPicker) { Text("Close", color = Color.White) }
            }
        )
    }
}

@Composable
private fun YtmAccountScreen(
    username: String,
    serverUrl: String,
    ytmConnected: Boolean,
    ytmAccountName: String,
    onClose: () -> Unit,
    onConnectYtm: () -> Unit,
    onDisconnectYtm: () -> Unit,
    onDownloads: () -> Unit,
    onLiked: () -> Unit,
    onOpenEq: () -> Unit,
    onOpenStats: () -> Unit,
    onOpenSettings: () -> Unit,
    onRefresh: () -> Unit,
    onLogout: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(OledBlack)
            .windowInsetsPadding(WindowInsets.systemBars)
            .verticalScroll(rememberScrollState())
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(56.dp)
                .padding(horizontal = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onClose) {
                Icon(Icons.Rounded.Close, contentDescription = "Close", tint = Color.White)
            }
            Spacer(Modifier.width(8.dp))
            Text("Account", color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.Bold)
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(CircleShape)
                    .background(AvatarOrange),
                contentAlignment = Alignment.Center
            ) {
                Text(username.firstOrNull()?.uppercase() ?: "S", color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.Bold)
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(username, color = Color.White, fontSize = 17.sp, fontWeight = FontWeight.SemiBold)
                Text(serverUrl, color = White70, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }

        // YouTube Music Account Card
        Surface(
            shape = RoundedCornerShape(14.dp),
            color = SurfaceDark,
            border = BorderStroke(1.dp, White12),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 6.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .clip(CircleShape)
                        .background(YtRed),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(YtmIcons.PlaySharp, null, tint = Color.White, modifier = Modifier.size(18.dp))
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        if (ytmConnected) "YouTube Music Connected" else "YouTube Music",
                        color = Color.White,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        if (ytmConnected) ytmAccountName.ifBlank { "Streaming & Liked active" } else "Sign in to stream alongside Pi library",
                        color = White70,
                        fontSize = 12.sp
                    )
                }
                if (ytmConnected) {
                    TextButton(onClick = onDisconnectYtm) {
                        Text("Disconnect", color = Color(0xFFFF6B6B), fontSize = 12.sp)
                    }
                } else {
                    Button(
                        onClick = onConnectYtm,
                        shape = CircleShape,
                        colors = ButtonDefaults.buttonColors(containerColor = Color.White, contentColor = OledBlack),
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp)
                    ) {
                        Text("Connect", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }

        HorizontalDivider(color = White8, modifier = Modifier.padding(vertical = 8.dp))

        AccountMenuRow(Icons.Rounded.DownloadForOffline, "Downloads", onDownloads)
        AccountMenuRow(Icons.Rounded.Favorite, "Liked Music", onLiked)
        AccountMenuRow(Icons.Rounded.Equalizer, "Equalizer & Bass Boost", onOpenEq)
        AccountMenuRow(Icons.Rounded.Insights, "Listening Stats", onOpenStats)
        AccountMenuRow(Icons.Rounded.Refresh, "Refresh library", onRefresh)
        HorizontalDivider(color = White8, modifier = Modifier.padding(vertical = 8.dp))
        AccountMenuRow(Icons.Rounded.Settings, "Settings", onOpenSettings)
        AccountMenuRow(Icons.AutoMirrored.Rounded.Logout, "Sign out", onLogout)
    }
}

@Composable
private fun AccountMenuRow(icon: ImageVector, label: String, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 20.dp, vertical = 15.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(20.dp)
    ) {
        Icon(icon, contentDescription = null, tint = Color.White, modifier = Modifier.size(22.dp))
        Text(label, color = Color.White, fontSize = 16.sp)
    }
}

@Composable
private fun M3ExpressiveLoader(modifier: Modifier = Modifier) {
    val inf = rememberInfiniteTransition(label = "m3Loader")
    val angle by inf.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(tween(2400, easing = LinearEasing)),
        label = "m3Rot"
    )
    val morph by inf.animateFloat(
        initialValue = 0.14f,
        targetValue = 0.28f,
        animationSpec = infiniteRepeatable(
            animation = tween(900, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "m3Morph"
    )
    Canvas(modifier = modifier.graphicsLayer { rotationZ = angle }) {
        val cx = size.width / 2f
        val cy = size.height / 2f
        val baseR = size.minDimension * 0.36f
        val lobes = 8
        val steps = 120
        val path = Path()
        for (i in 0..steps) {
            val theta = (2.0 * PI * i / steps)
            val r = baseR * (1f + morph * kotlin.math.cos(lobes * theta).toFloat())
            val x = cx + r * kotlin.math.cos(theta).toFloat()
            val y = cy + r * kotlin.math.sin(theta).toFloat()
            if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
        }
        path.close()
        drawPath(path = path, color = Color.White)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun YtmSettingsScreen(
    page: SettingsPage,
    ui: TrueMusicUiState,
    vm: TrueMusicViewModel,
    onNavigate: (SettingsPage) -> Unit,
    onBack: () -> Unit,
    onOpenEq: () -> Unit
) {
    val uriHandler = LocalUriHandler.current
    var showDuplicatesSheet by remember { mutableStateOf(false) }
    val title = when (page) {
        SettingsPage.MAIN -> "Settings"
        SettingsPage.PRO -> "Sonora Pro"
        SettingsPage.GENERAL -> "General"
        SettingsPage.PLAYBACK -> "Playback"
        SettingsPage.DATA_SAVING -> "Data saving"
        SettingsPage.DOWNLOADS -> "Downloads and storage"
        SettingsPage.NOTIFICATIONS -> "Notifications"
        SettingsPage.PRIVACY -> "Privacy and data"
        SettingsPage.RECOMMENDATIONS -> "Recommendations"
        SettingsPage.ABOUT -> "About Sonora"
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
            .windowInsetsPadding(WindowInsets.systemBars)
    ) {
        // YTM Flat 56dp Top Bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(56.dp)
                .padding(horizontal = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back", tint = Color.White)
            }
            Spacer(Modifier.width(12.dp))
            Text(title, color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.Medium)
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(bottom = 32.dp)
        ) {
            when (page) {
                SettingsPage.MAIN -> {
                    YtmMainCategoryRow("Sonora Pro") { onNavigate(SettingsPage.PRO) }
                    YtmMainCategoryRow("General") { onNavigate(SettingsPage.GENERAL) }
                    YtmMainCategoryRow("Playback") { onNavigate(SettingsPage.PLAYBACK) }
                    YtmMainCategoryRow("Data saving") { onNavigate(SettingsPage.DATA_SAVING) }
                    YtmMainCategoryRow("Downloads and storage") { onNavigate(SettingsPage.DOWNLOADS) }
                    YtmMainCategoryRow("Notifications") { onNavigate(SettingsPage.NOTIFICATIONS) }
                    YtmMainCategoryRow("Privacy and data") { onNavigate(SettingsPage.PRIVACY) }
                    YtmMainCategoryRow("Recommendations") { onNavigate(SettingsPage.RECOMMENDATIONS) }
                    YtmMainCategoryRow("About Sonora") { onNavigate(SettingsPage.ABOUT) }
                }

                SettingsPage.PRO -> {
                    ProSectionLabel("Appearance")
                    ProChoiceRow(vm, "artwork_style", "Artwork style", listOf("Rounded Square", "Animated Ken Burns", "Rotating Vinyl", "Full Blur"), "Rounded Square", Icons.Rounded.Album)
                    ProChoiceRow(vm, "backdrop_intensity", "Backdrop intensity", listOf("Pure OLED", "Subtle", "Balanced", "Vibrant"), "Balanced", Icons.Rounded.Palette)
                    ProChoiceRow(vm, "accent_color", "Accent theme", listOf("YTM Red", "Monochrome White", "Mint", "Amber", "Violet"), "YTM Red", Icons.Rounded.ColorLens)
                    ProSwitchRow(vm, "miniplayer_dynamic", "Dynamic mini-player tint", true, Icons.Rounded.Contrast)
                    ProSwitchRow(vm, "title_marquee", "Scrolling title marquee", true, Icons.Rounded.TextFields)
                    ProSwitchRow(vm, "lyrics_centered", "Centered lyrics", false, Icons.Rounded.FormatAlignCenter)
                    ProChoiceRow(vm, "lyrics_font_size", "Lyrics font size", listOf("Compact", "Medium", "Large"), "Medium", Icons.Rounded.FormatSize)
                    ProSwitchRow(vm, "wavy_seekbar", "M3 Expressive wavy seekbar", true, Icons.Rounded.Waves)

                    ProSectionLabel("Library & Discovery")
                    ProSwitchRow(vm, "fetch_missing_art", "Auto-fetch missing album art", true, Icons.Rounded.ImageSearch)
                    ProSwitchRow(vm, "smart_art_cache", "Smart on-phone album art cache", true, Icons.Rounded.Cached)
                    ProSwitchRow(vm, "complete_album", "Complete the album discovery", true, Icons.Rounded.LibraryAdd)

                    ProSectionLabel("Integrations & Playback")
                    ProSwitchRow(vm, "sponsorblock", "SponsorBlock (Skip non-music segments)", true, Icons.Rounded.VerifiedUser)
                    ProSwitchRow(vm, "remember_pos", "Remember track position (2m+)", true, Icons.Rounded.BookmarkAdded)
                    ProSwitchRow(vm, "fade_pause", "Fade on play / pause", true, Icons.Rounded.GraphicEq)
                    ProSwitchRow(vm, "sleep_fade", "Sleep timer fade-out", true, Icons.Rounded.Bedtime)
                    ProSwitchRow(vm, "mono_audio", "Mono audio", false, Icons.Rounded.Speaker)
                    ProSwitchRow(vm, "audio_focus_duck", "Duck audio focus", false, Icons.Rounded.VolumeDown)

                    ProSectionLabel("Smart Queue & Gestures")
                    ProSwitchRow(vm, "autoplay", "Autoplay endless radio", true, Icons.Rounded.AutoAwesome)
                    ProChoiceRow(vm, "autoplay_source", "Autoplay radio source", listOf("Same Source Only", "Mix Pi + YTM"), "Same Source Only", Icons.Rounded.QueueMusic)
                    ProSwitchRow(vm, "persistent_queue", "Persistent queue", true, Icons.AutoMirrored.Rounded.PlaylistPlay)
                    ProChoiceRow(vm, "swipe_action", "Track row swipe action", listOf("Play Next", "Add to Queue", "Off"), "Play Next", Icons.Rounded.Swipe)
                    ProChoiceRow(vm, "haptics", "Haptic feedback", listOf("Off", "Subtle", "Crisp"), "Subtle", Icons.Rounded.Vibration)

                    ProSectionLabel("Pi & Network")
                    ProChoiceRow(vm, "network_mode", "Pi connection priority", listOf("Auto", "LAN First", "Tailscale Only", "Offline-Only"), "Auto", Icons.Rounded.Dns)
                    ProSwitchRow(vm, "preload_next", "Preload next track", true, Icons.Rounded.Bolt)
                }

                SettingsPage.GENERAL -> {
                    YtmChoiceRow(
                        title = "Default start page",
                        options = listOf("HOME", "LIBRARY", "LIKED", "DOWNLOADS"),
                        current = ui.startPage.name,
                        onSelect = { vm.setStartPage(NavTab.valueOf(it)) }
                    )
                    YtmPlaceholderSwitch(vm, "dynamic_theme", "Dynamic player colors", "Tint mini-player and Now Playing from album art", true)
                    YtmPlaceholderSwitch(vm, "offline_badge", "Show offline badge", "Display check icon next to downloaded tracks", true)
                    YtmPlaceholderSwitch(vm, "keep_screen_on", "Keep screen on in Now Playing", "Prevent display sleep while Now Playing is open", false)
                    YtmPlaceholderChoice(vm, "seek_sec", "Double-tap to seek", listOf("5s", "10s", "15s", "30s"), "10s")
                    HorizontalDivider(color = White8, modifier = Modifier.padding(vertical = 8.dp))
                    ServerUrlEditorRow(currentPrimary = ui.serverUrl) { primary, fallback ->
                        vm.updateServerUrls(primary, fallback)
                    }
                }

                SettingsPage.PLAYBACK -> {
                    YtmSubRow("Equalizer & Bass Boost", if (ui.eqEnabled) "Enabled" else "Off") { onOpenEq() }
                    YtmChoiceRow(
                        title = "Crossfade",
                        options = listOf("Off", "2s", "4s", "6s"),
                        current = if (ui.crossfadeSec == 0) "Off" else "${ui.crossfadeSec}s",
                        onSelect = { sel -> vm.setCrossfade(if (sel == "Off") 0 else sel.removeSuffix("s").toInt()) }
                    )
                    YtmPlaceholderChoice(vm, "def_speed", "Default playback speed", listOf("0.75x", "1.0x", "1.25x", "1.5x"), "1.0x")
                    YtmPlaceholderSwitch(vm, "gapless", "Gapless playback", "Eliminate silence between consecutive album tracks", true)
                    YtmPlaceholderSwitch(vm, "normalize", "Audio normalization", "Boost and balance loudness via LoudnessEnhancer", false)
                    YtmPlaceholderSwitch(vm, "bt_resume", "Resume on Bluetooth connect", "Automatically continue queue when headphones connect", false)
                    YtmPlaceholderSwitch(vm, "unplug_pause", "Pause on disconnect", "Pause playback when wired or Bluetooth audio disconnects", true)
                    YtmPlaceholderSwitch(vm, "skip_silence", "Skip silence", "Trim long silent intros/outros in ExoPlayer", false)
                    Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 14.dp)) {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("Stereo balance", color = Color.White, fontSize = 16.sp)
                            Text(
                                when {
                                    ui.stereoBalance < -0.1f -> "L ${(-ui.stereoBalance * 100).toInt()}%"
                                    ui.stereoBalance > 0.1f -> "R ${(ui.stereoBalance * 100).toInt()}%"
                                    else -> "Center"
                                },
                                color = Color(0xFF9E9E9E), fontSize = 13.sp
                            )
                        }
                        Slider(
                            value = ui.stereoBalance,
                            onValueChange = { vm.setStereoBalance(it) },
                            valueRange = -1f..1f,
                            colors = SliderDefaults.colors(
                                thumbColor = Color.White,
                                activeTrackColor = Color.White,
                                inactiveTrackColor = White12
                            )
                        )
                    }
                }

                SettingsPage.DATA_SAVING -> {
                    YtmPlaceholderChoice(vm, "cell_quality", "Audio quality on mobile data", listOf("128 kbps", "192 kbps", "320 kbps", "Original"), "192 kbps")
                    YtmPlaceholderChoice(vm, "wifi_quality", "Audio quality on Wi-Fi", listOf("Original", "320 kbps", "192 kbps"), "Original")
                    YtmPlaceholderSwitch(vm, "stream_wifi_only", "Stream via Wi-Fi only", "Streaming over Wi-Fi and unmetered data only helps reduce mobile data usage", false)
                    YtmPlaceholderSwitch(vm, "no_cover_preload", "Limit cover art on mobile data", "Use lower-resolution artwork off Wi-Fi", false)
                }

                SettingsPage.DOWNLOADS -> {
                    val usedMb = String.format("%.1f MB", ui.offlineBytesUsed / (1024f * 1024f))
                    YtmSubRow("Offline storage used", "$usedMb (${ui.downloadedIds.size} tracks)") {}
                    YtmPlaceholderChoice(vm, "storage_cap", "Offline storage cap", listOf("2 GB", "5 GB", "10 GB", "Unlimited"), "5 GB")
                    YtmPlaceholderSwitch(vm, "dl_wifi_only", "Download over Wi-Fi only", "Pause offline downloads when on mobile data", true)
                    YtmPlaceholderChoice(vm, "dl_quality", "Download audio quality", listOf("Original", "320 kbps", "192 kbps"), "Original")
                    YtmPlaceholderSwitch(vm, "smart_dl", "Smart downloads", "Automatically download Liked songs for offline playback", false)
                    val artSub = when {
                        ui.isRescanningArt -> "Scanning ${ui.artScanProgress}..."
                        ui.stagedArtCount > 0 -> "${ui.stagedArtCount} covers staged locally awaiting Pi relay"
                        else -> "Rescan every album via MusicBrainz & relay to Pi"
                    }
                    YtmSubRow("Redo all album art (MusicBrainz)", artSub) { vm.rescanAllAlbumArtMusicBrainz() }
                    YtmSubRow("Find & fix duplicate tracks", "Analyze library for duplicate songs & clean up") {
                        vm.analyzeDuplicates()
                        showDuplicatesSheet = true
                    }
                    YtmSubRow("Rescan Pi library", "Trigger Navidrome startScan on your Raspberry Pi") { vm.triggerPiRescan() }
                    YtmSubRow("Clear offline cache", "${ui.downloadedIds.size} tracks cached locally") { vm.clearOfflineCache() }
                }

                SettingsPage.NOTIFICATIONS -> {
                    YtmPlaceholderSwitch(vm, "notif_media", "Media playback notification", "Show lockscreen and shade controls", true)
                    YtmPlaceholderSwitch(vm, "notif_dl", "Download progress notifications", "Notify when offline albums finish downloading", true)
                }

                SettingsPage.PRIVACY -> {
                    YtmPlaceholderSwitch(vm, "device_sync", "Cross-device sync", "Share active playback state with Home Assistant & Mac", true)
                    YtmPlaceholderSwitch(vm, "scrobble", "Record play history", "Update Navidrome play counts and Recently played", true)
                    YtmPlaceholderSwitch(vm, "pause_history", "Pause listen history", "Do not log newly played tracks", false)
                }

                SettingsPage.RECOMMENDATIONS -> {
                    YtmPlaceholderSwitch(vm, "rec_quick_picks", "Show Quick picks", "Display 4-row Quick picks carousel on Home", true)
                    YtmPlaceholderSwitch(vm, "rec_speed_dial", "Show Speed dial", "Display 3x3 quick-launch grid on Home", true)
                    YtmPlaceholderSwitch(vm, "rec_recent", "Show Recently played", "Include recently played albums carousel", true)
                    YtmPlaceholderSwitch(vm, "rec_freq", "Show Most played", "Include most played albums carousel", true)
                    YtmPlaceholderSwitch(vm, "rec_newest", "Show Recently added", "Include newly ingested albums carousel", true)
                }

                SettingsPage.ABOUT -> {
                    YtmSubRow("App", "Sonora Android") {}
                    YtmSubRow("Version", "1.2.0") {}
                    YtmSubRow("GitHub Repository", "github.com/FakeerAadmi/Sonora (Tap to open)") {
                        runCatching { uriHandler.openUri("https://github.com/FakeerAadmi/Sonora") }
                    }
                    YtmSubRow("Active Server", vm.client.activeBaseUrl) {}
                    YtmSubRow("Device ID", vm.deviceId) {}
                    YtmSubRow("Library", "${ui.songs.size} songs • ${ui.albums.size} albums • ${ui.artists.size} artists") {}
                }
            }
        }
    }

    if (showDuplicatesSheet) {
        ModalBottomSheet(
            onDismissRequest = { showDuplicatesSheet = false },
            containerColor = Color(0xFF141418),
            contentColor = Color.White
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
                    .padding(bottom = 28.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Duplicate Tracks (${ui.duplicateGroups.size} groups)", color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                    if (ui.duplicateGroups.isNotEmpty()) {
                        TextButton(onClick = { vm.autoCleanAllDuplicates() }) {
                            Text("Clean All", color = Color(0xFFFF6B6B), fontWeight = FontWeight.Bold)
                        }
                    }
                }
                if (ui.duplicateGroups.isEmpty()) {
                    Text("No duplicate tracks found in your library!", color = White70, fontSize = 14.sp, modifier = Modifier.padding(vertical = 20.dp))
                } else {
                    LazyColumn(
                        modifier = Modifier.heightIn(max = 420.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        items(ui.duplicateGroups) { group ->
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = SurfaceDark,
                                border = BorderStroke(1.dp, White12)
                            ) {
                                Column(modifier = Modifier.fillMaxWidth().padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    group.forEachIndexed { idx, tr ->
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                                        ) {
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(tr.title, color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                                Text(
                                                    "${tr.artist} • ${tr.album.ifBlank { "Single" }} • ${formatTime(tr.durationSec * 1000L)}",
                                                    color = White70, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis
                                                )
                                            }
                                            if (idx == 0) {
                                                Surface(shape = CircleShape, color = Color(0xFF4ADE80).copy(alpha = 0.2f)) {
                                                    Text("Keep", color = Color(0xFF4ADE80), fontSize = 11.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp))
                                                }
                                            } else {
                                                TextButton(onClick = { vm.deleteDuplicateTrack(tr) }) {
                                                    Text("Delete", color = Color(0xFFFF6B6B), fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun YtmMainCategoryRow(title: String, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 24.dp, vertical = 18.dp)
    ) {
        Text(title, color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.Normal)
    }
}

@Composable
private fun YtmSubRow(title: String, subtitle: String, onClick: () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 20.dp, vertical = 15.dp)
    ) {
        Text(title, color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.Normal)
        Spacer(Modifier.height(2.dp))
        Text(subtitle, color = Color(0xFF9E9E9E), fontSize = 13.sp)
    }
}

@Composable
private fun YtmPlaceholderSwitch(
    vm: TrueMusicViewModel,
    key: String,
    title: String,
    subtitle: String,
    defaultVal: Boolean
) {
    var checked by remember(key) { mutableStateOf(vm.getSettingBool(key, defaultVal)) }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable {
                checked = !checked
                vm.setSettingBool(key, checked)
            }
            .padding(horizontal = 20.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(title, color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.Normal)
            Spacer(Modifier.height(2.dp))
            Text(subtitle, color = Color(0xFF9E9E9E), fontSize = 13.sp, lineHeight = 18.sp)
        }
        Spacer(Modifier.width(16.dp))
        Switch(
            checked = checked,
            onCheckedChange = {
                checked = it
                vm.setSettingBool(key, it)
            },
            colors = SwitchDefaults.colors(
                checkedThumbColor = Color.White,
                checkedTrackColor = Color(0xFF3E3E42),
                checkedBorderColor = Color.Transparent,
                uncheckedThumbColor = Color(0xFFBDBDBD),
                uncheckedTrackColor = Color(0xFF28282C),
                uncheckedBorderColor = Color.Transparent
            )
        )
    }
}

@Composable
private fun YtmPlaceholderChoice(
    vm: TrueMusicViewModel,
    key: String,
    title: String,
    options: List<String>,
    defaultVal: String
) {
    var current by remember(key) { mutableStateOf(vm.getSettingStr(key, defaultVal)) }
    YtmChoiceRow(title, options, current) {
        current = it
        vm.setSettingStr(key, it)
    }
}

@Composable
private fun YtmChoiceRow(
    title: String,
    options: List<String>,
    current: String,
    onSelect: (String) -> Unit
) {
    var showDialog by remember { mutableStateOf(false) }
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { showDialog = true }
            .padding(horizontal = 20.dp, vertical = 15.dp)
    ) {
        Text(title, color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.Normal)
        Spacer(Modifier.height(2.dp))
        Text(current, color = Color(0xFF9E9E9E), fontSize = 13.sp)
    }

    if (showDialog) {
        AlertDialog(
            onDismissRequest = { showDialog = false },
            containerColor = Color(0xFF212121),
            title = { Text(title, color = Color.White, fontWeight = FontWeight.Medium) },
            text = {
                Column {
                    options.forEach { opt ->
                        val selected = opt == current
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .clickable {
                                    onSelect(opt)
                                    showDialog = false
                                }
                                .padding(horizontal = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            RadioButton(
                                selected = selected,
                                onClick = null,
                                colors = RadioButtonDefaults.colors(
                                    selectedColor = Color.White,
                                    unselectedColor = Color(0xFF9E9E9E)
                                )
                            )
                            Spacer(Modifier.width(12.dp))
                            Text(opt, color = Color.White, fontSize = 15.sp)
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showDialog = false }) {
                    Text("Cancel", color = Color.White)
                }
            }
        )
    }
}

@Composable
private fun ProSectionLabel(title: String) {
    Text(
        text = title,
        color = Color.White,
        fontSize = 15.sp,
        fontWeight = FontWeight.Bold,
        modifier = Modifier.padding(start = 20.dp, end = 20.dp, top = 22.dp, bottom = 8.dp)
    )
}

@Composable
private fun ProSwitchRow(
    vm: TrueMusicViewModel,
    key: String,
    title: String,
    defaultVal: Boolean,
    icon: ImageVector
) {
    var checked by remember(key) { mutableStateOf(vm.getSettingBool(key, defaultVal)) }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable {
                checked = !checked
                vm.setSettingBool(key, checked)
            }
            .padding(horizontal = 20.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(18.dp)
    ) {
        Icon(icon, contentDescription = null, tint = Color.White, modifier = Modifier.size(22.dp))
        Row(
            modifier = Modifier.weight(1f),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(title, color = Color.White, fontSize = 16.sp)
            if (checked) {
                Box(modifier = Modifier.size(6.dp).clip(CircleShape).background(Color(0xFF26A69A)))
            }
        }
    }
}

@Composable
private fun ProChoiceRow(
    vm: TrueMusicViewModel,
    key: String,
    title: String,
    options: List<String>,
    defaultVal: String,
    icon: ImageVector
) {
    var current by remember(key) { mutableStateOf(vm.getSettingStr(key, defaultVal)) }
    var showDialog by remember { mutableStateOf(false) }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { showDialog = true }
            .padding(horizontal = 20.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(18.dp)
    ) {
        Icon(icon, contentDescription = null, tint = Color.White, modifier = Modifier.size(22.dp))
        Column(modifier = Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(title, color = Color.White, fontSize = 16.sp)
                Box(modifier = Modifier.size(6.dp).clip(CircleShape).background(Color(0xFF26A69A)))
            }
            Text(current, color = Color(0xFF9E9E9E), fontSize = 12.sp)
        }
    }
    if (showDialog) {
        AlertDialog(
            onDismissRequest = { showDialog = false },
            containerColor = Color(0xFF212121),
            title = { Text(title, color = Color.White, fontWeight = FontWeight.Medium) },
            text = {
                Column {
                    options.forEach { opt ->
                        val selected = opt == current
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .clickable {
                                    current = opt
                                    vm.setSettingStr(key, opt)
                                    showDialog = false
                                }
                                .padding(horizontal = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            RadioButton(
                                selected = selected,
                                onClick = null,
                                colors = RadioButtonDefaults.colors(selectedColor = Color.White, unselectedColor = Color(0xFF9E9E9E))
                            )
                            Spacer(Modifier.width(12.dp))
                            Text(opt, color = Color.White, fontSize = 15.sp)
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showDialog = false }) { Text("Cancel", color = Color.White) }
            }
        )
    }
}

@Composable
private fun NowPlayingSeekSection(
    progressFlow: StateFlow<Pair<Long, Long>>,
    isPlaying: Boolean,
    wavyEnabled: Boolean,
    loopAMs: Long?,
    loopBMs: Long?,
    onSeek: (Long) -> Unit
) {
    val prog by progressFlow.collectAsState()
    WavySeekBar(
        positionMs = prog.first,
        durationMs = prog.second,
        isPlaying = isPlaying,
        wavyEnabled = wavyEnabled,
        loopAMs = loopAMs,
        loopBMs = loopBMs,
        onSeek = onSeek
    )
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(formatTime(prog.first), color = White70, fontSize = 12.sp)
        Text(formatTime(prog.second), color = White70, fontSize = 12.sp)
    }
}

@Composable
private fun WavySeekBar(
    positionMs: Long,
    durationMs: Long,
    isPlaying: Boolean,
    wavyEnabled: Boolean,
    loopAMs: Long?,
    loopBMs: Long?,
    onSeek: (Long) -> Unit
) {
    var dragging by remember { mutableStateOf(false) }
    var dragFraction by remember { mutableFloatStateOf(0f) }

    val liveFraction = if (durationMs > 0) (positionMs.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f) else 0f
    val fraction = if (dragging) dragFraction else liveFraction

    val amplitude by animateFloatAsState(
        targetValue = if (wavyEnabled && isPlaying && !dragging) 2.6f else 0f,
        animationSpec = tween(350),
        label = "waveAmp"
    )
    val strokeWidthDp by animateFloatAsState(
        targetValue = if (dragging) 5f else 3.5f,
        animationSpec = tween(150),
        label = "strokeW"
    )
    val infiniteTransition = rememberInfiniteTransition(label = "wavePhase")
    val phase by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = (2f * PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(1300, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "phase"
    )

    Canvas(
        modifier = Modifier
            .fillMaxWidth()
            .height(30.dp)
            .pointerInput(durationMs) {
                detectTapGestures { offset ->
                    if (durationMs > 0 && size.width > 0) {
                        val f = (offset.x / size.width.toFloat()).coerceIn(0f, 1f)
                        onSeek((f * durationMs).toLong())
                    }
                }
            }
            .pointerInput(durationMs) {
                detectHorizontalDragGestures(
                    onDragStart = { offset ->
                        dragging = true
                        if (size.width > 0) dragFraction = (offset.x / size.width.toFloat()).coerceIn(0f, 1f)
                    },
                    onHorizontalDrag = { change, _ ->
                        change.consume()
                        if (size.width > 0) dragFraction = (change.position.x / size.width.toFloat()).coerceIn(0f, 1f)
                    },
                    onDragEnd = {
                        if (durationMs > 0) onSeek((dragFraction * durationMs).toLong())
                        dragging = false
                    },
                    onDragCancel = { dragging = false }
                )
            }
    ) {
        val w = size.width
        val cy = size.height / 2f
        val handleW = if (dragging) 5.dp.toPx() else 4.dp.toPx()
        val handleH = if (dragging) 22.dp.toPx() else 18.dp.toPx()
        val gap = 5.dp.toPx()
        val handleCenterX = (w * fraction).coerceIn(handleW / 2f, (w - handleW / 2f).coerceAtLeast(handleW / 2f))
        val strokePx = strokeWidthDp.dp.toPx()

        // Inactive M3 Expressive track (starts after handle gap)
        val inactiveStart = (handleCenterX + handleW / 2f + gap).coerceAtMost(w)
        if (inactiveStart < w) {
            drawLine(
                color = Color.White.copy(alpha = 0.24f),
                start = Offset(inactiveStart, cy),
                end = Offset(w, cy),
                strokeWidth = strokePx,
                cap = StrokeCap.Round
            )
        }

        if (durationMs > 0) {
            loopAMs?.let { a ->
                val ax = w * (a.toFloat() / durationMs).coerceIn(0f, 1f)
                drawLine(Color(0xFF4ADE80), Offset(ax, cy - 8.dp.toPx()), Offset(ax, cy + 8.dp.toPx()), strokeWidth = 2.dp.toPx())
            }
            loopBMs?.let { b ->
                val bx = w * (b.toFloat() / durationMs).coerceIn(0f, 1f)
                drawLine(YtRed, Offset(bx, cy - 8.dp.toPx()), Offset(bx, cy + 8.dp.toPx()), strokeWidth = 2.dp.toPx())
            }
        }

        // Active M3 Expressive wavy path (ends before handle gap)
        val activeEnd = (handleCenterX - handleW / 2f - gap).coerceAtLeast(0f)
        if (activeEnd > 2f) {
            val path = Path()
            val ampPx = amplitude.dp.toPx()
            val wavelength = 38.dp.toPx()
            path.moveTo(0f, cy)
            var x = 0f
            val step = 3f
            while (x <= activeEnd) {
                val y = cy + ampPx * sin((x / wavelength) * (2f * PI.toFloat()) - phase)
                path.lineTo(x, y)
                x += step
            }
            drawPath(
                path = path,
                color = Color.White,
                style = Stroke(width = strokePx, cap = StrokeCap.Round)
            )
        }

        // M3 Expressive vertical pill handle
        drawRoundRect(
            color = Color.White,
            topLeft = Offset(handleCenterX - handleW / 2f, cy - handleH / 2f),
            size = Size(handleW, handleH),
            cornerRadius = CornerRadius(handleW / 2f, handleW / 2f)
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun TrackOptionsSheet(
    track: Track,
    isDownloaded: Boolean,
    isDownloading: Boolean,
    coverUrl: String?,
    onDismiss: () -> Unit,
    onPlayNext: () -> Unit,
    onAddToQueue: () -> Unit,
    onAddToPlaylist: () -> Unit,
    onToggleDownload: () -> Unit,
    onGoToAlbum: () -> Unit,
    onGoToArtist: () -> Unit,
    onToggleLike: () -> Unit
) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = SurfaceDark,
        contentColor = Color.White
    ) {
        Column(modifier = Modifier.padding(bottom = 24.dp)) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                AsyncImage(
                    model = coverUrl,
                    contentDescription = track.title,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .size(48.dp)
                        .clip(RoundedCornerShape(6.dp))
                        .background(SurfaceHigh)
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(track.title, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 15.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(track.artist, color = White70, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
            HorizontalDivider(color = White8)
            SheetOptionRow(Icons.AutoMirrored.Rounded.PlaylistPlay, "Play next", onPlayNext)
            SheetOptionRow(Icons.AutoMirrored.Rounded.QueueMusic, "Add to queue", onAddToQueue)
            SheetOptionRow(Icons.AutoMirrored.Rounded.PlaylistAdd, "Add to playlist", onAddToPlaylist)
            SheetOptionRow(
                if (isDownloaded) Icons.Rounded.DeleteOutline else Icons.Rounded.DownloadForOffline,
                when {
                    isDownloading -> "Downloading..."
                    isDownloaded -> "Remove offline download"
                    else -> "Download for offline"
                },
                onToggleDownload
            )
            SheetOptionRow(Icons.Rounded.Album, "Go to album", onGoToAlbum)
            SheetOptionRow(Icons.Rounded.Person, "Go to artist", onGoToArtist)
            SheetOptionRow(
                if (track.starred) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                if (track.starred) "Remove from Liked" else "Add to Liked",
                onToggleLike
            )
        }
    }
}

@Composable
private fun SheetOptionRow(icon: ImageVector, label: String, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 20.dp, vertical = 13.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Icon(icon, contentDescription = null, tint = Color.White, modifier = Modifier.size(22.dp))
        Text(label, color = Color.White, fontSize = 15.sp)
    }
}

@Composable
private fun PlaylistPickerDialog(
    playlists: List<Playlist>,
    onDismiss: () -> Unit,
    onSelectPlaylist: (Playlist) -> Unit,
    onCreatePlaylist: (String) -> Unit
) {
    var newName by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = SurfaceDark,
        title = { Text("Add to playlist", color = Color.White) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = newName,
                        onValueChange = { newName = it },
                        placeholder = { Text("New playlist name", fontSize = 13.sp, color = White70) },
                        singleLine = true,
                        modifier = Modifier.weight(1f),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedTextColor = Color.White,
                            unfocusedTextColor = Color.White,
                            focusedBorderColor = Color.White,
                            unfocusedBorderColor = SurfaceHigh
                        )
                    )
                    Button(
                        onClick = { if (newName.isNotBlank()) onCreatePlaylist(newName.trim()) },
                        colors = ButtonDefaults.buttonColors(containerColor = Color.White, contentColor = OledBlack)
                    ) {
                        Text("Create")
                    }
                }
                HorizontalDivider(color = White8)
                LazyColumn(modifier = Modifier.heightIn(max = 220.dp)) {
                    items(playlists, key = { it.id }) { pl ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onSelectPlaylist(pl) }
                                .padding(vertical = 10.dp),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(pl.name, color = Color.White, fontSize = 14.sp)
                            Text("${pl.songCount}", color = White70, fontSize = 12.sp)
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Close", color = Color.White) }
        }
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun EqualizerSheet(
    ui: TrueMusicUiState,
    onDismiss: () -> Unit,
    onToggleEq: (Boolean) -> Unit,
    onBandChange: (Int, Int) -> Unit,
    onPreset: (String) -> Unit,
    onBassChange: (Int) -> Unit
) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = SurfaceDark,
        contentColor = Color.White
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Equalizer & Bass Boost", color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                Switch(checked = ui.eqEnabled, onCheckedChange = onToggleEq)
            }

            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                listOf("Flat", "Bass Boost", "Pop", "Rock", "Vocal", "Jazz").forEach { preset ->
                    YtmMoodChip(preset) { onPreset(preset) }
                }
            }

            ui.eqBands.forEachIndexed { idx, level ->
                val hz = ui.eqFreqsHz.getOrNull(idx) ?: 0
                val label = if (hz >= 1000) "${hz / 1000}kHz" else "${hz}Hz"
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(label, color = White70, fontSize = 11.sp, modifier = Modifier.width(46.dp))
                    Slider(
                        value = level.toFloat(),
                        onValueChange = { onBandChange(idx, it.toInt()) },
                        valueRange = -1500f..1500f,
                        enabled = ui.eqEnabled,
                        colors = SliderDefaults.colors(thumbColor = Color.White, activeTrackColor = Color.White),
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Bass", color = White70, fontSize = 11.sp, modifier = Modifier.width(46.dp))
                Slider(
                    value = ui.eqBass.toFloat(),
                    onValueChange = { onBassChange(it.toInt()) },
                    valueRange = 0f..1000f,
                    enabled = ui.eqEnabled,
                    colors = SliderDefaults.colors(thumbColor = Color.White, activeTrackColor = Color.White),
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}

@Composable
private fun ProActionPill(
    label: String,
    icon: ImageVector,
    active: Boolean = false,
    onClick: () -> Unit
) {
    Surface(
        shape = CircleShape,
        color = if (active) Color.White.copy(alpha = 0.22f) else White8,
        modifier = Modifier
            .height(36.dp)
            .clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Icon(icon, null, tint = Color.White, modifier = Modifier.size(18.dp))
            Text(
                label,
                color = Color.White,
                fontSize = 14.sp,
                fontWeight = if (active) FontWeight.SemiBold else FontWeight.Medium
            )
        }
    }
}

@Composable
private fun ServerUrlEditorRow(currentPrimary: String, onSave: (String, String) -> Unit) {
    var primary by remember(currentPrimary) { mutableStateOf(currentPrimary) }
    var fallback by remember { mutableStateOf("http://192.168.10.101:4535") }
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text("Server URLs", color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.Medium)
        OutlinedTextField(
            value = primary,
            onValueChange = { primary = it },
            label = { Text("Primary (Tailscale)") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
            colors = OutlinedTextFieldDefaults.colors(
                focusedTextColor = Color.White, unfocusedTextColor = Color.White,
                focusedBorderColor = Color.White, unfocusedBorderColor = SurfaceHigh
            )
        )
        OutlinedTextField(
            value = fallback,
            onValueChange = { fallback = it },
            label = { Text("LAN Fallback") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
            colors = OutlinedTextFieldDefaults.colors(
                focusedTextColor = Color.White, unfocusedTextColor = Color.White,
                focusedBorderColor = Color.White, unfocusedBorderColor = SurfaceHigh
            )
        )
        Button(
            onClick = { onSave(primary, fallback) },
            shape = CircleShape,
            colors = ButtonDefaults.buttonColors(containerColor = Color.White, contentColor = OledBlack)
        ) {
            Text("Save Server URLs", fontWeight = FontWeight.SemiBold)
        }
    }
}

@SuppressLint("SetJavaScriptEnabled")
@Composable
private fun YtmLoginWebViewDialog(
    onDismiss: () -> Unit,
    onCaptured: (String, String) -> Unit
) {
    var statusText by remember { mutableStateOf("Sign in to your Google / YouTube Music account below, then tap Save Session.") }
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(OledBlack)
            .windowInsetsPadding(WindowInsets.systemBars)
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(56.dp)
                    .padding(horizontal = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Rounded.Close, contentDescription = "Close", tint = Color.White)
                    }
                    Text("Connect YouTube Music", color = Color.White, fontSize = 17.sp, fontWeight = FontWeight.Bold)
                }
                Button(
                    onClick = {
                        val cm = CookieManager.getInstance()
                        cm.flush()
                        val c1 = cm.getCookie("https://music.youtube.com").orEmpty()
                        val c2 = cm.getCookie("https://www.youtube.com").orEmpty()
                        val cookieMap = linkedMapOf<String, String>()
                        for (raw in listOf(c2, c1)) {
                            raw.split(';').forEach { part ->
                                val idx = part.indexOf('=')
                                if (idx > 0) {
                                    val k = part.substring(0, idx).trim()
                                    val v = part.substring(idx + 1).trim()
                                    if (k.isNotBlank() && v.isNotBlank()) cookieMap[k] = v
                                }
                            }
                        }
                        val combined = cookieMap.entries.joinToString("; ") { "${it.key}=${it.value}" }
                        if (combined.contains("SAPISID=") || combined.contains("__Secure-3PAPISID=")) {
                            onCaptured(combined, "YouTube Music Account")
                        } else {
                            statusText = "Not signed in yet — finish Google login first."
                        }
                    },
                    shape = CircleShape,
                    colors = ButtonDefaults.buttonColors(containerColor = Color.White, contentColor = OledBlack),
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp)
                ) {
                    Text("Save Session", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                }
            }
            Text(statusText, color = White70, fontSize = 12.sp, modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp))
            AndroidView(
                factory = { ctx ->
                    WebView(ctx).apply {
                        CookieManager.getInstance().setAcceptCookie(true)
                        CookieManager.getInstance().setAcceptThirdPartyCookies(this, true)
                        settings.javaScriptEnabled = true
                        settings.domStorageEnabled = true
                        webViewClient = WebViewClient()
                        loadUrl("https://accounts.google.com/ServiceLogin?continue=https://music.youtube.com")
                    }
                },
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
            )
        }
    }
}

private fun formatTime(ms: Long): String {
    val totalSec = (ms / 1000L).coerceAtLeast(0L)
    val min = totalSec / 60L
    val sec = totalSec % 60L
    return "$min:${sec.toString().padStart(2, '0')}"
}
