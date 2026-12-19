// MetroLoop (Metrolist fork), GPL-3.0. Own effect, ported from ander-fx
package com.metrolist.shared.ui.metroloop.background

import androidx.compose.ui.graphics.Color
import kotlin.test.Test
import kotlin.test.assertTrue

/**
 * Keeps the brightness-ceiling rule: every colour the background can show through readableBackgroundColor, including
 * blends of the gradient fallback, keeps white text at 4.5:1 or better even with awkward palettes.
 */
class BackgroundLookTest {
    @Test
    fun readableBackgroundColorKeepsWhiteTextAtLeast4Point5To1OnItsOwn() {
        val sampleColors =
            listOf(
                Color.White,
                Color.Black,
                Color.Yellow,
                Color.Magenta,
                Color.Cyan,
                Color.Green,
                Color.Red,
                Color(0xFF7FFF00),
                Color(0xFFFF00FF),
                Color(0xFF00FF7F),
            )
        for (color in sampleColors) {
            val shown = readableBackgroundColor(color)
            assertTrue(whiteTextContrast(shown) >= 4.5, "$color -> $shown: ${whiteTextContrast(shown)}")
        }
        for (a in sampleColors) {
            for (b in sampleColors) {
                val ca = readableBackgroundColor(a)
                val cb = readableBackgroundColor(b)
                for (step in 0..10) {
                    val f = step / 10f
                    val mid =
                        Color(
                            ca.red + (cb.red - ca.red) * f,
                            ca.green + (cb.green - ca.green) * f,
                            ca.blue + (cb.blue - ca.blue) * f,
                        )
                    assertTrue(whiteTextContrast(mid) >= 4.5, "blend $a->$b at $f: ${whiteTextContrast(mid)}")
                }
            }
        }
    }
}
