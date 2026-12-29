/*
 * MetroLoop (Metrolist fork), GPL-3.0.
 * T160: how the History page opens. While the first songs are read, the page's own shapes stand under the title: the newest
 * day's card, the sort line, four rows and the days before. The songs then fade in over them and rise a little. Slate's
 * paper stays under the songs until they are nearly there, or the wall would show through both halves of the fade. The shapes
 * are only drawn, so they add nothing to compose and never take a touch.
 */

package com.metrolist.shared.ui.metroloop.page

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.metrolist.shared.generated.resources.Res
import com.metrolist.shared.generated.resources.loading
import com.metrolist.shared.ui.metroloop.MetroLoopMotionTokens
import com.metrolist.shared.ui.metroloop.library.drawSheet
import com.metrolist.shared.ui.navigation.rememberNavigationMotion
import org.jetbrains.compose.resources.stringResource

/** The key of the title's item, which stands from the start. Everything below it waits and arrives. */
internal const val HISTORY_HEAD = "head"

private const val ROWS = 4
private const val BAR_ALPHA = 0.08f
private const val BAND_ALPHA = 0.04f

/** The part of the way at which Slate's paper starts to make way for the real panels. */
private const val PAPER_UNTIL = 0.75f

/** The button for the rest of the day, under its rows. */
private val More = 64.dp
private val Rise = 12.dp

/** 0 while the page [waits], then up to 1 as its songs arrive; at once where the phone's animations are off. */
@Composable
internal fun rememberHistoryArrival(waits: Boolean): () -> Float {
    val motion = rememberNavigationMotion().enabled
    val arrived = remember { Animatable(if (waits) 0f else 1f) }
    LaunchedEffect(waits) {
        if (waits || arrived.value == 1f) return@LaunchedEffect
        if (motion) {
            arrived.animateTo(1f, tween(MetroLoopMotionTokens.SCREEN_ENTER_MS, easing = MetroLoopMotionTokens.StandardEasing))
        } else {
            arrived.snapTo(1f)
        }
    }
    return remember(arrived) { { arrived.value } }
}

/** What a screen reader finds in place of the songs. */
@Composable
internal fun HistoryWaits() {
    val label = stringResource(Res.string.loading)
    Box(Modifier.fillMaxWidth().height(172.dp).semantics { contentDescription = label })
}

/** Draws the list below its title [arrived] far, under the waiting shapes that make way for it. */
internal fun Modifier.historyOpening(
    kit: PageKit,
    list: LazyListState,
    arrived: () -> Float,
): Modifier =
    drawWithContent {
        val part = arrived()
        if (part >= 1f) {
            drawContent()
            return@drawWithContent
        }
        val layout = list.layoutInfo
        val head = layout.visibleItemsInfo.firstOrNull { it.key == HISTORY_HEAD }
        val top = head?.let { (it.offset + it.size - layout.viewportStartOffset).toFloat() } ?: 0f
        clipRect(bottom = top) { this@drawWithContent.drawContent() }
        clipRect(top = top) {
            if (kit.slate) faded(((1f - part) / (1f - PAPER_UNTIL)).coerceAtMost(1f)) { mirrored { slatePaper(kit, top) } }
            faded(part) { translate(top = Rise.toPx() * (1f - part)) { this@drawWithContent.drawContent() } }
            faded(1f - part) { mirrored { if (kit.slate) slateShapes(kit, top) else muralShapes(kit, top) } }
        }
    }

private inline fun DrawScope.mirrored(draw: DrawScope.() -> Unit) =
    scale(if (layoutDirection == LayoutDirection.Rtl) -1f else 1f, 1f) { draw() }

private inline fun DrawScope.faded(
    alpha: Float,
    draw: () -> Unit,
) {
    if (alpha <= 0f) return
    val canvas = drawContext.canvas
    canvas.saveLayer(Rect(Offset.Zero, size), Paint().apply { this.alpha = alpha })
    draw()
    canvas.restore()
}

private fun DrawScope.box(
    color: Color,
    x: Dp,
    y: Float,
    width: Float,
    height: Dp,
    corner: Dp,
) = drawRoundRect(color, Offset(x.toPx(), y), Size(width, height.toPx()), CornerRadius(corner.toPx()))

/** The rows' covers, names and lines, from [y]. */
private fun DrawScope.rowShapes(
    kit: PageKit,
    color: Color,
    y: Float,
    start: Dp,
    rowHeight: Dp,
) {
    val corner = if (kit.slate) 0.dp else 15.dp
    val line = if (kit.slate) 2.dp else 6.dp
    val words = start + 66.dp
    val room = size.width - (words + 60.dp).toPx()
    repeat(ROWS) { row ->
        val top = y + rowHeight.toPx() * row
        box(color, start, top + (rowHeight / 2 - 26.dp).toPx(), 52.dp.toPx(), 52.dp, corner)
        box(color, words, top + (rowHeight / 2 - 16.dp).toPx(), room * NAMES[row], 13.dp, line)
        box(color, words, top + (rowHeight / 2 + 6.dp).toPx(), room * LINES[row], 10.dp, line)
    }
    box(color, start, y + (rowHeight * ROWS + 8.dp).toPx(), 96.dp.toPx(), 48.dp, if (kit.slate) 2.dp else 24.dp)
}

private val NAMES = listOf(0.72f, 0.54f, 0.84f, 0.62f)
private val LINES = listOf(0.46f, 0.6f, 0.4f, 0.52f)

private fun DrawScope.muralShapes(
    kit: PageKit,
    top: Float,
) {
    val bar = kit.look.ink.copy(alpha = BAR_ALPHA)
    box(bar, 12.dp, top, size.width - 24.dp.toPx(), 172.dp, 32.dp)
    val sort = top + 172.dp.toPx()
    box(bar, kit.headSide, sort + 17.dp.toPx(), 104.dp.toPx(), 14.dp, 6.dp)
    val rows = sort + 48.dp.toPx()
    rowShapes(kit, bar, rows, kit.side, 64.dp)
    val bands = rows + (64.dp * ROWS + More + 24.dp).toPx()
    drawRect(kit.look.ink.copy(alpha = BAND_ALPHA), Offset(0f, bands), Size(size.width, size.height))
}

/** Where Slate's sort line, rows and group of days start, from the top of the lead panel. The play square hangs 14 below it. */
private val SlateSort = 182.dp
private val SlateRows = SlateSort + 56.dp
private val SlateDays = SlateRows + 66.dp * ROWS + More + 24.dp

private fun DrawScope.slatePaper(
    kit: PageKit,
    top: Float,
) {
    drawSheet(kit.look, top, top + 168.dp.toPx())
    val edge = PAGE_SHEET_EDGE.toPx()
    drawSheet(kit.look, top + SlateRows.toPx() - edge, top + (SlateDays - 24.dp).toPx() + edge)
    val unit = size.width / DAY_GROUP_WIDTH
    daySpots(DAY_GROUP_SIZE).sortedBy { it.z }.forEach { spot ->
        drawRect(
            if (spot.dark) kit.look.panelDark else kit.look.panel,
            Offset(unit * spot.x, top + SlateDays.toPx() + unit * spot.y),
            Size(unit * spot.width, unit * spot.height),
        )
    }
}

private fun DrawScope.slateShapes(
    kit: PageKit,
    top: Float,
) {
    val bar = kit.sheet.ink.copy(alpha = BAR_ALPHA)
    val picture = 168.dp.toPx()
    drawRect(bar, Offset(size.width - 12.dp.toPx() - picture, top), Size(picture, picture))
    box(bar, 28.dp, top + 24.dp.toPx(), 120.dp.toPx(), 30.dp, 2.dp)
    box(bar, 28.dp, top + 72.dp.toPx(), 92.dp.toPx(), 12.dp, 2.dp)
    box(kit.look.ink.copy(alpha = BAR_ALPHA), kit.headSide, top + (SlateSort + 17.dp).toPx(), 104.dp.toPx(), 14.dp, 2.dp)
    rowShapes(kit, bar, top + SlateRows.toPx(), kit.side, 66.dp)
}
