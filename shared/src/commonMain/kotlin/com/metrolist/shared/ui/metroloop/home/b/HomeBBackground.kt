/*
 * MetroLoop (Metrolist fork), GPL-3.0.
 * T49: style B's one background for the whole page (the round 9 ".St .mus" gradient). It is drawn once, in page
 * coordinates, so it scrolls with the scenes, and ends in the deep colour for the rest of the page.
 */

package com.metrolist.shared.ui.metroloop.home.b

import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.unit.IntSize
import kotlin.math.ceil

// Design units, from measurements section 1.
private const val WALL_END = 456f
private const val FLOOR_AT = 588f
private const val DEEP_AT = 760f
private const val GLOW_X = 196f
private const val GLOW_Y = 277f
private const val GLOW_RX = 470f
private const val GLOW_RY = 429f
private const val GLOW_STOP = 0.72f
private const val SIDE_X = 164.6f
private const val SIDE_Y = 904f
private const val SIDE_RX = 470f
private const val SIDE_RY = 354f
private const val SIDE_STOP = 0.76f

/**
 * Draws the page background behind everything that follows; [scale] is [HomeBMetrics.scale] times the density. T133: on a page
 * wider than [scale] stands for (sideways, a tablet) the glows stretch across it, while every height stays with [scale].
 */
fun Modifier.homeBBackground(
    room: () -> HomeBRoom,
    scale: Float,
    scrolled: () -> Int = { 0 },
): Modifier =
    drawBackdrop(room, (SIDE_Y + SIDE_RY) * scale, scrolled) { look ->
        val gradientEnd = DEEP_AT * scale
        val across = maxOf(scale, size.width / HOME_B_DESIGN_WIDTH)
        drawRect(
            brush =
                Brush.verticalGradient(
                    0f to look.background,
                    WALL_END / DEEP_AT to look.background,
                    FLOOR_AT / DEEP_AT to look.floor,
                    1f to look.deep,
                    startY = 0f,
                    endY = gradientEnd,
                ),
            size = Size(size.width, gradientEnd),
        )
        // The second glow is listed below the first in the mockup, so it is painted first.
        ellipseGlow(look.background, SIDE_X * across, SIDE_Y * scale, SIDE_RX * across, SIDE_RY * scale, SIDE_STOP)
        ellipseGlow(look.wallLight, GLOW_X * across, GLOW_Y * scale, GLOW_RX * across, GLOW_RY * scale, GLOW_STOP)
    }

/**
 * T138: the wall for a whole sideways [window], seen from an element at [at] in it: one screen of the room, lit from the top
 * middle and settling into the floor, and it stands still.
 */
internal fun DrawScope.drawHomeBSidewaysWall(
    look: HomeBRoom,
    window: IntSize,
    at: Offset,
) {
    val width = window.width.toFloat()
    val height = window.height.toFloat()
    drawRect(look.background)
    if (width <= 0f || height <= 0f) return
    clipRect {
        translate(-at.x, -at.y) {
            drawRect(
                brush = Brush.verticalGradient(SIDEWAYS_FLOOR_FROM to look.background, 1f to look.floor, startY = 0f, endY = height),
                size = Size(width, height),
            )
            ellipseGlow(look.wallLight, width / 2f, height * 0.12f, width * 0.55f, height * 0.9f, GLOW_STOP)
        }
    }
}

private const val SIDEWAYS_FLOOR_FROM = 0.45f

/**
 * T112: a background that stands still behind the page, so the page can fade out over it under the clock, and is drawn moved
 * up by what was [scrolled], so it still goes along with the page. It is recorded once, [height] pixels tall, so scrolling only
 * moves the recording. Below that it is the deep colour.
 */
internal fun Modifier.drawBackdrop(
    room: () -> HomeBRoom,
    height: Float,
    scrolled: () -> Int,
    draw: DrawScope.(HomeBRoom) -> Unit,
): Modifier =
    drawWithCache {
        val look = room()
        val picture = obtainGraphicsLayer()
        picture.record(size = IntSize(ceil(size.width).toInt().coerceAtLeast(1), ceil(height).toInt().coerceAtLeast(1))) { draw(look) }
        onDrawBehind {
            drawRect(look.deep)
            clipRect { translate(top = -scrolled().toFloat()) { drawLayer(picture) } }
        }
    }

/** An elliptical glow: [color] at the centre fading to nothing at [stop] of the radii. */
internal fun DrawScope.ellipseGlow(
    color: Color,
    cx: Float,
    cy: Float,
    rx: Float,
    ry: Float,
    stop: Float,
) {
    val radius = rx * stop
    if (radius <= 0f || ry <= 0f) return // MetroLoop: T133 a window with no size yet
    withTransform({ scale(1f, ry / rx, pivot = Offset(cx, cy)) }) {
        drawCircle(
            brush = Brush.radialGradient(listOf(color, color.copy(alpha = 0f)), center = Offset(cx, cy), radius = radius),
            radius = radius,
            center = Offset(cx, cy),
        )
    }
}
