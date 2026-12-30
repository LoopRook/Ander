/*
 * MetroLoop (Metrolist fork), GPL-3.0.
 * T164: what the Your Mix card shows today, in both styles: the day's leader first, the other leaders drawn fresh, and one
 * of each artist's own song covers. Chosen once, when the day's leaders are saved, so nothing moves while the app is open.
 */

package com.metrolist.shared.ui.metroloop.home.picks

import com.metrolist.shared.model.SongItem
import kotlinx.datetime.LocalDate

/** The leader first ([leaderId], or the day's own), then the others in an order drawn for the day. */
fun leadersOfTheDay(
    leaders: List<KnownArtist>,
    date: LocalDate,
    leaderId: String? = null,
): List<KnownArtist> {
    val lead = leaders.firstOrNull { it.id == leaderId } ?: leaderOfTheDay(leaders, date) ?: return emptyList()
    val others = leaders.filter { it.id != lead.id }.sortedBy { it.id }
    return listOf(lead) + others.shuffled(picksRandom(date, "mix-card"))
}

/**
 * The song each leader's mix opens with today, by artist ID; its cover is the artist's picture on the card. Two artists do
 * not get the same cover while there is another. An artist without a song that has a cover is left out. [kept] stay as they are.
 */
fun mixOpeners(
    leaders: List<KnownArtist>,
    facts: ListeningFacts,
    date: LocalDate,
    kept: Map<String, SongItem> = emptyMap(),
): Map<String, SongItem> {
    val pictured = facts.songs.filter { !it.song.thumbnail.isNullOrBlank() && (!it.song.isUnavailable || it.downloaded) }
    val used = kept.values.mapTo(HashSet()) { coverKey(it.thumbnail) }
    val openers = LinkedHashMap(kept)
    for (leader in leaders) {
        if (leader.id in openers) continue
        val songs = pictured.filter { isLeaderSong(it.song, leader) }
        // A song they are only a guest on has someone else's cover.
        val own = songs.filter { isLeaderSong(it.song.copy(artists = it.song.artists.take(1)), leader) }.ifEmpty { songs }
        val drawn = drawLeaderSongs(own, date)
        val opener = drawn.firstOrNull { coverKey(it.song.thumbnail) !in used } ?: drawn.firstOrNull() ?: continue
        openers[leader.id] = opener.song
        used += coverKey(opener.song.thumbnail)
    }
    return openers
}

/** The same picture in another size is still the same picture. */
internal fun coverKey(url: String?): String = url.orEmpty().substringBeforeLast("=")

/**
 * The saved day with its card: new leaders get their cover, the ones that have theirs keep it. A day saved before there was
 * a card (or without leaders until now) gets its order too. An artist with no song cover keeps the photo and is noted with an
 * empty song ID, so it does not change later in the day.
 */
internal fun SavedPicks.withMixCard(facts: ListeningFacts): SavedPicks {
    if (leaders.all { it.id in openers }) return this
    val ordered = if (openers.isEmpty()) leadersOfTheDay(leaders, day, leaderId) else leaders
    val waiting = ordered.filter { it.id !in openers }
    // A mix that is already made keeps its songs, so its cover follows the song it really opens with.
    val made =
        waiting
            .mapNotNull { leader ->
                val first = mixes[leader.id]?.songs?.firstOrNull()
                first?.takeIf { !it.thumbnail.isNullOrBlank() && isLeaderSong(it, leader) }?.let { leader.id to it }
            }.toMap()
    val chosen = mixOpeners(waiting, facts, day, made)
    return copy(
        leaders = ordered.map { leader -> chosen[leader.id]?.let { leader.copy(thumbnail = it.thumbnail) } ?: leader },
        openers = openers + waiting.associate { it.id to chosen[it.id]?.id.orEmpty() },
    )
}
