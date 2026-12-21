/*
 * MetroLoop (Metrolist fork), GPL-3.0.
 * T114: the search row in the bar's panel, Slate's Paper and its square corners.
 */

package com.metrolist.shared.ui.metroloop.home.bar

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.metrolist.shared.settings.HomeBarMaterial
import com.metrolist.shared.settings.HomeBarShape
import com.metrolist.shared.settings.HomeStyle
import com.metrolist.shared.settings.HomeThemeChoice
import com.metrolist.shared.ui.metroloop.home.BACKGROUNDS_A
import com.metrolist.shared.ui.metroloop.home.HomeLook
import com.metrolist.shared.ui.metroloop.home.HomeLookInput
import com.metrolist.shared.ui.metroloop.home.WALLS_B
import com.metrolist.shared.ui.metroloop.home.resolveHomeLook
import com.metrolist.shared.ui.theme.contrastRatio
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class HomeBarSearchTest {
    private val covers = listOf(null, Color.Black, Color.White, Color(0xFFE4354A), Color(0xFFF2C230), Color(0xFF2462D6))

    private fun looks(): List<HomeLook> =
        buildList {
            for (style in listOf(HomeStyle.HOME_A, HomeStyle.HOME_B)) {
                for (cover in covers) {
                    for (theme in listOf(HomeThemeChoice.LIGHT, HomeThemeChoice.DARK, HomeThemeChoice.FROM_COVER)) {
                        add(resolveHomeLook(HomeLookInput(style, themeA = theme, themeB = theme, cover = cover)))
                    }
                }
                for (custom in BACKGROUNDS_A + WALLS_B + Color(0xFF777777)) {
                    add(
                        resolveHomeLook(
                            HomeLookInput(
                                style,
                                themeA = HomeThemeChoice.CUSTOM,
                                themeB = HomeThemeChoice.CUSTOM,
                                backgroundA = custom,
                                wallB = custom,
                            ),
                        ),
                    )
                }
            }
        }

    private fun slate(theme: HomeThemeChoice) = resolveHomeLook(HomeLookInput(HomeStyle.HOME_B, themeB = theme))

    private fun layout(
        shape: HomeBarShape,
        music: Boolean,
        search: Dp,
    ) = homeBarLayout(shape, music, 64.dp, 54.dp, 1f, 24.dp, search = search)

    private fun height(
        sheet: Dp,
        search: Dp,
        music: Boolean = true,
        shape: HomeBarShape = HomeBarShape.FLOATING,
    ) = homeBarHeightForSheet(shape, sheet, music, 64.dp, 54.dp, 1f, 24.dp, search = search)

    @Test
    fun theFieldsOwnWordsComingBackLateAreNotNewWords() {
        val sent = SentWords()
        sent.add("a")
        sent.add("ab")
        assertFalse(sent.isFromOutside("a"))
        sent.add("abc")
        // "ab" was never shown
        assertFalse(sent.isFromOutside("abc"))
        assertFalse(sent.waiting)
    }

    @Test
    fun wordsFromThePageAreTakenAtOnceEvenWhileTyping() {
        val sent = SentWords()
        assertTrue(sent.isFromOutside("pink floyd"))
        sent.add("pink floyd x")
        assertTrue(sent.isFromOutside("queen"))
        // what was sent before is done with
        assertTrue(sent.isFromOutside("pink floyd x"))
    }

    @Test
    fun aLetterTakenBackAndReplacedNeverBringsTheOldWordBack() {
        val sent = SentWords()
        for (words in listOf("a", "ab", "a", "ac")) sent.add(words)
        for (words in listOf("a", "ab", "a", "ac")) assertFalse(sent.isFromOutside(words), words)
        assertFalse(sent.waiting)
    }

    @Test
    fun theRowAddsItsRoomOnTopAndLeavesThePlayerWhereItIs() {
        for (shape in HomeBarShape.entries) {
            for (music in listOf(true, false)) {
                val without = layout(shape, music, 0.dp)
                val with = layout(shape, music, 62.dp)
                assertEquals(without.miniPlayerBottom, with.miniPlayerBottom)
                assertEquals(without.barHeight + 62.dp, with.barHeight)
                assertEquals(without.contentInset + 62.dp, with.contentInset)
            }
        }
    }

    @Test
    fun aRisingPlayerCoversTheRowBeforeThePanelGrows() {
        val gap = 24.dp + HomeBarFloatingBottomMargin
        val rest = gap + 64.dp + 54.dp
        assertEquals(180.dp, height(rest, 62.dp))
        assertEquals(180.dp, height(rest + 40.dp, 62.dp))
        assertEquals(198.dp, height(rest + 80.dp, 62.dp))
        // never lower than without the row, and never jumping as the sheet passes its resting place
        var last = height(gap, 62.dp)
        for (step in 0..300) {
            val sheet = gap + step.dp
            val now = height(sheet, 62.dp)
            assertTrue(now >= height(sheet, 0.dp))
            assertTrue(now - last in 0.dp..1.dp, "sheet $sheet went from $last to $now")
            last = now
        }
    }

    @Test
    fun theRowSinksWithAPlayerThatIsSwipedAway() {
        val rest = 24.dp + HomeBarFloatingBottomMargin + 64.dp + 54.dp
        assertEquals(150.dp, height(rest - 30.dp, 62.dp))
        assertEquals(116.dp, height(0.dp, 62.dp))
        assertEquals(116.dp, height(0.dp, 62.dp, music = false))
    }

    @Test
    fun theRowGrowsOnlyForLargeText() {
        assertEquals(62.dp, homeBarSearchRoom(Density(3f, 1f)))
        assertTrue(homeBarSearchRoom(Density(3f, 2f)) > 62.dp)
    }

    @Test
    fun theRowReadsOnEveryBarInEveryLook() {
        for (look in looks()) {
            for (material in HomeBarMaterial.entries) {
                for (cover in covers) {
                    for (blur in listOf(true, false)) {
                        val search = homeBarSearchPaint(look, homeBarPaint(look, material, cover, blur))
                        assertEquals(1f, search.fill.alpha)
                        assertTrue(contrastRatio(search.ink, search.fill) >= 4.5, "$look $material ink")
                        assertTrue(contrastRatio(search.inkSoft, search.fill) >= 4.5, "$look $material soft ink")
                    }
                }
            }
            val field = homeSearchFieldPaint(look)
            assertTrue(contrastRatio(field.inkSoft, field.fill) >= 4.5, "$look field")
        }
    }

    @Test
    fun theBoxStandsOutFromTheBar() {
        for (look in looks()) {
            for (material in HomeBarMaterial.entries) {
                val bar = homeBarPaint(look, material, null, liveBlur = false)
                val fill = homeBarSearchPaint(look, bar).fill
                assertTrue(contrastRatio(fill, bar.base.compositeOver(look.background)) >= 1.04, "$look $material")
            }
        }
    }

    @Test
    fun paperIsDarkInLightAndLightInDark() {
        val light = slate(HomeThemeChoice.LIGHT)
        val dark = slate(HomeThemeChoice.DARK)
        assertEquals(light.panelDark, homeBarPaint(light, HomeBarMaterial.PAPER, null, true).base)
        assertEquals(dark.panel, homeBarPaint(dark, HomeBarMaterial.PAPER, null, true).base)
    }

    @Test
    fun lightPaperHasAnEdgeSoItDoesNotMeltIntoTheLightSheet() {
        val light = slate(HomeThemeChoice.LIGHT)
        val dark = slate(HomeThemeChoice.DARK)
        val darkPaint = homeBarPaint(dark, HomeBarMaterial.PAPER, null, true)
        assertTrue(contrastRatio(checkNotNull(homeBarPaperEdge(dark, darkPaint)), dark.panel) >= 1.5)
        assertNull(homeBarPaperEdge(light, homeBarPaint(light, HomeBarMaterial.PAPER, null, true)))
    }

    @Test
    fun paperIsOpaqueStandsOutAndReadsOnEveryWall() {
        for (look in looks().filter { it.style == HomeStyle.HOME_B }) {
            val paper = homeBarPaint(look, HomeBarMaterial.PAPER, null, liveBlur = true)
            assertEquals(1f, paper.base.alpha)
            assertEquals(0.dp, paper.liveBlur)
            assertTrue(contrastRatio(paper.base, look.background) >= 2.0, "$look")
            assertTrue(contrastRatio(paper.ink, paper.base) >= 4.5, "$look ink")
            // the song's line
            assertTrue(contrastRatio(paper.heart, paper.base) >= 3.0, "$look line")
        }
    }

    @Test
    fun slateIsSquareAndMuralKeepsItsCorners() {
        for (shape in HomeBarShape.entries) assertEquals(2.dp, homeBarCorner(HomeStyle.HOME_B, shape))
        assertEquals(30.dp, homeBarCorner(HomeStyle.HOME_A, HomeBarShape.FLOATING))
        assertEquals(26.dp, homeBarCorner(HomeStyle.HOME_A, HomeBarShape.EDGE))
    }

    @Test
    fun muralsBarStandsInsideItsCardsAndSlatesLinesUp() {
        assertEquals(20.dp, homeBarSide(HomeStyle.HOME_A, HomeBarShape.FLOATING))
        assertEquals(12.dp, homeBarSide(HomeStyle.HOME_B, HomeBarShape.FLOATING))
        for (style in listOf(HomeStyle.HOME_A, HomeStyle.HOME_B)) assertEquals(0.dp, homeBarSide(style, HomeBarShape.EDGE))
    }
}
