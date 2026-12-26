/*
 * MetroLoop (Metrolist fork), GPL-3.0.
 * T51: pure placement, tap rules and title fit for "Three for today". Every rectangle is the mockup's zero-tilt
 * projected screen box in design units, ordered back-to-front so panel 3 draws over 2 over 1.
 */

package com.metrolist.shared.ui.metroloop.home.b

import com.metrolist.shared.model.AlbumItem
import com.metrolist.shared.model.ArtistItem
import com.metrolist.shared.model.BrowseItem
import com.metrolist.shared.model.EpisodeItem
import com.metrolist.shared.model.PlaylistItem
import com.metrolist.shared.model.PodcastItem
import com.metrolist.shared.model.SongItem
import com.metrolist.shared.ui.metroloop.home.picks.PickKind
import com.metrolist.shared.ui.metroloop.home.picks.TodayPick

/** One panel's place and type scale in "Three for today", in design units. */
data class PanelSpot(
    val kind: PickKind,
    val x: Float,
    val y: Float,
    val w: Float,
    val h: Float,
    val z: Float,
    val dark: Boolean,
    val titleSp: Float,
    val picture: Float,
    /** T138: sideways the big panel's picture is wider than tall, and the back panel shows more of its start. */
    val pictureWidth: Float = picture,
    val padStart: Float = if (kind == PickKind.SOMEWHERE_NEAR) NEAR_PAD_START else PANEL_PAD_START,
)

/** Go deeper covers the first units of Somewhere near, so its text starts further in. */
private const val NEAR_PAD_START = 40f
private const val PANEL_PAD_START = 16f

/** What tapping a "Three for today" panel does, following design doc section 3.3. */
enum class TodayTap {
    OPEN_ALBUM,
    OPEN_ARTIST,
    PLAY_SONG,
    OPEN_PLAYLIST,
}

/** Result of fitting a title within its vertical budget down to its floor size. */
data class FittedTitle(
    val sp: Float,
    val ellipsize: Boolean,
    val maxLines: Int = PANEL_TITLE_MAX_LINES,
)

/** Measured height and visual overflow of a title at one candidate size and line limit. */
data class TitleMeasure(
    val height: Float,
    val overflow: Boolean,
)

const val PANEL_TITLE_MIN_SP = 16f
const val PANEL_TITLE_MAX_LINES = 2
private const val PANEL_TITLE_STEP_SP = 1f

// Back-to-front order (z: -60, +20, +80) using the zero-tilt projected rects from measurements section 5.
private val ALL_SPOTS =
    listOf(
        PanelSpot(
            kind = PickKind.SOMEWHERE_NEAR,
            x = 235.4f,
            y = 81.1f,
            w = 146.3f,
            h = 217.5f,
            z = -60f,
            dark = true,
            titleSp = 24f,
            picture = 84f,
        ),
        PanelSpot(
            kind = PickKind.GO_DEEPER,
            x = 16.0f,
            y = 108.9f,
            w = 245.5f,
            h = 345.7f,
            z = 20f,
            dark = false,
            titleSp = 52f,
            picture = 206f,
        ),
        PanelSpot(
            kind = PickKind.COME_BACK,
            x = 185.0f,
            y = 406.1f,
            w = 199.8f,
            h = 160.2f,
            z = 80f,
            dark = false,
            titleSp = 27f,
            picture = 62f,
        ),
    )

/** The height of the whole "Three for today" scene when all three panels are there, from the mockup. */
const val TODAY_SCENE_FULL_HEIGHT = 590f

/** Where the first shown panel's top sits: the top of the mockup's first slot, just under the heading. */
private const val FIRST_PANEL_TOP = 81.1f

/** Space left under the lowest panel: the mockup's 590 minus the lowest panel's bottom (406.1 + 160.2). */
private const val SCENE_BOTTOM_MARGIN = 23.7f

/**
 * Present picks in back-to-front order, closed up. The mockup draws only three panels, so it has no answer for fewer; the
 * rule chosen here: with all three, the places are the mockup's exactly. With fewer, the top shown panel sits at the first
 * slot's top (just under the heading) and each next one keeps the mockup's distance from the one above it, so no hole is
 * left where a kind is missing. Sizes and sides never change, only the top.
 */
fun todayPanels(picks: List<TodayPick>): List<PanelSpot> {
    if (picks.isEmpty()) return emptyList()
    val present = picks.mapTo(HashSet(picks.size)) { it.kind }
    val shown = ALL_SPOTS.filter { it.kind in present }
    if (shown.size == ALL_SPOTS.size) return shown
    val placed = ArrayList<PanelSpot>(shown.size)
    for (spot in shown) {
        val before = placed.lastOrNull()
        val y = if (before == null) FIRST_PANEL_TOP else before.y + panelStep(before.kind, spot.kind)
        placed += spot.copy(y = y)
    }
    return placed
}

/** The scene's height for [picks]: the mockup's 590 with all three panels, else just under the lowest panel. */
fun todaySceneHeight(picks: List<TodayPick>): Float {
    val spots = todayPanels(picks)
    if (spots.size == ALL_SPOTS.size) return TODAY_SCENE_FULL_HEIGHT
    return (spots.maxOfOrNull { it.y + it.h } ?: 0f) + SCENE_BOTTOM_MARGIN
}

/** T138: the scene in a sideways page's right column: this high, and drawn no wider than this. */
const val TODAY_SIDEWAYS_HEIGHT = 246f
private const val TODAY_SIDEWAYS_MAX = 420f

/**
 * T138: the panels in a scene [column] units wide, back to front, each still over the last one's corner. The places belong to the
 * scene, not to the kinds: with fewer picks the big front panel and then the dark one are filled first, so nothing is left open.
 */
fun todaySidewaysPanels(
    picks: List<TodayPick>,
    column: Float,
): List<PanelSpot> {
    val w = minOf(column, TODAY_SIDEWAYS_MAX)
    val present = picks.mapTo(HashSet(picks.size)) { it.kind }
    val kinds = listOf(PickKind.GO_DEEPER, PickKind.SOMEWHERE_NEAR, PickKind.COME_BACK).filter { it in present }
    val bigWidth = if (kinds.size == 1) w else w - 138f
    val spots =
        kinds.mapIndexed { index, kind ->
            when (index) {
                0 -> {
                    PanelSpot(
                        kind,
                        0f,
                        14f,
                        bigWidth,
                        224f,
                        20f,
                        dark = false,
                        titleSp = 34f,
                        picture = 98f,
                        pictureWidth = 162f,
                        padStart = 16f,
                    )
                }

                1 -> {
                    PanelSpot(
                        kind,
                        w - 150f,
                        0f,
                        150f,
                        176f,
                        -60f,
                        dark = true,
                        titleSp = 22f,
                        picture = 78f,
                        padStart = 28f,
                    )
                }

                else -> {
                    PanelSpot(
                        kind,
                        w - 172f,
                        140f,
                        166f,
                        103f,
                        80f,
                        dark = false,
                        titleSp = 20f,
                        picture = 50f,
                        padStart = 14f,
                    )
                }
            }
        }
    return spots.sortedBy { it.z }
}

private fun panelStep(
    above: PickKind,
    below: PickKind,
): Float {
    val a = ALL_SPOTS.first { it.kind == above }
    val b = ALL_SPOTS.first { it.kind == below }
    return if (above == PickKind.SOMEWHERE_NEAR && below == PickKind.COME_BACK) {
        // The mockup never puts these two next to each other. Come back is wider than Somewhere near's picture and lies
        // across all of it, so it may cover the same share of that picture as it covers of Go deeper's in the mockup.
        a.h - mockupPictureCover() * a.picture
    } else {
        b.y - a.y
    }
}

/** The share of Go deeper's picture that Come back covers in the mockup (its picture is square, at the panel's bottom right). */
private fun mockupPictureCover(): Float {
    val deeper = ALL_SPOTS[1]
    val back = ALL_SPOTS[2]
    val width = minOf(deeper.x + deeper.w - back.x, deeper.picture)
    val height = minOf(deeper.y + deeper.h - back.y, deeper.picture)
    return width * height / (deeper.picture * deeper.picture)
}

/** Albums open their album page (including Go deeper), artists open their artist page, songs play, playlists open. */
fun todayTap(pick: TodayPick): TodayTap =
    when (pick.item) {
        is AlbumItem -> TodayTap.OPEN_ALBUM
        is ArtistItem -> TodayTap.OPEN_ARTIST
        is SongItem, is EpisodeItem -> TodayTap.PLAY_SONG
        is PlaylistItem, is PodcastItem, is BrowseItem -> TodayTap.OPEN_PLAYLIST
    }

/**
 * T153: whether one of the line breaks at [lineEnds] falls inside a word of [title], as "Saltglas / s" does. A break
 * after a space or a hyphen is a normal one, and scripts written without spaces (Thai, Chinese, Japanese) may break anywhere.
 */
fun splitsAWord(
    title: String,
    lineEnds: List<Int>,
): Boolean =
    lineEnds.any { end ->
        end in 1 until title.length && title[end - 1].isSpacedLetter() && title[end].isSpacedLetter()
    }

private fun Char.isSpacedLetter() = isLetterOrDigit() && (this < '\u0E00' || this in '\u1E00'..'\u1FFF')

/** Largest title size for [spot] down to [PANEL_TITLE_MIN_SP] where [fits] holds; flags ellipsis if the floor still overflows. */
fun fitPanelTitle(
    spot: PanelSpot,
    fits: (Float) -> Boolean,
): FittedTitle {
    val sp = fitTextSize(spot.titleSp, PANEL_TITLE_MIN_SP, PANEL_TITLE_STEP_SP, fits)
    return FittedTitle(sp = sp, ellipsize = !fits(sp), maxLines = PANEL_TITLE_MAX_LINES)
}

/**
 * Fits a title from [maxSp] down to [minSp] inside [availableHeight], capping the rendered line count to how many
 * [minSp] lines actually fit so a title at the floor never overlaps the reason line or picture below it.
 */
fun fitTitleForBudget(
    maxSp: Float,
    minSp: Float,
    stepSp: Float,
    maxLines: Int,
    availableHeight: Float,
    oneLineFloorHeight: Float,
    measure: (sp: Float, maxLines: Int) -> TitleMeasure,
): FittedTitle {
    val budgetLines =
        if (oneLineFloorHeight > 0f) {
            (availableHeight / oneLineFloorHeight).toInt().coerceIn(1, maxLines)
        } else {
            1
        }

    fun fitsAt(
        sp: Float,
        lines: Int,
    ): Boolean {
        val measured = measure(sp, lines)
        return !measured.overflow && measured.height <= availableHeight
    }

    val sp = fitTextSize(maxSp, minSp, stepSp) { candidate -> fitsAt(candidate, budgetLines) }
    val lastMeasure = measure(sp, budgetLines)
    val fits = !lastMeasure.overflow && lastMeasure.height <= availableHeight
    val finalLines =
        if (!fits && budgetLines > 1 && lastMeasure.height > availableHeight) {
            1
        } else {
            budgetLines
        }
    val finalFits = if (finalLines == budgetLines) fits else fitsAt(sp, finalLines)
    return FittedTitle(sp = sp, ellipsize = !finalFits, maxLines = finalLines)
}
