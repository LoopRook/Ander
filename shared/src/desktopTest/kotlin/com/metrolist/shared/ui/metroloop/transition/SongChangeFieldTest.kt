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
            uniform("uCalmHead", frame.calmHeadPx)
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

    /** The hardest picture for a bent one: white right beside black, and pure black on its own. */
    @Test
    fun aBrightNeighbourNeverLightsUpADarkPlaceUnderWhiteText() {
        val ceiling = light((0.160.pow(1 / 2.2) * 255).toInt() + 2)
        val pictures =
            mapOf(
                "black" to { _: Int, _: Int -> 0 },
                "bars" to { x: Int, _: Int -> if ((x / 9) % 2 == 0) 0 else 255 },
                "rows" to { _: Int, y: Int -> if ((y / 9) % 2 == 0) 0 else 255 },
                "halves" to { x: Int, _: Int -> if (x < fieldWidth / 2) 0 else 255 },
            )
        for ((name, level) in pictures) {
            val background = image(fieldWidth, fieldHeight) { x, y -> grey(level(x, y)) }
            for (effect in SongChangeEffect.entries) {
                for (direction in listOf(1, -1)) {
                    for (stacked in listOf(true, false)) {
                        for (step in 0..20) {
                            for (role in 0..1) {
                                val frame = frame(step / 20f, role, calmTop = 0f).copy(direction = direction, stacked = stacked)
                                val drawn = pixels(drawSongChangeLayer(effect.shaderSource, background, frame))
                                for (y in 0 until fieldHeight) {
                                    for (x in 0 until fieldWidth) {
                                        if (level(x, y) != 0) continue
                                        val value = light(drawn, (y * fieldWidth + x) * 4)
                                        assertTrue(
                                            value <= ceiling,
                                            "$effect p=${step / 20f} role=$role direction=$direction stacked=$stacked: " +
                                                "$name turns black into luminance $value at $x,$y",
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    /** Lowest contrast of white over the top band of a full-screen cover, with the scrim and the shade drawn above the effect. */
    private fun topContrast(
        effect: SongChangeEffect?,
        cover: Int,
        progress: Float,
        roles: Int,
    ): Double {
        val picture = image(fieldWidth, fieldHeight) { _, _ -> grey(cover) }
        val inset = fieldHeight * 0.118f
        val tone = if (cover > 128) 0.30 else 0.07
        val base =
            effect?.let {
                List(roles) { role ->
                    val frame = frame(progress, role, calmTop = fieldHeight * 0.6f).copy(calmHeadPx = inset)
                    pixels(drawSongChangeLayer(it.shaderSource, picture, frame))
                }
            }
        var worst = 21.0
        for (y in 0 until inset.toInt()) {
            val t = (y + 0.5) / (inset * 1.5)
            val scrim = 0.45 * (1 - t * t * t * (t * (t * 6 - 15) + 10))
            val at = (y + 0.5) / inset
            val shade = if (at < 0.45) 0.52 + (0.20 - 0.52) * at / 0.45 else 0.20 * (1 - (at - 0.45) / 0.55)
            for (x in 0 until fieldWidth) {
                val i = (y * fieldWidth + x) * 4
                val channels =
                    List(3) { c ->
                        var value = cover / 255.0
                        base?.forEach { layer ->
                            value = value * (1 - (layer[i + 3].toInt() and 0xFF) / 255.0) + (layer[i + c].toInt() and 0xFF) / 255.0
                        }
                        ((value * (1 - scrim) + tone * 0.5 * scrim) * (1 - shade)).pow(2.2)
                    }
                val (red, blue) = if (ColorType.N32 == ColorType.BGRA_8888) channels[2] to channels[0] else channels[0] to channels[2]
                worst = minOf(worst, 1.05 / (0.2126 * red + 0.7152 * channels[1] + 0.0722 * blue + 0.05))
            }
        }
        return worst
    }

    /** White icons on top of a full-screen cover read as well during a change as at rest. */
    @Test
    fun whiteIconsOnTopOfTheScreenStayReadable() {
        val report = StringBuilder()
        var failed = false
        for (cover in listOf(0, 40, 90, 150, 200, 255)) {
            val rest = topContrast(null, cover, 0f, 0)
            for (effect in SongChangeEffect.entries) {
                val worst = (1..39).minOf { topContrast(effect, cover, it / 40f, 2) }
                report.append("cover=$cover rest=${(rest * 100).toInt() / 100.0} $effect worst=${(worst * 100).toInt() / 100.0}\n")
                if (worst < minOf(rest, 4.5) - 0.05) failed = true
            }
        }
        assertTrue(!failed, report.toString())
    }
}
