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
import kotlin.test.assertTrue

@OptIn(ExperimentalCoroutinesApi::class)
class WebSoundControllerTest {
    private class FakeMusic(
        var wants: Boolean,
    ) : ClipMusic {
        val log = ArrayList<String>()
        override val wantsToPlay: Boolean get() = wants

        override fun pause() {
            wants = false
            log += "pause"
        }

        override fun resume() {
            wants = true
            log += "resume"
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

        override fun start(
            token: Long,
            song: SongItem,
            startMs: Long,
            lengthMs: Long,
        ) {
            starts += token
            pausedWhenStarted += !music.wants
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
    ) {
        val music = FakeMusic(wants)
        val engine = FakeEngine(music)
        val sound = WebSoundController(scope, music, engine)
    }

    @Test
    fun theMusicIsPausedBeforeTheClipStarts() =
        runTest {
            val rig = Rig(this, wants = true)
            rig.sound.play("UC1", sample("a"))
            assertEquals(listOf("pause"), rig.music.log)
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
            assertEquals(listOf("pause", "resume"), rig.music.log)
            assertTrue(rig.engine.stops >= 1)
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
            assertEquals(listOf("pause", "resume"), rig.music.log)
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
            assertEquals(listOf("pause", "resume"), rig.music.log)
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
    fun theOwnerPressingPlayEndsTheClipAndNothingPausesItAgain() =
        runTest {
            val rig = Rig(this, wants = true)
            rig.sound.play("UC1", sample("a"))
            rig.sound.onReady(rig.engine.starts.last())
            rig.music.wants = true // the headset started the music
            rig.sound.onMusicStarted()
            assertEquals(ClipPhase.IDLE, rig.sound.state.value.phase)
            assertEquals(listOf("pause"), rig.music.log)
            assertTrue(rig.music.wants)
            rig.sound.stop()
            assertEquals(listOf("pause"), rig.music.log)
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
        }

    @Test
    fun anotherAppTakingTheSoundLeavesTheMusicPaused() =
        runTest {
            val rig = Rig(this, wants = true)
            rig.sound.play("UC1", sample("a"))
            rig.sound.onReady(rig.engine.starts.last())
            rig.sound.onFocusLost(rig.engine.starts.last())
            assertEquals(ClipPhase.IDLE, rig.sound.state.value.phase)
            assertEquals(listOf("pause"), rig.music.log)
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
}
