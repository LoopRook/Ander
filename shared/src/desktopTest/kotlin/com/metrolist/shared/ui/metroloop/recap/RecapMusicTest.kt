// MetroLoop (Metrolist fork), GPL-3.0.
package com.metrolist.shared.ui.metroloop.recap

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshots.Snapshot
import com.metrolist.shared.model.SongItem
import com.metrolist.shared.ui.playback.PlaybackController
import com.metrolist.shared.ui.playback.PlaybackUiState
import com.metrolist.shared.ui.wrapped.WrappedAudioLibrary
import com.metrolist.shared.ui.wrapped.WrappedAudioPlayer
import com.metrolist.shared.ui.wrapped.WrappedSoundtrack
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import java.lang.reflect.InvocationHandler
import java.lang.reflect.Proxy
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** The recap's music starts by itself, pauses and goes on, and gives the user's own playback back. */
@OptIn(ExperimentalCoroutinesApi::class)
class RecapMusicTest {
    private val own = song("own")
    private val songs = listOf(song("first"), song("second"))

    private fun song(id: String) = SongItem(id, "Song $id", null, emptyList(), null)

    private inner class Voice : WrappedAudioPlayer {
        var path = ""
        var sounds = false
        var starts = 0
        var closed = false

        override suspend fun prepare(path: String) {
            this.path = path
        }

        override fun play() {
            sounds = true
            starts++
        }

        override fun pause() {
            sounds = false
        }

        override fun setVolume(volume: Float) = Unit

        override fun close() {
            sounds = false
            closed = true
        }
    }

    private inner class Story(
        private val test: TestScope,
        ownPlaying: Boolean,
    ) {
        val state = MutableStateFlow(PlaybackUiState(currentSong = own, isPlaying = ownPlaying, queue = listOf(own)))
        var commands = 0L
        var inFront by mutableStateOf(true)
        var phoneBusy = false
        var offline = false
        var focusRefused = false
        var download: CompletableDeferred<Unit>? = null
        val voices = mutableListOf<Voice>()

        val controller =
            Proxy.newProxyInstance(javaClass.classLoader, arrayOf(PlaybackController::class.java)) { proxy, method, args ->
                when (method.name) {
                    "getState", "getPresentationState" -> {
                        state
                    }

                    "getPlaybackVolume" -> {
                        MutableStateFlow(1f)
                    }

                    "getPlaybackCommandGeneration" -> {
                        commands
                    }

                    "togglePlayPause" -> {
                        commands++
                        state.value = state.value.copy(isPlaying = !state.value.isPlaying)
                        null
                    }

                    "hashCode" -> {
                        1
                    }

                    "equals" -> {
                        proxy === args[0]
                    }

                    "toString" -> {
                        "player"
                    }

                    else -> {
                        if (method.isDefault) InvocationHandler.invokeDefault(proxy, method, *(args ?: emptyArray())) else null
                    }
                }
            } as PlaybackController

        private val library =
            object : WrappedAudioLibrary {
                override suspend fun prepare(song: SongItem): String {
                    download?.await()
                    check(!offline)
                    return song.id
                }

                override fun activate() = check(!focusRefused)

                override fun close() = Unit
            }

        val soundtrack =
            WrappedSoundtrack(
                controller,
                { songs },
                test.backgroundScope,
                { library },
                { _, _, _, _ -> Voice().also { voices += it } },
            ).also { it.setAllowed(true) }
        val music = RecapMusic(soundtrack) { phoneBusy }
        val sounding get() = voices.filter { it.sounds }.map { it.path }
        val ownPlays get() = state.value.isPlaying

        init {
            // As rememberWrappedSoundtrack does around the real pages.
            test.backgroundScope.launch { state.collect { soundtrack.onPlaybackChanged(it) } }
            test.runCurrent()
        }

        fun open() {
            test.backgroundScope.launch { music.startByItself(controller) { inFront } }
            settle()
        }

        fun settle() {
            Snapshot.sendApplyNotifications()
            test.runCurrent()
            // The change from one song to the next is timed by the clock on the wall.
            while (soundtrack.loading || voices.count { !it.closed } > 1) {
                if (download?.isCompleted == false) break
                test.advanceTimeBy(20)
                Thread.sleep(1)
            }
            test.runCurrent()
        }
    }

    private fun story(
        ownPlaying: Boolean = false,
        test: Story.() -> Unit,
    ) = runTest { Story(this, ownPlaying).test() }

    @Test
    fun theMusicStartsWhenTheStoryOpens() =
        story {
            open()
            assertEquals(listOf("first"), sounding)
            assertTrue(music.playing)
        }

    @Test
    fun ownPlaybackWaitsAndGoesOnAfterTheStory() =
        story(ownPlaying = true) {
            open()
            assertFalse(ownPlays)
            assertEquals(listOf("first"), sounding)
            soundtrack.stop()
            assertTrue(ownPlays)
            assertEquals(emptyList(), sounding)
        }

    @Test
    fun ownPlaybackThatWasPausedStaysPaused() =
        story {
            open()
            soundtrack.stop()
            assertFalse(ownPlays)
        }

    @Test
    fun theButtonPausesAndGoesOnWithTheSameSong() =
        story(ownPlaying = true) {
            open()
            music.tap()
            settle()
            assertFalse(music.playing)
            assertEquals(emptyList(), sounding)
            assertFalse(ownPlays, "the user's own song must not start in the middle of the story")
            music.tap()
            settle()
            assertEquals(listOf("first"), sounding)
            assertEquals(1, voices.size, "the same voice goes on, not a new one from the start")
            soundtrack.stop()
            assertTrue(ownPlays)
        }

    @Test
    fun leavingWhilePausedGivesOwnPlaybackBack() =
        story(ownPlaying = true) {
            open()
            music.tap()
            soundtrack.stop()
            assertTrue(ownPlays)
        }

    @Test
    fun aPageTurnedWhilePausedStaysSilentUntilTheMusicGoesOn() =
        story {
            open()
            music.tap()
            soundtrack.selectChapter(1, false)
            settle()
            assertEquals(emptyList(), sounding)
            music.tap()
            settle()
            assertEquals(listOf("second"), sounding)
        }

    @Test
    fun aTapWhileTheFirstSongLoadsCallsTheMusicOff() =
        story(ownPlaying = true) {
            download = CompletableDeferred()
            open()
            assertTrue(music.loading)
            music.tap()
            download?.complete(Unit)
            settle()
            assertFalse(music.playing)
            assertTrue(ownPlays)
            assertEquals(0, voices.size)
        }

    @Test
    fun withoutAConnectionItIsSilentAndSaysNothing() =
        story(ownPlaying = true) {
            offline = true
            open()
            assertFalse(music.playing)
            assertFalse(music.failed)
            assertTrue(ownPlays)
            music.tap()
            settle()
            assertTrue(music.failed, "someone who asked for the music is told")
        }

    @Test
    fun duringACallNothingStarts() =
        story {
            phoneBusy = true
            open()
            assertFalse(soundtrack.enabled)
            assertFalse(music.failed)
        }

    @Test
    fun aCallThatComesDuringTheDownloadKeepsItSilent() =
        story(ownPlaying = true) {
            download = CompletableDeferred()
            open()
            phoneBusy = true
            download?.complete(Unit)
            settle()
            assertFalse(soundtrack.enabled)
            assertTrue(ownPlays)
            assertEquals(0L, commands, "the user's own playback was not touched")
        }

    @Test
    fun aRefusedAudioFocusIsSilentAndGivesOwnPlaybackBack() =
        story(ownPlaying = true) {
            focusRefused = true
            open()
            assertEquals(emptyList(), sounding)
            assertFalse(music.failed)
            assertTrue(ownPlays)
        }

    @Test
    fun itWaitsUntilTheStoryIsInFrontButNotForLong() =
        story {
            inFront = false
            open()
            assertFalse(soundtrack.enabled)
            inFront = true
            settle()
            assertEquals(listOf("first"), sounding)
        }

    @Test
    fun aStoryThatWasNotInFrontInTimeStaysSilent() =
        runTest {
            Story(this, false).run {
                inFront = false
                open()
                advanceTimeBy(10_001)
                inFront = true
                settle()
                assertFalse(soundtrack.enabled)
            }
        }

    @Test
    fun aSongTheUserPlayedMeanwhileIsNotTakenOver() =
        story {
            inFront = false
            open()
            controller.togglePlayPause()
            inFront = true
            settle()
            assertFalse(soundtrack.enabled)
            assertTrue(ownPlays)
        }
}
