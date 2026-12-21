/*
 * MetroLoop (Metrolist fork), GPL-3.0.
 * T124: in every Mural and Slate theme, Settings text reads on the wall and on the panels (rows, sheets, dialogs, cards),
 * Slate's controls are never red, and Mural's switch and chosen pill stay readable.
 */

package com.metrolist.shared.ui.settings

import androidx.compose.material3.lightColorScheme
import androidx.compose.ui.graphics.Color
import com.metrolist.shared.settings.HomeLettering
import com.metrolist.shared.settings.HomeStyle
import com.metrolist.shared.settings.HomeThemeChoice
import com.metrolist.shared.ui.metroloop.home.HomeLook
import com.metrolist.shared.ui.metroloop.home.HomeLookInput
import com.metrolist.shared.ui.metroloop.home.StyleBRed
import com.metrolist.shared.ui.metroloop.home.resolveHomeLook
import com.metrolist.shared.ui.metroloop.home.toColorScheme
import com.metrolist.shared.ui.metroloop.library.onSheet
import com.metrolist.shared.ui.theme.contrastRatio
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals
import kotlin.test.assertTrue

class SettingsLookContrastTest {
    private val base = lightColorScheme()

    private val covers =
        listOf(
            Color(0xFFE4354A),
            Color(0xFFFFD400),
            Color(0xFFFFFFFF),
            Color(0xFF000000),
            Color(0xFF1E40AF),
            Color(0xFF808080),
            Color(0xFF2E7D32),
        )

    /** Light, Dark, System both ways, From cover with and without a cover, and Custom with light, dark and mid colours. */
    private fun looks(style: HomeStyle): List<Pair<String, HomeLook>> {
        val inputs = mutableListOf<Pair<String, HomeLookInput>>()

        fun add(
            name: String,
            input: HomeLookInput,
        ) {
            inputs += name to input
        }
        for (theme in listOf(HomeThemeChoice.LIGHT, HomeThemeChoice.DARK)) {
            add("$theme", HomeLookInput(style, themeA = theme, themeB = theme))
        }
        for (dark in listOf(false, true)) {
            add("system dark=$dark", HomeLookInput(style, HomeThemeChoice.SYSTEM, HomeThemeChoice.SYSTEM, systemDark = dark))
        }
        add("from cover, none", HomeLookInput(style, HomeThemeChoice.FROM_COVER, HomeThemeChoice.FROM_COVER))
        for (cover in covers) {
            add("from cover $cover", HomeLookInput(style, HomeThemeChoice.FROM_COVER, HomeThemeChoice.FROM_COVER, cover = cover))
        }
        for (colour in covers + Color(0xFFF6EFE2) + Color(0xFFB9C8DA)) {
            for (lettering in HomeLettering.entries) {
                add(
                    "custom $colour $lettering",
                    HomeLookInput(
                        style,
                        themeA = HomeThemeChoice.CUSTOM,
                        themeB = HomeThemeChoice.CUSTOM,
                        backgroundA = colour,
                        letteringA = lettering,
                        letteringColorA = Color(0xFFE4354A),
                        wallB = colour,
                        accentB = StyleBRed,
                        cover = covers.first(),
                    ),
                )
            }
        }
        return inputs.map { (name, input) -> name to resolveHomeLook(input) }
    }

    /** The colours text on a panel is drawn in: Slate's sheet colours (SettingsSheetTheme), Mural's own. */
    private fun panelScheme(look: HomeLook) =
        if (look.style == HomeStyle.HOME_B) look.onSheet().toColorScheme(base) else look.toColorScheme(base)

    private fun assertReads(
        what: String,
        text: Color,
        on: Color,
        least: Double = TEXT,
    ) {
        val ratio = contrastRatio(text, on)
        assertTrue(ratio >= least, "$what: $text on $on is $ratio:1, needs $least:1")
    }

    @Test
    fun textReadsOnTheWallAndOnThePanelsInEveryTheme() {
        for (style in listOf(HomeStyle.HOME_A, HomeStyle.HOME_B)) {
            for ((name, look) in looks(style)) {
                val wall = look.toColorScheme(base)
                assertReads("$style $name wall text", wall.onSurface, wall.surface)
                val panel = panelScheme(look)
                assertReads("$style $name panel text", panel.onSurface, look.panel)
                assertReads("$style $name panel soft text", panel.onSurfaceVariant, look.panel, SOFT_TEXT)
            }
        }
    }

    @Test
    fun slatePrimaryIsNeverRed() {
        for ((name, look) in looks(HomeStyle.HOME_B)) {
            for ((where, scheme) in listOf("wall" to look.toColorScheme(base), "sheet" to panelScheme(look))) {
                assertNotEquals(StyleBRed, scheme.primary, "Slate $name $where primary")
                assertTrue(scheme.primary.isGrey(), "Slate $name $where primary ${scheme.primary} is not a grey")
                assertTrue(scheme.inverseSurface.isGrey(), "Slate $name $where switch track ${scheme.inverseSurface} is not a grey")
            }
        }
    }

    @Test
    fun muralSwitchAndChosenPillAreBlackInLightAndReadableEverywhere() {
        val light = resolveHomeLook(HomeLookInput(HomeStyle.HOME_A, themeA = HomeThemeChoice.LIGHT))
        assertEquals(light.ink, light.toColorScheme(base).primary)
        assertTrue(light.ink.isGrey() && contrastRatio(light.ink, Color.Black) < 1.2, "Light Mural's switch is black")
        for ((name, look) in looks(HomeStyle.HOME_A)) {
            val scheme = look.toColorScheme(base)
            // The chosen pill's words and the on switch's thumb sit on primary; the track sits on the page or a panel.
            assertReads("Mural $name text on the chosen pill", scheme.onPrimary, scheme.primary)
            assertReads("Mural $name switch on the page", scheme.primary, look.background, CONTROL)
            assertReads("Mural $name switch on a panel", scheme.primary, look.panel, CONTROL)
        }
    }

    private fun Color.isGrey(): Boolean = maxOf(red, green, blue) - minOf(red, green, blue) < 0.08f

    private companion object {
        const val TEXT = 4.5
        const val SOFT_TEXT = 3.0
        const val CONTROL = 3.0
    }
}
