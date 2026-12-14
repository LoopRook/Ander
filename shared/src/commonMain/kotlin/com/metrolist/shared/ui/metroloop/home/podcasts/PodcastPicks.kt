/*
 * MetroLoop (Metrolist fork), GPL-3.0.
 * T56: the podcast side's plain rules. Everything here is a function of the phone's facts, the first-seen store and
 * the local day; no request and no clock is read.
 */

package com.metrolist.shared.ui.metroloop.home.podcasts

import com.metrolist.shared.model.EpisodeItem
import com.metrolist.shared.model.PodcastItem
import com.metrolist.shared.model.SongItem
import com.metrolist.shared.model.toSongItem
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalDateTime
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/** The default news window: today and the six days before. T80: the owner can pick 3, 7, 14 or 30 days. */
const val NEWS_DAYS = 7

/** T80: the store keeps an episode this long, so the longest window the owner can pick still has its episodes. */
const val NEWS_KEEP_DAYS = 30

/** An unreadable date on a new episode uses the day it was first seen only this soon after the show's first check. */
private const val FIRST_DAY_GRACE = 1

internal val episodeStoreJson = Json { ignoreUnknownKeys = true }

/** An episode the store has seen, with the day the date text gave (or null) and the day it was first seen. */
@Serializable
data class SeenEpisode(
    val episode: Episode,
    val day: LocalDate?,
    val firstSeen: LocalDate,
    val old: Boolean,
)

/**
 * What the podcast side keeps between runs. [checked] holds the last day each saved show's first page was read;
 * [account] is the account it belongs to, null in a store saved before this field existed.
 */
@Serializable
data class EpisodeStore(
    val seen: List<SeenEpisode> = emptyList(),
    val checked: Map<String, LocalDate> = emptyMap(),
    // MetroLoop: T56 the store belongs to one account; another account throws it away.
    val account: String? = null,
    // MetroLoop: T66 YouTube Music's Podcasts page, kept only while the owner saves fewer than three shows.
    val suggestedShows: List<PodcastItem> = emptyList(),
    val suggestedEpisodes: List<Episode> = emptyList(),
    // MetroLoop: T66 the last day the Podcasts page was asked, whether it answered, came back empty or failed.
    val suggestionsTried: LocalDate? = null,
)

/**
 * Reads one show's first page. On the first check the whole back catalogue is stored as old, so none of it is news.
 * A later check announces episodes it has not seen; an unreadable date uses the first-seen day only within a day of
 * the show's first check, and otherwise leaves the episode without a day so it goes last.
 */
fun EpisodeStore.withShowPage(
    showId: String,
    episodes: List<EpisodeItem>,
    today: LocalDate,
    time: LocalDateTime? = null,
): EpisodeStore {
    // An empty first page is not proof that the show has none: a changed response or a parser miss looks the same.
    // Leaving it unchecked keeps the whole back catalogue from turning into news on the next day's check.
    if (episodes.isEmpty()) return this
    val firstCheck = showId !in checked
    val firstChecked = checked[showId] ?: today
    val seen = seen.toMutableList()
    val index = HashMap<String, Int>()
    seen.forEachIndexed { position, entry -> index.putIfAbsent(entry.episode.song.id, position) }
    episodes.forEach { item ->
        val day = episodeDay(item.publishDateText, today, time)
        val found = index[item.id]
        if (found != null) {
            val stored = seen[found]
            val fresh = item.toEpisode(showId)
            seen[found] =
                stored.copy(
                    episode =
                        fresh.copy(
                            lengthMs = fresh.lengthMs ?: stored.episode.lengthMs,
                            positionMs = fresh.positionMs ?: stored.episode.positionMs,
                            lastPlayed = stored.episode.lastPlayed,
                        ),
                    day = stored.day ?: day,
                )
            return@forEach
        }
        val old = firstCheck
        val fallback =
            if (!old && day == null && today.toEpochDays() - firstChecked.toEpochDays() <= FIRST_DAY_GRACE) {
                today
            } else {
                null
            }
        index[item.id] = seen.size
        seen += SeenEpisode(item.toEpisode(showId), day ?: fallback, firstSeen = today, old = old)
    }
    return copy(
        seen = seen.map { it.compacted(today) },
        checked = checked + (showId to today),
    )
}

/** The latest play event first; an episode with an unknown length goes last with no time shown. */
fun carryOn(facts: PodcastFacts): List<Episode> =
    facts.unfinished
        .asSequence()
        .filter { it.hasShow }
        .filterNot { it.isFinished() }
        .distinctBy { it.song.id }
        .sortedWith(
            compareBy<Episode> { it.leftMs == null }
                .thenByDescending { it.lastPlayed ?: Long.MIN_VALUE }
                .thenBy { it.song.id },
        ).toList()

private const val MS_PER_MINUTE = 60_000L

/** Whole minutes of [ms], rounded up: part of a minute counts as the minute, as the episode labels show it. */
internal fun minutesCeil(ms: Long): Int =
    ((ms + MS_PER_MINUTE - 1) / MS_PER_MINUTE).coerceAtMost(Int.MAX_VALUE.toLong()).toInt()

/**
 * "How long have you got?" choices. [fromMinutes] to [toMinutes] inclusive is the window of whole minutes left (rounded
 * up as the labels show it) that fits; a null [toMinutes] has no top limit. Inside the window, the episode closest to
 * [targetMinutes] wins.
 */
enum class TimeChoice(
    val fromMinutes: Int,
    val toMinutes: Int?,
    val targetMinutes: Int,
) {
    FIFTEEN(fromMinutes = 0, toMinutes = 20, targetMinutes = 15),
    THIRTY(fromMinutes = 15, toMinutes = 44, targetMinutes = 30),
    HOUR_PLUS(fromMinutes = 40, toMinutes = null, targetMinutes = 60),
    ;

    /** True when [leftMs], rounded up to whole minutes, falls inside this choice's window. */
    fun accepts(leftMs: Long): Boolean {
        val minutes = minutesCeil(leftMs)
        return minutes >= fromMinutes && (toMinutes == null || minutes <= toMinutes)
    }

    /** How many whole minutes [leftMs], rounded up, is from [targetMinutes]. */
    fun distanceFromTarget(leftMs: Long): Long {
        val minutes = minutesCeil(leftMs).toLong()
        val target = targetMinutes.toLong()
        return if (minutes >= target) minutes - target else target - minutes
    }
}

/**
 * The episode to offer inside [choice]'s window. Started episodes (Carry on, in its order) come before the rest: the
 * newest from New episodes, then Saved episodes, then the Podcasts page's suggestions. Within each group the episode
 * whose time left is closest to the choice's target wins; a tie keeps the source order. An episode without a show,
 * finished, of unknown or zero length, or a duplicate never wins.
 */
fun fitsIn(
    choice: TimeChoice,
    facts: PodcastFacts,
    newest: List<Episode>,
    suggested: List<Episode> = emptyList(),
): Episode? {
    val used = HashSet<String>()
    val started = ArrayList<Pair<Episode, Long>>()
    val rest = ArrayList<Pair<Episode, Long>>()

    fun collect(
        episodes: List<Episode>,
        into: MutableList<Pair<Episode, Long>>,
    ) {
        for (episode in episodes) {
            if (!episode.hasShow) continue
            if (episode.isFinished()) continue
            if (!used.add(episode.song.id)) continue
            val left = episode.leftMs ?: continue
            if (!choice.accepts(left)) continue
            into += episode to left
        }
    }
    collect(carryOn(facts), started)
    collect(newest, rest)
    collect(facts.saved, rest)
    collect(suggested, rest)
    var best: Episode? = null
    var bestDistance = Long.MAX_VALUE
    for ((episode, left) in started.ifEmpty { rest }) {
        val distance = choice.distanceFromTarget(left)
        if (distance < bestDistance) {
            best = episode
            bestDistance = distance
        }
    }
    return best
}

/**
 * Every episode "How long have you got?" may offer, in the order it tries them: unfinished, saved, the newest from New
 * episodes, then the Podcasts page's suggestions. Both home styles read this one list.
 */
fun timeCandidates(state: PodcastHomeState): List<Episode> =
    state.carryOn + state.saved + state.newEpisodes.flatMap { it.episodes } + state.suggestedEpisodes

/**
 * True when one of [timeCandidates] fits a [TimeChoice] window, so a time panel can offer something rather than only
 * say so.
 */
fun hasTimeOffer(state: PodcastHomeState): Boolean =
    timeCandidates(state).any { episode ->
        if (!episode.hasShow || episode.isFinished()) return@any false
        val left = episode.leftMs ?: return@any false
        TimeChoice.entries.any { it.accepts(left) }
    }

/** Episodes under one day, or the null day for those whose date could not be read. */
data class DayGroup(
    val day: LocalDate?,
    val episodes: List<Episode>,
    /** Only for an unreadable day in the 30 day pool: the day those episodes were first seen, so a window can still age them. */
    val seen: LocalDate? = null,
)

/** The episode's own day decides when it is readable; an unreadable date falls back to the day it was first seen. */
private fun isRecent(
    entry: SeenEpisode,
    oldest: Long,
    today: LocalDate,
): Boolean {
    val days = today.toEpochDays()
    val day = entry.day
    return if (day != null) day.toEpochDays() in oldest..days else entry.firstSeen.toEpochDays() in oldest..days
}

/**
 * News younger than [windowDays] days (today and the days before it), newest day first; the unreadable day is last. An
 * episode is "younger than N days" when its age is 0 to N minus 1 days.
 */
fun newEpisodes(
    store: EpisodeStore,
    today: LocalDate,
    windowDays: Int = NEWS_DAYS,
    splitUnreadable: Boolean = false,
): List<DayGroup> {
    val oldest = today.toEpochDays() - (windowDays.coerceIn(1, NEWS_KEEP_DAYS) - 1)
    val recent =
        store.seen
            .filter { it.episode.hasShow && !it.old && isRecent(it, oldest, today) }
            .distinctBy { it.episode.song.id }
    val groups =
        recent
            .groupBy { if (it.day == null && splitUnreadable) Pair<LocalDate?, LocalDate?>(null, it.firstSeen) else Pair(it.day, null) }
            .map { (key, entries) ->
                DayGroup(key.first, entries.sortedByDescending { it.firstSeen.toEpochDays() }.map { it.episode }, key.second)
            }
    return groups.sortedWith(
        compareBy<DayGroup> { it.day == null }
            .thenByDescending { it.day?.toEpochDays() ?: Long.MIN_VALUE }
            .thenByDescending { it.seen?.toEpochDays() ?: Long.MIN_VALUE },
    )
}

/**
 * T80: only unplayed news. An episode the owner started or finished (the phone's own progress, or the position the show
 * page reported) is not new any more; a day left with nothing is dropped.
 */
fun List<DayGroup>.unplayed(facts: PodcastFacts): List<DayGroup> {
    val played = HashSet<String>()
    facts.unfinished.forEach { played += it.song.id }
    played += facts.finished
    return mapNotNull { group ->
        val episodes =
            group.episodes.filter { episode ->
                episode.song.id !in played && (episode.positionMs ?: 0L) <= 0L
            }
        if (episodes.isEmpty()) null else group.copy(episodes = episodes)
    }
}

/** Saved shows and bookmarked podcast channels: newest episode first (known days), then the rest as they were saved. */
fun yourShows(
    facts: PodcastFacts,
    store: EpisodeStore,
): List<Pair<PodcastItem, LocalDate?>> {
    val newest = HashMap<String, LocalDate>()
    for (entry in store.seen) {
        val day = entry.day ?: continue
        val showId = entry.episode.showId ?: entry.episode.song.podcastId ?: continue
        val known = newest[showId]
        if (known == null || day > known) newest[showId] = day
    }
    return facts.shows
        .distinctBy { it.id }
        .map { it to newest[it.id] }
        .sortedWith(
            compareBy<Pair<PodcastItem, LocalDate?>> { it.second == null }
                .thenByDescending { it.second?.toEpochDays() ?: Long.MIN_VALUE }
                .thenByDescending { it.first.libraryAddedAt ?: Long.MIN_VALUE }
                .thenBy { it.first.title },
        )
}

/** The Podcasts page stops being offered once the owner saves this many shows. */
const val SUGGESTED_BELOW_SHOWS = 3

/** At most this many shows and this many episodes are taken from the Podcasts page. */
const val SUGGESTED_SHOWS_MAX = 6
const val SUGGESTED_EPISODES_MAX = 10

/** The store keeps a few more than the side draws, so blocked and heard items do not shorten the row. */
const val SUGGESTED_STORE_SHOWS = 20
const val SUGGESTED_STORE_EPISODES = 30

/** Shows and episodes from YouTube Music's Podcasts page; both are empty once the owner has podcasts of their own. */
data class PodcastSuggestions(
    val shows: List<PodcastItem> = emptyList(),
    val episodes: List<Episode> = emptyList(),
)

/**
 * What the side may show of the Podcasts page: nothing from three saved shows on, otherwise up to six shows and ten
 * episodes after the owner's own shows and heard episodes are removed and the two block rules are applied. The cuts
 * come last, so a blocked or heard item never takes a place another one could use.
 */
fun podcastSuggestions(
    facts: PodcastFacts,
    store: EpisodeStore,
    isShowBlocked: (PodcastItem) -> Boolean = { false },
    isEpisodeBlocked: (Episode) -> Boolean = { false },
): PodcastSuggestions {
    if (facts.shows.size >= SUGGESTED_BELOW_SHOWS) return PodcastSuggestions()
    val ownShows = facts.shows.mapTo(HashSet()) { it.id }
    val heard = HashSet<String>()
    facts.unfinished.forEach { heard += it.song.id }
    facts.saved.forEach { heard += it.song.id }
    heard += facts.finished
    return PodcastSuggestions(
        shows =
            store.suggestedShows
                .filterNot { it.id in ownShows }
                .filterNot(isShowBlocked)
                .take(SUGGESTED_SHOWS_MAX),
        episodes =
            store.suggestedEpisodes
                .filter { it.hasShow }
                .filterNot(isEpisodeBlocked)
                .filterNot { it.song.id in heard }
                .take(SUGGESTED_EPISODES_MAX),
    )
}

/**
 * Keeps the Podcasts page for [today] and records the attempt. An empty page keeps the page it had, because an empty
 * answer is not proof that YouTube has nothing; the day is recorded either way, so the next refresh does not ask again.
 */
fun EpisodeStore.withSuggestions(
    page: PodcastsPage,
    today: LocalDate,
): EpisodeStore {
    if (page.shows.isEmpty() && page.episodes.isEmpty()) return markSuggestionsTried(today)
    return copy(
        suggestedShows = page.shows.distinctBy { it.id }.take(SUGGESTED_STORE_SHOWS),
        suggestedEpisodes =
            page.episodes
                .mapNotNull { it.toSuggestion() }
                .distinctBy { it.song.id }
                .take(SUGGESTED_STORE_EPISODES),
        suggestionsTried = today,
    )
}

/** Records that the Podcasts page was asked today, whether it answered, came back empty or failed. */
fun EpisodeStore.markSuggestionsTried(today: LocalDate): EpisodeStore = copy(suggestionsTried = today)

/** An episode of the Podcasts page as the side uses it; one that names no show is not a podcast episode. */
private fun EpisodeItem.toSuggestion(): Episode? {
    val showId = podcastId?.takeIf { it.isNotBlank() } ?: return null
    return toEpisode(showId)
}

data class PodcastHomeState(
    val carryOn: List<Episode> = emptyList(),
    val newEpisodes: List<DayGroup> = emptyList(),
    /**
     * T80: the same news over the whole 30 days we keep it, so "New episodes count for" can be changed (widened or
     * narrowed) and Your shows follows at once, without publishing again. Null means only [newEpisodes] is known.
     */
    val newsPool: List<DayGroup>? = null,
    val shows: List<Pair<PodcastItem, LocalDate?>> = emptyList(),
    val saved: List<Episode> = emptyList(),
    val loading: Boolean = false,
    // MetroLoop: T66 YouTube Music's Podcasts page, shown while the owner saves fewer than three shows.
    val suggested: List<PodcastItem> = emptyList(),
    val suggestedEpisodes: List<Episode> = emptyList(),
    /** T77: true once the phone has been read successfully; before that "no shows" only means "not known yet". */
    val loaded: Boolean = false,
    /** T77: followed shows the block rules hid, so an owner whose shows are all blocked is not told to find a first one. */
    val blockedShows: Int = 0,
)

private fun EpisodeItem.toEpisode(showId: String): Episode {
    val song = toSongItem()
    val id = song.podcastId ?: podcastId ?: showId
    return Episode(
        song = song.copy(podcastId = id),
        showId = showId,
        lengthMs = duration?.takeIf { it > 0 }?.times(1_000L),
        positionMs = playbackPositionMs,
        lastPlayed = null,
    )
}

/** Old and expired episodes keep only what matching them again needs, so the saved store stays small. */
private fun SeenEpisode.compacted(today: LocalDate): SeenEpisode {
    val expired = today.toEpochDays() - firstSeen.toEpochDays() >= NEWS_KEEP_DAYS
    if (!old && !expired) return this
    val id = episode.song.id
    return SeenEpisode(
        episode =
            Episode(
                song = SongItem(id = id, title = "", thumbnail = null, artists = emptyList(), album = null),
                showId = episode.showId,
                lengthMs = null,
                positionMs = null,
                lastPlayed = null,
            ),
        day = day,
        firstSeen = firstSeen,
        old = true,
    )
}
