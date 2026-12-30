/*
 * MetroLoop (Metrolist fork), GPL-3.0.
 * T164: song covers on the Your Mix card. A music video's picture is a wide frame, often with black bars: the card takes
 * the frame without YouTube's own bars, cuts the ones that belong to the video, and shows the square in the middle.
 */

package com.metrolist.shared.ui.metroloop.home

import androidx.compose.runtime.Composable
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.isSpecified
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.painter.Painter
import com.metrolist.shared.ui.metroloop.immersive.ArtworkContent
import com.metrolist.shared.ui.metroloop.immersive.rememberArtworkContent
import com.metrolist.shared.utils.retainedArtworkUrl

private val VideoPicture = Regex("^https?://[^/]*\\.ytimg\\.com/vi(?:_webp)?/")

internal fun isVideoPicture(url: String): Boolean = VideoPicture.containsMatchIn(url)

/** The same picture without the bars YouTube adds to some sizes. Album covers and photos stay as they are. */
internal fun mixCoverUrl(url: String?): String = url.orEmpty().let { if (isVideoPicture(it)) retainedArtworkUrl(it) else it }

/** Where the picture is inside a video's frame; null while that is being worked out. Other covers are never measured. */
@Composable
internal fun rememberMixCoverContent(url: String): ArtworkContent? =
    if (isVideoPicture(url)) rememberArtworkContent(url) else ArtworkContent.Full

/** The biggest square in the middle of [content], in an image of [width] by [height]. */
internal fun squareInside(
    content: ArtworkContent,
    width: Float,
    height: Float,
): Rect {
    val left = content.left * width
    val top = content.top * height
    val across = content.right * width - left
    val down = content.bottom * height - top
    val side = minOf(across, down)
    val x = left + (across - side) / 2f
    val y = top + (down - side) / 2f
    return Rect(x, y, x + side, y + side)
}

/** Draws [source] so that [squareInside] fills the (square) cover. */
internal class MixCoverPainter(
    private val source: Painter,
    private val content: ArtworkContent,
) : Painter() {
    private var alpha = 1f
    private var colorFilter: ColorFilter? = null

    override val intrinsicSize: Size get() = Size.Unspecified

    override fun applyAlpha(alpha: Float): Boolean {
        this.alpha = alpha
        return true
    }

    override fun applyColorFilter(colorFilter: ColorFilter?): Boolean {
        this.colorFilter = colorFilter
        return true
    }

    override fun DrawScope.onDraw() {
        val image = source.intrinsicSize
        // Nothing is loaded yet, or it has no size of its own.
        if (!image.isSpecified || image.minDimension <= 0f) {
            with(source) { draw(size, alpha, colorFilter) }
            return
        }
        val square = squareInside(content, image.width, image.height)
        if (square.width <= 0f) return
        val across = size.width / square.width
        val down = size.height / square.height
        clipRect {
            translate(-square.left * across, -square.top * down) {
                with(source) { draw(Size(image.width * across, image.height * down), alpha, colorFilter) }
            }
        }
    }
}
