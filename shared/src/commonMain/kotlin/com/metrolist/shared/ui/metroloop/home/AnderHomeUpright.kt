/*
 * MetroLoop (Metrolist fork), GPL-3.0.
 * T123: the one rule for "Mural's or Slate's Home page and bar are drawn here right now", shared by the app (T90) and Settings.
 * T133: and the wider one for "the app wears their colors and fonts here".
 */

package com.metrolist.shared.ui.metroloop.home

import androidx.compose.runtime.Composable
import androidx.compose.runtime.ProvidableCompositionLocal
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalWindowInfo
import com.metrolist.shared.ui.metroloop.layout.METROLOOP_PHONE_MAX_SMALLEST_WIDTH_DP

/** MetroLoop: T131 the one "sideways" rule, for the app and Settings alike: the window (not the device) is wider than tall. */
fun isSidewaysWindow(
    widthPx: Int,
    heightPx: Int,
): Boolean = widthPx > heightPx

/** MetroLoop: T133 [isSidewaysWindow] for the window on screen; the caller is drawn again only when the answer changes. */
@Composable
fun rememberSidewaysWindow(): Boolean {
    val window = LocalWindowInfo.current
    val sideways = remember(window) { derivedStateOf { window.containerSize.let { isSidewaysWindow(it.width, it.height) } } }
    return sideways.value
}

/**
 * MetroLoop: T133 where the app wears Mural's or Slate's colors and fonts, and draws Library and Settings in their pieces: any
 * touch screen, so a phone held either way and a tablet. Desk mode, a mouse, a TV and a car keep Metrolist's look. It says
 * nothing about the page layouts and the bar: see [anderHomeUpright], which is never true where this is false.
 */
fun anderLookShown(
    touch: Boolean,
    desktopUi: Boolean,
    desktopLayout: Boolean,
): Boolean = touch && !desktopUi && !desktopLayout

/**
 * MetroLoop: T123 a phone held upright with touch and a bottom bar: the only place the app draws Mural's or Slate's Home and
 * Explore pages and their bar. A tablet (smallest width 600 dp and up, also in split screen) or a phone held sideways gets the
 * classic pages, rail and mini player in the style's colors (T133, [anderLookShown]).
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
        anderLookShown(touch, desktopUi, desktopLayout) &&
        !landscape &&
        smallestScreenWidthDp < METROLOOP_PHONE_MAX_SMALLEST_WIDTH_DP

/**
 * MetroLoop: T123 [anderHomeUpright] as the app worked it out for this window, so Settings hides only rows that do nothing on
 * screen. False where nobody provides it (Desktop, previews): then nothing is hidden.
 */
val LocalAnderHomeUpright: ProvidableCompositionLocal<Boolean> = compositionLocalOf { false }
