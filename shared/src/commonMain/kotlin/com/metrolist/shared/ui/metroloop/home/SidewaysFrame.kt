/*
 * MetroLoop (Metrolist fork), GPL-3.0.
 * T138: the frame of Mural's and Slate's sideways pages: a left column that stands still, a right one that scrolls with the two
 * round buttons at its top, and the one wall behind the page and the side rail.
 */

package com.metrolist.shared.ui.metroloop.home

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.metrolist.shared.constants.modernMiniPlayerHeight
import com.metrolist.shared.settings.HomeStyle
import com.metrolist.shared.ui.metroloop.home.a.drawHomeASidewaysWall
import com.metrolist.shared.ui.metroloop.home.b.drawHomeBSidewaysWall
import com.metrolist.shared.ui.metroloop.home.b.rememberHomeBRoom

/**
 * The wall of the whole window, seen through this element. The app draws it once, behind the side rail, the page and the room
 * beside a cutout; the pages have none of their own, so there is no seam and nothing is drawn twice. It stands still while the
 * right column scrolls. [shown] is read while drawing: 0 leaves the plain page color, as other pages have it.
 */
@Composable
fun Modifier.sidewaysWall(
    look: HomeLook,
    animationsOn: Boolean,
    shown: () -> Float = { 1f },
): Modifier {
    val window = LocalWindowInfo.current.containerSize
    var at by remember { mutableStateOf(Offset.Zero) }
    val placed = onPlaced { at = it.positionInWindow() }
    return if (look.style == HomeStyle.HOME_B) {
        val room = rememberHomeBRoom(look, animationsOn)
        placed.drawBehind {
            drawHomeBSidewaysWall(room(), window, at)
            drawPlain(look, shown())
        }
    } else {
        val top = animateColorAsState(look.backgroundTop, rememberTintSpec(HomeCoverTint.mural, animationsOn), label = "homeATint")
        placed.drawBehind {
            drawHomeASidewaysWall(look, top.value, window, at)
            drawPlain(look, shown())
        }
    }
}

private fun DrawScope.drawPlain(
    look: HomeLook,
    wall: Float,
) {
    if (wall < 1f) drawRect(look.background, alpha = 1f - wall.coerceAtLeast(0f))
}

/**
 * The two columns. [left] draws in a box of [SIDEWAYS_LEFT_WIDTH] by [SIDEWAYS_LEFT_HEIGHT] design units, or null when it has
 * nothing: then the right column stands in the middle, no bigger than usual. [parts] works out once what the right column holds;
 * [right] places it by design units from the top of the screen, and [rightEnd] is where it ends. They get their scale from [SidewaysColumns]. [firstButton] (the heart, or
 * Saved episodes; it gets its touch size) and the account button stand at the screen's right edge and scroll with that column.
 */
@Composable
fun <T> SidewaysPage(
    bottomInset: Dp,
    scroll: ScrollState,
    modifier: Modifier = Modifier,
    parts: @Composable (SidewaysColumns) -> T,
    rightEnd: (SidewaysColumns, T) -> Float,
    firstButton: @Composable (touch: Dp, scale: Float) -> Unit,
    accountButton: @Composable (Modifier) -> Unit,
    left: (@Composable BoxScope.(SidewaysColumns) -> Unit)?,
    right: @Composable BoxScope.(SidewaysColumns, T) -> Unit,
) {
    BoxWithConstraints(modifier.fillMaxSize()) {
        val statusBar = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
        val systemBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
        // Room for the mini player is kept while nothing plays too, so Your Mix never changes size.
        val bottom = maxOf(bottomInset, systemBottom + SIDEWAYS_BAR_BOTTOM.dp + modernMiniPlayerHeight(LocalDensity.current))
        val columns =
            remember(maxWidth, maxHeight, statusBar, bottom) {
                sidewaysColumns(maxWidth.value, maxHeight.value, statusBar.value, bottom.value)
            }
        if (left != null) {
            val scale = columns.leftScale
            Box(
                Modifier
                    .offset(x = ((columns.left - SIDEWAYS_LEFT_WIDTH * scale) / 2f).coerceAtLeast(0f).dp, y = columns.top.dp)
                    .size((SIDEWAYS_LEFT_WIDTH * scale).dp, (SIDEWAYS_LEFT_HEIGHT * scale).dp),
            ) {
                SidewaysText(scale) { left(columns) }
            }
        }
        val pageHeight = maxHeight
        val content = parts(columns)
        val end = rightEnd(columns, content)
        // With nothing on the left the right column stands in the middle, but the buttons keep their corner.
        val start = if (left != null) columns.left else 0f
        val inset = if (left != null) 0f else columns.left / 2f
        Box(
            Modifier
                .offset(x = start.dp)
                .width((columns.left + columns.right - start).dp)
                .fillMaxHeight()
                .fadeUnderClock { scroll.value }
                .verticalScroll(scroll),
        ) {
            Box(
                Modifier
                    .fillMaxWidth()
                    .height(maxOf(pageHeight, (columns.top + end * columns.rightScale).dp + bottom)),
            ) {
                Box(Modifier.offset(inset.dp, columns.top.dp).width(columns.right.dp).fillMaxHeight()) { right(columns, content) }
                SidewaysButtons(
                    columns.rightScale,
                    firstButton,
                    accountButton,
                    Modifier.align(Alignment.TopEnd).offset(y = columns.top.dp),
                )
            }
        }
    }
}

@Composable
private fun SidewaysButtons(
    scale: Float,
    first: @Composable (touch: Dp, scale: Float) -> Unit,
    accountButton: @Composable (Modifier) -> Unit,
    modifier: Modifier,
) {
    val target = sidewaysButtonDp(scale).dp
    Row(
        modifier.padding(top = sidewaysButtonsTopDp(scale).dp, end = (SIDEWAYS_BUTTONS_RIGHT * scale).dp),
        horizontalArrangement = Arrangement.spacedBy((SIDEWAYS_BUTTON_GAP * scale).dp),
    ) {
        Box(Modifier.size(target), contentAlignment = Alignment.Center) { first(target, scale) }
        Box(Modifier.size(target), contentAlignment = Alignment.Center) { accountButton(Modifier.size(target)) }
    }
}

/** Draws [content] with plain sp sizes that fit a column at [scale] (see [sidewaysFontScale]). */
@Composable
fun SidewaysText(
    scale: Float,
    content: @Composable () -> Unit,
) {
    val density = LocalDensity.current
    val fitted = remember(density, scale) { Density(density.density, sidewaysFontScale(density.fontScale, scale)) }
    CompositionLocalProvider(LocalDensity provides fitted, content = content)
}
