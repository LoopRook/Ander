/*
 * MetroLoop (Metrolist fork), GPL-3.0.
 * T76/T80: Your shows in style B (Slate): day scenes, part-played scenes and the one flat Library panel, measured at real
 * phone widths (320, 360, 392 dp) and text sizes (1.0, 1.3, 2.0). The drawing reads the same functions for every size.
 */

package com.metrolist.shared.ui.metroloop.home.b

import com.metrolist.shared.model.PodcastItem
import com.metrolist.shared.ui.metroloop.home.podcasts.ShowChip
import com.metrolist.shared.ui.metroloop.home.podcasts.ShowStatus
import com.metrolist.shared.ui.metroloop.home.podcasts.ShowsDayGroup
import com.metrolist.shared.ui.metroloop.home.podcasts.ShowsMetrics
import com.metrolist.shared.ui.metroloop.home.podcasts.YourShowsModel
import kotlinx.datetime.LocalDate
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class PodcastShowsLayoutTest {
    private val widths = listOf(320f, 360f, 392f)
    private val fonts = listOf(1.0f, 1.3f, 2.0f)
    private val day = LocalDate(2026, 12, 10)

    private fun status(
        id: String,
        name: String = "Show",
        part: Boolean = false,
        news: Int = if (part) 0 else 1,
    ) = ShowStatus(PodcastItem(id, name, null), news, 20, part, newestDay = day)

    private fun shows(
        count: Int,
        prefix: String,
        name: String = "Show",
        part: Boolean = false,
    ) = List(count) { status("$prefix$it", name, part) }

    private fun chips(
        count: Int,
        name: String = "Show",
    ) = List(count) { ShowChip(status("c$it", name, news = 0), newDot = it % 2 == 0) }

    private fun model(
        leading: Int = 0,
        days: List<Int> = emptyList(),
        trailing: Int = 0,
        chips: Int = 0,
        name: String = "Show",
    ) = YourShowsModel(
        leading = shows(leading, "l", name, true),
        groups = days.mapIndexed { i, n -> ShowsDayGroup(LocalDate.fromEpochDays(day.toEpochDays() - i), shows(n, "d$i-", name)) },
        trailing = shows(trailing, "t", name, true),
        chips = chips(chips, name),
    )

    private fun metrics(
        width: Float,
        font: Float,
    ) = ShowsMetrics(width / 392f, font)

    private fun rows(scenes: List<ShowsScene>) = scenes.filterIsInstance<ShowsScene.Rows>()

    @Test
    fun noShowsHaveNoPart() {
        assertNull(podcastShowsHeight(YourShowsModel()))
        assertTrue(podcastShowsScenes(YourShowsModel()).isEmpty())
    }

    @Test
    fun aDayIsOneSceneOfRowsAtX88WithItsNumberAndTheNextDayFollowsIt() {
        val scenes = podcastShowsScenes(model(days = listOf(2, 1, 1)))
        val days = rows(scenes)
        assertEquals(3, days.size)
        assertTrue(days.all { it.kind == ShowsRowsKind.DAY && it.numbered && !it.labelled })
        assertEquals(listOf(88f, 88f, 88f), days.map { it.left })
        assertEquals(listOf(284f, 284f, 284f), days.map { it.width })
        assertEquals(listOf(day.toEpochDays(), day.toEpochDays() - 1, day.toEpochDays() - 2), days.map { it.day!!.toEpochDays() })
        // A scene is its rows at step 84 (72 and a gap of 12) plus 16; the first row is 4 under the scene's top.
        assertEquals(listOf(2 * 84f + 16f, 84f + 16f, 84f + 16f), days.map { it.height })
        assertEquals(listOf(80f, 80f + 184f, 80f + 184f + 100f), days.map { it.top })
        assertEquals(4f, days[0].firstRowTop)
        assertEquals(72f, days[0].rowHeight)
        assertEquals(84f, days[0].step)
        assertEquals(80f + 184f + 100f + 100f, podcastShowsHeight(model(days = listOf(2, 1, 1))))
    }

    @Test
    fun partPlayedRowsAreFullWidthAndTheTrailingOnesCarryTheirLabelOnlyOnTheFirstScene() {
        val scenes = rows(podcastShowsScenes(model(trailing = 19)))
        assertEquals(listOf(8, 8, 3), scenes.map { it.shows.size })
        assertEquals(listOf(true, false, false), scenes.map { it.labelled })
        assertTrue(scenes.all { it.kind == ShowsRowsKind.TRAILING && it.left == 20f && it.width == 352f })
        // The label takes 10 + its line (17.5) + 6; the first row follows it and the 4.
        assertEquals(33.5f, scenes[0].labelBlock, 0.001f)
        assertEquals(33.5f + 4f, scenes[0].firstRowTop, 0.001f)
        assertEquals(0f, scenes[1].labelBlock)
        assertEquals(33.5f + 8 * 84f + 16f, scenes[0].height, 0.001f)
        assertEquals(8 * 84f + 16f, scenes[1].height, 0.001f)
        assertEquals(3 * 84f + 16f, scenes[2].height, 0.001f)
    }

    @Test
    fun timeLeftRowsComeFirstWithoutALabelAndThenTheDays() {
        val scenes = rows(podcastShowsScenes(model(leading = 2, days = listOf(1), trailing = 0)))
        assertEquals(listOf(ShowsRowsKind.LEADING, ShowsRowsKind.DAY), scenes.map { it.kind })
        assertTrue(scenes.none { it.labelled })
        assertEquals(80f, scenes[0].top)
        assertEquals(80f + 2 * 84f + 16f, scenes[1].top)
    }

    @Test
    fun aDayWithMoreThanEightRowsIsCutIntoScenesAndOnlyTheFirstDrawsTheNumber() {
        val scenes = rows(podcastShowsScenes(model(days = listOf(9))))
        assertEquals(listOf(8, 1), scenes.map { it.shows.size })
        assertEquals(listOf(true, false), scenes.map { it.numbered })
    }

    @Test
    fun theLibraryPanelIsAlwaysOneFlatSceneLastWhateverTheCount() {
        for (rowKinds in listOf(
            model(),
            model(leading = 3),
            model(days = listOf(2, 1)),
            model(trailing = 9),
            model(leading = 1, days = listOf(1), trailing = 0),
        )) {
            for (count in listOf(1, 2, 3, 7, 19, 40)) {
                val m = rowKinds.copy(chips = chips(count))
                val scenes = podcastShowsScenes(m)
                assertEquals(1, scenes.count { it is ShowsScene.Chips }, "count $count")
                assertTrue(scenes.last() is ShowsScene.Chips)
            }
        }
        assertEquals(0, podcastShowsScenes(model(days = listOf(2))).count { it is ShowsScene.Chips })
    }

    @Test
    fun theLibraryPanelHasTheExactHeightOfItsTitleAndChipRowsAndTheOddChipIsInTheLastRow() {
        // Normal width and text: 12 above, the 17.5 title, 4 under it, chip rows of 48 with 8 between, 14 below.
        fun panel(count: Int) = podcastShowsScenes(model(chips = count)).single() as ShowsScene.Chips
        assertEquals(12f + 17.5f + 4f + 48f + 14f, panel(1).panelHeight, 0.01f)
        assertEquals(12f + 17.5f + 4f + 48f + 14f, panel(2).panelHeight, 0.01f)
        assertEquals(12f + 17.5f + 4f + 2 * 48f + 8f + 14f, panel(3).panelHeight, 0.01f)
        assertEquals(12f + 17.5f + 4f + 20 * 48f + 19 * 8f + 14f, panel(40).panelHeight, 0.01f)
        assertEquals(2, panel(3).rows)
        assertEquals(6f + panel(3).panelHeight + 32f, panel(3).height, 0.01f)
        assertEquals(80f, panel(3).top)
        // The panel's own numbers are the leftover fix: 4 under the title and 14 at the bottom.
        assertEquals(4f, SHOWS_CAUGHT_TITLE_GAP)
        assertEquals(14f, SHOWS_CAUGHT_PAD_BOTTOM)
        assertEquals(showsChipPanelHeight(3), panel(3).panelHeight, 0.001f)
    }

    @Test
    fun rowsAndChipsAreNeverUnder48DpAtAnyWidthOrTextSize() {
        for (w in widths) {
            for (f in fonts) {
                val m = metrics(w, f)
                assertTrue(showsRowHeight(m) * m.scale >= 48f - 0.01f, "row $w $f")
                assertTrue(showsSuggestedRowHeight(m) * m.scale >= 48f - 0.01f, "suggested $w $f")
                assertTrue(showsChipHeight(m) * m.scale >= 48f - 0.01f, "chip $w $f")
                assertTrue(showsSortBox(m).size * m.scale >= 48f - 0.01f, "sort $w $f")
            }
        }
        assertEquals(72f, showsRowHeight(metrics(392f, 1f)), 0.01f)
        assertEquals(56f, showsSuggestedRowHeight(metrics(392f, 1f)), 0.01f)
        assertEquals(48f, showsChipHeight(metrics(392f, 1f)), 0.01f)
    }

    @Test
    fun theDayNumberAtItsSmallestSizeFitsItsColumnAtEveryWidthAndTextSizeUpToDouble() {
        for (w in widths) {
            for (f in listOf(1.0f, 1.3f, 1.5f, 2.0f)) {
                val m = metrics(w, f)
                assertTrue(
                    showsDayNumberSmallestDp(m) <= showsDayNumberColumnDp(m) + 0.001f,
                    "two digits need ${showsDayNumberSmallestDp(m)} dp of ${showsDayNumberColumnDp(m)} dp at $w $f",
                )
            }
        }
        // The old smallest size (26 sp) did not fit at 320 and text size 2.
        val old = 2f * SHOWS_DIGIT_MAX_EM * metrics(320f, 2f).sp(26f) * 2f
        assertTrue(old > showsDayNumberColumnDp(metrics(320f, 2f)))
        // The column never reaches the rows beside it.
        assertTrue(SHOWS_DAY_NUMBER_LEFT + SHOWS_DAY_NUMBER_WIDTH <= SHOWS_DAY_ROW_LEFT)
    }

    @Test
    fun thePlayButtonIsNeverUnder48DpAndTheRowHoldsIt() {
        for (w in widths) {
            for (f in fonts) {
                val m = metrics(w, f)
                assertTrue(showsPlaySize(m) * m.scale >= 48f - 0.01f, "play $w $f")
                assertTrue(showsRowHeight(m) >= showsPlaySize(m) + 2 * SHOWS_ROW_PAD_Y - 0.001f, "row holds play $w $f")
            }
        }
        assertEquals(SHOWS_PLAY_SIZE, showsPlaySize(metrics(392f, 1f)), 0.01f)
    }

    @Test
    fun everyScenesRowsAndTextFitInsideTheHeightTheLayoutGivesThem() {
        val busy = model(leading = 2, days = listOf(3, 2, 1), trailing = 3, chips = 7)
        for (w in widths) {
            for (f in fonts) {
                val m = metrics(w, f)
                val scenes = podcastShowsScenes(busy, m)
                var end = PODCAST_LIST_ROWS_TOP
                scenes.forEach { scene ->
                    assertEquals(end, scene.top, 0.001f, "scenes touch, no gaps or overlap ($w $f)")
                    end = scene.top + scene.height
                    when (scene) {
                        is ShowsScene.Rows -> {
                            // The rows (and the gaps between them) end before the scene does.
                            val last = scene.firstRowTop + (scene.shows.size - 1) * scene.step + scene.rowHeight
                            assertTrue(last <= scene.height + 0.001f, "rows inside scene $w $f")
                            // A row has room for its two lines of text and the play button.
                            val text =
                                m.lineUnits(SHOWS_NAME_SP, SHOWS_NAME_LINE) + m.lineUnits(SHOWS_FACT_SP, SHOWS_FACT_LINE) + SHOWS_FACT_GAP
                            assertTrue(scene.rowHeight >= text + 2 * SHOWS_ROW_PAD_Y - 0.001f, "row text $w $f")
                            assertTrue(scene.rowHeight >= SHOWS_PLAY_SIZE + 2 * SHOWS_ROW_PAD_Y - 0.001f, "row button $w $f")
                            if (scene.labelled) assertTrue(scene.firstRowTop >= showsLabelBlock(m) + SHOWS_FIRST_ROW_TOP - 0.001f)
                        }

                        is ShowsScene.Chips -> {
                            // Title, gap and the chip rows end 14 before the panel does, and the panel is inside its scene.
                            val used =
                                SHOWS_CAUGHT_PAD_TOP + scene.titleHeight + SHOWS_CAUGHT_TITLE_GAP +
                                    scene.rows * scene.chipHeight + (scene.rows - 1) * SHOWS_CHIP_GAP
                            assertEquals(scene.panelHeight, used + SHOWS_CAUGHT_PAD_BOTTOM, 0.001f, "panel $w $f")
                            assertTrue(SHOWS_CAUGHT_PANEL_TOP + scene.panelHeight <= scene.height + 0.001f)
                            assertTrue(scene.chipHeight >= m.lineUnits(SHOWS_CHIP_SP, 1.4f) + 12f - 0.001f, "chip text $w $f")
                            assertTrue(scene.titleHeight >= m.lineUnits(SHOWS_TITLE_SP, 1.4f) - 0.001f)
                        }
                    }
                }
                assertEquals(end, podcastShowsHeight(busy, m)!!, 0.001f, "$w $f")
            }
        }
    }

    @Test
    fun largerTextNeverMakesThePartShorterAndNamesNeverChangeIt() {
        for (w in widths) {
            val heights =
                fonts.map {
                    podcastShowsHeight(
                        model(leading = 2, days = listOf(3, 2, 1), trailing = 3, chips = 7),
                        metrics(w, it),
                    )!!
                }
            assertEquals(heights.sorted(), heights, "width $w")
            assertTrue(heights.last() > heights.first(), "width $w")
        }
        for (name in listOf("A", "A very long show name that cannot fit a chip at all", "非常に長い番組の名前がここに入ります")) {
            for (w in widths) {
                for (f in fonts) {
                    val m = metrics(w, f)
                    val a = model(leading = 1, days = listOf(2, 1), trailing = 2, chips = 5)
                    val b = model(leading = 1, days = listOf(2, 1), trailing = 2, chips = 5, name = name)
                    assertEquals(podcastShowsHeight(a, m), podcastShowsHeight(b, m), "$name $w $f")
                }
            }
        }
    }

    @Test
    fun theSuggestedShowsKeepTheirSlimRowsInScenesOfAtMostEight() {
        val scenes = podcastSuggestedScenes(19)
        assertEquals(3, scenes.size)
        assertEquals(listOf(8 * 64f + 16f, 8 * 64f + 16f, 3 * 64f + 16f), scenes.map { it.height })
        assertEquals(56f, scenes[0].rowHeight)
        assertEquals(64f, scenes[0].step)
        assertEquals(80f, scenes[0].top)
        assertEquals(80f + 528f, scenes[1].top)
        assertEquals(1, podcastSuggestedScenes(8).size)
        assertEquals(2, podcastSuggestedScenes(9).size)
        assertTrue(podcastSuggestedScenes(0).isEmpty())
        assertEquals(podcastSuggestedScenes(5).last().let { it.top + it.height }, podcastSuggestedHeight(5))
        assertNull(podcastSuggestedHeight(0))
    }

    @Test
    fun aHeldSlotNeverDrawsHalfAScene() {
        val scenes = podcastShowsScenes(model(days = listOf(8, 8, 3), chips = 4))
        val firstEnd = scenes[0].top + scenes[0].height
        assertEquals(listOf(scenes[0]), showsScenesThatFit(scenes, firstEnd + 10f))
        assertEquals(scenes, showsScenesThatFit(scenes, scenes.last().top + scenes.last().height))
        assertTrue(showsScenesThatFit(scenes, firstEnd - 1f).isEmpty())
    }

    @Test
    fun rowsFloatAtTheMockupsDepthsAndRepeatEverySix() {
        assertEquals(listOf(0f, 10f, 4f, 12f, 2f, 8f, 0f, 10f), (0 until 8).map { showsRowDepth(it) })
    }

    @Test
    fun theFlatSceneTiltsAQuarterAsMuchAndNotAtAllWithAnimationsOff() {
        for (scroll in listOf(0f, 300f, 900f)) {
            val full = sceneTiltX(1200f, 240f, scroll, true)
            assertEquals(full * 0.25f, flatSceneTilt(1200f, 240f, scroll, true), 0.0001f)
        }
        assertEquals(0f, flatSceneTilt(1200f, 240f, 100f, false))
    }

    @Test
    fun theSortIconIsA48DpBoxWhoseGlyphEndsAtThePanelsRightEdgeAndTheHeadingStopsBeforeIt() {
        for (w in widths) {
            for (f in fonts) {
                val m = metrics(w, f)
                val box = showsSortBox(m)
                // The glyph is centred in the box; its right edge is x 372, the panels' right edge (20 + 352).
                assertEquals(SHOWS_PANEL_LEFT + SHOWS_PANEL_WIDTH, box.left + (box.size + SHOWS_SORT_GLYPH) / 2f, 0.001f, "$w $f")
                // The box is centred on the heading line.
                assertEquals(PODCAST_LIST_HEADING_TOP + PODCAST_HEADING_LINE / 2f, box.top + box.size / 2f, 0.001f)
                // The heading ends where the box starts: its width plus the reserve and both side margins is the phone's width.
                assertEquals(box.left, showsHeadingEnd(m), 0.001f)
                assertEquals(392f - 20f - box.left, showsHeadingReserve(m), 0.001f)
                assertTrue(showsHeadingReserve(m) >= 20f + 0f, "the reserve leaves the icon its room $w $f")
            }
        }
        assertEquals(48f, showsSortBox(metrics(392f, 1f)).size, 0.001f)
        assertEquals(335f, showsSortBox(metrics(392f, 1f)).left, 0.001f)
    }
}
