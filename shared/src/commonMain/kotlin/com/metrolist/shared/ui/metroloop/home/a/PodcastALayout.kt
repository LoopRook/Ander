/*
 * MetroLoop (Metrolist fork), GPL-3.0.
 * T63: the pure numbers and rules behind style A's podcast side (research/style-a-measurements.md sections 5 and 10).
 * Every position is a design unit from a 392 wide phone, measured from the top of its slot; [HomeAMetrics] turns one
 * into dp. The tap-to-swap order is ids only, so the episodes drawn are always the current ones.
 */

package com.metrolist.shared.ui.metroloop.home.a

import androidx.compose.ui.graphics.Color
import com.metrolist.shared.settings.HomeShowsLookA
import com.metrolist.shared.ui.metroloop.home.TEXT_CONTRAST
import com.metrolist.shared.ui.metroloop.home.b.PODCAST_CARRY_MAX
import com.metrolist.shared.ui.metroloop.home.b.resolveCarry
import com.metrolist.shared.ui.metroloop.home.b.wholeMinutes
import com.metrolist.shared.ui.metroloop.home.mixSrgb
import com.metrolist.shared.ui.metroloop.home.moveUntilReadable
import com.metrolist.shared.ui.metroloop.home.podcasts.Episode
import com.metrolist.shared.ui.metroloop.home.podcasts.PodcastHomeState
import com.metrolist.shared.ui.metroloop.home.podcasts.ShowStatus
import com.metrolist.shared.ui.metroloop.home.podcasts.ShowsMetrics
import com.metrolist.shared.ui.metroloop.home.podcasts.chipGridRows
import com.metrolist.shared.ui.metroloop.home.podcasts.leftMs
import kotlinx.datetime.LocalDate

// Carry on: the card fills the slot's 376, 12 in from each edge.
const val PODCAST_A_CARRY_LEFT = 12f
const val PODCAST_A_CARRY_WIDTH = 368f
const val PODCAST_A_CARRY_HEIGHT = 376f
const val PODCAST_A_CARRY_RADIUS = 32f
const val PODCAST_A_CARRY_PAD = 22f
const val PODCAST_A_CARRY_TITLE_CLEAR = 78f
const val PODCAST_A_CARRY_PLAY = 62f

/**
 * The play button sits inside the text block: 22 from the card's right edge (mockup page x 296, card-relative 284) and
 * 22 + 44 above its bottom.
 */
const val PODCAST_A_CARRY_PLAY_RIGHT = 22f
const val PODCAST_A_CARRY_PLAY_BOTTOM = 66f
const val PODCAST_A_PROGRESS_HEIGHT = 7f
const val PODCAST_A_PROGRESS_RADIUS = 4f

/** Section headings are 22 sp and the rows start 42.8 (30.8 heading, 12 gap) under the part's top. */
const val PODCAST_A_ROW_TOP = 42.8f
const val PODCAST_A_SIDE = 20f
const val PODCAST_A_ROW_GAP = 14f

// Also unfinished: 132 wide cards, 195.5 tall.
const val PODCAST_A_ALSO_ITEM = 132f
const val PODCAST_A_ALSO_COVER = 132f
const val PODCAST_A_ALSO_ROW_HEIGHT = 195.5f
const val PODCAST_A_ALSO_COVER_RADIUS = 16f
const val PODCAST_A_ALSO_BAR_HEIGHT = 4f

// How long have you got?: the panel is 368 x 214, 12 in from each edge, 20 of padding.
const val PODCAST_A_PANEL_LEFT = 12f
const val PODCAST_A_PANEL_WIDTH = 368f
const val PODCAST_A_PANEL_HEIGHT = 214f
const val PODCAST_A_PANEL_RADIUS = 32f
const val PODCAST_A_PANEL_PAD = 20f
const val PODCAST_A_PANEL_GAP = 18f
const val PODCAST_A_FIT_HEIGHT = 78f
const val PODCAST_A_FIT_RADIUS = 22f
const val PODCAST_A_FIT_GAP = 8f
const val PODCAST_A_FIT_NUMBER_SP = 34f
const val PODCAST_A_FIT_LABEL_SP = 12f
const val PODCAST_A_RESULT_COVER = 78f
const val PODCAST_A_RESULT_COVER_RADIUS = 16f
const val PODCAST_A_RESULT_PLAY = 54f
const val PODCAST_A_RESULT_GAP = 14f

/** The result row's fixed height, and the progress bar row it always reserves (empty for an unstarted episode). */
const val PODCAST_A_RESULT_HEIGHT = 78f
const val PODCAST_A_RESULT_BAR_HEIGHT = 4f
const val PODCAST_A_RESULT_BAR_GAP = 4f

// New episodes by day: 88 sp giant words, then the slabs from 118. At most twelve slabs, newest first, as style B
// caps its rows to what its slot can show.
const val PODCAST_A_NEW_MAX = 12
const val PODCAST_A_NEW_GIANT_SP = 88f
const val PODCAST_A_NEW_STRIP_TOP = 118f
const val PODCAST_A_SLAB_WIDTH = 312f
const val PODCAST_A_SLAB_HEIGHT = 350f
const val PODCAST_A_SLAB_GAP = 26f
const val PODCAST_A_SLAB_END_PAD = 60f

/** One slab step: 312 wide plus the 26 gap (the mockup's scrollLeft / 338). */
const val PODCAST_A_SLAB_STEP = PODCAST_A_SLAB_WIDTH + PODCAST_A_SLAB_GAP
const val PODCAST_A_SLAB_PICTURE = 282f
const val PODCAST_A_SLAB_PICTURE_RADIUS = 10f
const val PODCAST_A_CAPTION_WIDTH = 214f
const val PODCAST_A_CAPTION_BOTTOM = 8f
const val PODCAST_A_CAPTION_PAD_X = 18f
const val PODCAST_A_CAPTION_PAD_TOP = 16f
const val PODCAST_A_CAPTION_PAD_BOTTOM = 18f
const val PODCAST_A_CAPTION_RADIUS = 10f

/** The pictures slide 20 each way and the captions 46 as a slab passes (measurements section 5). */
const val PODCAST_A_PICTURE_PARALLAX = 20f
const val PODCAST_A_CAPTION_PARALLAX = 46f

// Your shows: 156 wide cards, 204.2 tall.
const val PODCAST_A_SHOWS_ITEM = 156f
const val PODCAST_A_SHOWS_COVER = 156f
const val PODCAST_A_SHOWS_COVER_RADIUS = 15f
const val PODCAST_A_SHOWS_ROW_HEIGHT = 204.2f
const val PODCAST_A_BADGE_RIGHT = 8f
const val PODCAST_A_BADGE_TOP = 8f
const val PODCAST_A_BADGE_RADIUS = 11f

// Your shows, the quiet line list (T76, mockup option A4): rows 80 high with a 54 cover, 3 apart, full width.
const val PODCAST_A_LIST_ROW = 80f
const val PODCAST_A_LIST_ROW_GAP = 3f
const val PODCAST_A_LIST_COVER = 54f
const val PODCAST_A_LIST_COVER_RADIUS = 20f
const val PODCAST_A_LIST_PAD_X = 20f
const val PODCAST_A_LIST_GAP = 14f

// The caught-up chips under the rows: 16 below the last row, a 14 sp label (19.6 high at normal text, 8 above the chips),
// then a fixed grid of two columns of pills 52 high with 8 between them, inset 12 from each edge.
const val PODCAST_A_CAUGHT_TOP = 16f
const val PODCAST_A_CAUGHT_LABEL_GAP = 8f
const val PODCAST_A_CAUGHT_LABEL_SIDE = 20f
const val PODCAST_A_CHIP_HEIGHT = 52f
const val PODCAST_A_CHIP_GAP = 8f
const val PODCAST_A_CHIP_SIDE = 12f
const val PODCAST_A_CHIP_COVER = 36f
const val PODCAST_A_CHIP_PAD_START = 8f
const val PODCAST_A_CHIP_PAD_END = 20f
const val PODCAST_A_CHIP_COVER_GAP = 10f
const val PODCAST_A_LIST_NAME_SP = 22f
const val PODCAST_A_LIST_NAME_LINE = 1.08f
const val PODCAST_A_LIST_FACT_SP = 15f
const val PODCAST_A_LIST_FACT_LINE = 1.4f
const val PODCAST_A_LIST_PAD_Y = 10f
const val PODCAST_A_LIST_TEXT_GAP = 3f
const val PODCAST_A_CAUGHT_SP = 14f
const val PODCAST_A_CHIP_SP = 15f

/** A list row's height: 80, or what its two lines of text and 10 of padding need at this text size, and never under 48 dp. */
fun podcastAListRowHeight(m: ShowsMetrics): Float {
    val text = m.text(PODCAST_A_LIST_NAME_SP * PODCAST_A_LIST_NAME_LINE + PODCAST_A_LIST_FACT_SP * PODCAST_A_LIST_FACT_LINE)
    return m.tap(maxOf(PODCAST_A_LIST_ROW, text + PODCAST_A_LIST_TEXT_GAP + 2 * PODCAST_A_LIST_PAD_Y))
}

/** A caught-up chip's height: 52, or one line of its text plus 12, and never under 48 dp. */
fun podcastAChipHeight(m: ShowsMetrics): Float = m.tap(maxOf(PODCAST_A_CHIP_HEIGHT, m.text(PODCAST_A_CHIP_SP * 1.4f) + 12f))

/** The "Caught up" label's height at this text size. */
fun podcastACaughtLabelHeight(m: ShowsMetrics): Float = m.text(PODCAST_A_CAUGHT_SP * 1.4f)

/** How tall the caught-up block is for [count] shows: the gap above, its label and its chip rows; 0 for none. */
fun podcastACaughtHeight(
    count: Int,
    m: ShowsMetrics = ShowsMetrics(),
): Float {
    if (count <= 0) return 0f
    val rows = chipGridRows(count)
    val chip = podcastAChipHeight(m)
    return PODCAST_A_CAUGHT_TOP + podcastACaughtLabelHeight(m) + PODCAST_A_CAUGHT_LABEL_GAP +
        rows * chip + (rows - 1) * PODCAST_A_CHIP_GAP
}

/** The list's rows' height: [rows] rows with the gap between them. */
fun podcastAListHeight(
    rows: Int,
    m: ShowsMetrics = ShowsMetrics(),
): Float = if (rows <= 0) 0f else rows * podcastAListRowHeight(m) + (rows - 1) * PODCAST_A_LIST_ROW_GAP

/**
 * The whole Your shows slot: the heading and its gap, then either the sideways row (round 15) or the list's rows and the
 * caught-up chips. With no waiting show the list is only the chips (and the gap above them goes).
 */
fun podcastAShowsHeight(
    statuses: List<ShowStatus>,
    look: HomeShowsLookA,
    m: ShowsMetrics = ShowsMetrics(),
): Float {
    val head = PODCAST_A_ROW_TOP
    if (look == HomeShowsLookA.ROW) return head + PODCAST_A_SHOWS_ROW_HEIGHT
    val waiting = statuses.count { it.waiting }
    val caught = podcastACaughtHeight(statuses.count { !it.waiting }, m)
    val caughtGap = if (waiting == 0) PODCAST_A_CAUGHT_TOP else 0f
    return head + podcastAListHeight(waiting, m) + caught - caughtGap
}

/** The carry card's title width: the text block, less the 78 the play button needs. */
fun podcastACarryTitleWidth(): Float = PODCAST_A_CARRY_WIDTH - 2 * PODCAST_A_CARRY_PAD - PODCAST_A_CARRY_TITLE_CLEAR

/** The carry play button's left edge from the card's left. */
fun podcastACarryPlayX(): Float = PODCAST_A_CARRY_WIDTH - PODCAST_A_CARRY_PLAY_RIGHT - PODCAST_A_CARRY_PLAY

/** The How long result title's width: between the cover and the play button of the result row. */
fun podcastAHowLongTitleWidth(): Float =
    PODCAST_A_PANEL_WIDTH - 2 * PODCAST_A_PANEL_PAD - PODCAST_A_RESULT_COVER - PODCAST_A_RESULT_GAP -
        PODCAST_A_RESULT_PLAY - PODCAST_A_RESULT_GAP

/** The How long result play button's left edge from the panel's left. */
fun podcastAHowLongPlayX(): Float = PODCAST_A_PANEL_WIDTH - PODCAST_A_PANEL_PAD - PODCAST_A_RESULT_PLAY

/** The How long panel colour: 78% of the picked episode's cover, 22% near black, darkened until white text reads on it. */
fun podcastAPanelColor(cover: Color): Color = moveUntilReadable(mixSrgb(cover, Color(0xFF111111), 0.78f), Color.White, TEXT_CONTRAST).color

/** How much of [episode] has been heard, 0 to 1; an unknown or zero length is 0. */
fun podcastAHeardShare(episode: Episode): Float {
    val length = episode.lengthMs ?: return 0f
    if (length <= 0L) return 0f
    return ((episode.positionMs ?: 0L).toFloat() / length).coerceIn(0f, 1f)
}

/** The minutes shown for an episode, and whether they are the time left (once started) or the full length. */
data class PodcastAMinutes(
    val minutes: Int,
    val left: Boolean,
)

/**
 * The minutes line of an episode: the time left once it is started, the full length before, null when neither is known
 * (as style B's `episodeDetail` does). Style A writes it as "Show, N min left" or "Show, N min".
 */
fun podcastAMinutes(episode: Episode): PodcastAMinutes? {
    val started = (episode.positionMs ?: 0L) > 0L
    val minutes = wholeMinutes(if (started) episode.leftMs else episode.lengthMs) ?: return null
    return PodcastAMinutes(minutes, started)
}

/** One slab of New episodes by day: the episode and the day its group carries. */
data class PodcastASlab(
    val episode: Episode,
    val day: LocalDate?,
)

/** New episodes, newest first, one slab each, at most [PODCAST_A_NEW_MAX]; an unreadable day goes last as the picks put it. */
fun podcastASlabs(state: PodcastHomeState): List<PodcastASlab> =
    state.newEpisodes
        .flatMap { group -> group.episodes.map { PodcastASlab(it, group.day) } }
        .take(PODCAST_A_NEW_MAX)

/** How many of [state]'s new episodes belong to [showId]; null when none do, so no badge is shown. */
fun podcastAShowNewCount(
    state: PodcastHomeState,
    showId: String,
): Int? {
    if (showId.isBlank()) return null
    val count =
        state.newEpisodes.sumOf { group ->
            group.episodes.count { episode -> (episode.showId ?: episode.song.podcastId) == showId }
        }
    return count.takeIf { it > 0 }
}

/**
 * The card and the Also row for [order], read from the current [episodes] so time left is never stale, and reset to
 * the first [PODCAST_CARRY_MAX] when [order] is not about them any more.
 */
fun podcastACarryShown(
    episodes: List<Episode>,
    order: List<String>,
): List<Episode> = resolveCarry(episodes.take(PODCAST_CARRY_MAX), order)

/** The Also row: the unfinished episodes the card is not showing. */
fun podcastAAlsoRow(
    episodes: List<Episode>,
    order: List<String>,
): List<Episode> = podcastACarryShown(episodes, order).drop(1)

/**
 * How far left the giant words are moved, in pixels: the first word's start at step 0, the next word's at step 1, and
 * between the two in a straight line, as the mockup's offsetLeft interpolation does. [starts] are the words' x positions.
 */
fun podcastAWordOffset(
    starts: List<Float>,
    step: Float,
): Float {
    if (starts.size < 2) return 0f
    val t = step.coerceIn(0f, starts.size - 1.001f)
    val index = t.toInt()
    return starts[index] + (starts[index + 1] - starts[index]) * (t - index)
}

/** The strip's step (0 at rest, 1 on the next slab) for [scrollPx]; 0 when a step has no width. */
fun podcastASlabStep(
    scrollPx: Float,
    stepPx: Float,
): Float = if (stepPx <= 0f) 0f else scrollPx / stepPx

/** A caption's sideways offset at [step]: 46 per slab away from the strip's left, minus the scroll. */
fun podcastASlabCaptionOffset(
    index: Int,
    step: Float,
): Float = (index - step) * PODCAST_A_CAPTION_PARALLAX

/** A picture's sideways offset at [step]: -20 per slab, so it slides the other way. */
fun podcastASlabPictureOffset(
    index: Int,
    step: Float,
): Float = (step - index) * PODCAST_A_PICTURE_PARALLAX
