// MetroLoop (Metrolist fork), GPL-3.0. Own effect, ported from ander-fx
package com.metrolist.shared.ui.metroloop.anderfx

import com.metrolist.shared.BuildConfig
import com.metrolist.shared.youtube.logging.YtLogger
import kotlin.math.roundToInt
import kotlin.time.TimeSource

/**
 * Debug-only timing of one effect run: frames drawn and the average and worst gap between them. Logs one `AnderFx`
 * line when the run finishes; compiled out of release logging by the BuildConfig.DEBUG check.
 */
internal class AnderFxRunLog(
    private val name: String,
) {
    private var clock = TimeSource.Monotonic.markNow()
    private var lastNanos = 0L
    private var frames = 0
    private var gaps = 0
    private var totalGapNanos = 0L
    private var worstGapNanos = 0L
    private var finished = false

    /** Begins a new run after the previous one was finished (for a reused effect such as the Bloom overlay). */
    fun start() {
        if (!finished) return
        clock = TimeSource.Monotonic.markNow()
        lastNanos = 0L
        frames = 0
        gaps = 0
        totalGapNanos = 0L
        worstGapNanos = 0L
        finished = false
    }

    fun recordFrame() {
        if (finished) return
        val now = clock.elapsedNow().inWholeNanoseconds
        if (frames == 0) {
            lastNanos = now
        } else {
            val gap = (now - lastNanos).coerceAtLeast(0L)
            totalGapNanos += gap
            gaps++
            if (gap > worstGapNanos) worstGapNanos = gap
            lastNanos = now
        }
        frames++
    }

    fun finish() {
        if (finished) return
        finished = true
        if (!BuildConfig.DEBUG) return
        val averageMs = if (gaps > 0) totalGapNanos.toDouble() / gaps / 1_000_000.0 else 0.0
        val worstMs = worstGapNanos.toDouble() / 1_000_000.0
        YtLogger.d(
            "AnderFx",
            "$name frames=$frames avg=${oneDecimal(averageMs)}ms worst=${oneDecimal(worstMs)}ms",
        )
    }

    private fun oneDecimal(value: Double): String {
        val rounded = (value * 10.0).roundToInt()
        return "${rounded / 10}.${rounded % 10}"
    }
}
