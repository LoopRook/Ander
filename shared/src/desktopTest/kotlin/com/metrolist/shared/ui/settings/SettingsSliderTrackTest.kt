/*
 * MetroLoop (Metrolist fork), GPL-3.0.
 * T141: the filled part of a slider's line touches the knob in both reading directions.
 */

package com.metrolist.shared.ui.settings

import kotlin.test.Test
import kotlin.test.assertEquals

class SettingsSliderTrackTest {
    @Test
    fun filledPartStartsAtTheLeft() {
        assertEquals(0f, sliderActiveStart(width = 200f, fraction = 0.25f, rtl = false))
    }

    @Test
    fun filledPartEndsAtTheRightInARightToLeftLanguage() {
        assertEquals(150f, sliderActiveStart(width = 200f, fraction = 0.25f, rtl = true))
        assertEquals(0f, sliderActiveStart(width = 200f, fraction = 1f, rtl = true))
        assertEquals(200f, sliderActiveStart(width = 200f, fraction = 0f, rtl = true))
    }
}
