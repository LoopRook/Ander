/*
 * MetroLoop (Metrolist fork), GPL-3.0.
 * T138, T146: Mural's and Slate's Home and Search on a phone held sideways. Beside the rail a list scrolls the whole height; right
 * of it a column stands still, with Your Mix (or Carry on) under the round buttons and the mini player under that. The rules here
 * are pure: where that is drawn, how wide the columns are, and how big things get. Upright (T123, [anderHomeUpright]) uses nothing
 * of this.
 */

package com.metrolist.shared.ui.metroloop.home

import androidx.compose.runtime.ProvidableCompositionLocal
import androidx.compose.runtime.compositionLocalOf
import com.metrolist.shared.ui.metroloop.layout.METROLOOP_PHONE_MAX_SMALLEST_WIDTH_DP

/**
 * MetroLoop: T138 a phone held sideways with touch and the side rail. Tablets, foldables opened up, desk mode and a TV are not
 * a phone here, and a narrow split window that keeps the bottom bar has no room for two columns: all of those stay as T133
 * leaves them. Never true together with [anderHomeUpright].
 */
fun anderHomeSideways(
    navigationRail: Boolean,
    touch: Boolean,
    desktopUi: Boolean,
    desktopLayout: Boolean,
    landscape: Boolean,
    smallestScreenWidthDp: Int,
): Boolean =
    navigationRail &&
        anderLookShown(touch, desktopUi, desktopLayout) &&
        landscape &&
        smallestScreenWidthDp < METROLOOP_PHONE_MAX_SMALLEST_WIDTH_DP

/** MetroLoop: T138 [anderHomeSideways] as the app worked it out for this window. False where nobody provides it. */
val LocalAnderHomeSideways: ProvidableCompositionLocal<Boolean> = compositionLocalOf { false }

/** The approved mockup's page beside the rail (891 x 411 dp less a 96 wide rail), and the fixed column's share of it. */
const val SIDEWAYS_PAGE_WIDTH = 795f
const val SIDEWAYS_FIXED_WIDTH = 384f
const val SIDEWAYS_LIST_WIDTH = SIDEWAYS_PAGE_WIDTH - SIDEWAYS_FIXED_WIDTH

/** The fixed column's height in the mockup: from the top of the screen to the mini player. */
const val SIDEWAYS_FIXED_HEIGHT = 337f

/** T146: how far down the fixed column's parts may start, in its own units. The round buttons end above this. */
const val SIDEWAYS_FIXED_BODY = 86f

/** The window height the mockup was drawn for; the shorter side of the phone, so its width when held upright. */
private const val SIDEWAYS_WINDOW_HEIGHT = 411f

/** The mockup's content starts under a status bar this tall, so only a taller one moves it down. */
private const val SIDEWAYS_STATUS_BAND = 24f

/** The rail's width in the mockup. */
const val SIDEWAYS_RAIL_WIDTH = 96f

/** The mini player: its height, and the gap under it and at its sides. */
const val SIDEWAYS_BAR_SIDE = 12f
const val SIDEWAYS_BAR_BOTTOM = 10f

/** The most a column's text follows the phone's text size: the fixed column cannot scroll, so it has to fit. */
private const val SIDEWAYS_MAX_FONT = 1.3f

/** The two columns, in dp, and what one design unit is in each. The list stands beside the rail, the fixed column at the screen's edge. */
data class SidewaysColumns(
    val list: Float,
    val fixed: Float,
    val listScale: Float,
    val fixedScale: Float,
    /** How far down everything starts, for a status bar taller than the mockup's. */
    val top: Float,
    /** T146: how much further down the fixed column's parts start, where its units are too small to clear the buttons. */
    val fixedTop: Float,
) {
    /** The list's width in its own design units: wider than the mockup's 411 on a long phone. */
    val listUnits: Float get() = if (listScale > 0f) list / listScale else SIDEWAYS_LIST_WIDTH

    /** Where the fixed column's box starts in it, in dp: the box is drawn in the column's middle. */
    val fixedLeft: Float get() = ((fixed - SIDEWAYS_FIXED_WIDTH * fixedScale) / 2f).coerceAtLeast(0f)

    /** Where a part under the round buttons starts, in the fixed column's units. Never below [SIDEWAYS_FIXED_BODY]. */
    val fixedUnderButtons: Float get() = fixedUnits(sidewaysBelowButtons(listScale) * listScale - fixedTop)

    /** The middle of the round buttons, in the fixed column's units: a title beside them stands on this line. */
    val fixedTitleLine: Float get() = fixedUnits(sidewaysButtonsTopDp(listScale) + sidewaysButtonDp(listScale) / 2f - fixedTop)

    /** How far a title may reach beside the round buttons, in the fixed column's units from its box's left. */
    val fixedTitleEnd: Float
        get() = fixedUnits(fixed - fixedLeft - sidewaysButtonsWidth(listScale) * listScale - SIDEWAYS_TITLE_GAP).coerceAtLeast(0f)

    /** The room for a heading beside the round buttons, in dp: from the headings' line down to the part under the buttons. */
    val fixedHeadingRoom: Float
        get() = (fixedTop + fixedUnderButtons * fixedScale - SIDEWAYS_HEADING_TOP * listScale).coerceAtLeast(0f)

    private fun fixedUnits(dp: Float): Float = if (fixedScale > 0f) dp / fixedScale else 0f
}

/** T146: the room between a title and the touch area of the first round button, in dp. The drawn button is a little smaller. */
private const val SIDEWAYS_TITLE_GAP = 18f

/**
 * The biggest a design unit gets: what it is on the same phone held upright, whose width is this window's height. A long
 * phone gets more room, not bigger things.
 */
fun sidewaysScaleCap(windowHeightDp: Float): Float = (windowHeightDp / SIDEWAYS_WINDOW_HEIGHT).coerceAtLeast(0f)

/**
 * Splits a page of [widthDp] by [heightDp] as the mockup does. [bottomDp] is what the mini player takes from the bottom, also
 * while nothing plays, so Your Mix does not change size when a song starts. The fixed column has to fit between the round
 * buttons and the mini player: where there is too little room everything in it gets smaller.
 */
fun sidewaysColumns(
    widthDp: Float,
    heightDp: Float,
    statusBarDp: Float,
    bottomDp: Float,
): SidewaysColumns {
    val fixed = widthDp * SIDEWAYS_FIXED_WIDTH / SIDEWAYS_PAGE_WIDTH
    val list = widthDp - fixed
    val cap = sidewaysScaleCap(heightDp)
    val listScale = minOf(cap, list / SIDEWAYS_LIST_WIDTH)
    // A small phone draws the band under the status bar smaller too, but its status bar is as tall as any.
    val top = maxOf(0f, statusBarDp - SIDEWAYS_STATUS_BAND * minOf(1f, listScale))
    val room = (heightDp - top - bottomDp).coerceAtLeast(0f)
    // The buttons keep their 48 dp, so they do not get smaller with the parts under them.
    val underButtons = sidewaysBelowButtons(listScale) * listScale
    val bodyRoom = (room - underButtons).coerceAtLeast(0f)
    val fixedScale =
        minOf(
            minOf(cap, fixed / SIDEWAYS_FIXED_WIDTH),
            minOf(room / SIDEWAYS_FIXED_HEIGHT, bodyRoom / (SIDEWAYS_FIXED_HEIGHT - SIDEWAYS_FIXED_BODY)),
        )
    return SidewaysColumns(
        list = list,
        fixed = fixed,
        listScale = listScale,
        fixedScale = fixedScale,
        top = top,
        fixedTop = (underButtons - SIDEWAYS_FIXED_BODY * fixedScale).coerceAtLeast(0f),
    )
}

/**
 * How wide the mini player's card is in a window [rowDp] wide without its cutouts: the fixed column less a gap at both sides
 * (T146). It asks for the whole row, so the card keeps its place and width on every page, with the rail or without.
 */
fun sidewaysCardWidth(rowDp: Float): Float =
    ((rowDp - SIDEWAYS_RAIL_WIDTH) * SIDEWAYS_FIXED_WIDTH / SIDEWAYS_PAGE_WIDTH - 2 * SIDEWAYS_BAR_SIDE).coerceAtLeast(0f)

/**
 * The text size factor for a column at [scale] on a phone set to [fontScale]: the style's plain sp sizes shrink with a column
 * smaller than drawn, never grow with a bigger one, and follow the phone's setting up to [SIDEWAYS_MAX_FONT].
 */
fun sidewaysFontScale(
    fontScale: Float,
    scale: Float,
): Float = minOf(fontScale, SIDEWAYS_MAX_FONT) * minOf(1f, scale)

/**
 * How much taller than drawn a plain sp size comes out against the column's own units, where [columnFontScale] is the text size
 * inside the column ([sidewaysFontScale]) at [scale]. A small column's text size is below 1 while its text still follows the
 * phone's setting, so a rule about large text has to ask this and not the text size itself.
 */
fun sidewaysTextFactor(
    columnFontScale: Float,
    scale: Float,
): Float = if (scale > 0f) columnFontScale / scale else 1f

/** The size to ask for, so text drawn at [sp] never takes more units than drawn, for words with something right under them. */
fun sidewaysFixedSp(
    sp: Float,
    textFactor: Float,
): Float = sp / maxOf(1f, textFactor)

/** One part of the list: [top] and [height] in design units. */
data class SidewaysPart<T>(
    val part: T,
    val top: Float,
    val height: Float,
) {
    val end: Float get() = top + height
}

/** Where the first part's heading line starts under the top of the screen, on the round buttons' line. */
const val SIDEWAYS_HEADING_TOP = 36f

/** Where what stands under the round buttons starts, see [sidewaysBelowButtons]. */
const val SIDEWAYS_BELOW_BUTTONS = 82f

/** The two round buttons at the fixed column's top: their size, the space between them, and the gap to the screen's edge. */
const val SIDEWAYS_BUTTON = 48f
const val SIDEWAYS_BUTTON_GAP = 8f
const val SIDEWAYS_BUTTONS_RIGHT = 12f
private const val SIDEWAYS_BUTTONS_TOP = 26f

/** A finger needs 48 dp, however small the column is drawn. */
fun sidewaysButtonDp(scale: Float): Float = SIDEWAYS_BUTTON * maxOf(1f, scale)

/**
 * T146: how big the touch area of something drawn [drawn] units big is, in design units at [scale]: 48 dp or more. It lies around the
 * middle of what is drawn, and [most] is where it would meet a neighbour or the column's edge; only a split window gets that small.
 */
fun sidewaysTouch(
    drawn: Float,
    scale: Float,
    most: Float,
): Float = if (scale > 0f) maxOf(drawn, minOf(SIDEWAYS_BUTTON / scale, most)) else drawn

/** What the two round buttons take of the title's line, in design units: more on a small phone, where they stay 48 dp. */
fun sidewaysButtonsWidth(scale: Float): Float {
    if (scale <= 0f) return 0f
    return 2 * sidewaysButtonDp(scale) / scale + SIDEWAYS_BUTTON_GAP + SIDEWAYS_BUTTONS_RIGHT
}

/** [SIDEWAYS_BELOW_BUTTONS] at [scale]: in a very narrow column the 48 dp buttons reach further down than drawn. */
fun sidewaysBelowButtons(scale: Float): Float =
    if (scale > 0f) maxOf(SIDEWAYS_BELOW_BUTTONS, sidewaysButtonDp(scale) / scale) else SIDEWAYS_BELOW_BUTTONS

/** How far down the round buttons start, in dp. Where they are big for their column they start higher, to end above the parts. */
fun sidewaysButtonsTopDp(scale: Float): Float =
    minOf(SIDEWAYS_BUTTONS_TOP * scale, SIDEWAYS_BELOW_BUTTONS * scale - sidewaysButtonDp(scale)).coerceAtLeast(0f)

/** A part waiting for its place: [heading] is how far under its top its heading line is, or null when it has none. */
data class SidewaysPiece<T>(
    val part: T,
    val height: Float,
    val gap: Float,
    val heading: Float?,
)

/**
 * Stacks [pieces] in the list. The first one's heading, or its top when it has none, stands on the round buttons' line across the
 * page (T146: nothing stands over the list, so no part has to go below them). After that each part keeps its gap.
 */
fun <T> sidewaysStack(pieces: List<SidewaysPiece<T>>): List<SidewaysPart<T>> {
    val out = ArrayList<SidewaysPart<T>>(pieces.size)
    pieces.forEach { piece ->
        val before = out.lastOrNull()
        val top = if (before != null) before.end + piece.gap else SIDEWAYS_HEADING_TOP - (piece.heading ?: 0f)
        out += SidewaysPart(piece.part, top, piece.height)
    }
    return out
}
