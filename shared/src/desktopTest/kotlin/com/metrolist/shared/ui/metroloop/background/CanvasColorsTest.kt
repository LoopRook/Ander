// MetroLoop (Metrolist fork), GPL-3.0.
package com.metrolist.shared.ui.metroloop.background

import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asComposeImageBitmap
import coil3.PlatformContext
import com.metrolist.shared.utils.artworkColorSourceUrl
import kotlinx.coroutines.runBlocking
import org.jetbrains.skia.Bitmap
import org.jetbrains.skia.ColorAlphaType
import org.jetbrains.skia.ColorType
import org.jetbrains.skia.Image
import org.jetbrains.skia.ImageInfo
import kotlin.io.encoding.Base64
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** T156: the player's colors come from a few frames of a canvas, once, in a form every background can read. */
class CanvasColorsTest {
    private val canvas = "song" to "canvas.mp4"

    private fun sample(
        width: Int = 27,
        height: Int = 48,
        color: (x: Int, y: Int) -> Int,
    ) = CanvasSample(IntArray(width * height) { (0xFF shl 24) or color(it % width, it / width) }, width, height)

    private fun CanvasSample.bitmap(): ImageBitmap {
        val bitmap = Bitmap()
        val _ = bitmap.allocPixels(ImageInfo(width, height, ColorType.BGRA_8888, ColorAlphaType.OPAQUE))
        val bytes = ByteArray(argb.size * 4) { (argb[it / 4] shr (8 * (it % 4))).toByte() }
        val _ = bitmap.installPixels(bytes)
        return bitmap.asComposeImageBitmap()
    }

    private val red = sample { _, _ -> 0xC02020 }
    private val blue = sample { _, _ -> 0x2030C0 }
    private val black = sample { _, _ -> 0x000000 }

    @AfterTest
    fun tearDown() = CanvasColors.clear()

    @Test
    fun oneOddSceneAndBlackFramesDoNotSetTheColors() {
        assertEquals(red, typicalSample(listOf(black, blue, red, red, black)))
        val dim = sample { _, _ -> 0x080402 }
        assertEquals(dim, typicalSample(listOf(black, dim, black)))
    }

    @Test
    fun framesAreTakenSlowlyAndOnlyUntilTheColorsAreKnown() {
        val frame = red.bitmap()
        var now = 0L
        var offers = 0
        while (CanvasColors.wantsFrames(canvas) && offers < 1_000) {
            assertNull(CanvasColors.pictureOf(canvas))
            CanvasColors.offer(canvas, frame, now)
            offers++
            now += 100L
        }
        // The first at once, then one every half second.
        assertEquals((CANVAS_GOOD_SAMPLES - 1) * (CANVAS_SAMPLE_INTERVAL_MS / 100L).toInt() + 1, offers)
        val picture = assertNotNull(CanvasColors.pictureOf(canvas))
        CanvasColors.offer(canvas, blue.bitmap(), now + 60_000L)
        assertEquals(picture, CanvasColors.pictureOf(canvas))
        assertNull(CanvasColors.pictureOf("other" to "canvas.mp4"))
    }

    @Test
    fun aCanvasThatStaysDarkStillEndsTheSampling() {
        repeat(CANVAS_MAX_SAMPLES) { CanvasColors.offer(canvas, black.bitmap(), it * CANVAS_SAMPLE_INTERVAL_MS) }
        assertFalse(CanvasColors.wantsFrames(canvas))
    }

    @Test
    fun theBackgroundReadsTheCanvasPictureAsItReadsACover() =
        runBlocking {
            val halves = sample { _, y -> if (y < 24) 0xE09020 else 0x2030C0 }
            val address = pictureAddress(halves)
            assertEquals(address, artworkColorSourceUrl(address))
            val decoded = Image.makeFromEncoded(Base64.decode(address.substringAfter(',')))
            assertEquals(27 to 48, decoded.width to decoded.height)
            val palette = assertNotNull(extractMeshPalette(PlatformContext.INSTANCE, address))
            val expected = selectMeshColors(quantizeMeshSwatches(halves.argb))
            for (slot in 0 until MESH_SLOT_COUNT) assertEquals(expected[slot], palette[slot])
            val mist = assertNotNull(loadMistCover(PlatformContext.INSTANCE, address)).pixels.blurs.first()
            val top = mist[MIST_GRID / 2]
            val bottom = mist[(MIST_GRID - 1) * MIST_GRID + MIST_GRID / 2]
            assertTrue((top shr 16 and 0xFF) > (top and 0xFF), "the top of the canvas stays on top")
            assertTrue((bottom shr 16 and 0xFF) < (bottom and 0xFF))
        }
}
