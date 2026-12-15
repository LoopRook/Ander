package com.metrolist.shared.playback

/**
 * MetroLoop: T87. When a Full song hands the owner's queue back, the song that was playing before it continues its earlier
 * listening: the time it had already played and whether it was already counted (history, scrobble). It is never counted twice.
 * Remembers the last few finished songs; [carryOver] says which one is coming back; [takeFor] gives it to the session that
 * starts for that song, once. A different song starting first cancels the carry.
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

    fun finished(
        songId: String,
        playedMs: Long,
        counted: Boolean,
    ) {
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
        return recent.remove(songId)
    }
}
