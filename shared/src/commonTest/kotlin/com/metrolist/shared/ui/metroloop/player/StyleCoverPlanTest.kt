/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 *
 * MetroLoop (Metrolist fork), GPL-3.0.
 */

package com.metrolist.shared.ui.metroloop.player

import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import com.metrolist.shared.settings.HomeStyle
import com.metrolist.shared.settings.LiveBackgroundLook
import com.metrolist.shared.settings.PlayerThumbnailStyle
import com.metrolist.shared.ui.metroloop.home.mixSrgb
import com.metrolist.shared.ui.metroloop.immersive.ArtworkContent
import com.metrolist.shared.ui.metroloop.immersive.detectLetterbox
import com.metrolist.shared.ui.theme.contrastRatio
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** T166: the rules of the cover with Immersive artwork off. */
class StyleCoverPlanTest {
    private fun applies(
        phone: Boolean = true,
        landscape: Boolean = false,
        style: HomeStyle = HomeStyle.HOME_A,
        immersive: Boolean = false,
        thumbnail: PlayerThumbnailStyle = PlayerThumbnailStyle.COMPACT,
    ) = styleCoverApplies(phone, landscape, style, immersive, thumbnail)

    @Test
    fun onlyAnUprightPhoneInMuralOrSlateWithImmersiveOff() {
        assertTrue(applies())
        assertTrue(applies(style = HomeStyle.HOME_B))
        assertFalse(applies(immersive = true))
        assertFalse(applies(style = HomeStyle.METROLIST))
        assertFalse(applies(phone = false))
        assertFalse(applies(landscape = true))
        assertFalse(applies(thumbnail = PlayerThumbnailStyle.FULLSCREEN))
    }

    @Test
    fun mistIsTheFullBlurredCoverInBothStyles() {
        for (style in listOf(HomeStyle.HOME_A, HomeStyle.HOME_B)) {
            assertEquals(StyleCoverKind.BLUR, styleCoverKind(style, liveBackground = true, LiveBackgroundLook.MIST))
        }
        assertEquals(StyleCoverKind.CARD, styleCoverKind(HomeStyle.HOME_A, liveBackground = false, LiveBackgroundLook.MIST))
        assertEquals(StyleCoverKind.PAPER, styleCoverKind(HomeStyle.HOME_B, liveBackground = false, LiveBackgroundLook.MIST))
        assertEquals(StyleCoverKind.CARD, styleCoverKind(HomeStyle.HOME_A, liveBackground = true, LiveBackgroundLook.FLOW))
        assertEquals(StyleCoverKind.PAPER, styleCoverKind(HomeStyle.HOME_B, liveBackground = true, LiveBackgroundLook.FLOW))
    }

    @Test
    fun theMovingBackgroundKeepsItsOwnColors() {
        assertFalse(styleCoverPageColors(liveBackground = true, LiveBackgroundLook.FLOW))
        assertTrue(styleCoverPageColors(liveBackground = false, LiveBackgroundLook.FLOW))
        assertTrue(styleCoverPageColors(liveBackground = true, LiveBackgroundLook.MIST))
    }

    @Test
    fun aWidePictureKeepsItsShape() {
        val white = IntArray(32 * 18) { -1 }
        assertEquals(16f / 9f, coverAspect("a", detectLetterbox(1280, 720, white, 32, 18)), 0.001f)
        assertEquals(1f, coverAspect("a", detectLetterbox(500, 500, white, 32, 18)))
    }

    @Test
    fun theBlackBarsOfAVideoPictureAreNotPartOfItsShape() {
        val inFourByThree = ArtworkContent(0f, 0.125f, 1f, 0.875f, sourceAspect = 4f / 3f)
        assertEquals(16f / 9f, coverAspect("a", inFourByThree), 0.001f)
    }

    @Test
    fun untilItIsMeasuredAVideoPictureIsGuessedWideAndAnyOtherSquare() {
        assertEquals(16f / 9f, coverAspect("https://i.ytimg.com/vi/abc/mqdefault.jpg", null), 0.001f)
        assertEquals(1f, coverAspect("https://covers.example/a.jpg", null))
        assertEquals(1f, coverAspect(null, null))
        assertEquals(1f, coverAspect("a", ArtworkContent.Full))
    }

    @Test
    fun anExtremeStripStaysACover() {
        assertEquals(2.4f, coverAspect("a", ArtworkContent(0f, 0f, 1f, 1f, sourceAspect = 6f)))
        assertEquals(0.56f, coverAspect("a", ArtworkContent(0f, 0f, 1f, 1f, sourceAspect = 0.2f)))
    }

    @Test
    fun theCoverFillsItsRoomWithoutLeavingIt() {
        assertEquals(Size(363f, 363f), fitCover(363f, 430f, 1f))
        assertEquals(Size(363f, 204f), fitCover(363f, 430f, 16f / 9f))
        assertEquals(Size(157f, 157f), fitCover(312f, 157f, 1f))
        assertEquals(Size.Zero, fitCover(0f, 100f, 1f))
    }

    @Test
    fun muralsCardGoesAroundCoverAndName() {
        val card = muralCard(cover = Size(363f, 363f), name = Size(363f, 92f), paddingPx = 12f)
        assertEquals(387f, card.width)
        assertEquals(363f + 12f + 92f, card.height)
        assertEquals(92f, card.bottom)
    }

    @Test
    fun slatesSheetsLieAsDrawn() {
        val sheets = slateSheets(Size(359f, 359f), coverLeft = -12f, name = Size(363f, 84f), density = 1f, rtl = false)
        assertEquals(375f, sheets.back.right, 0.01f) // 12 past the paper, 28 past the cover
        assertEquals(-341f, sheets.back.top, 0.01f)
        assertEquals(-179.5f, sheets.front.top, 0.01f)
        assertEquals(363f, sheets.front.width)
        assertEquals(84f, sheets.front.bottom)
        val mirrored = slateSheets(Size(359f, 359f), coverLeft = 16f, name = Size(363f, 84f), density = 1f, rtl = true)
        assertEquals(363f - sheets.back.right, mirrored.back.left, 0.01f)
    }

    @Test
    fun whiteReadsOnTheCardOfAnyCover() {
        val pages = listOf(Color(0xFFF3F3F5), Color(0xFF0D0D0F), Color(0xFF1D2433))
        val steps = listOf(0f, 0.25f, 0.5f, 0.75f, 1f)
        for (page in pages) {
            for (r in steps) {
                for (g in steps) {
                    for (b in steps) {
                        val card = muralCardColor(Color(r, g, b), page)
                        assertTrue(contrastRatio(Color.White, card) >= 5.0, "white on the card of $r $g $b")
                        val artist = mixSrgb(Color.White, card, 0.87f)
                        assertTrue(contrastRatio(artist, card) >= 4.5, "artist on the card of $r $g $b")
                        assertTrue(contrastRatio(card, page) >= 1.15, "card of $r $g $b against its page")
                    }
                }
            }
        }
    }

    @Test
    fun titlesShrinkToFitAndThenStop() {
        assertEquals(40f, styleTitleDp(40f, 1f, widthPerDp = 5f, available = 290f))
        assertEquals(36f, styleTitleDp(40f, 1f, widthPerDp = 8f, available = 290f))
        assertEquals(28f, styleTitleDp(40f, 1f, widthPerDp = 20f, available = 290f))
    }

    @Test
    fun theLargestTextSizeGrowsTheTitleByAThirdAtMost() {
        assertEquals(52f, styleTitleDp(40f, 2f, widthPerDp = 1f, available = 290f), 0.01f)
        assertEquals(36.4f, styleTitleDp(40f, 2f, widthPerDp = 100f, available = 290f), 0.01f)
    }
}
