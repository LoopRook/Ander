/*
 * MetroLoop (Metrolist fork), GPL-3.0.
 * T62: style A's web numbers that are not geometry (research/style-a-measurements.md section 7), pure. The places and the
 * chips are the Petals drawing's own (see PetalsLayout.kt); this file keeps the nudge's waits and the rule that starts it
 * when the part comes into view.
 * T71: the Petals geometry moved to PetalsLayout.kt when the web was restyled.
 */

package com.metrolist.shared.ui.metroloop.home.a

/** The part's side padding for the heading and the help line. */
const val WEB_A_SIDE = 24f

/** Heard artists (every cover but the middle that has been visited) are drawn this desaturated and this faint. */
const val WEB_A_HEARD_SATURATION = 0.35f
const val WEB_A_HEARD_ALPHA = 0.75f

/** First nudge 200 ms after the web comes into view (the doc's 0.2 s), the second 4 s after the first. */
const val WEB_A_NUDGE_FIRST_MS = 200L
const val WEB_A_NUDGE_SECOND_MS = 4000L

/** One pulse: the mockup's 0.5 s, scale 1.09 at 45 per cent, each cover 90 ms after the one before. */
const val WEB_A_NUDGE_PULSE_MS = 500L
const val WEB_A_NUDGE_RISE_MS = 225L
const val WEB_A_NUDGE_FALL_MS = 275L
const val WEB_A_NUDGE_STEP_MS = 90L
const val WEB_A_NUDGE_SCALE = 1.09f

/** The web nudges once this much of the part is on screen (the mockup's 35 per cent). */
const val WEB_A_NUDGE_VIEWPORT_FRACTION = 0.35f

/**
 * How long to wait before the next pulse, or null when none may run: 200 ms for the first, 4000 ms for the second, and
 * nothing once both have run or the web has been used.
 */
fun webANudgeDelayMs(
    pulsesShown: Int,
    used: Boolean,
): Long? =
    when {
        used -> null
        pulsesShown <= 0 -> WEB_A_NUDGE_FIRST_MS
        pulsesShown == 1 -> WEB_A_NUDGE_SECOND_MS
        else -> null
    }

/**
 * When the cover at [index] among the outer covers starts its pulse: 0, 90, 180, 270, then 360 ms, as the mockup's
 * `index * .09 s`.
 */
fun webANudgeStaggerMs(index: Int): Long = index.coerceAtLeast(0) * WEB_A_NUDGE_STEP_MS

/**
 * How much of a [height] tall part at [top] is on screen when the page is scrolled by [scroll] and the screen shows
 * [viewport] design units. Zero when it is entirely above or below.
 */
fun webAVisibleFraction(
    top: Float,
    height: Float,
    scroll: Float,
    viewport: Float,
): Float {
    if (height <= 0f || viewport <= 0f) return 0f
    val seen = minOf(top + height, scroll + viewport) - maxOf(top, scroll)
    return (seen / height).coerceIn(0f, 1f)
}
