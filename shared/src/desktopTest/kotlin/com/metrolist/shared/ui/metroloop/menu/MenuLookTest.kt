/*
 * MetroLoop (Metrolist fork), GPL-3.0.
 * T141: which menus wear Mural's and Slate's look, and that their words read in every theme.
 */

package com.metrolist.shared.ui.metroloop.menu

import androidx.compose.ui.graphics.Color
import com.metrolist.shared.settings.HomeStyle
import com.metrolist.shared.settings.HomeThemeChoice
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
    private val customs = listOf(0xFFF6EFE2, 0xFF1D2433, 0xFF0D0D0F, 0xFF808080, 0xFFFFFFFF, 0xFF4A2C33, 0xFFE4354A).map { Color(it) }

    private fun look(
        style: HomeStyle,
        theme: HomeThemeChoice,
        custom: Color = customs[0],
    ): HomeLook = resolveHomeLook(HomeLookInput(style, themeA = theme, themeB = theme, backgroundA = custom, wallB = custom))

    private fun looks(style: HomeStyle): List<HomeLook> =
        HomeThemeChoice.entries.map { look(style, it) } + customs.map { look(style, HomeThemeChoice.CUSTOM, it) }

    @Test
    fun menusStayMetrolistsWithoutAHomeStyle() {
        assertNull(menuLookFor(null))
        assertNull(menuLookFor(look(HomeStyle.HOME_A, HomeThemeChoice.LIGHT).copy(style = HomeStyle.METROLIST)))
    }

    @Test
    fun lightMuralAndSlateKeepTheirColors() {
        val light = look(HomeStyle.HOME_A, HomeThemeChoice.LIGHT)
        assertEquals(light, menuLookFor(light))
        // Slate moves only its small words, and only where the light wall needs it (wordsReadOnTheSheetAndItsPieces).
        looks(HomeStyle.HOME_B).forEach { assertEquals(it, menuLookFor(it)!!.copy(inkSoft = it.inkSoft)) }
    }

    @Test
    fun darkMuralMenuStandsLighterThanThePage() {
        val page = look(HomeStyle.HOME_A, HomeThemeChoice.DARK)
        val menu = menuLookFor(page)!!
        assertTrue(contrastRatio(menu.background, page.background) > 1.1)
        assertTrue(contrastRatio(menu.panel, menu.background) > 1.1)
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
}
