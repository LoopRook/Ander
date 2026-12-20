// MetroLoop (Metrolist fork), GPL-3.0. Own effect, ported from ander-fx
package com.metrolist.shared.ui.metroloop.transition

import com.metrolist.shared.ui.metroloop.anderfx.ANDER_FX_NOISE
import org.jetbrains.skia.Bitmap
import org.jetbrains.skia.ImageInfo
import org.jetbrains.skia.Paint
import org.jetbrains.skia.Rect
import org.jetbrains.skia.RuntimeEffect
import org.jetbrains.skia.RuntimeShaderBuilder
import org.jetbrains.skia.Surface
import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * Four squares share each corner of the noise, and each works the corner out for itself. The old hash multiplied fractions,
 * and a phone's graphics chip rounded them differently per square, so the squares did not meet and the song change showed
 * hard-edged blocks. The PC never showed it. What can be checked here is why it cannot happen: every step is a whole number
 * small enough to be exact, so the shader must equal the same steps in integers, and no step may pass 2^24.
 */
class AnderFxNoiseTest {
    private val side = 128
    private var largest = 0

    private fun scramble(v: Int): Int {
        largest = maxOf(largest, v * (v * 14 + 337) + 985)
        return (v * (v * 14 + 337) + 985).mod(1024)
    }

    private fun expected(
        x: Int,
        y: Int,
    ): Int = scramble((scramble((scramble(x.mod(1024)) + y).mod(1024)) + 944).mod(1024))

    private fun hashes(
        originX: Int,
        originY: Int,
    ): IntArray {
        val effect =
            RuntimeEffect.makeForShader(
                "uniform float2 uOrigin;\n$ANDER_FX_NOISE\n" +
                    "half4 main(float2 px) { float v = floor(hash(floor(px) + uOrigin) * 1023.0 + 0.5); " +
                    "return half4(floor(v / 256.0) / 255.0, mod(v, 256.0) / 255.0, 0.0, 1.0); }",
            )
        val builder = RuntimeShaderBuilder(effect)
        builder.uniform("uOrigin", originX.toFloat(), originY.toFloat())
        val surface = Surface.makeRasterN32Premul(side, side)
        surface.canvas.drawRect(Rect.makeWH(side.toFloat(), side.toFloat()), Paint().apply { shader = builder.makeShader() })
        val bitmap = Bitmap()
        bitmap.allocPixels(ImageInfo.makeN32Premul(side, side))
        surface.readPixels(bitmap, 0, 0)
        return IntArray(side * side) { bitmap.getColor(it % side, it / side).let { c -> (c shr 16 and 0xFF) * 256 + (c shr 8 and 0xFF) } }
    }

    @Test
    fun everyCornerIsTheSameWholeNumberSum() {
        // The effects read corners from just under 0 to about 60; the dither reads whole pixels, up to a tablet's size.
        listOf(-8 to -8, 0 to 0, 960 to 2300, 4000 to 4000).forEach { (x, y) ->
            val drawn = hashes(x, y)
            drawn.indices.forEach { assertEquals(expected(x + it % side, y + it / side), drawn[it], "corner $it from $x, $y") }
        }
        (0 until 1024).forEach { scramble(it) }
        assertTrue(largest < 1 shl 24, "$largest is past what a graphics chip counts exactly")
    }

    @Test
    fun theNoiseStillLooksRandom() {
        val drawn = hashes(0, 0)
        assertTrue(drawn.toSet().size > 900, "values used: ${drawn.toSet().size}")
        val mean = drawn.average()
        assertTrue(mean in 490.0..533.0, "mean $mean")
        listOf(1, side, side + 1).forEach { step ->
            val pairs = drawn.indices.filter { it + step < drawn.size }
            val together = pairs.sumOf { (drawn[it] - mean) * (drawn[it + step] - mean) } / drawn.sumOf { (it - mean) * (it - mean) }
            assertTrue(abs(together) < 0.1, "neighbours $step apart go together by $together")
        }
    }
}
