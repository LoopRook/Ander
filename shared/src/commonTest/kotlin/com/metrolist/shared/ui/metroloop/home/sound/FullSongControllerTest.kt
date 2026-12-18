/*
 * MetroLoop (Metrolist fork), GPL-3.0.
 * T87: Full song through the controller, against a fake music, a fake clip engine and a fake queue. Invented songs only.
 */

package com.metrolist.shared.ui.metroloop.home.sound

import com.metrolist.shared.model.ArtistTiny
import com.metrolist.shared.model.SongItem
import com.metrolist.shared.ui.metroloop.home.picks.Sample
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

@OptIn(ExperimentalCoroutinesApi::class)
class FullSongControllerTest {
    private class FakeMusic(
        var wants: Boolean,
    ) : ClipMusic {
        val log = ArrayList<String>()
        var onCommand: ((ClipOwnerCommand) -> Unit)? = null
        override val wantsToPlay: Boolean get() = wants

        override fun pause() {
            onCommand?.invoke(ClipOwnerCommand.PAUSE)
            wants = false
            log += "pause"
        }

        override fun resume() {
            onCommand?.invoke(ClipOwnerCommand.PLAY)
            wants = true
            log += "resume"
        }

        override fun resumeAfterOwnerMove() {
            onCommand?.invoke(ClipOwnerCommand.PLAY)
            log += "resumeAfterMove"
        }
    }

    private class FakeEngine : ClipEngine {
        override var events: ClipEngineEvents? = null
        val starts = ArrayList<Long>()
        var stops = 0

        override fun start(
            token: Long,
            song: SongItem,
            startMs: Long,
            lengthMs: Long,
        ) {
            starts += token
        }

        override fun stop() {
            stops++
        }

        override fun positionMs() = 0L
    }

    /** The owner's queue as the host sees it. [log] shows what the controller asked of it, in order. */
    private class FakeHost(
        val music: FakeMusic,
    ) : FullSongHost {
        val log = ArrayList<String>()
        var queue: List<String> = listOf("q1", "q2", "q3")
        var kept: List<String>? = null
        var keptPlaying = false

        override val hasQueue: Boolean get() = queue.isNotEmpty()

        override fun keepQueue(wasPlaying: Boolean) {
            kept = queue
            keptPlaying = wasPlaying
            log += "keep(${if (wasPlaying) "playing" else "paused"})"
        }

        var playOk = true
        var shutdowns = 0

        override fun playFullSong(song: SongItem): Boolean {
            if (!playOk) {
                log += "refused(${song.id})"
                return false
            }
            queue = listOf(song.id)
            music.wants = true
            log += "full(${song.id})"
            return true
        }

        override fun shutdown() {
            shutdowns++
        }

        override fun playNormally(song: SongItem) {
            queue = listOf(song.id)
            music.wants = true
            log += "normal(${song.id})"
        }

        var lastAfterFailure = false

        override fun returnKept(
            play: Boolean,
            afterFailure: Boolean,
        ) {
            lastAfterFailure = afterFailure
            queue = checkNotNull(kept)
            kept = null
            music.wants = play
            log += "return(${if (play) "play" else "paused"})"
        }

        override fun dropKept() {
            kept = null
            log += "drop"
        }

        var changedSinceMade = false

        override fun queueChangedSinceMade() = changedSinceMade

        override fun mergeKept() {
            val old = checkNotNull(kept)
            queue = queue + old
            kept = null
            log += "merge"
        }
    }

    private class Rig(
        scope: TestScope,
        wants: Boolean,
        hasQueue: Boolean = true,
    ) {
        val music = FakeMusic(wants)
        val engine = FakeEngine()
        val host = FakeHost(music).also { if (!hasQueue) it.queue = emptyList() }
        val sound =
            WebSoundController(scope, music, engine, onHoldEnded = { music.log += "saved" }, full = host)
                .also { controller -> music.onCommand = controller::onOwnerCommand }
    }

    private fun song(id: String) = SongItem(id, "Song $id", null, listOf(ArtistTiny("UCA", "A")), null, duration = 200)

    private fun sample(id: String) = Sample(song(id), 60_000, 15_000)

    @Test
    fun fullSongKeepsTheQueuePlaysTheSongAndShowsFullSong() =
        runTest {
            val rig = Rig(this, wants = true)
            rig.sound.fullSong("UC1", song("a"))
            assertEquals(listOf("keep(playing)", "full(a)"), rig.host.log)
            assertEquals(listOf("q1", "q2", "q3"), rig.host.kept)
            val state = rig.sound.state.value
            assertEquals(ClipPhase.FULL_SONG, state.phase)
            assertEquals("UC1", state.artistId)
            assertEquals(song("a"), state.song)
        }

    @Test
    fun fullSongActiveFlowIsTrueOnlyWhileTheFullSongIsOn() =
        runTest {
            val rig = Rig(this, wants = true)
            assertFalse(rig.sound.fullSongActiveFlow.value)
            rig.sound.fullSong("UC1", song("a"))
            assertTrue(rig.sound.fullSongActiveFlow.value)
            // A clip over the Full song does not switch the Full song off.
            rig.sound.play("UC2", sample("b"))
            assertEquals(ClipPhase.LOADING, rig.sound.state.value.phase)
            assertTrue(rig.sound.fullSongActiveFlow.value)
            rig.sound.stop()
            assertTrue(rig.sound.fullSongActiveFlow.value)
            rig.sound.onSongEnded(stopAfterSong = false)
            assertFalse(rig.sound.fullSongActiveFlow.value)
        }

    @Test
    fun theEndReturnsTheKeptQueuePlayingAndOnlyOnce() =
        runTest {
            val rig = Rig(this, wants = true)
            rig.sound.fullSong("UC1", song("a"))
            assertTrue(rig.sound.onSongEnded(stopAfterSong = false))
            assertFalse(rig.sound.onSongEnded(stopAfterSong = false))
            assertEquals(listOf("keep(playing)", "full(a)", "return(play)"), rig.host.log)
            assertEquals(listOf("q1", "q2", "q3"), rig.host.queue)
            assertEquals(ClipPhase.IDLE, rig.sound.state.value.phase)
        }

    @Test
    fun theOwnersNextReturnsTheKeptQueueAndTheNextIsConsumed() =
        runTest {
            val rig = Rig(this, wants = true)
            rig.sound.fullSong("UC1", song("a"))
            assertTrue(rig.sound.onOwnerNext())
            assertFalse(rig.sound.onOwnerNext())
            assertEquals("return(play)", rig.host.log.last())
            assertEquals(ClipPhase.IDLE, rig.sound.state.value.phase)
        }

    @Test
    fun aQueueThatWasPausedBeforeComesBackPaused() =
        runTest {
            val rig = Rig(this, wants = false)
            rig.sound.fullSong("UC1", song("a"))
            rig.sound.onSongEnded(false)
            assertEquals(listOf("keep(paused)", "full(a)", "return(paused)"), rig.host.log)
            assertFalse(rig.music.wants)
        }

    @Test
    fun musicThatAClipWasHoldingCountsAsPlaying() =
        runTest {
            val rig = Rig(this, wants = true)
            rig.sound.play("UC1", sample("c"))
            assertFalse(rig.music.wants)
            rig.sound.fullSong("UC1", song("a"))
            assertEquals("keep(playing)", rig.host.log.first())
            assertEquals(ClipPhase.FULL_SONG, rig.sound.state.value.phase)
            // The clip ended without giving the old music back: the full song is what plays now.
            assertFalse(rig.music.log.contains("resume"))
            assertTrue(rig.engine.stops >= 1)
            rig.sound.onSongEnded(false)
            assertEquals("return(play)", rig.host.log.last())
        }

    @Test
    fun anEditedOrReplacedQueueDropsTheKeptQueueForGood() =
        runTest {
            val rig = Rig(this, wants = true)
            rig.sound.fullSong("UC1", song("a"))
            rig.sound.onQueueChanged()
            assertEquals(listOf("keep(playing)", "full(a)", "drop"), rig.host.log)
            assertFalse(rig.sound.onSongEnded(false))
            assertFalse(rig.sound.onOwnerNext())
            assertEquals(ClipPhase.IDLE, rig.sound.state.value.phase)
            assertEquals(null, rig.host.kept)
            assertEquals(3, rig.host.log.size)
        }

    @Test
    fun aSecondFullSongReplacesTheSongAndReturnsToTheOriginalQueue() =
        runTest {
            val rig = Rig(this, wants = true)
            rig.sound.fullSong("UC1", song("a"))
            rig.sound.fullSong("UC2", song("b"))
            assertEquals(listOf("keep(playing)", "full(a)", "full(b)"), rig.host.log)
            assertEquals(listOf("q1", "q2", "q3"), rig.host.kept)
            assertEquals("UC2", rig.sound.state.value.artistId)
            rig.sound.onSongEnded(false)
            assertEquals(listOf("q1", "q2", "q3"), rig.host.queue)
        }

    @Test
    fun stopFromScrollingAwayOrLeavingHomeDoesNotEndAFullSong() =
        runTest {
            val rig = Rig(this, wants = true)
            rig.sound.fullSong("UC1", song("a"))
            rig.sound.stop()
            rig.sound.stop()
            assertEquals(ClipPhase.FULL_SONG, rig.sound.state.value.phase)
            assertEquals(listOf("keep(playing)", "full(a)"), rig.host.log)
        }

    @Test
    fun pausingOrResumingTheFullSongKeepsItAFullSong() =
        runTest {
            val rig = Rig(this, wants = true)
            rig.sound.fullSong("UC1", song("a"))
            rig.sound.onOwnerCommand(ClipOwnerCommand.PAUSE)
            rig.sound.onOwnerCommand(ClipOwnerCommand.PLAY)
            rig.sound.onOwnerCommand(ClipOwnerCommand.MOVE)
            assertEquals(ClipPhase.FULL_SONG, rig.sound.state.value.phase)
            assertEquals(listOf("keep(playing)", "full(a)"), rig.host.log)
        }

    @Test
    fun aClipDuringAFullSongPausesItAndGivesItBackAndTheStateIsFullSongAgain() =
        runTest {
            val rig = Rig(this, wants = true)
            rig.sound.fullSong("UC1", song("a"))
            rig.sound.play("UC2", sample("c"))
            assertEquals(ClipPhase.LOADING, rig.sound.state.value.phase)
            assertEquals("UC2", rig.sound.state.value.artistId)
            assertFalse(rig.music.wants)
            rig.sound.onReady(rig.engine.starts.last())
            rig.sound.onEnded(rig.engine.starts.last())
            assertEquals(ClipPhase.FULL_SONG, rig.sound.state.value.phase)
            assertEquals("UC1", rig.sound.state.value.artistId)
            assertEquals(song("a"), rig.sound.state.value.song)
            assertTrue(rig.music.wants)
            assertEquals(listOf("keep(playing)", "full(a)"), rig.host.log)
            assertEquals(listOf("q1", "q2", "q3"), rig.host.kept)
        }

    /** The owner's report: after a Full song, pausing the next artist's clip started the old Full song again. */
    @Test
    fun pausingAClipOverAFullSongDoesNotStartTheFullSongAgain() =
        runTest {
            val rig = Rig(this, wants = true)
            rig.sound.fullSong("UC1", song("a"))
            rig.sound.play("UC2", sample("b"))
            rig.sound.pause()
            assertFalse(rig.music.wants)
            assertFalse("resume" in rig.music.log)
            // The Full song is still the owner's music, paused, and the queue is still kept.
            assertEquals(ClipPhase.FULL_SONG, rig.sound.state.value.phase)
            assertEquals(listOf("q1", "q2", "q3"), rig.host.kept)
            assertTrue(rig.sound.onOwnerNext())
            assertEquals("return(play)", rig.host.log.last())
        }

    @Test
    fun aClipDuringAPausedFullSongLeavesItPaused() =
        runTest {
            val rig = Rig(this, wants = true)
            rig.sound.fullSong("UC1", song("a"))
            rig.music.wants = false
            rig.sound.play("UC2", sample("c"))
            rig.sound.onEnded(rig.engine.starts.last())
            assertFalse(rig.music.wants)
            assertEquals(ClipPhase.FULL_SONG, rig.sound.state.value.phase)
        }

    @Test
    fun theOwnersNextDuringAClipOverAFullSongReturnsTheQueueAndTheClipDoesNotForceItToPlay() =
        runTest {
            val rig = Rig(this, wants = false)
            rig.sound.fullSong("UC1", song("a"))
            rig.sound.play("UC2", sample("c"))
            // The player reports the move first (it ends the clip), then the full song's next.
            rig.sound.onOwnerCommand(ClipOwnerCommand.MOVE)
            val returns = rig.sound.returnCount
            assertTrue(rig.sound.onOwnerNext())
            assertEquals(returns + 1, rig.sound.returnCount)
            assertEquals("return(paused)", rig.host.log.last())
            assertFalse(rig.music.wants)
        }

    @Test
    fun theClipPlayerEndsQuietlyWhenTheFullSongReturnsWhileAClipHoldsIt() =
        runTest {
            val rig = Rig(this, wants = true)
            rig.sound.fullSong("UC1", song("a"))
            rig.sound.play("UC2", sample("c"))
            assertTrue(rig.sound.onOwnerNext())
            assertEquals(ClipPhase.IDLE, rig.sound.state.value.phase)
            assertEquals("return(play)", rig.host.log.last())
            assertFalse(rig.music.log.contains("resume"))
        }

    @Test
    fun whileCastingTheButtonPlaysTheSongTheNormalWayAndKeepsNothing() =
        runTest {
            val rig = Rig(this, wants = true)
            rig.sound.setClipsAllowed(false)
            rig.sound.fullSong("UC1", song("a"))
            assertEquals(listOf("normal(a)"), rig.host.log)
            assertEquals(null, rig.host.kept)
            assertEquals(ClipPhase.IDLE, rig.sound.state.value.phase)
        }

    @Test
    fun castingStartingDuringAFullSongMergesTheKeptQueueAfterTheSongAndLosesNothing() =
        runTest {
            val rig = Rig(this, wants = true)
            rig.sound.fullSong("UC1", song("a"))
            rig.sound.setClipsAllowed(false)
            assertEquals(listOf("keep(playing)", "full(a)", "merge"), rig.host.log)
            assertEquals(listOf("a", "q1", "q2", "q3"), rig.host.queue)
            assertFalse(rig.sound.onSongEnded(false))
            assertEquals(ClipPhase.IDLE, rig.sound.state.value.phase)
            assertFalse(rig.sound.state.value.clipsAllowed)
        }

    @Test
    fun withNoQueueTheFullSongPlaysAndNothingIsReturned() =
        runTest {
            val rig = Rig(this, wants = false, hasQueue = false)
            rig.sound.fullSong("UC1", song("a"))
            assertEquals(listOf("full(a)"), rig.host.log)
            assertEquals(ClipPhase.FULL_SONG, rig.sound.state.value.phase)
            assertFalse(rig.sound.onSongEnded(false))
            assertEquals(ClipPhase.IDLE, rig.sound.state.value.phase)
        }

    @Test
    fun fullSongActiveSaysWhenTheServiceMustNotSaveOrExtendTheOneSongQueue() =
        runTest {
            val rig = Rig(this, wants = true)
            assertFalse(rig.sound.fullSongActive)
            rig.sound.fullSong("UC1", song("a"))
            assertTrue(rig.sound.fullSongActive)
            rig.sound.onOwnerNext()
            assertFalse(rig.sound.fullSongActive)
        }

    @Test
    fun aFullSongThePlayerDoesNotTakeLeavesNothingActiveAndKeepsNothing() =
        runTest {
            val rig = Rig(this, wants = true)
            rig.host.playOk = false
            rig.sound.fullSong("UC1", song("a"))
            assertEquals(listOf("keep(playing)", "refused(a)", "drop"), rig.host.log)
            assertEquals(ClipPhase.IDLE, rig.sound.state.value.phase)
            assertFalse(rig.sound.fullSongActive)
            assertFalse(rig.sound.onSongEnded(false))
        }

    @Test
    fun aSecondFullSongThePlayerDoesNotTakeLeavesTheFirstAsItWas() =
        runTest {
            val rig = Rig(this, wants = true)
            rig.sound.fullSong("UC1", song("a"))
            rig.host.playOk = false
            rig.sound.fullSong("UC2", song("b"))
            assertEquals("UC1", rig.sound.state.value.artistId)
            assertEquals(ClipPhase.FULL_SONG, rig.sound.state.value.phase)
            rig.sound.onSongEnded(false)
            assertEquals(listOf("q1", "q2", "q3"), rig.host.queue)
        }

    @Test
    fun shuttingDownTheServiceLeavesTheKeptQueueInStorage() =
        runTest {
            val rig = Rig(this, wants = true)
            rig.sound.fullSong("UC1", song("a"))
            rig.sound.shutdown()
            assertEquals(1, rig.host.shutdowns)
            assertEquals(listOf("keep(playing)", "full(a)"), rig.host.log)
            assertEquals(listOf("q1", "q2", "q3"), rig.host.kept)
        }

    // Joints with T85's give-back ("keepsMusicOn": what the saved state and a cast hand-off read as playing).

    @Test
    fun aQueueReturnedPlayingCountsAsGivingBackUntilItReallyPlays() =
        runTest {
            val rig = Rig(this, wants = true)
            rig.sound.fullSong("UC1", song("a"))
            rig.sound.onSongEnded(false)
            assertTrue(rig.sound.givingBack)
            assertTrue(rig.sound.keepsMusicOn)
            rig.sound.onMusicPlaying()
            assertFalse(rig.sound.keepsMusicOn)
        }

    @Test
    fun aQueueReturnedPausedIsNeverGivingBack() =
        runTest {
            val rig = Rig(this, wants = false)
            rig.sound.fullSong("UC1", song("a"))
            rig.music.wants = false
            rig.sound.onSongEnded(false)
            assertFalse(rig.sound.givingBack)
            assertFalse(rig.sound.keepsMusicOn)
        }

    @Test
    fun aClipsGiveBackStillOnWhenAFullSongReturnsPausedDoesNotMakeThePausedQueueLookPlaying() =
        runTest {
            val rig = Rig(this, wants = false)
            rig.sound.fullSong("UC1", song("a")) // kept paused; the full song itself plays
            rig.sound.play("UC2", sample("c"))
            rig.sound.onEnded(rig.engine.starts.last()) // the clip gives the full song back: giving back
            assertTrue(rig.sound.givingBack)
            assertTrue(rig.sound.onOwnerNext())
            assertEquals("return(paused)", rig.host.log.last())
            assertFalse(rig.sound.givingBack)
            assertFalse(rig.sound.keepsMusicOn)
        }

    @Test
    fun aMoveThatGaveMusicBackDuringAClipOverAFullSongIsEndedByTheReturn() =
        runTest {
            val rig = Rig(this, wants = false)
            rig.sound.fullSong("UC1", song("a"))
            rig.sound.play("UC2", sample("c"))
            rig.sound.onOwnerCommand(ClipOwnerCommand.MOVE) // clip ends, give-back starts (resume after move)
            assertTrue(rig.sound.givingBack)
            assertTrue(rig.sound.onOwnerNext())
            assertFalse(rig.sound.keepsMusicOn)
        }

    @Test
    fun startingAFullSongEndsAnEarlierClipsGiveBack() =
        runTest {
            val rig = Rig(this, wants = true)
            rig.sound.play("UC1", sample("c"))
            rig.sound.onEnded(rig.engine.starts.last())
            assertTrue(rig.sound.givingBack)
            rig.sound.fullSong("UC2", song("a"))
            assertEquals("keep(playing)", rig.host.log.first())
            assertFalse(rig.sound.givingBack)
        }

    @Test
    fun aClipHoldingAFullSongCountsAsKeepingTheMusicOnForTheSavedStateAndAHandover() =
        runTest {
            val rig = Rig(this, wants = true)
            rig.sound.fullSong("UC1", song("a"))
            assertFalse(rig.sound.keepsMusicOn) // nothing to add: the full song plays by itself
            rig.sound.play("UC2", sample("c"))
            assertTrue(rig.sound.holdingMusic)
            assertTrue(rig.sound.keepsMusicOn)
            assertTrue(rig.sound.fullSongActive) // so the service writes nothing to the saved state either way
        }

    @Test
    fun castStartingDuringAClipOverAFullSongMergesTheKeptQueueAndGivesTheSongBackForTheHandover() =
        runTest {
            val rig = Rig(this, wants = true)
            rig.sound.fullSong("UC1", song("a"))
            rig.sound.play("UC2", sample("c"))
            rig.sound.setClipsAllowed(false)
            assertEquals("merge", rig.host.log.last())
            assertFalse(rig.sound.fullSongActive)
            assertTrue(rig.music.wants) // the clip gave the song back
            assertTrue(rig.sound.keepsMusicOn) // the hand-off reads it as playing
            assertEquals(ClipPhase.IDLE, rig.sound.state.value.phase)
        }

    @Test
    fun withTheMusicPausedBeforeTheFullSongACastStartingGivesNothingBack() =
        runTest {
            val rig = Rig(this, wants = false)
            rig.sound.fullSong("UC1", song("a"))
            rig.music.wants = false // the owner paused the full song
            rig.sound.setClipsAllowed(false)
            assertEquals("merge", rig.host.log.last())
            assertFalse(rig.sound.keepsMusicOn)
        }

    @Test
    fun theHandoverHookMergesBeforeTheCastReadsTheQueueAndTheLaterFlipDoesNothingMore() =
        runTest {
            val rig = Rig(this, wants = true)
            rig.sound.fullSong("UC1", song("a"))
            rig.sound.beforeHandover()
            assertEquals(listOf("keep(playing)", "full(a)", "merge"), rig.host.log)
            rig.sound.setClipsAllowed(false)
            assertEquals(3, rig.host.log.size)
        }

    @Test
    fun aFullSongThatFailsToPlayReturnsTheKeptQueuePaused() =
        runTest {
            val rig = Rig(this, wants = true)
            rig.sound.fullSong("UC1", song("a"))
            assertTrue(rig.sound.onFullSongFailed())
            assertFalse(rig.sound.onFullSongFailed())
            assertEquals("return(paused)", rig.host.log.last())
            assertTrue(rig.host.lastAfterFailure)
            assertEquals(listOf("q1", "q2", "q3"), rig.host.queue)
            assertFalse(rig.music.wants)
            assertEquals(ClipPhase.IDLE, rig.sound.state.value.phase)
            assertFalse(rig.sound.givingBack)
        }

    @Test
    fun anEditMadeJustBeforeTheEndIsNotOverwrittenByTheReturn() =
        runTest {
            val rig = Rig(this, wants = true)
            rig.sound.fullSong("UC1", song("a"))
            rig.host.changedSinceMade = true // the owner added a song; the watcher has not run yet
            assertFalse(rig.sound.onSongEnded(false))
            assertEquals(listOf("keep(playing)", "full(a)", "drop"), rig.host.log)
            assertFalse(rig.sound.onOwnerNext())
        }

    @Test
    fun anEditMadeJustBeforeNextIsNotOverwrittenByTheReturn() =
        runTest {
            val rig = Rig(this, wants = true)
            rig.sound.fullSong("UC1", song("a"))
            rig.host.changedSinceMade = true
            assertFalse(rig.sound.onOwnerNext())
            assertEquals("drop", rig.host.log.last())
        }

    @Test
    fun withNoQueueBeforeTheOneSongQueueIsNeverSavedAsTheOwnersAfterTheEnd() =
        runTest {
            val rig = Rig(this, wants = false, hasQueue = false)
            rig.sound.fullSong("UC1", song("a"))
            assertTrue(rig.sound.keepsOneSongQueue)
            rig.sound.onSongEnded(false)
            assertFalse(rig.sound.fullSongActive)
            assertTrue(rig.sound.keepsOneSongQueue)
            rig.sound.onQueueChanged()
            assertFalse(rig.sound.keepsOneSongQueue)
        }

    @Test
    fun aFullSongStartedAfterALeftoverQueueDoesNotKeepTheLeftoverAsTheOwnersQueue() =
        runTest {
            val rig = Rig(this, wants = false, hasQueue = false)
            rig.sound.fullSong("UC1", song("a"))
            rig.sound.onSongEnded(false)
            rig.sound.fullSong("UC2", song("b"))
            assertEquals(listOf("full(a)", "full(b)"), rig.host.log)
            assertEquals(null, rig.host.kept)
        }

    // The return is synchronous: when the end or next call comes back the owner's queue is already live, so nothing that
    // follows can land in the middle of it.

    @Test
    fun aSecondFullSongStraightAfterTheEndKeepsTheOwnersQueueNotTheOneSongQueue() =
        runTest {
            val rig = Rig(this, wants = true)
            rig.sound.fullSong("UC1", song("a"))
            rig.sound.onSongEnded(false)
            assertEquals(listOf("q1", "q2", "q3"), rig.host.queue)
            rig.sound.fullSong("UC2", song("b"))
            assertEquals(listOf("q1", "q2", "q3"), rig.host.kept)
            rig.sound.onOwnerNext()
            assertEquals(listOf("q1", "q2", "q3"), rig.host.queue)
        }

    @Test
    fun castStraightAfterTheEndSeesTheOwnersQueueAndMergesNothing() =
        runTest {
            val rig = Rig(this, wants = true)
            rig.sound.fullSong("UC1", song("a"))
            rig.sound.onOwnerNext()
            rig.sound.setClipsAllowed(false)
            assertEquals(listOf("q1", "q2", "q3"), rig.host.queue)
            assertFalse(rig.host.log.contains("merge"))
        }

    @Test
    fun aPauseStraightAfterTheEndLeavesTheReturnedQueuePaused() =
        runTest {
            val rig = Rig(this, wants = true)
            rig.sound.fullSong("UC1", song("a"))
            rig.sound.onSongEnded(false)
            rig.music.pause()
            assertFalse(rig.music.wants)
            assertEquals(listOf("q1", "q2", "q3"), rig.host.queue)
            assertFalse(rig.sound.keepsOneSongQueue)
        }

    @Test
    fun withoutAHostFullSongDoesNothing() =
        runTest {
            val music = FakeMusic(true)
            val sound = WebSoundController(this, music, FakeEngine())
            sound.fullSong("UC1", song("a"))
            assertEquals(ClipPhase.IDLE, sound.state.value.phase)
            assertFalse(sound.onSongEnded(false))
        }
}
