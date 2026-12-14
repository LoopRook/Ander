// MetroLoop: T80
package com.metrolist.shared.state

import com.metrolist.shared.db.MusicDatabase
import com.metrolist.shared.model.SongItem
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.launch
import kotlin.time.Clock

/**
 * Marks an episode played, and takes it back, through the app's own stored position. All of it happens on ONE queue, in
 * the order the page asked, so an Undo can never land before the mark it undoes. The position to restore is read from
 * the store inside the queue, at the moment of the mark, not taken from what the page last showed.
 *
 * Nothing is kept except that one remembered position per marked episode: "played" itself is the phone's own rule
 * (under 30 s left of the stored length), and the history flag that also makes an episode "started" is never touched.
 */
class PlayedProgressWriter(
    scope: CoroutineScope,
    private val store: Store,
    private val marks: PodcastPlayedMarks = PodcastPlayedMarks.shared,
    private val clock: () -> Long = { Clock.System.now().toEpochMilliseconds() },
    private val onError: (Exception) -> Unit = {},
) {
    /** The stored position of an episode: read it, and write it ([positionMs] null puts "no position" back). */
    interface Store {
        suspend fun position(songId: String): Long?

        suspend fun write(
            song: SongItem,
            positionMs: Long?,
            lengthMs: Long,
        )
    }

    private sealed interface Job {
        data class Mark(
            val song: SongItem,
            val lengthMs: Long,
        ) : Job

        data class Undo(
            val song: SongItem,
            val lengthMs: Long,
        ) : Job
    }

    private val queue = Channel<Job>(Channel.UNLIMITED)

    // Only the queue's one consumer touches this: the position each marked episode had when it was marked.
    private val before = HashMap<String, Long?>()

    init {
        scope.launch {
            for (job in queue) {
                try {
                    handle(job)
                } catch (error: CancellationException) {
                    throw error
                } catch (error: Exception) {
                    onError(error)
                }
            }
        }
    }

    /** The owner finished [song] (full length [lengthMs]). Tells the player first, so its next checkpoint keeps the mark. */
    fun markPlayed(
        song: SongItem,
        lengthMs: Long,
    ) {
        marks.mark(song.id, lengthMs, clock())
        queue.trySend(Job.Mark(song, lengthMs))
    }

    /** Undo for [song]: its position goes back exactly as it was when it was marked. */
    fun undo(
        song: SongItem,
        lengthMs: Long,
    ) {
        marks.clear(song.id)
        queue.trySend(Job.Undo(song, lengthMs))
    }

    /** No more asks are taken; what is queued still runs. */
    fun close() {
        queue.close()
    }

    private suspend fun handle(job: Job) {
        when (job) {
            is Job.Mark -> {
                // A second mark before an Undo keeps the first position: that is the one to give back.
                if (job.song.id !in before) before[job.song.id] = store.position(job.song.id)
                store.write(job.song, job.lengthMs, job.lengthMs)
            }

            is Job.Undo -> {
                if (job.song.id in before) store.write(job.song, before.remove(job.song.id), job.lengthMs)
            }
        }
    }
}

/** The app's stored position, as [PlayedProgressWriter] reads and writes it. */
class DatabasePlayedStore(
    private val database: MusicDatabase,
) : PlayedProgressWriter.Store {
    override suspend fun position(songId: String): Long? =
        database
            .dao()
            .getSongById(songId)
            ?.song
            ?.playbackPosition

    override suspend fun write(
        song: SongItem,
        positionMs: Long?,
        lengthMs: Long,
    ) {
        if (positionMs == null) {
            database.dao().updatePlaybackPosition(song.id, null)
        } else {
            PodcastLibrary.updatePlaybackPosition(database, song, positionMs, lengthMs, updateMetadata = false)
        }
    }
}
