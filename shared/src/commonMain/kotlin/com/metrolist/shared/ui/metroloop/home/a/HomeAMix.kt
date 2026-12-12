/*
 * MetroLoop (Metrolist fork), GPL-3.0.
 * T60: Your Mix in style A. Five covers (the leader and four around it) in cookie, circle and flower shapes; each cover is one
 * object that moves to its slot (see MixALayout.kt) with the page's shrink and over .55 s when a cover is tapped. Under the
 * big title: "Led by", the one line about the mix, and "See songs" with the numbers; the play button sits at the right.
 * The picks, the lead and the play are used exactly as style B uses them (HomeBMix.kt).
 */

package com.metrolist.shared.ui.metroloop.home.a

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import com.metrolist.shared.generated.resources.Res
import com.metrolist.shared.generated.resources.metroloop_homea_mix_numbers
import com.metrolist.shared.generated.resources.metroloop_homea_mix_one_mix
import com.metrolist.shared.generated.resources.metroloop_homea_mix_one_mix_one
import com.metrolist.shared.generated.resources.metroloop_homea_mix_one_mix_two
import com.metrolist.shared.generated.resources.metroloop_homeb_mix_getting_ready
import com.metrolist.shared.generated.resources.metroloop_homeb_mix_lead_this
import com.metrolist.shared.generated.resources.metroloop_homeb_mix_led_by
import com.metrolist.shared.generated.resources.metroloop_homeb_mix_play
import com.metrolist.shared.generated.resources.metroloop_homeb_mix_see_songs
import com.metrolist.shared.generated.resources.metroloop_picks_mix
import com.metrolist.shared.ui.icons.MetrolistIcons
import com.metrolist.shared.ui.metroloop.home.HomeLook
import com.metrolist.shared.ui.metroloop.home.b.HomeBCoverImage
import com.metrolist.shared.ui.metroloop.home.b.HomeBMissingCover
import com.metrolist.shared.ui.metroloop.home.b.mixCounts
import com.metrolist.shared.ui.metroloop.home.b.mixFollowTarget
import com.metrolist.shared.ui.metroloop.home.homeFontFamily
import com.metrolist.shared.ui.metroloop.home.picks.KnownArtist
import kotlinx.coroutines.delay
import org.jetbrains.compose.resources.stringResource

/** The box every cover is drawn in: the biggest a cover gets (the open leader), so a picture is loaded once at its largest drawn size. */
private const val COVER_BOX = 236f
private const val MOVE_MS = 550
private const val PRESS_DOWN_MS = 80
private const val PRESS_UP_MS = 280
private const val PRESS_SCALE = 0.95f
private const val REVERT_AFTER_MS = 15_000L
private const val TITLE_LEFT = 20f
private const val TITLE_TOP = 106f
private const val TITLE_DROP = 14f
private const val TITLE_SHRUNK_SCALE = 0.77f
private const val WHY_ALPHA = 0.816f
private const val TOUCH_TARGET_DP = 48f
private const val NUMBERS_LINE = 21f
private const val NUMBERS_GAP = 5f
private val MoveEasing = CubicBezierEasing(0.2f, 1.2f, 0.35f, 1f)
private val PressUpEasing = CubicBezierEasing(0.2f, 1.5f, 0.4f, 1f)
private val CookieShape = MixCoverShape(MixShapeKind.COOKIE)
private val FlowerShape = MixCoverShape(MixShapeKind.FLOWER)
private val CircleCoverShape = MixCoverShape(MixShapeKind.CIRCLE)

private fun shapeOf(kind: MixShapeKind) =
    when (kind) {
        MixShapeKind.COOKIE -> CookieShape
        MixShapeKind.FLOWER -> FlowerShape
        MixShapeKind.CIRCLE -> CircleCoverShape
    }

@Composable
fun HomeAMix(
    area: HomeASlotArea,
    context: HomeAMusicContext,
) {
    val state = context.state
    val look = context.look
    val actions = context.actions
    val metrics = area.metrics
    val mix = state.mix
    val leaders = state.leaders.take(MIX_A_COVERS)
    // The part is drawn from the leaders alone; only the numbers and the play button wait for the mix.
    if (leaders.isEmpty()) return
    val count = leaders.size
    val ppu = LocalDensity.current.density * metrics.scale

    val selected = leaders.indexOfFirst { it.id == mix?.leaderId }.coerceAtLeast(0)
    var order by remember(leaders) { mutableStateOf(listOf(selected) + (0 until count).filter { it != selected }) }
    // The leader last asked for (or the mix's own before anything was asked).
    var requested by remember(leaders) { mutableStateOf(mix?.leaderId) }
    val leader = leaders[order.first()]
    val counts = mixCounts(leader.id, mix)

    fun lead(index: Int) {
        val id = leaders[index].id
        if (id != requested) {
            requested = id
            actions.lead(id)
        }
    }

    // Follow the mix: take its leader when nothing was asked yet, and go back to it when asking failed (as style B does).
    val target = mixFollowTarget(requested, mix?.leaderId, state.loading)
    LaunchedEffect(target, requested) {
        if (target == null) return@LaunchedEffect
        if (requested != null) delay(REVERT_AFTER_MS)
        val index = leaders.indexOfFirst { it.id == target }
        requested = target
        if (index >= 0) order = listOf(index) + order.filter { it != index }
    }

    val progress: () -> Float = { shrinkProgress(area.scrollUnits()) }
    Box(Modifier.fillMaxSize()) {
        leaders.forEachIndexed { index, artist ->
            key(artist.id) {
                MixACover(
                    artist = artist,
                    position = order.indexOf(index),
                    progress = progress,
                    look = look,
                    area = area,
                    ppu = ppu,
                    canTap = count > 1,
                    isLeader = index == order.first(),
                    onTap = {
                        order = mixAOrder(order, index)
                        lead(order.first())
                    },
                )
            }
        }
        MixATitle(look, area, ppu, progress)
        MixAWhy(
            leader = leader,
            names = leaders.map { it.name },
            order = order,
            counts = counts,
            look = look,
            area = area,
            onSeeSongs = { mix?.let(actions.seeSongs) },
        )
        MixAPlay(look, area, enabled = counts != null, leaderName = leader.name) {
            mix?.let { actions.playSongs(it.songs, 0) }
        }
    }
}

@Composable
private fun pressScale(
    source: MutableInteractionSource,
    animationsOn: Boolean,
): State<Float> {
    val pressed by source.collectIsPressedAsState()
    val spec =
        when {
            !animationsOn -> snap<Float>()
            pressed -> tween(PRESS_DOWN_MS)
            else -> tween(PRESS_UP_MS, easing = PressUpEasing)
        }
    return animateFloatAsState(if (pressed) PRESS_SCALE else 1f, spec, label = "mixAPress")
}

/** One artist's cover: its place comes from the slot of its position at the page's shrink, plus what is left of a move. */
@Composable
private fun MixACover(
    artist: KnownArtist,
    position: Int,
    progress: () -> Float,
    look: HomeLook,
    area: HomeASlotArea,
    ppu: Float,
    canTap: Boolean,
    isLeader: Boolean,
    onTap: () -> Unit,
) {
    val animationsOn = area.animationsOn
    val weight = remember { Animatable(0f) }
    var residual by remember { mutableStateOf(MixAResidual.None) }
    var lastPosition by remember { mutableIntStateOf(position) }
    LaunchedEffect(position) {
        if (position == lastPosition) return@LaunchedEffect
        // Where the cover is drawn right now, and where it now belongs, both at the shrink of this moment.
        val p = progress()
        val drawn = mixAMoving(mixASlot(p, lastPosition), residual, weight.value)
        residual = mixAResidual(drawn, mixASlot(p, position))
        lastPosition = position
        if (animationsOn) {
            weight.snapTo(1f)
            weight.animateTo(0f, tween(MOVE_MS, easing = MoveEasing))
        } else {
            weight.snapTo(0f)
        }
    }
    val source = remember { MutableInteractionSource() }
    val press by pressScale(source, animationsOn)
    var loadFailed by remember(artist.thumbnail) { mutableStateOf(false) }
    val noPicture = artist.thumbnail.isNullOrBlank() || loadFailed
    val description = if (isLeader) artist.name else stringResource(Res.string.metroloop_homeb_mix_lead_this, artist.name)
    val boxDp = area.metrics.dp(COVER_BOX)
    val tap =
        if (canTap) {
            Modifier
                .semantics {
                    contentDescription = description
                    role = Role.Button
                }.clickable(interactionSource = source, indication = null, onClick = onTap)
        } else {
            Modifier
        }
    Box(
        Modifier
            .size(boxDp)
            .zIndex(if (position == 0) 1f else 2f)
            .graphicsLayer {
                val slot = mixAMoving(mixASlot(progress(), position), residual, weight.value)
                val k = slot.size / COVER_BOX
                transformOrigin = TransformOrigin(0f, 0f)
                scaleX = k
                scaleY = k
                translationX = slot.x * ppu
                translationY = slot.y * ppu
            },
    ) {
        Box(
            Modifier
                .fillMaxSize()
                .graphicsLayer {
                    scaleX = press
                    scaleY = press
                    // The shape follows the slot the cover sits in, and changes the moment it takes a new one.
                    shape = shapeOf(mixASlot(0f, position).shape)
                    clip = true
                }.then(tap),
        ) {
            if (noPicture) {
                HomeBMissingCover(artist.name, look, RectangleShape, boxDp, Modifier.fillMaxSize())
            } else {
                HomeBCoverImage(
                    url = artist.thumbnail.orEmpty(),
                    modifier = Modifier.fillMaxSize(),
                    contentDescription = null,
                    onError = { loadFailed = true },
                )
            }
        }
    }
}

/** "Your" over "Mix", 84 / 900. It rides on top of the covers and shrinks and drops with the page. */
@Composable
private fun MixATitle(
    look: HomeLook,
    area: HomeASlotArea,
    ppu: Float,
    progress: () -> Float,
) {
    val metrics = area.metrics
    // Dark and From cover pages have a soft shadow under the big words; Light and Custom have none.
    val shadow = if (look.isDark && !look.isCustom) Shadow(Color(0x55000000), Offset(0f, 2f * ppu), 26f * ppu) else null
    Text(
        stringResource(Res.string.metroloop_picks_mix).replace(' ', '\n'),
        modifier =
            Modifier
                .offset(metrics.dp(TITLE_LEFT), metrics.dp(TITLE_TOP))
                .zIndex(4f)
                .graphicsLayer {
                    val p = progress()
                    transformOrigin = TransformOrigin(0f, 0f)
                    val s = 1f + (TITLE_SHRUNK_SCALE - 1f) * p
                    scaleX = s
                    scaleY = s
                    translationY = TITLE_DROP * p * ppu
                },
        color = look.accent,
        fontFamily = homeFontFamily(),
        fontWeight = FontWeight.Black,
        fontSize = 84.sp,
        lineHeight = 72.24.sp,
        letterSpacing = (-0.065).em,
        maxLines = 2,
        softWrap = false,
        style = TextStyle(shadow = shadow),
    )
}

/** "Led by", the one line about the mix, and "See songs" with the numbers. 254 wide, at 20 and 550. */
@Composable
private fun MixAWhy(
    leader: KnownArtist,
    names: List<String>,
    order: List<Int>,
    counts: Pair<Int, Int>?,
    look: HomeLook,
    area: HomeASlotArea,
    onSeeSongs: () -> Unit,
) {
    val metrics = area.metrics
    val font = homeFontFamily()
    val why = look.ink.copy(alpha = WHY_ALPHA)
    val withNames = mixAWithNames(names, order)
    val oneMix =
        when (withNames.size) {
            0 -> stringResource(Res.string.metroloop_homea_mix_one_mix_one)
            1 -> stringResource(Res.string.metroloop_homea_mix_one_mix_two, withNames[0])
            else -> stringResource(Res.string.metroloop_homea_mix_one_mix, withNames[0], withNames[1])
        }
    // The touch target is 48 dp tall but the line is 21 units: the row is lifted so the text stays where it was measured.
    val lift = with(LocalDensity.current) { ((TOUCH_TARGET_DP.dp - NUMBERS_LINE.sp.toDp()) / 2f) }
    Column(
        Modifier
            .offset(metrics.dp(MIX_A_WHY_LEFT), metrics.dp(MIX_A_WHY_TOP))
            .width(metrics.dp(MIX_A_WHY_WIDTH))
            .zIndex(3f),
    ) {
        Text(
            stringResource(Res.string.metroloop_homeb_mix_led_by, leader.name),
            color = look.accent,
            fontFamily = font,
            fontWeight = FontWeight.Bold,
            fontSize = 19.sp,
            lineHeight = 26.6.sp,
            letterSpacing = (-0.02).em,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Spacer(Modifier.height(metrics.dp(1f)))
        Text(
            oneMix,
            color = why,
            fontFamily = font,
            fontWeight = FontWeight.Normal,
            fontSize = 15.sp,
            lineHeight = 21.sp,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
        Spacer(Modifier.height(metrics.dp(NUMBERS_GAP)))
        Row(
            Modifier
                .offset(y = -lift)
                .height(TOUCH_TARGET_DP.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (counts == null) {
                Text(
                    stringResource(Res.string.metroloop_homeb_mix_getting_ready, leader.name),
                    color = why,
                    fontFamily = font,
                    fontWeight = FontWeight.Normal,
                    fontSize = 15.sp,
                    lineHeight = 21.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            } else {
                Box(
                    Modifier
                        .widthIn(min = TOUCH_TARGET_DP.dp)
                        .height(TOUCH_TARGET_DP.dp)
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                            role = Role.Button,
                            onClick = onSeeSongs,
                        ),
                    contentAlignment = Alignment.CenterStart,
                ) {
                    Text(
                        stringResource(Res.string.metroloop_homeb_mix_see_songs),
                        color = look.ink,
                        fontFamily = font,
                        fontWeight = FontWeight.Bold,
                        fontSize = 15.sp,
                        lineHeight = 21.sp,
                        maxLines = 1,
                    )
                }
                Text(
                    " \u00B7 " + stringResource(Res.string.metroloop_homea_mix_numbers, counts.second, counts.first),
                    modifier = Modifier.weight(1f),
                    color = why,
                    fontFamily = font,
                    fontWeight = FontWeight.Normal,
                    fontSize = 15.sp,
                    lineHeight = 21.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

/** The round play button: the accent with the play icon, 84 across at (288, 574). It waits while the mix is not ready. */
@Composable
private fun MixAPlay(
    look: HomeLook,
    area: HomeASlotArea,
    enabled: Boolean,
    leaderName: String,
    onPlay: () -> Unit,
) {
    val metrics = area.metrics
    val label =
        if (enabled) {
            stringResource(Res.string.metroloop_homeb_mix_play)
        } else {
            stringResource(Res.string.metroloop_homeb_mix_getting_ready, leaderName)
        }
    val source = remember { MutableInteractionSource() }
    val press by pressScale(source, area.animationsOn)
    Box(
        Modifier
            .offset(metrics.dp(MIX_A_PLAY_LEFT), metrics.dp(MIX_A_PLAY_TOP))
            .size(metrics.dp(MIX_A_PLAY_SIZE))
            .zIndex(3f)
            .graphicsLayer {
                scaleX = press
                scaleY = press
                alpha = if (enabled) 1f else 0.4f
            }.background(look.accent, CircleShape)
            .clickable(enabled = enabled, interactionSource = source, indication = null, role = Role.Button, onClick = onPlay)
            .semantics { contentDescription = label },
        contentAlignment = Alignment.Center,
    ) {
        Icon(MetrolistIcons.Filled.PlayArrow, contentDescription = null, tint = look.onAccent, modifier = Modifier.size(metrics.dp(42f)))
    }
}
