// MetroLoop (Metrolist fork), GPL-3.0. Own effect, ported from ander-fx round 4
package com.metrolist.shared.ui.metroloop.background

import com.metrolist.shared.settings.LiveBackgroundLook
import com.metrolist.shared.ui.metroloop.anderfx.ANDER_FX_MIST_SOURCE
import com.metrolist.shared.ui.metroloop.anderfx.stillSeconds
import com.metrolist.shared.ui.metroloop.immersive.immersiveMeltAlpha
import org.jetbrains.skia.ColorAlphaType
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
import kotlin.math.ceil
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.pow
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** Draws the real Mist shader with Skia over awkward covers and checks what the player relies on. */
class MistPixelTest {
    private val width = 108
    private val height = 234
    private val artHeight = 138f

    /** The title starts 36 dp above the art's end: at these shares of the art's height, on a small, a middling and a tall phone. */
    private val titleTops = listOf(0.899f, 0.927f, 0.937f)

    private fun cover(colour: (x: Int, y: Int) -> Int): MistPixels =
        mistPixels(IntArray(64 * 64) { (0xFF shl 24) or colour(it % 64, it / 64) }, 64, 64)

    private val covers =
        mapOf(
            "white" to cover { _, _ -> 0xFFFFFF },
            "black" to cover { _, _ -> 0x000000 },
            "yellow" to cover { _, _ -> 0xFFE53B },
            "pastel" to
                cover { x, y ->
                    if (y < 32) {
                        0xFFD9C8
                    } else if (x < 32) {
                        0xBDEBD2
                    } else {
                        0xFFC9B0
                    }
                },
            "tiles" to cover { x, y -> listOf(0xFF5A36, 0x2456C8, 0xFFC93C, 0x18A999, 0xFFF3DC)[(x / 8 + y / 8 * 3) % 5] },
            "halves" to cover { _, y -> if (y < 32) 0xF2B33D else 0x101A3A },
            "grey" to cover { _, y -> (0x40 + y * 2) * 0x010101 },
            "orange" to cover { _, y -> if (y < 32) 0xF2A03A else 0xE88A2A },
            // A white page with an orange head (a fifth of it) and a black coat, and a black one with red.
            "drawing" to
                cover { x, y ->
                    if (hypot(x - 32f, y - 22f) < 17f) {
                        0xE89A35
                    } else if (x in 26..34 && y > 38) {
                        0x2A2A2E
                    } else {
                        0xE2E2E2
                    }
                },
            "night" to cover { x, y -> if ((x / 8 + y / 8) % 3 == 0) 0xE01020 else 0x0C0C10 },
        )

    private fun render(
        cover: MistPixels,
        seconds: Float,
        open: Float = 0f,
        alpha: Float = 1f,
        scale: Int = 1,
        titleTop: Float = titleTops.last(),
    ): IntArray {
        val width = width * scale
        val height = height * scale
        val artHeight = artHeight * scale
        val blurInfo = ImageInfo(MIST_GRID, MIST_GRID, ColorType.BGRA_8888, ColorAlphaType.OPAQUE)
        val builder = RuntimeShaderBuilder(RuntimeEffect.makeForShader(ANDER_FX_MIST_SOURCE))
        builder.uniform("uSize", width.toFloat(), height.toFloat())
        builder.uniform("uTime", seconds)
        builder.uniform("uArtH", artHeight)
        builder.uniform("uTitle", artHeight * titleTop)
        builder.uniform("uOpen", open)
        builder.uniform("uAlpha", alpha)
        builder.uniform("uCrop", width / artHeight, 1f)
        builder.uniform("uLead", cover.leadA, cover.leadB)
        builder.uniform("uColourful", cover.colourful)
        builder.uniform("uTint", cover.tint)
        cover.blurs.forEachIndexed { i, blur ->
            val bytes = ByteArray(blur.size * 4) { (blur[it / 4] shr (it % 4 * 8)).toByte() }
            val image = Image.makeRaster(blurInfo, bytes, MIST_GRID * 4)
            builder.child("uBlur$i", image.makeShader(FilterTileMode.CLAMP, FilterTileMode.CLAMP, SamplingMode.LINEAR))
        }
        val surface = Surface.makeRaster(ImageInfo(width, height, ColorType.BGRA_8888, ColorAlphaType.PREMUL))
        try {
            surface.canvas.clear(0)
            surface.canvas.drawRect(
                Rect.makeWH(width.toFloat(), height.toFloat()),
                Paint().apply { shader = builder.makeShader() },
            )
            val pixmap = checkNotNull(surface.makeImageSnapshot().peekPixels())
            val raw = pixmap.buffer.bytes
            return IntArray(width * height) {
                val at = it / width * pixmap.rowBytes + it % width * 4
                (0..3).fold(0) { sum, c -> sum or ((raw[at + c].toInt() and 0xFF) shl (c * 8)) }
            }
        } finally {
            surface.close()
        }
    }

    private fun channel(
        pixel: Int,
        shift: Int,
    ) = (pixel shr shift) and 0xFF

    private fun whiteContrast(pixel: Int): Double {
        fun linear(shift: Int): Double {
            val v = channel(pixel, shift) / 255.0
            return if (v <= 0.04045) v / 12.92 else ((v + 0.055) / 1.055).pow(2.4)
        }
        return 1.05 / (0.2126 * linear(16) + 0.7152 * linear(8) + 0.0722 * linear(0) + 0.05)
    }

    /** The sharp cover as the player draws it on top, at its whitest, with the blur behind it. */
    @Test
    fun whiteTextStaysReadableFromTheTitleDownAtEveryMoment() {
        for (titleTop in titleTops) {
            for ((name, cover) in covers) {
                for (seconds in 0..120 step 10) {
                    val pixels = render(cover, seconds.toFloat(), titleTop = titleTop)
                    val worst =
                        (ceil(artHeight * titleTop).toInt() * width until pixels.size).minOf {
                            val sharp = immersiveMeltAlpha((it / width + 0.5f) / artHeight, titleTop)
                            whiteContrast(if (name == "white") overlaid(pixels[it], sharp) else pixels[it])
                        }
                    assertTrue(worst >= 4.5, "$name at $seconds s, title at $titleTop: $worst")
                }
            }
        }
    }

    private fun overlaid(
        pixel: Int,
        whiteAlpha: Float,
    ): Int = (0..16 step 8).fold(0) { sum, c -> sum or ((channel(pixel, c) * (1f - whiteAlpha) + 255f * whiteAlpha).toInt() shl c) }

    @Test
    fun withoutTheArtWhiteTextIsReadableEverywhere() {
        for ((name, cover) in covers) {
            val worst = render(cover, LiveBackgroundLook.MIST.stillSeconds, open = 1f).minOf { whiteContrast(it) }
            assertTrue(worst >= 4.5, "$name: $worst")
        }
    }

    /** At a phone's own width, where an edge would show: a gradient gets finer with size, an edge does not. */
    @Test
    fun nothingBelowTheTitleHasAHardEdge() {
        val scale = 10
        val wide = width * scale
        for ((name, cover) in covers) {
            val pixels = render(cover, LiveBackgroundLook.MIST.stillSeconds, scale = scale)
            var worst = 0
            for (y in (artHeight * scale * titleTops.last()).toInt() until height * scale - 1) {
                for (x in 0 until wide - 1) {
                    val here = pixels[y * wide + x]
                    for (shift in 0..16 step 8) {
                        val level = channel(here, shift)
                        worst = max(worst, abs(level - channel(pixels[y * wide + x + 1], shift)))
                        worst = max(worst, abs(level - channel(pixels[(y + 1) * wide + x], shift)))
                    }
                }
            }
            assertTrue(worst <= 8, "$name: a step of $worst levels")
        }
    }

    @Test
    fun aGreyCoverStaysGreyAndAColourfulOneDoesNotTurnGrey() {
        fun spread(pixel: Int): Int {
            val c = listOf(channel(pixel, 0), channel(pixel, 8), channel(pixel, 16))
            return c.max() - c.min()
        }
        assertEquals(0f, covers.getValue("grey").colourful)
        assertEquals(1f, covers.getValue("tiles").colourful)
        val from = height * 70 / 100 * width
        assertTrue(render(covers.getValue("grey"), 23f).drop(from).all { spread(it) <= 6 })
        assertTrue(render(covers.getValue("tiles"), 23f).drop(from).map { spread(it) }.average() > 30)
    }

    /** Mean red, green and blue below the title. */
    private fun below(name: String): List<Double> {
        val pixels = render(covers.getValue(name), 23f).drop(height * 70 / 100 * width)
        return listOf(16, 8, 0).map { shift -> pixels.map { channel(it, shift) }.average() }
    }

    @Test
    fun orangeStaysOrangeAndDoesNotTurnRose() {
        val (red, green, blue) = below("orange")
        assertTrue(red > green + 30 && green > blue + 20, "$red, $green, $blue")
    }

    @Test
    fun aMostlyWhiteCoverWithOneStrongColourIsGreyAndABlackOneKeepsItsRed() {
        assertEquals(0f, covers.getValue("drawing").tint)
        val drawing = below("drawing")
        assertTrue(drawing.max() - drawing.min() < 45, "$drawing")
        assertEquals(1f, covers.getValue("night").tint)
        val (red, green, blue) = below("night")
        assertTrue(red > 2.5 * max(green, blue), "$red, $green, $blue")
    }

    @Test
    fun theIncomingCoverFadesInWithPremultipliedAlpha() {
        val half = render(covers.getValue("white"), 23f, alpha = 0.5f)
        assertTrue(half.all { abs(channel(it, 24) - 128) <= 1 })
        assertTrue(half.all { pixel -> listOf(0, 8, 16).all { channel(pixel, it) <= channel(pixel, 24) } })
    }
}
