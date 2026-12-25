/*
 * MetroLoop (Metrolist fork), GPL-3.0.
 * T138, T146: the frame of Mural's and Slate's sideways pages: a list that scrolls the whole height beside the rail, a column at the
 * screen's edge that stands still under the two round buttons, and the one wall behind the page and the side rail.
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
 * list scrolls. [shown] is read while drawing: 0 leaves the plain page color, as other pages have it.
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
 * The two columns. [parts] works out once what the list holds; [list] places it by design units from the top of the screen, and
 * [listEnd] is where it ends. [fixed] draws in a box of [SIDEWAYS_FIXED_WIDTH] by [SIDEWAYS_FIXED_HEIGHT] design units, which ends
 * above the mini player, or null when it has nothing; the list keeps its place either way, clear of the mini player. They get
 * their scale from [SidewaysColumns]. [heading] stands left of the round buttons at the list's scale, level with its headings.
 * [firstButton] (the heart, or Saved episodes; it gets its touch size) and the account button stand at the screen's top right.
 */
@Composable
fun <T> SidewaysPage(
    bottomInset: Dp,
    scroll: ScrollState,
    modifier: Modifier = Modifier,
    parts: @Composable (SidewaysColumns) -> T,
    listEnd: (SidewaysColumns, T) -> Float,
    firstButton: @Composable (touch: Dp, scale: Float) -> Unit,
    accountButton: @Composable (Modifier) -> Unit,
    heading: (@Composable (SidewaysColumns) -> Unit)? = null,
    fixed: (@Composable BoxScope.(SidewaysColumns) -> Unit)?,
    list: @Composable BoxScope.(SidewaysColumns, T) -> Unit,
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
        val pageHeight = maxHeight
        val content = parts(columns)
        val end = listEnd(columns, content)
        Box(
            Modifier
                .width(columns.list.dp)
                .fillMaxHeight()
                .fadeUnderClock { scroll.value }
                .verticalScroll(scroll),
        ) {
            // T146: nothing stands over the list, so only the system's own bar needs room under its end.
            Box(
                Modifier
                    .offset(y = columns.top.dp)
                    .fillMaxWidth()
                    .height(maxOf(pageHeight, (columns.top + end * columns.listScale).dp + systemBottom)),
            ) { list(columns, content) }
        }
        Box(Modifier.offset(x = columns.list.dp).width(columns.fixed.dp).fillMaxHeight()) {
            if (fixed != null) {
                val scale = columns.fixedScale
                Box(
                    Modifier
                        .offset(x = columns.fixedLeft.dp, y = (columns.top + columns.fixedTop).dp)
                        .size((SIDEWAYS_FIXED_WIDTH * scale).dp, (SIDEWAYS_FIXED_HEIGHT * scale).dp),
                ) {
                    SidewaysText(scale) { fixed(columns) }
                }
            }
            if (heading != null) {
                Box(Modifier.offset(y = (columns.top + SIDEWAYS_HEADING_TOP * columns.listScale).dp)) { heading(columns) }
            }
            SidewaysButtons(
                columns.listScale,
                firstButton,
                accountButton,
                Modifier.align(Alignment.TopEnd).offset(y = columns.top.dp),
            )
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
