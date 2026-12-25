// MetroLoop (Metrolist fork), GPL-3.0.
// Numbers after Obsidian Music v3.5.1 by Varun (github.com/Varun7009): Immersive Player Mode geometry.
package com.metrolist.shared.ui.metroloop.immersive

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class MetroLoopImmersiveGeometryTest {
    private fun near(
        expected: Float,
        actual: Float,
        message: String = "",
    ) = assertEquals(expected, actual, 0.001f, message)

    @Test
    fun theFadeIsAnEasedRampWithZeroSlopeEnds() {
        // The sharp cover fades over 0.40..0.84 and the blurred continuation over 0.60..1; both same for every look.
        near(1f, immersiveFadeAlpha(0f))
        near(1f, immersiveFadeAlpha(0.39f))
        near(1f, immersiveFadeAlpha(0.40f))
        near(0.5f, immersiveFadeAlpha(0.62f))
        near(0f, immersiveFadeAlpha(0.84f))
        near(0f, immersiveFadeAlpha(1f))
        near(1f, immersiveUnderlayFadeAlpha(0.60f))
        near(0.5f, immersiveUnderlayFadeAlpha(0.80f))
        near(0f, immersiveUnderlayFadeAlpha(1f))
        // Eased ends: the first and last hundredth change far less than the middle.
        val sharpStartDrop = immersiveFadeAlpha(0.40f) - immersiveFadeAlpha(0.41f)
        val sharpMidDrop = immersiveFadeAlpha(0.615f) - immersiveFadeAlpha(0.625f)
        val sharpEndDrop = immersiveFadeAlpha(0.83f) - immersiveFadeAlpha(0.84f)
        assertTrue(sharpStartDrop < sharpMidDrop * 0.1f && sharpEndDrop < sharpMidDrop * 0.1f)
        val underStartDrop = immersiveUnderlayFadeAlpha(0.60f) - immersiveUnderlayFadeAlpha(0.61f)
        val underEndDrop = immersiveUnderlayFadeAlpha(0.99f) - immersiveUnderlayFadeAlpha(1f)
        assertTrue(underStartDrop < 0.01f && underEndDrop < 0.01f)
    }

    @Test
    fun theFadeNeverIncreasesOrLeavesItsRange() {
        var last = 1f
        for (i in 0..100) {
            val a = immersiveFadeAlpha(i / 100f)
            assertTrue(a <= last + 1e-6f, "i=$i")
            assertTrue(a in 0f..1f, "i=$i alpha=$a")
            last = a
        }
        last = 1f
        for (i in 0..100) {
            val a = immersiveUnderlayFadeAlpha(i / 100f)
            assertTrue(a <= last + 1e-6f, "i=$i")
            assertTrue(a in 0f..1f, "i=$i alpha=$a")
            last = a
        }
        near(1f, immersiveFadeAlpha(-1f))
        near(0f, immersiveFadeAlpha(2f))
        near(1f, immersiveUnderlayFadeAlpha(-1f))
        near(0f, immersiveUnderlayFadeAlpha(2f))
    }

    @Test
    fun overMistTheCoverStaysWholeLongerAndIsGoneBeforeItsEdge() {
        near(1f, immersiveMeltAlpha(0f))
        near(1f, immersiveMeltAlpha(IMMERSIVE_MELT_START))
        near(0.5f, immersiveMeltAlpha((IMMERSIVE_MELT_START + IMMERSIVE_MELT_END) / 2f))
        near(0f, immersiveMeltAlpha(IMMERSIVE_MELT_END))
        near(0f, immersiveMeltAlpha(1f))
        for (i in 1..100) assertTrue(immersiveMeltAlpha(i / 100f) <= immersiveMeltAlpha((i - 1) / 100f) + 1e-6f, "i=$i")
    }

    @Test
    fun theFadeTablesMatchTheirFunctionsAndSpanTheArt() {
        assertEquals(ImmersiveFadePositions.size, ImmersiveFadeAlphas.size)
        assertEquals(ImmersiveFadePositions.size, ImmersiveUnderlayFadeAlphas.size)
        near(0f, ImmersiveFadePositions.first())
        near(1f, ImmersiveFadePositions.last())
        for (i in ImmersiveFadePositions.indices) {
            near(immersiveFadeAlpha(ImmersiveFadePositions[i]), ImmersiveFadeAlphas[i], "sharp $i")
            near(immersiveUnderlayFadeAlpha(ImmersiveFadePositions[i]), ImmersiveUnderlayFadeAlphas[i], "underlay $i")
        }
    }

    @Test
    fun theMeasuredTitleSetsTheArtHeight() {
        near(536f, expandedArtHeightPx(titleTopPx = 500f, overlapPx = 36f, fallbackPx = 900f, maxPx = 2000f))
        // Not measured yet, or nonsense: the recorded formula.
        near(900f, expandedArtHeightPx(Float.NaN, 36f, 900f, 2000f))
        near(900f, expandedArtHeightPx(0f, 36f, 900f, 2000f))
        // Never taller than the player.
        near(2000f, expandedArtHeightPx(1990f, 36f, 900f, 2000f))
    }

    @Test
    fun cropFillCentresAndKeepsTheAspectRatio() {
        val crop = ImmersiveCrop()
        // A square cover into a tall box: the sides are cropped, the full height is used.
        crop.fill(imageWidth = 1000f, imageHeight = 1000f, dstWidth = 400f, dstHeight = 800f)
        near(500f, crop.width)
        near(1000f, crop.height)
        near(250f, crop.left)
        near(0f, crop.top)
        assertEquals(400f / 800f, crop.width / crop.height, 0.0001f)
        // Into a wide box: the top and bottom are cropped.
        crop.fill(1000f, 1000f, 800f, 400f)
        near(1000f, crop.width)
        near(500f, crop.height)
        near(0f, crop.left)
        near(250f, crop.top)
        // The same aspect ratio uses the whole image.
        crop.fill(1000f, 500f, 400f, 200f)
        near(1000f, crop.width)
        near(500f, crop.height)
    }

    @Test
    fun cropFillSurvivesEmptyInputs() {
        val crop = ImmersiveCrop()
        crop.fill(0f, 0f, 100f, 100f)
        near(0f, crop.width)
        crop.fill(100f, 100f, 0f, 0f)
        near(100f, crop.width)
    }

    @Test
    fun cropFillStaysInsideThePictureAndStillFillsTheWholeBox() {
        // A 4:3 frame (480 x 360) with the picture between rows 45 and 315 (a 16:9 video with bars), into a tall phone box.
        val content = ArtworkContent(0f, 45f / 360f, 1f, 315f / 360f)
        val crop = ImmersiveCrop()
        crop.fill(480f, 360f, dstWidth = 1080f, dstHeight = 1700f, content = content)
        // The box is taller than the picture, so the whole picture height is used and the sides are cropped.
        near(45f, crop.top)
        near(270f, crop.height)
        assertEquals(1080f / 1700f, crop.width / crop.height, 0.0001f)
        // The crop never leaves the picture, so no bar row can reach the box.
        assertTrue(crop.top >= 45f - 0.001f)
        assertTrue(crop.top + crop.height <= 315f + 0.001f)
        assertTrue(crop.left >= 0f)
        assertTrue(crop.left + crop.width <= 480f + 0.001f)
    }

    @Test
    fun aWideBoxCropsTheTopAndBottomOfThePictureNotTheBars() {
        val content = ArtworkContent(0f, 0.125f, 1f, 0.875f)
        val crop = ImmersiveCrop()
        crop.fill(400f, 400f, dstWidth = 800f, dstHeight = 200f, content = content)
        // Picture is 400 x 300; a 4:1 box takes 400 x 100 from its centre, rows 150 to 250.
        near(100f, crop.height)
        near(150f, crop.top)
        assertTrue(crop.top >= 50f && crop.top + crop.height <= 350f)
    }

    @Test
    fun theLayerFadesWithItsProgress() {
        near(0f, immersiveLayerAlpha(0f))
        near(0.5f, immersiveLayerAlpha(0.5f))
        near(1f, immersiveLayerAlpha(1f))
        near(1f, immersiveLayerAlpha(1.3f))
        near(0f, immersiveLayerAlpha(-0.2f))
    }

    @Test
    fun overMistTheSharpCoverIsGoneWhereTheTitleStarts() {
        for (artHeight in listOf(300f, 356f, 436f, 496f, 570f, 900f)) {
            val end = immersiveMeltEnd(artHeight, IMMERSIVE_ART_OVERLAP_DP)
            near(0f, immersiveMeltAlpha(1f - IMMERSIVE_ART_OVERLAP_DP / artHeight, end))
            near(1f, immersiveMeltAlpha(end - (IMMERSIVE_MELT_END - IMMERSIVE_MELT_START), end))
        }
        near(IMMERSIVE_MELT_END, immersiveMeltEnd(0f, IMMERSIVE_ART_OVERLAP_DP))
        near(IMMERSIVE_MELT_END, immersiveMeltEnd(5000f, IMMERSIVE_ART_OVERLAP_DP))
        assertTrue(immersiveMeltEnd(10f, IMMERSIVE_ART_OVERLAP_DP) > 0f)
    }

    // T134: Immersive on a phone held sideways
    @Test
    fun theSidewaysArtIsAsWideAsTheWindowIsTallWhicheverSideTheCutoutIsOn() {
        for ((cover, deck) in listOf(0f to 0f, 40f to 0f, 0f to 40f)) {
            assertEquals(411f, sidewaysArtWidthPx(891f, 411f, cover, deck, overlapPx = 24f))
        }
        assertEquals(1080f, sidewaysArtWidthPx(2340f, 1080f, coverSideInsetPx = 102f, deckSideInsetPx = 0f, overlapPx = 66f))
        assertEquals(0f, sidewaysArtWidthPx(0f, 0f, 40f, 40f, 24f))
    }

    @Test
    fun aNearlySquareWindowKeepsTheArtClearOfTheDecksText() {
        for (height in 320..599) {
            val width = sidewaysArtWidthPx(700f, height.toFloat(), 0f, 0f, 24f)
            // The deck's text starts at 374; by there the art is all but gone.
            if (width > 374f) assertTrue(immersiveSideUnderlayAlpha(374f / width) < 0.25f, "$height")
            assertTrue(width <= height)
        }
    }

    @Test
    fun theSidewaysCropShowsAWholeSquareCover() {
        val crop = ImmersiveCrop()
        crop.fill(1000f, 1000f, sidewaysArtWidthPx(891f, 411f, 0f, 0f, 24f), 411f)
        assertEquals(0f, crop.left, 0.01f)
        assertEquals(0f, crop.top, 0.01f)
        assertEquals(1000f, crop.width, 0.01f)
        assertEquals(1000f, crop.height, 0.01f)
    }

    @Test
    fun theSidewaysArtIsWholeAtTheEdgeAndGoneAtTheDeck() {
        assertEquals(1f, immersiveSideFadeAlpha(0f))
        assertEquals(1f, immersiveSideFadeAlpha(0.75f) * immersiveSideUnderlayAlpha(0.75f), "sharp to three quarters of its width")
        assertEquals(0f, immersiveSideFadeAlpha(1f))
        assertEquals(0f, immersiveSideUnderlayAlpha(1f))
        for (i in 0..100) assertTrue(immersiveSideUnderlayAlpha(i / 100f) >= immersiveSideFadeAlpha(i / 100f), "$i")
    }
}
