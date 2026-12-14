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
import com.metrolist.shared.ui.metroloop.home.podcasts.ShowChip
import com.metrolist.shared.ui.metroloop.home.podcasts.ShowStatus
import com.metrolist.shared.ui.metroloop.home.podcasts.ShowsMetrics
import com.metrolist.shared.ui.metroloop.home.podcasts.YourShowsModel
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
const val PODCAST_A_TRY_HEIGHT = 44f
const val PODCAST_A_FIT_RADIUS = 22f
const val PODCAST_A_FIT_GAP = 8f
const val PODCAST_A_FIT_NUMBER_SP = 34f
const val PODCAST_A_FIT_LABEL_SP = 12f
const val PODCAST_A_RESULT_COVER = 78f
const val PODCAST_A_RESULT_COVER_RADIUS = 16f
const val PODCAST_A_RESULT_PLAY = 54f
const val PODCAST_A_RESULT_GAP = 14f

// T77: the empty panel ("Nothing fits 15 minutes." and the Try button) under the three time buttons.
const val PODCAST_A_EMPTY_SP = 22f
const val PODCAST_A_EMPTY_LINE = 1.05f
const val PODCAST_A_EMPTY_GAP = 6f
const val PODCAST_A_EMPTY_TOP = 0f
const val PODCAST_A_TRY_SP = 14f
const val PODCAST_A_TRY_LINE = 1.2f
const val PODCAST_A_TRY_PAD = 22f

/**
 * How many lines the empty message and the Try label really take at this phone's width and text size, measured from the
 * text itself by the page (see rememberAEmptyLines). Without a measurement the estimate is one line, two at larger text.
 */
data class AEmptyLines(
    val message: Int,
    val tryLabel: Int = 1,
)

/** The estimate used where nothing was measured (pure tests only; the page always measures). */
fun podcastAEmptyLines(m: ShowsMetrics): AEmptyLines = AEmptyLines(if (m.fontScale > 1.15f) 2 else 1)

/** Which of the two empty-state texts a line count is asked for: they have different type and different widths. */
enum class AEmptyText { MESSAGE, TRY }

/**
 * The page's line counts from real measurements: [linesOf] says how many lines a text takes (the page passes the text
 * measurer at the drawn width and type size). Every time's text counts, and the tallest wins, so the panel is one height
 * for every choice. A count under 1 is read as 1.
 */
fun measuredAEmptyLines(
    messages: List<String>,
    labels: List<String>,
    linesOf: (text: String, which: AEmptyText) -> Int,
): AEmptyLines =
    AEmptyLines(
        message = messages.maxOfOrNull { linesOf(it, AEmptyText.MESSAGE) }?.coerceAtLeast(1) ?: 1,
        tryLabel = labels.maxOfOrNull { linesOf(it, AEmptyText.TRY) }?.coerceAtLeast(1) ?: 1,
    )

/** The Try button's height for [lines] lines of its label: 44, or the lines plus 16, and never under 48 dp. */
fun podcastATryHeight(
    m: ShowsMetrics,
    lines: Int,
): Float = m.tap(maxOf(PODCAST_A_TRY_HEIGHT, lines * m.lineUnits(PODCAST_A_TRY_SP, PODCAST_A_TRY_LINE) + 16f))

/** What the empty message and the Try button need under the time buttons, in design units. */
fun podcastAEmptyNeed(
    m: ShowsMetrics,
    lines: AEmptyLines = podcastAEmptyLines(m),
): Float =
    PODCAST_A_EMPTY_TOP + lines.message * m.lineUnits(PODCAST_A_EMPTY_SP, PODCAST_A_EMPTY_LINE) +
        PODCAST_A_EMPTY_GAP + podcastATryHeight(m, lines.tryLabel)

/**
 * How Long's panel height: 214, or taller when the empty message and its Try button need more room than the 78 high
 * result row (a narrow phone or large text). One height for every choice, so the page never jumps when a time is tapped.
 */
fun podcastAPanelHeight(
    m: ShowsMetrics,
    lines: AEmptyLines = podcastAEmptyLines(m),
): Float {
    val below = maxOf(PODCAST_A_RESULT_HEIGHT, podcastAEmptyNeed(m, lines))
    return maxOf(PODCAST_A_PANEL_HEIGHT, 2 * PODCAST_A_PANEL_PAD + PODCAST_A_FIT_HEIGHT + PODCAST_A_PANEL_GAP + below)
}

/** The result row's fixed height, and the progress bar row it always reserves (empty for an unstarted episode). */
const val PODCAST_A_RESULT_HEIGHT = 78f
const val PODCAST_A_RESULT_BAR_HEIGHT = 4f
const val PODCAST_A_RESULT_BAR_GAP = 4f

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

// T80: the sort icon, the row's play button and the new dot.
const val PODCAST_A_SORT_BOX = 48f
const val PODCAST_A_SORT_GLYPH = 26f
const val PODCAST_A_PLAY_SIZE = 48f
const val PODCAST_A_PLAY_LEFT = 10f
const val PODCAST_A_PLAY_RIGHT = 16f
const val PODCAST_A_DOT = 9f
const val PODCAST_A_DOT_PULL = -4f
const val PODCAST_A_CHIP_SP = 15f

/** A section heading: 22 design sp in a 1.4 line, which has [PODCAST_A_HEADING_MAX_HEIGHT] units above the rows below it. */
const val PODCAST_A_HEADING_SP = 22f
const val PODCAST_A_HEADING_LINE = 1.4f
const val PODCAST_A_HEADING_MAX_HEIGHT = 38f

/** The heading's size: 22 sp on the 392 wide design, smaller on a narrower phone (never under 11 sp), like every other text. */
fun podcastAHeadingSp(m: ShowsMetrics): Float = m.sp(PODCAST_A_HEADING_SP)

/**
 * The text size factor the heading is drawn with: the phone's own, but never so large that its one line is taller than
 * [PODCAST_A_HEADING_MAX_HEIGHT] units, which would run into the rows under it.
 */
fun podcastAHeadingFontScale(m: ShowsMetrics): Float {
    val height = m.lineUnits(PODCAST_A_HEADING_SP, PODCAST_A_HEADING_LINE)
    return if (height <= PODCAST_A_HEADING_MAX_HEIGHT) m.fontScale else m.fontScale * PODCAST_A_HEADING_MAX_HEIGHT / height
}

/** The round play button of a row: 48 design units, but never under 48 dp (the touch area is the whole circle). */
fun podcastAPlaySize(m: ShowsMetrics): Float = m.tap(PODCAST_A_PLAY_SIZE)

/** A list row's height: 80, or what its two lines of text and 10 of padding need at this text size, and never under 48 dp. */
fun podcastAListRowHeight(m: ShowsMetrics): Float {
    val text = m.lineUnits(PODCAST_A_LIST_NAME_SP, PODCAST_A_LIST_NAME_LINE) + m.lineUnits(PODCAST_A_LIST_FACT_SP, PODCAST_A_LIST_FACT_LINE)
    return m.tap(
        maxOf(
            PODCAST_A_LIST_ROW,
            text + PODCAST_A_LIST_TEXT_GAP + 2 * PODCAST_A_LIST_PAD_Y,
            podcastAPlaySize(m) + 2f * PODCAST_A_LIST_PAD_Y,
        ),
    )
}

/** A chip's height: 52, or one line of its text plus 12, and never under 48 dp. */
fun podcastAChipHeight(m: ShowsMetrics): Float = m.tap(maxOf(PODCAST_A_CHIP_HEIGHT, m.lineUnits(PODCAST_A_CHIP_SP, 1.4f) + 12f))

/** A small label's height (a day, "Part-played", "Library") at this text size: the "Caught up" label's. */
fun podcastALabelHeight(m: ShowsMetrics): Float = m.lineUnits(PODCAST_A_CAUGHT_SP, 1.4f)

/** T77: the quiet "Nothing new in N days." line under the heading, 15 sp like a row's fact line, with 8 below it. */
const val PODCAST_A_NOTE_SP = 15f
const val PODCAST_A_NOTE_LINE = 1.4f
const val PODCAST_A_NOTE_GAP = 8f

/** The note line's height at this text size. */
fun podcastANoteHeight(m: ShowsMetrics): Float = m.lineUnits(PODCAST_A_NOTE_SP, PODCAST_A_NOTE_LINE)

/** What a small label is about. */
enum class AShowsLabelKind { DAY, PART, LIBRARY }

/** One thing in the Your shows slot, placed from the slot's top: [top] and [height] are design units. */
sealed interface AShowsItem {
    val top: Float
    val height: Float
}

/** A small label. A day label with no [day] is not drawn, so the layout never holds one. */
data class AShowsLabel(
    override val top: Float,
    override val height: Float,
    val kind: AShowsLabelKind,
    val day: LocalDate?,
) : AShowsItem

/** T77: the "Nothing new in N days." line. */
data class AShowsNote(
    override val top: Float,
    override val height: Float,
) : AShowsItem

/** A show row; [part] is true for a part-played row, which can be swiped away. */
data class AShowsRow(
    override val top: Float,
    override val height: Float,
    val status: ShowStatus,
    val part: Boolean,
) : AShowsItem

/** The merged chip grid: [rows] rows of [chipHeight] with [PODCAST_A_CHIP_GAP] between them. */
data class AShowsChips(
    override val top: Float,
    override val height: Float,
    val chips: List<ShowChip>,
    val rows: Int,
    val chipHeight: Float,
) : AShowsItem

/** Where everything of Your shows goes, and the slot's [height]. The page draws exactly these items. */
data class AShowsLayout(
    val items: List<AShowsItem>,
    val height: Float,
)

/**
 * The Your shows slot of [model]: the heading and its gap, then part-played rows (Time left), each day's label and rows,
 * part-played rows with their label (New first), and the Library label with the chip grid. Labels have 16 above (none
 * directly under the heading) and 8 below; rows are 3 apart; chips 8 apart. Every height is measured at [m]. With [note]
 * (T77) the "Nothing new" line sits first under the heading and the rest starts under it.
 */
fun podcastAShowsLayout(
    model: YourShowsModel,
    m: ShowsMetrics = ShowsMetrics(),
    note: Boolean = false,
): AShowsLayout {
    val items = ArrayList<AShowsItem>()
    var y = PODCAST_A_ROW_TOP
    var first = true
    if (note) {
        val noteHeight = podcastANoteHeight(m)
        items += AShowsNote(y, noteHeight)
        y += noteHeight + PODCAST_A_NOTE_GAP
    }
    val rowHeight = podcastAListRowHeight(m)
    val labelHeight = podcastALabelHeight(m)

    fun label(
        kind: AShowsLabelKind,
        day: LocalDate? = null,
    ) {
        if (!first) y += PODCAST_A_CAUGHT_TOP
        first = false
        if (kind == AShowsLabelKind.DAY && day == null) return
        items += AShowsLabel(y, labelHeight, kind, day)
        y += labelHeight + PODCAST_A_CAUGHT_LABEL_GAP
    }

    fun rows(
        list: List<ShowStatus>,
        part: Boolean,
    ) {
        list.forEachIndexed { index, status ->
            if (index > 0) y += PODCAST_A_LIST_ROW_GAP
            items += AShowsRow(y, rowHeight, status, part)
            y += rowHeight
        }
        // An empty list leaves the next label directly under the heading.
        if (list.isNotEmpty()) first = false
    }
    rows(model.leading, part = true)
    for (group in model.groups) {
        label(AShowsLabelKind.DAY, group.day)
        rows(group.shows, part = false)
    }
    if (model.trailing.isNotEmpty()) {
        label(AShowsLabelKind.PART)
        rows(model.trailing, part = true)
    }
    if (model.chips.isNotEmpty()) {
        label(AShowsLabelKind.LIBRARY)
        val gridRows = chipGridRows(model.chips.size)
        val chip = podcastAChipHeight(m)
        val height = gridRows * chip + (gridRows - 1) * PODCAST_A_CHIP_GAP
        items += AShowsChips(y, height, model.chips, gridRows, chip)
        y += height
    }
    return AShowsLayout(items, y)
}

/** The whole Your shows slot: the sideways row (round 15) or the list's layout for [model]. */
fun podcastAShowsHeight(
    model: YourShowsModel,
    look: HomeShowsLookA,
    m: ShowsMetrics = ShowsMetrics(),
    note: Boolean = false,
): Float =
    if (look == HomeShowsLookA.ROW) {
        PODCAST_A_ROW_TOP + (if (note) podcastANoteHeight(m) + PODCAST_A_NOTE_GAP else 0f) + PODCAST_A_SHOWS_ROW_HEIGHT
    } else {
        podcastAShowsLayout(model, m, note).height
    }

/** The sort icon's tap box: 48 dp square (in design units), centred on the heading line, ending at the page's side padding. */
data class AShowsSortBox(
    val left: Float,
    val top: Float,
    val size: Float,
)

/** The invisible tap area of the sort icon at [m]; the 26 unit glyph sits in its middle and ends at the heading's right edge. */
fun podcastASortBox(m: ShowsMetrics): AShowsSortBox {
    val size = m.tap(PODCAST_A_SORT_BOX)
    val glyphRight = HOME_A_DESIGN_WIDTH - PODCAST_A_SIDE
    val left = glyphRight + (size - PODCAST_A_SORT_GLYPH) / 2f - size
    // The heading line as it is DRAWN: its text size factor is capped at large text sizes, so centre on that line.
    val heading = ShowsMetrics(m.scale, podcastAHeadingFontScale(m)).lineUnits(PODCAST_A_HEADING_SP, PODCAST_A_HEADING_LINE)
    return AShowsSortBox(left, (heading - size) / 2f, size)
}

/** How much of the heading line's width the sort icon takes, so a long heading ends before it. */
fun podcastASortReserve(m: ShowsMetrics): Float = HOME_A_DESIGN_WIDTH - podcastASortBox(m).left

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
