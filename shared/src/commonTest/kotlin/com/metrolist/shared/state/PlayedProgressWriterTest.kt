/*
 * MetroLoop (Metrolist fork), GPL-3.0.
 * T80: marking an episode played from the home page and taking it back. Covers the one queue (an Undo always lands after
 * its mark), the position Undo gives back (read at the moment of the mark, null stays null) and the player's own
 * checkpoint writer, which must not bring a marked episode back. Names are invented.
 */

package com.metrolist.shared.state

import com.metrolist.shared.model.SongItem
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.seconds
import kotlin.time.TestTimeSource

class PlayedProgressWriterTest {
    private val length = 40 * 60_000L
    private val tenMinutes = 10 * 60_000L

    // Not backgroundScope: advanceUntilIdle() leaves background work alone, and these coroutines are the thing under test.
    private fun TestScope.work() = CoroutineScope(StandardTestDispatcher(testScheduler) + SupervisorJob())

    private fun song(id: String) =
        SongItem(id = id, title = "Episode $id", thumbnail = null, artists = emptyList(), album = null, podcastId = "show")

    /** The phone's saved positions, as the writer and the player's own checkpoint writer both reach them. */
    private class FakePhone(
        positions: Map<String, Long?> = emptyMap(),
        private val slowWriteMs: Long = 0L,
    ) : PlayedProgressWriter.Store {
        val saved = HashMap<String, Long?>(positions)
        val writes = ArrayList<Pair<String, Long?>>()

        override suspend fun position(songId: String): Long? = saved[songId]

        override suspend fun write(
            song: SongItem,
            positionMs: Long?,
            lengthMs: Long,
        ) {
            // A slow first write must not let a later one overtake it.
            if (writes.isEmpty() && slowWriteMs > 0) delay(slowWriteMs)
            saved[song.id] = positionMs
            writes += song.id to positionMs
        }
    }

    @Test
    fun markingWritesTheFullLengthAndUndoGivesBackTheStoredPosition() =
        runTest {
            val phone = FakePhone(mapOf("a" to tenMinutes))
            val marks = PodcastPlayedMarks()
            val writer = PlayedProgressWriter(work(), phone, marks, { 1L })
            writer.markPlayed(song("a"), length)
            advanceUntilIdle()
            assertEquals(length, phone.saved["a"])
            writer.undo(song("a"), length)
            advanceUntilIdle()
            assertEquals(tenMinutes, phone.saved["a"])
        }

    @Test
    fun undoRestoresWhatWasStoredAtTheMomentOfTheMarkNotWhatThePageLastShowed() =
        runTest {
            // The page showed 10 minutes, but the player has since moved the stored position to 22 minutes.
            val phone = FakePhone(mapOf("a" to 22 * 60_000L))
            val writer = PlayedProgressWriter(work(), phone, PodcastPlayedMarks(), { 1L })
            writer.markPlayed(song("a"), length)
            writer.undo(song("a"), length)
            advanceUntilIdle()
            assertEquals(22 * 60_000L, phone.saved["a"])
        }

    @Test
    fun anEpisodeWithNoStoredPositionGoesBackToNoPositionNotToZero() =
        runTest {
            val phone = FakePhone(mapOf("a" to null))
            val writer = PlayedProgressWriter(work(), phone, PodcastPlayedMarks(), { 1L })
            writer.markPlayed(song("a"), length)
            writer.undo(song("a"), length)
            advanceUntilIdle()
            assertTrue("a" in phone.saved)
            assertNull(phone.saved["a"])
            assertEquals(listOf<Pair<String, Long?>>("a" to length, "a" to null), phone.writes)
        }

    @Test
    fun anUndoNeverLandsBeforeItsMarkEvenWhenTheMarkIsSlow() =
        runTest {
            val phone = FakePhone(mapOf("a" to tenMinutes), slowWriteMs = 500L)
            val writer = PlayedProgressWriter(work(), phone, PodcastPlayedMarks(), { 1L })
            writer.markPlayed(song("a"), length)
            writer.undo(song("a"), length)
            advanceUntilIdle()
            assertEquals(listOf<Pair<String, Long?>>("a" to length, "a" to tenMinutes), phone.writes)
            assertEquals(tenMinutes, phone.saved["a"])
        }

    @Test
    fun aSecondMarkBeforeUndoKeepsTheFirstPosition() =
        runTest {
            val phone = FakePhone(mapOf("a" to tenMinutes))
            val writer = PlayedProgressWriter(work(), phone, PodcastPlayedMarks(), { 1L })
            writer.markPlayed(song("a"), length)
            writer.markPlayed(song("a"), length)
            writer.undo(song("a"), length)
            advanceUntilIdle()
            assertEquals(tenMinutes, phone.saved["a"])
        }

    @Test
    fun anUndoWithoutAMarkWritesNothing() =
        runTest {
            val phone = FakePhone(mapOf("a" to tenMinutes))
            val writer = PlayedProgressWriter(work(), phone, PodcastPlayedMarks(), { 1L })
            writer.undo(song("a"), length)
            advanceUntilIdle()
            assertTrue(phone.writes.isEmpty())
        }

    @Test
    fun markingTellsThePlayerAndUndoTakesItBack() =
        runTest {
            val marks = PodcastPlayedMarks()
            val writer = PlayedProgressWriter(work(), FakePhone(), marks, { 7L })
            writer.markPlayed(song("a"), length)
            // Told at once, before the queue has done anything: the player must not write over it in between.
            assertEquals(PodcastPlayedMarks.Mark(length, 7L), marks.markOf("a"))
            writer.undo(song("a"), length)
            assertNull(marks.markOf("a"))
            advanceUntilIdle()
        }

    // ---- the player's own checkpoint writer ----

    private class Player(
        val phone: FakePhone,
        scope: CoroutineScope,
        marks: PodcastPlayedMarks,
        val time: TestTimeSource,
        clock: () -> Long,
    ) {
        val checkpoints =
            PodcastPlaybackProgress(
                writerScope = scope,
                save = { song, position, duration, _ -> phone.write(song, position, duration) },
                onError = { throw it },
                timeSource = time,
                marks = marks,
                clock = clock,
            )
    }

    @Test
    fun theLoadedEpisodeMarkedPlayedIsNotBroughtBackByThePlayersCheckpoints() =
        runTest {
            var now = 1_000L
            val marks = PodcastPlayedMarks()
            val phone = FakePhone(mapOf("a" to tenMinutes))
            val player = Player(phone, work(), marks, TestTimeSource()) { now }
            val a = song("a")
            // Playing the episode, the player checkpoints the live position.
            player.checkpoints.update(a, tenMinutes + 5_000L, length, playing = true)
            player.time += 31.seconds
            player.checkpoints.update(a, tenMinutes + 36_000L, length, playing = true)
            advanceUntilIdle()
            assertEquals(tenMinutes + 36_000L, phone.saved["a"])

            // The owner swipes it away while it is still loaded and playing.
            now = 2_000L
            val writer = PlayedProgressWriter(work(), phone, marks, { now })
            val before = phone.writes.size
            writer.markPlayed(a, length)
            advanceUntilIdle()
            assertEquals(length, phone.saved["a"])

            // Every later checkpoint (interval, pause, skip) keeps the full length.
            player.time += 31.seconds
            player.checkpoints.update(a, tenMinutes + 70_000L, length, playing = true)
            advanceUntilIdle()
            assertEquals(length, phone.saved["a"])
            player.checkpoints.update(a, tenMinutes + 71_000L, length, playing = false)
            advanceUntilIdle()
            assertEquals(length, phone.saved["a"])
            player.checkpoints.update(song("b"), 0L, length, playing = true)
            advanceUntilIdle()
            assertEquals(length, phone.saved["a"])
            // Nothing the player wrote after the mark was a live position.
            assertTrue(phone.writes.drop(before).all { it.second == length })
        }

    @Test
    fun aMarkedEpisodeIsWrittenAtOnceNotOnlyAtTheNextThirtySecondCheckpoint() =
        runTest {
            val marks = PodcastPlayedMarks()
            val phone = FakePhone(mapOf("a" to tenMinutes))
            val player = Player(phone, work(), marks, TestTimeSource()) { 1_000L }
            val a = song("a")
            player.checkpoints.update(a, tenMinutes + 5_000L, length, playing = true)
            advanceUntilIdle()
            marks.mark("a", length, 2_000L)
            // One second later, nowhere near the 30 s interval and still playing.
            player.time += 1.seconds
            player.checkpoints.update(a, tenMinutes + 6_000L, length, playing = true)
            advanceUntilIdle()
            assertEquals(length, phone.saved["a"])
        }

    @Test
    fun aMarkMadeBeforeTheEpisodeWasLoadedIsOldAndTheEpisodePlaysFromItsRealPosition() =
        runTest {
            val marks = PodcastPlayedMarks()
            marks.mark("a", length, 1_000L)
            val phone = FakePhone()
            val player = Player(phone, work(), marks, TestTimeSource()) { 5_000L }
            val a = song("a")
            // The owner later plays it again: it is loaded after the mark.
            player.checkpoints.update(a, 3_000L, length, playing = true)
            player.time += 31.seconds
            player.checkpoints.update(a, 40_000L, length, playing = true)
            advanceUntilIdle()
            assertEquals(40_000L, phone.saved["a"])
            assertNull(marks.markOf("a"))
        }

    @Test
    fun undoLetsThePlayersCheckpointsWriteTheLivePositionAgain() =
        runTest {
            val marks = PodcastPlayedMarks()
            val phone = FakePhone(mapOf("a" to tenMinutes))
            val player = Player(phone, work(), marks, TestTimeSource()) { 1_000L }
            val a = song("a")
            val writer = PlayedProgressWriter(work(), phone, marks, { 2_000L })
            player.checkpoints.update(a, tenMinutes + 5_000L, length, playing = true)
            advanceUntilIdle()
            writer.markPlayed(a, length)
            advanceUntilIdle()
            assertEquals(length, phone.saved["a"])
            writer.undo(a, length)
            advanceUntilIdle()
            // Where it was when the owner marked it.
            assertEquals(tenMinutes + 5_000L, phone.saved["a"])
            player.time += 31.seconds
            player.checkpoints.update(a, tenMinutes + 40_000L, length, playing = true)
            advanceUntilIdle()
            assertEquals(tenMinutes + 40_000L, phone.saved["a"])
        }

    @Test
    fun playingAMarkedEpisodeAgainAfterItWasMarkedWhilePausedWritesTheLivePositionAgain() =
        runTest {
            var now = 1_000L
            val marks = PodcastPlayedMarks()
            val phone = FakePhone(mapOf("a" to tenMinutes))
            val player = Player(phone, work(), marks, TestTimeSource()) { now }
            val writer = PlayedProgressWriter(work(), phone, marks, { now })
            val a = song("a")
            player.checkpoints.update(a, tenMinutes + 5_000L, length, playing = true)
            now = 2_000L
            player.checkpoints.update(a, tenMinutes + 6_000L, length, playing = false)
            advanceUntilIdle()
            // Swiped away while it is loaded and paused: it stays marked while it stays paused.
            now = 3_000L
            writer.markPlayed(a, length)
            player.checkpoints.update(a, tenMinutes + 6_000L, length, playing = false)
            advanceUntilIdle()
            assertEquals(length, phone.saved["a"])
            now = 3_500L
            player.checkpoints.update(a, tenMinutes + 6_000L, length, playing = false)
            advanceUntilIdle()
            assertEquals(length, phone.saved["a"])
            // The owner plays it again: that listening counts, so the live position is written, not the full length.
            now = 4_000L
            player.checkpoints.update(a, tenMinutes + 7_000L, length, playing = true)
            advanceUntilIdle()
            assertNull(marks.markOf("a"))
            assertEquals(tenMinutes + 7_000L, phone.saved["a"])
            player.time += 31.seconds
            player.checkpoints.update(a, tenMinutes + 40_000L, length, playing = true)
            advanceUntilIdle()
            assertEquals(tenMinutes + 40_000L, phone.saved["a"])
        }

    @Test
    fun aMarkMadeWhilePlayingSurvivesABufferingBlipButNotALongPauseAndReplay() =
        runTest {
            var now = 1_000L
            val marks = PodcastPlayedMarks()
            val phone = FakePhone(mapOf("a" to tenMinutes))
            val player = Player(phone, work(), marks, TestTimeSource()) { now }
            val a = song("a")
            player.checkpoints.update(a, tenMinutes + 5_000L, length, playing = true)
            advanceUntilIdle()
            now = 2_000L
            marks.mark("a", length, now)
            player.checkpoints.update(a, tenMinutes + 6_000L, length, playing = true)
            advanceUntilIdle()
            assertEquals(length, phone.saved["a"])
            // Playing flickers off for half a second (buffering): still marked.
            now = 3_000L
            player.checkpoints.update(a, tenMinutes + 7_000L, length, playing = false)
            now = 3_500L
            player.checkpoints.update(a, tenMinutes + 7_000L, length, playing = true)
            advanceUntilIdle()
            assertEquals(PodcastPlayedMarks.Mark(length, 2_000L), marks.markOf("a"))
            assertEquals(length, phone.saved["a"])
            // Paused for ten seconds, then played again: a replay, so the mark goes.
            now = 4_000L
            player.checkpoints.update(a, tenMinutes + 8_000L, length, playing = false)
            now = 14_000L
            player.checkpoints.update(a, tenMinutes + 8_000L, length, playing = true)
            advanceUntilIdle()
            assertNull(marks.markOf("a"))
            assertEquals(tenMinutes + 8_000L, phone.saved["a"])
        }

    @Test
    fun movingToAnotherEpisodeForgetsTheMarkSoALaterPlayStartsClean() =
        runTest {
            var now = 1_000L
            val marks = PodcastPlayedMarks()
            val phone = FakePhone()
            val player = Player(phone, work(), marks, TestTimeSource()) { now }
            player.checkpoints.update(song("a"), 5_000L, length, playing = true)
            marks.mark("a", length, 1_500L)
            player.time += 1.seconds
            player.checkpoints.update(song("a"), 6_000L, length, playing = true)
            now = 3_000L
            player.checkpoints.update(song("b"), 1_000L, length, playing = true)
            advanceUntilIdle()
            assertNull(marks.markOf("a"))
            assertEquals(length, phone.saved["a"])
        }
}
