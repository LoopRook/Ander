/*
 * MetroLoop (Metrolist fork), GPL-3.0.
 * T51: pure placement, tap rules and title fit for "Three for today".
 */

package com.metrolist.shared.ui.metroloop.home.b

import com.metrolist.shared.model.AlbumItem
import com.metrolist.shared.model.ArtistItem
import com.metrolist.shared.model.PlaylistItem
import com.metrolist.shared.model.SongItem
import com.metrolist.shared.ui.metroloop.home.picks.PickKind
import com.metrolist.shared.ui.metroloop.home.picks.PickReason
import com.metrolist.shared.ui.metroloop.home.picks.TodayPick
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class TodayPanelsTest {
    private val album = AlbumItem(id = "al", title = "Dysmn", thumbnail = null, artists = emptyList())
    private val song = SongItem(id = "s", title = "Feel The Razor", thumbnail = null, artists = emptyList(), album = null)
    private val artist = ArtistItem(id = "ar", title = "North Posse", thumbnail = null)
    private val playlist = PlaylistItem(id = "pl", title = "Mix", thumbnail = null)

    private val nearPick = TodayPick(PickKind.SOMEWHERE_NEAR, album, PickReason.FansAlsoLike("f", "Three 6 Mafia", "Second Window"))
    private val deeperPick = TodayPick(PickKind.GO_DEEPER, album, PickReason.FewSongs("Dysmn", 4))
    private val backPick = TodayPick(PickKind.COME_BACK, song, PickReason.PlayedALot(12))

    @Test
    fun panelsTakeTheMockupPlaces() {
        // Input in PickKind order; output is back-to-front so panel 3 draws over 2 over 1.
        val spots = todayPanels(listOf(deeperPick, nearPick, backPick))
        assertEquals(
            listOf(
                PanelSpot(PickKind.SOMEWHERE_NEAR, 235.4f, 81.1f, 146.3f, 217.5f, -60f, dark = true, titleSp = 24f, picture = 84f),
                PanelSpot(PickKind.GO_DEEPER, 16.0f, 108.9f, 245.5f, 345.7f, 20f, dark = false, titleSp = 52f, picture = 206f),
                PanelSpot(PickKind.COME_BACK, 185.0f, 406.1f, 199.8f, 160.2f, 80f, dark = false, titleSp = 27f, picture = 62f),
            ),
            spots,
        )
    }

    private val picksByKind = mapOf(PickKind.SOMEWHERE_NEAR to nearPick, PickKind.GO_DEEPER to deeperPick, PickKind.COME_BACK to backPick)

    private fun picksOf(vararg kinds: PickKind): List<TodayPick> = kinds.map { picksByKind.getValue(it) }

    /** Every combination of the three kinds, empty set left out. */
    private val everyCombination: List<List<PickKind>> =
        (1..7).map { mask -> PickKind.entries.filterIndexed { i, _ -> mask and (1 shl i) != 0 } }

    @Test
    fun aMissingPickClosesUpInsteadOfLeavingAHole() {
        val full = todayPanels(picksOf(PickKind.SOMEWHERE_NEAR, PickKind.GO_DEEPER, PickKind.COME_BACK))
        assertEquals(590f, todaySceneHeight(picksOf(PickKind.SOMEWHERE_NEAR, PickKind.GO_DEEPER, PickKind.COME_BACK)))
        assertEquals(3, full.size)
        assertTrue(todayPanels(emptyList()).isEmpty())

        // The two the phone had: Come back and Go deeper (no Somewhere near). Go deeper moves up to the first slot's top.
        val two = todayPanels(picksOf(PickKind.COME_BACK, PickKind.GO_DEEPER))
        assertEquals(listOf(PickKind.GO_DEEPER, PickKind.COME_BACK), two.map { it.kind })
        assertEquals(81.1f, two[0].y, 0.01f)
        // Come back keeps the mockup's distance from Go deeper (406.1 - 108.9).
        assertEquals(81.1f + 297.2f, two[1].y, 0.01f)
    }

    @Test
    fun oneTwoOrThreeCardsAreAllFullyVisibleWithNoHole() {
        for (kinds in everyCombination) {
            val spots = todayPanels(picksOf(*kinds.toTypedArray()))
            val height = todaySceneHeight(picksOf(*kinds.toTypedArray()))
            assertEquals(kinds.size, spots.size, "kinds=$kinds")
            for (spot in spots) {
                assertTrue(spot.x >= 0f && spot.x + spot.w <= HOME_B_DESIGN_WIDTH, "kinds=$kinds $spot is off the sides")
                assertTrue(spot.y >= 81.1f - 0.01f && spot.y + spot.h <= height, "kinds=$kinds $spot is off the scene (height $height)")
            }
            // The topmost shown card sits where the first slot is, so the heading has no hole under it.
            assertEquals(81.1f, spots.minOf { it.y }, 0.01f, "kinds=$kinds")
            // Going down the page, each card starts before the one above it ends: no empty band between any two.
            val byTop = spots.sortedBy { it.y }
            byTop.zipWithNext().forEach { (above, below) ->
                assertTrue(below.y <= above.y + above.h, "kinds=$kinds gap between ${above.kind} and ${below.kind}")
            }
            // Nothing is covered whole by a card drawn over it, so no card is hidden (a later card has a higher z).
            for (back in spots) {
                for (front in spots.filter { it.z > back.z }) {
                    val covered =
                        front.x <= back.x && front.y <= back.y &&
                            front.x + front.w >= back.x + back.w && front.y + front.h >= back.y + back.h
                    assertFalse(covered, "kinds=$kinds ${front.kind} hides ${back.kind}")
                    val overlapW = minOf(back.x + back.w, front.x + front.w) - maxOf(back.x, front.x)
                    val overlapH = minOf(back.y + back.h, front.y + front.h) - maxOf(back.y, front.y)
                    if (overlapW > 0f && overlapH > 0f) {
                        assertTrue(overlapH * overlapW <= 0.5f * back.w * back.h, "kinds=$kinds ${front.kind} covers most of ${back.kind}")
                    }
                }
            }
            // The scene ends just under the lowest card, never short of it and never far below it.
            val lowest = spots.maxOf { it.y + it.h }
            assertTrue(height >= lowest && height - lowest <= 24f, "kinds=$kinds height=$height lowest=$lowest")
            assertTrue(height <= 590f, "kinds=$kinds height=$height")
        }
    }

    /** The share of [back]'s square picture (at its bottom right) that [front] lies over. */
    private fun pictureCovered(
        back: PanelSpot,
        front: PanelSpot,
    ): Float {
        val left = back.x + back.w - back.picture
        val top = back.y + back.h - back.picture
        val width = minOf(left + back.picture, front.x + front.w) - maxOf(left, front.x)
        val height = minOf(top + back.picture, front.y + front.h) - maxOf(top, front.y)
        return if (width > 0f && height > 0f) width * height / (back.picture * back.picture) else 0f
    }

    @Test
    fun noPictureIsCoveredMoreThanTheMockupCoversOne() {
        val full = todayPanels(picksOf(PickKind.SOMEWHERE_NEAR, PickKind.GO_DEEPER, PickKind.COME_BACK))
        val mockupWorst =
            full.maxOf { back -> full.filter { it.z > back.z }.maxOfOrNull { pictureCovered(back, it) } ?: 0f }
        // Come back over Go deeper's picture: 76.5 x 48.5 of 206 x 206.
        assertEquals(0.0874f, mockupWorst, 0.0005f)
        for (kinds in everyCombination) {
            val spots = todayPanels(picksOf(*kinds.toTypedArray()))
            for (back in spots) {
                for (front in spots.filter { it.z > back.z }) {
                    val covered = pictureCovered(back, front)
                    assertTrue(covered <= mockupWorst + 0.0005f, "kinds=$kinds ${front.kind} covers $covered of ${back.kind}'s picture")
                }
            }
        }
        // The pair the mockup never draws: Come back sits just over the foot of Somewhere near's panel.
        val pair = todayPanels(picksOf(PickKind.SOMEWHERE_NEAR, PickKind.COME_BACK))
        assertEquals(291.26f, pair[1].y, 0.05f)
    }

    @Test
    fun aMissingKindNeverChangesTheSizeOrSideOfTheOthers() {
        val full = todayPanels(picksOf(PickKind.SOMEWHERE_NEAR, PickKind.GO_DEEPER, PickKind.COME_BACK)).associateBy { it.kind }
        for (kinds in everyCombination) {
            todayPanels(picksOf(*kinds.toTypedArray())).forEach { spot ->
                val original = full.getValue(spot.kind)
                assertEquals(original.copy(y = spot.y), spot, "kinds=$kinds")
            }
        }
    }

    @Test
    fun cardsDrawBackToFrontWhateverOrderTheyArriveIn() {
        for (kinds in everyCombination) {
            val shuffled = kinds.reversed()
            val spots = todayPanels(picksOf(*shuffled.toTypedArray()))
            assertEquals(spots.sortedBy { it.z }, spots, "kinds=$kinds")
        }
    }

    @Test
    fun tapsFollowTheDesignDoc() {
        assertEquals(TodayTap.OPEN_ALBUM, todayTap(TodayPick(PickKind.GO_DEEPER, album, PickReason.FewSongs("Dysmn", 4))))
        assertEquals(
            TodayTap.OPEN_ALBUM,
            todayTap(TodayPick(PickKind.SOMEWHERE_NEAR, album, PickReason.FansAlsoLike("f", "Fav", "Other"))),
        )
        assertEquals(TodayTap.PLAY_SONG, todayTap(TodayPick(PickKind.COME_BACK, song, PickReason.PlayedALot(9))))
        assertEquals(
            TodayTap.PLAY_SONG,
            todayTap(TodayPick(PickKind.SOMEWHERE_NEAR, song, PickReason.FansAlsoLike("f", "Fav", "Other"))),
        )
        assertEquals(TodayTap.OPEN_ARTIST, todayTap(TodayPick(PickKind.SOMEWHERE_NEAR, artist, PickReason.LikedNotRecent)))
        assertEquals(TodayTap.OPEN_PLAYLIST, todayTap(TodayPick(PickKind.COME_BACK, playlist, PickReason.YouTubeForgotten)))
    }

    @Test
    fun panelTitlesFitTheirPanel() {
        val panel1 = todayPanels(listOf(nearPick)).single()
        val innerWidth = panel1.w - 40f - 16f
        val longTitle = "A Very Long Album Name That Keeps Going!"
        assertEquals(40, longTitle.length)

        // Fake measure: two lines at 0.58 * sp per character.
        fun fitsInTwoLines(
            title: String,
            sp: Float,
        ): Boolean = title.length * sp * 0.58f <= innerWidth * 2f

        val longFit = fitPanelTitle(panel1) { sp -> fitsInTwoLines(longTitle, sp) }
        assertEquals(16f, longFit.sp)
        assertTrue(longFit.ellipsize)

        val shortFit = fitPanelTitle(panel1) { sp -> fitsInTwoLines("Hi", sp) }
        assertEquals(24f, shortFit.sp)
        assertFalse(shortFit.ellipsize)
        assertTrue(shortFit.sp <= panel1.titleSp)
    }

    @Test
    fun narrowScreenAtLargeTextDropsTitleToOneLine() {
        val fontScale = 1.3f
        val narrowScale = homeBMetrics(320f).scale
        val panel1 = todayPanels(listOf(nearPick)).single()

        fun fakeMeasure(
            title: String,
            widthDp: Float,
            sp: Float,
            maxLines: Int,
            lineHeightFactor: Float,
        ): TitleMeasure {
            val lineH = sp * lineHeightFactor * fontScale
            val charsPerLine = (widthDp / (sp * fontScale * 0.58f)).toInt().coerceAtLeast(1)
            val neededLines = (title.length + charsPerLine - 1) / charsPerLine
            val drawnLines = neededLines.coerceAtMost(maxLines)
            return TitleMeasure(height = drawnLines * lineH, overflow = neededLines > maxLines)
        }

        // Panel 1 on 320 dp at 1.3x text with a three-line reason: two 16 sp lines would overlap the reason.
        val reasonHeight3 = 11.5f * 1.35f * fontScale * 3f
        val panelAvailable = (panel1.h - panel1.picture - 15f - 9f - 4f) * narrowScale - reasonHeight3
        val panelOneLineFloor = PANEL_TITLE_MIN_SP * 0.92f * fontScale
        val panelWidth = (panel1.w - 40f - 16f) * narrowScale
        val panelFit =
            fitTitleForBudget(panel1.titleSp, PANEL_TITLE_MIN_SP, 1f, PANEL_TITLE_MAX_LINES, panelAvailable, panelOneLineFloor) { sp, max ->
                fakeMeasure("Second Window Extended", panelWidth, sp, max, 0.92f)
            }
        assertEquals(PANEL_TITLE_MIN_SP, panelFit.sp)
        assertEquals(1, panelFit.maxLines)
        assertTrue(panelFit.ellipsize)
        assertTrue(panelFit.maxLines * panelOneLineFloor <= panelAvailable)

        // New-this-week caption on 320 dp at 1.3x text with a two-line reason: drops to one line cleanly.
        val capReasonHeight2 = 11.5f * 1.3f * fontScale * 2f
        val capAvailable = (116f - 14f - 12f - 4f) * narrowScale - capReasonHeight2
        val capOneLineFloor = 16f * 0.98f * fontScale
        val capWidth = (196f - 30f) * narrowScale
        val capFit =
            fitTitleForBudget(25f, 16f, 1f, 2, capAvailable, capOneLineFloor) { sp, max ->
                fakeMeasure("A Very Long Release Title", capWidth, sp, max, 0.98f)
            }
        assertEquals(16f, capFit.sp)
        assertEquals(1, capFit.maxLines)
        assertTrue(capFit.ellipsize)
        assertTrue(capFit.maxLines * capOneLineFloor <= capAvailable)

        // At 392 dp design width with 1.3x text, Panel 1 still has vertical budget for two lines.
        val wideAvailable = (panel1.h - panel1.picture - 15f - 9f - 4f) - reasonHeight3
        val wideFit =
            fitTitleForBudget(panel1.titleSp, PANEL_TITLE_MIN_SP, 1f, PANEL_TITLE_MAX_LINES, wideAvailable, panelOneLineFloor) { sp, max ->
                fakeMeasure("Second Window", panel1.w - 56f, sp, max, 0.92f)
            }
        assertEquals(2, wideFit.maxLines)
        assertTrue(wideFit.maxLines * panelOneLineFloor <= wideAvailable)
    }

    @Test
    fun aBreakInsideAWordCountsAsSplit() {
        assertTrue(splitsAWord("Saltglass", listOf(8)))
        assertFalse(splitsAWord("Glass Weather", listOf(6)))
        assertFalse(splitsAWord("Half-light", listOf(5)))
        assertFalse(splitsAWord("Saltglass", emptyList()))
        assertFalse(splitsAWord("夜に駆ける", listOf(2)))
    }
}
