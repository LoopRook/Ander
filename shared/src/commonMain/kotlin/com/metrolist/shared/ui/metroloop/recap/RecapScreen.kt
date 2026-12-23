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
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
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
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.currentStateAsState
import com.metrolist.shared.db.MusicDatabase
import com.metrolist.shared.generated.resources.Res
import com.metrolist.shared.generated.resources.back
import com.metrolist.shared.generated.resources.metroloop_recap_share_failed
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
import com.metrolist.shared.ui.statistics.StatisticsImageColors
import com.metrolist.shared.ui.statistics.StatisticsImageSection
import com.metrolist.shared.ui.statistics.rememberStatisticsFormatter
import com.metrolist.shared.ui.theme.contrastRatio
import com.metrolist.shared.ui.wrapped.WrappedChapter
import com.metrolist.shared.ui.wrapped.WrappedSoundtrack
import com.metrolist.shared.ui.wrapped.WrappedStatusBarAppearance
import com.metrolist.shared.ui.wrapped.wrappedMotionEnabled
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.stringResource

/** The height every page is drawn for; a shorter screen scrolls, a taller one has room under it. */
private const val PAGE_HEIGHT = 806f

/** The bars and buttons at the top end here; a page that is scrolled fades out under them. */
private const val HEADER_END = 100f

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
    /** True while something covers the page, such as the share window: it waits. */
    covered: Boolean,
    onBack: () -> Unit,
    /** Opens the window that shares the whole year's card; only the last page does. */
    onShare: () -> Unit,
    /** Hands a page's picture to the phone's share sheet. */
    shareImage: suspend (ImageBitmap) -> Boolean,
) {
    val scope = rememberCoroutineScope()
    val music = remember(soundtrack) { RecapMusic(soundtrack) }
    val lead = story.leadSong
    val leadPlaying by remember(controller, lead) {
        controller.presentationState.map { lead != null && it.isPlaying && it.currentSong?.id == lead.id }.distinctUntilChanged()
    }.collectAsState(false)
    val leadCurrent by remember(controller, lead) {
        controller.presentationState.map { lead != null && it.currentSong?.id == lead.id }.distinctUntilChanged()
    }.collectAsState(false)
    val songs = remember(story) { recapPlaylistSongs(story.songs) }
    val name = stringResource(Res.string.metroloop_recap_year, story.year.toString())
    // Kept over a change in the statistics, so a playlist that was saved is not offered again.
    var saved by remember(story.year) { mutableStateOf(RecapSave.READY) }
    // A year that was saved before, however long ago, says so.
    LaunchedEffect(database, story.year) {
        if (isRecapPlaylistSaved(database, story.year) && saved == RecapSave.READY) saved = RecapSave.SAVED
    }
    // Under another app or a system window the pages wait too.
    val lifecycle by LocalLifecycleOwner.current.lifecycle.currentStateAsState()
    val inFront by rememberUpdatedState(lifecycle.isAtLeast(Lifecycle.State.RESUMED))
    var musicStarted by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(music, controller) {
        if (!musicStarted) {
            music.startByItself(controller) { inFront }
            musicStarted = true
        }
    }
    val save: () -> Unit = {
        if (saved == RecapSave.READY || saved == RecapSave.FAILED) {
            saved = RecapSave.SAVING
            scope.launchRecapSave(database, story.year, name, songs) { saved = if (it) RecapSave.SAVED else RecapSave.FAILED }
        }
    }
    RecapPages(
        story = story,
        look = look,
        pager = pager,
        pageCount = pageCount,
        music = music,
        animationsOn = wrappedMotionEnabled(),
        bottomPadding = bottomPadding,
        covered = covered || !lifecycle.isAtLeast(Lifecycle.State.RESUMED),
        leadPlaying = leadPlaying,
        playLead = lead?.let { song -> { if (leadCurrent) controller.togglePlayPause() else controller.play(song) } },
        save = save.takeIf { songs.isNotEmpty() },
        saveState = saved,
        onBack = onBack,
        onShare = onShare,
        shareImage = shareImage,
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
    onShare: () -> Unit,
    shareImage: suspend (ImageBitmap) -> Boolean,
) {
    val slate = look.style == HomeStyle.HOME_B
    val chapters = story.chapters
    val scope = rememberCoroutineScope()
    val slide = if (slate) tween<Float>(420, easing = SlateSlide) else tween(460, easing = MuralSlide)

    fun moveTo(page: Int) {
        scope.launch {
            if (animationsOn) pager.animateScrollToPage(page, animationSpec = slide) else pager.scrollToPage(page)
        }
    }
    WrappedStatusBarAppearance(!look.isDark)
    var held by remember { mutableStateOf(false) }
    val scrolls = remember { WrappedChapter.entries.associateWith { ScrollState(0) } }
    val settled = chapters.getOrNull(pager.settledPage)
    val pageScroll = scrolls.getValue(settled ?: chapters.last())
    val scrolling by remember(pageScroll) { derivedStateOf { pageScroll.isScrollInProgress } }
    val reading by remember(pageScroll) { derivedStateOf { pageScroll.isScrollInProgress || pageScroll.value > 0 } }
    val progress = remember { Animatable(0f) }
    var progressChapter by remember { mutableStateOf<WrappedChapter?>(null) }
    // The page that is being made into a picture; the pages wait for it.
    var sharing by remember { mutableStateOf<WrappedChapter?>(null) }
    var shareFailed by remember { mutableStateOf<WrappedChapter?>(null) }
    val waiting = covered || sharing != null || (held && !scrolling)
    LaunchedEffect(settled, chapters.lastIndex, waiting, reading, pager.isScrollInProgress, animationsOn) {
        if (progressChapter != settled) {
            progressChapter = settled
            progress.snapTo(0f)
        }
        // As in Metrolist's Wrapped: the pages move on by themselves, a finger holds one, and reading further down slows it.
        if (!animationsOn || waiting || pager.isScrollInProgress) return@LaunchedEffect
        progress.animateTo(1f, tween(recapTimeLeft(progress.value, reading), easing = LinearEasing))
        if (pager.settledPage < chapters.lastIndex) moveTo(pager.settledPage + 1)
    }
    val formatter = rememberStatisticsFormatter()
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val sizes = rememberRecapSizes(maxWidth)
        val density = LocalDensity.current
        val viewport = maxHeight
        val statusBar = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
        val shift = statusShiftDp(statusBar.value, sizes.scale).dp
        val foot = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding() + bottomPadding
        val direction = LocalLayoutDirection.current
        val pxPerUnit = density.density * sizes.scale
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
        HorizontalPager(
            state = pager,
            key = { chapters[it].name },
            flingBehavior = PagerDefaults.flingBehavior(pager, snapAnimationSpec = if (animationsOn) slide else snap()),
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
                    share = onShare,
                )
            Box(
                Modifier
                    .fillMaxSize()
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
                    .verticalScroll(scroll),
            ) {
                Box(
                    Modifier
                        .fillMaxWidth()
                        .height(maxOf(viewport, sizes.dp(PAGE_HEIGHT) + shift + foot))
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
            progress = { progress.value },
            look = look,
            slate = slate,
            sizes = sizes,
            music = music.takeIf { onPage != WrappedChapter.COVER },
            animationsOn = animationsOn,
            onBack = onBack,
            share =
                RecapShareButton(waiting = sharing != null, failed = shareFailed == onPage) {
                    shareFailed = null
                    if (onPage == WrappedChapter.SUMMARY) onShare() else sharing = onPage
                },
            modifier = Modifier.padding(top = shift),
        )
    }
}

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
) {
    val rightToLeft = LocalLayoutDirection.current == LayoutDirection.Rtl
    val pill = Color.White.copy(alpha = if (look.isDark) 0.16f else 0.5f)
    Box(modifier.fillMaxWidth().height(sizes.dp(HEADER_END + 10f))) {
        if (count > 0) {
            Box(
                Modifier.at(sizes, 20f, 46f).sized(sizes, 352f, 3f).drawBehind {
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
                RecapHeaderButton(
                    music.label(opening = false),
                    if (music.playing) MetrolistIcons.Filled.Pause else MetrolistIcons.Filled.PlayArrow,
                    look,
                    slate,
                    sizes,
                    enabled = music.ready,
                    waiting = music.loading,
                    animationsOn = animationsOn,
                    modifier = Modifier.weight(1f, fill = false),
                    onClick = music::tap,
                )
            }
            if (share != null) {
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
            .padding(start = sizes.dp(if (slate) 8f else 13f), end = sizes.dp(if (slate) 8f else 16f)),
        horizontalArrangement = Arrangement.spacedBy(sizes.dp(6f)),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, null, Modifier.size(sizes.dp(20f)), tint = tint)
        FactText(text, sizes, 14f, look.ink, weight = FontWeight.Bold)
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
        val sizes = rememberRecapSizes(maxWidth)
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

/** The colors of the picture that is shared. */
internal fun recapShareColors(look: HomeLook): StatisticsImageColors {
    val light = StatisticsImageSection(look.panel, panelInk(look.panel), panelInk(look.panel), panelInk(look.panel))
    val dark = StatisticsImageSection(look.panelDark, Color.White, Color.White, Color.White)
    val hero = if (look.isDark) look.panel else look.panelDark
    return StatisticsImageColors(
        background = look.background,
        glow = if (look.style == HomeStyle.HOME_B) look.wallLight else look.backgroundTop,
        content = look.ink,
        muted = look.inkSoft,
        accent = look.ink,
        heroContainer = hero,
        heroContent = panelInk(hero),
        sections = listOf(light, dark, light),
        artworkPlaceholder = mixSrgb(look.ink, look.background, 0.16f),
    )
}

private fun panelInk(panel: Color): Color = if (contrastRatio(Color.White, panel) >= 4.5) Color.White else Color(0xFF141517)
