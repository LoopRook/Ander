/*
 * MetroLoop (Metrolist fork), GPL-3.0.
 * T134: the classic mini player in a low, wide window (a phone held sideways, a short split-screen window on a tablet). There it is a
 * card at the bottom end instead of a bar across the page, so the left and the middle of the page stay in view.
 */

package com.metrolist.shared.ui.metroloop.layout

import androidx.compose.runtime.ProvidableCompositionLocal
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.layout
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.coerceAtLeast
import androidx.compose.ui.unit.coerceIn
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.offset

/** The card is never narrower than on a small upright phone. */
internal val MiniPlayerDockMinWidth = 360.dp

/** Nor wider than its content needs. */
internal val MiniPlayerDockMaxWidth = 480.dp
private const val DOCK_SHARE = 0.45f

/** The window's own low limit, Android's "compact height". A tablet held either way is taller and keeps the full bar. */
private val DockMaxWindowHeight = 480.dp
private val DockMinWindowWidth = 600.dp

/** The mini player is docked: a touch screen with a window that is wide and low. */
fun miniPlayerDocks(
    touch: Boolean,
    windowWidth: Dp,
    windowHeight: Dp,
): Boolean = touch && windowWidth >= DockMinWindowWidth && windowHeight < DockMaxWindowHeight

/** How wide the docked card is, in a window [windowWidth] wide with [available] left beside the rail and the cutouts. */
fun miniPlayerDockWidth(
    windowWidth: Dp,
    available: Dp,
): Dp = (windowWidth * DOCK_SHARE).coerceIn(MiniPlayerDockMinWidth, MiniPlayerDockMaxWidth).coerceIn(0.dp, available.coerceAtLeast(0.dp))

/**
 * Places the mini player after [start] (the rail), across the rest of the row, or as the card at its end when [docked].
 * [cardPadding] is what the mini player leaves free on each side of its card.
 */
fun Modifier.miniPlayerPlace(
    docked: Boolean,
    windowWidth: Dp,
    cardPadding: Dp,
    start: () -> Dp,
): Modifier =
    layout { measurable, constraints ->
        val startPx = start().roundToPx()
        if (!docked) {
            val child = measurable.measure(constraints.offset(horizontal = -startPx))
            return@layout layout(child.width + startPx, child.height) { child.placeRelative(startPx, 0) }
        }
        val room = (constraints.maxWidth - startPx).coerceAtLeast(0)
        val card = miniPlayerDockWidth(windowWidth, room.toDp() - cardPadding * 2)
        val width = (card + cardPadding * 2).roundToPx().coerceAtMost(room)
        val child = measurable.measure(constraints.copy(minWidth = width, maxWidth = width))
        layout(constraints.maxWidth, child.height) { child.placeRelative(constraints.maxWidth - child.width, 0) }
    }

/** Where the docked card is in the window, for a pane that ends before it and so needs no room for it. */
class MiniPlayerDock(
    /** Left and right edge in the window, in pixels; null until it is placed. */
    val edges: () -> ClosedFloatingPointRange<Float>?,
    /** The bottom room a page needs without the mini player. */
    val clearInset: Dp,
)

/** Set only while the mini player is docked. */
val LocalMiniPlayerDock: ProvidableCompositionLocal<MiniPlayerDock?> = compositionLocalOf { null }

/** The bottom room of a pane from [left] to [right] in the window: [full] under the card, [clear] beside it. */
fun paneBottomInset(
    left: Float,
    right: Float,
    card: ClosedFloatingPointRange<Float>?,
    full: Dp,
    clear: Dp,
): Dp = if (card != null && right > left && (right <= card.start || left >= card.endInclusive)) clear else full
