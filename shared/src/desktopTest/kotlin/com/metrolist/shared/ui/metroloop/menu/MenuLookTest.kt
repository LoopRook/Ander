/*
 * MetroLoop (Metrolist fork), GPL-3.0.
 * T141: which menus wear Mural's and Slate's look, and that their words read in every theme.
 */

package com.metrolist.shared.ui.metroloop.menu

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PixelMap
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toComposeImageBitmap
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.unit.Density
import androidx.compose.ui.use
import com.metrolist.shared.settings.HomeLettering
import com.metrolist.shared.settings.HomeStyle
import com.metrolist.shared.settings.HomeThemeChoice
import com.metrolist.shared.ui.components.PlayerMenuAction
import com.metrolist.shared.ui.components.PlayerMenuActionGroup
import com.metrolist.shared.ui.icons.MetrolistIcons
import com.metrolist.shared.ui.metroloop.home.HomeLook
import com.metrolist.shared.ui.metroloop.home.HomeLookInput
import com.metrolist.shared.ui.metroloop.home.resolveHomeLook
import com.metrolist.shared.ui.metroloop.library.onSheet
import com.metrolist.shared.ui.theme.contrastRatio
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class MenuLookTest {
    private val styleRed = Color(0xFFE4354A)
    private val customs =
        listOf(
            0xFFF6EFE2,
            0xFF1D2433,
            0xFF0D0D0F,
            0xFF808080,
            0xFFFFFFFF,
            0xFF4A2C33,
            0xFFE4354A,
            0xFF20281F,
            0xFF000000,
        ).map { Color(it) } +
            (0x60..0x90 step 2).map { Color(it, it, it) }

    private fun look(
        style: HomeStyle,
        theme: HomeThemeChoice,
        custom: Color = customs[0],
        systemDark: Boolean = false,
        cover: Color? = null,
        lettering: HomeLettering = HomeLettering.PLAIN,
        accent: Color = styleRed,
    ): HomeLook =
        resolveHomeLook(
            HomeLookInput(
                style = style,
                themeA = theme,
                themeB = theme,
                backgroundA = custom,
                letteringA = lettering,
                letteringColorA = accent,
                wallB = custom,
                accentB = accent,
                systemDark = systemDark,
                cover = cover,
            ),
        )

    /** Every theme in a light and a dark system, with no cover, a bright one and a dark one, and every custom color and accent. */
    private fun looks(style: HomeStyle): List<HomeLook> =
        listOf(false, true).flatMap { systemDark ->
            listOf(null, Color(0xFFF2E33A), Color(0xFF10141C)).flatMap { cover ->
                HomeThemeChoice.entries.map { look(style, it, systemDark = systemDark, cover = cover) }
            }
        } + customLooks(style)

    private fun customLooks(style: HomeStyle): List<HomeLook> =
        customs.map { look(style, HomeThemeChoice.CUSTOM, it) } +
            customs.flatMap { custom ->
                listOf(Color(0xFF1C6B45), Color(0xFFFFD54F)).map {
                    look(style, HomeThemeChoice.CUSTOM, custom, lettering = HomeLettering.OWN, accent = it)
                }
            }

    @Test
    fun menusStayMetrolistsWithoutAHomeStyle() {
        assertNull(menuLookFor(null))
        assertNull(menuLookFor(look(HomeStyle.HOME_A, HomeThemeChoice.LIGHT).copy(style = HomeStyle.METROLIST)))
    }

    @Test
    fun lightMuralAndSlateKeepTheirColors() {
        val light = look(HomeStyle.HOME_A, HomeThemeChoice.LIGHT)
        assertEquals(light, menuLookFor(light))
        // Slate moves only its small words and its heart, and only where the light wall needs it (the two tests below).
        looks(HomeStyle.HOME_B).forEach { assertEquals(it, menuLookFor(it)!!.copy(inkSoft = it.inkSoft, heart = it.heart)) }
    }

    @Test
    fun darkMuralMenuStandsLighterThanThePage() {
        val page = look(HomeStyle.HOME_A, HomeThemeChoice.DARK)
        val menu = menuLookFor(page)!!
        assertTrue(contrastRatio(menu.background, page.background) > 1.1)
        assertTrue(contrastRatio(menu.panel, menu.background) > 1.1)
        assertEquals(page.panel, menu.background)
        assertEquals(menu, menuLookFor(look(HomeStyle.HOME_A, HomeThemeChoice.SYSTEM, systemDark = true)))
    }

    @Test
    fun customDarkMuralMenuStandsLighterThanThePageInItsOwnHue() {
        val pages = customLooks(HomeStyle.HOME_A).filter { it.isDark }
        assertTrue(pages.size > customs.size / 2)
        for (page in pages) {
            val menu = menuLookFor(page)!!
            assertTrue(menu.background.luminance() > page.background.luminance(), "sheet ${menu.background} on ${page.background}")
            assertTrue(menu.panel.luminance() >= menu.background.luminance(), "piece ${menu.panel} on ${menu.background}")
            assertTrue(contrastRatio(menu.accent, menu.background) >= 4.5, "accent ${menu.accent} on ${menu.background}")
            assertTrue(contrastRatio(menu.onAccent, menu.accent) >= 4.5, "words on accent ${menu.accent}")
        }
        val navy = menuLookFor(look(HomeStyle.HOME_A, HomeThemeChoice.CUSTOM, Color(0xFF1D2433)))!!
        assertTrue(navy.background.blue > navy.background.green && navy.background.green > navy.background.red)
    }

    @Test
    fun heartIsRedWhereItShowsAndElseTheInk() {
        for (style in listOf(HomeStyle.HOME_A, HomeStyle.HOME_B)) {
            for (page in looks(style)) {
                val menu = menuLookFor(page)!!
                // Mural's heart stands in a circle, Slate's bare on the wall.
                val surfaces = if (style == HomeStyle.HOME_B) listOf(menu.wallLight, menu.background) else listOf(menu.panel)
                surfaces.forEach { assertTrue(contrastRatio(menu.heart, it) >= 1.7, "$style heart ${menu.heart} on $it") }
                if (style == HomeStyle.HOME_B || page.isDark) {
                    val redShows = surfaces.all { contrastRatio(styleRed, it) >= 1.7 }
                    assertEquals(if (redShows) styleRed else menu.ink, menu.heart, "$style heart on $surfaces")
                }
            }
        }
        assertEquals(styleRed, menuLookFor(look(HomeStyle.HOME_B, HomeThemeChoice.DARK))!!.heart)
        assertEquals(styleRed, menuLookFor(look(HomeStyle.HOME_A, HomeThemeChoice.DARK))!!.heart)
        assertEquals(styleRed, menuLookFor(look(HomeStyle.HOME_B, HomeThemeChoice.CUSTOM, Color(0xFF1D2433)))!!.heart)
        // Red shows on this wall but not where it is lightest, which is where the menu's heart stands.
        val bluePage = look(HomeStyle.HOME_B, HomeThemeChoice.CUSTOM, Color(0xFF2B3A55))
        assertEquals(styleRed, bluePage.heart)
        assertEquals(bluePage.ink, menuLookFor(bluePage)!!.heart)
    }

    @Test
    fun wordsReadOnTheSheetAndItsPieces() {
        for (style in listOf(HomeStyle.HOME_A, HomeStyle.HOME_B)) {
            for (page in looks(style)) {
                val menu = menuLookFor(page)!!
                val piece = if (style == HomeStyle.HOME_B) menu.onSheet() else menu
                val pieceFill = menu.panel
                assertTrue(contrastRatio(menu.ink, menu.background) >= 4.5, "$style ink on ${menu.background}")
                assertTrue(contrastRatio(menu.inkSoft, menu.background) >= 4.5, "$style soft ink on ${menu.background}")
                assertTrue(contrastRatio(piece.ink, pieceFill) >= 4.5, "$style ink on piece $pieceFill")
                if (style == HomeStyle.HOME_B) {
                    assertTrue(contrastRatio(menu.inkSoft, menu.wallLight) >= 4.5, "$style soft ink on the light wall ${menu.wallLight}")
                    assertTrue(contrastRatio(piece.inkSoft, pieceFill) >= 4.5, "$style soft ink on piece $pieceFill")
                }
            }
        }
    }

    /** The pixels of a menu row 56 high on its sheet, one pixel per dp. */
    private fun row(
        look: HomeLook,
        enabled: Boolean,
    ): PixelMap =
        ImageComposeScene(300, 56, Density(1f)) {
            MenuLookTheme(look) {
                Box(Modifier.fillMaxSize().background(LocalMenuLook.current!!.background)) {
                    PlayerMenuActionGroup(listOf(PlayerMenuAction(MetrolistIcons.Outlined.Download, "Download", enabled = enabled) {}))
                }
            }
        }.use { scene ->
            repeat(5) { scene.render(it * 16_000_000L) }
            scene.render(100_000_000L).toComposeImageBitmap().toPixelMap()
        }

    /** How far the strongest pixel in [xs] stands from [ground], whether it is darker or lighter. */
    private fun PixelMap.strongest(
        xs: IntRange,
        ground: Color,
    ): Double = xs.maxOf { x -> (4 until 52).maxOf { y -> contrastRatio(this[x, y], ground) } }

    @Test
    fun disabledRowDimsItsIconAndWordsAndKeepsItsGround() {
        for (style in listOf(HomeStyle.HOME_A, HomeStyle.HOME_B)) {
            for (theme in listOf(HomeThemeChoice.LIGHT, HomeThemeChoice.DARK)) {
                val name = "$style $theme"
                val page = look(style, theme)
                val menu = menuLookFor(page)!!
                val on = row(page, enabled = true)
                val off = row(page, enabled = false)
                // Mural: inside the icon's circle, beside the icon. Slate: on the panel, between the icon and the words.
                val ground = if (style == HomeStyle.HOME_A) 13 else 48
                assertEquals(menu.panel, off[ground, 28], "$name ground of a disabled row")
                assertEquals(on[ground, 28], off[ground, 28], "$name ground")
                // Dark Mural's icon and words are white, the others' dark, so dimming is measured as contrast with the ground.
                val icon = if (style == HomeStyle.HOME_A) 19..41 else 16..40
                val iconOn = on.strongest(icon, menu.panel)
                val iconOff = off.strongest(icon, menu.panel)
                assertTrue(iconOff in 1.5..(iconOn * 0.8), "$name icon: $iconOn enabled, $iconOff disabled")
                // Mural's words stand on the sheet itself.
                val wordsGround = if (style == HomeStyle.HOME_A) menu.background else menu.panel
                val wordsOn = on.strongest(66..150, wordsGround)
                val wordsOff = off.strongest(66..150, wordsGround)
                assertTrue(wordsOff in 1.5..(wordsOn * 0.8), "$name words: $wordsOn enabled, $wordsOff disabled")
            }
        }
    }
}
