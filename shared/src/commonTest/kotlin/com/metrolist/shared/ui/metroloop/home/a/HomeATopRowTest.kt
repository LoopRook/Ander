/*
 * MetroLoop (Metrolist fork), GPL-3.0.
 * T59: what the top row shows for each side, placement and hidden setting, and where the bottom bar's button goes.
 * T79: the switch's and the pill's widths at 392 and 320, and the gap left before the account circle.
 */

package com.metrolist.shared.ui.metroloop.home.a

import com.metrolist.shared.settings.HomeAPodcasts
import com.metrolist.shared.settings.HomeStyle
import com.metrolist.shared.ui.metroloop.home.side.HomeSide
import com.metrolist.shared.ui.metroloop.home.side.homeSideUse
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class HomeATopRowTest {
    @Test
    fun switchModeMusicShowsTheSwitchAndTheHeart() {
        val row = homeATopRow(HomeSide.MUSIC, HomeAPodcasts.SWITCH_AT_TOP, podcastsHidden = false)
        assertTrue(row.switchShown)
        assertEquals(HomeATopAction.LIKED, row.action)
        assertFalse(row.labelled)
    }

    @Test
    fun switchModePodcastsTurnTheHeartIntoSavedEpisodes() {
        val row = homeATopRow(HomeSide.PODCASTS, HomeAPodcasts.SWITCH_AT_TOP, podcastsHidden = false)
        assertTrue(row.switchShown)
        assertEquals(HomeSide.PODCASTS, row.side)
        assertEquals(HomeATopAction.SAVED, row.action)
        assertFalse(row.labelled)
    }

    @Test
    fun barModeHasNoSwitchAndAPillWithTheName() {
        val music = homeATopRow(HomeSide.MUSIC, HomeAPodcasts.BUTTON_IN_BAR, podcastsHidden = false)
        assertFalse(music.switchShown)
        assertEquals(HomeATopAction.LIKED, music.action)
        assertTrue(music.labelled)
        val podcasts = homeATopRow(HomeSide.PODCASTS, HomeAPodcasts.BUTTON_IN_BAR, podcastsHidden = false)
        assertFalse(podcasts.switchShown)
        assertEquals(HomeATopAction.SAVED, podcasts.action)
        assertTrue(podcasts.labelled)
    }

    @Test
    fun placementAndHidingPodcasts() {
        // Hiding podcasts shows music at once, with no switch and no bar button, whatever side was chosen.
        for (placement in HomeAPodcasts.entries) {
            val row = homeATopRow(HomeSide.PODCASTS, placement, podcastsHidden = true)
            assertEquals(HomeSide.MUSIC, row.side)
            assertFalse(row.switchShown)
            assertEquals(HomeATopAction.LIKED, row.action)
            assertTrue(row.labelled)
        }
        assertFalse(homeSideUse(HomeStyle.HOME_A, HomeAPodcasts.SWITCH_AT_TOP, podcastsHidden = true).sideActive)
        assertFalse(homeSideUse(HomeStyle.HOME_A, HomeAPodcasts.BUTTON_IN_BAR, podcastsHidden = true).barButton)

        // Changing "Podcasts sits" to the bottom bar while on podcasts: the side is kept, the switch goes, the button comes.
        val before = homeSideUse(HomeStyle.HOME_A, HomeAPodcasts.SWITCH_AT_TOP, podcastsHidden = false)
        val after = homeSideUse(HomeStyle.HOME_A, HomeAPodcasts.BUTTON_IN_BAR, podcastsHidden = false)
        assertFalse(before.barButton)
        assertTrue(after.barButton)
        assertTrue(before.sideActive)
        assertTrue(after.sideActive)
        val kept = homeATopRow(HomeSide.PODCASTS, HomeAPodcasts.BUTTON_IN_BAR, podcastsHidden = false)
        assertEquals(HomeSide.PODCASTS, kept.side)
        assertFalse(kept.switchShown)
    }

    @Test
    fun theBarButtonRulesPerStyle() {
        // B always has the button and side back (unless podcasts are hidden); A has the button only in bar mode but back always.
        for (placement in HomeAPodcasts.entries) {
            val b = homeSideUse(HomeStyle.HOME_B, placement, podcastsHidden = false)
            assertTrue(b.barButton)
            assertTrue(b.sideActive)
            assertFalse(homeSideUse(HomeStyle.HOME_B, placement, podcastsHidden = true).barButton)
            val metrolist = homeSideUse(HomeStyle.METROLIST, placement, podcastsHidden = false)
            assertFalse(metrolist.barButton)
            assertFalse(metrolist.sideActive)
        }
    }

    // T79: the mockup's switch is 192.7 wide at 392, its Music button 78.6 and Podcasts 102.1 (34 of padding each), and
    // the heart starts at 222.7. The labels' natural widths are those minus their padding.
    private val musicLabel = 78.6f - 34f
    private val podcastsLabel = 102.1f - 34f

    /** The phone widths the row has to hold, and the text sizes (the owner's 1.3 and the phone's 2.0 are the hard ones). */
    private val widths = listOf(320f, 360f, 392f)
    private val fonts = listOf(1f, 1.3f, 2f)

    private fun atWidth(
        width: Float,
        textScale: Float = 1f,
        labels: List<Float> = listOf(musicLabel, podcastsLabel),
    ) = homeATopRowLayout(
        width,
        homeAMetrics(width).scale,
        labels.map { it * textScale },
        actionLabel = 0f,
    )

    @Test
    fun theSwitchKeepsTheMockupsWidthAt392() {
        val layout = atWidth(392f)
        assertEquals(1f, layout.textScale)
        assertEquals(192.7f, layout.leadWidth, 0.05f)
        assertEquals(78.6f, layout.leadHalves[0], 0.05f)
        assertEquals(102.1f, layout.leadHalves[1], 0.05f)
        assertEquals(50f, layout.actionWidth, 0.05f)
        // The heart starts 10 after the switch, both after the 20 side padding.
        assertEquals(222.7f, HOME_A_SIDE_PADDING + layout.leadWidth + layout.actionGap, 0.05f)
        assertTrue(layout.fits)
    }

    @Test
    fun at392WithLargeTextTheSwitchGrowsAndStillFits() {
        val layout = atWidth(392f, textScale = 1.3f)
        assertEquals(1f, layout.textScale)
        assertEquals(226.5f, layout.leadWidth, 0.1f)
        assertTrue(layout.fits)
    }

    @Test
    fun everyWidthAndTextSizeFitsBesideTheAccountCircle() {
        for (width in widths) {
            for (font in fonts) {
                val layout = atWidth(width, font)
                assertTrue(layout.fits, "$width wide at $font")
                assertTrue(layout.gapBeforeAccount >= 0f, "$width wide at $font")
                assertTrue(layout.accountWidth >= 48f, "$width wide at $font")
                assertTrue(layout.actionWidth >= 48f, "$width wide at $font")
                assertTrue(layout.leadWidth <= layout.maxLeadWidth + 0.001f, "$width wide at $font")
                // The labels are cut rather than the switch pushing the circle: every half keeps its 48 dp tap width.
                assertTrue(layout.leadHalves[0] >= 48f, "$width wide at $font")
                assertTrue(layout.leadHalves[1] >= 48f, "$width wide at $font")
            }
        }
    }

    @Test
    fun at320WithLargeTextTheLabelsShrinkWithoutLosingTheirTargets() {
        val layout = atWidth(320f, textScale = 1.3f)
        assertTrue(layout.textScale < 1f)
        assertTrue(layout.fits)
        assertTrue(layout.gapBeforeAccount > 0f)
        assertTrue(layout.leadHalves[0] >= 48f)
        assertTrue(layout.leadHalves[1] >= 48f)
    }

    @Test
    fun theRowKeepsTheMockupsBandOnEveryWidth() {
        for (width in widths) {
            val scale = homeAMetrics(width).scale
            val band = homeATopRowBand(scale)
            // 50 design units tall at design y 43, whatever the width: the band never grows to a touch target.
            assertEquals(43f * scale, band.top, 0.001f)
            assertEquals(50f * scale, band.height, 0.001f)
            // It ends where the mockup's does: 93 units, the design's own 1-unit overshoot of the 92-unit row.
            assertTrue(band.top + band.height <= 93f * scale + 0.001f, "$width wide")
            if (width < 392f) assertTrue(band.height < 48f, "$width wide")
            // The touch boxes still reach 48 dp, invisibly outside the band.
            assertTrue(homeATopRowTouchHeight(band) >= 48f, "$width wide")
        }
    }

    @Test
    fun theTouchContainerIsATouchTargetTallOnNarrowPages() {
        for (width in listOf(320f, 360f)) {
            val band = homeATopRowBand(homeAMetrics(width).scale)
            val touch = homeATopRowTouchHeight(band)
            // The box Compose hit-tests is 48 dp tall even where the drawn band is 40.8 or 45.9.
            assertEquals(48f, touch, 0.001f)
            assertTrue(band.height < touch)
            // It is centred on the band, so the drawn row keeps the mockup's place inside it.
            assertEquals(band.top - (touch - band.height) / 2f, homeATopRowContainerTop(band, touch), 0.001f)
            assertTrue(homeATopRowContainerTop(band, touch) < band.top)
        }
        val wide = homeATopRowBand(homeAMetrics(392f).scale)
        assertEquals(50f, homeATopRowTouchHeight(wide), 0.001f)
        assertEquals(wide.top, homeATopRowContainerTop(wide, homeATopRowTouchHeight(wide)), 0.001f)
    }

    @Test
    fun aLongLabelIsCutWithAnEllipsisInsteadOfReachingTheAccountCircle() {
        // 14 letters at 320 with the text at 1.3: too wide for the switch even at the smallest label size.
        val long = 300f
        val width = 320f
        val scale = homeAMetrics(width).scale
        val layout = atWidth(width, 1.3f, listOf(musicLabel, long))
        assertEquals(MIN_TEXT_SCALE, layout.textScale)
        assertTrue(layout.fits)
        assertEquals(layout.maxLeadWidth, layout.leadWidth, 0.001f)
        // The long half's room is narrower than its own label, so the label is drawn with an ellipsis.
        assertTrue(layout.leadHalves[1] < 17f * 2f * scale + long * 1.3f * MIN_TEXT_SCALE)
    }

    @Test
    fun aLongPillNameIsCutTooAndStillFitsAt320() {
        val scale = homeAMetrics(320f).scale
        val long = homeATopRowLayout(320f, scale, emptyList(), actionLabel = 400f)
        assertTrue(long.fits)
        assertEquals(long.maxLeadWidth, long.leadWidth, 0.001f)
        val short = homeATopRowLayout(320f, scale, emptyList(), actionLabel = 100f)
        assertTrue(short.fits)
        assertEquals(1f, short.textScale)
    }

    @Test
    fun withoutTheSwitchThePillTakesItsNameAndFitsAt320() {
        val label = 100f
        val wide = homeATopRowLayout(392f, homeAMetrics(392f).scale, emptyList(), actionLabel = label)
        assertEquals(1f, wide.textScale)
        assertEquals(174f, wide.leadWidth, 0.05f)
        assertTrue(wide.fits)
        val narrow = homeATopRowLayout(320f, homeAMetrics(320f).scale, emptyList(), actionLabel = label * 1.3f)
        assertTrue(narrow.fits)
        assertTrue(narrow.leadWidth >= 48f)
        assertTrue(narrow.accountWidth >= 48f)
    }
}
