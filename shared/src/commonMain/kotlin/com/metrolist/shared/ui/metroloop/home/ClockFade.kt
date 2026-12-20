/*
 * MetroLoop (Metrolist fork), GPL-3.0.
 * T112: what scrolls up under the clock and the status icons fades out there, so they stay readable on our own pages.
 */

package com.metrolist.shared.ui.metroloop.home

import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/** The fade ends this far below the status bar. */
private val FADE_BELOW = 14.dp

/** The fade comes in over this much scrolling, so a page at its top looks as designed. */
private val FADE_IN_OVER = 24.dp

/** Down to this share of the fade nothing of the page is left; the clock stands above it. */
private const val CLEAR_TO = 0.5f
private const val HALF_AT = 0.76f

/**
 * Fades the scrolling content out under the status bar. Put it on the part that scrolls, inside the page's background, so the
 * background is what stays behind the clock. [scrolled] is how far the page has moved, in pixels; it is read while drawing.
 */
@Composable
fun Modifier.fadeUnderClock(scrolled: () -> Int): Modifier {
    val statusBar = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    val current by rememberUpdatedState(scrolled)
    // Kept, so the page being composed again does not throw its recording away.
    return then(remember(statusBar) { Modifier.fadeUnderClock(statusBar) { current() } })
}

/** How far a list has moved, or simply far once its first item is gone. */
fun LazyListState.scrolledPx(): Int = if (firstVisibleItemIndex > 0) Int.MAX_VALUE else firstVisibleItemScrollOffset

fun LazyGridState.scrolledPx(): Int = if (firstVisibleItemIndex > 0) Int.MAX_VALUE else firstVisibleItemScrollOffset

internal fun Modifier.fadeUnderClock(
    statusBar: Dp,
    scrolled: () -> Int,
): Modifier {
    if (statusBar <= 0.dp) return this
    return drawWithCache {
        val end = (statusBar + FADE_BELOW).toPx()
        val over = FADE_IN_OVER.toPx()
        val page = obtainGraphicsLayer()
        val paint = Paint()

        fun fade(strength: Float): Brush {
            val hidden = Color.Black.copy(alpha = 1f - strength)
            val half = Color.Black.copy(alpha = 1f - strength / 2f)
            return Brush.verticalGradient(0f to hidden, CLEAR_TO to hidden, HALF_AT to half, 1f to Color.Black, startY = 0f, endY = end)
        }
        val full = fade(1f)
        onDrawWithContent {
            val strength = (scrolled() / over).coerceIn(0f, 1f)
            if (strength <= 0f || size.width < 1f || size.height < 1f) {
                drawContent()
                return@onDrawWithContent
            }
            // Recorded once and drawn in two parts, so only the strip at the top needs a buffer of its own.
            page.record { this@onDrawWithContent.drawContent() }
            clipRect(top = end) { drawLayer(page) }
            val canvas = drawContext.canvas
            canvas.saveLayer(Rect(0f, 0f, size.width, end), paint)
            clipRect(bottom = end) { drawLayer(page) }
            drawRect(
                if (strength >= 1f) full else fade(strength),
                size = Size(size.width, end),
                blendMode = BlendMode.DstIn,
            )
            canvas.restore()
        }
    }
}
