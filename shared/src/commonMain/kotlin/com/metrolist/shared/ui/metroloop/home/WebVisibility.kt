/*
 * MetroLoop (Metrolist fork), GPL-3.0.
 * T86: when the web part is enough on screen to start prefetching its outer artists.
 */

package com.metrolist.shared.ui.metroloop.home

/** Prefetch starts once at least this share of the web part is in view. */
const val WEB_PREFETCH_VIEWPORT_FRACTION = 0.25f

/**
 * How much of a [height] tall part at [top] is on screen when the page is scrolled by [scroll] and the screen shows
 * [viewport] design units. Zero when it is entirely above or below.
 */
fun webPartVisibleFraction(
    top: Float,
    height: Float,
    scroll: Float,
    viewport: Float,
): Float {
    if (height <= 0f || viewport <= 0f) return 0f
    val seen = minOf(top + height, scroll + viewport) - maxOf(top, scroll)
    return (seen / height).coerceIn(0f, 1f)
}
