/*
 * MetroLoop (Metrolist fork), GPL-3.0.
 * T52: the web, "Go somewhere new". One artist in the middle, up to five around it, and each artist's name under its
 * cover. T72: drawn as round 17's "Floating panels" (research/ui-mockups/round17-web, Slate option 1). Where the owner is
 * is one big panel; the five next stops float around it at different depths and tilt with the scroll. Each panel is one
 * button that reads its name and fact.
 *
 * The function is still T52's: the data, the move, the optimistic middle and opening an artist. Samples, the sound
 * button, the trail, Like and Full song are not built (they belong to the web's sound part), so the red sample line is
 * not drawn either and no sound button is shown.
 */

package com.metrolist.shared.ui.metroloop.home.b

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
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
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.TransformOrigin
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import com.metrolist.shared.generated.resources.Res
import com.metrolist.shared.generated.resources.metroloop_homea_web_full_song_paused
import com.metrolist.shared.generated.resources.metroloop_homeb_web_go_similar
import com.metrolist.shared.generated.resources.metroloop_homeb_web_heading
import com.metrolist.shared.generated.resources.metroloop_homeb_web_like
import com.metrolist.shared.generated.resources.metroloop_homeb_web_middle_hear_again
import com.metrolist.shared.generated.resources.metroloop_homeb_web_middle_pause_full
import com.metrolist.shared.generated.resources.metroloop_homeb_web_middle_resume_full
import com.metrolist.shared.generated.resources.metroloop_homeb_web_middle_stop
import com.metrolist.shared.generated.resources.metroloop_homeb_web_open_artist
import com.metrolist.shared.generated.resources.metroloop_homeb_web_open_fact
import com.metrolist.shared.generated.resources.metroloop_homeb_web_play_most
import com.metrolist.shared.generated.resources.metroloop_homeb_web_sample_playing
import com.metrolist.shared.generated.resources.metroloop_homeb_web_similar
import com.metrolist.shared.generated.resources.metroloop_homeb_web_whole_song
import com.metrolist.shared.model.ArtistItem
import com.metrolist.shared.state.SongLikeState
import com.metrolist.shared.ui.metroloop.home.HomeLook
import com.metrolist.shared.ui.metroloop.home.WEB_PREFETCH_VIEWPORT_FRACTION
import com.metrolist.shared.ui.metroloop.home.a.rememberFrameTick
import com.metrolist.shared.ui.metroloop.home.homeFontFamily
import com.metrolist.shared.ui.metroloop.home.picks.HomePicksState
import com.metrolist.shared.ui.metroloop.home.picks.WebMoveResult
import com.metrolist.shared.ui.metroloop.home.sound.AnderClipLog
import com.metrolist.shared.ui.metroloop.home.sound.ClipPhase
import com.metrolist.shared.ui.metroloop.home.sound.LineKind
import com.metrolist.shared.ui.metroloop.home.sound.WebMoveTracker
import com.metrolist.shared.ui.metroloop.home.sound.WebSessionHolder
import com.metrolist.shared.ui.metroloop.home.sound.WebSoundState
import com.metrolist.shared.ui.metroloop.home.webPartVisibleFraction
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.stringResource
import kotlin.math.roundToInt

// Design units, from the round 17 mockup: heading and scene.
private const val SIDE = 24f
private const val HEADING_TOP = 54f
private const val HEADING_SP = 24f

/** Text on the panels: the mockup's fixed panel ink, because style B's panels are light in every theme. */
internal val WebPanelInk = Color(0xFF141517)
internal val WebPanelInkSoft = Color(0xA3141517)
internal val WebPanelDarkInk = Color(0xFFF1F1EF)
private val WebPanelDarkInkSoft = Color(0xB0F1F1EF)

/** A panel that is new to the web grows from the big panel's middle at this size. */
private const val ENTER_SCALE = 0.2f
private const val MOVE_MS = 500
private const val FADE_MS = 300
private const val PRESS_MS = 120
private const val PRESS_SCALE = 0.98f

/** A panel narrower than this shows the short fact, as the mockup does below 130. */
private const val SHORT_FACT_WIDTH = 130f

/** Compose's camera distance unit, as style B's other scenes use it. */
private const val FLOATING_CAMERA_UNIT = 72f

private val MoveEasing = CubicBezierEasing(0.2f, 1f, 0.3f, 1f)
private val FadeEasing = LinearEasing
private val PanelShape = RoundedCornerShape(2.dp)

/** One panel that should be drawn, before any motion. */
private data class FloatingTarget(
    val artistId: String,
    val centre: Boolean,
    val place: FloatingPlace,
    val dark: Boolean,
)

/** The targets of [panels], in reading order. */
private fun floatingTargets(panels: List<FloatingPanel>): List<FloatingTarget> =
    panels.map { FloatingTarget(it.artistId, it.centre, it.place, it.dark) }

/** What to draw the moment [tappedId] is tapped: only that panel, as the big one. The rest fade. */
private fun optimisticFloatingTargets(
    targets: List<FloatingTarget>,
    tappedId: String,
): List<FloatingTarget> {
    val tapped = targets.firstOrNull { it.artistId == tappedId } ?: return targets
    return listOf(tapped.copy(centre = true, place = FLOATING_HERO, dark = false))
}

/** The panels that are drawn now, including ones that are fading out. */
private class FloatingMotion(
    val artistId: String,
    /** Kept here, not looked up in the newest stop, so a panel that is leaving still draws while it fades. */
    val artist: ArtistItem?,
    place: FloatingPlace,
    alpha: Float,
    dark: Boolean,
) {
    val left = Animatable(place.left)
    val top = Animatable(place.top)
    val width = Animatable(place.width)
    val height = Animatable(place.height)
    val depth = Animatable(place.depth)
    val alpha = Animatable(alpha)

    /** The depth this panel is heading for; it sets the draw order, so the front panel is drawn last. */
    var targetDepth by mutableFloatStateOf(place.depth)

    /** Whether this panel is drawn dark; it follows the place the panel is heading for. */
    var dark by mutableStateOf(dark)

    /** True while the panel is leaving: it is drawn below the others and takes no taps. */
    var fading by mutableStateOf(false)

    fun currentPlace(): FloatingPlace = FloatingPlace(left.value, top.value, width.value, height.value, depth.value)
}

@Composable
fun HomeBWeb(
    state: HomePicksState,
    look: HomeLook,
    metrics: HomeBMetrics,
    sceneTop: Float,
    scroll: () -> Float,
    actions: HomeBActions,
) {
    // A held slot may have no web (or no artists around the middle) to draw. Guard before any composable state.
    val stop = state.web?.takeIf { webNodes(it).size > 1 } ?: return
    // T89: the shared session decides what a tap does and what the card and the line show; this file draws it.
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
    val progress: () -> Float = {
        if (view.fullSongOn) host?.fullSongProgress() ?: 0f else host?.sound?.progress() ?: 0f
    }
    val artists = remember(stop) { (listOf(stop.centre) + stop.around).associateBy { it.id } }
    // The cover just tapped, until its web arrives or its move ends without moving. A later tap replaces it: every tap
    // starts a move of its own and the answer of an older move is ignored (WebMoveTracker, T88).
    val moves = remember { WebMoveTracker() }
    val tapped by moves.tapped.collectAsState()
    LaunchedEffect(stop.centre.id) { moves.arrived(stop.centre.id) }
    // Whether the web is a quarter in view: the line's frame tick runs only then. [resync] restarts the check when Home is back.
    var webVisible by remember { mutableStateOf(true) }
    val resync by session.resync.collectAsState()
    var active by remember { mutableStateOf(true) }
    DisposableEffect(Unit) { onDispose { active = false } }
    val density = LocalDensity.current
    val pxPerDesign = density.density * metrics.scale
    val fontScale = density.fontScale
    val headingText = stringResource(Res.string.metroloop_homeb_web_heading)
    val playMost = stringResource(Res.string.metroloop_homeb_web_play_most)
    val similar = stringResource(Res.string.metroloop_homeb_web_similar, stop.centre.title)
    val like = stringResource(Res.string.metroloop_homeb_web_like, stop.centre.title)
    val side = metrics.dp(SIDE)
    val ui =
        HomeBWebUi(
            phase =
                when (view.line) {
                    LineKind.NONE -> ClipPhase.IDLE
                    LineKind.FAINT -> ClipPhase.LOADING
                    LineKind.CLIP -> ClipPhase.PLAYING
                    LineKind.FULL -> ClipPhase.FULL_SONG
                },
            fullSongPaused = view.fullSongPaused,
            clipsAllowed = view.clipsAllowed,
            card =
                if (view.hasCard && (view.songTitle != null || view.noSample)) {
                    WebCardUi(
                        title = view.songTitle.orEmpty(),
                        artistId = view.artistId,
                        artistName = view.artistName.orEmpty(),
                        liked = view.liked,
                        noSample = view.noSample,
                        fullSongPaused = view.fullSongPaused,
                    )
                } else {
                    null
                },
            trail = sessionState.trail,
        )
    val samplePlaying = stringResource(Res.string.metroloop_homeb_web_sample_playing)
    val wholeSong = stringResource(Res.string.metroloop_homeb_web_whole_song)
    val songPaused = stringResource(Res.string.metroloop_homea_web_full_song_paused)

    // The panels and their facts are one pure layout, the same one the tests check. The big panel says the mockup's
    // "You play them most" only when the picks say it is true; the five around it say what they are.
    val panels =
        floatingPanels(stop) { place, centre, _ ->
            when {
                centre -> {
                    when {
                        ui.phase == ClipPhase.PLAYING -> samplePlaying
                        ui.phase == ClipPhase.FULL_SONG -> if (ui.fullSongPaused) songPaused else wholeSong
                        stop.mostPlayed -> playMost
                        else -> null
                    }
                }

                place.width < SHORT_FACT_WIDTH -> {
                    like
                }

                else -> {
                    similar
                }
            }
        }
    val shown = floatingTargets(panels)
    val targets = tapped?.let { optimisticFloatingTargets(shown, it) } ?: shown
    val animationsOn = LocalHomeBAnimations.current
    val motions = rememberFloatingMotions(targets, artists, animationsOn)
    val centreId = targets.firstOrNull { it.centre }?.artistId
    val centreName = centreId?.let { artists[it]?.title } ?: stop.centre.title
    // The fact of the tapped panel belongs to the old web while it moves to the middle, so it is left out.
    val facts = panels.associate { it.artistId to it.factText }
    val shownFacts = tapped?.let { facts - it } ?: facts

    // What the big panel says and does: the same as Mural. The middle always goes to the session. During a move it cancels the
    // waiting tap and stops any clip, so that is what its label says. With no song or with clips off it is a plain label.
    val middleName = centreName
    val hearAgain = stringResource(Res.string.metroloop_homeb_web_middle_hear_again, middleName)
    val stopSample = stringResource(Res.string.metroloop_homeb_web_middle_stop, middleName)
    val pauseFull = stringResource(Res.string.metroloop_homeb_web_middle_pause_full, middleName)
    val resumeFull = stringResource(Res.string.metroloop_homeb_web_middle_resume_full, middleName)
    val middleLabel: String =
        when {
            ui.fullSong && tapped == null -> if (ui.fullSongPaused) resumeFull else pauseFull
            tapped != null -> stopSample
            !ui.clipsAllowed || view.noSample -> middleName
            ui.phase == ClipPhase.PLAYING || ui.phase == ClipPhase.LOADING -> stopSample
            else -> hearAgain
        }
    val middleEnabled = tapped != null || ui.fullSong || (ui.clipsAllowed && !view.noSample)
    val lineOn = webVisible && (ui.phase == ClipPhase.PLAYING || ui.phase == ClipPhase.FULL_SONG)
    val tick = rememberFrameTick(lineOn, animationsOn)
    val panelLine =
        if (tapped == null && ui.phase != ClipPhase.IDLE) {
            PanelLine(bar = ui.fullSong, progress = if (ui.phase == ClipPhase.LOADING) LoadingLine else progress, tick = { tick.longValue })
        } else {
            null
        }
    val readingIndex = panels.withIndex().associate { (index, panel) -> panel.artistId to index }

    // T86: the outer artists start loading once the web is a quarter in view.
    val windowHeight = LocalWindowInfo.current.containerSize.height
    val viewportUnits = if (metrics.scale > 0f) windowHeight / (density.density * metrics.scale) else 0f
    LaunchedEffect(sceneTop, metrics.scale, viewportUnits, stop, resync) {
        if (viewportUnits <= 0f) return@LaunchedEffect
        snapshotFlow {
            webPartVisibleFraction(sceneTop, WEB_SECTION_HEIGHT, scroll(), viewportUnits) >= WEB_PREFETCH_VIEWPORT_FRACTION
        }.distinctUntilChanged().collectLatest { visible ->
            webVisible = visible
            if (visible) actions.prefetchWeb()
            session.onViewFraction(if (visible) 1f else 0f)
        }
    }

    fun tap(
        artist: ArtistItem,
        centre: Boolean,
    ) {
        if (centre) {
            session.onMiddleTap()
        } else {
            // Every outer or trail tap starts its own move; the answer of an older one is ignored.
            val mine = moves.begin(artist.id)
            session.onOuterTap(artist)
            // If the web has not moved when this ends, the panels go back; if the artist has no similar artists, open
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
    val taps =
        HomeBWebTaps(
            onMiddle = { tap(stop.centre, centre = true) },
            onArtist = actions.openArtist,
            onLike = session::onHeartTap,
            onFullSong = session::onFullSongTap,
            onTrail = { artist -> tap(ArtistItem(artist.id, artist.name, artist.pictureUrl), centre = false) },
        )

    Box(Modifier.fillMaxSize().semantics { isTraversalGroup = true }) {
        Text(
            text = headingText,
            modifier =
                Modifier
                    .offset(x = side, y = metrics.dp(HEADING_TOP))
                    .width(metrics.dp(FLOATING_ORIGIN_X * 2f - SIDE * 2f))
                    .semantics {
                        heading()
                        traversalIndex = HEADING_ORDER
                    },
            color = look.ink,
            fontFamily = homeFontFamily(),
            fontWeight = FontWeight.Bold,
            fontSize = (webHeadingSp(headingText, FLOATING_ORIGIN_X * 2f - SIDE * 2f, HEADING_SP, fontScale) * metrics.scale).sp,
            letterSpacing = (-0.04).em,
            maxLines = 2,
        )
        Box(
            Modifier
                .offset(y = metrics.dp(FLOATING_SCENE_TOP))
                .fillMaxWidth()
                .height(metrics.dp(FLOATING_DRAW_HEIGHT))
                .floatingSceneTilt(sceneTop, scroll, animationsOn, metrics)
                .semantics {
                    isTraversalGroup = true
                    traversalIndex = SCENE_ORDER
                },
        ) {
            // Fading panels go under everything; the rest are back to front, so the front panel is drawn last.
            motions
                .sortedWith(compareBy<FloatingMotion> { if (it.fading) 0 else 1 }.thenBy { it.targetDepth })
                .forEach { motion ->
                    key(motion.artistId) {
                        FloatingPanelView(
                            motion = motion,
                            centre = motion.artistId == centreId,
                            fact = shownFacts[motion.artistId],
                            centreName = centreName,
                            look = look,
                            metrics = metrics,
                            pxPerDesign = pxPerDesign,
                            fontScale = fontScale,
                            animationsOn = animationsOn,
                            readingIndex = readingIndex[motion.artistId] ?: 0,
                            middleLabel = middleLabel,
                            middleEnabled = middleEnabled,
                            line = panelLine,
                        ) { artist -> tap(artist, motion.artistId == centreId) }
                    }
                }
        }
        // The song card and the trail, under the scene (T89). They are drawn only when the page passes the sound's state.
        run {
            ui.card?.let { card ->
                Box(
                    Modifier.fillMaxSize().semantics {
                        isTraversalGroup = true
                        traversalIndex = CARD_ORDER
                    },
                ) {
                    HomeBWebCard(card, ui.fullSong, look, metrics, pxPerDesign, fontScale, taps)
                }
            }
            Box(
                Modifier.fillMaxSize().semantics {
                    isTraversalGroup = true
                    traversalIndex = TRAIL_ORDER
                },
            ) {
                HomeBWebTrail(ui.trail, look, metrics, animationsOn, fontScale, pxPerDesign, taps.onTrail)
            }
        }
    }
}

/** The line on the big panel: along its edge for a clip, along its bottom for a Full song. */
private class PanelLine(
    val bar: Boolean,
    val progress: () -> Float,
    /** The frame time, read only while drawing, so the line moves without recomposing. */
    val tick: () -> Long,
)

private val LoadingLine: () -> Float = { WEB_LINE_LOADING }

/** TalkBack's order: the heading, the song card with its buttons, the scene's panels, the trail. */
private const val HEADING_ORDER = 0f
private const val CARD_ORDER = 1f
private const val SCENE_ORDER = 2f
private const val TRAIL_ORDER = 3f

/** One panel: its background, cover, name and fact, one button, moved and scaled by its depth. */
@Composable
private fun FloatingPanelView(
    motion: FloatingMotion,
    centre: Boolean,
    fact: String?,
    centreName: String,
    look: HomeLook,
    metrics: HomeBMetrics,
    pxPerDesign: Float,
    fontScale: Float,
    animationsOn: Boolean,
    readingIndex: Int,
    middleLabel: String?,
    middleEnabled: Boolean,
    line: PanelLine?,
    onTap: (ArtistItem) -> Unit,
) {
    val artist = motion.artist ?: return
    val place = motion.currentPlace()
    // The fact is fitted with the font's own widths, so it wraps or shortens only between whole words.
    val family = homeFontFamily()
    val factStyle =
        TextStyle(
            fontFamily = family,
            fontWeight = FontWeight.Medium,
            fontSize = ((if (centre) FLOATING_HERO_FACT_SP else FLOATING_SMALL_FACT_SP) * metrics.scale).sp,
        )
    val measureFact = rememberWordMeasure(factStyle, pxPerDesign)
    val content = floatingContent(place, artist.title, fact, fontScale, centre, measureFact)
    val text = floatingScreenText(content.nameSp, centre, metrics.scale)
    val dark = !centre && motion.dark
    val label =
        if (centre && middleLabel != null) {
            middleLabel
        } else if (centre) {
            if (fact == null) {
                stringResource(Res.string.metroloop_homeb_web_open_artist, artist.title)
            } else {
                stringResource(Res.string.metroloop_homeb_web_open_fact, artist.title, fact)
            }
        } else {
            stringResource(Res.string.metroloop_homeb_web_go_similar, artist.title, centreName)
        }
    val source = remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    val press by animateFloatAsState(
        targetValue = if (pressed) PRESS_SCALE else 1f,
        animationSpec = if (animationsOn) tween(PRESS_MS) else snap(),
        label = "webPanelPress",
    )
    var loadFailed by remember(artist.thumbnail) { mutableStateOf(false) }
    val noPicture = artist.thumbnail.isNullOrBlank() || loadFailed
    val coverSize = metrics.dp(content.cover.width)
    val base =
        Modifier
            .offset {
                IntOffset(
                    (place.left * pxPerDesign).roundToInt(),
                    (place.top * pxPerDesign).roundToInt(),
                )
            }.size(metrics.dp(place.width), metrics.dp(place.height))
            .graphicsLayer {
                val scale = floatingDepthScale(place.depth)
                scaleX = scale
                scaleY = scale
                transformOrigin =
                    TransformOrigin(
                        (FLOATING_ORIGIN_X - place.left) / place.width.coerceAtLeast(1f),
                        (FLOATING_ORIGIN_Y - place.top) / place.height.coerceAtLeast(1f),
                    )
                alpha = motion.alpha.value
            }
    // A fading panel is only a picture on its way out: it takes no taps and is not read by TalkBack.
    val modifier =
        when {
            motion.fading -> {
                base
            }

            // Clips are off: the big panel only says who it is, and takes no tap.
            centre && !middleEnabled -> {
                base.semantics(mergeDescendants = true) {
                    contentDescription = label
                    traversalIndex = readingIndex.toFloat()
                }
            }

            else -> {
                base
                    .clickable(
                        interactionSource = source,
                        indication = null,
                        role = Role.Button,
                        onClick = { onTap(artist) },
                    ).semantics(mergeDescendants = true) {
                        contentDescription = label
                        role = Role.Button
                        traversalIndex = readingIndex.toFloat()
                    }
            }
        }

    Box(modifier) {
        Box(
            Modifier
                .fillMaxSize()
                .graphicsLayer {
                    scaleX = press
                    scaleY = press
                }.homeBPanel(look, dark = dark)
                .clip(PanelShape)
                .then(
                    if (centre &&
                        line != null
                    ) {
                        Modifier.webProgressLine(look.accent, metrics.scale, line.bar, line.progress, line.tick)
                    } else {
                        Modifier
                    },
                ),
        ) {
            PanelCover(
                artist = artist,
                look = look,
                missing = noPicture,
                size = coverSize,
                loadSize = metrics.dp(HERO_COVER),
                top = metrics.dp(content.cover.top),
                left = metrics.dp(content.cover.left),
                onError = { loadFailed = true },
            )
            Text(
                text = artist.title,
                modifier =
                    Modifier
                        .offset(x = metrics.dp(content.name.left), y = metrics.dp(content.name.top))
                        .width(metrics.dp(content.name.width))
                        .clearAndSetSemantics { },
                color = if (dark) WebPanelDarkInk else WebPanelInk,
                fontFamily = homeFontFamily(),
                fontWeight = FontWeight.Bold,
                fontSize = text.nameSp.sp,
                lineHeight = text.nameLineSp.sp,
                letterSpacing = (-0.05).em,
                maxLines = content.nameLines.coerceAtLeast(1),
                overflow = TextOverflow.Ellipsis,
            )
            if (content.factText != null && content.fact != null) {
                Text(
                    text = content.factText,
                    modifier =
                        Modifier
                            .offset(x = metrics.dp(content.fact.left), y = metrics.dp(content.fact.top))
                            .width(metrics.dp(content.fact.width))
                            .clearAndSetSemantics { },
                    color = if (dark) WebPanelDarkInkSoft else WebPanelInkSoft,
                    fontFamily = homeFontFamily(),
                    fontWeight = FontWeight.Medium,
                    fontSize = text.factSp.sp,
                    lineHeight = text.factLineSp.sp,
                    maxLines = content.factLines.coerceAtLeast(1),
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

/** The cover at the panel's bottom right; a picture is loaded at [loadSize], the big panel's, so it stays sharp as it grows. */
@Composable
private fun PanelCover(
    artist: ArtistItem,
    look: HomeLook,
    missing: Boolean,
    size: Dp,
    loadSize: Dp,
    top: Dp,
    left: Dp,
    onError: () -> Unit,
) {
    Box(
        Modifier
            .offset(x = left, y = top)
            .size(size),
    ) {
        if (missing) {
            HomeBMissingCover(
                name = artist.title,
                look = look,
                shape = RectangleShape,
                boxSize = size,
                modifier = Modifier.size(size).clearAndSetSemantics { },
            )
        } else {
            HomeBCoverImage(
                url = artist.thumbnail.orEmpty(),
                modifier = Modifier.fillMaxSize(),
                contentDescription = null,
                shape = null,
                loadSize = loadSize,
                onError = onError,
            )
        }
    }
}

/**
 * The scene tilt of style B, around the mockup's 540 high centre inside the taller drawing area, so the panels below the
 * old scene still keep the mockup's perspective.
 */
private fun Modifier.floatingSceneTilt(
    sceneTop: Float,
    scroll: () -> Float,
    animationsOn: Boolean,
    metrics: HomeBMetrics,
): Modifier =
    graphicsLayer {
        rotationX = sceneTiltX(sceneTop + FLOATING_SCENE_TOP, FLOATING_SCENE_HEIGHT, scroll(), animationsOn)
        cameraDistance = (FLOATING_PERSPECTIVE / FLOATING_CAMERA_UNIT) * metrics.scale * density
        transformOrigin = TransformOrigin(0.5f, (FLOATING_SCENE_HEIGHT / 2f) / FLOATING_DRAW_HEIGHT)
    }

/**
 * The panels of the web and what they are doing. The first set is simply there; after that a panel moves to its new
 * place and depth, a new one grows from the big panel, and one that is gone fades where it is and is then dropped.
 */
@Composable
private fun rememberFloatingMotions(
    targets: List<FloatingTarget>,
    artists: Map<String, ArtistItem>,
    animationsOn: Boolean,
): List<FloatingMotion> {
    val motions =
        remember {
            targets.mapTo(mutableStateListOf()) { target ->
                FloatingMotion(target.artistId, artists[target.artistId], target.place, 1f, target.dark)
            }
        }
    LaunchedEffect(targets, animationsOn) {
        val wanted = targets.associateBy { it.artistId }
        for (motion in motions.toList()) {
            if (motion.artistId in wanted) continue
            launch {
                motion.fading = true
                if (animationsOn) motion.alpha.animateTo(0f, tween(FADE_MS, easing = FadeEasing)) else motion.alpha.snapTo(0f)
                // A panel that came back while it faded stays.
                if (motion.fading) motions.remove(motion)
            }
        }
        for (target in targets) {
            val known = motions.firstOrNull { it.artistId == target.artistId }
            val motion =
                known ?: FloatingMotion(
                    target.artistId,
                    artists[target.artistId],
                    enterPlace(target.place),
                    0f,
                    target.dark,
                ).also { motions += it }
            motion.targetDepth = target.place.depth
            motion.dark = target.dark
            motion.fading = false
            launch { motion.moveTo(target.place, animationsOn) }
        }
    }
    return motions
}

/** Where a panel that is new to the web starts: small, at the big panel's middle. */
private fun enterPlace(target: FloatingPlace): FloatingPlace {
    val width = target.width * ENTER_SCALE
    val height = target.height * ENTER_SCALE
    return FloatingPlace(
        left = FLOATING_HERO.left + (FLOATING_HERO.width - width) / 2f,
        top = FLOATING_HERO.top + (FLOATING_HERO.height - height) / 2f,
        width = width,
        height = height,
        depth = FLOATING_HERO.depth,
    )
}

/** Moves and fades [this] to [target]; with animations off it is simply there. */
private suspend fun FloatingMotion.moveTo(
    target: FloatingPlace,
    animate: Boolean,
) {
    if (!animate) {
        left.snapTo(target.left)
        top.snapTo(target.top)
        width.snapTo(target.width)
        height.snapTo(target.height)
        depth.snapTo(target.depth)
        alpha.snapTo(1f)
        return
    }
    coroutineScope {
        launch { alpha.animateTo(1f, tween(FADE_MS)) }
        launch { left.animateTo(target.left, tween(MOVE_MS, easing = MoveEasing)) }
        launch { top.animateTo(target.top, tween(MOVE_MS, easing = MoveEasing)) }
        launch { width.animateTo(target.width, tween(MOVE_MS, easing = MoveEasing)) }
        launch { height.animateTo(target.height, tween(MOVE_MS, easing = MoveEasing)) }
        launch { depth.animateTo(target.depth, tween(MOVE_MS, easing = MoveEasing)) }
    }
}
