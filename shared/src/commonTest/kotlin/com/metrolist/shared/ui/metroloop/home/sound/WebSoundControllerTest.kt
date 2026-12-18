/*
 * MetroLoop (Metrolist fork), GPL-3.0.
 * T85: the controller against a fake music and a fake clip engine. Invented songs only.
 */

package com.metrolist.shared.ui.metroloop.home.sound

import com.metrolist.shared.model.ArtistTiny
import com.metrolist.shared.model.SongItem
import com.metrolist.shared.ui.metroloop.home.picks.Sample
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

@OptIn(ExperimentalCoroutinesApi::class)
class WebSoundControllerTest {
    /**
     * Like the real player, it tells the controller about every command it receives, including the controller's own
     * (the real player's pause() and resume() both call back before they act).
     */
    private class FakeMusic(
        var wants: Boolean,
    ) : ClipMusic {
        val log = ArrayList<String>()

        /** What happened to the music itself; the saves of the playback state have tests of their own below. */
        val moves: List<String> get() = log.filter { it != "saved" }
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

    private class FakeEngine(
        private val music: FakeMusic,
    ) : ClipEngine {
        override var events: ClipEngineEvents? = null
        val starts = ArrayList<Long>()
        var stops = 0
        var position = 0L
        var pausedWhenStarted = ArrayList<Boolean>()
        var announceLookup = false

        override fun start(
            token: Long,
            song: SongItem,
            startMs: Long,
            lengthMs: Long,
        ) {
            starts += token
            pausedWhenStarted += !music.wants
            if (announceLookup) events?.onLookupStarted(token)
        }

        fun finishLookup(token: Long) {
            events?.onLookupFinished(token)
        }

        override fun stop() {
            stops++
        }

        override fun positionMs() = position
    }

    private fun sample(id: String) =
        Sample(SongItem(id, "Song $id", null, listOf(ArtistTiny("UCA", "A")), null, duration = 200), 60_000, 15_000)

    private class Rig(
        scope: TestScope,
        wants: Boolean,
        trace: ClipTrace = ClipTrace(),
    ) {
        val music = FakeMusic(wants)
        val engine = FakeEngine(music)
        val sound =
            WebSoundController(scope, music, engine, onHoldEnded = { music.log += "saved" }, trace = trace)
                .also { controller -> music.onCommand = controller::onOwnerCommand }
    }

    @Test
    fun pausingAClipLeavesTheMusicPaused() =
        runTest {
            val rig = Rig(this, wants = true)
            rig.sound.play("UC1", sample("a"))
            rig.sound.onReady(rig.engine.starts.last())
            rig.sound.pause()
            assertEquals(ClipPhase.IDLE, rig.sound.state.value.phase)
            assertEquals(listOf("pause", "saved"), rig.music.log)
            assertFalse(rig.sound.keepsMusicOn)
            // The clip again, to its end: the music was paused by hand, so it stays quiet.
            rig.sound.play("UC1", sample("a"))
            rig.sound.onEnded(rig.engine.starts.last())
            assertEquals(listOf("pause"), rig.music.moves)
        }

    @Test
    fun playFromOutsideDuringAClipOnlyStopsTheClip() =
        runTest {
            for (loaded in listOf(false, true)) {
                val rig = Rig(this, wants = true)
                rig.sound.play("UC1", sample("a"))
                if (loaded) rig.sound.onReady(rig.engine.starts.last())
                assertTrue(rig.sound.onOutsidePlay())
                assertEquals(ClipPhase.IDLE, rig.sound.state.value.phase)
                assertFalse(rig.music.wants)
                assertFalse(rig.sound.keepsMusicOn)
                // The next press is an ordinary play.
                assertFalse(rig.sound.onOutsidePlay())
            }
        }

    @Test
    fun pausingWithNoClipOnDoesNotTouchMusicBeingGivenBack() =
        runTest {
            val rig = Rig(this, wants = true)
            rig.sound.play("UC1", sample("a"))
            rig.sound.onEnded(rig.engine.starts.last())
            assertTrue(rig.sound.givingBack)
            rig.sound.pause()
            assertTrue(rig.sound.givingBack)
            assertTrue(rig.music.wants)
            rig.sound.onMusicPlaying()
        }

    @Test
    fun theMusicIsPausedBeforeTheClipStarts() =
        runTest {
            val rig = Rig(this, wants = true)
            rig.sound.play("UC1", sample("a"))
            assertEquals(listOf("pause"), rig.music.moves)
            assertEquals(listOf(true), rig.engine.pausedWhenStarted)
            assertEquals(ClipPhase.LOADING, rig.sound.state.value.phase)
            rig.sound.stop()
        }

    @Test
    fun aClipThatNeverLoadsEndsAfterEightSecondsAndTheMusicComesBack() =
        runTest {
            val rig = Rig(this, wants = true)
            rig.sound.play("UC1", sample("a"))
            advanceTimeBy(CLIP_LOAD_TIMEOUT_MS - 1)
            runCurrent()
            assertEquals(ClipPhase.LOADING, rig.sound.state.value.phase)
            advanceTimeBy(2)
            runCurrent()
            assertEquals(ClipPhase.IDLE, rig.sound.state.value.phase)
            assertEquals(listOf("pause", "resume"), rig.music.moves)
            assertTrue(rig.engine.stops >= 1)
        }

    @Test
    fun aSlowFirstLookupIsNotCutByTheLoadTimeout() =
        runTest {
            val rig = Rig(this, wants = true)
            rig.engine.announceLookup = true
            rig.sound.play("UC1", sample("a"))
            val token = rig.engine.starts.last()
            advanceTimeBy(CLIP_WAIT_MAX_MS - 1)
            runCurrent()
            assertEquals(ClipPhase.LOADING, rig.sound.state.value.phase)
            rig.engine.finishLookup(token)
            advanceTimeBy(CLIP_LOAD_TIMEOUT_MS - 1)
            runCurrent()
            assertEquals(ClipPhase.LOADING, rig.sound.state.value.phase)
            rig.sound.onReady(token)
            assertEquals(ClipPhase.PLAYING, rig.sound.state.value.phase)
            rig.sound.stop()
        }

    @Test
    fun aLookupThatNeverEndsGivesTheMusicBack() =
        runTest {
            val rig = Rig(this, wants = true)
            rig.engine.announceLookup = true
            rig.sound.play("UC1", sample("a"))
            advanceTimeBy(CLIP_WAIT_MAX_MS + 1)
            runCurrent()
            assertEquals(ClipPhase.IDLE, rig.sound.state.value.phase)
            assertEquals(listOf("pause", "resume"), rig.music.moves)
            assertTrue(rig.engine.stops >= 1)
        }

    @Test
    fun afterTheLookupTheLoadTimeoutStillEndsAClipThatNeverOpens() =
        runTest {
            val rig = Rig(this, wants = true)
            rig.engine.announceLookup = true
            rig.sound.play("UC1", sample("a"))
            val token = rig.engine.starts.last()
            advanceTimeBy(CLIP_LOAD_TIMEOUT_MS * 2)
            runCurrent()
            rig.engine.finishLookup(token)
            advanceTimeBy(CLIP_LOAD_TIMEOUT_MS - 1)
            runCurrent()
            assertEquals(ClipPhase.LOADING, rig.sound.state.value.phase)
            advanceTimeBy(2)
            runCurrent()
            assertEquals(ClipPhase.IDLE, rig.sound.state.value.phase)
            assertEquals(listOf("pause", "resume"), rig.music.moves)
        }

    @Test
    fun theClipTraceLogsEachStepWithMillisecondsAndMiddleYesOrNo() =
        runTest {
            var now = 1_000L
            val lines = ArrayList<String>()
            val trace = ClipTrace({ now }, { lines += it })
            ClipMiddle.middleArtistId = "UC1"
            val rig = Rig(this, wants = true, trace = trace)
            rig.engine.announceLookup = true
            trace.tapped("UC1")
            now = 1_040L
            rig.sound.play("UC1", sample("a"))
            val token = rig.engine.starts.last()
            now = 1_200L
            rig.engine.finishLookup(token)
            now = 1_500L
            rig.sound.onReady(token)
            now = 2_000L
            rig.sound.onEnded(token)
            assertEquals(
                listOf(
                    "tapped middle=yes ms=0",
                    "waiting for stream lookup middle=yes ms=40",
                    "waiting for clip player middle=yes ms=200",
                    "ready middle=yes ms=500",
                ),
                lines,
            )
            // Another artist in the middle at the next tap says no.
            ClipMiddle.middleArtistId = "UC9"
            trace.tapped("UC2")
            rig.sound.play("UC2", sample("b"))
            rig.sound.onFailed(rig.engine.starts.last(), "SocketTimeoutException")
            assertEquals("failed type=SocketTimeoutException middle=no ms=0", lines.last())
            ClipMiddle.middleArtistId = null
        }

    @Test
    fun aClipThatLoadsInTimeIsNotCutByTheTimeout() =
        runTest {
            val rig = Rig(this, wants = true)
            rig.sound.play("UC1", sample("a"))
            rig.sound.onReady(rig.engine.starts.last())
            advanceTimeBy(CLIP_LOAD_TIMEOUT_MS * 3)
            runCurrent()
            assertEquals(ClipPhase.PLAYING, rig.sound.state.value.phase)
            rig.engine.position = 67_500
            assertEquals(0.5f, rig.sound.progress())
            rig.sound.onEnded(rig.engine.starts.last())
            assertEquals(listOf("pause", "resume"), rig.music.moves)
            assertEquals(0f, rig.sound.progress())
        }

    @Test
    fun threeRapidTapsPauseOnceAndResumeOnce() =
        runTest {
            val rig = Rig(this, wants = true)
            rig.sound.play("UC1", sample("a"))
            val first = rig.engine.starts.last()
            rig.sound.play("UC2", sample("b"))
            rig.sound.play("UC3", sample("c"))
            assertEquals(3, rig.engine.starts.size)
            rig.sound.onReady(first) // the first clip's answer comes late
            assertEquals(ClipPhase.LOADING, rig.sound.state.value.phase)
            rig.sound.onReady(rig.engine.starts.last())
            rig.sound.onEnded(rig.engine.starts.last())
            assertEquals(listOf("pause", "resume"), rig.music.moves)
        }

    @Test
    fun musicAlreadyPausedStaysPausedAfterTheClip() =
        runTest {
            val rig = Rig(this, wants = false)
            rig.sound.play("UC1", sample("a"))
            rig.sound.onReady(rig.engine.starts.last())
            rig.sound.onEnded(rig.engine.starts.last())
            assertTrue(rig.music.log.isEmpty())
            assertEquals(false, rig.music.wants)
        }

    @Test
    fun theClipsOwnPauseAndResumeAreNotTheOwnersCommands() =
        runTest {
            val rig = Rig(this, wants = true)
            // The fake player reports the controller's own pause() back as a command, as the real one does.
            rig.sound.play("UC1", sample("a"))
            assertEquals(ClipPhase.LOADING, rig.sound.state.value.phase)
            assertTrue(rig.sound.holdingMusic)
            rig.sound.onReady(rig.engine.starts.last())
            rig.sound.onEnded(rig.engine.starts.last())
            // Its own resume() came back as a command too, and did not start anything.
            assertEquals(ClipPhase.IDLE, rig.sound.state.value.phase)
            assertEquals(listOf("pause", "resume"), rig.music.moves)
            rig.sound.play("UC2", sample("b"))
            assertEquals(ClipPhase.LOADING, rig.sound.state.value.phase)
            rig.sound.stop()
        }

    @Test
    fun theOwnerPressingPlayEndsTheClipAndNothingPausesItAgain() =
        runTest {
            val rig = Rig(this, wants = true)
            rig.sound.play("UC1", sample("a"))
            rig.sound.onReady(rig.engine.starts.last())
            // The command arrives before the player acts on it, so the music still reads as paused here.
            rig.sound.onOwnerCommand(ClipOwnerCommand.PLAY)
            rig.music.wants = true
            assertEquals(ClipPhase.IDLE, rig.sound.state.value.phase)
            assertEquals(listOf("pause"), rig.music.moves)
            assertFalse(rig.sound.holdingMusic)
            rig.sound.stop()
            assertEquals(listOf("pause"), rig.music.moves)
        }

    @Test
    fun anExplicitPauseOrTheSleepTimerEndsTheClipAndTheMusicStaysPaused() =
        runTest {
            val rig = Rig(this, wants = true)
            rig.sound.play("UC1", sample("a"))
            rig.sound.onReady(rig.engine.starts.last())
            val before = rig.engine.stops
            // A headset pause key, the sleep timer expiring and pause on mute all call the player's pause() while it is
            // already paused by the clip.
            rig.sound.onOwnerCommand(ClipOwnerCommand.PAUSE)
            assertEquals(ClipPhase.IDLE, rig.sound.state.value.phase)
            assertTrue(rig.engine.stops > before)
            assertEquals(listOf("pause"), rig.music.moves)
            assertFalse(rig.sound.holdingMusic)
            rig.sound.onEnded(rig.engine.starts.last()) // the engine's late report changes nothing
            rig.sound.stop()
            assertEquals(listOf("pause"), rig.music.moves)
        }

    @Test
    fun nextPreviousOrSeekEndsTheClipAndTheMusicCarriesOnFromTheNewPlace() =
        runTest {
            val rig = Rig(this, wants = true)
            rig.sound.play("UC1", sample("a"))
            rig.sound.onReady(rig.engine.starts.last())
            rig.sound.onOwnerCommand(ClipOwnerCommand.MOVE)
            assertEquals(ClipPhase.IDLE, rig.sound.state.value.phase)
            assertEquals(listOf("pause", "resumeAfterMove"), rig.music.moves)
            // A second move after the clip has ended is an ordinary command.
            rig.sound.onOwnerCommand(ClipOwnerCommand.MOVE)
            assertEquals(listOf("pause", "resumeAfterMove"), rig.music.moves)
        }

    @Test
    fun nextPreviousOrSeekOnMusicThatWasPausedLeavesItPaused() =
        runTest {
            val rig = Rig(this, wants = false)
            rig.sound.play("UC1", sample("a"))
            rig.sound.onOwnerCommand(ClipOwnerCommand.MOVE)
            assertEquals(ClipPhase.IDLE, rig.sound.state.value.phase)
            assertTrue(rig.music.log.isEmpty())
        }

    @Test
    fun anOwnerCommandWithNoClipOnChangesNothing() =
        runTest {
            val rig = Rig(this, wants = true)
            ClipOwnerCommand.values().forEach { rig.sound.onOwnerCommand(it) }
            assertTrue(rig.music.log.isEmpty())
            assertEquals(0, rig.engine.stops)
        }

    @Test
    fun aLateReportOfOurOwnResumeDoesNotEndTheNextClip() =
        runTest {
            val rig = Rig(this, wants = true)
            rig.sound.play("UC1", sample("a"))
            rig.sound.stop() // music resumes
            rig.sound.play("UC2", sample("b")) // music pauses again
            rig.sound.onMusicStarted() // the state flow only now reports the resume
            assertEquals(ClipPhase.LOADING, rig.sound.state.value.phase)
            assertEquals("UC2", rig.sound.state.value.artistId)
            rig.sound.stop()
        }

    @Test
    fun anotherAppTakingTheSoundLeavesTheMusicPaused() =
        runTest {
            val rig = Rig(this, wants = true)
            rig.sound.play("UC1", sample("a"))
            rig.sound.onReady(rig.engine.starts.last())
            rig.sound.onFocusLost(rig.engine.starts.last())
            assertEquals(ClipPhase.IDLE, rig.sound.state.value.phase)
            assertEquals(listOf("pause"), rig.music.moves)
        }

    @Test
    fun castingBlocksTheClipAndTheWebJustMoves() =
        runTest {
            val rig = Rig(this, wants = true)
            rig.sound.setClipsAllowed(false)
            rig.sound.play("UC1", sample("a"))
            assertTrue(rig.engine.starts.isEmpty())
            assertTrue(rig.music.log.isEmpty())
            assertEquals(false, rig.sound.state.value.clipsAllowed)
        }

    @Test
    fun castingStartingMidClipGivesTheMusicBackAsItWasBeforeTheClip() =
        runTest {
            val rig = Rig(this, wants = true)
            rig.sound.play("UC1", sample("a"))
            rig.sound.onReady(rig.engine.starts.last())
            rig.sound.setClipsAllowed(false)
            assertEquals(ClipPhase.IDLE, rig.sound.state.value.phase)
            assertEquals(listOf("pause", "resume"), rig.music.moves)
            assertTrue(rig.music.wants)
            assertEquals(false, rig.sound.state.value.clipsAllowed)
        }

    @Test
    fun theClipHoldsTheMusicOnlyWhileItPausedPlayingMusic() =
        runTest {
            val playing = Rig(this, wants = true)
            assertFalse(playing.sound.holdingMusic)
            playing.sound.play("UC1", sample("a"))
            assertTrue(playing.sound.holdingMusic)
            playing.sound.stop()
            assertFalse(playing.sound.holdingMusic)

            val paused = Rig(this, wants = false)
            paused.sound.play("UC1", sample("a"))
            assertFalse(paused.sound.holdingMusic)
            paused.sound.stop()
        }

    @Test
    fun shuttingDownEndsTheClipAndDoesNotMakeABurstOfMusic() =
        runTest {
            val rig = Rig(this, wants = true)
            rig.sound.play("UC1", sample("a"))
            rig.sound.onReady(rig.engine.starts.last())
            val before = rig.engine.stops
            rig.sound.shutdown()
            assertEquals(ClipPhase.IDLE, rig.sound.state.value.phase)
            assertTrue(rig.engine.stops > before)
            assertEquals(listOf("pause"), rig.music.moves)
            assertFalse(rig.sound.holdingMusic)
            advanceTimeBy(CLIP_LOAD_TIMEOUT_MS * 2)
            runCurrent()
            assertEquals(listOf("pause"), rig.music.moves)
        }

    @Test
    fun theStateIsSavedAgainOnceTheHoldEndsWhateverTheReason() =
        runTest {
            // The saved state said "playing" while the clip held the music. Each way the hold can end must leave one new save,
            // after the music is in its final state, so it never saves "paused" for music that is then given back.
            fun rig() = Rig(this, wants = true).also { it.sound.play("UC1", sample("a")) }

            val ended = rig()
            ended.sound.onReady(ended.engine.starts.last())
            ended.sound.onEnded(ended.engine.starts.last())
            assertEquals(listOf("pause", "resume", "saved"), ended.music.log)

            val paused = rig()
            paused.sound.onOwnerCommand(ClipOwnerCommand.PAUSE) // headset pause key, sleep timer, pause on mute
            assertEquals(listOf("pause", "saved"), paused.music.log)

            val focus = rig()
            focus.sound.onFocusLost(focus.engine.starts.last())
            assertEquals(listOf("pause", "saved"), focus.music.log)

            val moved = rig()
            moved.sound.onOwnerCommand(ClipOwnerCommand.MOVE)
            assertEquals(listOf("pause", "resumeAfterMove", "saved"), moved.music.log)

            val cast = rig()
            cast.sound.setClipsAllowed(false)
            assertEquals(listOf("pause", "resume", "saved"), cast.music.log)

            val down = rig()
            down.sound.shutdown()
            assertEquals(listOf("pause", "saved"), down.music.log)

            val played = rig()
            played.sound.onOwnerCommand(ClipOwnerCommand.PLAY)
            assertEquals(listOf("pause", "saved"), played.music.log)

            val stopped = rig()
            stopped.sound.stop()
            stopped.sound.stop()
            assertEquals(listOf("pause", "resume", "saved"), stopped.music.log)
        }

    @Test
    fun aLoadTimeoutAlsoSavesOnce() =
        runTest {
            val rig = Rig(this, wants = true)
            rig.sound.play("UC1", sample("a"))
            advanceTimeBy(CLIP_LOAD_TIMEOUT_MS + 1)
            runCurrent()
            assertEquals(listOf("pause", "resume", "saved"), rig.music.log)
        }

    @Test
    fun nothingIsSavedWhileTheHoldContinuesAcrossTaps() =
        runTest {
            val rig = Rig(this, wants = true)
            rig.sound.play("UC1", sample("a"))
            rig.sound.play("UC2", sample("b"))
            rig.sound.play("UC3", sample("c"))
            assertEquals(listOf("pause"), rig.music.log)
            rig.sound.stop()
            assertEquals(listOf("pause", "resume", "saved"), rig.music.log)
        }

    @Test
    fun noSaveWhenTheClipNeverHeldTheMusic() =
        runTest {
            val rig = Rig(this, wants = false)
            rig.sound.play("UC1", sample("a"))
            rig.sound.onOwnerCommand(ClipOwnerCommand.PAUSE)
            rig.sound.play("UC2", sample("b"))
            rig.sound.stop()
            assertEquals(emptyList(), rig.music.log)
        }

    private fun givenBack(rig: Rig) {
        rig.sound.play("UC1", sample("a"))
        rig.sound.onReady(rig.engine.starts.last())
        rig.sound.onEnded(rig.engine.starts.last())
    }

    @Test
    fun givingBackLastsFromTheGiveBackUntilTheMusicReallyPlays() =
        runTest {
            val rig = Rig(this, wants = true)
            rig.sound.play("UC1", sample("a"))
            assertTrue(rig.sound.holdingMusic)
            assertFalse(rig.sound.givingBack)
            assertTrue(rig.sound.keepsMusicOn)
            rig.sound.onReady(rig.engine.starts.last())
            rig.sound.onEnded(rig.engine.starts.last())
            assertFalse(rig.sound.holdingMusic)
            assertTrue(rig.sound.givingBack) // the music has been told to play but is still loading
            assertTrue(rig.sound.keepsMusicOn)
            rig.sound.onMusicPlaying()
            assertFalse(rig.sound.givingBack)
            assertFalse(rig.sound.keepsMusicOn)
            // Playing for real needs no extra save: the one after the hold already said "playing".
            assertEquals(listOf("pause", "resume", "saved"), rig.music.log)
        }

    @Test
    fun givingBackAlsoStartsWhenAMoveGivesTheMusicBack() =
        runTest {
            val rig = Rig(this, wants = true)
            rig.sound.play("UC1", sample("a"))
            rig.sound.onOwnerCommand(ClipOwnerCommand.MOVE)
            assertTrue(rig.sound.givingBack)
            assertTrue(rig.sound.keepsMusicOn)
            rig.sound.onMusicPlaying()
            assertFalse(rig.sound.givingBack)
        }

    @Test
    fun givingBackStartsWhenACastTakesTheClipAway() =
        runTest {
            val rig = Rig(this, wants = true)
            rig.sound.play("UC1", sample("a"))
            rig.sound.setClipsAllowed(false)
            assertTrue(rig.sound.givingBack)
        }

    @Test
    fun givingBackNeverStartsForMusicThatWasPausedBeforeTheClip() =
        runTest {
            val rig = Rig(this, wants = false)
            givenBack(rig)
            assertFalse(rig.sound.givingBack)
            assertFalse(rig.sound.keepsMusicOn)
        }

    @Test
    fun givingBackEndsWhenTheOwnerPausesAndTheStateIsSavedAgain() =
        runTest {
            val rig = Rig(this, wants = true)
            givenBack(rig)
            rig.music.log.clear()
            rig.sound.onOwnerCommand(ClipOwnerCommand.PAUSE)
            assertFalse(rig.sound.givingBack)
            assertEquals(listOf("saved"), rig.music.log) // the save that said "playing" is now wrong
        }

    @Test
    fun givingBackEndsWhenTheMusicGivesUpAndTheStateIsSavedAgain() =
        runTest {
            // A song that will not load, no network, focus refused: the player stops wanting to play.
            val rig = Rig(this, wants = true)
            givenBack(rig)
            rig.music.log.clear()
            rig.music.wants = false
            rig.sound.onMusicIdle()
            assertFalse(rig.sound.givingBack)
            assertEquals(listOf("saved"), rig.music.log)
        }

    @Test
    fun aLateIdleReportWhileTheMusicStillWantsToPlayChangesNothing() =
        runTest {
            val rig = Rig(this, wants = true)
            givenBack(rig)
            rig.sound.onMusicIdle()
            assertTrue(rig.sound.givingBack)
        }

    @Test
    fun givingBackEndsWhenANewClipTakesTheHold() =
        runTest {
            val rig = Rig(this, wants = true)
            givenBack(rig)
            rig.sound.play("UC2", sample("b"))
            assertTrue(rig.sound.holdingMusic)
            assertFalse(rig.sound.givingBack)
            assertTrue(rig.sound.keepsMusicOn) // still counts, now because it is held
            rig.sound.stop()
            assertTrue(rig.sound.givingBack) // and given back again
        }

    @Test
    fun givingBackEndsOnShutdown() =
        runTest {
            val rig = Rig(this, wants = true)
            givenBack(rig)
            rig.sound.shutdown()
            assertFalse(rig.sound.givingBack)
        }

    @Test
    fun givingBackNeverSticksEvenIfNothingEverReportsBack() =
        runTest {
            val rig = Rig(this, wants = true)
            givenBack(rig)
            rig.music.log.clear()
            advanceTimeBy(GIVE_BACK_TIMEOUT_MS - 1)
            runCurrent()
            assertTrue(rig.sound.givingBack)
            advanceTimeBy(2)
            runCurrent()
            assertFalse(rig.sound.givingBack)
            assertEquals(listOf("saved"), rig.music.log)
        }

    @Test
    fun theGiveBackTimeoutOfAnOlderGiveBackDoesNotCutANewOne() =
        runTest {
            val rig = Rig(this, wants = true)
            givenBack(rig)
            advanceTimeBy(GIVE_BACK_TIMEOUT_MS - 1_000)
            runCurrent()
            rig.sound.play("UC2", sample("b"))
            rig.sound.onReady(rig.engine.starts.last())
            rig.sound.onEnded(rig.engine.starts.last())
            assertTrue(rig.sound.givingBack)
            advanceTimeBy(2_000) // the first give-back's timer would have fired now
            runCurrent()
            assertTrue(rig.sound.givingBack)
            advanceTimeBy(GIVE_BACK_TIMEOUT_MS)
            runCurrent()
            assertFalse(rig.sound.givingBack)
        }
}
