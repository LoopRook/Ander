/*
 * MetroLoop (Metrolist fork), GPL-3.0.
 * T76/T80: Your shows in style A (Mural): the layout's heights and positions at real phone widths (320, 360, 392 dp) and text
 * sizes (1.0, 1.3, 2.0), the sort icon's box, and the round 15 row's height. The drawing reads the same functions.
 */

package com.metrolist.shared.ui.metroloop.home.a

import com.metrolist.shared.model.PodcastItem
import com.metrolist.shared.settings.HomeShowsLookA
import com.metrolist.shared.settings.HomeShowsOrderB
import com.metrolist.shared.ui.metroloop.home.podcasts.ShowStatus
import com.metrolist.shared.ui.metroloop.home.podcasts.ShowsMetrics
import com.metrolist.shared.ui.metroloop.home.podcasts.YourShowsModel
import com.metrolist.shared.ui.metroloop.home.podcasts.yourShowsModel
import kotlinx.datetime.LocalDate
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class PodcastAShowsListTest {
    private val widths = listOf(320f, 360f, 392f)
    private val fonts = listOf(1.0f, 1.3f, 2.0f)
    private val day = LocalDate(2026, 12, 10)

    private fun news(
        id: String,
        ago: Int = 0,
        name: String = "Show",
    ) = ShowStatus(PodcastItem(id, name, null), 1, 20, false, newestDay = LocalDate.fromEpochDays(day.toEpochDays() - ago))

    private fun part(
        id: String,
        minutes: Int,
        name: String = "Show",
    ) = ShowStatus(PodcastItem(id, name, null), 0, minutes, true)

    private fun plain(
        id: String,
        name: String = "Show",
    ) = ShowStatus(PodcastItem(id, name, null), 0, null, false)

    private fun metrics(
        width: Float,
        font: Float,
    ) = ShowsMetrics(width / 392f, font)

    private fun model(
        statuses: List<ShowStatus>,
        order: HomeShowsOrderB = HomeShowsOrderB.NEW_FIRST,
    ): YourShowsModel = yourShowsModel(statuses, order)

    /** A varied page: three days, two part-played shows and an odd number of chips (a dotted one among them). */
    private fun busy(name: String = "Show"): List<ShowStatus> =
        listOf(
            news("d0a", 0, name),
            news("d0b", 0, name),
            news("d1", 1, name),
            news("d2", 2, name),
            news("late", 5, name),
            part("p1", 21, name),
            part("p2", 9, name),
            plain("c1", name),
            plain("c2", name),
        )

    @Test
    fun theSidewaysRowKeepsItsRound15Height() {
        assertEquals(247f, podcastAShowsHeight(model(listOf(news("a"), plain("b"))), HomeShowsLookA.ROW), 0.01f)
        assertEquals(247f, podcastAShowsHeight(model(listOf(plain("a"), plain("b"))), HomeShowsLookA.ROW), 0.01f)
    }

    @Test
    fun aDayGroupIsALabelDirectlyUnderTheHeadingThenRowsEightyHighWithThreeBetween() {
        val layout = podcastAShowsLayout(model(List(4) { news("n$it") }))
        val label = layout.items[0] as AShowsLabel
        assertEquals(AShowsLabelKind.DAY, label.kind)
        // No 16 above the first label: it starts at the row top (42.8) and has 8 below it.
        assertEquals(42.8f, label.top, 0.01f)
        assertEquals(19.6f, label.height, 0.01f)
        val rows = layout.items.filterIsInstance<AShowsRow>()
        assertEquals(42.8f + 19.6f + 8f, rows[0].top, 0.01f)
        assertEquals(80f, rows[0].height, 0.01f)
        assertEquals(80f + 3f, rows[1].top - rows[0].top, 0.01f)
        assertEquals(42.8f + 19.6f + 8f + 4 * 80f + 3 * 3f, layout.height, 0.01f)
    }

    @Test
    fun theLibraryLabelSitsSixteenBelowTheLastRowAndTheChipsAreAFixedTwoColumnGrid() {
        val layout = podcastAShowsLayout(model(listOf(news("a"), news("b"), plain("c"))))
        val rows = layout.items.filterIsInstance<AShowsRow>()
        val library = layout.items.filterIsInstance<AShowsLabel>().single { it.kind == AShowsLabelKind.LIBRARY }
        assertEquals(rows.last().top + rows.last().height + 16f, library.top, 0.01f)
        val chips = layout.items.filterIsInstance<AShowsChips>().single()
        assertEquals(library.top + library.height + 8f, chips.top, 0.01f)
        assertEquals(1, chips.rows)
        assertEquals(52f, chips.height, 0.01f)
        assertEquals(chips.top + chips.height, layout.height, 0.01f)

        // 1 and 2 chips are one row, 3 are two rows with 8 between, 40 are twenty rows.
        fun chipsHeight(count: Int) =
            (podcastAShowsLayout(model(List(count) { plain("c$it") })).items.single { it is AShowsChips } as AShowsChips).height
        assertEquals(52f, chipsHeight(1), 0.01f)
        assertEquals(52f, chipsHeight(2), 0.01f)
        assertEquals(2 * 52f + 8f, chipsHeight(3), 0.01f)
        assertEquals(20 * 52f + 19 * 8f, chipsHeight(40), 0.01f)
    }

    @Test
    fun withOnlyChipsTheLibraryLabelSitsDirectlyUnderTheHeading() {
        val layout = podcastAShowsLayout(model(List(3) { plain("c$it") }))
        val label = layout.items.first() as AShowsLabel
        assertEquals(AShowsLabelKind.LIBRARY, label.kind)
        assertEquals(42.8f, label.top, 0.01f)
        assertEquals(42.8f + 19.6f + 8f + 2 * 52f + 8f, layout.height, 0.01f)
    }

    @Test
    fun newFirstPutsThePartPlayedLabelAndRowsAfterTheDaysAndTimeLeftPutsRowsFirstWithoutALabel() {
        val statuses = listOf(news("a"), part("p", 10), plain("c"))
        val newFirst = podcastAShowsLayout(model(statuses, HomeShowsOrderB.NEW_FIRST))
        assertEquals(
            listOf(AShowsLabelKind.DAY, AShowsLabelKind.PART, AShowsLabelKind.LIBRARY),
            newFirst.items.filterIsInstance<AShowsLabel>().map { it.kind },
        )
        assertEquals(listOf(false, true), newFirst.items.filterIsInstance<AShowsRow>().map { it.part })
        val timeLeft = podcastAShowsLayout(model(statuses, HomeShowsOrderB.TIME_LEFT))
        // The part-played row is first and starts right at the row top, with no label above it.
        val first = timeLeft.items.first() as AShowsRow
        assertTrue(first.part)
        assertEquals(42.8f, first.top, 0.01f)
        assertEquals(listOf(AShowsLabelKind.DAY, AShowsLabelKind.LIBRARY), timeLeft.items.filterIsInstance<AShowsLabel>().map { it.kind })
        // The same rows and chips; New first has one more label (19.6 high with 8 below it) and its 16 gaps move around.
        assertEquals(timeLeft.height + 19.6f + 8f, newFirst.height, 0.01f)
    }

    @Test
    fun aShowWithNoReadableDateIsAChipNotARowUnderADay() {
        val unknown = ShowStatus(PodcastItem("u", "Show", null), 2, 20, false, newestDay = null)
        val layout = podcastAShowsLayout(model(listOf(unknown)))
        assertTrue(layout.items.filterIsInstance<AShowsRow>().isEmpty())
        assertTrue(layout.items.filterIsInstance<AShowsLabel>().none { it.kind == AShowsLabelKind.DAY })
        val chips =
            layout.items
                .filterIsInstance<AShowsChips>()
                .single()
                .chips
        assertEquals(1, chips.size)
        assertTrue(chips.single().newDot)
    }

    @Test
    fun aRowGrowsWithTheTextSizeAndNothingIsEverUnder48Dp() {
        // 320 wide, text 1.3: two lines of 22 and 15 sp need more than the 80 units the mockup draws.
        assertTrue(podcastAListRowHeight(metrics(320f, 1.3f)) > 80f)
        for (w in widths) {
            for (f in fonts) {
                val m = metrics(w, f)
                assertTrue(podcastAListRowHeight(m) * m.scale >= 48f - 0.01f, "row $w $f")
                assertTrue(podcastAChipHeight(m) * m.scale >= 48f - 0.01f, "chip $w $f")
                assertTrue(podcastASortBox(m).size * m.scale >= 48f - 0.01f, "sort $w $f")
            }
        }
        assertEquals(80f, podcastAListRowHeight(metrics(392f, 1f)), 0.01f)
        assertEquals(52f, podcastAChipHeight(metrics(392f, 1f)), 0.01f)
    }

    @Test
    fun theHeadingScalesWithTheWidthAndNeverGrowsIntoTheRowsUnderIt() {
        assertEquals(22f, podcastAHeadingSp(metrics(392f, 1f)), 0.001f)
        assertEquals(1f, podcastAHeadingFontScale(metrics(392f, 1f)), 0.001f)
        for (w in widths) {
            for (f in fonts) {
                val m = metrics(w, f)
                assertTrue(podcastAHeadingSp(m) >= 12.5f - 0.001f, "sp $w $f")
                assertTrue(podcastAHeadingSp(m) <= 22f + 0.001f, "sp $w $f")
                val drawn = ShowsMetrics(m.scale, podcastAHeadingFontScale(m))
                assertTrue(
                    drawn.lineUnits(PODCAST_A_HEADING_SP, PODCAST_A_HEADING_LINE) <= PODCAST_A_HEADING_MAX_HEIGHT + 0.001f,
                    "heading line $w $f",
                )
                // Never larger than what the phone asked for.
                assertTrue(podcastAHeadingFontScale(m) <= f + 0.001f, "scale $w $f")
            }
        }
        assertTrue(podcastAHeadingSp(metrics(320f, 1f)) < 22f)
    }

    @Test
    fun theRowPlayButtonIsNeverUnder48DpAndTheRowHoldsIt() {
        for (w in widths) {
            for (f in fonts) {
                val m = metrics(w, f)
                assertTrue(podcastAPlaySize(m) * m.scale >= 48f - 0.01f, "play $w $f")
                assertTrue(podcastAListRowHeight(m) >= podcastAPlaySize(m) + 2f * PODCAST_A_LIST_PAD_Y - 0.001f, "row holds play $w $f")
            }
        }
        assertEquals(PODCAST_A_PLAY_SIZE, podcastAPlaySize(metrics(392f, 1f)), 0.01f)
    }

    @Test
    fun heightsAreOnePathItemsNeverOverlapAndTheLastOneEndsTheSlotAtEveryWidthAndTextSize() {
        for (w in widths) {
            for (f in fonts) {
                val m = metrics(w, f)
                val busy = model(busy())
                val layout = podcastAShowsLayout(busy, m)
                // The slot height the page reserves is the layout's own height.
                assertEquals(layout.height, podcastAShowsHeight(busy, HomeShowsLookA.LIST, m), 0.001f, "$w $f")
                var end = 0f
                layout.items.forEach { item ->
                    assertTrue(item.top >= end - 0.001f, "overlap at ${item.top} before $end ($w $f)")
                    assertTrue(item.height > 0f)
                    end = item.top + item.height
                }
                assertEquals(end, layout.height, 0.001f, "$w $f")
                // A label is a line of its text size; a row has room for its two lines of text plus the padding.
                layout.items.filterIsInstance<AShowsLabel>().forEach { assertEquals(podcastALabelHeight(m), it.height, 0.001f) }
                val textNeed =
                    m.lineUnits(PODCAST_A_LIST_NAME_SP, PODCAST_A_LIST_NAME_LINE) +
                        m.lineUnits(PODCAST_A_LIST_FACT_SP, PODCAST_A_LIST_FACT_LINE) +
                        PODCAST_A_LIST_TEXT_GAP + 2 * PODCAST_A_LIST_PAD_Y
                layout.items.filterIsInstance<AShowsRow>().forEach { assertTrue(it.height >= textNeed - 0.001f, "row text $w $f") }
                layout.items.filterIsInstance<AShowsChips>().forEach {
                    assertTrue(it.chipHeight >= m.lineUnits(PODCAST_A_CHIP_SP, 1.4f) + 12f - 0.001f, "chip text $w $f")
                    assertEquals(it.rows * it.chipHeight + (it.rows - 1) * PODCAST_A_CHIP_GAP, it.height, 0.001f)
                }
            }
        }
    }

    @Test
    fun largerTextNeverMakesThePageShorter() {
        for (w in widths) {
            val heights = fonts.map { podcastAShowsLayout(model(busy()), metrics(w, it)).height }
            assertEquals(heights.sorted(), heights, "width $w")
        }
    }

    @Test
    fun namesNeverChangeTheHeight() {
        for (name in listOf("A", "A very long show name that cannot fit a chip at all", "非常に長い番組の名前がここに入ります")) {
            for (w in widths) {
                for (f in fonts) {
                    val m = metrics(w, f)
                    assertEquals(
                        podcastAShowsLayout(model(busy()), m).height,
                        podcastAShowsLayout(model(busy(name)), m).height,
                        0.001f,
                        "$name $w $f",
                    )
                }
            }
        }
    }

    @Test
    fun theSortIconIsAnInvisible48DpBoxWhoseGlyphEndsAtTheHeadingsRightEdgeAndTheHeadingStopsBeforeIt() {
        for (w in widths) {
            for (f in fonts) {
                val m = metrics(w, f)
                val box = podcastASortBox(m)
                // The 26 unit glyph is centred in the box and its right edge is at x 372 (392 less the 20 page padding).
                assertEquals(372f, box.left + (box.size + PODCAST_A_SORT_GLYPH) / 2f, 0.001f, "$w $f")
                // The heading may use the width up to the box, so it can never run under the icon.
                assertEquals(392f - box.left, podcastASortReserve(m), 0.001f)
                assertTrue(box.left > 200f)
                assertTrue(box.size >= PODCAST_A_SORT_BOX - 0.001f)
                // The icon is centred on the heading line as drawn (its text size is capped), not on an uncapped one.
                val drawn = ShowsMetrics(m.scale, podcastAHeadingFontScale(m)).lineUnits(PODCAST_A_HEADING_SP, PODCAST_A_HEADING_LINE)
                assertEquals(drawn / 2f, box.top + box.size / 2f, 0.001f, "$w $f")
            }
        }
        assertEquals(48f, podcastASortBox(metrics(392f, 1f)).size, 0.001f)
        assertEquals(335f, podcastASortBox(metrics(392f, 1f)).left, 0.001f)
    }

    @Test
    fun oneNineteenAndFortyShowsGrowInOrder() {
        val sizes =
            listOf(1, 19, 40).map { count ->
                val shows =
                    List(count) {
                        if (it % 3 ==
                            0
                        ) {
                            news("n$it", it % 5)
                        } else if (it % 3 == 1) {
                            part("p$it", 10 + it)
                        } else {
                            plain("c$it")
                        }
                    }
                podcastAShowsHeight(model(shows), HomeShowsLookA.LIST)
            }
        assertTrue(sizes[0] < sizes[1] && sizes[1] < sizes[2])
    }
}
