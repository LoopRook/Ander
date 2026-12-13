/*
 * MetroLoop (Metrolist fork), GPL-3.0.
 * T63: style A's podcast side against the measurements (research/style-a-measurements.md sections 5 and 10). Names here
 * are invented.
 */

package com.metrolist.shared.ui.metroloop.home.a

import androidx.compose.ui.graphics.Color
import com.metrolist.shared.model.ArtistTiny
import com.metrolist.shared.model.PodcastItem
import com.metrolist.shared.model.SongItem
import com.metrolist.shared.settings.HomeAPodcasts
import com.metrolist.shared.settings.HomeShowsLookA
import com.metrolist.shared.ui.metroloop.home.podcasts.DayGroup
import com.metrolist.shared.ui.metroloop.home.podcasts.Episode
import com.metrolist.shared.ui.metroloop.home.podcasts.PodcastHomeState
import com.metrolist.shared.ui.metroloop.home.podcasts.leftMs
import com.metrolist.shared.ui.theme.contrastRatio
import kotlinx.datetime.LocalDate
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class PodcastALayoutTest {
    private fun episode(
        id: String,
        showId: String = "show",
        positionMs: Long? = 10 * 60_000L,
        lengthMs: Long? = 40 * 60_000L,
    ) = Episode(
        song =
            SongItem(
                id = id,
                title = "Episode $id",
                thumbnail = null,
                artists = listOf(ArtistTiny(null, "Invented Show")),
                album = null,
            ),
        showId = showId,
        lengthMs = lengthMs,
        positionMs = positionMs,
        lastPlayed = 1L,
    )

    private val day = LocalDate(2026, 12, 10)

    private fun state() =
        PodcastHomeState(
            carryOn = listOf(episode("a"), episode("b"), episode("c")),
            newEpisodes =
                listOf(
                    DayGroup(day, listOf(episode("n1", showId = "s1"), episode("n2", showId = "s1"))),
                    DayGroup(LocalDate(2026, 12, 9), listOf(episode("n3", showId = "s2"))),
                ),
            shows =
                listOf(
                    PodcastItem(id = "s1", title = "One", thumbnail = null) to null,
                    PodcastItem(id = "s2", title = "Two", thumbnail = null) to null,
                ),
            saved = listOf(episode("saved")),
        )

    @Test
    fun theCarryTitleKeepsClearOfThePlayButton() {
        val titleEnd = PODCAST_A_CARRY_PAD + podcastACarryTitleWidth()
        assertTrue(titleEnd < podcastACarryPlayX())
        // 368 - 2 * 22 - 78 = 246 wide, ending at 268, before the button's 284.
        assertEquals(246f, podcastACarryTitleWidth())
        assertEquals(284f, podcastACarryPlayX())
        // The button sits inside the text block: its right edge is 22 from the card's edge.
        assertEquals(PODCAST_A_CARRY_WIDTH - PODCAST_A_CARRY_PAD, podcastACarryPlayX() + PODCAST_A_CARRY_PLAY)
    }

    @Test
    fun minutesAreTimeLeftOnceStartedAndTheFullLengthBefore() {
        val started = podcastAMinutes(episode("a", positionMs = 10 * 60_000L, lengthMs = 40 * 60_000L))
        assertEquals(PodcastAMinutes(30, left = true), started)
        val unstarted = podcastAMinutes(episode("a", positionMs = null, lengthMs = 40 * 60_000L))
        assertEquals(PodcastAMinutes(40, left = false), unstarted)
        assertNull(podcastAMinutes(episode("a", positionMs = null, lengthMs = null)))
        assertNull(podcastAMinutes(episode("a", positionMs = 5 * 60_000L, lengthMs = null)))
    }

    @Test
    fun aLightCoverIsDarkenedUntilWhiteTextReadsOnThePanel() {
        // A pale yellow cover mixed 78/22 would leave white text at about 2:1; the walk darkens it past 4.5:1.
        val lightPanel = podcastAPanelColor(Color(0xFFF0E696))
        assertTrue(contrastRatio(Color.White, lightPanel) >= 4.5)
        // A dark cover already reads, so the mix is what the measurement says.
        val darkPanel = podcastAPanelColor(Color(0xFF5E6A7F))
        assertTrue(contrastRatio(Color.White, darkPanel) >= 4.5)
    }

    @Test
    fun newSlabsAreCappedNewestFirst() {
        val many = PodcastHomeState(newEpisodes = listOf(DayGroup(day, List(30) { episode("n$it") })))
        val slabs = podcastASlabs(many)
        assertEquals(PODCAST_A_NEW_MAX, slabs.size)
        val first = slabs.first()
        val last = slabs.last()
        assertEquals("n0", first.episode.song.id)
        assertEquals("n${PODCAST_A_NEW_MAX - 1}", last.episode.song.id)
    }

    @Test
    fun theHowLongPanelIsOneHeightForEveryChoiceAndTheEmptyState() {
        // The panel height is a layout constant: 15, 30, 60+, "nothing fits", a long title and 1.3x text all get it.
        assertEquals(
            PODCAST_A_PANEL_HEIGHT,
            2 * PODCAST_A_PANEL_PAD + PODCAST_A_FIT_HEIGHT + PODCAST_A_PANEL_GAP + PODCAST_A_RESULT_HEIGHT,
        )
        // The result row reserves the progress bar row, empty for an unstarted episode, so nothing below moves.
        assertTrue(PODCAST_A_RESULT_BAR_GAP + PODCAST_A_RESULT_BAR_HEIGHT <= PODCAST_A_RESULT_HEIGHT)
        assertEquals(214f, PODCAST_A_PANEL_HEIGHT)
        assertEquals(78f, PODCAST_A_RESULT_HEIGHT)
    }

    @Test
    fun theHowLongTitleSitsBetweenItsCoverAndPlayButton() {
        val titleLeft = PODCAST_A_PANEL_PAD + PODCAST_A_RESULT_COVER + PODCAST_A_RESULT_GAP
        val titleEnd = titleLeft + podcastAHowLongTitleWidth()
        assertTrue(titleEnd < podcastAHowLongPlayX())
        // 368 - 2 * 20 - 78 - 14 - 54 - 14 = 168 wide.
        assertEquals(168f, podcastAHowLongTitleWidth())
        assertEquals(294f, podcastAHowLongPlayX())
    }

    @Test
    fun newSlabsKeepEveryEpisodeInDayOrder() {
        val slabs = podcastASlabs(state())
        assertEquals(listOf("n1", "n2", "n3"), slabs.map { it.episode.song.id })
        assertEquals(listOf(day, day, LocalDate(2026, 12, 9)), slabs.map { it.day })
        assertTrue(podcastASlabs(PodcastHomeState()).isEmpty())
    }

    @Test
    fun slabsAndCaptionsMoveAtTheMockupsTwoSpeeds() {
        // At rest the captions sit 0, 46, 92 and 138 right of their slab; the pictures 0, -20, -40 and -60.
        assertEquals(listOf(0f, 46f, 92f, 138f), List(4) { podcastASlabCaptionOffset(it, 0f) })
        assertEquals(listOf(0f, -20f, -40f, -60f), List(4) { podcastASlabPictureOffset(it, 0f) })
        // Half way to the next slab.
        assertEquals(listOf(-23f, 23f, 69f, 115f), List(4) { podcastASlabCaptionOffset(it, 0.5f) })
        assertEquals(listOf(10f, -10f, -30f, -50f), List(4) { podcastASlabPictureOffset(it, 0.5f) })
    }

    @Test
    fun giantWordsLineUpAtEachStep() {
        val starts = listOf(0f, 300f, 700f)
        assertEquals(0f, podcastAWordOffset(starts, 0f))
        assertEquals(150f, podcastAWordOffset(starts, 0.5f), 0.01f)
        assertEquals(300f, podcastAWordOffset(starts, 1f), 0.01f)
        assertEquals(500f, podcastAWordOffset(starts, 1.5f), 0.01f)
        // The last word is reached, and never past it.
        assertEquals(700f, podcastAWordOffset(starts, 2.5f), 1f)
        assertEquals(0f, podcastAWordOffset(emptyList(), 1f))
        assertEquals(0f, podcastAWordOffset(listOf(0f), 1f))
    }

    @Test
    fun theStepFollowsTheStripsScrollInItsOwnWidths() {
        assertEquals(0f, podcastASlabStep(0f, 338f))
        assertEquals(1f, podcastASlabStep(338f, 338f), 0.01f)
        assertEquals(0.5f, podcastASlabStep(169f, 338f), 0.01f)
        assertEquals(0f, podcastASlabStep(169f, 0f))
    }

    @Test
    fun oneNewBadgeOnlyForShowsWithANewEpisode() {
        assertEquals(2, podcastAShowNewCount(state(), "s1"))
        assertEquals(1, podcastAShowNewCount(state(), "s2"))
        assertNull(podcastAShowNewCount(state(), "s3"))
        assertNull(podcastAShowNewCount(PodcastHomeState(), "s1"))
    }

    @Test
    fun heardShareClampsAndHandlesAnUnknownLength() {
        assertEquals(0.25f, podcastAHeardShare(episode("a", positionMs = 10 * 60_000L, lengthMs = 40 * 60_000L)))
        assertEquals(0f, podcastAHeardShare(episode("a", positionMs = null)))
        assertEquals(0f, podcastAHeardShare(episode("a", lengthMs = null, positionMs = 10L)))
        assertEquals(1f, podcastAHeardShare(episode("a", lengthMs = 100L, positionMs = 250L)))
        assertEquals(0f, podcastAHeardShare(episode("a", lengthMs = 0L, positionMs = 0L)))
    }

    @Test
    fun aSwapResolvesTheCurrentEpisodeSoTimeLeftIsNeverStale() {
        val before = listOf(episode("a", positionMs = 10 * 60_000L), episode("b"), episode("c"))
        val order = listOf("b", "a", "c")
        assertEquals("b", podcastACarryShown(before, order).first().song.id)
        // The owner listened for 15 more minutes: the card shows the fresh episode, not the remembered one.
        val after = listOf(episode("a", positionMs = 25 * 60_000L), episode("b"), episode("c"))
        val shown = podcastACarryShown(after, order)
        assertEquals("b", shown.first().song.id)
        assertEquals(15 * 60_000L, shown[1].leftMs)
        // A different set of unfinished episodes drops the old order.
        val other = listOf(episode("x"), episode("y"), episode("z"))
        assertEquals(listOf("x", "y", "z"), podcastACarryShown(other, order).map { it.song.id })
        assertEquals(listOf("a", "c"), podcastAAlsoRow(before, order).map { it.song.id })
    }

    @Test
    fun podcastSectionsLeaveRoomForEachPart() {
        for (placement in HomeAPodcasts.entries) {
            val sections = homeAPodcastSections(state(), placement, HomeShowsLookA.ROW).associateBy { it.part }
            assertTrue(sections.getValue(HomeAPodcastPart.TITLE).height >= 62.7f)
            assertTrue(sections.getValue(HomeAPodcastPart.CARRY_ON).height >= PODCAST_A_CARRY_HEIGHT)
            assertTrue(
                sections.getValue(HomeAPodcastPart.ALSO).height >=
                    HOME_A_HEADING_HEIGHT + HOME_A_HEADING_GAP + PODCAST_A_ALSO_ROW_HEIGHT,
            )
            assertTrue(
                sections.getValue(HomeAPodcastPart.HOW_LONG).height >=
                    HOME_A_HEADING_HEIGHT + HOME_A_HEADING_GAP + PODCAST_A_PANEL_HEIGHT,
            )
            assertEquals(500f, sections.getValue(HomeAPodcastPart.NEW).height)
            assertTrue(
                sections.getValue(HomeAPodcastPart.SHOWS).height >=
                    HOME_A_HEADING_HEIGHT + HOME_A_HEADING_GAP + PODCAST_A_SHOWS_ROW_HEIGHT,
            )
        }
    }
}
