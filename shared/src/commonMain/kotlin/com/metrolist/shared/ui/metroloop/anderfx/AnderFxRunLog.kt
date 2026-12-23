// MetroLoop (Metrolist fork), GPL-3.0. Own effect, ported from ander-fx
package com.metrolist.shared.ui.metroloop.anderfx

import com.metrolist.shared.BuildConfig
import com.metrolist.shared.youtube.logging.YtLogger
import kotlin.math.roundToInt
import kotlin.time.TimeSource

/**
 * Debug-only timing of one effect run: the first frame, then the average and worst gap between later frames. Logs one
 * `AnderFx` line when the run finishes; a run with no drawn frames is left out.
 */
internal class AnderFxRunLog(
    private val name: String,
) {
    private var clock = TimeSource.Monotonic.markNow()
    private var lastNanos = 0L
    private var firstFrameNanos = 0L
    private var frames = 0
    private var laterGaps = 0
    private var totalGapNanos = 0L
    private var worstGapNanos = 0L
    private var movingSinceNanos = -1L
    private var worstMovingGapNanos = 0L
    private var finished = true

    /** Begins a new run. */
    fun start() {
        clock = TimeSource.Monotonic.markNow()
        lastNanos = 0L
        firstFrameNanos = 0L
        frames = 0
        laterGaps = 0
        totalGapNanos = 0L
        worstGapNanos = 0L
        movingSinceNanos = -1L
        worstMovingGapNanos = 0L
        finished = false
    }

    /** Starts a new run only when the previous one was finished (for a reused effect such as Bloom). */
    fun startIfFinished() {
        if (finished) start()
    }

    /** [moving] false while the change still waits for its picture, so a long wait can be told from a dropped frame. */
    fun recordFrame(moving: Boolean = true) {
        if (finished) return
        val now = clock.elapsedNow().inWholeNanoseconds
        if (frames == 0) {
            firstFrameNanos = now
            lastNanos = now
        } else {
            val gap = (now - lastNanos).coerceAtLeast(0L)
            totalGapNanos += gap
            laterGaps++
            if (gap > worstGapNanos) worstGapNanos = gap
            if (moving && gap > worstMovingGapNanos) worstMovingGapNanos = gap
            lastNanos = now
        }
        if (moving && movingSinceNanos < 0L) movingSinceNanos = now
        frames++
    }

    fun finish() {
        if (finished) return
        finished = true
        if (frames == 0) return
        val firstMs = firstFrameNanos.toDouble() / 1_000_000.0
        val averageMs = if (laterGaps > 0) totalGapNanos.toDouble() / laterGaps / 1_000_000.0 else 0.0
        val worstMs = worstGapNanos.toDouble() / 1_000_000.0
        val movesAtMs = movingSinceNanos.toDouble() / 1_000_000.0
        val worstMovingMs = worstMovingGapNanos.toDouble() / 1_000_000.0
        val message =
            "$name frames=$frames first=${oneDecimal(firstMs)}ms avg=${oneDecimal(averageMs)}ms worst=${oneDecimal(worstMs)}ms " +
                "movesAt=${oneDecimal(movesAtMs)}ms worstMoving=${oneDecimal(worstMovingMs)}ms"
        if (BuildConfig.DEBUG) YtLogger.d("AnderFx", message)
    }

    private fun oneDecimal(value: Double): String {
        val rounded = (value * 10.0).roundToInt()
        return "${rounded / 10}.${rounded % 10}"
    }
}
