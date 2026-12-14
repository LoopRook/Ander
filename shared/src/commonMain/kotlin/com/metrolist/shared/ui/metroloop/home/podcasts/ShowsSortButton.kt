/*
 * MetroLoop (Metrolist fork), GPL-3.0.
 * T80: the sort control of Your shows in both styles: only an icon, a calendar for New first and a clock for Time left. It
 * has no panel, box or word; its tap area is invisible and at least 48 dp. One tap cycles the order.
 */

package com.metrolist.shared.ui.metroloop.home.podcasts

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.unit.Dp
import com.metrolist.shared.generated.resources.Res
import com.metrolist.shared.generated.resources.metroloop_shows_order_new
import com.metrolist.shared.generated.resources.metroloop_shows_order_time
import com.metrolist.shared.generated.resources.metroloop_shows_sort_desc
import com.metrolist.shared.settings.HomeShowsOrderB
import org.jetbrains.compose.resources.stringResource

/** The name of an order, as the sort button's TalkBack text uses it. */
@Composable
private fun orderName(order: HomeShowsOrderB): String =
    stringResource(if (order == HomeShowsOrderB.NEW_FIRST) Res.string.metroloop_shows_order_new else Res.string.metroloop_shows_order_time)

/**
 * The icon button. [box] is the tap area (already 48 dp or more), [glyph] the drawn icon inside it. TalkBack reads "Sort:
 * New first. Tap for Time left."
 */
@Composable
fun ShowsSortButton(
    order: HomeShowsOrderB,
    color: Color,
    box: Dp,
    glyph: Dp,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val label = showsSortLabel(order)
    val description = stringResource(Res.string.metroloop_shows_sort_desc, orderName(label.now), orderName(label.next))
    val source = remember { MutableInteractionSource() }
    Box(
        modifier
            .size(box)
            .clickable(interactionSource = source, indication = null, role = Role.Button, onClick = onClick)
            .clearAndSetSemantics {
                contentDescription = description
                role = Role.Button
            },
        contentAlignment = Alignment.Center,
    ) {
        Canvas(Modifier.size(glyph)) {
            if (order == HomeShowsOrderB.NEW_FIRST) drawCalendar(color) else drawClock(color)
        }
    }
}

/** A calendar on a 24 unit grid: the page, its top line, two rings and the day marked. */
private fun DrawScope.drawCalendar(color: Color) {
    val k = size.width / 24f
    val stroke = Stroke(width = 2f * k, cap = StrokeCap.Round)
    drawRoundRect(color, Offset(3.5f * k, 5f * k), Size(17f * k, 15.5f * k), CornerRadius(2.5f * k), style = stroke)
    drawLine(color, Offset(3.5f * k, 10f * k), Offset(20.5f * k, 10f * k), strokeWidth = 2f * k, cap = StrokeCap.Round)
    drawLine(color, Offset(8f * k, 3f * k), Offset(8f * k, 7f * k), strokeWidth = 2f * k, cap = StrokeCap.Round)
    drawLine(color, Offset(16f * k, 3f * k), Offset(16f * k, 7f * k), strokeWidth = 2f * k, cap = StrokeCap.Round)
    drawCircle(color, radius = 1.2f * k, center = Offset(8.5f * k, 14.5f * k))
}

/** A clock on a 24 unit grid: the ring and the two hands. */
private fun DrawScope.drawClock(color: Color) {
    val k = size.width / 24f
    val stroke = Stroke(width = 2f * k, cap = StrokeCap.Round)
    drawCircle(color, radius = 8.5f * k, center = Offset(12f * k, 12f * k), style = stroke)
    drawLine(color, Offset(12f * k, 7f * k), Offset(12f * k, 12f * k), strokeWidth = 2f * k, cap = StrokeCap.Round)
    drawLine(color, Offset(12f * k, 12f * k), Offset(15.5f * k, 14f * k), strokeWidth = 2f * k, cap = StrokeCap.Round)
}
