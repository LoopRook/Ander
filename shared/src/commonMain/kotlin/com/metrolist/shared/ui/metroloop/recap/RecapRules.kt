/*
 * MetroLoop (Metrolist fork), GPL-3.0.
 * T136: the rules behind "Your year so far", with nothing to draw: the dates, the card's days and place, the playlist's
 * songs, and how the pages move on.
 */

package com.metrolist.shared.ui.metroloop.recap

import com.metrolist.shared.db.HistoryStatGroup
import com.metrolist.shared.db.isPlayable
import com.metrolist.shared.ui.metroloop.home.a.HOME_A_TOP_ROW_HEIGHT
import com.metrolist.shared.ui.metroloop.home.a.HomeAPart
import com.metrolist.shared.ui.metroloop.home.a.HomeASection
import com.metrolist.shared.ui.metroloop.home.b.HomeBPart
import com.metrolist.shared.ui.metroloop.home.b.HomeBSection
import com.metrolist.shared.ui.statistics.StatisticsDateRange
import com.metrolist.shared.ui.wrapped.EARLY_BEAT_WAIT_MS
import com.metrolist.shared.ui.wrapped.ListeningAgeData
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.LocalDate
import kotlinx.datetime.Month
import kotlinx.datetime.minus
import kotlin.time.Instant

/** "Save as playlist" takes this many of the year's songs (owner). */
const val RECAP_PLAYLIST_SONGS = 50

/** A page that is being read further down stays this many times longer. */
private const val READING_SLOWDOWN = 4

/** The leading part of the page that goes back when tapped. */
private const val BACK_SHARE = 0.3f

private const val HOUR_MS = 3_600_000L
private const val MINUTE_MS = 60_000L

/** The year up to [today]. On January 1 it is still the year that has just ended. */
fun recapRange(today: LocalDate): StatisticsDateRange {
    val end = if (today.dayOfYear == 1) today.minus(1, DateTimeUnit.DAY) else today
    return StatisticsDateRange(LocalDate(end.year, 1, 1), end)
}

/** From December on the year is told as a whole; before that it is the year "so far" (the owner's decision, 2026-12-24). */
internal fun StatisticsDateRange.tellsWholeYear(): Boolean = end.month == Month.DECEMBER

/** The first and last moment that count, up to [now], as in the pages themselves. */
internal fun recapBounds(
    today: LocalDate,
    now: Instant,
): Pair<Long, Long> {
    val (since, until) = recapRange(today).epochRange()
    return since to minOf(until, now.toEpochMilliseconds())
}

/** Fewer months or new artists than this make no page. */
private const val LEAST_MONTHS = 3
private const val LEAST_FINDS = 3
private const val LEAST_CROWD = 4

/** The pages [data] has something to tell for. The owner approved the order (T139). */
internal fun recapChapters(
    data: RecapData,
    age: ListeningAgeData?,
    personality: RecapPersonality?,
): List<RecapChapter> {
    val year = data.snapshot
    val played = year.daily.any { it.playCount > 0 }
    return RecapChapter.entries.filter { chapter ->
        when (chapter) {
            RecapChapter.COVER, RecapChapter.SUMMARY -> true
            RecapChapter.TIME -> year.totals.playTimeMs >= MINUTE_MS
            RecapChapter.HOURS -> year.hourly.any { it.playCount > 0 }
            RecapChapter.TRACKS -> year.songs.isNotEmpty()
            RecapChapter.MONTHS -> data.months.size >= LEAST_MONTHS
            RecapChapter.STREAK, RecapChapter.DAY -> played
            RecapChapter.ARTISTS -> year.artists.isNotEmpty()
            RecapChapter.MIX -> year.artists.size >= LEAST_CROWD
            RecapChapter.FINDS -> data.finds.orEmpty().size >= LEAST_FINDS
            RecapChapter.ALBUMS -> year.albums.isNotEmpty()
            RecapChapter.PODCASTS -> (data.podcasts?.timeMs ?: 0L) >= HOUR_MS
            RecapChapter.LISTENING_AGE -> age != null
            RecapChapter.PERSONALITY -> personality != null
        }
    }
}

/** The Home card shows through December until it is swiped away, which puts it away for that year. */
fun recapCardDue(
    today: LocalDate,
    dismissedYear: Int,
): Boolean = today.month == Month.DECEMBER && dismissedYear != today.year

/**
 * The playlist's songs: the first [limit] of the year's [ranked] songs that can be played, in the same order. T143: the songs
 * the story [played] are always in it, those from further down the year after the others.
 */
fun recapPlaylistSongs(
    ranked: List<HistoryStatGroup>,
    played: List<String> = emptyList(),
    limit: Int = RECAP_PLAYLIST_SONGS,
): List<String> {
    val songs =
        ranked
            .filter { it.isPlayable && it.playCount > 0 }
            .map { it.songId }
            .distinct()
    return (songs.take(limit) + songs.filter { it in played } + played).distinct()
}

/** How long the page still has when [progress] (0 to 1) of its time is gone. */
fun recapTimeLeft(
    progress: Float,
    reading: Boolean,
    pageMs: Int,
): Int = ((1f - progress.coerceIn(0f, 1f)) * pageMs * if (reading) READING_SLOWDOWN else 1).toInt()

/**
 * How long before a page turns by itself the next song is asked for. Its blend starts on a beat around half its length before the
 * turn, so both pages have about as much of it.
 */
internal const val RECAP_EARLY_MS = (BLEND_MS + EARLY_BEAT_WAIT_MS) / 2

/** Whether the next song is due: what is left of the page counts, so a page that is held or read slowly moves it too. */
internal fun recapSongIsDue(
    progress: Float,
    reading: Boolean,
    pageMs: Int,
): Boolean = recapTimeLeft(progress, reading, pageMs) <= RECAP_EARLY_MS

/** How long [chapter] stays before the next one comes (the owner's times, T148): one number, a list, or a full page to read. */
internal fun recapPageMs(chapter: RecapChapter): Int =
    when (chapter) {
        RecapChapter.COVER, RecapChapter.TIME, RecapChapter.HOURS, RecapChapter.STREAK, RecapChapter.MIX, RecapChapter.DAY,
        RecapChapter.LISTENING_AGE,
        -> 8_000

        RecapChapter.TRACKS, RecapChapter.ARTISTS, RecapChapter.ALBUMS, RecapChapter.FINDS, RecapChapter.PODCASTS,
        RecapChapter.SUMMARY,
        -> 12_000

        RecapChapter.MONTHS, RecapChapter.PERSONALITY -> 14_000
    }

/** Whether the screen stays on for the story: while its pages turn or its music plays, until the last page is over ([ended]). */
internal fun recapStaysAwake(
    inFront: Boolean,
    menuOpen: Boolean,
    turnsPages: Boolean,
    musicPlays: Boolean,
    ended: Boolean,
): Boolean = inFront && !menuOpen && (musicPlays || (turnsPages && !ended))

/** The page a tap at [x] leads to, or null when there is none that way. The leading edge goes back, the rest goes on. */
fun recapTapTarget(
    x: Float,
    width: Int,
    rightToLeft: Boolean,
    page: Int,
    lastPage: Int,
): Int? {
    val fromStart = if (rightToLeft) width - x else x
    val target = page + if (fromStart < width * BACK_SHARE) -1 else 1
    return target.takeIf { it in 0..lastPage }
}

enum class RecapUnit { HOURS, MINUTES, PLAYS }

/** A listening time as one number: whole hours, minutes under an hour, or plays when no time is known. */
data class RecapAmount(
    val value: Long,
    val unit: RecapUnit,
)

fun recapAmount(
    timeMs: Long,
    plays: Int,
): RecapAmount =
    when {
        timeMs >= HOUR_MS -> RecapAmount(timeMs / HOUR_MS, RecapUnit.HOURS)
        timeMs >= MINUTE_MS -> RecapAmount(timeMs / MINUTE_MS, RecapUnit.MINUTES)
        else -> RecapAmount(plays.toLong(), RecapUnit.PLAYS)
    }

/**
 * What a row of a ranked list tells. The lists are ranked by listening time, so a play count beside a name would read as out of
 * order. Null for a time too short for a whole minute; plays only when no time is known, and those rows come last.
 */
internal fun recapRankAmount(
    timeMs: Long,
    plays: Int,
): RecapAmount? = if (timeMs in 1 until MINUTE_MS) null else recapAmount(timeMs, plays)

/** Where the December card goes, and where everything under it moves to. All in design units. */
data class RecapPlace<T>(
    val top: Float,
    val sections: List<T>,
    /** The page is at least this long, so a card that ends the page is not cut off. */
    val end: Float,
)

/** Mural's card: as far below Your Mix's play button as in the approved picture, and its own height. */
const val RECAP_CARD_A_HEIGHT = 212f
private const val CARD_A_GAP = 60f
private const val CARD_A_GAP_ALONE = 8f

/** On top of the 8 units the next heading already keeps, for 26 in all. */
private const val CARD_A_AFTER = 18f

const val RECAP_CARD_B_HEIGHT = 236f
private const val CARD_B_GAP = 38f

/** Mural: right under Your Mix, or first on a page without it. */
fun placeRecapA(sections: List<HomeASection>): RecapPlace<HomeASection> {
    val mix = sections.firstOrNull { it.part == HomeAPart.MIX }
    val top = if (mix != null) mix.end + CARD_A_GAP else HOME_A_TOP_ROW_HEIGHT + CARD_A_GAP_ALONE
    val end = top + RECAP_CARD_A_HEIGHT
    val push = end + CARD_A_AFTER - (mix?.end ?: HOME_A_TOP_ROW_HEIGHT)
    return RecapPlace(top, sections.map { if (it.part == HomeAPart.MIX) it else it.copy(top = it.top + push) }, end)
}

/** Slate: right under Your Mix, or first on a page without it. */
fun placeRecapB(sections: List<HomeBSection>): RecapPlace<HomeBSection> {
    val mix = sections.firstOrNull { it.part == HomeBPart.MIX }
    val top = (if (mix != null) mix.top + mix.height else sections.minOfOrNull { it.top } ?: 0f) + CARD_B_GAP
    val push = CARD_B_GAP + RECAP_CARD_B_HEIGHT
    return RecapPlace(
        top,
        sections.map { if (it.part == HomeBPart.MIX) it else it.copy(top = it.top + push) },
        top + RECAP_CARD_B_HEIGHT,
    )
}
