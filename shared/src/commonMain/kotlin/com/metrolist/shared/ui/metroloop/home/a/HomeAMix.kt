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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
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
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import com.metrolist.shared.generated.resources.Res
import com.metrolist.shared.generated.resources.metroloop_home_mix_starter
import com.metrolist.shared.generated.resources.metroloop_homea_mix_known
import com.metrolist.shared.generated.resources.metroloop_homea_mix_known_one
import com.metrolist.shared.generated.resources.metroloop_homea_mix_known_two
import com.metrolist.shared.generated.resources.metroloop_homea_mix_leading
import com.metrolist.shared.generated.resources.metroloop_homea_mix_new_to_you
import com.metrolist.shared.generated.resources.metroloop_homea_mix_numbers
import com.metrolist.shared.generated.resources.metroloop_homea_mix_one_mix
import com.metrolist.shared.generated.resources.metroloop_homea_mix_one_mix_one
import com.metrolist.shared.generated.resources.metroloop_homea_mix_one_mix_two
import com.metrolist.shared.generated.resources.metroloop_homea_mix_songs
import com.metrolist.shared.generated.resources.metroloop_homea_mix_title
import com.metrolist.shared.generated.resources.metroloop_homeb_mix_getting_ready
import com.metrolist.shared.generated.resources.metroloop_homeb_mix_lead_this
import com.metrolist.shared.generated.resources.metroloop_homeb_mix_led_by
import com.metrolist.shared.generated.resources.metroloop_homeb_mix_play
import com.metrolist.shared.generated.resources.metroloop_homeb_mix_see_songs
import com.metrolist.shared.generated.resources.metroloop_picks_mix
import com.metrolist.shared.settings.HomeStyle
import com.metrolist.shared.ui.icons.MetrolistIcons
import com.metrolist.shared.ui.metroloop.home.HomeLook
import com.metrolist.shared.ui.metroloop.home.b.HomeBCoverImage
import com.metrolist.shared.ui.metroloop.home.b.HomeBMissingCover
import com.metrolist.shared.ui.metroloop.home.b.mixFollowTarget
import com.metrolist.shared.ui.metroloop.home.b.rememberCoverColour
import com.metrolist.shared.ui.metroloop.home.homeFontFamily
import com.metrolist.shared.ui.metroloop.home.homeTitleFamily
import com.metrolist.shared.ui.metroloop.home.homeTitleSpacing
import com.metrolist.shared.ui.metroloop.home.mixCoverUrl
import com.metrolist.shared.ui.metroloop.home.mixStartIndex
import com.metrolist.shared.ui.metroloop.home.mixStarterSongs
import com.metrolist.shared.ui.metroloop.home.picks.KnownArtist
import com.metrolist.shared.ui.metroloop.home.rememberMixCoverContent
import com.metrolist.shared.ui.metroloop.home.sidewaysTouch
import com.metrolist.shared.ui.metroloop.home.starterCover
import kotlinx.coroutines.delay
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource
import kotlin.math.roundToInt

/** The box every cover is drawn in: the biggest a cover gets (the open leader), so a picture is loaded once at its largest drawn size. */
private const val COVER_BOX = 236f
private const val MOVE_MS = 550
private const val PRESS_DOWN_MS = 80
private const val PRESS_UP_MS = 280
private const val PRESS_SCALE = 0.95f
private const val REVERT_AFTER_MS = 15_000L
private const val SIDEWAYS_TITLE_LEFT = 18f
private const val SIDEWAYS_TITLE_HEIGHT = 92f
private const val SIDEWAYS_TITLE_SP = 58f
private const val TITLE_LEFT = 20f
private const val TITLE_TOP = 106f
private const val TITLE_DROP = 14f
private const val TITLE_SHRUNK_SCALE = 0.77f
private const val WHY_ALPHA = 0.816f
private const val TOUCH_TARGET_DP = 48f
private val MoveEasing = CubicBezierEasing(0.2f, 1.2f, 0.35f, 1f)
private val PressUpEasing = CubicBezierEasing(0.2f, 1.5f, 0.4f, 1f)
private val CookieShape = MixCoverShape(MixShapeKind.COOKIE)
private val FlowerShape = MixCoverShape(MixShapeKind.FLOWER)
private val CircleCoverShape = MixCoverShape(MixShapeKind.CIRCLE)
private val CapShape = MixCoverShape(MixShapeKind.CAP)

private fun shapeOf(kind: MixShapeKind) =
    when (kind) {
        MixShapeKind.COOKIE -> CookieShape
        MixShapeKind.FLOWER -> FlowerShape
        MixShapeKind.CIRCLE -> CircleCoverShape
        MixShapeKind.CAP -> CapShape
    }

/**
 * Style A's Your Mix. An unsettled saved mix (its leader's radio answer is not in yet) keeps the panel and covers but
 * shows getting ready and keeps play off (T65). Before any artist can lead, the covers are songs of YouTube's own list.
 */
@Composable
fun HomeAMix(
    area: HomeASlotArea,
    context: HomeAMusicContext,
) {
    val state = context.state
    val look = context.look
    val actions = context.actions
    val metrics = area.metrics
    val pose = if (area.sideways != null) MixASidewaysPose else MixAUprightPose // MetroLoop: T138
    val mix = state.mix
    val starters = remember(state.leaders, mix) { mixStarterSongs(state, pose.covers) }
    val people = remember(state.leaders, starters) { state.leaders.ifEmpty { starters.map { it.starterCover() } } }
    val ids = people.map { it.id }
    // The mix's own leader is always one of the covers, even when it is the sixth to ninth artist.
    val mixLeaderHolder = remember(ids) { arrayOfNulls<String>(1) }
    if (mixLeaderHolder[0] == null) mixLeaderHolder[0] = mix?.leaderId
    val coverIds = mixACoverIds(ids, mixLeaderHolder[0], pose.covers)
    val covers = coverIds.mapNotNull { id -> people.firstOrNull { it.id == id } }
    // The part is drawn from the leaders alone; only the numbers and the play button wait for the mix.
    if (covers.isEmpty()) return
    val count = covers.size
    val ppu = LocalDensity.current.density * metrics.scale

    val selected = covers.indexOfFirst { it.id == mix?.leaderId }.coerceAtLeast(0)
    var order by remember(covers) { mutableStateOf(listOf(selected) + (0 until count).filter { it != selected }) }
    // The leader last asked for (or the mix's own before anything was asked).
    var requested by remember(covers) { mutableStateOf(mix?.leaderId) }
    // T103. The cover the owner tapped to the front; automatic leader changes clear it so only taps get the quicker tint.
    var tappedId by remember(covers) { mutableStateOf<String?>(null) }
    val leader = covers[order.firstOrNull()?.coerceIn(0, count - 1) ?: 0]
    val counts = mixANumbers(leader.id, coverIds, mix?.leaderId, mix?.songs?.size ?: 0, mix?.newToYou ?: 0, state.mixSettled)

    // The page's tint follows the leader's cover: its colour goes to the app, which feeds it to the look (MetroLoop: T60).
    val leaderColour = rememberCoverColour(leader.thumbnail, Color.Unspecified)
    LaunchedEffect(leader.id, leaderColour, tappedId) {
        if (leaderColour == Color.Unspecified) {
            // A leader whose colour is still being read has no colour yet: never hand over the previous leader's one in its place.
            HomeAMixLeaderColor.color = null
        } else {
            HomeAMixLeaderColor.color = leaderColour
            if (leader.id == tappedId) HomeAMixLeaderColor.tap += 1
        }
    }
    DisposableEffect(Unit) { onDispose { HomeAMixLeaderColor.color = null } }

    val currentCovers by rememberUpdatedState(covers)

    fun lead(index: Int) {
        if (starters.isNotEmpty()) return // a starter cover only comes to the front: there is no mix of its own to load
        val id = covers.getOrNull(index)?.id ?: return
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
        // The list may have changed while waiting: read it again now.
        val index = currentCovers.indexOfFirst { it.id == target }
        if (index < 0) return@LaunchedEffect
        requested = target
        tappedId = null
        order = listOf(index) + order.filter { it != index && it < currentCovers.size }
    }

    val progress: () -> Float = { if (pose.sideways) 0f else shrinkProgress(area.scrollUnits()) }
    Box(Modifier.fillMaxSize()) {
        // Composed first so TalkBack reads the title, the sentence, the numbers and play before the covers; zIndex sets what is drawn on top.
        if (area.sideways != null) MixASidewaysTitle(look, metrics, area.sideways) else MixATitle(look, area, ppu, progress)
        MixAWhy(
            leader = leader,
            names = covers.map { it.name },
            order = order,
            counts = counts,
            look = look,
            area = area,
            pose = pose,
            starter = starters.isNotEmpty(),
            onSeeSongs = { mix?.let(actions.seeSongs) },
        )
        MixAPlay(look, area, pose, enabled = counts != null, leaderName = leader.name) {
            mix?.let { actions.playSongs(it.songs, mixStartIndex(it.songs, leader.id)) }
        }
        covers.forEachIndexed { index, artist ->
            key(artist.id) {
                MixACover(
                    artist = artist,
                    position = order.indexOf(index),
                    progress = progress,
                    look = look,
                    area = area,
                    pose = pose,
                    ppu = ppu,
                    canTap = count > 1,
                    isLeader = index == order.first(),
                    onTap = {
                        val newOrder = mixAOrder(order, index)
                        val newFront = covers.getOrNull(newOrder.first())?.id
                        // Tapping the leader sends it back: only the tapped cover coming to the front counts as its tap.
                        tappedId = if (newFront == artist.id) artist.id else null
                        // Drop the old leader's colour at once; the tapped cover's colour follows when its cover has been read.
                        HomeAMixLeaderColor.color = null
                        order = newOrder
                        lead(order.first())
                    },
                )
            }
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
    pose: MixAPose,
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
        val drawn = mixAMoving(pose.slot(p, lastPosition), residual, weight.value)
        residual = mixAResidual(drawn, pose.slot(p, position))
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
    val description =
        when {
            isLeader -> artist.name
            else -> stringResource(Res.string.metroloop_homeb_mix_lead_this, artist.name)
        }
    val leadingState = stringResource(Res.string.metroloop_homea_mix_leading)
    val boxDp = area.metrics.dp(COVER_BOX)
    // MetroLoop: T146 what is drawn here is moved by its layer, which does not mirror on its own as the sideways parts beside it do.
    val mirrored = pose.sideways && LocalLayoutDirection.current == LayoutDirection.Rtl
    val tap =
        if (canTap) {
            Modifier
                .semantics(mergeDescendants = true) {
                    contentDescription = description
                    role = Role.Button
                    if (isLeader) stateDescription = leadingState
                }.clickable(interactionSource = source, indication = null, onClick = onTap)
        } else {
            Modifier.semantics {
                contentDescription = artist.name
                role = Role.Image
            }
        }
    Box(
        Modifier
            .size(boxDp)
            .zIndex(if (position == 0) 1f else 2f)
            .graphicsLayer {
                val slot = mixAMoving(pose.slot(progress(), position), residual, weight.value)
                val k = slot.size / COVER_BOX
                transformOrigin = TransformOrigin(0f, 0f)
                scaleX = k
                scaleY = k
                translationX = (if (mirrored) COVER_BOX - slot.x - slot.size else slot.x) * ppu
                translationY = (slot.y + if (pose.sideways) 0f else mixAPinOffset(area.scrollUnits())) * ppu
            },
    ) {
        Box(
            Modifier
                .fillMaxSize()
                .graphicsLayer {
                    scaleX = press
                    scaleY = press
                    // The shape follows the slot the cover sits in, and changes the moment it takes a new one.
                    shape = shapeOf(pose.slot(0f, position).shape)
                    clip = true
                }.then(if (pose.sideways) Modifier else tap),
        ) {
            if (noPicture) {
                HomeBMissingCover(artist.name, look, RectangleShape, boxDp, Modifier.fillMaxSize())
            } else {
                val url = mixCoverUrl(artist.thumbnail) // MetroLoop: T164
                HomeBCoverImage(
                    url = url,
                    modifier = Modifier.fillMaxSize(),
                    contentDescription = null,
                    content = rememberMixCoverContent(url),
                    onError = { loadFailed = true },
                )
            }
        }
    }
    if (pose.sideways) {
        // MetroLoop: T146 a finger needs 48 dp, so the tap has its own box around the cover's place.
        val slot = pose.slot(0f, position)
        val touch = sidewaysTouch(slot.size, area.metrics.scale, pose.touchMost)
        val out = (touch - slot.size) / 2f
        Box(
            Modifier
                .offset(area.metrics.dp(slot.x - out), area.metrics.dp(slot.y - out))
                .size(area.metrics.dp(touch))
                .zIndex(if (position == 0) 1f else 2f)
                .then(tap),
        )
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
        stringResource(Res.string.metroloop_homea_mix_title),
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
                    translationY = (TITLE_DROP * p + mixAPinOffset(area.scrollUnits())) * ppu
                },
        color = look.accent,
        fontFamily = homeTitleFamily(HomeStyle.HOME_A),
        fontWeight = FontWeight.Black,
        fontSize = 84.sp,
        lineHeight = 72.24.sp,
        letterSpacing = homeTitleSpacing(HomeStyle.HOME_A, -0.065f).em,
        softWrap = false,
        style = TextStyle(shadow = shadow),
    )
}

/** T138, T146: "Your Mix" on one line beside the round buttons, level with them, as big as fits there. */
@Composable
private fun MixASidewaysTitle(
    look: HomeLook,
    metrics: HomeAMetrics,
    area: SidewaysArea,
) = HomeASidewaysTitle(stringResource(Res.string.metroloop_picks_mix), look, metrics, area, Modifier.zIndex(4f))

/** A title of the fixed column, left of the round buttons with its letters' middle on their line. */
@Composable
internal fun HomeASidewaysTitle(
    text: String,
    look: HomeLook,
    metrics: HomeAMetrics,
    area: SidewaysArea,
    modifier: Modifier = Modifier,
) {
    val ppu = LocalDensity.current.density * metrics.scale
    val shadow = if (look.isDark && !look.isCustom) Shadow(Color(0x55000000), Offset(0f, 2f * ppu), 26f * ppu) else null
    Box(
        modifier
            .offset(metrics.dp(SIDEWAYS_TITLE_LEFT), metrics.dp(area.titleLine - SIDEWAYS_TITLE_HEIGHT / 2f))
            .size(metrics.dp((area.titleEnd - SIDEWAYS_TITLE_LEFT).coerceAtLeast(0f)), metrics.dp(SIDEWAYS_TITLE_HEIGHT)),
        contentAlignment = Alignment.CenterStart,
    ) {
        BasicText(
            text,
            modifier = Modifier.semantics { heading() },
            style =
                TextStyle(
                    color = look.accent,
                    fontFamily = homeTitleFamily(HomeStyle.HOME_A),
                    fontWeight = FontWeight.Black,
                    fontSize = SIDEWAYS_TITLE_SP.sp,
                    letterSpacing = homeTitleSpacing(HomeStyle.HOME_A, -0.065f).em,
                    shadow = shadow,
                ),
            maxLines = 1,
            softWrap = false,
            autoSize = TextAutoSize.StepBased(minFontSize = 16.sp, maxFontSize = SIDEWAYS_TITLE_SP.sp, stepSize = 1.sp),
        )
    }
}

/**
 * "Led by", the one line about the mix, and "See songs" with the numbers. 254 wide, its bottom edge fixed at 654. The numbers
 * line may take two lines; the block may then grow upward by 13 units (never over a cover), and "With ..." gives way
 * first (fewer lines, then none) so the counts are never cut.
 */
@Composable
private fun MixAWhy(
    leader: KnownArtist,
    names: List<String>,
    order: List<Int>,
    counts: Pair<Int, Int>?,
    look: HomeLook,
    area: HomeASlotArea,
    pose: MixAPose,
    starter: Boolean,
    onSeeSongs: () -> Unit,
) {
    val metrics = area.metrics
    val density = LocalDensity.current
    val measurer = rememberTextMeasurer()
    val font = homeFontFamily()
    val why = look.ink.copy(alpha = WHY_ALPHA)
    // Nobody leads a starter mix, so the first cover's artist is named in the line as well.
    val withNames = if (starter) names.distinct().take(2) else mixAWithNames(names, order)
    val hasNew = mixPromisesNew(counts)
    val oneMix =
        when (withNames.size) {
            0 -> {
                stringResource(if (hasNew) Res.string.metroloop_homea_mix_one_mix_one else Res.string.metroloop_homea_mix_known_one)
            }

            1 -> {
                stringResource(
                    if (hasNew) Res.string.metroloop_homea_mix_one_mix_two else Res.string.metroloop_homea_mix_known_two,
                    withNames[0],
                )
            }

            else -> {
                stringResource(
                    if (hasNew) Res.string.metroloop_homea_mix_one_mix else Res.string.metroloop_homea_mix_known,
                    withNames[0],
                    withNames[1],
                )
            }
        }
    val seeSongs = stringResource(Res.string.metroloop_homeb_mix_see_songs)
    val numbersText: AnnotatedString =
        if (counts == null) {
            AnnotatedString(stringResource(Res.string.metroloop_homeb_mix_getting_ready, leader.name))
        } else {
            val line =
                stringResource(
                    Res.string.metroloop_homea_mix_numbers,
                    seeSongs,
                    pluralStringResource(Res.plurals.metroloop_homea_mix_new_to_you, counts.second, counts.second),
                    pluralStringResource(Res.plurals.metroloop_homea_mix_songs, counts.first, counts.first),
                )
            val start = line.indexOf(seeSongs)
            buildAnnotatedString {
                append(line)
                if (start >= 0) addStyle(SpanStyle(fontWeight = FontWeight.Bold, color = look.ink), start, start + seeSongs.length)
            }
        }
    val ledDrawn =
        TextStyle(
            color = look.accent,
            fontFamily = font,
            fontWeight = FontWeight.Bold,
            fontSize = pose.ledSp.sp,
            lineHeight = (pose.ledSp * 1.4f).sp,
            letterSpacing = (-0.02).em,
        )
    val bodyDrawn =
        TextStyle(
            color = why,
            fontFamily = font,
            fontWeight = FontWeight.Normal,
            fontSize = pose.bodySp.sp,
            lineHeight = (pose.bodySp * 1.4f).sp,
        )
    val widthPx = with(density) { metrics.dp(pose.whyWidth).roundToPx() }
    val ledGap = with(density) { metrics.dp(MIX_A_WHY_LED_GAP).toPx() }
    val numbersGap = with(density) { metrics.dp(MIX_A_WHY_NUMBERS_GAP).toPx() }
    val widthConstraint = Constraints(maxWidth = widthPx)

    fun ledTall(style: TextStyle) = measurer.measure(AnnotatedString("Ag"), style, maxLines = 1, constraints = widthConstraint).size.height

    fun numbersTall(style: TextStyle) =
        measurer
            .measure(
                numbersText,
                style,
                overflow = TextOverflow.Ellipsis,
                maxLines = pose.numberLines,
                constraints = widthConstraint,
            ).size.height

    // MetroLoop: T138 sideways the block keeps clear of the cover above it, whatever the text size and the font.
    val unit = with(density) { metrics.dp(1f).toPx() }
    val drawnText = if (pose.sideways && unit > 0f) (ledTall(ledDrawn) + numbersTall(bodyDrawn)) / unit else 0f
    val place = mixAWhyPlace(pose, drawnText, MIX_A_WHY_LED_GAP + MIX_A_WHY_NUMBERS_GAP)
    val ledStyle = if (place.text < 1f) ledDrawn.smaller(place.text) else ledDrawn
    val bodyStyle = if (place.text < 1f) bodyDrawn.smaller(place.text) else bodyDrawn
    val available = with(density) { metrics.dp(place.maxHeight).toPx() }
    val lineHeight = with(density) { bodyStyle.lineHeight.toPx() }
    val ledHeight = ledTall(ledStyle)
    val numbersHeight = numbersTall(bodyStyle)
    val oneMixLines = mixAOneMixLines(available, ledHeight + ledGap + numbersGap + numbersHeight.toFloat(), lineHeight)
    val seeSongsWidth =
        measurer.measure(AnnotatedString(seeSongs), bodyStyle.copy(fontWeight = FontWeight.Bold), maxLines = 1, softWrap = false).size.width
    val touch = with(density) { TOUCH_TARGET_DP.dp.roundToPx() }
    val bottomPx = with(density) { metrics.dp(place.bottom).roundToPx() }
    val leftPx = with(density) { metrics.dp(MIX_A_WHY_LEFT).roundToPx() }
    Box(Modifier.fillMaxSize().zIndex(3f)) {
        Column(
            Modifier
                .align(Alignment.BottomStart)
                .padding(start = metrics.dp(MIX_A_WHY_LEFT), bottom = metrics.dp(area.height - place.bottom))
                .width(metrics.dp(pose.whyWidth)),
        ) {
            Text(
                if (starter) {
                    stringResource(Res.string.metroloop_home_mix_starter)
                } else {
                    stringResource(Res.string.metroloop_homeb_mix_led_by, leader.name)
                },
                style = ledStyle,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(metrics.dp(MIX_A_WHY_LED_GAP)))
            if (oneMixLines > 0) {
                Text(oneMix, style = bodyStyle, maxLines = oneMixLines, overflow = TextOverflow.Ellipsis)
            }
            Spacer(Modifier.height(metrics.dp(MIX_A_WHY_NUMBERS_GAP)))
            Text(numbersText, style = bodyStyle, maxLines = pose.numberLines, overflow = TextOverflow.Ellipsis)
        }
    }
    if (counts != null) {
        // The tap area for "See songs": 48 dp tall around the first line, as wide as the word (at least 48 dp). It sits beside the
        // text, not inside it, so the text keeps its place.
        val firstLineCentre = bottomPx - numbersHeight + lineHeight / 2f
        Box(
            Modifier
                .offset { IntOffset(leftPx, (firstLineCentre - touch / 2f).roundToInt()) }
                .size(with(density) { maxOf(seeSongsWidth, touch).toDp() }, TOUCH_TARGET_DP.dp)
                .zIndex(4f)
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    role = Role.Button,
                    onClickLabel = seeSongs,
                    onClick = onSeeSongs,
                ).semantics { contentDescription = seeSongs },
        )
    }
}

private fun TextStyle.smaller(by: Float) = copy(fontSize = fontSize * by, lineHeight = lineHeight * by)

/** The round play button: the accent with the play icon, 84 across at (288, 574). It waits while the mix is not ready. */
@Composable
private fun MixAPlay(
    look: HomeLook,
    area: HomeASlotArea,
    pose: MixAPose,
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
    // MetroLoop: T146 sideways the touch area may be bigger than the button; upright they are the same.
    val touch = sidewaysTouch(pose.playSize, metrics.scale, pose.touchMost)
    val out = (touch - pose.playSize) / 2f
    Box(
        Modifier
            .offset(metrics.dp(pose.playLeft - out), metrics.dp(pose.playTop - out))
            .size(metrics.dp(touch))
            .zIndex(3f)
            .clickable(enabled = enabled, interactionSource = source, indication = null, role = Role.Button, onClick = onPlay)
            .semantics { contentDescription = label }
            .padding(metrics.dp(out))
            .graphicsLayer {
                scaleX = press
                scaleY = press
                alpha = if (enabled) 1f else 0.4f
            }.background(look.accent, CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            MetrolistIcons.Filled.PlayArrow,
            contentDescription = null,
            tint = look.onAccent,
            modifier = Modifier.size(metrics.dp(pose.playSize / 2f)),
        )
    }
}
