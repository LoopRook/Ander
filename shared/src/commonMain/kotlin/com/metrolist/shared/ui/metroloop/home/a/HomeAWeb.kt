/*
 * MetroLoop (Metrolist fork), GPL-3.0.
 * T71: style A's web, "Go somewhere new", drawn as round 17's Petals (research/ui-mockups/round17-web, Mural option 1).
 * The artist currently playing is a big shaped cover in the middle; up to five shaped covers of different sizes overlap
 * it, each with its name on a chip; the artist's name is set in giant type above them. Heard artists stay faded and the
 * two nudges are unchanged.
 * T88: the web has sound. The decisions live in the shared WebSession (home/sound); this file draws its state and sends
 * taps: an outer cover moves the web and plays that artist's clip when its sample is known, the middle stops or replays
 * the clip (or pauses the Full song), a line draws itself round the middle cover, and under the stage sit the song card and
 * the trail (HomeAWebCard.kt).
 */

package com.metrolist.shared.ui.metroloop.home.a

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.isTraversalGroup
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.traversalIndex
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import com.metrolist.shared.generated.resources.Res
import com.metrolist.shared.generated.resources.metroloop_homea_web_cover
import com.metrolist.shared.generated.resources.metroloop_homea_web_middle_hear
import com.metrolist.shared.generated.resources.metroloop_homea_web_middle_loading
import com.metrolist.shared.generated.resources.metroloop_homea_web_middle_pause
import com.metrolist.shared.generated.resources.metroloop_homea_web_middle_plain
import com.metrolist.shared.generated.resources.metroloop_homea_web_middle_resume
import com.metrolist.shared.generated.resources.metroloop_homea_web_middle_stop
import com.metrolist.shared.generated.resources.metroloop_homeb_web_heading
import com.metrolist.shared.model.ArtistItem
import com.metrolist.shared.settings.HomeStyle
import com.metrolist.shared.state.SongLikeState
import com.metrolist.shared.ui.metroloop.home.HomeLook
import com.metrolist.shared.ui.metroloop.home.WEB_PREFETCH_VIEWPORT_FRACTION
import com.metrolist.shared.ui.metroloop.home.b.HomeBCoverImage
import com.metrolist.shared.ui.metroloop.home.b.HomeBMissingCover
import com.metrolist.shared.ui.metroloop.home.homeFontFamily
import com.metrolist.shared.ui.metroloop.home.homeTitleFamily
import com.metrolist.shared.ui.metroloop.home.homeTitleSpacing
import com.metrolist.shared.ui.metroloop.home.picks.HomePicksState
import com.metrolist.shared.ui.metroloop.home.picks.WebMoveResult
import com.metrolist.shared.ui.metroloop.home.sound.AnderClipLog
import com.metrolist.shared.ui.metroloop.home.sound.MiddleState
import com.metrolist.shared.ui.metroloop.home.sound.WebMoveTracker
import com.metrolist.shared.ui.metroloop.home.sound.WebSessionHolder
import com.metrolist.shared.ui.metroloop.home.sound.WebSoundState
import com.metrolist.shared.ui.metroloop.home.webPartVisibleFraction
import com.metrolist.shared.ui.metroloop.movesWhileWaiting
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.stringResource
import kotlin.math.roundToInt

private const val CHIP_SHADOW_DP = 8f

/** A chip is this much wider than its measured text, so rounding never ellipsizes a name that fits. */
private const val CHIP_TEXT_SLACK = 1.5f
private const val CHIP_MIN_SHARE = 0.7f

/** Asks petalsChipWidth for the widest a chip may be, whatever the text. */
private const val CHIP_UNBOUNDED = 10_000f
private const val COVER_PRESS_MS = 120
private const val COVER_PRESS_SCALE = 0.95f

/** A cover that is new to the web grows from the middle at this share of its size. */
private const val ENTER_RATIO = 0.2f
private const val MOVE_MS = 500
private const val FADE_MS = 300

private val MoveEasing = CubicBezierEasing(0.2f, 1f, 0.3f, 1f)
private val FadeEasing = LinearEasing
private val NudgeEasing = CubicBezierEasing(0.42f, 0f, 0.58f, 1f)

// The mockup's chip shadow: Light #2a2c3344, Dark #000000a0.
private val ShadowLight = Color(0x442A2C33)
private val ShadowDark = Color(0xA0000000)

/**
 * The nudge's memory for one app run. The music page leaves the tree while the podcast side covers it, but the mockup
 * nudges at most twice and never again once the web has been used, so the count has to outlive composition.
 */
private object WebANudgeSession {
    var pulsesShown = 0
    var used = false
}

/** The covers that are drawn now, including ones that are fading out. */
private class WebNodeMotion(
    val artistId: String,
    /** Kept here, not looked up in the newest stop, so a cover that is leaving still draws while it fades. */
    val artist: ArtistItem?,
    x: Float,
    y: Float,
    size: Float,
    alpha: Float,
) {
    val x = Animatable(x)
    val y = Animatable(y)
    val size = Animatable(size)
    val alpha = Animatable(alpha)

    /** The size this cover is heading for; its name chip waits until it is near it. */
    var targetSize by mutableFloatStateOf(size)

    /** Whether this cover is drawn with a name chip; false for the middle and for a middle that is fading out. */
    var around by mutableStateOf(false)

    /** Whether the chip is still drawn; a cover that becomes the middle fades its chip out first. */
    var chipShown by mutableStateOf(false)

    /** The chip's own fade, so a cover that becomes the middle does not lose its chip in one frame. */
    val chipAlpha = Animatable(1f)
}

@Composable
internal fun HomeAWeb(
    area: HomeASlotArea,
    state: HomePicksState,
    look: HomeLook,
    actions: HomeAActions,
) {
    // A held slot may have no web (or no artists around the middle) to draw. Guard before any composable state.
    val stop = state.web?.takeIf { petalsCovers(it).size > 1 } ?: return
    val session = remember { WebSessionHolder.session }
    val sessionState by session.state.collectAsState()
    val host by WebSessionHolder.hostFlow.collectAsState()
    val soundFlow = remember(host) { host?.sound?.state ?: MutableStateFlow(WebSoundState()) }
    val soundState by soundFlow.collectAsState()
    val fullPlayingFlow = remember(host) { host?.playing ?: MutableStateFlow(false) }
    val fullPlaying by fullPlayingFlow.collectAsState()
    val view = session.view(soundState, fullPlaying)
    val likedIds by SongLikeState.likedSongIds.collectAsState()
    LaunchedEffect(likedIds) { session.onLikedIds(likedIds) }
    LaunchedEffect(stop.centre, state.sample) { session.onWeb(stop.centre, state.sample) }
    DisposableEffect(Unit) { onDispose { session.onLeaveHome() } }
    val shown = remember(stop, view.fullSongOn) { petalsCovers(stop, view.fullSongOn) }
    val artists = remember(stop) { (listOf(stop.centre) + stop.around).associateBy { it.id } }
    // The cover just tapped, until its web arrives or its move ends without moving. A later tap replaces it: every tap starts
    // a move of its own and the answer of an older move is ignored (moveSeq).
    val moves = remember { WebMoveTracker() }
    val tapped by moves.tapped.collectAsState()
    LaunchedEffect(stop.centre.id) { moves.arrived(stop.centre.id) }
    // Whether the web is a quarter in view: the frame tickers run only then. [resync] restarts the check when Home is back.
    var webVisible by remember { mutableStateOf(true) }
    val resync by session.resync.collectAsState()
    var active by remember { mutableStateOf(true) }
    DisposableEffect(Unit) { onDispose { active = false } }
    // The artists visited today, from the saved picks: their covers stay drawn but fade so the new ones stand out.
    val heard = remember(state.visited) { state.visited.toHashSet() }
    var used by remember { mutableStateOf(WebANudgeSession.used) }
    var nudgeTick by remember { mutableStateOf(0) }
    val nodes = tapped?.let { optimisticPetalsCovers(shown, it) } ?: shown
    val motions = rememberAWebMotions(nodes, artists, area.animationsOn)
    val centreId = nodes.firstOrNull { it.centre }?.artistId
    val centreName = tapped?.let { artists[it]?.title } ?: stop.centre.title
    val density = LocalDensity.current
    val pxPerDesign = density.density * area.metrics.scale
    val fontScale = density.fontScale
    val heading = stringResource(Res.string.metroloop_homeb_web_heading)
    val side = area.metrics.dp(WEB_A_SIDE)
    val widthScale = area.metrics.scale
    val nameSize = petalsNameSp(centreName, fontScale, widthScale)
    val headingSp = PETALS_HEADING_FONT * widthScale
    val headingLineSp = PETALS_HEADING_LINE * widthScale

    // The nudge: 200 ms after the web comes into view, again 4 s later, and never after a cover was used.
    val windowHeight = LocalWindowInfo.current.containerSize.height
    val viewportUnits = if (area.metrics.scale > 0f) windowHeight / (density.density * area.metrics.scale) else 0f
    // T86: the outer artists start loading once the web is a quarter in view, also when animations are off.
    LaunchedEffect(area.top, area.height, viewportUnits, stop, resync) {
        if (viewportUnits <= 0f) return@LaunchedEffect
        snapshotFlow {
            webPartVisibleFraction(area.top, area.height, area.scrollUnits(), viewportUnits) >= WEB_PREFETCH_VIEWPORT_FRACTION
        }.distinctUntilChanged().collectLatest { visible ->
            webVisible = visible
            if (visible) actions.prefetchWeb()
            session.onViewFraction(if (visible) 1f else 0f)
        }
    }
    LaunchedEffect(area.top, area.height, area.animationsOn, viewportUnits) {
        if (!area.animationsOn) return@LaunchedEffect
        snapshotFlow {
            webAVisibleFraction(area.top, area.height, area.scrollUnits(), viewportUnits) >= WEB_A_NUDGE_VIEWPORT_FRACTION
        }.distinctUntilChanged().collectLatest { visible ->
            if (!visible) return@collectLatest
            while (WebANudgeSession.pulsesShown < 2) {
                val wait = webANudgeDelayMs(WebANudgeSession.pulsesShown, used) ?: break
                delay(wait)
                if (used) break
                WebANudgeSession.pulsesShown++
                nudgeTick++
            }
        }
    }

    fun tap(
        artist: ArtistItem,
        centre: Boolean,
    ) {
        if (centre) {
            used = true
            WebANudgeSession.used = true
            session.onMiddleTap()
        } else {
            // Every outer or trail tap starts its own move; the answer of an older one is ignored.
            val mine = moves.begin(artist.id)
            used = true
            WebANudgeSession.used = true
            session.onOuterTap(artist)
            // If the web has not moved when this ends, the covers go back; if the artist has no similar artists, open
            // that artist's page instead of leaving a dead-end web.
            actions.goTo(artist) { result ->
                if (!moves.finish(mine)) return@goTo
                if (result != WebMoveResult.MOVED) AnderClipLog.webMove("failed")
                session.onMoveFinished(artist.id, result == WebMoveResult.MOVED)
                if (active && result == WebMoveResult.NO_SIMILAR) {
                    actions.openArtist(artist.id)
                }
            }
        }
    }

    Box(Modifier.fillMaxSize()) {
        // The heading and the giant name are made smaller before a word is cut.
        WholeWordText(
            text = heading,
            baseSp = headingSp,
            minShare = 0.5f,
            maxLines = 1,
            color = look.ink,
            fontWeight = FontWeight.ExtraBold,
            lineRatio = headingLineSp / headingSp,
            letterSpacing = homeTitleSpacing(HomeStyle.HOME_A, -0.02f).em,
            fontFamily = homeTitleFamily(HomeStyle.HOME_A),
            modifier =
                Modifier
                    .offset(x = side, y = area.metrics.dp(petalsHeadingTop(fontScale)))
                    .width(area.metrics.dp(PETALS_BLOCK_WIDTH - WEB_A_SIDE * 2f))
                    .semantics { heading() },
        )
        // The artist in giant type. Hidden from TalkBack: the big cover already reads the name.
        WholeWordText(
            text = centreName,
            baseSp = nameSize,
            minShare = 0.35f,
            maxLines = 1,
            color = look.ink,
            fontWeight = FontWeight.Black,
            lineRatio = 0.95f,
            letterSpacing = homeTitleSpacing(HomeStyle.HOME_A, -0.065f).em,
            fontFamily = homeTitleFamily(HomeStyle.HOME_A),
            modifier =
                Modifier
                    .offset(x = area.metrics.dp(22f), y = area.metrics.dp(PETALS_NAME_TOP))
                    .width(area.metrics.dp(PETALS_NAME_WIDTH))
                    .clearAndSetSemantics { },
        )
        Box(
            Modifier
                .offset(y = area.metrics.dp(PETALS_STAGE_TOP))
                .fillMaxWidth()
                .height(area.metrics.dp(PETALS_STAGE_HEIGHT))
                .semantics { isTraversalGroup = true },
        ) {
            // The outer covers first, then the middle cover over them.
            motions.sortedBy { if (it.artistId == centreId) 1 else 0 }.forEachIndexed { index, motion ->
                key(motion.artistId) {
                    PetalsCoverView(
                        motion = motion,
                        centre = motion.artistId == centreId,
                        centreName = centreName,
                        middle = view.middle,
                        waiting = motion.artistId == centreId && (tapped != null || view.middle == MiddleState.LOADING),
                        clipsAllowed = view.clipsAllowed && tapped == null,
                        heard = motion.artistId != centreId && motion.artistId in heard,
                        index = index,
                        nudgeTick = nudgeTick,
                        nudgeAllowed = !used,
                        look = look,
                        area = area,
                        pxPerDesign = pxPerDesign,
                        onTap = { artist -> tap(artist, motion.artistId == centreId) },
                    )
                }
            }
            // The line round the middle cover: above the covers, under the chips, never touched.
            motions.firstOrNull { it.artistId == centreId }?.let { motion ->
                PetalsLine(
                    shape = petalsShapeFor(motion.artistId),
                    kind = view.line,
                    coverSize = { motion.size.value },
                    colour = look.ink,
                    animationsOn = area.animationsOn,
                    animating = webVisible,
                    progress = { host?.sound?.progress() ?: 0f },
                    modifier =
                        Modifier
                            .offset {
                                IntOffset(
                                    ((motion.x.value - PETALS_MAX_COVER / 2f) * pxPerDesign).roundToInt(),
                                    ((motion.y.value - PETALS_MAX_COVER / 2f) * pxPerDesign).roundToInt(),
                                )
                            }.size(area.metrics.dp(PETALS_MAX_COVER)),
                )
            }
            // The name chips are their own layer above every cover, so no cover ever draws over one. A chip taps the
            // same artist as its cover, but it stays out of TalkBack: the cover already carries the label.
            motions.filter { it.chipShown }.forEach { motion ->
                key("chip:${motion.artistId}") {
                    PetalsChipView(motion, look, area, pxPerDesign, fontScale, onTap = { artist -> tap(artist, centre = false) })
                }
            }
        }
        val cardHeight = petalsCardHeight(fontScale, widthScale)
        val side16 = area.metrics.dp(PETALS_CARD_SIDE)
        val inner = area.metrics.dp(PETALS_BLOCK_WIDTH - PETALS_CARD_SIDE * 2f)
        HomeAWebCard(
            view = view,
            look = look,
            area = area,
            heightUnits = cardHeight,
            animating = webVisible,
            actions =
                HomeAWebCardActions(
                    openArtist = { view.artistId?.let(actions.openArtist) },
                    heart = session::onHeartTap,
                    fullSong = session::onFullSongTap,
                    fullSongProgress = { host?.fullSongProgress() ?: 0f },
                ),
            modifier = Modifier.offset(x = side16, y = area.metrics.dp(PETALS_CARD_TOP)).width(inner),
        )
        HomeAWebTrail(
            trail = sessionState.trail,
            look = look,
            area = area,
            animationsOn = area.animationsOn,
            heightUnits = petalsTrailHeight(fontScale, widthScale),
            onGoBack = { artist -> tap(ArtistItem(artist.id, artist.name, artist.pictureUrl), centre = false) },
            modifier = Modifier.offset(x = side16, y = area.metrics.dp(petalsTrailTop(fontScale, widthScale))).width(inner),
        )
    }
}

/** One shaped cover: its place and size, its 0.95 press, its heard fade and its two nudges. */
@Composable
private fun PetalsCoverView(
    motion: WebNodeMotion,
    centre: Boolean,
    centreName: String,
    middle: MiddleState,
    /** T113: its web or its sample is still on the way. */
    waiting: Boolean,
    clipsAllowed: Boolean,
    heard: Boolean,
    index: Int,
    nudgeTick: Int,
    nudgeAllowed: Boolean,
    look: HomeLook,
    area: HomeASlotArea,
    pxPerDesign: Float,
    onTap: (ArtistItem) -> Unit,
) {
    val artist = motion.artist ?: return
    val label =
        if (centre) {
            middleLabel(middle, clipsAllowed, artist.title)
        } else {
            stringResource(Res.string.metroloop_homea_web_cover, artist.title, centreName)
        }
    val source = remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    val press by animateFloatAsState(
        targetValue = if (pressed) COVER_PRESS_SCALE else 1f,
        animationSpec = if (area.animationsOn) tween(COVER_PRESS_MS) else snap(),
        label = "webACoverPress",
    )
    val nudge = remember { Animatable(0f) }
    val createdAt = remember { nudgeTick }
    LaunchedEffect(nudgeTick) {
        if (nudgeTick == createdAt || !nudgeAllowed || !area.animationsOn || !motion.around) return@LaunchedEffect
        // The middle cover is drawn last, so an outer cover's list index is its place among the outers.
        delay(webANudgeStaggerMs(index))
        nudge.animateTo(1f, tween(WEB_A_NUDGE_RISE_MS.toInt(), easing = NudgeEasing))
        nudge.animateTo(0f, tween(WEB_A_NUDGE_FALL_MS.toInt(), easing = NudgeEasing))
    }
    val coverShape = remember(motion.artistId) { PetalsCoverShape(petalsShapeFor(motion.artistId)) }
    val boxSize = area.metrics.dp(PETALS_MAX_COVER)
    var loadFailed by remember(artist.thumbnail) { mutableStateOf(false) }
    val noPicture = artist.thumbnail.isNullOrBlank() || loadFailed
    Box(
        Modifier
            .offset {
                IntOffset(
                    ((motion.x.value - PETALS_MAX_COVER / 2f) * pxPerDesign).roundToInt(),
                    ((motion.y.value - PETALS_MAX_COVER / 2f) * pxPerDesign).roundToInt(),
                )
            }.size(boxSize)
            .movesWhileWaiting(waiting, slate = false, area.animationsOn)
            .graphicsLayer {
                val k = motion.size.value / PETALS_MAX_COVER
                scaleX = k
                scaleY = k
                alpha = motion.alpha.value
                // The big middle cover is tapped only where it is drawn: the empty corners of its square reach over the
                // covers around it. The outer covers are left alone, because their nudge grows past this box.
                shape = coverShape
                clip = centre
            }.clickable(
                interactionSource = source,
                indication = null,
                role = Role.Button,
                onClick = { onTap(artist) },
            ).semantics(mergeDescendants = true) {
                contentDescription = label
                role = Role.Button
                // TalkBack reads the middle first, then the five artists.
                traversalIndex = if (centre) -1f else 0f
            },
    ) {
        Box(
            Modifier
                .fillMaxSize()
                .graphicsLayer {
                    val pulse = 1f + (WEB_A_NUDGE_SCALE - 1f) * nudge.value
                    scaleX = press * pulse
                    scaleY = press * pulse
                    shape = coverShape
                    clip = true
                    if (heard) alpha = WEB_A_HEARD_ALPHA
                },
        ) {
            if (noPicture) {
                HomeBMissingCover(
                    name = artist.title,
                    look = look,
                    shape = coverShape,
                    boxSize = boxSize,
                    modifier = Modifier.fillMaxSize(),
                )
            } else {
                HomeBCoverImage(
                    url = artist.thumbnail.orEmpty(),
                    modifier = Modifier.fillMaxSize(),
                    contentDescription = null,
                    saturation = if (heard) WEB_A_HEARD_SATURATION else 1f,
                    onError = { loadFailed = true },
                )
            }
        }
    }
}

/** The name chip under an outer cover: on its own layer, tapping like its cover, never read twice by TalkBack. */
@Composable
private fun PetalsChipView(
    motion: WebNodeMotion,
    look: HomeLook,
    area: HomeASlotArea,
    pxPerDesign: Float,
    fontScale: Float,
    onTap: (ArtistItem) -> Unit,
) {
    val artist = motion.artist ?: return
    if (!motion.chipShown) return
    val name = artist.title
    val baseSp = petalsChipSp(area.metrics.scale)
    // The text is measured, not guessed: a chip shows the whole name up to its maximum width. A name that does not fit is made
    // smaller (down to 70 per cent) before it is cut, and never cut inside a word.
    val measurer = rememberTextMeasurer()
    val fontFamily = homeFontFamily()
    val fitted =
        remember(name, baseSp, fontScale, pxPerDesign, fontFamily) {
            fun textPx(sp: Float): Int {
                val style =
                    TextStyle(
                        fontFamily = fontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = sp.sp,
                        lineHeight = (sp * 1.2f).sp,
                        letterSpacing = 0.sp,
                    )
                return measurer.measure(name, style, maxLines = 1, softWrap = false).size.width
            }
            val maxPx = (petalsChipWidth(name, fontScale, CHIP_UNBOUNDED) - PETALS_CHIP_PADDING * 2f) * pxPerDesign - CHIP_TEXT_SLACK
            val sp = fitSp(baseSp, CHIP_MIN_SHARE) { textPx(it) <= maxPx }
            ChipFit(sp, textPx(sp) / pxPerDesign + CHIP_TEXT_SLACK)
        }
    val chipSp = fitted.sp
    val textUnits = fitted.textUnits
    val width = petalsChipWidth(name, fontScale, textUnits)
    val shadow = if (look.isDark) ShadowDark else ShadowLight
    val corner = RoundedCornerShape(area.metrics.dp(PETALS_CHIP_HEIGHT / 2f))
    val source = remember { MutableInteractionSource() }
    // The pill keeps the mockup's 30 units; the touch box round it is at least 48 dp each way.
    val pillWidth = area.metrics.dp(width)
    val pillHeight = area.metrics.dp(PETALS_CHIP_HEIGHT)
    val touchWidth = maxOf(pillWidth, 48.dp)
    val touchHeight = maxOf(pillHeight, 48.dp)
    Box(
        Modifier
            .offset {
                val rect = petalsChipRect(name, motion.x.value, motion.y.value, motion.size.value, fontScale, textUnits)
                val dx = (touchWidth.toPx() - rect.width * pxPerDesign) / 2f
                val dy = (touchHeight.toPx() - rect.height * pxPerDesign) / 2f
                IntOffset((rect.left * pxPerDesign - dx).roundToInt(), (rect.top * pxPerDesign - dy).roundToInt())
            }.size(touchWidth, touchHeight)
            .graphicsLayer {
                // A cover that is still growing in shows its name only as it nears its size.
                val target = motion.targetSize.coerceAtLeast(1f)
                val grown = ((motion.size.value / target - ENTER_RATIO) / (1f - ENTER_RATIO)).coerceIn(0f, 1f)
                alpha = motion.alpha.value * motion.chipAlpha.value * grown
            }.clickable(
                interactionSource = source,
                indication = null,
                role = Role.Button,
                onClick = { onTap(artist) },
            )
            // The cover already says "Open <artist>. Similar to <centre>"; the chip is touch only, not a focus stop.
            .clearAndSetSemantics { },
        contentAlignment = Alignment.Center,
    ) {
        Box(
            Modifier
                .size(pillWidth, pillHeight)
                .shadow(area.metrics.dp(CHIP_SHADOW_DP), corner, clip = false, ambientColor = shadow, spotColor = shadow)
                .background(look.panel, corner),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = name,
                modifier = Modifier.padding(horizontal = area.metrics.dp(PETALS_CHIP_PADDING)),
                color = look.ink,
                fontFamily = fontFamily,
                fontWeight = FontWeight.Bold,
                fontSize = chipSp.sp,
                lineHeight = (chipSp * 1.2f).sp,
                // Said out loud: left out, the app theme's wider spacing is drawn but not measured, and every name is cut.
                letterSpacing = 0.sp,
                textAlign = TextAlign.Center,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

/** The text size a chip settled on and the text's measured width in design units. */
private class ChipFit(
    val sp: Float,
    val textUnits: Float,
)

/**
 * The covers of the web and what they are doing. The first set is simply there; after that a cover moves to its new
 * place and size, a new one grows from the middle, and one that is gone fades where it is and is then dropped.
 */
@Composable
private fun rememberAWebMotions(
    targets: List<PetalsCover>,
    artists: Map<String, ArtistItem>,
    animationsOn: Boolean,
): List<WebNodeMotion> {
    val motions =
        remember {
            targets.mapTo(mutableStateListOf()) { cover ->
                WebNodeMotion(cover.artistId, artists[cover.artistId], cover.x, cover.y, cover.size, 1f)
                    .also {
                        it.around = !cover.centre
                        it.chipShown = !cover.centre
                    }
            }
        }
    LaunchedEffect(targets, animationsOn) {
        val wanted = targets.associateBy { it.artistId }
        for (motion in motions.toList()) {
            if (motion.artistId in wanted) continue
            launch {
                if (animationsOn) motion.alpha.animateTo(0f, tween(FADE_MS, easing = FadeEasing)) else motion.alpha.snapTo(0f)
                motions.remove(motion)
            }
        }
        for (target in targets) {
            val known = motions.firstOrNull { it.artistId == target.artistId }
            val motion =
                known ?: WebNodeMotion(
                    target.artistId,
                    artists[target.artistId],
                    PETALS_CENTRE_SLOT.x,
                    PETALS_CENTRE_SLOT.y,
                    target.size * ENTER_RATIO,
                    0f,
                ).also { motions += it }
            motion.around = !target.centre
            motion.targetSize = target.size
            if (target.centre) {
                // A cover that becomes the middle fades its chip out while it moves there, instead of popping.
                if (motion.chipShown) {
                    launch {
                        if (animationsOn) {
                            motion.chipAlpha.animateTo(0f, tween(MOVE_MS, easing = FadeEasing))
                        } else {
                            motion.chipAlpha.snapTo(0f)
                        }
                        if (!motion.around) motion.chipShown = false
                    }
                }
            } else {
                motion.chipShown = true
                launch {
                    if (animationsOn) motion.chipAlpha.animateTo(1f, tween(FADE_MS)) else motion.chipAlpha.snapTo(1f)
                }
            }
            launch { motion.moveTo(target, animationsOn) }
        }
    }
    return motions
}

/** Moves and sizes [this] to [target]; with animations off it is simply there. */
private suspend fun WebNodeMotion.moveTo(
    target: PetalsCover,
    animate: Boolean,
) {
    if (!animate) {
        x.snapTo(target.x)
        y.snapTo(target.y)
        size.snapTo(target.size)
        alpha.snapTo(1f)
        return
    }
    coroutineScope {
        launch { alpha.animateTo(1f, tween(FADE_MS)) }
        launch { size.animateTo(target.size, tween(MOVE_MS, easing = MoveEasing)) }
        launch { x.animateTo(target.x, tween(MOVE_MS, easing = MoveEasing)) }
        launch { y.animateTo(target.y, tween(MOVE_MS, easing = MoveEasing)) }
    }
}

@Composable
private fun middleLabel(
    middle: MiddleState,
    clipsAllowed: Boolean,
    name: String,
): String =
    when {
        middle == MiddleState.CLIP -> stringResource(Res.string.metroloop_homea_web_middle_stop, name)
        middle == MiddleState.LOADING -> stringResource(Res.string.metroloop_homea_web_middle_loading, name)
        middle == MiddleState.FULL_PLAYING -> stringResource(Res.string.metroloop_homea_web_middle_pause, name)
        middle == MiddleState.FULL_PAUSED -> stringResource(Res.string.metroloop_homea_web_middle_resume, name)
        !clipsAllowed -> stringResource(Res.string.metroloop_homea_web_middle_plain, name)
        else -> stringResource(Res.string.metroloop_homea_web_middle_hear, name)
    }
