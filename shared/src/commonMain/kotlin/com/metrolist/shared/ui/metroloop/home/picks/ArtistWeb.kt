/*
 * MetroLoop (Metrolist fork), GPL-3.0.
 * T46: the artist web and its sample. Pure: the same facts and the same artists always give the same covers and the
 * same sample, and nothing here reads the clock, the settings or the network.
 */

package com.metrolist.shared.ui.metroloop.home.picks

import com.metrolist.shared.model.ArtistItem
import com.metrolist.shared.model.SongItem
import kotlinx.datetime.LocalDate
import kotlinx.serialization.Serializable

/** How many covers the web shows around the middle. */
private const val AROUND_SIZE = 5

/** The web's start takes turns among this many leaders, one a day. */
private const val WEB_START_POOL = 5

/** Which of them starts on which day. The day's mix leader is skipped, see [webStartCandidates]. */
private const val WEB_START_OFFSET = 1

/** How many start candidates the web tries when an artist's page has no usable similar artists. */
internal const val WEB_START_TRIES = 3

/** With no known song length, a sample starts this far in, so it never opens at the first note. */
private const val UNKNOWN_LENGTH_START_MS = 30_000L

/** Outcome of moving the web to a tapped artist. */
enum class WebMoveResult {
    MOVED,
    NO_SIMILAR,
    FAILED,
}

/** The artist in the middle of the web, and the covers around it, in the order they are shown. */
@Serializable
data class WebStop(
    val centre: ArtistItem,
    val around: List<ArtistItem>,
    /**
     * True only when the centre is the artist the owner has played most, so the web can say "You play them most". A
     * fallback start and a start at a liked artist are not that, and saved stops from before this field read false.
     */
    val mostPlayed: Boolean = false,
)

/** A sample of [song] from [startMs], playing for [lengthMs]. */
@Serializable
data class Sample(
    val song: SongItem,
    val startMs: Long,
    val lengthMs: Long,
)

/**
 * Up to [limit] start artists for [day]: the top five leaders take turns, one a day, and the ones after today's stand in
 * if its page cannot be used. A phone without any play starts at a liked artist instead, or has no web at all.
 */
fun webStartCandidates(
    facts: ListeningFacts,
    day: LocalDate,
    limit: Int = WEB_START_TRIES,
): List<KnownArtist> {
    val leaders = mixLeaders(facts)
    val pool = leaders.take(WEB_START_POOL)
    if (pool.isEmpty()) return emptyList()
    val first = (day.toEpochDays() + WEB_START_OFFSET).mod(pool.size.toLong()).toInt()
    val turns = List(pool.size) { pool[(first + it) % pool.size] }
    // MetroLoop: T164 the day's mix leader stands in last, so the web and the mix do not start at the same artist. Tomorrow's
    // artist is not taken for it while there is another one, or the web would start there two days running.
    val mixLeader = leaderOfTheDay(leaders, day)
    val free = turns.filter { it.id != mixLeader?.id }
    val ordered = if (turns.first().id == mixLeader?.id && free.size >= 3) listOf(free[1], free[0]) + free.drop(2) else free
    return (ordered + turns.filter { it.id == mixLeader?.id }).take(limit.coerceAtLeast(0))
}

/**
 * Up to five artists around [centre], in YouTube Music's order: never the centre itself, and at most one of the top
 * nine leaders, so most of the web stays new. The artists already [visited] come last, so the owner can move on while
 * there is somewhere new, and still has covers left when the branch runs short. Fewer than five is fine.
 */
fun webStop(
    centre: ArtistItem,
    similar: List<ArtistItem>,
    facts: ListeningFacts,
    visited: List<String>,
    /** True when [centre] stands in because the day's own start artist could not be used. */
    fallback: Boolean = false,
): WebStop {
    val seen = visited.toHashSet()
    val leaderIds = mixLeaders(facts).mapTo(HashSet()) { it.id }
    val candidates =
        similar
            .filter { it.id.isNotBlank() && it.id != centre.id }
            .distinctBy { it.id }
    val unvisited = candidates.filterNot { it.id in seen }
    val alreadyVisited = candidates.filter { it.id in seen }
    val around = ArrayList<ArtistItem>(AROUND_SIZE)
    var favouriteTaken = false
    for (artist in unvisited + alreadyVisited) {
        if (artist.id in leaderIds) {
            if (favouriteTaken) continue
            favouriteTaken = true
        }
        around += artist
        if (around.size == AROUND_SIZE) break
    }
    // "You play them most" is for the most played artist's own day. A stand-in (the day's first page failed or had no
    // similar artists), even the top artist, and a start at a liked artist are not that.
    val maxPlays = facts.artists.maxOfOrNull { it.plays90 } ?: 0
    val centrePlays = facts.artists.firstOrNull { it.id == centre.id }?.plays90 ?: 0
    val mostPlayed = !fallback && visited.isEmpty() && centrePlays > 0 && centrePlays == maxPlays
    return WebStop(centre, around, mostPlayed)
}

/**
 * The first song of the popular list the owner does not know, or the first one when they know them all. The sample
 * starts a third of the way in, earlier when it would run past the end, and from the start when the song is no longer
 * than the sample. A song with no known length starts at 30 seconds. [SongItem.duration] is in seconds.
 */
fun sampleOf(
    songs: List<SongItem>,
    facts: ListeningFacts,
    seconds: Int,
    avoidSongIds: Set<String> = emptySet(),
): Sample? {
    val playable = songs.filter { it.id.isNotBlank() && !it.isUnavailable }
    // T103. Two artists can share a popular or featured song. When a different song of this artist exists, take that one.
    val candidates = playable.filterNot { it.id in avoidSongIds }.ifEmpty { playable }
    val song = candidates.firstOrNull { !facts.knows(it) } ?: candidates.firstOrNull() ?: return null
    return sampleWindow(song, seconds)
}

/**
 * [sample] again for a clip of [seconds]: the same song, with the start and length that [sampleOf] would give it. Used when
 * the Clip length setting changes after a sample was saved, so no new request is needed.
 */
fun resampled(
    sample: Sample,
    seconds: Int,
): Sample = sampleWindow(sample.song, seconds)

private fun sampleWindow(
    song: SongItem,
    seconds: Int,
): Sample {
    val sampleMs = seconds.coerceAtLeast(0) * 1000L
    val durationMs = song.duration?.takeIf { it > 0 }?.times(1000L) ?: return Sample(song, UNKNOWN_LENGTH_START_MS, sampleMs)
    val lengthMs = minOf(sampleMs, durationMs)
    val startMs = minOf(durationMs / 3, durationMs - lengthMs).coerceAtLeast(0)
    return Sample(song, startMs, lengthMs)
}
