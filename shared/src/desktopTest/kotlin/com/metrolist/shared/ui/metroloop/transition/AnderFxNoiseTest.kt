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
import kotlin.test.assertTrue

/**
 * Four squares share each corner of the noise, and each works the corner out for itself. A phone's graphics chip lands a
 * hair off the whole number in some of them, so the corner's value must not depend on that hair: otherwise the squares do
 * not meet and the song change shows hard-edged blocks.
 */
class AnderFxNoiseTest {
    private val side = 64

    private fun hashes(offset: Float): IntArray {
        val effect =
            RuntimeEffect.makeForShader(
                "uniform float uOff;\n$ANDER_FX_NOISE\n" +
                    "half4 main(float2 px) { return half4(half3(hash(floor(px) + uOff)), 1.0); }",
            )
        val builder = RuntimeShaderBuilder(effect)
        builder.uniform("uOff", offset)
        val surface = Surface.makeRasterN32Premul(side, side)
        surface.canvas.drawRect(Rect.makeWH(side.toFloat(), side.toFloat()), Paint().apply { shader = builder.makeShader() })
        val bitmap = Bitmap()
        bitmap.allocPixels(ImageInfo.makeN32Premul(side, side))
        surface.readPixels(bitmap, 0, 0)
        return IntArray(side * side) { bitmap.getColor(it % side, it / side) and 0xFF }
    }

    @Test
    fun aCornerKeepsItsValueWhenTheChipLandsAHairOff() {
        val exact = hashes(0f)
        assertTrue(exact.toSet().size > 100, "the noise should still vary from corner to corner")
        listOf(-0.001f, -0.0001f, 0.0001f, 0.001f).forEach { hair ->
            val off = hashes(hair)
            val worst = exact.indices.maxOf { abs(exact[it] - off[it]) }
            assertTrue(worst <= 1, "a corner moved by $worst of 255 when its place was $hair off")
        }
    }
}
