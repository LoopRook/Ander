/*
 * MetroLoop (Metrolist fork), GPL-3.0.
 * T136: "Your year so far" on Mural and Slate. The statistics, the pages' order and the soundtrack are Metrolist's Wrapped
 * (WrappedScreen.kt); this draws them. The colors come from the Home look, because Ander's flat app theme gives Wrapped's
 * own poster colors nothing to work with.
 */

package com.metrolist.shared.ui.metroloop.recap

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.ScrollScope
import androidx.compose.foundation.gestures.TargetedFlingBehavior
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerDefaults
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalTextStyle
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableIntState
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.currentStateAsState
import com.metrolist.shared.db.MusicDatabase
import com.metrolist.shared.generated.resources.Res
import com.metrolist.shared.generated.resources.back
import com.metrolist.shared.generated.resources.metroloop_recap_next_page
import com.metrolist.shared.generated.resources.metroloop_recap_page
import com.metrolist.shared.generated.resources.metroloop_recap_previous_page
import com.metrolist.shared.generated.resources.metroloop_recap_share_failed
import com.metrolist.shared.generated.resources.metroloop_recap_watch_again
import com.metrolist.shared.generated.resources.metroloop_recap_year
import com.metrolist.shared.generated.resources.share
import com.metrolist.shared.settings.HomeStyle
import com.metrolist.shared.ui.icons.MetrolistIcons
import com.metrolist.shared.ui.metroloop.home.COVER_SHARE_TOP_A_DARK
import com.metrolist.shared.ui.metroloop.home.HomeLook
import com.metrolist.shared.ui.metroloop.home.b.homeBBackground
import com.metrolist.shared.ui.metroloop.home.b.rememberCoverColour
import com.metrolist.shared.ui.metroloop.home.b.rememberHomeBRoom
import com.metrolist.shared.ui.metroloop.home.b.statusShiftDp
import com.metrolist.shared.ui.metroloop.home.darkTopA
import com.metrolist.shared.ui.metroloop.home.fadeUnderClock
import com.metrolist.shared.ui.metroloop.home.mixSrgb
import com.metrolist.shared.ui.metroloop.home.walkTowards
import com.metrolist.shared.ui.metroloop.movesWhileWaiting
import com.metrolist.shared.ui.playback.PlaybackController
import com.metrolist.shared.ui.statistics.rememberStatisticsFormatter
import com.metrolist.shared.ui.theme.contrastRatio
import com.metrolist.shared.ui.wrapped.WrappedSoundtrack
import com.metrolist.shared.ui.wrapped.WrappedStatusBarAppearance
import com.metrolist.shared.ui.wrapped.wrappedMotionEnabled
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.stringResource
import kotlin.math.abs
import kotlin.math.roundToInt

/** The height every page is drawn for; a shorter screen scrolls, a taller one has room under it. */
internal const val PAGE_HEIGHT = 806f

/** The bars and buttons at the top end here; a page that is scrolled fades out under them. */
internal const val HEADER_END = 100f

/** Mural's tint: how much of the cover it takes in light, and how far down it reaches. */
private const val COVER_SHARE_LIGHT = 0.62f
private const val TINT_FADE = 620f
private val MuralSlide = CubicBezierEasing(0.2f, 0.9f, 0.3f, 1f)
private val SlateSlide = CubicBezierEasing(0.22f, 0.8f, 0.26f, 1f)

@Composable
internal fun AnderRecap(
    story: RecapStory,
    look: HomeLook,
    pager: PagerState,
    /** What [pager] counts its pages with; only [RecapPages] sets it. */
    pageCount: MutableIntState,
    soundtrack: WrappedSoundtrack,
    controller: PlaybackController,
    database: MusicDatabase,
    bottomPadding: Dp,
    onBack: () -> Unit,
    /** Hands a page's picture to the phone's share sheet. */
    shareImage: suspend (ImageBitmap) -> Boolean,
    songMenu: RecapSongMenu,
    sound: RecapSound,
    onTurn: (Int) -> Unit,
    /** Whether the screen stays on. */
    keepAwake: (Boolean) -> Unit,
    openPlaylist: (id: String) -> Unit,
) {
    val scope = rememberCoroutineScope()
    val music = remember(soundtrack, controller) { RecapMusic(soundtrack, controller, kept = sound) }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { music.back() }
    val lead = story.leadSong
    val ownLeadPlaying by remember(controller, lead) {
        controller.presentationState.map { lead != null && it.isPlaying && it.currentSong?.id == lead.id }.distinctUntilChanged()
    }.collectAsState(false)
    val leadCurrent by remember(controller, lead) {
        controller.presentationState.map { lead != null && it.currentSong?.id == lead.id }.distinctUntilChanged()
    }.collectAsState(false)
    val songs = remember(story) { recapPlaylistSongs(story.songs, played = recapChapterSongs(story).map { it.id }) }
    val name = story.yearText()
    val soFarName = stringResource(Res.string.metroloop_recap_year, story.year.toString())
    // Kept over a change in the statistics, so a playlist that was saved is not offered again.
    var saved by remember(story.year) { mutableStateOf(RecapSave.READY) }
    var behind by remember(story.year) { mutableStateOf(false) }
    // A year that was saved before, however long ago, is opened, or brought up to date.
    LaunchedEffect(database, story.year) {
        val state = recapSaveState(database, story.year, story.wholeYear, name, soFarName, songs)
        if (saved != RecapSave.READY) return@LaunchedEffect
        behind = state == RecapSave.UPDATE
        saved = state
    }
    // Under another app or a system window the pages wait too.
    val lifecycle by LocalLifecycleOwner.current.lifecycle.currentStateAsState()
    val inFront by rememberUpdatedState(lifecycle.isAtLeast(Lifecycle.State.RESUMED))
    var musicStarted by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(music, controller) {
        if (!musicStarted) {
            music.startByItself { inFront }
            musicStarted = true
        }
    }
    // T148: back from an artist, an album or the playlist, the music goes on.
    LaunchedEffect(music, inFront) { if (inFront) music.comeBack { inFront } }
    val save: () -> Unit = {
        when (saved) {
            RecapSave.READY, RecapSave.UPDATE, RecapSave.FAILED -> {
                val update = behind
                saved = if (update) RecapSave.UPDATING else RecapSave.SAVING
                scope.launchRecapSave({
                    if (update) {
                        updateRecapPlaylist(database, story.year, name, soFarName, songs)
                    } else {
                        saveRecapPlaylist(database, story.year, name, songs)
                    }
                }) { saved = if (it) RecapSave.SAVED else RecapSave.FAILED }
            }

            RecapSave.SAVED -> {
                scope.launch {
                    if (isRecapPlaylistSaved(database, story.year)) {
                        music.leaveFor()
                        openPlaylist(recapPlaylistId(story.year))
                    } else {
                        // It was deleted meanwhile, so it can be saved again.
                        behind = false
                        saved = RecapSave.READY
                    }
                }
            }

            RecapSave.SAVING, RecapSave.UPDATING -> {
                Unit
            }
        }
    }
    val animationsOn = wrappedMotionEnabled()
    val screenReader = isScreenReaderOn()
    var ended by remember { mutableStateOf(false) }
    val awake = recapStaysAwake(inFront, music.menuOpen, animationsOn && !screenReader, music.playing, ended)
    val tellAwake by rememberUpdatedState(keepAwake)
    DisposableEffect(awake) {
        tellAwake(awake)
        onDispose { tellAwake(false) }
    }
    RecapPages(
        story = story,
        look = look,
        pager = pager,
        pageCount = pageCount,
        music = music,
        animationsOn = animationsOn,
        bottomPadding = bottomPadding,
        covered = !lifecycle.isAtLeast(Lifecycle.State.RESUMED) || music.storyWaits,
        leadPlaying = ownLeadPlaying || (lead != null && music.plays(lead)),
        // T148: while the story plays this song, its button is the story's own.
        playLead =
            lead?.let { song ->
                {
                    if (!music.tapLead(song)) {
                        if (leadCurrent) {
                            controller.togglePlayPause()
                        } else {
                            controller.play(song)
                        }
                    }
                }
            },
        save = save.takeIf { songs.isNotEmpty() },
        saveState = saved,
        onBack = onBack,
        shareImage = { image -> music.whileSharing { shareImage(image) } },
        nowPlaying =
            music.song?.let { song ->
                RecapNowPlaying(song, paused = music.showsPaused) {
                    if (!music.menuOpen) {
                        music.openMenu()
                        songMenu(song, music)
                    }
                }
            },
        watchAgain = { scope.launch { music.startOver { inFront } } },
        onTurn = { page, early ->
            music.turns(early)
            onTurn(page)
        },
        screenReader = screenReader,
        onEnded = { ended = it },
    )
}

/** The pages themselves, with nothing of the app behind them. [music] is null only where there is no player (pictures). */
@Composable
internal fun RecapPages(
    story: RecapStory,
    look: HomeLook,
    pager: PagerState,
    pageCount: MutableIntState,
    music: RecapMusic?,
    animationsOn: Boolean,
    bottomPadding: Dp,
    covered: Boolean,
    leadPlaying: Boolean,
    playLead: (() -> Unit)?,
    save: (() -> Unit)?,
    saveState: RecapSave,
    onBack: () -> Unit,
    shareImage: suspend (ImageBitmap) -> Boolean,
    /** T143: null while there is no music. */
    nowPlaying: RecapNowPlaying? = null,
    /** T148: starts the story over; on the last page it stands where Share is on the others. */
    watchAgain: (() -> Unit)? = null,
    /** T148: hears of the page the story is on its way to, as soon as that is decided; early, before one that turns by itself. */
    onTurn: (page: Int, early: Boolean) -> Unit = { _, _ -> },
    /** T148: with a screen reader on, only the user turns the pages. */
    screenReader: Boolean = false,
    /** T148: whether the last page has had its time. */
    onEnded: (Boolean) -> Unit = {},
) {
    val slate = look.style == HomeStyle.HOME_B
    val chapters = story.chapters
    val scope = rememberCoroutineScope()
    val slide = if (slate) tween<Float>(420, easing = SlateSlide) else tween(460, easing = MuralSlide)

    val decided by rememberUpdatedState(onTurn)
    // Without a tap or a swipe too, such as when a page comes or goes.
    LaunchedEffect(pager) { snapshotFlow { pager.settledPage }.collect { decided(it, false) } }

    // The page whose next song was already told of, before it turned by itself.
    var earlyFrom by remember { mutableStateOf<Int?>(null) }

    fun moveTo(page: Int) {
        decided(page, false)
        scope.launch {
            if (animationsOn) pager.animateScrollToPage(page, animationSpec = slide) else pager.scrollToPage(page)
        }
    }
    WrappedStatusBarAppearance(!look.isDark)
    var held by remember { mutableStateOf(false) }
    val scrolls = remember { RecapChapter.entries.associateWith { ScrollState(0) } }
    val settled = chapters.getOrNull(pager.settledPage)
    val pageScroll = scrolls.getValue(settled ?: chapters.last())
    val scrolling by remember(pageScroll) { derivedStateOf { pageScroll.isScrollInProgress } }
    val reading by remember(pageScroll) { derivedStateOf { pageScroll.isScrollInProgress || pageScroll.value > 0 } }
    val progress = remember { Animatable(0f) }
    var progressChapter by remember { mutableStateOf<RecapChapter?>(null) }
    // The page that is being made into a picture; the pages wait for it.
    var sharing by remember { mutableStateOf<RecapChapter?>(null) }
    var shareFailed by remember { mutableStateOf<RecapChapter?>(null) }

    fun shareAsPicture(chapter: RecapChapter) {
        if (sharing != null) return
        shareFailed = null
        sharing = chapter
    }
    LaunchedEffect(shareFailed) {
        if (shareFailed != null) delay(SHARE_FAILED_MS)
        shareFailed = null
    }
    val turnsPages = animationsOn && !screenReader
    val waiting = covered || sharing != null || (held && !scrolling)
    LaunchedEffect(settled, chapters.lastIndex, waiting, reading, pager.isScrollInProgress, turnsPages) {
        if (progressChapter != settled) {
            progress.snapTo(0f)
            progressChapter = settled
            onEnded(false)
            earlyFrom = null
        }
        // The page will not turn by itself after all, so it keeps its song.
        if (!turnsPages && earlyFrom != null) {
            earlyFrom = null
            decided(pager.settledPage, false)
        }
        // As in Metrolist's Wrapped: the pages move on by themselves, a finger holds one, and reading further down slows it.
        if (!turnsPages || waiting || pager.isScrollInProgress || settled == null) return@LaunchedEffect
        val pageMs = recapPageMs(settled)
        val slowly = reading
        progress.animateTo(1f, tween(recapTimeLeft(progress.value, slowly, pageMs), easing = LinearEasing)) {
            // A song that has begun to come in is not taken back when the page is held now: the page follows it.
            if (earlyFrom == null && pager.settledPage < chapters.lastIndex && recapSongIsDue(value, slowly, pageMs)) {
                earlyFrom = pager.settledPage
                decided(pager.settledPage + 1, true)
            }
        }
        if (pager.settledPage < chapters.lastIndex) moveTo(pager.settledPage + 1) else onEnded(true)
    }
    val formatter = rememberStatisticsFormatter()
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val sizes = rememberRecapSizes(maxWidth, look.style)
        val density = LocalDensity.current
        val viewport = maxHeight
        val statusBar = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
        val shift = statusShiftDp(statusBar.value, sizes.scale).dp
        val foot = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding() + bottomPadding
        val direction = LocalLayoutDirection.current
        val pxPerUnit = density.density * sizes.scale
        // T143: how far the line has come in, 0 to 1, and with it how much the pages give way.
        val lineIn =
            animateFloatAsState(if (nowPlaying != null) 1f else 0f, if (animationsOn) tween(LINE_IN_MS) else snap(), label = "now playing")
        val position = { pager.currentPage + pager.currentPageOffsetFraction }
        Box(
            Modifier.fillMaxSize().then(
                if (slate) {
                    Modifier.homeBBackground(rememberHomeBRoom(look, animationsOn), pxPerUnit)
                } else {
                    Modifier.muralTint(look, chapters.map { muralTop(story.cover(it), look) }, position, pxPerUnit)
                },
            ),
        )
        // Under the pages and invisible.
        sharing?.let { chapter ->
            RecapShareCapture(chapter, story, look) { image ->
                try {
                    if (image == null || !shareImage(image)) shareFailed = chapter
                } catch (error: CancellationException) {
                    throw error
                } catch (_: Exception) {
                    shareFailed = chapter
                } finally {
                    sharing = null
                }
            }
        }
        // Set here, beside the pages' keys and content, and not where the pager is made. What is inside BoxWithConstraints is
        // composed later than what is around it, so a count from outside is ahead of the pages when a chapter comes late (the
        // listening age is looked up while the pages show), and the pager then asks for a page that is not there yet.
        pageCount.intValue = chapters.size
        val fling = PagerDefaults.flingBehavior(pager, snapAnimationSpec = if (animationsOn) slide else snap())
        HorizontalPager(
            state = pager,
            // The next page is drawn before it slides in.
            beyondViewportPageCount = 1,
            key = { chapters[it].name },
            flingBehavior =
                remember(fling, pager) {
                    TellingFling(fling, pager) {
                        // A swipe that is given up just before the page turns by itself leaves the next song coming in.
                        if (it == earlyFrom) decided(it + 1, true) else decided(it, false)
                    }
                },
            modifier = Modifier.fillMaxSize(),
            verticalAlignment = Alignment.Top,
        ) { index ->
            val chapter = chapters[index]
            val scroll = scrolls.getValue(chapter)
            val enter = remember { Animatable(if (animationsOn) 0f else 1f) }
            val shown = pager.currentPage == index
            LaunchedEffect(shown) { if (shown) enter.animateTo(1f, tween(RECAP_ENTER_MS, easing = LinearEasing)) }
            val page =
                RecapPageContext(
                    story = story,
                    look = look,
                    sizes = sizes,
                    formatter = formatter,
                    music = music,
                    animationsOn = animationsOn,
                    entering = { enter.value },
                    leadPlaying = leadPlaying,
                    playLead = playLead,
                    save = save,
                    saveState = saveState,
                    share = { shareAsPicture(chapter) },
                )
            Box(
                Modifier
                    .fillMaxSize()
                    // Parts of a page run on past its sides; the page beside it stays clear of them.
                    .clipToBounds()
                    .pointerInput(chapters.size, direction, scroll, pager, animationsOn) {
                        awaitEachGesture {
                            val down = awaitFirstDown(requireUnconsumed = false)
                            held = true
                            try {
                                val movingAtDown = scroll.isScrollInProgress || pager.isScrollInProgress
                                val takenAtDown = down.isConsumed
                                val up = waitForUpOrCancellation() ?: return@awaitEachGesture
                                val tap =
                                    !takenAtDown && !movingAtDown && !scroll.isScrollInProgress && !pager.isScrollInProgress &&
                                        up.id == down.id &&
                                        up.uptimeMillis - down.uptimeMillis < viewConfiguration.longPressTimeoutMillis &&
                                        (up.position - down.position).getDistance() <= viewConfiguration.touchSlop
                                if (!tap) return@awaitEachGesture
                                val target =
                                    recapTapTarget(
                                        down.position.x,
                                        size.width,
                                        direction == LayoutDirection.Rtl,
                                        pager.currentPage,
                                        chapters.lastIndex,
                                    ) ?: return@awaitEachGesture
                                up.consume()
                                moveTo(target)
                            } finally {
                                held = false
                            }
                        }
                    }.fadeUnderClock(shift + sizes.dp(HEADER_END)) { scroll.value }
                    .fadeAboveLine(sizes, foot) { over ->
                        lineIn.value * ((scroll.maxValue - scroll.value) / over).coerceIn(0f, 1f)
                    }.verticalScroll(scroll),
            ) {
                Box(
                    Modifier
                        .fillMaxWidth()
                        .aboveLine(sizes, viewport, shift, foot, recapPageEnd(chapter, sizes)) { lineIn.value }
                        .padding(top = shift),
                ) {
                    if (slate) SlateRecapPage(chapter, page) else MuralRecapPage(chapter, page)
                }
            }
        }
        val onPage = chapters[pager.currentPage.coerceIn(chapters.indices)]
        RecapHeader(
            count = chapters.size,
            current = pager.currentPage,
            progress = {
                when {
                    // Without a timer the bar of the page that shows is full.
                    !turnsPages -> 1f

                    // The bars change halfway through the slide, and the time is still the page's before until the slide ends.
                    progressChapter != chapters.getOrNull(pager.currentPage) -> 0f

                    else -> progress.value
                }
            },
            look = look,
            slate = slate,
            sizes = sizes,
            music = music.takeIf { onPage != RecapChapter.COVER },
            animationsOn = animationsOn,
            onBack = onBack,
            share =
                RecapShareButton(waiting = sharing != null, failed = shareFailed == onPage) {
                    shareAsPicture(onPage)
                },
            watchAgain =
                watchAgain?.takeIf { onPage == chapters.last() }?.let { again ->
                    {
                        if (sharing == null) {
                            moveTo(0)
                            // A page that was read further down starts at its top again.
                            scope.launch { scrolls.values.forEach { it.scrollTo(0) } }
                            again()
                        }
                    }
                },
            turnTo = ::moveTo,
            modifier = Modifier.padding(top = shift),
        )
        RecapNowPlayingLine(
            nowPlaying,
            look,
            slate,
            sizes,
            animationsOn,
            foot,
            Modifier.align(Alignment.BottomCenter),
        )
    }
}

/** How long Share says that it did not work. */
private const val SHARE_FAILED_MS = 4_000L

/**
 * T148: tells which page a swipe goes to when the finger lets go, and not when the page has stopped. The remaining way is told a
 * few times on the way; only a way that ends on a page is a decision.
 */
private class TellingFling(
    private val fling: TargetedFlingBehavior,
    private val pager: PagerState,
    private val decided: (Int) -> Unit,
) : TargetedFlingBehavior {
    override suspend fun ScrollScope.performFling(
        initialVelocity: Float,
        onRemainingDistanceUpdated: (Float) -> Unit,
    ): Float =
        with(fling) {
            performFling(initialVelocity) { left ->
                onRemainingDistanceUpdated(left)
                val page = pager.layoutInfo.run { pageSize + pageSpacing }
                if (page > 0) {
                    val end = pager.currentPage + pager.currentPageOffsetFraction + left / page
                    if (abs(end - end.roundToInt()) < ON_A_PAGE) decided(end.roundToInt().coerceIn(0, pager.pageCount - 1))
                }
            }
        }
}

private const val ON_A_PAGE = 0.01f

/** What the header's Share button shows and does. */
internal class RecapShareButton(
    /** True while the picture is made. */
    val waiting: Boolean,
    val failed: Boolean,
    val onClick: () -> Unit,
)

/** The color a Mural page starts with at the top: the page's cover in it, light or dark enough for the title to read. */
@Composable
internal fun muralTop(
    cover: String?,
    look: HomeLook,
): Color {
    if (look.isCustom) return look.background
    val color = rememberCoverColour(cover, look.backgroundTop)
    return if (look.isDark) {
        darkTopA(color, COVER_SHARE_TOP_A_DARK)
    } else {
        walkTowards(mixSrgb(color, look.background, COVER_SHARE_LIGHT), Color.White) { contrastRatio(look.ink, it) >= TITLE_CONTRAST }
    }
}

/** The small texts in the header stand on this color too, so it keeps more than the least contrast for text. */
private const val TITLE_CONTRAST = 6.0

internal fun Modifier.muralTint(
    look: HomeLook,
    tops: List<Color>,
    position: () -> Float,
    scale: Float,
): Modifier =
    drawBehind {
        val at = position().coerceIn(0f, tops.lastIndex.toFloat())
        val first = at.toInt()
        val top = lerp(tops[first], tops[(first + 1).coerceAtMost(tops.lastIndex)], at - first)
        val fade = TINT_FADE * scale
        drawRect(look.background)
        drawRect(Brush.verticalGradient(listOf(top, look.background), startY = 0f, endY = fade), size = Size(size.width, fade))
    }

/** One bar per page, the way back, the soundtrack's button and Share. */
@Composable
internal fun RecapHeader(
    count: Int,
    current: Int,
    progress: () -> Float,
    look: HomeLook,
    slate: Boolean,
    sizes: RecapSizes,
    music: RecapMusic?,
    animationsOn: Boolean,
    onBack: () -> Unit,
    share: RecapShareButton?,
    modifier: Modifier = Modifier,
    /** T148: takes the place of [share], which the last page has a button of its own for. */
    watchAgain: (() -> Unit)? = null,
    /** T148: turns to a page, for a screen reader. */
    turnTo: (Int) -> Unit = {},
) {
    val rightToLeft = LocalLayoutDirection.current == LayoutDirection.Rtl
    val pill = Color.White.copy(alpha = if (look.isDark) 0.16f else 0.5f)
    Box(modifier.fillMaxWidth().height(sizes.dp(HEADER_END + 10f))) {
        if (count > 0) {
            val formatter = rememberStatisticsFormatter()
            val place =
                stringResource(
                    Res.string.metroloop_recap_page,
                    formatter.number((current + 1).toLong()),
                    formatter.number(count.toLong()),
                )
            val next = stringResource(Res.string.metroloop_recap_next_page)
            val previous = stringResource(Res.string.metroloop_recap_previous_page)
            Box(
                // Taller than the bars, so that a finger that explores the screen finds them; they are not there to be tapped.
                Modifier
                    .at(sizes, 20f, 46f - BARS_AROUND)
                    .sized(sizes, 352f, 3f + 2 * BARS_AROUND)
                    .semantics {
                        contentDescription = place
                        customActions =
                            listOfNotNull(
                                CustomAccessibilityAction(next) { turnTo(current + 1).let { true } }.takeIf { current < count - 1 },
                                CustomAccessibilityAction(previous) { turnTo(current - 1).let { true } }.takeIf { current > 0 },
                            )
                    }.padding(vertical = sizes.dp(BARS_AROUND))
                    .drawBehind {
                        val gap = sizes.dp(4f).toPx()
                        val width = (size.width - gap * (count - 1)) / count
                        val corner = if (slate) CornerRadius.Zero else CornerRadius(size.height / 2f)
                        repeat(count) { index ->
                            val x = (if (rightToLeft) count - 1 - index else index) * (width + gap)
                            drawRoundRect(look.ink.copy(alpha = 0.22f), Offset(x, 0f), Size(width, size.height), corner)
                            val done =
                                if (index < current) {
                                    1f
                                } else if (index == current) {
                                    progress()
                                } else {
                                    0f
                                }
                            if (done > 0f) {
                                val filled = width * done
                                drawRoundRect(
                                    look.ink,
                                    Offset(if (rightToLeft) x + width - filled else x, 0f),
                                    Size(filled, size.height),
                                    corner,
                                )
                            }
                        }
                    },
            )
        }
        val back = stringResource(Res.string.back)
        Box(
            Modifier
                .at(sizes, if (slate) 8f else 16f, if (slate) 58f else 60f)
                .sized(sizes, if (slate) 48f else 44f)
                .recapButton(back, true, if (slate) RoundedCornerShape(2.dp) else CircleShape, onBack)
                .then(if (slate) Modifier else Modifier.background(pill)),
            contentAlignment = Alignment.Center,
        ) {
            Icon(MetrolistIcons.AutoMirrored.Filled.KeyboardArrowLeft, back, Modifier.size(sizes.dp(30f)), tint = look.ink)
        }
        // Share keeps its place at the end; the music's button gives way when large text leaves no room for both.
        Row(
            Modifier
                .align(Alignment.TopEnd)
                .padding(
                    start = sizes.dp(HEADER_BUTTONS_FROM),
                    top = sizes.dp(if (slate) 58f else 60f),
                    end = sizes.dp(if (slate) 12f else 20f),
                ),
            horizontalArrangement = Arrangement.spacedBy(sizes.dp(if (slate) 4f else 8f)),
        ) {
            if (music != null) {
                val label = music.label(opening = false)
                val short = music.shortLabel()
                BoxWithConstraints(Modifier.weight(1f, fill = false)) {
                    RecapHeaderButton(
                        // T148: a word that is whole says more than two that are cut.
                        if (fitsHeaderButton(label, maxWidth, slate, sizes)) label else short,
                        if (music.playing) MetrolistIcons.Filled.Pause else MetrolistIcons.Filled.PlayArrow,
                        look,
                        slate,
                        sizes,
                        enabled = music.ready,
                        waiting = music.loading,
                        animationsOn = animationsOn,
                        onClick = music::tap,
                    )
                }
            }
            if (watchAgain != null) {
                RecapHeaderButton(
                    stringResource(Res.string.metroloop_recap_watch_again),
                    MetrolistIcons.Outlined.Replay,
                    look,
                    slate,
                    sizes,
                    enabled = true,
                    waiting = false,
                    animationsOn = animationsOn,
                    tint = look.ink,
                    onClick = watchAgain,
                )
            } else if (share != null) {
                RecapHeaderButton(
                    stringResource(if (share.failed) Res.string.metroloop_recap_share_failed else Res.string.share),
                    RecapShareIcon,
                    look,
                    slate,
                    sizes,
                    enabled = !share.waiting,
                    waiting = share.waiting,
                    animationsOn = animationsOn,
                    tint = look.ink,
                    onClick = share.onClick,
                )
            }
        }
    }
}

/** Where the way back ends. */
private const val HEADER_BUTTONS_FROM = 68f

/** How much further than the bars themselves their place reaches for a screen reader. */
private const val BARS_AROUND = 8f

private const val BUTTON_TEXT = 14f
private const val BUTTON_ICON = 20f
private const val BUTTON_GAP = 6f

private fun buttonStart(slate: Boolean) = if (slate) 8f else 13f

private fun buttonEnd(slate: Boolean) = if (slate) 8f else 16f

@Composable
private fun fitsHeaderButton(
    text: String,
    width: Dp,
    slate: Boolean,
    sizes: RecapSizes,
): Boolean {
    val measurer = rememberTextMeasurer()
    val room = with(LocalDensity.current) { (width - sizes.dp(buttonStart(slate) + BUTTON_ICON + BUTTON_GAP + buttonEnd(slate))).toPx() }
    val style =
        LocalTextStyle.current.merge(
            fontFamily = sizes.family,
            fontWeight = FontWeight.Bold,
            fontSize = sizes.fact(BUTTON_TEXT),
            letterSpacing = BOLD_SPACING.em,
        )
    return measurer.measure(text, style, softWrap = false, maxLines = 1).size.width <= room
}

@Composable
private fun RecapHeaderButton(
    text: String,
    icon: ImageVector,
    look: HomeLook,
    slate: Boolean,
    sizes: RecapSizes,
    enabled: Boolean,
    waiting: Boolean,
    animationsOn: Boolean,
    modifier: Modifier = Modifier,
    tint: Color = if (slate) look.accent else look.ink,
    onClick: () -> Unit,
) {
    Row(
        modifier
            .movesWhileWaiting(waiting, slate, animationsOn)
            .height(sizes.dp(if (slate) 48f else 44f))
            .recapButton(null, enabled, RoundedCornerShape(if (slate) 2.dp else 24.dp), onClick)
            .then(if (slate) Modifier else Modifier.background(Color.White.copy(alpha = if (look.isDark) 0.16f else 0.5f)))
            .padding(start = sizes.dp(buttonStart(slate)), end = sizes.dp(buttonEnd(slate))),
        horizontalArrangement = Arrangement.spacedBy(sizes.dp(BUTTON_GAP)),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, null, Modifier.size(sizes.dp(BUTTON_ICON)), tint = tint)
        FactText(text, sizes, BUTTON_TEXT, look.ink, weight = FontWeight.Bold)
    }
}

/** What stands in for the pages while they load, or when there is nothing to tell: the way back and one line. */
@Composable
internal fun RecapNotice(
    look: HomeLook,
    /** Null while the statistics are being read. */
    message: String?,
    onBack: () -> Unit,
    loading: @Composable () -> Unit,
) {
    val slate = look.style == HomeStyle.HOME_B
    WrappedStatusBarAppearance(!look.isDark)
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val sizes = rememberRecapSizes(maxWidth, look.style)
        val density = LocalDensity.current
        val shift =
            statusShiftDp(
                WindowInsets.statusBars
                    .asPaddingValues()
                    .calculateTopPadding()
                    .value,
                sizes.scale,
            ).dp
        Box(
            Modifier.fillMaxSize().then(
                if (slate) {
                    Modifier.homeBBackground(rememberHomeBRoom(look, false), density.density * sizes.scale)
                } else {
                    Modifier.muralTint(look, listOf(look.backgroundTop), { 0f }, density.density * sizes.scale)
                },
            ),
        )
        if (message == null) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { loading() }
        } else {
            FactText(
                message,
                sizes,
                20f,
                look.ink,
                Modifier.padding(top = shift).at(sizes, 20f, 124f).width(sizes.dp(340f)),
                FontWeight.Bold,
                lines = 12,
            )
        }
        RecapHeader(0, 0, { 0f }, look, slate, sizes, null, false, onBack, null, Modifier.padding(top = shift))
    }
}
