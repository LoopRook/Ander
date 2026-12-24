/*
 * MetroLoop (Metrolist fork), GPL-3.0.
 * T59: style A's top row (measurements section 2): the Music/Podcasts switch with a round heart (or Saved episodes) after
 * it, or without the switch a pill that carries its name, and the account picture at the right edge.
 * T79: the switch and the pill take the mockup's width and the space before the account takes what is left; at narrow
 * widths, or with large text, their labels shrink instead of the buttons being clipped.
 */

package com.metrolist.shared.ui.metroloop.home.a

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.metrolist.shared.generated.resources.Res
import com.metrolist.shared.generated.resources.metroloop_home_liked_music
import com.metrolist.shared.generated.resources.metroloop_home_side_music
import com.metrolist.shared.generated.resources.metroloop_home_side_podcasts
import com.metrolist.shared.generated.resources.metroloop_podcast_saved
import com.metrolist.shared.ui.icons.MetrolistIcons
import com.metrolist.shared.ui.metroloop.home.HomeLook
import com.metrolist.shared.ui.metroloop.home.homeFontFamily
import com.metrolist.shared.ui.metroloop.home.side.HomeSide
import org.jetbrains.compose.resources.stringResource

/**
 * The heart and Saved episodes circle: the same purple to pink in every theme (measurements section 2), so it is not a
 * HomeLook colour. The glyph on it is white in every theme too.
 */
private val ActionGradientTop = Color(0xFF8F6DF2)
private val ActionGradientBottom = Color(0xFFF25FA8)
private val OnActionGradient = Color.White
private val ActionGradient = Brush.verticalGradient(listOf(ActionGradientTop, ActionGradientBottom))

/**
 * The top row's parts, in design units of the 392 wide phone (measurements section 2), except the touch minimums: the
 * switch is 4 from its edge on both sides, 4 between its halves and 17 around each label; the round button sits 10 after
 * it and is 50 wide; the account circle is 38, the pill's glyph 36.
 */
private const val SWITCH_SIDE_PAD = 4f

private const val SWITCH_HALF_GAP = 4f

private const val HALF_TEXT_PAD = 17f

/** The drawn half is 42 tall (as measured); the touch area around it is [TOUCH_TARGET_DP]. */
private const val HALF_DRAWN_HEIGHT = 42f

private const val SWITCH_TO_ACTION_GAP = 10f

private const val ACTION_SIZE = 50f

private const val PILL_GLYPH_START = 8f

private const val PILL_GLYPH_SIZE = 36f

private const val PILL_TEXT_GAP = 10f

private const val PILL_END = 20f

private const val ACCOUNT_SIZE = 38f

/** Every target in the row is at least this big, in dp, even where the design is smaller. */
private const val TOUCH_TARGET_DP = 48f

/** The gap the row keeps between what it shows and the account circle. */
private const val MIN_ACCOUNT_GAP = 8f

/** The labels' size before [HomeATopRowLayout.textScale]. */
private const val LABEL_SP = 15f

/**
 * How far the labels shrink to keep the row's targets and the account circle. Past this they stop being readable, so the
 * switch stops there and its labels are cut with an ellipsis instead (T79).
 */
internal const val MIN_TEXT_SCALE = 0.55f

/** What the top row does when tapped. */
class HomeATopRowActions(
    val selectSide: (HomeSide) -> Unit,
    val openLiked: () -> Unit,
    val openSaved: () -> Unit,
)

/** The switch's and the account circle's background: 8% of the ink on a light page, 11% on a dark one. */
internal fun HomeLook.topRowFill(): Color = ink.copy(alpha = if (isDark) 0.11f else 0.08f)

/**
 * Where the row's items sit, in dp. The mockup's y 43 and 50 tall (measurements section 2), scaled with the page and
 * never grown to a touch target: the targets' extra height is invisible and outside this band (T79).
 */
internal class HomeATopRowBand(
    val top: Float,
    val height: Float,
)

/** The band for one page width. */
internal fun homeATopRowBand(scale: Float): HomeATopRowBand =
    HomeATopRowBand(
        top = HOME_A_TOP_ROW_ITEM_TOP * scale,
        height = HOME_A_TOP_ROW_ITEM_HEIGHT * scale,
    )

/** The height a target needs to be tappable: the band, but never under 48 dp. */
internal fun homeATopRowTouchHeight(band: HomeATopRowBand): Float = maxOf(TOUCH_TARGET_DP, band.height)

/**
 * Where the row's touch container starts: the extra touch height is split above and below the band, so the drawn row stays
 * at the mockup's y while every target is a real 48 dp (T79). The container itself is [homeATopRowTouchHeight] tall, so no
 * parent is shorter than the box Compose has to hit-test.
 */
internal fun homeATopRowContainerTop(
    band: HomeATopRowBand,
    touch: Float,
): Float = band.top - (touch - band.height) / 2f

/**
 * The top row's horizontal numbers for one width, in dp. [leadWidth] is the switch's, or the pill's when the switch is
 * hidden; [leadHalves] are the switch's two buttons. [textScale] is below 1 only when the row would otherwise reach the
 * account circle: the labels shrink first, and past [MIN_TEXT_SCALE] they are cut with an ellipsis, so [leadWidth] never
 * passes the account circle. [actionWidth] is 0 when the pill is shown.
 */
internal data class HomeATopRowLayout(
    val textScale: Float,
    val leadWidth: Float,
    val leadHalves: List<Float>,
    val actionWidth: Float,
    val actionGap: Float,
    val accountWidth: Float,
    /** The row's width after its side padding: what the content and the account circle share. */
    val contentArea: Float,
    /** The most the lead may take, so the account circle keeps its place: the content area less the action and the gap. */
    val maxLeadWidth: Float,
) {
    /** Everything up to the account circle; the rest is the space before it. */
    val contentWidth: Float get() = leadWidth + actionGap + actionWidth

    /** The space left between the content and the account circle. */
    val gapBeforeAccount: Float get() = contentArea - contentWidth - accountWidth

    /** True when the content and the account circle fit without touching. */
    val fits: Boolean get() = gapBeforeAccount >= 0f
}

/**
 * The top row's layout for [rowWidth] (the whole row, side padding included) at [scale]. [switchLabels] are the widths the
 * two labels take at [LABEL_SP] with the phone's text size, empty when the switch is hidden and the pill shows; [actionLabel]
 * is the pill's name width. T79: the mockup's switch is 192.7 wide at 392 and its Music button 78.6, so the row keeps those
 * instead of splitting the leftover space with the spacer, and it never reaches the account circle at any width or text
 * size.
 */
internal fun homeATopRowLayout(
    rowWidth: Float,
    scale: Float,
    switchLabels: List<Float>,
    actionLabel: Float,
): HomeATopRowLayout {
    val content = rowWidth - 2f * HOME_A_SIDE_PADDING * scale
    val account = maxOf(TOUCH_TARGET_DP, ACCOUNT_SIZE * scale)
    val room = maxOf(0f, content - account - MIN_ACCOUNT_GAP * scale)
    if (switchLabels.isNotEmpty()) {
        val action = maxOf(TOUCH_TARGET_DP, ACTION_SIZE * scale)
        val gap = SWITCH_TO_ACTION_GAP * scale
        val maxLead = maxOf(0f, room - action - gap)
        val (textScale, _) =
            shrinkToFit(maxLead) { scaleOfText ->
                switchWidth(switchLabels, scaleOfText, scale)
            }
        val chrome = switchChrome(scale)
        val halves = cutToFit(switchLabels.map { halfWidth(it, textScale, scale) }, maxLead - chrome)
        return HomeATopRowLayout(
            textScale = textScale,
            leadWidth = minOf(chrome + halves.sum(), maxLead),
            leadHalves = halves,
            actionWidth = action,
            actionGap = gap,
            accountWidth = account,
            contentArea = content,
            maxLeadWidth = maxLead,
        )
    }
    val maxLead = room
    val pillChrome = (PILL_GLYPH_START + PILL_GLYPH_SIZE + PILL_TEXT_GAP + PILL_END) * scale
    val (textScale, pillWidth) =
        shrinkToFit(maxLead) { scaleOfText ->
            maxOf(TOUCH_TARGET_DP, pillChrome + actionLabel * scaleOfText)
        }
    return HomeATopRowLayout(
        textScale = textScale,
        leadWidth = minOf(pillWidth, maxLead),
        leadHalves = emptyList(),
        actionWidth = 0f,
        actionGap = 0f,
        accountWidth = account,
        contentArea = content,
        maxLeadWidth = maxLead,
    )
}

/** The switch's own horizontal space: its padding on both sides and the gap between the halves. */
private fun switchChrome(scale: Float): Float = (SWITCH_SIDE_PAD * 2f + SWITCH_HALF_GAP) * scale

/** One half of the switch: its label's padding on both sides, but never narrower than a touch target. */
private fun halfWidth(
    label: Float,
    textScale: Float,
    scale: Float,
): Float = maxOf(TOUCH_TARGET_DP, HALF_TEXT_PAD * 2f * scale + label * textScale)

/** The whole switch: its padding, both halves and the gap between them. */
private fun switchWidth(
    labels: List<Float>,
    textScale: Float,
    scale: Float,
): Float {
    var width = switchChrome(scale)
    for (label in labels) width += halfWidth(label, textScale, scale)
    return width
}

/**
 * The largest label scale at or below 1 whose [width] still fits [room], with that width. Shrinking stops at
 * [MIN_TEXT_SCALE]: a row that cannot fit even then is reported as it is, and [cutToFit] then caps its width (T79).
 */
private inline fun shrinkToFit(
    room: Float,
    width: (Float) -> Float,
): Pair<Float, Float> {
    if (width(1f) <= room) return 1f to width(1f)
    if (width(MIN_TEXT_SCALE) >= room) return MIN_TEXT_SCALE to width(MIN_TEXT_SCALE)
    var low = MIN_TEXT_SCALE
    var high = 1f
    repeat(24) {
        val middle = (low + high) / 2f
        if (width(middle) <= room) low = middle else high = middle
    }
    return low to width(low)
}

/**
 * [natural] widths inside [room]: their own size, or all of them shrunk evenly when they do not fit, keeping their 48 dp
 * minimum where that still fits, so the labels are cut with an ellipsis instead of taking the account circle's place (T79).
 */
private fun cutToFit(
    natural: List<Float>,
    room: Float,
): List<Float> {
    val space = maxOf(0f, room)
    val total = natural.sum()
    if (total <= 0f) return natural
    val fitted = if (total <= space) natural else natural.map { it * space / total }
    val floored = fitted.map { maxOf(TOUCH_TARGET_DP, it) }
    if (floored.sum() <= space) return floored
    if (fitted.sum() <= space) return fitted
    val excess = floored.sum() - space
    val widest = floored.indices.maxByOrNull { floored[it] } ?: 0
    return floored.mapIndexed { index, width -> if (index == widest) maxOf(0f, width - excess) else width }
}

private const val LABEL_SPARE_PX = 2f

/** The row's label style; [textScale] shrinks it when the row is narrow. */
@Composable
private fun topRowLabelStyle(textScale: Float): TextStyle =
    TextStyle(
        fontFamily = homeFontFamily(),
        fontWeight = FontWeight.Bold,
        fontSize = (LABEL_SP * textScale).sp,
    )

/**
 * The row, placed at the top of its parent (which is the page's top row layer: it is moved as a whole by the page).
 * Items are drawn 50 tall at design y 43; the box they live in is a touch target tall at the middle of that band (T79), so
 * a tap near the edge of a pill works on a narrow page. The positioning box above it grows with it: a parent shorter than
 * the box would swallow those taps.
 */
@Composable
fun HomeATopRowView(
    row: HomeATopRow,
    look: HomeLook,
    metrics: HomeAMetrics,
    actions: HomeATopRowActions,
    accountButton: @Composable (Modifier) -> Unit,
) {
    val band = homeATopRowBand(metrics.scale)
    val touch = homeATopRowTouchHeight(band)
    Box(Modifier.fillMaxWidth().padding(top = homeATopRowContainerTop(band, touch).dp)) {
        BoxWithConstraints(
            Modifier
                .fillMaxWidth()
                .height(touch.dp),
        ) {
            val music = stringResource(Res.string.metroloop_home_side_music)
            val podcasts = stringResource(Res.string.metroloop_home_side_podcasts)
            val label = actionLabel(row.action)
            val measurer = rememberTextMeasurer()
            val labelStyle = topRowLabelStyle(1f)
            val density = LocalDensity.current
            val (switchLabels, actionLabelWidth) =
                remember(measurer, labelStyle, density, music, podcasts, label, row.switchShown) {
                    // The button's width and its paddings are each rounded to whole pixels, which can leave an exact fit a pixel
                    // short and cut the label ("Podca..."), so a label gets two pixels to spare.
                    fun widthOf(text: String): Float = (measurer.measure(text, labelStyle).size.width + LABEL_SPARE_PX) / density.density
                    (if (row.switchShown) listOf(widthOf(music), widthOf(podcasts)) else emptyList()) to widthOf(label)
                }
            val layout = homeATopRowLayout(maxWidth.value, metrics.scale, switchLabels, actionLabelWidth)
            Row(
                Modifier
                    .fillMaxSize()
                    .padding(horizontal = metrics.dp(HOME_A_SIDE_PADDING)),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (row.switchShown) {
                    SideSwitch(row.side, look, metrics, layout, music, podcasts, actions.selectSide)
                    Spacer(Modifier.width(layout.actionGap.dp))
                    ActionCircle(row.action, layout.actionWidth.dp, metrics.dp(ACTION_SIZE), actions)
                } else {
                    ActionPill(row.action, look, metrics, layout, actions)
                }
                Spacer(Modifier.weight(1f))
                Box(Modifier.size(layout.accountWidth.dp)) { accountButton(Modifier.size(layout.accountWidth.dp)) }
            }
        }
    }
}

/**
 * The switch: the pill the mockup draws, 50 design units tall, inside a box the touch height tall (T79).
 */
@Composable
private fun SideSwitch(
    side: HomeSide,
    look: HomeLook,
    metrics: HomeAMetrics,
    layout: HomeATopRowLayout,
    music: String,
    podcasts: String,
    onSelect: (HomeSide) -> Unit,
) {
    val height = metrics.dp(HOME_A_TOP_ROW_ITEM_HEIGHT)
    Box(Modifier.width(layout.leadWidth.dp).fillMaxHeight()) {
        // The drawn pill stays 50 design units tall; the extra touch height above and below it is invisible.
        Box(
            Modifier
                .align(Alignment.Center)
                .width(layout.leadWidth.dp)
                .height(height)
                .clip(CircleShape)
                .background(look.topRowFill()),
        )
        Row(
            Modifier
                .fillMaxSize()
                .padding(horizontal = metrics.dp(SWITCH_SIDE_PAD)),
            horizontalArrangement = Arrangement.spacedBy(metrics.dp(SWITCH_HALF_GAP)),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            SwitchButton(music, side == HomeSide.MUSIC, look, metrics, layout.textScale, layout.leadHalves[0].dp) {
                onSelect(HomeSide.MUSIC)
            }
            SwitchButton(podcasts, side == HomeSide.PODCASTS, look, metrics, layout.textScale, layout.leadHalves[1].dp) {
                onSelect(HomeSide.PODCASTS)
            }
        }
    }
}

/** One half of the switch: 42 tall, 15 sp bold; the chosen one is filled with the lettering colour. */
@Composable
private fun SwitchButton(
    text: String,
    selected: Boolean,
    look: HomeLook,
    metrics: HomeAMetrics,
    textScale: Float,
    width: Dp,
    onClick: () -> Unit,
) {
    // The drawn half is 42 tall (as measured) inside the touch box, so the whole box is the touch area.
    Box(
        Modifier
            .width(width)
            .fillMaxHeight()
            .clickable(role = Role.Tab, onClick = onClick)
            .semantics {
                this.selected = selected
                // The label is cut with an ellipsis on a narrow page, so TalkBack gets the whole name.
                contentDescription = text
            },
        contentAlignment = Alignment.Center,
    ) {
        Box(
            Modifier
                .height(metrics.dp(HALF_DRAWN_HEIGHT))
                .clip(CircleShape)
                .background(if (selected) look.accent else Color.Transparent)
                .padding(horizontal = metrics.dp(HALF_TEXT_PAD)),
            contentAlignment = Alignment.Center,
        ) {
            SwitchLabel(text, selected, look, textScale)
        }
    }
}

@Composable
private fun SwitchLabel(
    text: String,
    selected: Boolean,
    look: HomeLook,
    textScale: Float,
) {
    Text(
        text,
        color = if (selected) look.onAccent else look.ink,
        style = topRowLabelStyle(textScale),
        maxLines = 1,
        softWrap = false,
        overflow = TextOverflow.Ellipsis,
    )
}

/**
 * The round heart or Saved episodes button that follows the switch: [visual] is the mockup's circle, [touch] the box around
 * it, so a narrow page keeps a 48 dp target without a bigger circle (T79).
 */
@Composable
private fun ActionCircle(
    action: HomeATopAction,
    touch: Dp,
    visual: Dp,
    actions: HomeATopRowActions,
) {
    val label = actionLabel(action)
    Box(
        Modifier
            .size(touch)
            .semantics { contentDescription = label }
            .clickable(role = Role.Button, onClick = { actionClick(action, actions) }),
        contentAlignment = Alignment.Center,
    ) {
        Box(
            Modifier
                .size(visual)
                .clip(CircleShape)
                .background(ActionGradient),
            contentAlignment = Alignment.Center,
        ) {
            ActionGlyph(action, visual * 0.48f)
        }
    }
}

/** T138: the same circle for the sideways page, which has no row to stand in. */
@Composable
internal fun HomeASidewaysAction(
    action: HomeATopAction,
    touch: Dp,
    visual: Dp,
    actions: HomeATopRowActions,
) = ActionCircle(action, touch, visual, actions)

/**
 * The pill used without the switch: a 36 dp gradient circle with the glyph, then the name. Its drawn pill is 50 design
 * units tall inside the touch-height box it fills (T79).
 */
@Composable
private fun ActionPill(
    action: HomeATopAction,
    look: HomeLook,
    metrics: HomeAMetrics,
    layout: HomeATopRowLayout,
    actions: HomeATopRowActions,
) {
    val label = actionLabel(action)
    Box(
        Modifier
            .width(layout.leadWidth.dp)
            .fillMaxHeight()
            .clickable(role = Role.Button, onClick = { actionClick(action, actions) })
            .semantics { contentDescription = label },
        contentAlignment = Alignment.CenterStart,
    ) {
        Row(
            Modifier
                .width(layout.leadWidth.dp)
                .height(metrics.dp(HOME_A_TOP_ROW_ITEM_HEIGHT))
                .clip(CircleShape)
                .background(look.topRowFill())
                .padding(start = metrics.dp(PILL_GLYPH_START), end = metrics.dp(PILL_END)),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                Modifier
                    .size(metrics.dp(PILL_GLYPH_SIZE))
                    .clip(CircleShape)
                    .background(ActionGradient),
                contentAlignment = Alignment.Center,
            ) {
                ActionGlyph(action, metrics.dp(19f))
            }
            Text(
                label,
                modifier = Modifier.padding(start = metrics.dp(PILL_TEXT_GAP)),
                color = look.ink,
                style = topRowLabelStyle(layout.textScale),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun actionLabel(action: HomeATopAction): String =
    stringResource(if (action == HomeATopAction.SAVED) Res.string.metroloop_podcast_saved else Res.string.metroloop_home_liked_music)

private fun actionClick(
    action: HomeATopAction,
    actions: HomeATopRowActions,
) = if (action == HomeATopAction.SAVED) actions.openSaved() else actions.openLiked()

@Composable
private fun ActionGlyph(
    action: HomeATopAction,
    size: Dp,
) {
    if (action == HomeATopAction.LIKED) {
        Icon(MetrolistIcons.Filled.Favorite, contentDescription = null, tint = OnActionGradient, modifier = Modifier.size(size))
    } else {
        Canvas(Modifier.size(size)) {
            val k = this.size.width / 24f
            val path =
                Path().apply {
                    moveTo(6f * k, 2f * k)
                    lineTo(18f * k, 2f * k)
                    lineTo(19f * k, 3f * k)
                    lineTo(19f * k, 22f * k)
                    lineTo(12f * k, 18.5f * k)
                    lineTo(5f * k, 22f * k)
                    lineTo(5f * k, 3f * k)
                    close()
                }
            drawPath(path, OnActionGradient)
        }
    }
}
