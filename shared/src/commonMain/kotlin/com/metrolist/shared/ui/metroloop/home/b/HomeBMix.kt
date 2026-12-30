/*
 * MetroLoop (Metrolist fork), GPL-3.0.
 * T50: Your Mix in style B, in three looks (Names, Floating panels, Cubes). Every cover is one moving object that
 * travels to its slot (see [mixSlots]); the title, the info panel and the red play button are fixed parts on two rigs
 * that lean with the scroll.
 */

package com.metrolist.shared.ui.metroloop.home.b

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.EaseOut
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlurEffect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import coil3.compose.AsyncImagePainter
import coil3.compose.LocalPlatformContext
import coil3.compose.rememberAsyncImagePainter
import coil3.request.ImageRequest
import coil3.size.Size
import com.metrolist.shared.generated.resources.Res
import com.metrolist.shared.generated.resources.metroloop_home_mix_starter
import com.metrolist.shared.generated.resources.metroloop_homeb_mix_getting_ready
import com.metrolist.shared.generated.resources.metroloop_homeb_mix_lead_this
import com.metrolist.shared.generated.resources.metroloop_homeb_mix_led_by
import com.metrolist.shared.generated.resources.metroloop_homeb_mix_new_to_you_count
import com.metrolist.shared.generated.resources.metroloop_homeb_mix_play
import com.metrolist.shared.generated.resources.metroloop_homeb_mix_see_songs
import com.metrolist.shared.generated.resources.metroloop_picks_mix
import com.metrolist.shared.settings.HomeCubeSides
import com.metrolist.shared.settings.HomeMixLook
import com.metrolist.shared.settings.HomeStyle
import com.metrolist.shared.ui.icons.MetrolistIcons
import com.metrolist.shared.ui.metroloop.home.HomeLook
import com.metrolist.shared.ui.metroloop.home.MixCoverPainter
import com.metrolist.shared.ui.metroloop.home.SIDEWAYS_FIXED_HEIGHT
import com.metrolist.shared.ui.metroloop.home.SIDEWAYS_FIXED_WIDTH
import com.metrolist.shared.ui.metroloop.home.homeFontFamily
import com.metrolist.shared.ui.metroloop.home.homeTitleFamily
import com.metrolist.shared.ui.metroloop.home.mixCoverUrl
import com.metrolist.shared.ui.metroloop.home.mixStartIndex
import com.metrolist.shared.ui.metroloop.home.mixStarterSongs
import com.metrolist.shared.ui.metroloop.home.picks.HomePicksState
import com.metrolist.shared.ui.metroloop.home.picks.KnownArtist
import com.metrolist.shared.ui.metroloop.home.rememberMixCoverContent
import com.metrolist.shared.ui.metroloop.home.sidewaysFixedSp
import com.metrolist.shared.ui.metroloop.home.sidewaysTextFactor
import com.metrolist.shared.ui.metroloop.home.sidewaysTouch
import com.metrolist.shared.ui.metroloop.home.starterCover
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource
import kotlin.math.roundToInt

private const val MIX_WIDTH = 392f
private const val MIX_HEIGHT = 692f
private const val RIG_ORIGIN_Y = 328f
private const val PERSPECTIVE = 900f
private const val MOVE_MS = 360
private const val FADE_MS = 250
private const val MAX_LEADERS = 9
private const val BLUR_DP = 2.5f
private const val BACK_SATURATION = 0.85f
private const val CUBE_TILT_X = -8f
private const val CAMERA_UNIT = 72f
private const val REVERT_AFTER_MS = 15_000L

/** T138: the wheel's own scale sideways, and where it stands. Its middle row is beside the leader's cover. */
private const val SIDEWAYS_WHEEL_SCALE = 0.62f
private const val SIDEWAYS_WHEEL_LEFT = 229f
private const val SIDEWAYS_WHEEL_TOP = 82f
private const val SIDEWAYS_WHEEL_WIDTH = 153f
private const val SIDEWAYS_WHEEL_PAD = 12f

/** T138: what stands elsewhere, or is smaller, when the phone is held sideways. Design units and sp. */
internal data class MixBPose(
    val width: Float,
    val height: Float,
    val titleLeft: Float,
    val titleTop: Float,
    val ledLeft: Float,
    val ledTop: Float,
    val ledSp: Float,
    /** The line height of "Led by", or 0 to leave it to the theme. */
    val ledLine: Float,
    val ledWidth: Float,
    val titleFixed: Boolean,
    val infoLeft: Float,
    val infoTop: Float,
    val infoWidth: Float,
    val infoHeight: Float,
    val infoPadX: Float,
    val infoPadY: Float,
    val infoSp: Float,
    val infoGrow: Float,
    val infoNewLeft: Float,
    val infoNewTop: Float,
    val playLeft: Float,
    val playTop: Float,
    val playSize: Float,
    val playIcon: Float,
    /** T146: how big the play button's touch area may get; 0 leaves it as drawn. */
    val playTouchMost: Float = 0f,
)

private val MixBUpright =
    MixBPose(
        width = MIX_WIDTH,
        height = MIX_HEIGHT,
        titleLeft = 23.7f,
        titleTop = 105.4f,
        ledLeft = 22f,
        ledTop = 160f,
        ledSp = 16f,
        ledLine = 0f,
        ledWidth = MIX_WIDTH - 44f,
        titleFixed = false,
        infoLeft = 240f,
        infoTop = 374f,
        infoWidth = 142.3f,
        infoHeight = 90f,
        infoPadX = 14f,
        infoPadY = 12f,
        infoSp = 40f,
        infoGrow = 0f,
        infoNewLeft = 56f,
        infoNewTop = 3f,
        playLeft = 18.1f,
        playTop = 364.4f,
        playSize = 102.9f,
        playIcon = 44f,
    )

internal val MixBSideways =
    MixBPose(
        width = SIDEWAYS_FIXED_WIDTH,
        height = SIDEWAYS_FIXED_HEIGHT,
        titleLeft = 18f,
        titleTop = 16f,
        ledLeft = 20f,
        ledTop = 71f,
        ledSp = 14f,
        ledLine = 17.5f,
        ledWidth = 340f, // the line ends before the round buttons, see MixTitle
        titleFixed = true,
        infoLeft = 206f,
        infoTop = 252f,
        infoWidth = 146f,
        infoHeight = 70f,
        infoPadX = 12f,
        infoPadY = 8f,
        infoSp = 34f,
        infoGrow = 52f,
        infoNewLeft = 50f,
        infoNewTop = 2f,
        playLeft = 12f,
        playTop = 262f,
        playSize = 66f,
        playIcon = 30f,
        playTouchMost = 84f, // from the button's middle to the mini player, and to the panel beside it
    )

/**
 * T146: with Floating panels and Cubes the front covers stand at the column's right, below the round buttons, so the panel moves
 * left of them.
 */
internal val MixBSidewaysFronts = MixBSideways.copy(infoLeft = 90f)

/** The title's size in sp, which is also its line height. */
internal const val MIX_B_TITLE_SP = 52f

/** T138: how much the info panel grows upwards at [textFactor] ([sidewaysTextFactor]). */
internal fun MixBPose.infoGrowth(textFactor: Float): Float = infoGrow * maxOf(0f, textFactor - 1f)

private val MoveEasing = CubicBezierEasing(0.22f, 0.8f, 0.26f, 1f)
private val PanelInk = Color(0xFF141517)

@Composable
fun HomeBMix(
    state: HomePicksState,
    look: HomeLook,
    metrics: HomeBMetrics,
    sceneTop: Float,
    scroll: () -> Float,
    actions: HomeBActions,
    mixLook: HomeMixLook,
    cubeSides: HomeCubeSides,
    titleEnd: Float? = null, // MetroLoop: T138, T146 set on a phone held sideways: how far the title may reach, in design units
) {
    val sideways = titleEnd != null
    val pose =
        when {
            !sideways -> MixBUpright
            mixLook == HomeMixLook.NAMES -> MixBSideways
            else -> MixBSidewaysFronts
        }
    val mix = state.mix
    // Before any artist can lead, the covers are songs of YouTube's own list.
    val starters = remember(state.leaders, mix) { mixStarterSongs(state, MAX_LEADERS) }
    val starter = starters.isNotEmpty()
    val leaders = remember(state.leaders, starters) { state.leaders.take(MAX_LEADERS).ifEmpty { starters.map { it.starterCover() } } }
    // The part is drawn from the leaders alone; only the counts and the play button wait for the mix.
    if (leaders.isEmpty() && mix == null) return
    val count = leaders.size
    val density = LocalDensity.current
    val ppu = density.density * metrics.scale
    val camera = (PERSPECTIVE / CAMERA_UNIT) * metrics.scale * density.density
    val animationsOn = LocalHomeBAnimations.current

    var selected by remember(leaders) { mutableIntStateOf(leaders.indexOfFirst { it.id == mix?.leaderId }.coerceAtLeast(0)) }
    var order by remember(leaders, mixLook) { mutableStateOf(nextOrder((0 until count).toList(), selected)) }
    // The leader last asked for (or the mix's own before anything was asked).
    var requested by remember(leaders) { mutableStateOf(mix?.leaderId) }
    val leaderIndex = if (mixLook == HomeMixLook.NAMES) selected else order.firstOrNull() ?: 0
    val leader = leaders.getOrNull(leaderIndex)
    val slots =
        remember(mixLook, count, leaderIndex, order, sideways) {
            if (sideways) mixSidewaysSlots(mixLook, count, leaderIndex, order) else mixSlots(mixLook, count, leaderIndex, order)
        }
    val counts = mixCounts(leader?.id?.takeUnless { starter } ?: mix?.leaderId.orEmpty(), mix, state.mixSettled)

    fun lead(index: Int) {
        if (starter) return
        val id = leaders[index].id
        if (id != requested) {
            requested = id
            actions.lead(id)
        }
    }

    val wheelState = remember(leaders) { LazyListState(firstVisibleItemIndex = selected) }
    val wheelScope = rememberCoroutineScope()

    // Follow the mix: take its leader when nothing was asked yet, and go back to it when asking failed.
    val target = mixFollowTarget(requested, mix?.leaderId, state.loading)
    LaunchedEffect(target, requested) {
        if (target == null) return@LaunchedEffect
        if (requested != null) delay(REVERT_AFTER_MS)
        val index = leaders.indexOfFirst { it.id == target }
        requested = target
        if (index >= 0) {
            selected = index
            if (mixLook == HomeMixLook.NAMES) wheelState.animateScrollToItem(index) else order = nextOrder(order, index)
        }
    }

    // Both rigs lean together with the scroll, easing 250 ms behind it.
    val tilt = remember { Animatable(0f) }
    LaunchedEffect(sceneTop, animationsOn, sideways) {
        snapshotFlow { if (sideways) 0f else sceneTiltX(sceneTop, MIX_HEIGHT, scroll(), animationsOn) }.collectLatest {
            if (animationsOn) tilt.animateTo(it, tween(FADE_MS, easing = EaseOut)) else tilt.snapTo(0f)
        }
    }
    val rigModifier =
        Modifier
            .size(metrics.dp(pose.width), metrics.dp(pose.height))
            .graphicsLayer {
                rotationX = tilt.value
                cameraDistance = camera
                transformOrigin = TransformOrigin(0.5f, RIG_ORIGIN_Y / MIX_HEIGHT)
            }

    // Cover rig: title, who leads, wheel, covers.
    Box(rigModifier) {
        // Sideways the wheel stands beside the cover and names the leader, so only the other looks need the line.
        MixTitle(look, metrics, pose, leader.takeIf { !sideways || starter || mixLook != HomeMixLook.NAMES }, starter, titleEnd)
        if (mixLook == HomeMixLook.NAMES && leaders.isNotEmpty()) {
            val names = remember(leaders) { leaders.map { it.name } }
            MixWheel(
                names = names,
                look = look,
                metrics = if (sideways) HomeBMetrics(metrics.scale * SIDEWAYS_WHEEL_SCALE) else metrics,
                state = wheelState,
                onNearest = { selected = it },
                onSettled = { lead(it) },
                onTap = { index -> wheelScope.launch { wheelState.animateScrollToItem(index) } },
                modifier =
                    if (sideways) {
                        Modifier.offset(metrics.dp(SIDEWAYS_WHEEL_LEFT), metrics.dp(SIDEWAYS_WHEEL_TOP))
                    } else {
                        Modifier.offset(metrics.dp(WHEEL_LEFT), metrics.dp(WHEEL_TOP))
                    },
                width = if (sideways) SIDEWAYS_WHEEL_WIDTH / SIDEWAYS_WHEEL_SCALE else WHEEL_WIDTH,
                pad = if (sideways) SIDEWAYS_WHEEL_PAD / SIDEWAYS_WHEEL_SCALE else WHEEL_NAME_PAD,
                maxSp = if (sideways) 20f else WHEEL_NAME_MAX_SP,
                minSp = if (sideways) 14f else WHEEL_NAME_MIN_SP,
            )
            Box(
                Modifier
                    .then(
                        if (sideways) {
                            Modifier.offset(metrics.dp(230f), metrics.dp(132f)).size(metrics.dp(4f), metrics.dp(29f))
                        } else {
                            Modifier.offset(metrics.dp(22f), metrics.dp(554f)).size(metrics.dp(5f), metrics.dp(38f))
                        },
                    ).background(look.accent),
            )
        }
        leaders.forEachIndexed { index, artist ->
            val slot = slots[index]
            val position = if (mixLook == HomeMixLook.NAMES) -1 else order.indexOf(index)
            val front = position in 1..MIX_FRONT_COUNT
            val isLead = index == leaderIndex
            key(artist.id) {
                MixCover(
                    artist = artist,
                    slot = slot,
                    look = look,
                    metrics = metrics,
                    front = front,
                    mixLook = mixLook,
                    cubeSides = cubeSides,
                    back = !front && !isLead,
                    labelWidth = if (sideways) MIX_SIDEWAYS_LABEL_WIDTH else LABEL_WIDTH,
                    sideways = sideways,
                    onTap =
                        if (!slot.shown) {
                            null
                        } else if (isLead) {
                            null
                        } else if (mixLook == HomeMixLook.NAMES) {
                            { wheelScope.launch { wheelState.animateScrollToItem(index) } }
                        } else {
                            {
                                order = nextOrder(order, index)
                                selected = index
                                lead(index)
                            }
                        },
                )
            }
        }
    }

    // Button rig: the info panel and the red play button, above everything.
    Box(rigModifier) {
        MixInfoPanel(look, metrics, pose, counts, leader?.name.orEmpty(), onSeeSongs = { mix?.let(actions.seeSongs) })
        MixPlayButton(look, metrics, pose, enabled = counts != null, leaderName = leader?.name.orEmpty()) {
            mix?.let { actions.playSongs(it.songs, mixStartIndex(it.songs, leader?.id)) }
        }
    }
}

@Composable
private fun MixTitle(
    look: HomeLook,
    metrics: HomeBMetrics,
    pose: MixBPose,
    leader: KnownArtist?,
    starter: Boolean,
    titleEnd: Float?,
) {
    val font = homeFontFamily()
    val titleFamily = homeTitleFamily(HomeStyle.HOME_B)
    // MetroLoop: T138 sideways the line under the title is close below it, so there the title does not follow the text size.
    val fixed = pose.titleFixed && leader != null
    val textFactor = sidewaysTextFactor(LocalDensity.current.fontScale, metrics.scale)
    val drawnSp = if (fixed) sidewaysFixedSp(MIX_B_TITLE_SP, textFactor) else MIX_B_TITLE_SP
    val title = stringResource(Res.string.metroloop_picks_mix)
    // MetroLoop: T146 sideways the round buttons stand at the end of this line, so the title gets smaller before it meets them.
    val titleSp =
        if (titleEnd == null) {
            drawnSp
        } else {
            val room = metrics.px((titleEnd - pose.titleLeft).coerceAtLeast(0f))
            rememberFittedSp(title, drawnSp, 16f, room, metrics.px(MIX_B_TITLE_SP * 1.3f), 1, 1f, -0.06f)
        }
    val ledWidth = if (titleEnd == null) pose.ledWidth else minOf(pose.ledWidth, titleEnd - pose.ledLeft).coerceAtLeast(0f)
    Text(
        title,
        modifier = Modifier.offset(metrics.dp(pose.titleLeft), metrics.dp(pose.titleTop)),
        color = look.ink,
        fontFamily = titleFamily,
        fontWeight = FontWeight.Bold,
        fontSize = titleSp.sp,
        lineHeight = titleSp.sp,
        letterSpacing = (-0.06).em,
        maxLines = 1,
        softWrap = false,
    )
    if (leader == null) return
    Text(
        if (starter) {
            stringResource(Res.string.metroloop_home_mix_starter)
        } else {
            stringResource(Res.string.metroloop_homeb_mix_led_by, leader.name)
        },
        modifier = Modifier.offset(metrics.dp(pose.ledLeft), metrics.dp(pose.ledTop)).width(metrics.dp(ledWidth)),
        color = look.inkSoft,
        fontFamily = font,
        fontWeight = FontWeight.Normal,
        fontSize = pose.ledSp.sp,
        lineHeight = if (pose.ledLine > 0f) pose.ledLine.sp else TextUnit.Unspecified,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
    )
}

@Composable
private fun MixInfoPanel(
    look: HomeLook,
    metrics: HomeBMetrics,
    pose: MixBPose,
    counts: Pair<Int, Int>?,
    leaderName: String,
    onSeeSongs: () -> Unit,
) {
    val font = homeFontFamily()
    val titleFamily = homeTitleFamily(HomeStyle.HOME_B)
    // MetroLoop: T138 the lower sideways panel grows upwards with the phone's text size; the big number stays as drawn.
    val textFactor = sidewaysTextFactor(LocalDensity.current.fontScale, metrics.scale)
    val numberSp = if (pose.infoGrow > 0f) sidewaysFixedSp(pose.infoSp, textFactor) else pose.infoSp
    val grow = pose.infoGrowth(textFactor)
    Box(
        Modifier
            .offset(metrics.dp(pose.infoLeft), metrics.dp(pose.infoTop - grow))
            .size(metrics.dp(pose.infoWidth), metrics.dp(pose.infoHeight + grow))
            .homeBPanel(look, highlight = false)
            .padding(horizontal = metrics.dp(pose.infoPadX), vertical = metrics.dp(pose.infoPadY)),
    ) {
        if (counts == null) {
            // The mix is not ready: one sentence that shrinks, then ends in an ellipsis, so it never leaves the panel.
            Text(
                stringResource(Res.string.metroloop_homeb_mix_getting_ready, leaderName),
                modifier = Modifier.fillMaxSize(),
                color = look.inkSoft,
                fontFamily = font,
                fontWeight = FontWeight.Medium,
                autoSize = TextAutoSize.StepBased(minFontSize = 9.sp, maxFontSize = 14.sp, stepSize = 0.5.sp),
                maxLines = 3,
                overflow = TextOverflow.Ellipsis,
            )
            return@Box
        }
        Text(
            counts.first.toString(),
            color = PanelInk,
            fontFamily = titleFamily,
            fontWeight = FontWeight.Bold,
            fontSize = numberSp.sp,
            lineHeight = numberSp.sp,
            letterSpacing = (-0.05).em,
            maxLines = 1,
        )
        Text(
            pluralStringResource(Res.plurals.metroloop_homeb_mix_new_to_you_count, counts.second, counts.second),
            modifier = Modifier.offset(metrics.dp(pose.infoNewLeft), metrics.dp(pose.infoNewTop)),
            color = PanelInk,
            fontFamily = font,
            fontWeight = FontWeight.Normal,
            fontSize = 13.sp,
            lineHeight = 15.6.sp,
            maxLines = 2,
        )
        Text(
            stringResource(Res.string.metroloop_homeb_mix_see_songs),
            modifier =
                Modifier
                    .align(Alignment.BottomStart)
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        role = Role.Button,
                        onClick = onSeeSongs,
                    ),
            color = PanelInk,
            fontFamily = font,
            fontWeight = FontWeight.Medium,
            fontSize = 13.sp,
            textDecoration = TextDecoration.Underline,
            maxLines = 1,
        )
    }
}

@Composable
private fun MixPlayButton(
    look: HomeLook,
    metrics: HomeBMetrics,
    pose: MixBPose,
    enabled: Boolean,
    leaderName: String,
    onPlay: () -> Unit,
) {
    val label =
        if (enabled) {
            stringResource(Res.string.metroloop_homeb_mix_play)
        } else {
            stringResource(Res.string.metroloop_homeb_mix_getting_ready, leaderName)
        }
    // MetroLoop: T146 sideways the touch area may be bigger than the button; upright they are the same.
    val touch = sidewaysTouch(pose.playSize, metrics.scale, pose.playTouchMost)
    val out = (touch - pose.playSize) / 2f
    Box(
        Modifier
            .offset(metrics.dp(pose.playLeft - out), metrics.dp(pose.playTop - out))
            .size(metrics.dp(touch))
            .clickable(
                enabled = enabled,
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                role = Role.Button,
                onClick = onPlay,
            ).semantics { contentDescription = label }
            .padding(metrics.dp(out))
            .graphicsLayer { alpha = if (enabled) 1f else 0.4f }
            .homeBPanel(look, highlight = false)
            .background(look.accent, RoundedCornerShape(2.dp)),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            MetrolistIcons.Filled.PlayArrow,
            contentDescription = null,
            tint = look.onAccent,
            modifier = Modifier.size(metrics.dp(pose.playIcon)),
        )
    }
}

/** One cover's position, size and turn: the numbers it travels with, shared by the cover and its label. */
private class CoverMotion(
    slot: CoverSlot,
) {
    val x = Animatable(slot.x)
    val y = Animatable(slot.y)
    val extent = Animatable(slot.size)
    val turn = Animatable(slot.rotateY)

    suspend fun moveTo(
        slot: CoverSlot,
        animate: Boolean,
    ) {
        if (animate) {
            val spec = tween<Float>(MOVE_MS, easing = MoveEasing)
            coroutineScope {
                launch { x.animateTo(slot.x, spec) }
                launch { y.animateTo(slot.y, spec) }
                launch { extent.animateTo(slot.size, spec) }
                launch { turn.animateTo(slot.rotateY, spec) }
            }
        } else {
            x.snapTo(slot.x)
            y.snapTo(slot.y)
            extent.snapTo(slot.size)
            turn.snapTo(slot.rotateY)
        }
    }
}

private val CoverShape = RoundedCornerShape(2.dp)

/** One artist's cover, and in Floating panels and Cubes its name label when it is a front one; both travel together. */
@Composable
private fun MixCover(
    artist: KnownArtist,
    slot: CoverSlot,
    look: HomeLook,
    metrics: HomeBMetrics,
    front: Boolean,
    mixLook: HomeMixLook,
    cubeSides: HomeCubeSides,
    back: Boolean,
    labelWidth: Float,
    sideways: Boolean,
    onTap: (() -> Unit)?,
) {
    val density = LocalDensity.current
    val ppu = density.density * metrics.scale
    val animationsOn = LocalHomeBAnimations.current
    val motion = remember { CoverMotion(slot) }
    LaunchedEffect(slot, animationsOn) { motion.moveTo(slot, animationsOn) }
    val cubes = mixLook == HomeMixLook.CUBES
    val shown = animateFloatAsState(if (slot.shown) 1f else 0f, tween(FADE_MS), label = "mixCoverShown")
    val cubeAmount = animateFloatAsState(if (front && cubes) 1f else 0f, tween(FADE_MS), label = "mixCoverCube")
    val blurPx = BLUR_DP * ppu * MIX_LEAD_SIZE / slot.size
    val blur = remember(blurPx) { BlurEffect(blurPx, blurPx, TileMode.Decal) }
    val shadow = homeBShadow(look)
    // An artist with no picture or a failed URL gets a plain panel square with no shadow.
    var loadFailed by remember(artist.thumbnail) { mutableStateOf(false) }
    val noPicture = artist.thumbnail.isNullOrBlank() || loadFailed
    val half = MIX_LEAD_SIZE / 2f
    val description = stringResource(Res.string.metroloop_homeb_mix_lead_this, artist.name)
    val tapModifier =
        if (onTap != null && slot.shown) {
            Modifier
                .semantics {
                    contentDescription = description
                    role = Role.Button
                }.clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = onTap)
        } else {
            Modifier
        }
    val leadSize = metrics.dp(MIX_LEAD_SIZE)
    // MetroLoop: T146 a cover is moved by its layer, which does not mirror on its own as the sideways parts beside it do.
    val side = if (sideways && LocalLayoutDirection.current == LayoutDirection.Rtl) -1f else 1f
    Box(
        Modifier
            .size(leadSize)
            .zIndex(slot.z)
            .graphicsLayer {
                val k = motion.extent.value / MIX_LEAD_SIZE
                scaleX = k
                scaleY = k
                translationX = side * (motion.x.value - half) * ppu
                translationY = (motion.y.value - half) * ppu
                alpha = shown.value
                if (cubes || noPicture) {
                    clip = false
                } else {
                    shadowElevation = 14f * ppu * k * shown.value
                    ambientShadowColor = shadow
                    spotShadowColor = shadow
                    this.shape = CoverShape
                    clip = true
                }
                if (slot.blurred) renderEffect = blur
            }.then(if (sideways) Modifier else tapModifier),
    ) {
        if (noPicture) {
            HomeBMissingCover(artist.name, look, CoverShape, leadSize, Modifier.fillMaxSize())
        } else if (cubes) {
            MixCubeCover(mixCoverUrl(artist.thumbnail), look, cubeSides, motion, cubeAmount, front, shadow, ppu) { loadFailed = true }
        } else {
            val url = mixCoverUrl(artist.thumbnail) // MetroLoop: T164
            HomeBCoverImage(
                url = url,
                modifier = Modifier.fillMaxSize(),
                contentDescription = null,
                content = rememberMixCoverContent(url),
                saturation = if (back) BACK_SATURATION else 1f,
                onError = { loadFailed = true },
            )
        }
    }
    if (sideways && onTap != null) {
        // MetroLoop: T146 a finger needs 48 dp, so the tap has its own box around the cover's place.
        val touch = sidewaysTouch(slot.size, metrics.scale, MIX_SIDEWAYS_COVER_TOUCH_MOST)
        Box(
            Modifier
                .offset(metrics.dp(slot.x - touch / 2f), metrics.dp(slot.y - touch / 2f))
                .size(metrics.dp(touch))
                .zIndex(slot.z)
                .then(tapModifier),
        )
    }
    if (mixLook != HomeMixLook.NAMES) {
        val drop = (if (cubes) CUBE_LABEL_DROP else FLOATING_LABEL_DROP) + if (sideways) MIX_SIDEWAYS_LABEL_LOWER else 0f
        val line = if (sideways) MIX_SIDEWAYS_LABEL_LINE.sp else TextUnit.Unspecified
        MixFrontLabel(artist.name, motion, slot.z, front, look, metrics, ppu, drop, labelWidth, line, side)
    }
}

/** The name under a front cover. It rides on the cover's own motion and fades in and out with the front place. */
@Composable
private fun MixFrontLabel(
    name: String,
    motion: CoverMotion,
    z: Float,
    front: Boolean,
    look: HomeLook,
    metrics: HomeBMetrics,
    ppu: Float,
    drop: Float,
    labelWidth: Float,
    line: TextUnit,
    /** -1 where the page is mirrored, see [MixCover]. */
    side: Float,
) {
    val visible = animateFloatAsState(if (front) 1f else 0f, tween(FADE_MS), label = "mixLabel")
    Text(
        name,
        modifier =
            Modifier
                .width(metrics.dp(labelWidth))
                .zIndex(z)
                .graphicsLayer {
                    translationX = side * (motion.x.value - labelWidth / 2f) * ppu
                    translationY = (motion.y.value + motion.extent.value / 2f + drop) * ppu
                    alpha = visible.value
                },
        color = look.ink,
        fontFamily = homeFontFamily(),
        fontWeight = FontWeight.Medium,
        fontSize = 13.sp,
        lineHeight = line,
        textAlign = TextAlign.Center,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
    )
}

private const val LABEL_WIDTH = 120f
internal const val FLOATING_LABEL_DROP = 10f
internal const val CUBE_LABEL_DROP = 30f

/** The Canvas a cover draws on in the Cubes look: the flat cover when it leads, a cube when it is a front one. */
@Composable
private fun MixCubeCover(
    url: String,
    look: HomeLook,
    sides: HomeCubeSides,
    motion: CoverMotion,
    amountState: State<Float>,
    cubeFront: Boolean,
    shadow: Color,
    ppu: Float,
    onError: () -> Unit,
) {
    val context = LocalPlatformContext.current
    val px = (MIX_LEAD_SIZE * ppu).roundToInt()
    val request =
        remember(url, px) {
            ImageRequest
                .Builder(context)
                .data(url)
                .size(Size(px, px))
                .build()
        }
    val painter = rememberAsyncImagePainter(request)
    val painterState by painter.state.collectAsState()
    LaunchedEffect(painterState) {
        if (painterState is AsyncImagePainter.State.Error) onError()
    }
    // MetroLoop: T164 a cube draws the whole image on a square face, so a video's wide frame is cut to its middle square first.
    val content = rememberMixCoverContent(url)
    val cover = remember(painter, content) { content?.let { MixCoverPainter(painter, it) } }
    // The colour is only read for a cover that has been a front one.
    var wantsColour by remember { mutableStateOf(false) }
    if (cubeFront) wantsColour = true
    val colour = if (sides == HomeCubeSides.COVER_ART || !wantsColour) look.panelDark else rememberCoverColour(url, look.panelDark)
    val scratch = remember { CubeScratch() }
    val tools = remember(ppu, shadow) { CubeTools(ppu, shadow) }
    Canvas(Modifier.fillMaxSize()) {
        val amount = amountState.value
        val extent = motion.extent.value
        val turn = motion.turn.value
        if (amount > 0f) {
            // The floor shadow: an ellipse 100 x 16 on screen, centred 56 below the cube's middle.
            val k = MIX_LEAD_SIZE / extent
            drawCubeFloor(tools, amount, size.width / 2f, size.height / 2f + 56f * k * ppu, 50f * k * ppu)
        }
        if (amount <= 0.001f && turn == 0f) {
            cover?.let { with(it) { draw(size) } }
        } else {
            cubeFacesInto(scratch, MIX_LEAD_SIZE * ppu, CUBE_TILT_X * amount, turn, PERSPECTIVE * MIX_LEAD_SIZE / extent * ppu, sides)
            drawCube(scratch, tools, sides, cover, colour, amount)
        }
    }
}
