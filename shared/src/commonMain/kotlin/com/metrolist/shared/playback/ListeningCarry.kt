package com.metrolist.shared.playback

/**
 * MetroLoop: T87. When a Full song hands the owner's queue back, the song that was playing before it continues its earlier
 * listening: the time it had already played and whether it was already counted (history, scrobble). It is never counted twice.
 * Remembers the last few finished songs; [carryOver] says which one is coming back; [takeFor] gives it to the session that
 * starts for that song, once. A different song starting first cancels the carry. [setAside] keeps the owner's session apart
 * from later plays of the same song, so a Full song of the very song that was playing cannot overwrite it.
 */
class ListeningCarry(
    private val keep: Int = 4,
) {
    data class Finished(
        val playedMs: Long,
        val counted: Boolean,
    )

    private val recent = LinkedHashMap<String, Finished>()
    private var carryId: String? = null
    private var asideId: String? = null
    private var aside: Pair<String, Finished>? = null

    /** The owner's [songId] is about to be replaced by a Full song: the next time it finishes is the session to bring back. */
    fun setAside(songId: String) {
        asideId = songId
        aside = null
    }

    fun finished(
        songId: String,
        playedMs: Long,
        counted: Boolean,
    ) {
        if (asideId == songId) {
            asideId = null
            aside = songId to Finished(playedMs, counted)
            return
        }
        recent.remove(songId)
        recent[songId] = Finished(playedMs, counted)
        while (recent.size > keep) recent.remove(recent.keys.first())
    }

    fun carryOver(songId: String) {
        carryId = songId
    }

    fun takeFor(songId: String): Finished? {
        val wanted = carryId ?: return null
        if (wanted != songId) {
            carryId = null
            return null
        }
        carryId = null
        val kept = aside?.takeIf { it.first == songId }?.second
        aside = null
        asideId = null
        val latest = recent.remove(songId)
        return kept ?: latest
    }
}
