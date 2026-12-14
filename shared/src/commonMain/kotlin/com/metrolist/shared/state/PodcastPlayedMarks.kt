// MetroLoop: T80
package com.metrolist.shared.state

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update

/**
 * Episodes the owner has marked "played" from the home page, told to the player's own progress writer. The writer
 * ([PodcastPlaybackProgress]) keeps writing the live position of the episode it has loaded; without this a mark made on
 * that episode would be overwritten by its next checkpoint (every 30 s, on pause, on skip) and the episode would come back.
 *
 * A mark is [Mark.lengthMs] (the position to keep) and [Mark.at] (when it was made). The writer honours a mark only if
 * it was made while the episode was already loaded, and forgets it when the player moves to another episode.
 */
class PodcastPlayedMarks {
    data class Mark(
        val lengthMs: Long,
        val at: Long,
    )

    private val marks = MutableStateFlow<Map<String, Mark>>(emptyMap())

    fun mark(
        songId: String,
        lengthMs: Long,
        at: Long,
    ) {
        marks.update { it + (songId to Mark(lengthMs, at)) }
    }

    fun clear(songId: String) {
        marks.update { it - songId }
    }

    fun markOf(songId: String): Mark? = marks.value[songId]

    companion object {
        /** The one the app uses: the player and the home page both reach it. */
        val shared = PodcastPlayedMarks()
    }
}
