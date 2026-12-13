/*
 * MetroLoop (Metrolist fork), GPL-3.0.
 * T76: the pure numbers behind Your shows in style B (Slate, mockup option B6, the slim list). Waiting shows are one
 * floating panel per row, in scenes of at most eight rows; every caught-up show goes into ONE panel that is never split,
 * sits at depth zero and tilts a quarter as much as the other scenes. All positions are design units (a 392 wide phone),
 * measured from the top of the Your shows part.
 */

package com.metrolist.shared.ui.metroloop.home.b

import com.metrolist.shared.ui.metroloop.home.podcasts.ShowStatus
import com.metrolist.shared.ui.metroloop.home.podcasts.chipRowCount

const val SHOWS_PANEL_LEFT = 20f
const val SHOWS_PANEL_WIDTH = 352f
const val SHOWS_ROW_HEIGHT = 56f
const val SHOWS_ROW_STEP = 64f
const val SHOWS_FIRST_ROW_TOP = 4f

/** A scene holds at most this many rows: one very tall 3D scene bends its far ends. */
const val SHOWS_SCENE_MAX_ROWS = 8

/** A rows scene is its rows plus 16. */
const val SHOWS_SCENE_EXTRA = 16f

/** The depth each row floats at, repeating every six rows (the mockup's 0, 10, 4, 12, 2, 8). */
private val ROW_DEPTHS = floatArrayOf(0f, 10f, 4f, 12f, 2f, 8f)

fun showsRowDepth(indexInScene: Int): Float = ROW_DEPTHS[indexInScene.mod(ROW_DEPTHS.size)]

// The caught-up panel: 6 under its scene's top, 12 and 14 of padding, a 12.5 sp title (17.5 high, 4 above the chips), and
// chips 48 high with 8 between them. Its scene ends 32 under the panel.
const val SHOWS_CAUGHT_PANEL_TOP = 6f
const val SHOWS_CAUGHT_PAD_TOP = 12f
const val SHOWS_CAUGHT_PAD_BOTTOM = 14f
const val SHOWS_CAUGHT_PAD_X = 14f
const val SHOWS_CAUGHT_TITLE_HEIGHT = 17.5f
const val SHOWS_CAUGHT_TITLE_GAP = 4f
const val SHOWS_CHIP_HEIGHT = 48f
const val SHOWS_CHIP_GAP = 8f
const val SHOWS_CHIP_COVER = 32f
const val SHOWS_CHIP_PAD_START = 6f
const val SHOWS_CHIP_PAD_END = 12f
const val SHOWS_CHIP_COVER_GAP = 8f
const val SHOWS_CAUGHT_SCENE_BOTTOM = 32f

/** What a chip's name takes per letter when the rows are counted: a little over what 14 sp bold needs. */
const val SHOWS_CHIP_LETTER = 7.6f

/** The caught-up panel's tilt, as a share of the normal tilt. */
const val SHOWS_FLAT_TILT_SHARE = 0.25f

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
    ) : ShowsScene

    /** The one caught-up panel, drawn at depth zero. */
    data class Caught(
        override val top: Float,
        override val height: Float,
        val panelHeight: Float,
    ) : ShowsScene
}

/** A caught-up chip's width for [name], as the row count assumes it. */
fun showsChipWidth(name: String): Float {
    val fixed = SHOWS_CHIP_PAD_START + SHOWS_CHIP_COVER + SHOWS_CHIP_COVER_GAP + SHOWS_CHIP_PAD_END
    return fixed + name.length * SHOWS_CHIP_LETTER
}

/** The caught-up panel's height for [names]: padding, title and the chip rows. */
fun showsCaughtPanelHeight(names: List<String>): Float {
    val rows = chipRowCount(names.map { showsChipWidth(it) }, SHOWS_PANEL_WIDTH - 2 * SHOWS_CAUGHT_PAD_X, SHOWS_CHIP_GAP)
    return SHOWS_CAUGHT_PAD_TOP + SHOWS_CAUGHT_TITLE_HEIGHT + SHOWS_CAUGHT_TITLE_GAP +
        rows * SHOWS_CHIP_HEIGHT + (rows - 1) * SHOWS_CHIP_GAP + SHOWS_CAUGHT_PAD_BOTTOM
}

/**
 * The scenes for [waiting] rows and the caught-up [names], top to bottom from [PODCAST_LIST_ROWS_TOP]: rows scenes of at
 * most [SHOWS_SCENE_MAX_ROWS], then one caught-up scene when [names] is not empty. Nothing at all for no shows.
 */
fun podcastShowsScenes(
    waiting: Int,
    names: List<String>,
): List<ShowsScene> {
    val out = ArrayList<ShowsScene>()
    var y = PODCAST_LIST_ROWS_TOP
    var first = 0
    while (first < waiting) {
        val count = minOf(SHOWS_SCENE_MAX_ROWS, waiting - first)
        val height = count * SHOWS_ROW_STEP + SHOWS_SCENE_EXTRA
        out += ShowsScene.Rows(y, height, first, count)
        y += height
        first += count
    }
    if (names.isNotEmpty()) {
        val panel = showsCaughtPanelHeight(names)
        val height = SHOWS_CAUGHT_PANEL_TOP + panel + SHOWS_CAUGHT_SCENE_BOTTOM
        out += ShowsScene.Caught(y, height, panel)
    }
    return out
}

/** The scenes for [statuses]: the waiting ones as rows, the caught-up ones' names in their given order. */
fun podcastShowsScenes(statuses: List<ShowStatus>): List<ShowsScene> =
    podcastShowsScenes(statuses.count { it.waiting }, statuses.filterNot { it.waiting }.map { it.show.title })

/** The height of the whole Your shows part for [statuses]; null for no shows. */
fun podcastShowsHeight(statuses: List<ShowStatus>): Float? {
    if (statuses.isEmpty()) return null
    val scenes = podcastShowsScenes(statuses)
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
