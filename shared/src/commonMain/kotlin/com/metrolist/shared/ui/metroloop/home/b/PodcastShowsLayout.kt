/*
 * MetroLoop (Metrolist fork), GPL-3.0.
 * T76/T80: the pure numbers behind Your shows in style B (Slate, round 19 option 3). Rows are floating panels, in scenes of
 * at most eight rows: part-played rows (full width), one scene group per day with the day of the month on its left, then the
 * rest; the merged chip grid is ONE flat panel under a small "Library" title and is never split. All positions are design
 * units (a 392 wide phone), measured from the top of the Your shows part. The drawing reads these functions and nothing
 * else for its sizes, so a row or chip is exactly as tall as the layout says at every phone width and text size.
 */

package com.metrolist.shared.ui.metroloop.home.b

import com.metrolist.shared.ui.metroloop.home.podcasts.ShowChip
import com.metrolist.shared.ui.metroloop.home.podcasts.ShowStatus
import com.metrolist.shared.ui.metroloop.home.podcasts.ShowsMetrics
import com.metrolist.shared.ui.metroloop.home.podcasts.YourShowsModel
import com.metrolist.shared.ui.metroloop.home.podcasts.chipGridRows
import kotlinx.datetime.LocalDate

const val SHOWS_PANEL_LEFT = 20f
const val SHOWS_PANEL_WIDTH = 352f

/** Rows under a day number sit to its right: x 88, 284 wide. */
const val SHOWS_DAY_ROW_LEFT = 88f
const val SHOWS_DAY_ROW_WIDTH = 284f

/** The day of the month, drawn at the left of its group: x 20, 60 wide, 10 under its first row's top (mockup: 14 in the scene), up to 46 sp. */
const val SHOWS_DAY_NUMBER_LEFT = 20f
const val SHOWS_DAY_NUMBER_WIDTH = 60f
const val SHOWS_DAY_NUMBER_TOP = 10f
const val SHOWS_DAY_NUMBER_MAX_SP = 46f
const val SHOWS_DAY_NUMBER_MIN_SP = 14f

/** The widest a bold digit is, in em, with a safety margin; the smallest day number must still fit its column with it. */
const val SHOWS_DIGIT_MAX_EM = 0.62f

/**
 * The width in dp the two digits of the day of the month need at their SMALLEST size at [m]: the size the drawing falls
 * back to when nothing larger fits, and the phone's text size applied. The column is [SHOWS_DAY_NUMBER_WIDTH] units wide,
 * so this must never be more than [showsDayNumberColumnDp].
 */
fun showsDayNumberSmallestDp(m: ShowsMetrics): Float = 2f * SHOWS_DIGIT_MAX_EM * m.sp(SHOWS_DAY_NUMBER_MIN_SP) * m.fontScale

/** The day number column's width in dp at [m]. */
fun showsDayNumberColumnDp(m: ShowsMetrics): Float = SHOWS_DAY_NUMBER_WIDTH * m.scale

// A waiting row: 72 high with a 50 play button; a suggested row (Popular on YouTube Music) stays the slim 56.
const val SHOWS_ROW_HEIGHT = 72f
const val SHOWS_ROW_GAP = 12f
const val SHOWS_SUGGESTED_ROW_HEIGHT = 56f
const val SHOWS_SUGGESTED_ROW_GAP = 8f
const val SHOWS_FIRST_ROW_TOP = 4f
const val SHOWS_ROW_COVER = 46f
const val SHOWS_ROW_PAD_START = 10f
const val SHOWS_ROW_PAD_END = 11f
const val SHOWS_ROW_GAP_INSIDE = 12f
const val SHOWS_PLAY_SIZE = 50f
const val SHOWS_PLAY_LEFT = 8f
const val SHOWS_ROW_PAD_Y = 8f
const val SHOWS_NAME_SP = 16f
const val SHOWS_NAME_LINE = 1.15f
const val SHOWS_FACT_SP = 12.5f
const val SHOWS_FACT_LINE = 1.3f
const val SHOWS_FACT_GAP = 2f
const val SHOWS_TITLE_SP = 12.5f
const val SHOWS_CHIP_SP = 14f
const val SHOWS_SORT_BOX = 48f
const val SHOWS_SORT_GLYPH = 26f

/** A scene holds at most this many rows: one very tall 3D scene bends its far ends. */
const val SHOWS_SCENE_MAX_ROWS = 8

/** A rows scene is its label, its rows (and the gaps) plus 16. */
const val SHOWS_SCENE_EXTRA = 16f

/** The "Part-played" label above its rows: 10 under the scene's top, then 6 to the rows. */
const val SHOWS_LABEL_TOP = 10f
const val SHOWS_LABEL_GAP = 6f

/** The depth each row floats at, repeating every six rows (the mockup's 0, 10, 4, 12, 2, 8). */
private val ROW_DEPTHS = floatArrayOf(0f, 10f, 4f, 12f, 2f, 8f)

fun showsRowDepth(indexInScene: Int): Float = ROW_DEPTHS[indexInScene.mod(ROW_DEPTHS.size)]

// The chip panel: 6 under its scene's top, 12 above its title and 14 below its last chip, a 12.5 sp title with 4 under it,
// then a fixed grid of two columns of chips 48 high with 8 between them. Its scene ends 32 under the panel.
const val SHOWS_CAUGHT_PANEL_TOP = 6f
const val SHOWS_CAUGHT_PAD_TOP = 12f
const val SHOWS_CAUGHT_PAD_BOTTOM = 14f
const val SHOWS_CAUGHT_PAD_X = 14f
const val SHOWS_CAUGHT_TITLE_GAP = 4f
const val SHOWS_CHIP_HEIGHT = 48f
const val SHOWS_CHIP_GAP = 8f
const val SHOWS_CHIP_COVER = 32f
const val SHOWS_CHIP_PAD_START = 6f
const val SHOWS_CHIP_PAD_END = 12f
const val SHOWS_CHIP_COVER_GAP = 8f
const val SHOWS_CAUGHT_SCENE_BOTTOM = 32f
const val SHOWS_DOT = 8f

/** The chip panel's tilt, as a share of the normal tilt. */
const val SHOWS_FLAT_TILT_SHARE = 0.25f

/** T77: the "Nothing new in N days." line under the heading: 14 sp, drawn 6 above the rows' usual top, and 8 of room under it. */
const val SHOWS_NOTE_SP = 14f
const val SHOWS_NOTE_LINE = 1.4f
const val SHOWS_NOTE_TOP = PODCAST_LIST_ROWS_TOP - 6f
const val SHOWS_NOTE_GAP = 8f

/** What the note pushes the scenes down by at [m]: its line and the gap under it, less the 6 it starts above the rows' top. */
fun showsNoteBlock(m: ShowsMetrics): Float = m.lineUnits(SHOWS_NOTE_SP, SHOWS_NOTE_LINE) + SHOWS_NOTE_GAP - 6f

/** The play button of a row: 50 design units, but never under 48 dp (the touch area is the whole circle). */
fun showsPlaySize(m: ShowsMetrics): Float = m.tap(SHOWS_PLAY_SIZE)

/** A waiting row's height: 72, or what its two lines need at this text size, and never under 48 dp or the play button. */
fun showsRowHeight(m: ShowsMetrics): Float {
    val text =
        m.lineUnits(SHOWS_NAME_SP, SHOWS_NAME_LINE) + m.lineUnits(SHOWS_FACT_SP, SHOWS_FACT_LINE) + SHOWS_FACT_GAP
    return m.tap(maxOf(SHOWS_ROW_HEIGHT, text + 2 * SHOWS_ROW_PAD_Y, showsPlaySize(m) + 2 * SHOWS_ROW_PAD_Y))
}

/** One row's step: its height and the gap to the next. */
fun showsRowStep(m: ShowsMetrics): Float = showsRowHeight(m) + SHOWS_ROW_GAP

/** A suggested row's height (one line, no play button): 56, or its name plus padding, and never under 48 dp. */
fun showsSuggestedRowHeight(m: ShowsMetrics): Float =
    m.tap(
        maxOf(
            SHOWS_SUGGESTED_ROW_HEIGHT,
            m.lineUnits(SHOWS_NAME_SP, SHOWS_NAME_LINE) + 2 * SHOWS_ROW_PAD_Y,
        ),
    )

fun showsSuggestedRowStep(m: ShowsMetrics): Float = showsSuggestedRowHeight(m) + SHOWS_SUGGESTED_ROW_GAP

/** A chip's height: 48, or one line of its name plus 12, and never under 48 dp. */
fun showsChipHeight(m: ShowsMetrics): Float = m.tap(maxOf(SHOWS_CHIP_HEIGHT, m.lineUnits(SHOWS_CHIP_SP, 1.4f) + 12f))

/** A small title's height (the chip panel's "Library", the "Part-played" label) at this text size. */
fun showsTitleHeight(m: ShowsMetrics): Float = m.lineUnits(SHOWS_TITLE_SP, 1.4f)

/** What a rows scene is for. */
enum class ShowsRowsKind { LEADING, DAY, TRAILING }

/** A scene of Your shows: its [top] and [height] in the part, and what it holds. */
sealed interface ShowsScene {
    val top: Float
    val height: Float

    /**
     * [shows] rows. A DAY scene carries [day]; [numbered] is true for the first scene of a day, which draws the day of the
     * month. [labelled] is true for the first TRAILING scene, which draws "Part-played" in [labelBlock] units at its top.
     * [left] and [width] are where the rows sit; [first] is the index of the first row in its list.
     */
    data class Rows(
        override val top: Float,
        override val height: Float,
        val kind: ShowsRowsKind,
        val day: LocalDate?,
        val numbered: Boolean,
        val labelled: Boolean,
        val labelBlock: Float,
        val shows: List<ShowStatus>,
        val rowHeight: Float,
        val step: Float,
        val left: Float,
        val width: Float,
    ) : ShowsScene {
        /** Where the first row sits inside the scene. */
        val firstRowTop: Float get() = labelBlock + SHOWS_FIRST_ROW_TOP
    }

    /** The one flat chip panel with [rows] rows of chips. */
    data class Chips(
        override val top: Float,
        override val height: Float,
        val panelHeight: Float,
        val chipHeight: Float,
        val titleHeight: Float,
        val chips: List<ShowChip>,
        val rows: Int,
    ) : ShowsScene
}

/** The chip panel's height for [count] chips: padding, title, the gap under it and the chip rows. */
fun showsChipPanelHeight(
    count: Int,
    m: ShowsMetrics = ShowsMetrics(),
): Float {
    val rows = chipGridRows(count)
    return SHOWS_CAUGHT_PAD_TOP + showsTitleHeight(m) + SHOWS_CAUGHT_TITLE_GAP +
        rows * showsChipHeight(m) + (rows - 1).coerceAtLeast(0) * SHOWS_CHIP_GAP + SHOWS_CAUGHT_PAD_BOTTOM
}

private fun rowsSceneHeight(
    rows: Int,
    labelBlock: Float,
    step: Float,
): Float = labelBlock + rows * step + SHOWS_SCENE_EXTRA

/** The space the "Part-played" label takes at the top of its scene. */
fun showsLabelBlock(m: ShowsMetrics): Float = SHOWS_LABEL_TOP + showsTitleHeight(m) + SHOWS_LABEL_GAP

/**
 * The scenes of [model], top to bottom from [PODCAST_LIST_ROWS_TOP]: part-played rows (Time left), each day's rows, the
 * labelled part-played rows (New first), then one chip panel when there are chips. Every list of rows is cut into scenes
 * of at most [SHOWS_SCENE_MAX_ROWS]; nothing at all for an empty model.
 */
fun podcastShowsScenes(
    model: YourShowsModel,
    m: ShowsMetrics = ShowsMetrics(),
    note: Boolean = false,
): List<ShowsScene> {
    val out = ArrayList<ShowsScene>()
    var y = PODCAST_LIST_ROWS_TOP + if (note) showsNoteBlock(m) else 0f
    val rowHeight = showsRowHeight(m)
    val step = showsRowStep(m)

    fun rows(
        kind: ShowsRowsKind,
        day: LocalDate?,
        shows: List<ShowStatus>,
        label: Boolean,
    ) {
        val left = if (kind == ShowsRowsKind.DAY) SHOWS_DAY_ROW_LEFT else SHOWS_PANEL_LEFT
        val width = if (kind == ShowsRowsKind.DAY) SHOWS_DAY_ROW_WIDTH else SHOWS_PANEL_WIDTH
        shows.chunked(SHOWS_SCENE_MAX_ROWS).forEachIndexed { index, chunk ->
            val labelled = label && index == 0
            val block = if (labelled) showsLabelBlock(m) else 0f
            val height = rowsSceneHeight(chunk.size, block, step)
            out += ShowsScene.Rows(y, height, kind, day, index == 0, labelled, block, chunk, rowHeight, step, left, width)
            y += height
        }
    }
    rows(ShowsRowsKind.LEADING, null, model.leading, label = false)
    for (group in model.groups) rows(ShowsRowsKind.DAY, group.day, group.shows, label = false)
    rows(ShowsRowsKind.TRAILING, null, model.trailing, label = true)
    if (model.chips.isNotEmpty()) {
        val panel = showsChipPanelHeight(model.chips.size, m)
        val height = SHOWS_CAUGHT_PANEL_TOP + panel + SHOWS_CAUGHT_SCENE_BOTTOM
        out += ShowsScene.Chips(y, height, panel, showsChipHeight(m), showsTitleHeight(m), model.chips, chipGridRows(model.chips.size))
    }
    return out
}

/** The height of the whole Your shows part for [model]; null when there is nothing to show. */
fun podcastShowsHeight(
    model: YourShowsModel,
    m: ShowsMetrics = ShowsMetrics(),
    note: Boolean = false,
): Float? {
    if (model.isEmpty) return null
    return podcastShowsScenes(model, m, note).lastOrNull()?.let { it.top + it.height } ?: PODCAST_LIST_ROWS_TOP
}

/** The scenes of the Popular on YouTube Music part: [count] slim rows, in scenes of at most eight, no chips. */
fun podcastSuggestedScenes(
    count: Int,
    m: ShowsMetrics = ShowsMetrics(),
): List<ShowsScene.Rows> {
    val out = ArrayList<ShowsScene.Rows>()
    var y = PODCAST_LIST_ROWS_TOP
    var first = 0
    val rowHeight = showsSuggestedRowHeight(m)
    val step = showsSuggestedRowStep(m)
    while (first < count) {
        val rows = minOf(SHOWS_SCENE_MAX_ROWS, count - first)
        val height = rowsSceneHeight(rows, 0f, step)
        out +=
            ShowsScene.Rows(
                y,
                height,
                ShowsRowsKind.LEADING,
                null,
                false,
                false,
                0f,
                emptyList(),
                rowHeight,
                step,
                SHOWS_PANEL_LEFT,
                SHOWS_PANEL_WIDTH,
            )
        y += height
        first += rows
    }
    return out
}

/** Only the scenes that fit whole in a held slot of [height]: a scene is never cut in two. */
fun showsScenesThatFit(
    scenes: List<ShowsScene>,
    height: Float,
): List<ShowsScene> = scenes.filter { it.top + it.height <= height + 0.01f }

/** The tilt of the chip scene: a quarter of what [sceneTiltX] gives. */
fun flatSceneTilt(
    sceneTop: Float,
    sceneHeight: Float,
    scroll: Float,
    animationsOn: Boolean,
): Float = sceneTiltX(sceneTop, sceneHeight, scroll, animationsOn) * SHOWS_FLAT_TILT_SHARE

/** The sort icon's tap box in the part: [left] and [top] in design units, [size] square (never under 48 dp). */
data class ShowsSortBox(
    val left: Float,
    val top: Float,
    val size: Float,
)

/**
 * The invisible tap box of the sort icon. The 26 unit glyph is centred in it and its right edge lines up with the panels'
 * right edge (x 372); the box is centred on the heading line, which starts 34 under the part's top and is 33.6 high.
 */
fun showsSortBox(m: ShowsMetrics): ShowsSortBox {
    val size = m.tap(SHOWS_SORT_BOX)
    val panelRight = SHOWS_PANEL_LEFT + SHOWS_PANEL_WIDTH
    val left = panelRight + (size - SHOWS_SORT_GLYPH) / 2f - size
    val top = PODCAST_LIST_HEADING_TOP + PODCAST_HEADING_LINE / 2f - size / 2f
    return ShowsSortBox(left, top, size)
}

/** The x where the heading must end: where the sort box starts, so the two never cross. */
fun showsHeadingEnd(m: ShowsMetrics): Float = showsSortBox(m).left

/** What the heading leaves free at its right (beside its usual 20 side margin) for the sort box. */
fun showsHeadingReserve(m: ShowsMetrics): Float = (SHOWS_HEADING_VIEW - SHOWS_HEADING_SIDE - showsHeadingEnd(m)).coerceAtLeast(0f)

private const val SHOWS_HEADING_VIEW = 392f
private const val SHOWS_HEADING_SIDE = 20f

/** A section heading's line (24 sp at line height 1.4), in design units. */
const val PODCAST_HEADING_LINE = 33.6f
