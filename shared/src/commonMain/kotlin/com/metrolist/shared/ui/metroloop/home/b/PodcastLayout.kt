/*
 * MetroLoop (Metrolist fork), GPL-3.0.
 * T57: the pure numbers behind style B's podcast side (measurements sections 1 and 3 to 7): where each part goes, which
 * parts have something to show, the dial's ticks, the depth of the time panels and how a day is named. Everything is in
 * design units (a 392 wide phone); [homeBMetrics] turns them into dp.
 */

package com.metrolist.shared.ui.metroloop.home.b

import com.metrolist.shared.settings.HomeTopButtons
import com.metrolist.shared.ui.metroloop.home.podcasts.Episode
import com.metrolist.shared.ui.metroloop.home.podcasts.NewAccountStyle
import com.metrolist.shared.ui.metroloop.home.podcasts.PodcastHomeState
import com.metrolist.shared.ui.metroloop.home.podcasts.ShowsInputs
import com.metrolist.shared.ui.metroloop.home.podcasts.ShowsMetrics
import com.metrolist.shared.ui.metroloop.home.podcasts.TimeChoice
import com.metrolist.shared.ui.metroloop.home.podcasts.hasTimeOffer
import com.metrolist.shared.ui.metroloop.home.podcasts.minutesCeil
import com.metrolist.shared.ui.metroloop.home.podcasts.newAccountLayout
import com.metrolist.shared.ui.metroloop.home.podcasts.newAccountPicks
import com.metrolist.shared.ui.metroloop.home.podcasts.nothingNewDays
import com.metrolist.shared.ui.metroloop.home.podcasts.showNewAccount
import com.metrolist.shared.ui.metroloop.home.podcasts.yourShowsModelFor
import kotlinx.datetime.DayOfWeek
import kotlinx.datetime.LocalDate

/**
 * The parts of the podcast side, top to bottom. TITLE is the bare "Podcasts" title and stands in only when Carry on is
 * missing (Carry on draws the title itself, in its own 3D). POPULAR is YouTube Music's Podcasts page, shown while the
 * owner saves fewer than three shows. T77: NEW_ACCOUNT is "Find your first show" with its search and picks, shown while the
 * owner follows no show (it takes the place of SHOWS and POPULAR then).
 */
enum class PodcastPart { TITLE, CARRY_ON, NEW_ACCOUNT, TIME, SHOWS, POPULAR }

/** One part's place on the page, in design units. */
data class PodcastSection(
    val part: PodcastPart,
    val top: Float,
    val height: Float,
)

const val PODCAST_CARRY_HEIGHT = 684f

/**
 * The bare title's place: drawn where Carry on's title lands (zero-tilt top 117.8, 50.1 tall), and the next part's first
 * content starts 17.5 below it, as the dial does under the title in the mockup.
 */
const val PODCAST_TITLE_LEFT = 32.7f
const val PODCAST_TITLE_TOP = 117.8f
const val PODCAST_TITLE_WIDTH = 222.7f
const val PODCAST_TITLE_HEIGHT = 50.1f
const val PODCAST_TITLE_CONTENT_TOP = 185.5f

/** "How long have you got?": its heading is 30 under the part's top, its scene (404 tall) at 76. */
const val PODCAST_TIME_HEADING_TOP = 30f
const val PODCAST_TIME_SCENE_TOP = 76f
const val PODCAST_TIME_SCENE_HEIGHT = 404f
private const val TIME_HEIGHT = PODCAST_TIME_SCENE_TOP + PODCAST_TIME_SCENE_HEIGHT

/** Your shows and Popular: a heading 34 under the part's top, then the rows from 80. */
const val PODCAST_LIST_HEADING_TOP = 34f
const val PODCAST_LIST_ROWS_TOP = 80f

/** The top row's end in design units: 92 with names, 120 with icons only (the icons sit 28 lower). */
const val PODCAST_NAMES_ROW_END = 92f
const val PODCAST_ICONS_ONLY_ROW_END = 120f
const val PODCAST_ICONS_ONLY_SHIFT = 46f

/** Your shows' height (T80: day groups, part-played rows and one chip panel); null when there are no shows. */
fun showsHeightOf(
    state: PodcastHomeState,
    m: ShowsMetrics,
    inputs: ShowsInputs = ShowsInputs(),
): Float? = podcastShowsHeight(yourShowsModelFor(state, inputs), m, nothingNewDays(state, inputs) != null)

/** T77: the new account part's height, or null when the owner follows a show or the first refresh is still running. */
fun newAccountHeightOf(
    state: PodcastHomeState,
    m: ShowsMetrics,
): Float? = if (showNewAccount(state)) newAccountLayout(m, NewAccountStyle.SLATE, newAccountPicks(state).size).height else null

/** The Podcasts page's part: the same slim rows as Your shows, in one scene; null when there is nothing to suggest. */
fun podcastSuggestedHeight(
    count: Int,
    m: ShowsMetrics = ShowsMetrics(),
): Float? = if (count <= 0) null else podcastSuggestedScenes(count, m).lastOrNull()?.let { it.top + it.height }

/** Popular's height; with no followed show the new account part draws the picks, so Popular takes no room. */
private fun suggestedHeightOf(
    state: PodcastHomeState,
    m: ShowsMetrics,
): Float? = if (state.shows.isEmpty()) null else podcastSuggestedHeight(state.suggested.size, m)

/** True when [state] has something for [part] to draw. Time is offered when anything could be played to fill it. */
fun podcastPartHasData(
    part: PodcastPart,
    state: PodcastHomeState,
): Boolean =
    when (part) {
        PodcastPart.TITLE -> true

        PodcastPart.CARRY_ON -> state.carryOn.isNotEmpty()

        PodcastPart.NEW_ACCOUNT -> showNewAccount(state)

        PodcastPart.TIME -> hasTimeOffer(state)

        PodcastPart.SHOWS -> state.shows.isNotEmpty()

        // With no followed show the new account page draws the picks itself, so Popular is for one or two shows only.
        PodcastPart.POPULAR -> state.suggested.isNotEmpty() && state.shows.isNotEmpty()
    }

/** The longer choice the empty time card offers next, or null when it is already the longest. */
fun nextTimeChoice(choice: TimeChoice): TimeChoice? =
    when (choice) {
        TimeChoice.FIFTEEN -> TimeChoice.THIRTY
        TimeChoice.THIRTY -> TimeChoice.HOUR_PLUS
        TimeChoice.HOUR_PLUS -> null
    }

/** How far under a part's top its first content (its heading) starts. */
private fun contentOffset(part: PodcastPart): Float =
    when (part) {
        PodcastPart.TIME -> PODCAST_TIME_HEADING_TOP
        PodcastPart.SHOWS, PodcastPart.POPULAR -> PODCAST_LIST_HEADING_TOP
        else -> 0f
    }

private fun layoutOf(
    carryOn: Boolean,
    newAccountHeight: Float?,
    time: Boolean,
    showsHeight: Float?,
    suggestedHeight: Float?,
    top: HomeTopButtons,
): List<PodcastSection> {
    val iconsOnly = top == HomeTopButtons.ICONS_ONLY
    val out = ArrayList<PodcastSection>(6)
    // The title is always at the top: Carry on draws it inside its 684, otherwise the bare title is its own part. The
    // next part's first content then sits the same 17.5 under it as the dial does. Icons only moves it all up 46.
    var y = if (iconsOnly) -PODCAST_ICONS_ONLY_SHIFT else 0f

    var afterTitle = false

    fun place(
        part: PodcastPart,
        height: Float,
    ) {
        val top = if (afterTitle) y - contentOffset(part) else y
        afterTitle = false
        out += PodcastSection(part, top, height)
        y = top + height
    }
    if (carryOn) {
        place(PodcastPart.CARRY_ON, PODCAST_CARRY_HEIGHT)
    } else {
        out += PodcastSection(PodcastPart.TITLE, y, PODCAST_TITLE_CONTENT_TOP)
        y += PODCAST_TITLE_CONTENT_TOP
        afterTitle = true
    }
    if (newAccountHeight != null) place(PodcastPart.NEW_ACCOUNT, newAccountHeight)
    if (time) place(PodcastPart.TIME, TIME_HEIGHT)
    if (showsHeight != null) place(PodcastPart.SHOWS, showsHeight)
    if (suggestedHeight != null) place(PodcastPart.POPULAR, suggestedHeight)
    return out
}

/**
 * The parts that have something to show, in order. A part with nothing is left out and the parts below close up. With
 * icons only everything moves up 46, as the mockup does.
 */
fun podcastSections(
    state: PodcastHomeState,
    top: HomeTopButtons,
    showsMetrics: ShowsMetrics = ShowsMetrics(),
    inputs: ShowsInputs = ShowsInputs(),
): List<PodcastSection> =
    layoutOf(
        carryOn = podcastPartHasData(PodcastPart.CARRY_ON, state),
        newAccountHeight = newAccountHeightOf(state, showsMetrics),
        time = podcastPartHasData(PodcastPart.TIME, state),
        showsHeight = showsHeightOf(state, showsMetrics, inputs),
        suggestedHeight = suggestedHeightOf(state, showsMetrics),
        top = top,
    )

/**
 * The layout to use now. Nothing may jump while the page is still filling, so the layout last used ([previous]) is kept
 * while [loading]. While the very first refresh runs with nothing to show, the Carry on slot is reserved.
 */
fun stablePodcastSections(
    previous: List<PodcastSection>?,
    state: PodcastHomeState,
    top: HomeTopButtons,
    loading: Boolean,
    showsMetrics: ShowsMetrics = ShowsMetrics(),
    inputs: ShowsInputs = ShowsInputs(),
): List<PodcastSection> {
    val next = podcastSections(state, top, showsMetrics, inputs)
    if (!previous.isNullOrEmpty()) return if (loading) previous else next
    if (loading && next.none { it.part == PodcastPart.CARRY_ON }) {
        return layoutOf(
            carryOn = true,
            newAccountHeight = newAccountHeightOf(state, showsMetrics),
            time = podcastPartHasData(PodcastPart.TIME, state),
            showsHeight = showsHeightOf(state, showsMetrics, inputs),
            suggestedHeight = suggestedHeightOf(state, showsMetrics),
            top = top,
        )
    }
    return next
}

/** The sections of [layout] that have data: a held slot with no data stays empty, data without a slot waits. */
fun drawnPodcastSections(
    layout: List<PodcastSection>,
    state: PodcastHomeState,
): List<PodcastSection> = layout.filter { podcastPartHasData(it.part, state) }

// The dial: one tick a minute, all sixty lit above an hour.
private const val DIAL_TICKS = 60

/** How many of the dial's sixty ticks are lit for [leftMs]; part of a minute counts as the minute. 0 when unknown. */
fun ticksLit(leftMs: Long?): Int {
    if (leftMs == null || leftMs <= 0L) return 0
    return minutesCeil(leftMs).coerceAtMost(DIAL_TICKS)
}

/** The number in the dial's middle: minutes left, "60+" above an hour, null when the length is unknown. */
fun dialNumber(leftMs: Long?): String? {
    if (leftMs == null) return null
    val minutes = if (leftMs <= 0L) 0 else minutesCeil(leftMs)
    return if (minutes > DIAL_TICKS) "$DIAL_TICKS+" else minutes.toString()
}

/** Whole minutes of [ms], rounded up; null when unknown or zero, so no "0 min" is ever shown. */
fun wholeMinutes(ms: Long?): Int? = if (ms == null || ms <= 0L) null else minutesCeil(ms)

/** How much of [episode] has been heard, 0 to 1; an unknown or zero length is 0, so its bar is the empty track. */
fun timeHeardShare(episode: Episode): Float {
    val length = episode.lengthMs ?: return 0f
    if (length <= 0L) return 0f
    return ((episode.positionMs ?: 0L).toFloat() / length).coerceIn(0f, 1f)
}

/** A day named for a heading line: today, yesterday, or the weekday within the last week; null when older or ahead. */
sealed interface DayWord {
    data object Today : DayWord

    data object Yesterday : DayWord

    data class Weekday(
        val day: DayOfWeek,
    ) : DayWord
}

fun dayWord(
    day: LocalDate?,
    today: LocalDate,
): DayWord? {
    if (day == null) return null
    val ago = (today.toEpochDays() - day.toEpochDays()).toInt()
    return when (ago) {
        0 -> DayWord.Today
        1 -> DayWord.Yesterday
        in 2..6 -> DayWord.Weekday(day.dayOfWeek)
        else -> null
    }
}

// Depth. CSS translateZ with perspective 900; a point at z is drawn scaled by 900 / (900 - z) about the scene's origin.
const val PODCAST_PERSPECTIVE = 900f
const val PODCAST_ORIGIN_X = 196f
const val CARRY_ORIGIN_Y = 295.68f
const val TIME_ORIGIN_Y = 169.68f

/** A box in a scene: [left], [top], size and depth [z], all as the mockup's CSS writes them. */
data class Place(
    val left: Float,
    val top: Float,
    val width: Float,
    val height: Float,
    val z: Float,
)

/** Where a [Place] lands on screen at zero tilt. */
data class ProjectedBox(
    val left: Float,
    val top: Float,
    val width: Float,
    val height: Float,
)

fun depthScale(z: Float): Float = PODCAST_PERSPECTIVE / (PODCAST_PERSPECTIVE - z)

fun projectPlace(
    place: Place,
    originY: Float,
): ProjectedBox {
    val s = depthScale(place.z)
    return ProjectedBox(
        left = PODCAST_ORIGIN_X + (place.left - PODCAST_ORIGIN_X) * s,
        top = originY + (place.top - originY) * s,
        width = place.width * s,
        height = place.height * s,
    )
}

val CARRY_TITLE = Place(20f, 104f, 242f, 54f, -70f)
val CARRY_DIAL = Place(164f, 178f, 212f, 250f, -60f)
val CARRY_EPISODE = Place(18f, 314f, 192f, 196f, 30f)
val CARRY_PLAY = Place(246f, 404f, 104f, 104f, 84f)
val CARRY_CUBE_LEFT = Place(84f, 534f, 66f, 66f, 60f)
val CARRY_CUBE_RIGHT = Place(236f, 534f, 66f, 66f, 60f)
const val CARRY_CUBE_Z = 60f

val TIME_RESULT = Place(44f, 176f, 304f, 176f, 24f)
val TIME_PLAY = Place(28f, 284f, 78f, 78f, 70f)

/** The result card's progress bar, always drawn inside its fixed 176 box (an unstarted episode shows the empty track). */
const val TIME_PROGRESS_HEIGHT = 4f
const val TIME_PROGRESS_BOTTOM = 10f

/** It starts clear of the red play button that overlaps the card's bottom left. */
const val TIME_PROGRESS_LEFT = 60f
const val TIME_PROGRESS_WIDTH = 136f

private const val TIME_PANEL_NEAR = 52f
private const val TIME_PANEL_FAR = -30f

/** The depth of [panel] while [active] is the chosen one: the chosen panel pops forward, the others sit back. */
fun timePanelZ(
    active: TimeChoice,
    panel: TimeChoice,
): Float = if (active == panel) TIME_PANEL_NEAR else TIME_PANEL_FAR

/** The panels back to front, so the chosen one is drawn last and so stands over the others. */
fun timePanelDrawOrder(active: TimeChoice): List<TimeChoice> = TimeChoice.entries.sortedBy { timePanelZ(active, it) }

/** A time panel's box with the panel at depth [z]. */
fun timePanelPlace(
    panel: TimeChoice,
    z: Float,
): Place =
    when (panel) {
        TimeChoice.FIFTEEN -> Place(20f, 12f, 104f, 118f, z)
        TimeChoice.THIRTY -> Place(134f, 0f, 116f, 134f, z)
        TimeChoice.HOUR_PLUS -> Place(262f, 16f, 110f, 124f, z)
    }

/** T146: the units from the "How long have you got?" heading's top down to the highest panel, whichever is chosen, less a small gap. */
fun timeHeadingRoom(): Float {
    val highest = TimeChoice.entries.minOf { projectPlace(timePanelPlace(it, timePanelZ(it, it)), TIME_ORIGIN_Y).top }
    return PODCAST_TIME_SCENE_TOP + highest - PODCAST_TIME_HEADING_TOP - TIME_HEADING_GAP
}

private const val TIME_HEADING_GAP = 1.5f

/** The minutes written big on a time panel. */
fun timePanelMinutes(panel: TimeChoice): Int = panel.targetMinutes

// The Carry on order: the owner's swaps are remembered as ids, and the episodes are read fresh each time.
const val PODCAST_CARRY_MAX = 3

/** The ids of the episodes Carry on shows: the first three. Used as the key that resets a swap. */
fun carryIds(episodes: List<Episode>): List<String> = episodes.take(PODCAST_CARRY_MAX).map { it.song.id }

/** [order] with the first id and the one at [index] swapped; unchanged when [index] is out of range. */
fun swapLead(
    order: List<String>,
    index: Int,
): List<String> {
    if (index <= 0 || index >= order.size) return order
    return order.toMutableList().also {
        it[0] = order[index]
        it[index] = order[0]
    }
}

/**
 * The episodes to draw: [order]'s ids, each read from the current [episodes] so time left and position are never stale.
 * When [order] is not about the same episodes any more, the plain first three.
 */
fun resolveCarry(
    episodes: List<Episode>,
    order: List<String>,
): List<Episode> {
    val top = episodes.take(PODCAST_CARRY_MAX)
    if (order.size != top.size || order.toSet() != top.mapTo(HashSet()) { it.song.id }) return top
    val byId = top.associateBy { it.song.id }
    return order.mapNotNull { byId[it] }
}
