/*
 * MetroLoop (Metrolist fork), GPL-3.0.
 * T164: a music video's picture on the Your Mix card has no black bars. The pictures are drawn here.
 */

package com.metrolist.shared.ui.metroloop.home

import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.painter.BitmapPainter
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.use
import com.metrolist.shared.ui.metroloop.immersive.ArtworkContent
import com.metrolist.shared.ui.metroloop.immersive.detectLetterbox
import kotlin.test.Test
import kotlin.test.assertEquals

class MixCoverTest {
    @Test
    fun aVideoPictureIsAskedWithoutTheBarsYouTubeAdds() {
        val clean = "https://i.ytimg.com/vi/invented001/mqdefault.jpg"
        for (size in listOf("hqdefault", "sddefault", "mqdefault", "maxresdefault")) {
            assertEquals(clean, mixCoverUrl("https://i.ytimg.com/vi/invented001/$size.jpg"))
        }
        assertEquals(clean, mixCoverUrl("https://i.ytimg.com/vi/invented001/hqdefault.jpg?sqp=abc=&rs=def"))
        for (square in listOf(
            "https://yt3.googleusercontent.com/invented=s1200",
            "https://lh3.googleusercontent.com/invented=w544-h544-p-l90-rj",
        )) {
            assertEquals(square, mixCoverUrl(square))
        }
        assertEquals("", mixCoverUrl(null))
    }

    @Test
    fun noBarIsLeftOnTheCover() {
        // The scene brings the drawing code this needs.
        ImageComposeScene(1, 1).use {
            // A plain wide frame, one with cinema bars, and a square cover between side bars.
            assertAllPicture(frame(128, 72, Offset.Zero, Size(128f, 72f)))
            assertAllPicture(frame(128, 72, Offset(0f, 9f), Size(128f, 54f)))
            assertAllPicture(frame(128, 72, Offset(28f, 0f), Size(72f, 72f)))
        }
    }

    @Test
    fun theMiddleIsShownWithoutStretching() {
        val square = squareInside(ArtworkContent(0f, 0.125f, 1f, 0.875f), 1280f, 720f)
        assertEquals(540f, square.width)
        assertEquals(540f, square.height)
        assertEquals(Offset(640f, 360f), square.center)
        assertEquals(Size(720f, 720f), squareInside(ArtworkContent.Full, 1280f, 720f).size)
    }

    private fun frame(
        width: Int,
        height: Int,
        at: Offset,
        size: Size,
    ) = drawn(width, height) {
        drawRect(Color.Black)
        drawRect(Color.Red, at, size)
    }

    private fun assertAllPicture(frame: ImageBitmap) {
        val content = detectLetterbox(frame.width, frame.height, pixels(frame), frame.width, frame.height)
        val cover = drawn(100, 100) { with(MixCoverPainter(BitmapPainter(frame), content)) { draw(size) } }
        assertEquals(0, pixels(cover).count { it != 0xFFFF0000.toInt() }, "pixels that are not picture")
    }

    private fun pixels(bitmap: ImageBitmap) = IntArray(bitmap.width * bitmap.height).also { bitmap.readPixels(it) }

    private fun drawn(
        width: Int,
        height: Int,
        block: DrawScope.() -> Unit,
    ): ImageBitmap {
        val bitmap = ImageBitmap(width, height)
        CanvasDrawScope().draw(Density(1f), LayoutDirection.Ltr, Canvas(bitmap), Size(width.toFloat(), height.toFloat()), block)
        return bitmap
    }
}
