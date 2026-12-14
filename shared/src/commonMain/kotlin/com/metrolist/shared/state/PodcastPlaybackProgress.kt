package com.metrolist.shared.state

import com.metrolist.shared.model.SongItem
import com.metrolist.shared.model.isPodcast
import com.metrolist.shared.playback.PLAYBACK_CHECKPOINT_INTERVAL_MS
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import kotlin.time.Clock
import kotlin.time.TimeSource

/** Called on the player thread; ordered writes may outlive the playback service. */
class PodcastPlaybackProgress(
    private val writerScope: CoroutineScope,
    private val save: suspend (SongItem, Long, Long, Boolean) -> Unit,
    private val onError: (Exception) -> Unit,
    private val timeSource: TimeSource = TimeSource.Monotonic,
    // MetroLoop: T80 episodes marked played on the home page; their position stays the full length while loaded.
    private val marks: PodcastPlayedMarks = PodcastPlayedMarks.shared,
    private val clock: () -> Long = { Clock.System.now().toEpochMilliseconds() },
) {
    private data class Checkpoint(
        val song: SongItem,
        val position: Long,
        val duration: Long,
    )

    private class WriteAttempt(
        val checkpoint: Checkpoint,
    ) {
        val failed = MutableStateFlow(false)
    }

    private var current: Checkpoint? = null
    private var lastAttempt: WriteAttempt? = null
    private var lastWrite = timeSource.markNow()
    private var pendingWrite: Job? = null
    private var wasPlaying = false
    private var savedMetadata: Pair<SongItem, Long>? = null
    private var loadedAt = 0L

    /**
     * [checkpoint] as the owner left it: an episode marked played while it was loaded is written at its full length, never
     * at the live position. A mark made before the episode was loaded is an old one and is dropped.
     */
    private fun marked(checkpoint: Checkpoint?): Checkpoint? {
        checkpoint ?: return null
        val mark = marks.markOf(checkpoint.song.id) ?: return checkpoint
        if (mark.at < loadedAt) {
            marks.clear(checkpoint.song.id)
            return checkpoint
        }
        return checkpoint.copy(position = maxOf(checkpoint.position, mark.lengthMs))
    }

    fun update(
        song: SongItem?,
        positionMs: Long,
        durationMs: Long,
        playing: Boolean,
    ) {
        if (current?.song?.id != song?.id) {
            flush()
            // The mark did its work for the episode the player is leaving; a later play starts clean.
            current?.let { marks.clear(it.song.id) }
            current = null
            lastAttempt = null
            loadedAt = clock()
        }
        val previous = current
        current = marked(song?.takeIf { it.isPodcast }?.let { Checkpoint(it, positionMs.coerceAtLeast(0L), durationMs) })
        val checkpoint = current
        val isMarked = checkpoint != null && marks.markOf(checkpoint.song.id) != null
        val intervalElapsed = lastWrite.elapsedNow().inWholeMilliseconds >= PLAYBACK_CHECKPOINT_INTERVAL_MS
        val retryFailedCheckpoint = lastAttempt?.let { it.checkpoint == checkpoint && it.failed.value } == true
        if (checkpoint != null &&
            (checkpoint.position > 0L || (previous?.position ?: 0L) > 0L || retryFailedCheckpoint) &&
            (!playing || !wasPlaying || intervalElapsed || isMarked) &&
            (checkpoint != lastAttempt?.checkpoint || intervalElapsed)
        ) {
            flush()
        }
        wasPlaying = playing
    }

    fun flush(force: Boolean = false): Job? {
        val checkpoint = marked(current) ?: return pendingWrite
        val previousAttempt = lastAttempt
        if (
            (checkpoint == previousAttempt?.checkpoint && !previousAttempt.failed.value) ||
            (!force && checkpoint.position == 0L && previousAttempt == null)
        ) {
            return pendingWrite
        }
        val attempt = WriteAttempt(checkpoint)
        lastAttempt = attempt
        lastWrite = timeSource.markNow()
        val previousWrite = pendingWrite
        pendingWrite =
            writerScope.launch {
                previousWrite?.join()
                try {
                    val metadata = checkpoint.song to checkpoint.duration
                    save(checkpoint.song, checkpoint.position, checkpoint.duration, metadata != savedMetadata)
                    savedMetadata = metadata
                } catch (error: CancellationException) {
                    throw error
                } catch (error: Exception) {
                    attempt.failed.value = true
                    onError(error)
                }
            }
        return pendingWrite
    }
}
