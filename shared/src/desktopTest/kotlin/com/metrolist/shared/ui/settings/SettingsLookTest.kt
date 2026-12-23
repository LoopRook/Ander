/*
 * MetroLoop (Metrolist fork), GPL-3.0.
 * T124: which look Settings is drawn in, and the sizes of each. The classic look must keep every size it had.
 */

package com.metrolist.shared.ui.settings

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import com.metrolist.shared.settings.HomeStyle
import com.metrolist.shared.settings.HomeThemeChoice
import com.metrolist.shared.ui.metroloop.home.HomeLook
import com.metrolist.shared.ui.metroloop.home.HomeLookInput
import com.metrolist.shared.ui.metroloop.home.readableInk
import com.metrolist.shared.ui.metroloop.home.resolveHomeLook
import com.metrolist.shared.ui.theme.contrastRatio
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertSame
import kotlin.test.assertTrue

class SettingsLookTest {
    private val mural = resolveHomeLook(HomeLookInput(style = HomeStyle.HOME_A))
    private val slate = resolveHomeLook(HomeLookInput(style = HomeStyle.HOME_B))

    @Test
    fun muralAndSlateAreDrawnWhereverTheAppWearsThem() {
        assertSame(mural, settingsLookFor(mural))
        assertSame(slate, settingsLookFor(slate))
        assertEquals(SettingsLookStyle.MURAL, settingsLookStyle(mural))
        assertEquals(SettingsLookStyle.SLATE, settingsLookStyle(slate))
    }

    @Test
    fun noLookKeepsTheClassicLook() {
        // The classic style, desk mode, a TV or desktop (rememberHomeLook gives null there).
        assertNull(settingsLookFor(null))
        assertEquals(SettingsLookStyle.CLASSIC, settingsLookStyle(null))
    }

    /** T133: the open page's row in the left pane has to be told apart from the rows around it in every theme. */
    @Test
    fun theOpenPageStandsOutInTheLeftPane() {
        eachLook { look, name ->
            val around = if (look.style == HomeStyle.HOME_B) look.panel else look.background
            assertTrue(contrastRatio(settingsChosenFill(look), around) >= 3.0, name)
        }
    }

    /** T133: pressing the open page's row changes its fill, and its title still reads on it. */
    @Test
    fun theOpenPageShowsAPress() {
        eachLook { look, name ->
            val rest = settingsChosenFill(look)
            val pressed = settingsChosenFill(look, pressed = true)
            assertTrue(contrastRatio(rest, pressed) >= 1.1, "press seen, $name")
            assertTrue(contrastRatio(readableInk(rest, Color.Black, Color.White), pressed) >= 4.5, "title, $name")
        }
    }

    private fun eachLook(check: (HomeLook, String) -> Unit) {
        for (style in listOf(HomeStyle.HOME_A, HomeStyle.HOME_B)) {
            for (theme in HomeThemeChoice.entries) {
                for (dark in listOf(false, true)) {
                    for (cover in listOf(null, Color(0xFFF5F0E6), Color(0xFF14100C), Color(0xFFCC3333))) {
                        for (own in listOf(null, Color.White, Color.Black, Color(0xFF1C6B45))) {
                            val base = HomeLookInput(style = style, themeA = theme, themeB = theme, systemDark = dark, cover = cover)
                            val input = if (own == null) base else base.copy(backgroundA = own, wallB = own)
                            check(resolveHomeLook(input), "$style $theme dark=$dark cover=$cover own=$own")
                        }
                    }
                }
            }
        }
    }

    @Test
    fun classicSizesAreTheOnesSettingsHadBefore() {
        val classic = settingsLookMetrics(SettingsLookStyle.CLASSIC)
        assertEquals(16.dp, classic.groupSide)
        assertEquals(16.dp, classic.rowSide)
        assertEquals(16.dp, classic.rowVertical)
        assertEquals(72.dp, classic.rowMinHeight)
        assertEquals(4.dp, classic.rowGap)
        assertEquals(24.dp, classic.groupGap)
        assertEquals(56.dp, classic.searchHeight)
        assertNull(classic.searchCorner)
        assertEquals(TextUnit.Unspecified, classic.titleSize)
        assertEquals(TextUnit.Unspecified, classic.rowTitleSize)
    }

    @Test
    fun muralPutsRowsOnThePage() {
        val m = settingsLookMetrics(SettingsLookStyle.MURAL)
        // Text 20 from the screen's edge: 8 to the pressed pill and 12 inside it, as Mural's text margin.
        assertEquals(20.dp, m.groupSide + m.rowSide)
        assertEquals(66.dp, m.rowMinHeight)
        assertEquals(0.dp, m.rowGap)
        assertEquals(0.dp, m.separator)
        assertEquals(32.dp, m.corner)
        assertEquals(44.dp, m.iconCircle)
        assertEquals(22.sp, m.headingSize)
        assertEquals(FontWeight.ExtraBold, m.headingWeight)
        assertEquals(60.sp, m.titleSize)
        assertEquals(FontWeight.Black, m.titleWeight)
        assertEquals((-0.06).em, m.titleLetterSpacing)
        assertNull(m.switchCorner)
        assertNull(m.searchCorner)
    }

    @Test
    fun slatePutsEachGroupOnOneSheet() {
        val s = settingsLookMetrics(SettingsLookStyle.SLATE)
        assertEquals(12.dp, s.groupSide)
        assertEquals(16.dp, s.rowSide)
        assertEquals(72.dp, s.rowMinHeight)
        assertEquals(0.dp, s.rowGap)
        assertEquals(1.dp, s.separator)
        assertEquals(2.dp, s.corner)
        assertEquals(0.dp, s.iconCircle)
        assertEquals(24.sp, s.headingSize)
        assertEquals(54.sp, s.titleSize)
        assertEquals(FontWeight.Bold, s.titleWeight)
        assertEquals(2.dp, s.switchCorner)
        assertEquals(2.dp, s.searchCorner)
        assertEquals(2.dp, s.popupCorner)
    }

    @Test
    fun switchThumbRestsInsideTheTrack() {
        assertEquals(4.dp, settingsSwitchThumbOffset(checked = false, trackWidth = 52.dp, thumbWidth = 24.dp, inset = 4.dp))
        assertEquals(24.dp, settingsSwitchThumbOffset(checked = true, trackWidth = 52.dp, thumbWidth = 24.dp, inset = 4.dp))
    }

    @Test
    fun sliderFractionStaysOnTheTrack() {
        assertEquals(0f, settingsSliderFraction(5f, 5f..30f))
        assertEquals(0.2f, settingsSliderFraction(10f, 5f..30f))
        assertEquals(1f, settingsSliderFraction(40f, 5f..30f))
        assertEquals(0f, settingsSliderFraction(1f, 1f..1f))
    }
}
