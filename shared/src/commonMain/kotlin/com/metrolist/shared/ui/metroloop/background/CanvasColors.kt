// MetroLoop (Metrolist fork), GPL-3.0.
package com.metrolist.shared.ui.metroloop.background

import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.ui.graphics.ImageBitmap
import com.metrolist.shared.ui.metroloop.immersive.detectLetterbox
import kotlin.io.encoding.Base64
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.roundToInt
import kotlin.time.TimeSource

/** Time between two frames taken from a canvas, how many good ones are enough, and how many are looked at in all. */
internal const val CANVAS_SAMPLE_INTERVAL_MS = 500L
internal const val CANVAS_GOOD_SAMPLES = 4
internal const val CANVAS_MAX_SAMPLES = 10

/** A frame darker than this (0..255) says little about the canvas: it fades in from black or is between two scenes. */
private const val CANVAS_DARK_LUMA = 20

/** Both sides of the grid two frames are compared on. */
private const val COMPARE_GRID = 6

internal const val CANVAS_COLORS_KEPT = 24

/** The picture made from the canvas that plays, for parts of the player that take colors from the cover by themselves. */
internal val LocalCanvasPicture = compositionLocalOf<String?> { null }

/** One small opaque ARGB frame. */
internal class CanvasSample(
    val argb: IntArray,
    val width: Int,
    val height: Int,
) {
    /** Mean r, g, b of each cell, so frames of any size compare. */
    val grid: IntArray =
        IntArray(COMPARE_GRID * COMPARE_GRID * 3).also { out ->
            for (row in 0 until COMPARE_GRID) {
                for (column in 0 until COMPARE_GRID) {
                    val rows = cell(row, height)
                    val columns = cell(column, width)
                    var r = 0
                    var g = 0
                    var b = 0
                    for (y in rows) {
                        for (x in columns) {
                            val pixel = argb[y * width + x]
                            r += (pixel shr 16) and 0xFF
                            g += (pixel shr 8) and 0xFF
                            b += pixel and 0xFF
                        }
                    }
                    val count = rows.count() * columns.count()
                    val at = (row * COMPARE_GRID + column) * 3
                    out[at] = r / count
                    out[at + 1] = g / count
                    out[at + 2] = b / count
                }
            }
        }

    val luma: Int = grid.indices.step(3).sumOf { (grid[it] * 77 + grid[it + 1] * 150 + grid[it + 2] * 29) shr 8 } / (grid.size / 3)

    private fun cell(
        index: Int,
        size: Int,
    ): IntRange {
        val from = (index * size / COMPARE_GRID).coerceAtMost(size - 1)
        return from..max(from, (index + 1) * size / COMPARE_GRID - 1)
    }
}

/** The frame most like all the others, so one odd scene never sets the colors; of all-dark frames the lightest. */
internal fun typicalSample(samples: List<CanvasSample>): CanvasSample? {
    val good = samples.filter { it.luma >= CANVAS_DARK_LUMA }
    if (good.isEmpty()) return samples.maxByOrNull { it.luma }
    return good.minByOrNull { one -> good.sumOf { other -> one.grid.indices.sumOf { abs(one.grid[it] - other.grid[it]) } } }
}

/** Collects a few frames of one canvas, slowly, and then is done for good. */
internal class CanvasSampler {
    private val samples = mutableListOf<CanvasSample>()
    private var lastMs: Long? = null

    fun due(nowMs: Long): Boolean = lastMs?.let { nowMs - it >= CANVAS_SAMPLE_INTERVAL_MS } ?: true

    /** The frame to take the colors from, once there are enough; null until then. */
    fun add(
        sample: CanvasSample,
        nowMs: Long,
    ): CanvasSample? {
        lastMs = nowMs
        samples += sample
        val enough = samples.count { it.luma >= CANVAS_DARK_LUMA } >= CANVAS_GOOD_SAMPLES || samples.size >= CANVAS_MAX_SAMPLES
        return if (enough) typicalSample(samples) else null
    }
}

/**
 * MetroLoop: T156. While a canvas or an animated cover plays, the player's background takes its colors from it. A few frames
 * are taken once per canvas and the most typical one becomes a tiny picture with an address of its own, so every
 * background look, the lyrics' backdrops and the gradient read it exactly as they read a cover, and fade to it the same
 * way. Until then, and on a device that hands out no frames, the cover's colors stay.
 *
 * Touched from the UI thread only.
 */
internal object CanvasColors {
    private val pictures = mutableStateMapOf<Pair<String, String>, String>()
    private val order = ArrayDeque<Pair<String, String>>()
    private val samplers = LinkedHashMap<Pair<String, String>, CanvasSampler>()
    private val clock = TimeSource.Monotonic.markNow()

    /** The address of the picture made from this canvas, or null while there is none. */
    fun pictureOf(canvas: Pair<String, String>?): String? = canvas?.let { pictures[it] }

    /** False once the colors are known, so the canvas stops handing out frames. */
    fun wantsFrames(canvas: Pair<String, String>): Boolean = canvas !in pictures

    fun offer(
        canvas: Pair<String, String>,
        frame: ImageBitmap?,
        nowMs: Long = clock.elapsedNow().inWholeMilliseconds,
    ) {
        if (frame == null || frame.width <= 0 || frame.height <= 0 || !wantsFrames(canvas)) return
        val sampler = samplers.getOrPut(canvas) { CanvasSampler() }
        while (samplers.size > CANVAS_COLORS_KEPT) samplers.remove(samplers.keys.first())
        if (!sampler.due(nowMs)) return
        val argb = IntArray(frame.width * frame.height)
        frame.readPixels(argb)
        val typical = sampler.add(CanvasSample(argb, frame.width, frame.height), nowMs) ?: return
        samplers.remove(canvas)
        order.addLast(canvas)
        while (order.size > CANVAS_COLORS_KEPT) pictures.remove(order.removeFirst())
        pictures[canvas] = pictureAddress(typical)
    }

    fun clear() {
        pictures.clear()
        order.clear()
        samplers.clear()
    }
}

/** [sample] without black bars, as an uncompressed BMP in a data address, which the image loader reads like any other. */
internal fun pictureAddress(sample: CanvasSample): String {
    val picture = detectLetterbox(sample.width, sample.height, sample.argb, sample.width, sample.height)
    val left = (picture.left * sample.width).roundToInt().coerceIn(0, sample.width - 1)
    val top = (picture.top * sample.height).roundToInt().coerceIn(0, sample.height - 1)
    val width = ((picture.right * sample.width).roundToInt() - left).coerceIn(1, sample.width - left)
    val height = ((picture.bottom * sample.height).roundToInt() - top).coerceIn(1, sample.height - top)
    val rowBytes = (width * 3 + 3) / 4 * 4
    val bytes = ByteArray(BMP_HEADER + rowBytes * height)

    fun put(
        at: Int,
        value: Int,
        size: Int,
    ) = repeat(size) { bytes[at + it] = (value shr (8 * it)).toByte() }
    bytes[0] = 'B'.code.toByte()
    bytes[1] = 'M'.code.toByte()
    put(2, bytes.size, 4)
    put(10, BMP_HEADER, 4)
    put(14, 40, 4)
    put(18, width, 4)
    put(22, height, 4)
    put(26, 1, 2)
    put(28, 24, 2)
    put(34, rowBytes * height, 4)
    for (y in 0 until height) {
        for (x in 0 until width) {
            val pixel = sample.argb[(top + y) * sample.width + left + x]
            // Rows run from the bottom up, each pixel blue first.
            put(BMP_HEADER + (height - 1 - y) * rowBytes + x * 3, pixel, 3)
        }
    }
    return "data:image/bmp;base64," + Base64.encode(bytes)
}

private const val BMP_HEADER = 54
