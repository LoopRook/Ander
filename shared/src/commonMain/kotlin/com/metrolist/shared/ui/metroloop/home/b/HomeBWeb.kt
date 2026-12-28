/*
 * MetroLoop (Metrolist fork), GPL-3.0.
 * T52: the web, "Try something new". T102: Slate draws option 1, "All in the big panel": one full-width panel with the
 * artist, the song, Like and Full song, the picture at its bottom right and the red line round it; under it the
 * "Similar to ..." line, up to five suggestion panels in two rows that fill the width, and the trail.
 *
 * The data, the move, the optimistic middle, opening an artist and the sound session are shared with Mural.
 */

package com.metrolist.shared.ui.metroloop.home.b

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.isTraversalGroup
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.traversalIndex
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import com.metrolist.shared.generated.resources.Res
import com.metrolist.shared.generated.resources.metroloop_homeb_web_heading
import com.metrolist.shared.generated.resources.metroloop_homeb_web_similar
import com.metrolist.shared.model.ArtistItem
import com.metrolist.shared.settings.HomeStyle
import com.metrolist.shared.state.SongLikeState
import com.metrolist.shared.ui.metroloop.home.HomeLook
import com.metrolist.shared.ui.metroloop.home.WEB_PREFETCH_VIEWPORT_FRACTION
import com.metrolist.shared.ui.metroloop.home.a.rememberFrameTick
import com.metrolist.shared.ui.metroloop.home.homeFontFamily
import com.metrolist.shared.ui.metroloop.home.homeTitleFamily
import com.metrolist.shared.ui.metroloop.home.picks.HomePicksState
import com.metrolist.shared.ui.metroloop.home.picks.WebMoveResult
import com.metrolist.shared.ui.metroloop.home.picks.WebStop
import com.metrolist.shared.ui.metroloop.home.sound.AnderClipLog
import com.metrolist.shared.ui.metroloop.home.sound.ClipPhase
import com.metrolist.shared.ui.metroloop.home.sound.LineKind
import com.metrolist.shared.ui.metroloop.home.sound.TrailArtist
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

/** The tilted scene: from the big panel's top to the suggestions' bottom. */
private const val WEB_SCENE_HEIGHT = 490f
private const val WEB_PERSPECTIVE = 900f
private const val FLOATING_CAMERA_UNIT = 72f

/** A panel that is new to the web grows from the big panel's middle at this size. */
private const val ENTER_SCALE = 0.2f
private const val MOVE_MS = 500
private const val FADE_MS = 300

private val MoveEasing = CubicBezierEasing(0.2f, 1f, 0.3f, 1f)
private val FadeEasing = LinearEasing

/** TalkBack's order: the heading, the scene (big panel and suggestions), the trail. */
private const val HEADING_ORDER = 0f
private const val SCENE_ORDER = 1f
private const val TRAIL_ORDER = 2f

/** One panel that should be drawn, before any motion. */
private data class SuggestionTarget(
    val artistId: String,
    val box: WebBox,
    val coverSize: Float,
    val dark: Boolean,
    val index: Int,
)

/** The panels that are drawn now, including ones that are fading out. */
private class SuggestionMotion(
    val artistId: String,
    /** Kept here, not looked up in the newest stop, so a panel that is leaving still draws while it fades. */
    val artist: ArtistItem?,
    box: WebBox,
    coverSize: Float,
    dark: Boolean,
    alpha: Float,
    index: Int,
) {
    val left = Animatable(box.left)
    val top = Animatable(box.top)
    val width = Animatable(box.width)
    val height = Animatable(box.height)
    val alpha = Animatable(alpha)

    var coverSize by mutableFloatStateOf(coverSize)
    var dark by mutableStateOf(dark)
    var targetIndex by mutableIntStateOf(index)

    /** The box the text was fitted for; it changes only when a new target arrives, never on an animation frame. */
    var contentWidth by mutableFloatStateOf(box.width)
    var contentHeight by mutableFloatStateOf(box.height)

    /** True while the panel is leaving: it is drawn below the others and takes no taps. */
    var fading by mutableStateOf(false)

    fun currentBox(): WebBox = WebBox(left.value, top.value, width.value, height.value)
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
    val trailArtists = sessionState.trail.artists
    val artists = remember(stop, trailArtists) { webKnownArtists(stop, trailArtists) }
    // The suggestion just tapped, until its web arrives or its move ends without moving.
    val moves = remember { WebMoveTracker() }
    val tapped by moves.tapped.collectAsState()
    LaunchedEffect(stop.centre.id) { moves.arrived(stop.centre.id) }
    var webVisible by remember { mutableStateOf(true) }
    val resync by session.resync.collectAsState()
    var active by remember { mutableStateOf(true) }
    DisposableEffect(Unit) { onDispose { active = false } }
    val density = LocalDensity.current
    val pxPerDesign = density.density * metrics.scale
    val fontScale = density.fontScale
    val animationsOn = LocalHomeBAnimations.current
    val headingText = stringResource(Res.string.metroloop_homeb_web_heading)
    val side = metrics.dp(WEB_HEADING_LEFT)
    val headingShift = remember(headingText, fontScale) { webHeadingShift(headingText, fontScale) }
    val heroTop = WEB_HERO_TOP + headingShift
    val partHeight = webPartHeight(headingText, fontScale)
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
    val moving = tapped != null && tapped != stop.centre.id
    val heroId = tapped ?: stop.centre.id
    val heroArtist = artists[heroId] ?: stop.centre.takeIf { it.id == heroId } ?: ArtistItem(heroId, "", null)
    val presentation = remember(ui, moving, heroId) { webHeroPresentation(ui, moving = moving, heroArtistId = heroId) }
    val centreName = heroArtist.title

    val clipLineOn = webVisible && (ui.phase == ClipPhase.PLAYING || ui.phase == ClipPhase.FULL_SONG)
    val tick = rememberFrameTick(clipLineOn, animationsOn)
    val panelLine =
        if (presentation.lineVisible) {
            PanelLine(
                bar = presentation.lineBar,
                progress = if (presentation.lineLoading) LoadingLine else progress,
                tick = { tick.longValue },
            )
        } else {
            null
        }

    val suggestionArtists =
        remember(stop) {
            val artistsById = (listOf(stop.centre) + stop.around).associateBy { it.id }
            webNodes(stop).drop(1).mapNotNull { artistsById[it.artistId] }
        }
    val spots = remember(suggestionArtists, headingShift) { webSuggestionSpots(suggestionArtists.map { it.id }, headingShift) }
    // A tap keeps the suggestions that are there until the new web brings new ones.
    val targets =
        remember(spots) {
            spots.map { SuggestionTarget(it.artistId, it.box, it.coverSize, it.dark, it.index) }
        }
    val motions = rememberSuggestionMotions(targets, artists, animationsOn, heroTop)

    // T86: the outer artists start loading once the web is a quarter in view.
    val windowHeight = LocalWindowInfo.current.containerSize.height
    val viewportUnits = if (metrics.scale > 0f) windowHeight / (density.density * metrics.scale) else 0f
    LaunchedEffect(sceneTop, metrics.scale, viewportUnits, stop, resync, partHeight) {
        if (viewportUnits <= 0f) return@LaunchedEffect
        snapshotFlow {
            webPartVisibleFraction(sceneTop, partHeight, scroll(), viewportUnits) >= WEB_PREFETCH_VIEWPORT_FRACTION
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
            val mine = moves.begin(artist.id)
            session.onOuterTap(artist)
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

    val family = homeFontFamily()
    val titleFamily = homeTitleFamily(HomeStyle.HOME_B)
    val factStyle =
        TextStyle(
            fontFamily = family,
            fontWeight = FontWeight.Medium,
            fontSize = (WEB_FACT_SP * metrics.scale).sp,
            letterSpacing = 0.01.em,
        )
    val factMeasure = rememberWebMeasure(factStyle, WEB_FACT_SP, pxPerDesign)
    val similar = stringResource(Res.string.metroloop_homeb_web_similar, centreName)
    val factLayout =
        remember(similar, fontScale, factMeasure, headingShift) { webFactLayout(similar, fontScale, factMeasure, headingShift) }
    val headingSp = remember(headingText, fontScale) { webHeadingSp(headingText, WEB_HEADING_WIDTH, WEB_HEADING_SP, fontScale) }

    Box(Modifier.fillMaxSize().semantics { isTraversalGroup = true }) {
        Text(
            text = headingText,
            modifier =
                Modifier
                    .offset(x = side, y = metrics.dp(WEB_HEADING_TOP))
                    .width(metrics.dp(WEB_HEADING_WIDTH))
                    .semantics {
                        heading()
                        traversalIndex = HEADING_ORDER
                    },
            color = look.ink,
            fontFamily = titleFamily,
            fontWeight = FontWeight.Bold,
            fontSize = (headingSp * metrics.scale).sp,
            lineHeight = (headingSp * WEB_HEADING_LINE * metrics.scale).sp,
            letterSpacing = (-0.04).em,
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Ellipsis,
        )
        Box(
            Modifier
                .offset(y = metrics.dp(heroTop))
                .fillMaxWidth()
                .height(metrics.dp(WEB_SCENE_HEIGHT))
                .webSceneTilt(sceneTop, heroTop, scroll, animationsOn, metrics)
                .semantics {
                    isTraversalGroup = true
                    traversalIndex = SCENE_ORDER
                },
        ) {
            HomeBWebHero(
                artist = heroArtist,
                card = ui.card,
                presentation = presentation,
                look = look,
                metrics = metrics,
                fontScale = fontScale,
                pxPerDesign = pxPerDesign,
                animationsOn = animationsOn,
                waiting = moving || ui.phase == ClipPhase.LOADING,
                line = panelLine,
                taps = taps,
                traversalBase = 0f,
            )
            Text(
                text = similar,
                modifier =
                    Modifier
                        .offset(x = metrics.dp(factLayout.box.left), y = metrics.dp(factLayout.box.top - heroTop))
                        .width(metrics.dp(factLayout.box.width))
                        .semantics { traversalIndex = 5f },
                color = look.inkSoft,
                fontFamily = family,
                fontWeight = FontWeight.Medium,
                fontSize = (factLayout.sp * metrics.scale).sp,
                lineHeight = (factLayout.sp * WEB_FACT_LINE * metrics.scale).sp,
                letterSpacing = 0.01.em,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Clip,
            )
            motions
                .sortedWith(compareBy<SuggestionMotion> { if (it.fading) 0 else 1 }.thenBy { it.targetIndex })
                .forEach { motion ->
                    val artist = motion.artist ?: return@forEach
                    key(motion.artistId) {
                        HomeBWebSuggestionPanel(
                            artist = artist,
                            rect = motion.currentBox(),
                            contentWidth = motion.contentWidth,
                            contentHeight = motion.contentHeight,
                            coverSize = motion.coverSize,
                            dark = motion.dark,
                            alpha = motion.alpha.value,
                            fading = motion.fading,
                            heroTop = heroTop,
                            centreName = centreName,
                            look = look,
                            metrics = metrics,
                            fontScale = fontScale,
                            pxPerDesign = pxPerDesign,
                            animationsOn = animationsOn,
                            traversalIndex = 6f + motion.targetIndex,
                            onClick = { tappedArtist -> tap(tappedArtist, centre = false) },
                        )
                    }
                }
        }
        Box(
            Modifier.fillMaxSize().semantics {
                isTraversalGroup = true
                traversalIndex = TRAIL_ORDER
            },
        ) {
            HomeBWebTrail(ui.trail, look, metrics, animationsOn, fontScale, pxPerDesign, headingShift, taps.onTrail)
        }
    }
}

/** The scene tilt of style B, around the scene's middle; zero when the phone's animations are off. */
private fun Modifier.webSceneTilt(
    sceneTop: Float,
    heroTop: Float,
    scroll: () -> Float,
    animationsOn: Boolean,
    metrics: HomeBMetrics,
): Modifier =
    graphicsLayer {
        rotationX = sceneTiltX(sceneTop + heroTop, WEB_SCENE_HEIGHT, scroll(), animationsOn)
        cameraDistance = (WEB_PERSPECTIVE / FLOATING_CAMERA_UNIT) * metrics.scale * density
        transformOrigin = TransformOrigin(0.5f, 0.5f)
    }

/**
 * The suggestion panels of the web. The first set is simply there; after that a panel moves to its new place, a new
 * one grows from the big panel's middle, and one that is gone fades where it is and is then dropped.
 */
@Composable
private fun rememberSuggestionMotions(
    targets: List<SuggestionTarget>,
    artists: Map<String, ArtistItem>,
    animationsOn: Boolean,
    heroTop: Float,
): List<SuggestionMotion> {
    val motions =
        remember {
            targets.mapTo(mutableStateListOf()) { target ->
                SuggestionMotion(target.artistId, artists[target.artistId], target.box, target.coverSize, target.dark, 1f, target.index)
            }
        }
    LaunchedEffect(targets, animationsOn, heroTop) {
        val wanted = targets.associateBy { it.artistId }
        for (motion in motions.toList()) {
            if (motion.artistId in wanted) continue
            launch {
                motion.fading = true
                if (animationsOn) motion.alpha.animateTo(0f, tween(FADE_MS, easing = FadeEasing)) else motion.alpha.snapTo(0f)
                if (motion.fading) motions.remove(motion)
            }
        }
        for (target in targets) {
            val known = motions.firstOrNull { it.artistId == target.artistId }
            val motion =
                known ?: SuggestionMotion(
                    target.artistId,
                    artists[target.artistId],
                    enterBox(target.box, heroTop),
                    target.coverSize,
                    target.dark,
                    0f,
                    target.index,
                ).also { motions += it }
            motion.coverSize = target.coverSize
            motion.dark = target.dark
            motion.targetIndex = target.index
            motion.contentWidth = target.box.width
            motion.contentHeight = target.box.height
            motion.fading = false
            launch { motion.moveTo(target.box, animationsOn) }
        }
    }
    return motions
}

/** Where a panel that is new to the web starts: small, at the big panel's middle. */
private fun enterBox(
    target: WebBox,
    heroTop: Float,
): WebBox {
    val width = target.width * ENTER_SCALE
    val height = target.height * ENTER_SCALE
    val hero = WebHeroBox.copy(top = heroTop)
    return WebBox(
        left = hero.left + (hero.width - width) / 2f,
        top = hero.top + (hero.height - height) / 2f,
        width = width,
        height = height,
    )
}

/** Every artist the web can put in its middle: the current web and everyone on the trail. */
internal fun webKnownArtists(
    stop: WebStop,
    trail: List<TrailArtist>,
): Map<String, ArtistItem> {
    val out = HashMap<String, ArtistItem>()
    out[stop.centre.id] = stop.centre
    stop.around.forEach { out.putIfAbsent(it.id, it) }
    trail.forEach { artist -> out.putIfAbsent(artist.id, ArtistItem(artist.id, artist.name, artist.pictureUrl)) }
    return out
}

/** Moves and fades [this] to [target]; with animations off it is simply there. */
private suspend fun SuggestionMotion.moveTo(
    target: WebBox,
    animate: Boolean,
) {
    if (!animate) {
        left.snapTo(target.left)
        top.snapTo(target.top)
        width.snapTo(target.width)
        height.snapTo(target.height)
        alpha.snapTo(1f)
        return
    }
    coroutineScope {
        launch { alpha.animateTo(1f, tween(FADE_MS)) }
        launch { left.animateTo(target.left, tween(MOVE_MS, easing = MoveEasing)) }
        launch { top.animateTo(target.top, tween(MOVE_MS, easing = MoveEasing)) }
        launch { width.animateTo(target.width, tween(MOVE_MS, easing = MoveEasing)) }
        launch { height.animateTo(target.height, tween(MOVE_MS, easing = MoveEasing)) }
    }
}
