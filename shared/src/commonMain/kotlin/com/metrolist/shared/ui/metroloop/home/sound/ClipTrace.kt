/*
 * MetroLoop (Metrolist fork), GPL-3.0.
 * T103: one debug line per clip step, web move step and Full song step. The Android debug build gives them the tag
 * AnderClip; release and other platforms keep the silent defaults. No song names, ids or links go in here, only whether
 * the clip's artist is the one in the middle (yes or no).
 */

package com.metrolist.shared.ui.metroloop.home.sound

import com.metrolist.shared.BuildConfig
import com.metrolist.shared.youtube.logging.YtLogger
import kotlin.time.TimeSource

/** T103. The artist in the middle of the web and the artist whose sound is current, compared only to log yes or no. */
object ClipMiddle {
    var middleArtistId: String? = null
    var clipArtistId: String? = null

    fun matches(): Boolean = clipArtistId != null && clipArtistId == middleArtistId
}

class ClipTrace(
    private val nowMs: () -> Long = { 0L },
    private val sink: (String) -> Unit = {},
) {
    private var tappedAtMs: Long? = null
    private var fullSongAtMs: Long? = null

    private fun elapsedMs(from: Long?): Long = from?.let { (nowMs() - it).coerceAtLeast(0L) } ?: 0L

    private fun emit(
        step: String,
        from: Long?,
    ) = sink("$step middle=${if (ClipMiddle.matches()) "yes" else "no"} ms=${elapsedMs(from)}")

    fun tapped(artistId: String) {
        ClipMiddle.clipArtistId = artistId
        tappedAtMs = nowMs()
        emit("tapped", tappedAtMs)
    }

    fun waiting(forWhat: String) = emit("waiting for $forWhat", tappedAtMs)

    fun ready() = emit("ready", tappedAtMs)

    fun failed(type: String) = emit("failed type=$type", tappedAtMs)

    fun timedOut() = emit("timed out", tappedAtMs)

    fun fullSong(
        step: String,
        artistId: String,
    ) {
        if (step == "started") {
            ClipMiddle.clipArtistId = artistId
            fullSongAtMs = nowMs()
        }
        emit("full song $step", fullSongAtMs)
    }

    fun webMove(step: String) = emit("web move $step", tappedAtMs)
}

/** T103. The shared web-move and Full song steps, through the same debug logger as the rest of the app. */
object AnderClipLog {
    private val origin = TimeSource.Monotonic.markNow()
    private var webMoveAtMs = 0L
    private var fullSongAtMs = 0L

    private fun nowMs(): Long = origin.elapsedNow().inWholeMilliseconds

    private fun emit(
        text: String,
        ms: Long,
    ) {
        val line = "$text middle=${if (ClipMiddle.matches()) "yes" else "no"} ms=$ms"
        if (BuildConfig.DEBUG) YtLogger.d("AnderClip", line)
    }

    fun webMove(step: String) {
        val now = nowMs()
        if (step == "tapped") webMoveAtMs = now
        emit("web move $step", (now - webMoveAtMs).coerceAtLeast(0L))
    }

    fun fullSong(step: String) {
        val now = nowMs()
        if (step == "started") fullSongAtMs = now
        emit("full song $step", (now - fullSongAtMs).coerceAtLeast(0L))
    }
}
