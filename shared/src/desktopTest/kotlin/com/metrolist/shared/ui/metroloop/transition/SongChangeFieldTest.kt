// MetroLoop (Metrolist fork), GPL-3.0. Own effect, ported from ander-fx
package com.metrolist.shared.ui.metroloop.transition

import com.metrolist.shared.ui.metroloop.anderfx.SongChangeEffect
import com.metrolist.shared.ui.metroloop.anderfx.SongChangeFrame
import com.metrolist.shared.ui.metroloop.anderfx.shaderSource
import org.jetbrains.skia.ColorType
import org.jetbrains.skia.FilterTileMode
import org.jetbrains.skia.Image
import org.jetbrains.skia.ImageInfo
import org.jetbrains.skia.Paint
import org.jetbrains.skia.Rect
import org.jetbrains.skia.RuntimeEffect
import org.jetbrains.skia.RuntimeShaderBuilder
import org.jetbrains.skia.SamplingMode
import org.jetbrains.skia.Surface
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.pow
import kotlin.test.Test
import kotlin.test.assertTrue

/** One layer of a song change, drawn by the real shader with Skia. */
internal fun drawSongChangeLayer(
    source: String,
    cover: Image,
    frame: SongChangeFrame,
): Surface {
    val builder =
        RuntimeShaderBuilder(RuntimeEffect.makeForShader(source)).apply {
            uniform("uSize", frame.widthPx, frame.heightPx)
            uniform("uField", frame.fieldWidthPx, frame.fieldHeightPx)
            uniform("uOffset", frame.offsetXPx, frame.offsetYPx)
            uniform("uCalmTop", frame.calmTopPx)
            uniform("uProgress", frame.progress)
            uniform("uDirection", frame.direction.toFloat())
            uniform("uRole", frame.role.toFloat())
            uniform("uStacked", if (frame.stacked) 1f else 0f)
            child("uCover", cover.makeShader(FilterTileMode.CLAMP, FilterTileMode.CLAMP, SamplingMode.LINEAR))
        }
    val surface = Surface.makeRasterN32Premul(frame.widthPx.toInt(), frame.heightPx.toInt())
    surface.canvas.drawRect(Rect.makeWH(frame.widthPx, frame.heightPx), Paint().apply { shader = builder.makeShader() })
    return surface
}

/** T129: the cover card, the full-width art and the background are parts of one wave over the whole player. */
class SongChangeFieldTest {
    private val fieldWidth = 108
    private val fieldHeight = 234

    private fun image(
        width: Int,
        height: Int,
        argb: (x: Int, y: Int) -> Int,
    ): Image {
        val bytes = ByteArray(width * height * 4)
        for (i in 0 until width * height) {
            val c = argb(i % width, i / width)
            // Only greys are used, so the byte order of N32 does not matter.
            for (b in 0..3) bytes[i * 4 + b] = (c shr (b * 8)).toByte()
        }
        return Image.makeRaster(ImageInfo.makeN32Premul(width, height), bytes, width * 4)
    }

    private fun grey(level: Int) = (0xFF shl 24) or (level * 0x010101)

    private fun pixels(surface: Surface): ByteArray =
        surface
            .makeImageSnapshot()
            .peekPixels()!!
            .buffer.bytes

    private fun frame(
        progress: Float,
        role: Int,
        calmTop: Float = fieldHeight * 2f,
    ) = SongChangeFrame(progress, 1, role, fieldWidth.toFloat(), fieldHeight.toFloat(), stacked = true, calmTopPx = calmTop)

    @Test
    fun aCardShowsExactlyItsOwnPartOfTheWholeWave() {
        val cardWidth = 96
        val cardLeft = 6
        val cardTop = 40
        val whole = image(fieldWidth, fieldHeight) { _, _ -> grey(150) }
        val card = image(cardWidth, cardWidth) { _, _ -> grey(150) }
        for (effect in SongChangeEffect.entries) {
            for (p in listOf(0.2f, 0.4f, 0.6f, 0.8f)) {
                for (role in 0..1) {
                    val all = pixels(drawSongChangeLayer(effect.shaderSource, whole, frame(p, role)))
                    val part =
                        pixels(
                            drawSongChangeLayer(
                                effect.shaderSource,
                                card,
                                frame(p, role).copy(
                                    widthPx = cardWidth.toFloat(),
                                    heightPx = cardWidth.toFloat(),
                                    offsetXPx = cardLeft.toFloat(),
                                    offsetYPx = cardTop.toFloat(),
                                ),
                            ),
                        )
                    var worst = 0
                    for (y in 0 until cardWidth) {
                        for (x in 0 until cardWidth * 4) {
                            val a = all[(y + cardTop) * fieldWidth * 4 + cardLeft * 4 + x].toInt() and 0xFF
                            worst = max(worst, abs(a - (part[y * cardWidth * 4 + x].toInt() and 0xFF)))
                        }
                    }
                    // Soft colours dithers by its own pixels, which is one step either way.
                    assertTrue(worst <= 2, "$effect p=$p role=$role: the card is $worst/255 off the wave around it")
                }
            }
        }
    }

    private fun light(level: Int) = (level / 255.0).pow(2.2)

    /** Relative luminance of one drawn pixel. */
    private fun light(
        bytes: ByteArray,
        at: Int,
    ): Double {
        val channels = List(3) { light(bytes[at + it].toInt() and 0xFF) }
        val (red, blue) = if (ColorType.N32 == ColorType.BGRA_8888) channels[2] to channels[0] else channels[0] to channels[2]
        return 0.2126 * red + 0.7152 * channels[1] + 0.0722 * blue
    }

    @Test
    fun noEffectOutshinesTheBackgroundUnderWhiteText() {
        // The Live Background's own ceiling, plus one step of rounding.
        val ceiling = light((0.160.pow(1 / 2.2) * 255).toInt() + 2)
        for (level in listOf(4, 60, 110, 170)) {
            val background = image(fieldWidth, fieldHeight) { x, y -> grey(level + (x + y) % 3) }
            for (effect in SongChangeEffect.entries) {
                for (step in 0..20) {
                    for (role in 0..1) {
                        val drawn = pixels(drawSongChangeLayer(effect.shaderSource, background, frame(step / 20f, role, calmTop = 0f)))
                        for (i in 0 until fieldWidth * fieldHeight) {
                            val value = light(drawn, i * 4)
                            assertTrue(
                                value <= max(ceiling, light(level + 4)),
                                "$effect p=${step / 20f} role=$role turns a background of $level into luminance $value",
                            )
                        }
                    }
                }
            }
        }
    }

    @Test
    fun theBackgroundStartsAndEndsUntouched() {
        val background = image(fieldWidth, fieldHeight) { x, y -> grey((x * 2 + y) % 200) }
        val plain = background.peekPixels()!!.buffer.bytes
        for (effect in SongChangeEffect.entries) {
            for ((p, role) in listOf(0f to 0, 1f to 1)) {
                val drawn = pixels(drawSongChangeLayer(effect.shaderSource, background, frame(p, role, calmTop = 0f)))
                val worst = plain.indices.maxOf { abs((plain[it].toInt() and 0xFF) - (drawn[it].toInt() and 0xFF)) }
                assertTrue(worst <= 1, "$effect p=$p is $worst/255 off the plain background")
            }
        }
    }
}
