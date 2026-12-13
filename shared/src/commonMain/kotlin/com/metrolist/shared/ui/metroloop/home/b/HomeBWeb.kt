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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import com.metrolist.shared.generated.resources.Res
import com.metrolist.shared.generated.resources.metroloop_homeb_web_heading
import com.metrolist.shared.generated.resources.metroloop_homeb_web_hear_similar
import com.metrolist.shared.generated.resources.metroloop_homeb_web_help
import com.metrolist.shared.generated.resources.metroloop_homeb_web_like
import com.metrolist.shared.generated.resources.metroloop_homeb_web_open_artist
import com.metrolist.shared.generated.resources.metroloop_homeb_web_open_fact
import com.metrolist.shared.generated.resources.metroloop_homeb_web_play_most
import com.metrolist.shared.generated.resources.metroloop_homeb_web_similar
import com.metrolist.shared.model.ArtistItem
import com.metrolist.shared.ui.metroloop.home.HomeLook
import com.metrolist.shared.ui.metroloop.home.homeFontFamily
import com.metrolist.shared.ui.metroloop.home.picks.HomePicksState
import com.metrolist.shared.ui.metroloop.home.picks.WebMoveResult
import com.metrolist.shared.ui.metroloop.home.picks.WebStop
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.stringResource
import kotlin.math.roundToInt

// Design units, from the round 17 mockup: heading, help and the scene.
private const val SIDE = 24f
private const val HEADING_TOP = 54f
private const val HELP_TOP = 92f

/** Text on the panels: the mockup's fixed panel ink, because style B's panels are light in every theme. */
private val PanelInk = Color(0xFF141517)
private val PanelInkSoft = Color(0xA3141517)
private val PanelDarkInk = Color(0xFFF1F1EF)
private val PanelDarkInkSoft = Color(0xB0F1F1EF)

private const val HERO_FACT_SP = 13f
private const val SMALL_FACT_SP = 12.5f

/** A panel that is new to the web grows from the big panel's middle at this size. */
private const val ENTER_SCALE = 0.2f
private const val MOVE_MS = 500
private const val FADE_MS = 300
private const val PRESS_MS = 120
private const val PRESS_SCALE = 0.98f

/** A panel narrower than this shows the short fact, as the mockup does below 130. */
private const val SHORT_FACT_WIDTH = 130f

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

/** The panels of [stop] in reading order: the big one, then the five around it. */
private fun floatingTargets(stop: WebStop): List<FloatingTarget> =
    webNodes(stop).mapIndexed { index, node ->
        val centre = index == 0
        FloatingTarget(
            artistId = node.artistId,
            centre = centre,
            place = floatingPlace(index),
            dark = !centre && (index - 1) % 2 == 1,
        )
    }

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
    val shown = remember(stop) { floatingTargets(stop) }
    val artists = remember(stop) { (listOf(stop.centre) + stop.around).associateBy { it.id } }
    // The cover just tapped, until the new web arrives (a new stop starts this over) or the move ends without moving.
    var tapped by remember(stop) { mutableStateOf<String?>(null) }
    var active by remember { mutableStateOf(true) }
    DisposableEffect(Unit) { onDispose { active = false } }
    val targets = tapped?.let { optimisticFloatingTargets(shown, it) } ?: shown
    val animationsOn = LocalHomeBAnimations.current
    val motions = rememberFloatingMotions(targets, artists, animationsOn)
    val centreId = targets.firstOrNull { it.centre }?.artistId
    val centreName = centreId?.let { artists[it]?.title } ?: stop.centre.title
    val density = LocalDensity.current
    val pxPerDesign = density.density * metrics.scale
    val fontScale = density.fontScale
    val heading = stringResource(Res.string.metroloop_homeb_web_heading)
    val help = stringResource(Res.string.metroloop_homeb_web_help)
    val playMost = stringResource(Res.string.metroloop_homeb_web_play_most)
    val similar = stringResource(Res.string.metroloop_homeb_web_similar, centreName)
    val like = stringResource(Res.string.metroloop_homeb_web_like, centreName)
    val side = metrics.dp(SIDE)

    // The fact under each name. The big panel says the mockup's "You play them most" only for the first stop; the five
    // around it say what they are: similar to where the owner is. A narrow panel gets the short form.
    val facts =
        buildMap {
            targets.forEach { target ->
                if (target.centre) {
                    if (tapped == null && state.visited.isEmpty()) put(target.artistId, playMost)
                } else {
                    put(target.artistId, if (target.place.width < SHORT_FACT_WIDTH) like else similar)
                }
            }
        }

    Box(Modifier.fillMaxSize()) {
        Text(
            text = heading,
            modifier =
                Modifier
                    .offset(x = side, y = metrics.dp(HEADING_TOP))
                    .width(metrics.dp(FLOATING_ORIGIN_X * 2f - SIDE * 2f)),
            color = look.ink,
            fontFamily = homeFontFamily(),
            fontWeight = FontWeight.Bold,
            fontSize = 24.sp,
            letterSpacing = (-0.04).em,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Text(
            text = help,
            modifier =
                Modifier
                    .offset(x = side, y = metrics.dp(HELP_TOP))
                    .width(metrics.dp(FLOATING_ORIGIN_X * 2f - SIDE * 2f)),
            color = look.inkSoft,
            fontFamily = homeFontFamily(),
            fontWeight = FontWeight.Normal,
            fontSize = 15.sp,
            lineHeight = 1.3.em,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Box(
            Modifier
                .offset(y = metrics.dp(FLOATING_SCENE_TOP))
                .fillMaxWidth()
                .height(metrics.dp(FLOATING_SCENE_HEIGHT))
                .podcastSceneTilt(sceneTop + FLOATING_SCENE_TOP, FLOATING_SCENE_HEIGHT, scroll, animationsOn, metrics),
        ) {
            // Back to front, so the panel at the greatest depth is drawn over the others.
            motions.sortedBy { it.targetDepth }.forEach { motion ->
                key(motion.artistId) {
                    FloatingPanelView(
                        motion = motion,
                        centre = motion.artistId == centreId,
                        fact = facts[motion.artistId],
                        centreName = centreName,
                        look = look,
                        metrics = metrics,
                        pxPerDesign = pxPerDesign,
                        fontScale = fontScale,
                        animationsOn = animationsOn,
                    ) { artist ->
                        if (motion.artistId == centreId) {
                            actions.openArtist(artist.id)
                        } else if (tapped == null) {
                            tapped = artist.id
                            // If the web has not moved when this ends, the panels go back; if the artist has no similar
                            // artists, open that artist's page instead of leaving a dead-end web.
                            actions.goTo(artist) { result ->
                                tapped = null
                                if (active && result == WebMoveResult.NO_SIMILAR) {
                                    actions.openArtist(artist.id)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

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
    onTap: (ArtistItem) -> Unit,
) {
    val artist = motion.artist ?: return
    val place = motion.currentPlace()
    val content = floatingContent(place, artist.title, fact, fontScale, centre)
    val dark = !centre && motion.dark
    val label =
        if (centre) {
            if (fact == null) {
                stringResource(Res.string.metroloop_homeb_web_open_artist, artist.title)
            } else {
                stringResource(Res.string.metroloop_homeb_web_open_fact, artist.title, fact)
            }
        } else {
            stringResource(Res.string.metroloop_homeb_web_hear_similar, artist.title, centreName)
        }
    val source = remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    val press by animateFloatAsState(
        targetValue = if (pressed) PRESS_SCALE else 1f,
        animationSpec = if (animationsOn) tween(PRESS_MS) else snap(),
        label = "webPanelPress",
    )
    val nameSize = content.nameSp
    val factSize = if (centre) HERO_FACT_SP else SMALL_FACT_SP
    var loadFailed by remember(artist.thumbnail) { mutableStateOf(false) }
    val noPicture = artist.thumbnail.isNullOrBlank() || loadFailed
    val coverSize = metrics.dp(content.cover.width)

    Box(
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
            }.clickable(
                interactionSource = source,
                indication = null,
                role = Role.Button,
                onClick = { onTap(artist) },
            ).semantics(mergeDescendants = true) {
                contentDescription = label
                role = Role.Button
            },
    ) {
        Box(
            Modifier
                .fillMaxSize()
                .graphicsLayer {
                    scaleX = press
                    scaleY = press
                }.homeBPanel(look, dark = dark)
                .clip(PanelShape),
        ) {
            PanelCover(
                artist = artist,
                look = look,
                missing = noPicture,
                size = coverSize,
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
                color = if (dark) PanelDarkInk else PanelInk,
                fontFamily = homeFontFamily(),
                fontWeight = FontWeight.Bold,
                fontSize = nameSize.sp,
                lineHeight = (nameSize * 0.94f).sp,
                letterSpacing = (-0.05).em,
                maxLines = content.nameLines.coerceAtLeast(1),
                overflow = TextOverflow.Ellipsis,
            )
            if (fact != null && content.fact != null) {
                Text(
                    text = fact,
                    modifier =
                        Modifier
                            .offset(x = metrics.dp(content.fact.left), y = metrics.dp(content.fact.top))
                            .width(metrics.dp(content.fact.width))
                            .clearAndSetSemantics { },
                    color = if (dark) PanelDarkInkSoft else PanelInkSoft,
                    fontFamily = homeFontFamily(),
                    fontWeight = FontWeight.Medium,
                    fontSize = factSize.sp,
                    lineHeight = (factSize * 1.3f).sp,
                    maxLines = content.factLines,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

/** The cover at the panel's bottom right; a picture is loaded at the size it is drawn. */
@Composable
private fun PanelCover(
    artist: ArtistItem,
    look: HomeLook,
    missing: Boolean,
    size: Dp,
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
                onError = onError,
            )
        }
    }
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
                if (animationsOn) motion.alpha.animateTo(0f, tween(FADE_MS, easing = FadeEasing)) else motion.alpha.snapTo(0f)
                motions.remove(motion)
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
