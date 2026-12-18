/*
 * MetroLoop (Metrolist fork), GPL-3.0.
 * T60: the colour of the cover that leads Your Mix in style A. The page's tint follows it (over 0.45 s, by HomeAPage), but
 * the look is resolved in the app from one cover colour, which is the playing song's. Your Mix writes the leader's colour
 * here while it is on screen and clears it when it leaves; the app uses it, ahead of the playing colour, while style A is on.
 */

package com.metrolist.shared.ui.metroloop.home.a

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color

object HomeAMixLeaderColor {
    var color: Color? by mutableStateOf(null)

    /** T103. Grows each time [color] is published for a cover the owner tapped to the front in Your Mix. */
    var tap: Long by mutableStateOf(0L)
}
