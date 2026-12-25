// MetroLoop (Metrolist fork), GPL-3.0.
package com.metrolist.shared.ui.metroloop.player

import androidx.compose.ui.unit.dp
import com.metrolist.shared.model.ArtistTiny
import com.metrolist.shared.model.SongItem
import com.metrolist.shared.ui.components.nextQueueIndex
import com.metrolist.shared.viewmodels.PlayerViewModel
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class RestingPosterPlanTest {
    private val rests =
        RestingInputs(
            sidewaysDeck = true,
            switchedOn = true,
            playing = true,
            playerShown = true,
            hasCover = true,
            lyricsOpen = false,
            queueOpen = false,
            menuOpen = false,
            windowFocused = true,
            pictureFillsScreen = false,
            needsSteadyControls = false,
        )

    @Test
    fun anyOneReasonKeepsTheControls() {
        assertTrue(restingAllowed(rests))
        val reasons =
            listOf(
                rests.copy(sidewaysDeck = false),
                rests.copy(switchedOn = false),
                rests.copy(playing = false),
                rests.copy(playerShown = false),
                rests.copy(hasCover = false),
                rests.copy(lyricsOpen = true),
                rests.copy(queueOpen = true),
                rests.copy(menuOpen = true),
                rests.copy(windowFocused = false),
                rests.copy(pictureFillsScreen = true),
                rests.copy(needsSteadyControls = true),
            )
        for (reason in reasons) assertFalse(restingAllowed(reason), "$reason")
    }

    @Test
    fun theTwoTitlesNeverShowTogetherStrongly() {
        assertEquals(1f, restingControlsAlpha(0f))
        assertEquals(0f, restingPosterAlpha(0f))
        assertEquals(0f, restingControlsAlpha(1f))
        assertEquals(1f, restingPosterAlpha(1f))
        for (i in 0..100) assertTrue(minOf(restingControlsAlpha(i / 100f), restingPosterAlpha(i / 100f)) < 0.1f, "$i")
    }

    @Test
    fun thePictureNeverDimsWhileSlateSwapsTheCoverForItsPanel() {
        assertEquals(1f, restingFullBleedAlpha(0f))
        assertEquals(0f, restingFullBleedAlpha(1f))
        for (i in 0..100) {
            val panel = restingPosterAlpha(i / 100f)
            val covered = panel + (1f - panel) * restingFullBleedAlpha(i / 100f)
            assertTrue(covered >= 0.85f, "$covered at $i")
        }
    }

    @Test
    fun itDriftsSlowlyAndNeverFar() {
        assertEquals(0f to 0f, restingDrift(0L))
        var before = restingDrift(0L)
        var reached = 0f
        for (step in 1..720) {
            val now = restingDrift(step * RESTING_DRIFT_STEP_MS)
            assertTrue(abs(now.first) <= RESTING_DRIFT_MAX_DP && abs(now.second) <= RESTING_DRIFT_MAX_DP)
            assertTrue(hypot(now.first - before.first, now.second - before.second) < 0.5f, "a jump at step $step")
            reached = maxOf(reached, abs(now.first))
            before = now
        }
        assertTrue(reached > 4f, "it has to move enough to spare the screen")
    }

    @Test
    fun theDriftingCoverNeverShowsItsEdge() {
        for (art in listOf(320f, 392.7f, 480f)) {
            val overhang = art * (restingArtScale(art) - 1f) / 2f
            assertTrue(overhang >= RESTING_DRIFT_MAX_DP - 0.01f, "$overhang at $art")
        }
    }

    @Test
    fun thePiecesStandAsDrawnOnThePhone() {
        // 850.9 x 392.7 dp with a 37 dp cutout on the cover's side.
        val frame = restingFrame(850.9.dp, 392.7.dp, coverInset = 37.dp, deckInset = 0.dp)
        assertEquals(37f, frame.panelStart.value, 0.1f)
        assertEquals(24f, frame.panelTop.value, 0.1f)
        assertEquals(344.7f, frame.panelSize.value, 0.1f)
        assertEquals(416.7f, frame.textStart.value, 0.1f)
        assertEquals(402.2f, frame.textWidth.value, 0.1f)
        assertEquals(1f, frame.scale)
    }

    @Test
    fun thePiecesNeverMeetInAnyWindow() {
        for (width in 600..1000 step 20) {
            for (height in 320..minOf(590, width - 1) step 15) {
                for ((cover, deck) in listOf(0 to 0, 40 to 0, 0 to 40, 40 to 48)) {
                    val frame = restingFrame(width.dp, height.dp, cover.dp, deck.dp)
                    val at = "$width x $height, $cover and $deck"
                    assertTrue(frame.panelStart + frame.panelSize <= frame.textStart, at)
                    assertTrue(frame.panelSize >= 200.dp, at)
                    // The least is 159.2 dp: 600 wide with a cutout on one side and a button bar on the other.
                    assertTrue(frame.textWidth >= 155.dp, "${frame.textWidth} at $at")
                    assertTrue(frame.textStart + frame.textWidth <= width.dp, at)
                }
            }
        }
    }

    @Test
    fun theTimeLeftAgreesWithTheDecksTwoTimes() {
        assertEquals(69L, restingSecondsLeft(durationMs = 243_400L, positionMs = 174_900L)) // 2:54 of 4:03
        assertEquals(0L, restingSecondsLeft(durationMs = 1_000L, positionMs = 5_000L))
        assertNull(restingSecondsLeft(durationMs = 0L, positionMs = 5_000L))
    }

    @Test
    fun aTitleBreaksBetweenWordsOnly() {
        assertTrue(breaksAWord("Harbour", 4))
        assertFalse(breaksAWord("Harbour lights", 8))
        assertFalse(breaksAWord("Well-known", 5))
        assertFalse(breaksAWord("Harbour", 7), "the end of the title")
        for (title in listOf("夜の船", "ทะเลกลางคืน", "ທະເລກາງຄືນ", "သင်္ဘောညပင်လယ်", "សមុទ្រពេលយប់")) {
            for (end in 1 until title.length) assertFalse(breaksAWord(title, end), "$title is written without spaces")
        }
        assertTrue(breaksAWord("Гавань", 3), "Russian has spaces")
    }

    private fun state(
        index: Int,
        repeat: Int = 0,
        canSkip: Boolean = true,
        more: Boolean = false,
    ) = PlayerViewModel.PlayerUiState(
        queueItems = listOf("One", "Two", "Three").map { PlayerViewModel.QueueItemUiModel(it, it, "Band", null, null) },
        currentQueueIndex = index,
        repeatMode = repeat,
        canSkipNext = canSkip,
        hasQueueContinuation = more,
    )

    private fun next(
        state: PlayerViewModel.PlayerUiState,
        guest: Boolean = false,
    ) = nextUp(state, state.nextQueueIndex(), guest)?.title

    @Test
    fun theNextLineSaysOnlyWhatIsTrue() {
        assertEquals("Two", next(state(0)))
        assertNull(next(state(2, canSkip = false)), "the last song")
        assertEquals("One", next(state(2, repeat = 2)), "repeating the queue")
        assertNull(next(state(2, more = true)), "a radio whose rest is not loaded")
        assertNull(next(state(0, repeat = 1)), "this song repeats")
        assertNull(next(state(0), guest = true), "the host picks")
        assertNull(next(state(-1)), "nothing plays")
    }

    @Test
    fun afterARestartTheNextLineReadsTheSavedQueue() {
        // As the phone has it until the player has loaded: a song on show, the skip button on, no queue of the player's.
        val fresh = PlayerViewModel.PlayerUiState(canSkipNext = true)
        val saved = listOf("One", "Two", "Three").map { SongItem(it, it, null, listOf(ArtistTiny(null, "Band")), null) }

        fun saved(
            index: Int,
            repeat: Int = 0,
        ) = fresh.copy(repeatMode = repeat).withSavedQueue(saved, index)
        assertNull(next(fresh), "nothing known")
        assertEquals("Two", next(saved(0)))
        assertEquals("Band", saved(0).queueItems[1].artists)
        assertEquals("One", next(saved(2, repeat = 2)), "repeating the queue")
        assertNull(next(saved(2)), "the last song")
        assertNull(next(saved(0, repeat = 1)), "this song repeats")
        assertNull(next(fresh.copy(repeatMode = 2).withSavedQueue(saved.take(1), 0)), "a queue of one")
        assertNull(next(saved(0), guest = true), "the host picks")
        assertEquals("Three", next(state(1).withSavedQueue(saved, 0)), "the player's own queue wins")
    }
}
