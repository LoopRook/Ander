// MetroLoop (Metrolist fork), GPL-3.0.
// Behaviour after Obsidian Music v3.5.1 by Varun (github.com/Varun7009): Timeline colours from the artwork.
package com.metrolist.shared.ui.metroloop.lyrics.timeline

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toArgb
import com.metrolist.shared.ui.metroloop.background.hslToColor
import com.metrolist.shared.ui.metroloop.background.hueDistance
import com.metrolist.shared.ui.metroloop.background.rgbToHsl
import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class TimelinePaletteTest {
    private fun hsl(
        h: Float,
        s: Float,
        l: Float,
    ) = hslToColor(h, s, l)

    private fun hueOf(c: Color) = rgbToHsl(c.toArgb())[0]

    private fun satOf(c: Color) = rgbToHsl(c.toArgb())[1]

    private fun lightOf(c: Color) = rgbToHsl(c.toArgb())[2]

    private fun all(p: TimelinePalette) =
        listOf(p.accentStart, p.accentEnd, p.accentTertiary, p.nodeRing, p.nodeCore, p.haloGlow, p.ambientWashTop, p.ambientWashBottom)

}
