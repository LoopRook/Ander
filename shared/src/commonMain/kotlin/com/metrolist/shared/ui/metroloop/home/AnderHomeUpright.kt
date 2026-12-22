/*
 * MetroLoop (Metrolist fork), GPL-3.0.
 * T123: the one rule for "Mural or Slate may be drawn here right now", shared by the app (T90) and Settings.
 */

package com.metrolist.shared.ui.metroloop.home

import androidx.compose.runtime.ProvidableCompositionLocal
import androidx.compose.runtime.compositionLocalOf
import com.metrolist.shared.ui.metroloop.layout.METROLOOP_PHONE_MAX_SMALLEST_WIDTH_DP

/** MetroLoop: T131 the one "sideways" rule, for the app and Settings alike: the window (not the device) is wider than tall. */
fun isSidewaysWindow(
    widthPx: Int,
    heightPx: Int,
): Boolean = widthPx > heightPx

/**
 * MetroLoop: T123 a phone held upright with touch and a bottom bar: the only place the app draws Mural or Slate (and the Ander
 * player and bar with them). A tablet (smallest width 600 dp and up, also in split screen), desk mode, a mouse, a TV, a car or a
 * phone held sideways get the classic screens.
 */
fun anderHomeUpright(
    navigationBar: Boolean,
    touch: Boolean,
    desktopUi: Boolean,
    desktopLayout: Boolean,
    landscape: Boolean,
    smallestScreenWidthDp: Int,
): Boolean =
    navigationBar &&
        touch &&
        !desktopUi &&
        !desktopLayout &&
        !landscape &&
        smallestScreenWidthDp < METROLOOP_PHONE_MAX_SMALLEST_WIDTH_DP

/**
 * MetroLoop: T123 [anderHomeUpright] as the app worked it out for this window, so Settings hides only rows that do nothing on
 * screen. False where nobody provides it (Desktop, previews): then nothing is hidden.
 */
val LocalAnderHomeUpright: ProvidableCompositionLocal<Boolean> = compositionLocalOf { false }
