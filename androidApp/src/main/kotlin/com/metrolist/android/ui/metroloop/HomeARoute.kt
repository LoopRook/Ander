/*
 * MetroLoop (Metrolist fork), GPL-3.0.
 * T59: Home while style A is on. The same job as HomeBRoute (the splash contract, the picks and podcast refreshes, one
 * scroll per side, the Home tab scrolling to the top, the side fade, clearing the bottom bar), with style A's pages and its
 * Music/Podcasts switch at the top or the bar button, as the "Podcasts sits" setting says.
 */

package com.metrolist.android.ui.metroloop

import android.os.Handler
import android.os.Looper
import android.provider.Settings.Global
import android.widget.Toast
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.rememberScrollState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.currentStateAsState
import com.metrolist.android.LocalAppAccountButton
import com.metrolist.android.LocalMiniPlayerBottomInset
import com.metrolist.android.LocalOpenPlayer
import com.metrolist.android.LocalPlayerExpandedOrExpanding // MetroLoop: T88
import com.metrolist.android.LocalStartupPresentation
import com.metrolist.android.playback.LocalPlayerConnection
import com.metrolist.shared.db.MusicDatabase
import com.metrolist.shared.generated.resources.Res
import com.metrolist.shared.generated.resources.metroloop_picks_mix
import com.metrolist.shared.generated.resources.unable_to_update_podcast
import com.metrolist.shared.model.HomeSection
import com.metrolist.shared.settings.Settings
import com.metrolist.shared.state.DatabasePlayedStore
import com.metrolist.shared.state.PlayedProgressWriter
import com.metrolist.shared.state.PodcastLibrary
import com.metrolist.shared.ui.metroloop.LocalPressMotion
import com.metrolist.shared.ui.metroloop.PressWaits
import com.metrolist.shared.ui.metroloop.explore.ExploreHolder // T109
import com.metrolist.shared.ui.metroloop.home.CoverTintInput // MetroLoop: T83
import com.metrolist.shared.ui.metroloop.home.HomeCoverTint // MetroLoop: T83
import com.metrolist.shared.ui.metroloop.home.HomeCoverTintDriver // MetroLoop: T83
import com.metrolist.shared.ui.metroloop.home.HomeLook
import com.metrolist.shared.ui.metroloop.home.a.HomeAActions
import com.metrolist.shared.ui.metroloop.home.a.HomeAMixLeaderColor // MetroLoop: T83
import com.metrolist.shared.ui.metroloop.home.a.HomeAPage
import com.metrolist.shared.ui.metroloop.home.a.HomeAPodcastActions
import com.metrolist.shared.ui.metroloop.home.a.HomeAPodcastPage
import com.metrolist.shared.ui.metroloop.home.a.HomeATopRowActions
import com.metrolist.shared.ui.metroloop.home.a.homeATopRow
import com.metrolist.shared.ui.metroloop.home.coverPlayState // MetroLoop: T83
import com.metrolist.shared.ui.metroloop.home.muralTintRule // MetroLoop: T84
import com.metrolist.shared.ui.metroloop.home.picks.HomePicksHolder
import com.metrolist.shared.ui.metroloop.home.picks.WebMoveResult
import com.metrolist.shared.ui.metroloop.home.podcasts.PodcastFollower
import com.metrolist.shared.ui.metroloop.home.podcasts.PodcastHomeHolder
import com.metrolist.shared.ui.metroloop.home.side.HomeSide
import com.metrolist.shared.ui.metroloop.home.side.HomeSideHolder
import com.metrolist.shared.ui.metroloop.home.songTintColor // MetroLoop: T83
import com.metrolist.shared.ui.metroloop.home.songTintPending // MetroLoop: T83
import com.metrolist.shared.ui.metroloop.home.sound.WebSessionHolder // MetroLoop: T88
import com.metrolist.shared.ui.navigation.LocalNavigator
import com.metrolist.shared.ui.navigation.Screen
import com.metrolist.shared.youtube.playback.PlaybackNetworkStateStore
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.koinInject

@Composable
fun HomeARoute(
    look: HomeLook,
    scrollToTopEvents: Flow<Long>,
) {
    val database: MusicDatabase = koinInject()
    val context = LocalContext.current
    val prefetchContext = remember(context) { context.applicationContext }
    // MetroLoop: T86 metered data with Data Saver on skips the web prefetch.
    val picks =
        remember(database, prefetchContext) {
            HomePicksHolder.get(database) { prefetchContext.webPrefetchAllowed() }
        }
    val state by picks.state.collectAsState()
    val navigator = LocalNavigator.current
    val playerConnection = LocalPlayerConnection.current
    val openPlayer = LocalOpenPlayer.current
    val accountButton = LocalAppAccountButton.current
    val settings = Settings.shared
    val mixTitle = stringResource(Res.string.metroloop_picks_mix)

    // The splash waits for these while Home is the route. There is no cache to restore, and the page is laid out below.
    val startupPresentation = LocalStartupPresentation.current
    SideEffect { startupPresentation?.homeCacheReady = true }

    // MetroLoop: T90 the page may say "nothing here" only after this first refresh has returned. A connection that comes back
    // is picked up by HomePicks itself (reconnectKick, after 3 s steady), so the line goes away without a tap. The line's
    // online/offline wording is read when a refresh ends, so it does not flip to "Nothing here yet" while that refresh waits.
    var picksSettled by remember(picks) { mutableStateOf(false) }
    var online by remember(picks) { mutableStateOf(true) }
    LaunchedEffect(picks) {
        picks.refresh()
        online = PlaybackNetworkStateStore.current.connected
        picksSettled = true
        // MetroLoop: T113 Search is read ahead once Home itself is done, so it is there when its tab is tapped.
        if (online && prefetchContext.webPrefetchAllowed()) ExploreHolder.readAhead(prefetchContext)
    }
    // MetroLoop: T157 an app left open over midnight makes the new day's picks when it comes back to the front.
    LifecycleResumeEffect(picks) {
        HomePicksHolder.launch { picks.refreshIfNewDay() }
        onPauseOrDispose {}
    }
    // busy covers the whole refresh, including the quiet work after `loading` ends, so the line cannot flash before it is over.
    val busy by picks.busy.collectAsState()
    val loadFailed by picks.loadFailed.collectAsState()
    LaunchedEffect(busy) { if (!busy) online = PlaybackNetworkStateStore.current.connected }

    // MetroLoop: T83 Mural's cover tint: which cover leads (the playing song, or the Your Mix cover in front) and when to take it.
    val tintSong = playerConnection?.currentSong?.collectAsState()?.value
    val tintWants = playerConnection?.wantsPlaybackState?.collectAsState()?.value == true
    val tintPlaying = playerConnection?.isPlaying?.collectAsState()?.value == true
    val lifecycleState by LocalLifecycleOwner.current.lifecycle.currentStateAsState()
    // Only while the app is in front: a stopped app runs no timer, and coming back starts the driver afresh (adopts at once).
    if (lifecycleState.isAtLeast(Lifecycle.State.RESUMED)) {
        HomeCoverTintDriver(
            HomeCoverTint.mural,
            CoverTintInput(
                rule = muralTintRule(settings.metroLoopHomeThemeA, settings.metroLoopHomeTintFollowsA), // MetroLoop: T84
                playState = coverPlayState(tintSong != null, tintWants, tintPlaying),
                songId = tintSong?.id,
                // a colour that still belongs to the previous song's cover counts as missing
                songColor = songTintColor(tintSong?.thumbnail, HomeCoverTint.songCover),
                mixColor = HomeAMixLeaderColor.color,
                songPending = songTintPending(tintSong?.thumbnail, HomeCoverTint.songCover),
                mixTap = HomeAMixLeaderColor.tap,
            ),
        )
    }

    // MetroLoop: T136
    val openRecap = remember(navigator) { { navigator.navigate(Screen.Wrapped) } }
    val recapCard = rememberRecapCard(database, openRecap)
    val scroll = rememberScrollState(HomePicksHolder.scrollValue)
    LaunchedEffect(scroll) {
        snapshotFlow { scroll.value }.collect { HomePicksHolder.scrollValue = it }
    }
    // T58: the podcast side keeps its own scroll while the app is open, as music does. Hiding podcasts shows music at once.
    val sideState = HomeSideHolder.state
    val podcastsHidden = settings.hidePodcasts
    LaunchedEffect(podcastsHidden) { sideState.refresh() }
    val sideChoice by sideState.side.collectAsState()
    val side = if (podcastsHidden) HomeSide.MUSIC else sideChoice
    val placement = settings.metroLoopHomePodcastsA
    // Each page has its own copy of the top row, with its own side selected, so neither flips while the fade runs.
    val musicRow = homeATopRow(HomeSide.MUSIC, placement, podcastsHidden)
    val podcastRow = homeATopRow(HomeSide.PODCASTS, placement, podcastsHidden)
    val topRowActions =
        remember(sideState, navigator) {
            HomeATopRowActions(
                selectSide = { sideState.set(it) },
                openLiked = { navigator.navigate(Screen.AutoPlaylist("liked")) },
                openSaved = { navigator.navigate(Screen.AutoPlaylist("SE")) },
            )
        }
    // T57: the podcast side's state, refreshed each time the side is shown (the service keeps its own once-a-day rule).
    val podcastHome = remember(database) { PodcastHomeHolder.get(database) }
    val podcastState by podcastHome.state.collectAsState()
    val podcastScroll = rememberScrollState(HomeSideHolder.podcastScrollValue)
    LaunchedEffect(podcastScroll) {
        snapshotFlow { podcastScroll.value }.collect { HomeSideHolder.podcastScrollValue = it }
    }
    LaunchedEffect(podcastHome, side) { if (side == HomeSide.PODCASTS) podcastHome.refresh() }
    // T67: the live watcher runs only while the podcast side is on screen and the app is in front.
    val podcastOnScreen = side == HomeSide.PODCASTS && lifecycleState.isAtLeast(Lifecycle.State.RESUMED)
    LaunchedEffect(podcastHome, podcastOnScreen) { podcastHome.setVisible(podcastOnScreen) }
    DisposableEffect(podcastHome) { onDispose { podcastHome.setVisible(false) } }
    var lastScrollToTopEvent by rememberSaveable { mutableLongStateOf(-1L) }
    LaunchedEffect(scrollToTopEvents) {
        scrollToTopEvents.collect { event ->
            if (event != lastScrollToTopEvent) {
                lastScrollToTopEvent = event
                (if (sideState.current() == HomeSide.PODCASTS) podcastScroll else scroll).scrollTo(0)
            }
        }
    }

    // MetroLoop: T88 the web's session reaches the player through this host while Home is shown. A clip ends, and the music
    // comes back, when the player opens, the podcast side shows, or the app is not in front (screen locked, backgrounded).
    val webHost = remember(playerConnection) { playerConnection?.let { PlayerWebSessionHost(it) } }
    DisposableEffect(webHost) {
        webHost?.let { WebSessionHolder.attach(it) }
        onDispose { webHost?.let { WebSessionHolder.detach(it) } }
    }
    val playerOpen = LocalPlayerExpandedOrExpanding.current
    val awayFromWeb = playerOpen || side == HomeSide.PODCASTS || !lifecycleState.isAtLeast(Lifecycle.State.STARTED)
    LaunchedEffect(awayFromWeb) {
        // Back in front: the web tells the session its real view again (the screen's last value may not have changed).
        if (awayFromWeb) WebSessionHolder.session.onLeaveHome() else WebSessionHolder.session.onHomeBack()
    }

    // With the screen off no frame is drawn, so the effect above would not run: the lifecycle itself ends the clip.
    val webCovered = rememberUpdatedState(playerOpen || side == HomeSide.PODCASTS)
    val webLifecycle = LocalLifecycleOwner.current.lifecycle
    DisposableEffect(webLifecycle) {
        val observer =
            LifecycleEventObserver { _, event ->
                when (event) {
                    Lifecycle.Event.ON_STOP -> WebSessionHolder.session.onLeaveHome()
                    Lifecycle.Event.ON_START -> if (!webCovered.value) WebSessionHolder.session.onHomeBack()
                    else -> Unit
                }
            }
        webLifecycle.addObserver(observer)
        onDispose { webLifecycle.removeObserver(observer) }
    }

    val animationsOn =
        remember(context) {
            Global.getFloat(context.contentResolver, Global.ANIMATOR_DURATION_SCALE, 1f) != 0f
        }
    val pressScope = rememberCoroutineScope()
    val actions =
        remember(picks, navigator, playerConnection, openPlayer, mixTitle) {
            HomeAActions(
                playSongs = { songs, start ->
                    playerConnection?.playQueue(songs, start, queueTitle = mixTitle, finite = true)
                    openPlayer()
                },
                playAlbum = { album ->
                    // MetroLoop: T113 the pressed cover moves until the album is there; only then is there something to open.
                    pressScope.launch {
                        PressWaits.hold(album.id) {
                            if (playerConnection?.playAlbum(album.id, album.title)?.await() != false) openPlayer()
                        }
                    }
                },
                openAlbum = { navigator.navigate(Screen.Album(it)) },
                openArtist = { navigator.navigate(Screen.Artist(it)) },
                openLiked = { navigator.navigate(Screen.AutoPlaylist("liked")) },
                seeSongs = { mix ->
                    // Metrolist's own list screen shows a section handed to it as plain songs: no network, a play and
                    // shuffle header, and a tap plays the list. The key is per mix so an older one is never reused.
                    val key = "metroloop_mix_${mix.leaderId}_${mix.songs.size}_${mix.songs.firstOrNull()?.id}"
                    val section = HomeSection(title = mixTitle, items = mix.songs, isListStyle = true)
                    navigator.navigate(Screen.HomeSection(key, section.title, section))
                },
                notToday = { kind -> HomePicksHolder.launch { picks.notToday(kind) } },
                lead = { id -> HomePicksHolder.launch { picks.lead(id) } },
                goTo = { artist, done ->
                    HomePicksHolder.launch {
                        var result = WebMoveResult.FAILED
                        try {
                            result = picks.goTo(artist)
                        } finally {
                            withContext(Dispatchers.Main.immediate) { done(result) }
                        }
                    }
                },
                // MetroLoop: T86 the web prefetches its outer artists once it is a quarter in view.
                prefetchWeb = { picks.prefetchWeb() },
            )
        }
    // MetroLoop: T80 marking an episode played (and Undo) goes through ONE queue that also tells the player's own checkpoint writer.
    val progress =
        remember(database) {
            PlayedProgressWriter(CoroutineScope(SupervisorJob() + Dispatchers.IO), DatabasePlayedStore(database))
        }
    DisposableEffect(progress) { onDispose { progress.close() } }
    // MetroLoop: T77 Follow on the new account page: one save per show at a time, run in the podcast side's own scope so leaving the page cannot cut it, a message when it fails.
    val appContext = context.applicationContext
    val followFailed = stringResource(Res.string.unable_to_update_podcast)
    val follower =
        remember(database, appContext, followFailed) {
            PodcastFollower(
                launch = PodcastHomeHolder::launch,
                save = { show -> withContext(Dispatchers.IO) { PodcastLibrary.setPodcastSaved(database, show, true) } },
                // The save runs off the main thread and may finish with no screen, so the message goes through the main looper.
                onFailure = {
                    Handler(Looper.getMainLooper()).post { Toast.makeText(appContext, followFailed, Toast.LENGTH_SHORT).show() }
                },
            )
        }
    val podcastActions =
        remember(podcastHome, navigator, playerConnection, openPlayer, follower) {
            HomeAPodcastActions(
                // An episode always plays alone: an empty queue, or one that is not finite, makes Metrolist add radio after it. It resumes where it was stopped.
                play = { song ->
                    playerConnection?.playQueue(listOf(song), 0, finite = true)
                    openPlayer()
                },
                openShow = { navigator.navigate(Screen.Podcast(it)) },
                openSaved = { navigator.navigate(Screen.AutoPlaylist("SE")) },
                choose = {},
                fits = { podcastHome.fits(it) },
                // MetroLoop: T77 the new account page's search box and Follow buttons use the app's own search and library.
                openSearch = { navigator.navigateToRoot(Screen.Search) },
                follow = follower::follow,
                isFollowing = follower::isFollowing,
            )
        }
    // T58: the podcast side fades in over music in 300 ms; instant with animations off. Music stays composed underneath.
    val podcastAlpha by animateFloatAsState(
        targetValue = if (side == HomeSide.PODCASTS) 1f else 0f,
        animationSpec = if (animationsOn) tween(SIDE_FADE_MS) else snap(),
        label = "homeSide",
    )
    Box(
        Modifier
            .fillMaxSize()
            .onGloballyPositioned { startupPresentation?.homeLaidOut = true },
    ) {
        // The page under the podcast side leaves the tree (and TalkBack and focus) once the fade has covered it.
        if (podcastAlpha < 1f) {
            CompositionLocalProvider(LocalPressMotion provides animationsOn) {
                HomeAPage(
                    state = state,
                    look = look,
                    actions = actions,
                    topRow = musicRow,
                    topRowActions = topRowActions,
                    scroll = scroll,
                    bottomInset = LocalMiniPlayerBottomInset.current,
                    animationsOn = animationsOn,
                    accountButton = accountButton,
                    settled = picksSettled, // MetroLoop: T90
                    busy = busy,
                    failed = loadFailed,
                    onRetry = { if (!busy) HomePicksHolder.launch { picks.tryAgain() } },
                    onExplore = {
                        // T109
                        ExploreHolder.askFor()
                        navigator.navigateToRoot(Screen.Search)
                    },
                    recap = recapCard, // MetroLoop: T136
                    online = online,
                )
            }
        }
        if (podcastAlpha > 0f) {
            // The overlay swallows taps while it fades; the page draws its own opaque background.
            Box(
                Modifier
                    .fillMaxSize()
                    .graphicsLayer { alpha = podcastAlpha }
                    .pointerInput(Unit) { detectTapGestures { } },
            ) {
                HomeAPodcastPage(
                    state = podcastState,
                    look = look,
                    actions = podcastActions,
                    placement = placement,
                    topRow = podcastRow,
                    topRowActions = topRowActions,
                    scroll = podcastScroll,
                    bottomInset = LocalMiniPlayerBottomInset.current,
                    animationsOn = animationsOn,
                    accountButton = accountButton,
                    showsLook = settings.metroLoopHomeShowsLookA, // MetroLoop: T76
                    showsOrder = settings.metroLoopHomeShowsOrderA, // MetroLoop: T80
                    onShowsOrder = { settings.metroLoopHomeShowsOrderA = it }, // MetroLoop: T80
                    newDays = settings.metroLoopHomeNewDays.days, // MetroLoop: T80
                    playButtons = settings.metroLoopHomePlayButtonsA, // MetroLoop: T80
                    chipTint = settings.metroLoopHomeChipTintA, // MetroLoop: T80
                    progress = progress, // MetroLoop: T80
                )
            }
        }
    }
}

private const val SIDE_FADE_MS = 300
