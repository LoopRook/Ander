/*
 * MetroLoop (Metrolist fork), GPL-3.0.
 * T76: the pure numbers behind Your shows in style B (Slate, mockup option B6, the slim list). Waiting shows are one
 * floating panel per row, in scenes of at most eight rows; every caught-up show goes into ONE panel that is never split,
 * sits at depth zero and tilts a quarter as much as the other scenes. All positions are design units (a 392 wide phone),
 * measured from the top of the Your shows part.
 */

package com.metrolist.shared.ui.metroloop.home.b

import com.metrolist.shared.ui.metroloop.home.podcasts.ShowStatus
import com.metrolist.shared.ui.metroloop.home.podcasts.ShowsMetrics
import com.metrolist.shared.ui.metroloop.home.podcasts.chipGridRows

const val SHOWS_PANEL_LEFT = 20f
const val SHOWS_PANEL_WIDTH = 352f
const val SHOWS_ROW_HEIGHT = 56f
const val SHOWS_ROW_GAP = 8f
const val SHOWS_FIRST_ROW_TOP = 4f
const val SHOWS_NAME_SP = 15f
const val SHOWS_NAME_LINE = 1.15f
const val SHOWS_FACT_SP = 12.5f
const val SHOWS_FACT_LINE = 1.3f
const val SHOWS_TITLE_SP = 12.5f
const val SHOWS_CHIP_SP = 14f

/** A scene holds at most this many rows: one very tall 3D scene bends its far ends. */
const val SHOWS_SCENE_MAX_ROWS = 8

/** A rows scene is its rows (and the gaps) plus 16. */
const val SHOWS_SCENE_EXTRA = 16f

/** The depth each row floats at, repeating every six rows (the mockup's 0, 10, 4, 12, 2, 8). */
private val ROW_DEPTHS = floatArrayOf(0f, 10f, 4f, 12f, 2f, 8f)

fun showsRowDepth(indexInScene: Int): Float = ROW_DEPTHS[indexInScene.mod(ROW_DEPTHS.size)]

// The caught-up panel: 6 under its scene's top, 12 and 14 of padding, a 12.5 sp title (17.5 high at normal text, 4 above
// the chips) and a fixed grid of two columns of chips 48 high with 8 between them. Its scene ends 32 under the panel.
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

/** The caught-up panel's tilt, as a share of the normal tilt. */
const val SHOWS_FLAT_TILT_SHARE = 0.25f

/** A row's height: 56, or what its two lines need at this text size, and never under 48 dp. */
fun showsRowHeight(m: ShowsMetrics): Float {
    val text = m.text(SHOWS_NAME_SP * SHOWS_NAME_LINE + SHOWS_FACT_SP * SHOWS_FACT_LINE) + m.units(2f)
    return m.tap(maxOf(SHOWS_ROW_HEIGHT, text + 8f))
}

/** One row's step: its height and the gap to the next. */
fun showsRowStep(m: ShowsMetrics): Float = showsRowHeight(m) + SHOWS_ROW_GAP

/** A caught-up chip's height: 48, or one line of its name plus 12, and never under 48 dp. */
fun showsChipHeight(m: ShowsMetrics): Float = m.tap(maxOf(SHOWS_CHIP_HEIGHT, m.text(SHOWS_CHIP_SP * 1.4f) + 12f))

/** The caught-up title's height at this text size. */
fun showsCaughtTitleHeight(m: ShowsMetrics): Float = m.text(SHOWS_TITLE_SP * 1.4f)

/** A scene of Your shows: its [top] and [height] in the part, and what it holds. */
sealed interface ShowsScene {
    val top: Float
    val height: Float

    /** [count] waiting rows, the first being row number [first] of the sorted list. */
    data class Rows(
        override val top: Float,
        override val height: Float,
        val first: Int,
        val count: Int,
        val rowHeight: Float,
        val step: Float,
    ) : ShowsScene

    /** The one caught-up panel, drawn at depth zero. */
    data class Caught(
        override val top: Float,
        override val height: Float,
        val panelHeight: Float,
        val chipHeight: Float,
        val titleHeight: Float,
    ) : ShowsScene
}

/** The caught-up panel's height for [count] shows: padding, title and the chip rows. */
fun showsCaughtPanelHeight(
    count: Int,
    m: ShowsMetrics = ShowsMetrics(),
): Float {
    val rows = chipGridRows(count)
    return SHOWS_CAUGHT_PAD_TOP + showsCaughtTitleHeight(m) + SHOWS_CAUGHT_TITLE_GAP +
        rows * showsChipHeight(m) + (rows - 1) * SHOWS_CHIP_GAP + SHOWS_CAUGHT_PAD_BOTTOM
}

/**
 * The scenes for [waiting] rows and [caught] shows, top to bottom from [PODCAST_LIST_ROWS_TOP]: rows scenes of at most
 * [SHOWS_SCENE_MAX_ROWS], then one caught-up scene when [caught] is above zero. Nothing at all for no shows.
 */
fun podcastShowsScenes(
    waiting: Int,
    caught: Int,
    m: ShowsMetrics = ShowsMetrics(),
): List<ShowsScene> {
    val out = ArrayList<ShowsScene>()
    var y = PODCAST_LIST_ROWS_TOP
    var first = 0
    val rowHeight = showsRowHeight(m)
    val step = showsRowStep(m)
    while (first < waiting) {
        val count = minOf(SHOWS_SCENE_MAX_ROWS, waiting - first)
        val height = count * step + SHOWS_SCENE_EXTRA
        out += ShowsScene.Rows(y, height, first, count, rowHeight, step)
        y += height
        first += count
    }
    if (caught > 0) {
        val panel = showsCaughtPanelHeight(caught, m)
        val height = SHOWS_CAUGHT_PANEL_TOP + panel + SHOWS_CAUGHT_SCENE_BOTTOM
        out += ShowsScene.Caught(y, height, panel, showsChipHeight(m), showsCaughtTitleHeight(m))
    }
    return out
}

/** The scenes for [statuses]: the waiting ones as rows, the caught-up ones in one panel. */
fun podcastShowsScenes(
    statuses: List<ShowStatus>,
    m: ShowsMetrics = ShowsMetrics(),
): List<ShowsScene> = podcastShowsScenes(statuses.count { it.waiting }, statuses.count { !it.waiting }, m)

/** The height of the whole Your shows part for [statuses]; null for no shows. */
fun podcastShowsHeight(
    statuses: List<ShowStatus>,
    m: ShowsMetrics = ShowsMetrics(),
): Float? {
    if (statuses.isEmpty()) return null
    val scenes = podcastShowsScenes(statuses, m)
    return scenes.lastOrNull()?.let { it.top + it.height } ?: PODCAST_LIST_ROWS_TOP
}

/** Only the scenes that fit whole in a held slot of [height]: a scene is never cut in two. */
fun showsScenesThatFit(
    scenes: List<ShowsScene>,
    height: Float,
): List<ShowsScene> = scenes.filter { it.top + it.height <= height + 0.01f }

/** The tilt of the caught-up scene: a quarter of what [sceneTiltX] gives. */
fun flatSceneTilt(
    sceneTop: Float,
    sceneHeight: Float,
    scroll: Float,
    animationsOn: Boolean,
): Float = sceneTiltX(sceneTop, sceneHeight, scroll, animationsOn) * SHOWS_FLAT_TILT_SHARE
