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

/** MetroLoop: T80 how long a pause must last before playing again counts as a replay of a marked episode. */
const val MARK_REPLAY_PAUSE_MS = 2_000L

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

    // MetroLoop: T80 when the player last stopped playing the loaded episode (or loaded it), to tell a replay from a blip.
    private var pausedSince = 0L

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

    /**
     * The owner plays the marked episode again: it was marked during this pause, or the pause has lasted a while.
     * Then what they listen to now counts, so the mark is dropped and live positions are written again. A buffering blip
     * (playing off for a second or two) is not a replay, and a mark made while it plays survives it.
     */
    private fun dropMarkOnReplay(
        song: SongItem?,
        playing: Boolean,
    ) {
        if (song == null) return
        if (!playing) {
            if (wasPlaying) pausedSince = clock()
            return
        }
        if (wasPlaying) return
        val mark = marks.markOf(song.id) ?: return
        if (mark.at < loadedAt) return
        if (mark.at >= pausedSince || clock() - pausedSince >= MARK_REPLAY_PAUSE_MS) marks.clear(song.id)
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
            pausedSince = loadedAt
        }
        dropMarkOnReplay(song, playing)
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
