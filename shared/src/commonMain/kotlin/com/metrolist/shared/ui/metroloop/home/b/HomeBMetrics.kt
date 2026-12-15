/*
 * MetroLoop (Metrolist fork), GPL-3.0.
 * T49: the pure numbers behind style B's page. Scene geometry is drawn for a 392 dp phone; every scene number is a
 * "design unit" and [HomeBMetrics] turns it into dp for the real width. Text in a box sized in design units (Three for
 * today, New this week) scales with the width too, and still follows the phone's text-size setting. The other parts
 * draw plain sp, as before.
 */

package com.metrolist.shared.ui.metroloop.home.b

import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.metrolist.shared.settings.HomeTopButtons
import com.metrolist.shared.ui.metroloop.home.mixIsAPart
import com.metrolist.shared.ui.metroloop.home.picks.HomePicksState
import com.metrolist.shared.ui.metroloop.home.picks.KnownArtist

/** The phone width the mockup was drawn for. */
const val HOME_B_DESIGN_WIDTH = 392f

/** Scene numbers to dp for one screen width. */
class HomeBMetrics(
    val scale: Float,
) {
    fun dp(design: Float): Dp = (design * scale).dp
}

fun homeBMetrics(widthDp: Float): HomeBMetrics = HomeBMetrics(widthDp / HOME_B_DESIGN_WIDTH)

/** The top of the design is the top of the screen: its first 44 units are the status bar. */
const val HOME_B_STATUS_BAND = 44f

/** How far the page must move down for a real status bar of [statusInsetDp]: only what is taller than the design's band. */
fun statusShiftDp(
    statusInsetDp: Float,
    scale: Float,
): Float = maxOf(0f, statusInsetDp - HOME_B_STATUS_BAND * scale)

private const val TILT_CENTRE = 380f
private const val TILT_RANGE = 420f
private const val TILT_PER_UNIT = 7f
private const val TILT_MAX = 9f

/**
 * How far a scene leans forward or back (degrees) at [scroll]. The scene's middle at screen height 380 stands upright;
 * above leans one way and below the other, to at most 9 degrees. Zero when the phone's animations are off.
 */
fun sceneTiltX(
    sceneTop: Float,
    sceneHeight: Float,
    scroll: Float,
    animationsOn: Boolean,
): Float {
    if (!animationsOn) return 0f
    val o = (sceneTop - scroll + sceneHeight / 2f - TILT_CENTRE) / TILT_RANGE
    return (-o * TILT_PER_UNIT).coerceIn(-TILT_MAX, TILT_MAX)
}

/** The largest size from [maxSp] down in [stepSp] steps for which [fits] is true; [minSp] when none fits. */
fun fitTextSize(
    maxSp: Float,
    minSp: Float,
    stepSp: Float,
    fits: (Float) -> Boolean,
): Float {
    var size = maxSp
    while (size > minSp) {
        if (fits(size)) return size
        size -= stepSp
    }
    return minSp
}

enum class HomeBPart { MIX, TODAY, NEW, WEB, USED }

/** One part's place on the page, in design units. */
data class HomeBSection(
    val part: HomeBPart,
    val top: Float,
    val height: Float,
)

const val HOME_B_ICONS_ONLY_SHIFT = 46f
const val HOME_B_TOP_ROW_HEIGHT = 92f
const val HOME_B_ICONS_ONLY_ROW_TOP = 60f
const val HOME_B_TOP_ROW_BAND_HEIGHT = 48f
private const val MIX_HEIGHT = 692f
private const val NEW_GAP = 10f
private const val NEW_HEIGHT = 480f
private const val WEB_OVERLAP = 34f

/**
 * The web part's height: T102 "All in the big panel" draws the whole part, heading, big panel, suggestions and trail,
 * in 686 design units.
 */
const val WEB_SECTION_HEIGHT = WEB_PART_HEIGHT

/**
 * The parts that have something to show, in order. A part with nothing is left out, and the parts below close up and
 * keep their gaps. With icons only everything moves up 46.
 */
fun homeBSections(
    state: HomePicksState,
    top: HomeTopButtons,
    fontScale: Float = 1f,
    webHeading: String = "",
    usedHeading: String = "",
): List<HomeBSection> {
    val shift = if (top == HomeTopButtons.ICONS_ONLY) HOME_B_ICONS_ONLY_SHIFT else 0f
    val out = ArrayList<HomeBSection>(5)
    // Your Mix holds the top row inside its own 692; any other first part gets the row's 92 reserved in front of it.
    var y = 0f - shift + (if (!homeBPartHasData(HomeBPart.MIX, state)) HOME_B_TOP_ROW_HEIGHT else 0f)
    if (homeBPartHasData(HomeBPart.MIX, state)) {
        out += HomeBSection(HomeBPart.MIX, y, MIX_HEIGHT)
        y += MIX_HEIGHT
    }
    if (homeBPartHasData(HomeBPart.TODAY, state)) {
        val todayHeight = todaySceneHeight(state.today)
        out += HomeBSection(HomeBPart.TODAY, y, todayHeight)
        y += todayHeight
    }
    val hasNew = homeBPartHasData(HomeBPart.NEW, state)
    if (hasNew) {
        y += NEW_GAP
        out += HomeBSection(HomeBPart.NEW, y, NEW_HEIGHT)
        y += NEW_HEIGHT
    }
    if (homeBPartHasData(HomeBPart.WEB, state)) {
        val webTop = if (hasNew) y - WEB_OVERLAP else y
        val webHeight = webPartHeight(webHeading, fontScale)
        out += HomeBSection(HomeBPart.WEB, webTop, webHeight)
        y = webTop + webHeight
    }
    if (homeBPartHasData(HomeBPart.USED, state)) {
        val rows = homeBUsedRowCount(state.used)
        val sheetTop = homeBUsedSheetTop(usedHeading, fontScale)
        out += HomeBSection(HomeBPart.USED, y, homeBUsedHeight(rows, sheetTop))
    }
    return out
}

/** True when [state] has something for [part] to draw. */
fun homeBPartHasData(
    part: HomeBPart,
    state: HomePicksState,
): Boolean =
    when (part) {
        HomeBPart.MIX -> mixIsAPart(state)
        HomeBPart.TODAY -> state.today.isNotEmpty()
        HomeBPart.NEW -> state.releases.isNotEmpty()
        HomeBPart.WEB -> state.web?.let { webNodes(it).size > 1 } == true
        HomeBPart.USED -> state.used.isNotEmpty()
    }

/** Where the Today part is against the visible part of the page. */
enum class TodayZone { ABOVE, VISIBLE, BELOW }

/** What to do about a change in the Today part's wanted height; see [planTodayHeight]. */
enum class TodayHeightAction { KEEP, HOLD, SNAP }

/** [scrollDelta] (design units) is how far to move the scroll with a [TodayHeightAction.SNAP], so what is in view stays put. */
data class TodayHeightPlan(
    val action: TodayHeightAction,
    val scrollDelta: Float = 0f,
)

/** Whether the Today part, at [top] with [height], lies above, in, or below the viewport that starts at [scroll]. */
fun todayZone(
    top: Float,
    height: Float,
    scroll: Float,
    viewport: Float,
): TodayZone =
    when {
        top + height <= scroll -> TodayZone.ABOVE
        top >= scroll + viewport -> TodayZone.BELOW
        else -> TodayZone.VISIBLE
    }

/**
 * How the Today part goes from the [shown] height to the [wanted] one without moving what the reader is looking at.
 * Every change is taken at once, in the frame it is asked for. Only above the viewport does it need care: growth moves
 * the scroll by the same amount, and a shrink is held until the reader is back at the part (or the page is entered again).
 */
fun planTodayHeight(
    shown: Float,
    wanted: Float,
    top: Float,
    scroll: Float,
    viewport: Float,
): TodayHeightPlan {
    if (wanted == shown) return TodayHeightPlan(TodayHeightAction.KEEP)
    if (todayZone(top, shown, scroll, viewport) != TodayZone.ABOVE) return TodayHeightPlan(TodayHeightAction.SNAP)
    return if (wanted > shown) TodayHeightPlan(TodayHeightAction.SNAP, wanted - shown) else TodayHeightPlan(TodayHeightAction.HOLD)
}

/** [layout] with the Today part at [height]: every part below it moves by the change and keeps its gaps. */
fun withTodayHeight(
    layout: List<HomeBSection>,
    height: Float,
): List<HomeBSection> {
    val index = layout.indexOfFirst { it.part == HomeBPart.TODAY }
    if (index < 0) return layout
    val change = height - layout[index].height
    if (change == 0f) return layout
    return layout.mapIndexed { i, section ->
        when {
            i == index -> section.copy(height = height)
            i > index -> section.copy(top = section.top + change)
            else -> section
        }
    }
}

/** One part's drawn position on the page, in design units from the top of the scroll content (also used for tilt). */
data class HomeBDrawnSection(
    val section: HomeBSection,
    val top: Float,
)

/** Every vertical position [HomeBPage] draws from, in design units from the top of the scroll content. */
data class HomeBPagePlacement(
    val statusShift: Float,
    val sections: List<HomeBDrawnSection>,
    val topRowTop: Float,
    val contentEnd: Float,
)

/**
 * Places the drawn sections, the top row and the scroll content height. [layout] already carries the -46 shift of
 * [HomeTopButtons.ICONS_ONLY]; a real status bar taller than [HOME_B_STATUS_BAND] moves every drawn position (and
 * therefore every scene's tilt origin) down by the excess.
 */
fun homeBPagePlacement(
    layout: List<HomeBSection>,
    state: HomePicksState,
    top: HomeTopButtons,
    statusInsetDp: Float,
    scale: Float,
): HomeBPagePlacement {
    val statusShift = if (scale > 0f) statusShiftDp(statusInsetDp, scale) / scale else 0f
    val iconsOnly = top == HomeTopButtons.ICONS_ONLY
    val topRowBase = if (iconsOnly) HOME_B_ICONS_ONLY_ROW_TOP else HOME_B_STATUS_BAND
    val rowEnd = if (iconsOnly) HOME_B_ICONS_ONLY_ROW_TOP + HOME_B_TOP_ROW_BAND_HEIGHT else HOME_B_TOP_ROW_HEIGHT
    val contentBase = maxOf(layout.maxOfOrNull { it.top + it.height } ?: 0f, rowEnd)
    return HomeBPagePlacement(
        statusShift = statusShift,
        sections = drawnSections(layout, state).map { HomeBDrawnSection(it, it.top + statusShift) },
        topRowTop = topRowBase + statusShift,
        contentEnd = contentBase + statusShift,
    )
}

/**
 * The layout to use now. Nothing may jump while picks are still arriving, so the layout last used ([previous]) is kept
 * while [loading]. A new layout is taken when loading has ended, when nothing has been laid out yet and there is
 * something to lay out, or when the held Today part is too short for panels that arrived since. While the very first
 * refresh runs with nothing to show, the Your Mix slot is reserved.
 */
fun stableSections(
    previous: List<HomeBSection>?,
    state: HomePicksState,
    top: HomeTopButtons,
    loading: Boolean,
    fontScale: Float = 1f,
    webHeading: String = "",
    usedHeading: String = "",
): List<HomeBSection> {
    val next = homeBSections(state, top, fontScale, webHeading, usedHeading)
    if (!previous.isNullOrEmpty()) return if (loading && !todayOutgrew(previous, next)) previous else next
    if (loading && next.none { it.part == HomeBPart.MIX }) {
        val anyone = KnownArtist(id = "", name = "", thumbnail = null, plays90 = 0, songsPlayed90 = 0, likedSongs = 0)
        return homeBSections(state.copy(leaders = listOf(anyone)), top, fontScale, webHeading, usedHeading)
    }
    return next
}

/** True when the held Today part is shorter than the new one needs: its panels would otherwise draw over the next part. */
private fun todayOutgrew(
    previous: List<HomeBSection>,
    next: List<HomeBSection>,
): Boolean {
    val held = previous.firstOrNull { it.part == HomeBPart.TODAY } ?: return false
    val now = next.firstOrNull { it.part == HomeBPart.TODAY } ?: return false
    return now.height > held.height
}

/** The sections of [layout] that have data: a held slot with no data stays empty, data without a slot waits. */
fun drawnSections(
    layout: List<HomeBSection>,
    state: HomePicksState,
): List<HomeBSection> = layout.filter { homeBPartHasData(it.part, state) }
