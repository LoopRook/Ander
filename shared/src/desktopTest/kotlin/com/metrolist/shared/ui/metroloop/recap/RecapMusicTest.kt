// MetroLoop (Metrolist fork), GPL-3.0.
package com.metrolist.shared.ui.metroloop.recap

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.ImageComposeScene
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LifecycleRegistry
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.metrolist.shared.model.SongItem
import com.metrolist.shared.playback.MusicQueueEntry
import com.metrolist.shared.playback.automix.BeatGrid
import com.metrolist.shared.playback.automix.TrackAnalysis
import com.metrolist.shared.ui.playback.PlaybackController
import com.metrolist.shared.ui.playback.PlaybackUiState
import com.metrolist.shared.ui.wrapped.SoundtrackBlend
import com.metrolist.shared.ui.wrapped.WrappedAudioLibrary
import com.metrolist.shared.ui.wrapped.WrappedAudioPlayer
import com.metrolist.shared.ui.wrapped.WrappedSoundtrack
import com.metrolist.shared.ui.wrapped.rememberWrappedSoundtrack
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.testTimeSource
import java.lang.reflect.InvocationHandler
import java.lang.reflect.Proxy
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.seconds
import kotlin.time.TimeSource

/** The recap's music starts by itself, pauses and goes on, and gives the user's own playback back. */
@OptIn(ExperimentalCoroutinesApi::class)
class RecapMusicTest {
    private val own = song("own")
    private var songs = listOf(song("first"), song("second"))

    private fun song(id: String) = SongItem(id, "Song $id", null, emptyList(), null)

    /** Holds every player that is made while it is not done. */
    private var preparing: CompletableDeferred<Unit>? = null

    private inner class Voice : WrappedAudioPlayer {
        var path = ""
        var sounds = false
        var starts = 0
        var loudness = 0f
        var startedAt = 0L
        var closed = false
        var position = 10_000L
        var broken = false
        var length: Long? = null

        override fun durationMs(): Long? = length

        override suspend fun prepare(path: String) {
            preparing?.await()
            this.path = path
        }

        override fun play() {
            sounds = true
            starts++
        }

        override fun pause() {
            sounds = false
        }

        override suspend fun startAt(positionMs: Long): Boolean {
            startedAt = positionMs
            return true
        }

        override fun positionMs(): Long? {
            check(!broken)
            return position.takeUnless { closed }
        }

        override fun setVolume(volume: Float) {
            loudness = volume
        }

        override fun close() {
            sounds = false
            closed = true
        }
    }

    /** Songs that start five seconds in, on a beat that is [waitMs] away. */
    private class OnTheBeat(
        private val waitMs: Long?,
        override val lengthMs: Long = QUICK_MS,
    ) : SoundtrackBlend {
        val ready = mutableListOf<String>()
        var ends = 0
        var measured = 0

        override fun songReady(
            scope: CoroutineScope,
            song: SongItem,
            path: String,
            order: () -> List<String>,
        ) {
            ready += song.id
        }

        override fun startMs(songId: String): Long = 5_000

        override fun waitMs(
            playingId: String,
            positionMs: Long,
        ): Long? = waitMs

        override fun started(
            elapsedMs: Long,
            movedMs: Long,
        ) {
            measured++
        }

        override fun ended() {
            ends++
        }
    }

    private inner class Story(
        private val test: TestScope,
        ownPlaying: Boolean,
        blend: SoundtrackBlend,
        clock: TimeSource = TimeSource.Monotonic,
    ) {
        val state = MutableStateFlow(PlaybackUiState(currentSong = own, isPlaying = ownPlaying, queue = listOf(own)))
        var commands = 0L
        var inFront by mutableStateOf(true)
        var phoneBusy = false
        var offline = false
        var focusRefused = false
        var download: CompletableDeferred<Unit>? = null

        /** Songs that cannot be fetched, and songs that take until they are let through. */
        val broken = mutableSetOf<String>()
        val slow = mutableMapOf<String, CompletableDeferred<Unit>>()
        val voices = mutableListOf<Voice>()

        /** Tells the soundtrack that the song of the voice at this place has played to its end. */
        val ends = mutableListOf<() -> Unit>()
        val fetched = mutableListOf<String>()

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
                    fetched += song.id
                    download?.await()
                    slow[song.id]?.await()
                    check(!offline && song.id !in broken)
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
                { ended, _, _, _ ->
                    ends += ended
                    Voice().also { voices += it }
                },
                clock,
            ).also { it.setAllowed(true) }
        val sound = RecapSound()
        val music = RecapMusic(soundtrack, controller, blend, sound) { phoneBusy }

        /** The story as it is built anew when the user comes back to it from another page of the app. */
        fun rebuilt() =
            WrappedSoundtrack(controller, { songs }, test.backgroundScope, { library }, { ended, _, _, _ ->
                ends += ended
                Voice().also { voices += it }
            })
                .also {
                    it.setAllowed(true)
                    test.backgroundScope.launch { state.collect(it::onPlaybackChanged) }
                }.let { it to RecapMusic(it, controller, RecapBlend(QUICK_MS, null), sound) { phoneBusy } }

        val sounding get() = voices.filter { it.sounds }.map { it.path }
        val ownPlays get() = state.value.isPlaying

        init {
            // As rememberWrappedSoundtrack does around the real pages.
            test.backgroundScope.launch { state.collect { soundtrack.onPlaybackChanged(it) } }
            test.runCurrent()
        }

        fun scope(run: suspend () -> Unit) {
            test.backgroundScope.launch { run() }
        }

        fun open() {
            test.backgroundScope.launch { music.startByItself { inFront } }
            settle()
        }

        /** Shares a page: the sheet opens, the chosen app covers the story, and the user comes back. */
        fun share(meanwhile: () -> Unit = {}) {
            test.backgroundScope.launch { music.whileSharing { true } }
            settle()
            soundtrack.onLeave()
            settle()
            meanwhile()
            settle()
            music.back()
            settle()
        }

        /** A change that never ends must fail its test, not hold up all of them. */
        fun patience() = TimeSource.Monotonic.markNow() + 20.seconds

        fun passes(millis: Long) {
            test.advanceTimeBy(millis)
            test.runCurrent()
        }

        /** Lets the change to the next song run until [until], a little at a time. */
        fun blendUntil(until: () -> Boolean) {
            val limit = patience()
            while (!until()) {
                check(limit.hasNotPassedNow()) { "The blend never got there" }
                test.advanceTimeBy(20)
                test.runCurrent()
                Thread.sleep(2)
            }
        }

        /** A little time, without waiting for a blend to end. */
        fun advance() {
            Snapshot.sendApplyNotifications()
            test.advanceTimeBy(20)
            Thread.sleep(2)
            test.runCurrent()
        }

        fun settle() {
            Snapshot.sendApplyNotifications()
            test.runCurrent()
            // The change from one song to the next is timed by the clock on the wall.
            val limit = patience()
            while (soundtrack.loading || voices.count { !it.closed } > 1) {
                check(limit.hasNotPassedNow()) { "The music never settled" }
                if (download?.isCompleted == false || (voices.all { it.closed } && slow.values.any { !it.isCompleted })) break
                test.advanceTimeBy(20)
                Thread.sleep(1)
            }
            test.runCurrent()
        }
    }

    private fun story(
        ownPlaying: Boolean = false,
        blend: SoundtrackBlend = RecapBlend(QUICK_MS, null),
        test: Story.() -> Unit,
    ) = runTest { Story(this, ownPlaying, blend).test() }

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
    fun theSongsMenuHoldsTheMusicAndGivesItBack() =
        story(ownPlaying = true) {
            open()
            assertEquals("first", music.song?.id)
            music.openMenu()
            settle()
            assertEquals(emptyList(), sounding)
            assertEquals("first", music.song?.id)
            music.menuClosed(goOn = true)
            settle()
            assertEquals(listOf("first"), sounding)
            assertEquals(1, voices.size)
            assertFalse(ownPlays)
        }

    @Test
    fun theMusicGoesOnAfterASongIsAddedToTheQueue() =
        story(ownPlaying = true) {
            open()
            music.openMenu()
            music.addToQueue { state.value = state.value.copy(queue = listOf(own, song("added"))) }
            settle()
            music.menuClosed(goOn = true)
            settle()
            assertEquals(listOf("first"), sounding)
            soundtrack.stop()
            settle()
            assertTrue(ownPlays)
        }

    /** With "no duplicates" on, a song that stood before the user's own moves behind it, and theirs gets a lower number. */
    @Test
    fun theMusicGoesOnWhenTheAddedSongStoodBeforeTheUsersOwn() =
        story(ownPlaying = true) {
            val (added, last) = song("added") to song("last")
            val entries = listOf(added, own, last).mapIndexed { index, song -> MusicQueueEntry(index.toLong(), song) }
            state.value = state.value.copy(queue = entries.map { it.song }, queueEntries = entries, currentQueueIndex = 1)
            open()
            music.openMenu()
            val moved = listOf(entries[1], entries[2], MusicQueueEntry(3, added))
            music.addToQueue {
                state.value = state.value.copy(queue = moved.map { it.song }, queueEntries = moved, currentQueueIndex = 0)
            }
            settle()
            assertTrue(music.menuOpen)
            music.menuClosed(goOn = true)
            settle()
            assertEquals(listOf("first"), sounding)
            soundtrack.stop()
            settle()
            assertTrue(ownPlays)
        }

    /** The user's player loads a song that goes into an empty queue, and stays silent. */
    @Test
    fun theMusicGoesOnWhenTheQueueWasEmpty() =
        story {
            state.value = PlaybackUiState()
            open()
            music.openMenu()
            music.addToQueue {
                commands++
                state.value = PlaybackUiState(currentSong = song("added"), queue = listOf(song("added")), isLoading = true)
            }
            soundtrack.onPlaybackCommand()
            settle()
            music.menuClosed(goOn = true)
            settle()
            assertEquals(listOf("first"), sounding)
            commands++
            soundtrack.onPlaybackCommand()
            state.value = state.value.copy(isLoading = false)
            settle()
            assertEquals(listOf("first"), sounding)
            // The user starts it themselves.
            state.value = state.value.copy(isPlaying = true)
            settle()
            assertEquals(emptyList(), sounding)
            assertTrue(ownPlays)
        }

    @Test
    fun anotherEntryOfTheSameSongIsNotTheUsersPlace() =
        story(ownPlaying = true) {
            val entries = listOf(MusicQueueEntry(0, own), MusicQueueEntry(1, own))
            state.value = state.value.copy(queue = listOf(own, own), queueEntries = entries, currentQueueIndex = 0)
            open()
            state.value = state.value.copy(currentQueueIndex = 1)
            settle()
            assertEquals(emptyList(), sounding)
        }

    /** The share sheet and the app chosen there cover the story; the menu may close before or after that. */
    @Test
    fun sharingFromTheMenuHoldsTheStoryUntilTheUserIsBack() {
        for (closesFirst in listOf(true, false)) {
            story(ownPlaying = true) {
                open()
                music.openMenu()
                music.shareSheetOpened()
                if (closesFirst) music.menuClosed(goOn = true)
                settle()
                assertEquals(emptyList(), sounding)
                soundtrack.onLeave()
                settle()
                assertFalse(ownPlays)
                assertTrue(music.storyWaits)
                assertEquals("first", music.song?.id)
                music.back()
                if (!closesFirst) {
                    settle()
                    assertEquals(emptyList(), sounding)
                    music.menuClosed(goOn = true)
                }
                settle()
                assertEquals(listOf("first"), sounding)
                assertFalse(music.storyWaits)
                assertEquals(1, voices.size)
                // The next time the app is left, the music ends as always.
                soundtrack.onLeave()
                settle()
                assertTrue(ownPlays)
            }
        }
    }

    @Test
    fun leavingTheAppWithTheMenuOpenGivesTheUsersMusicBack() =
        story(ownPlaying = true) {
            open()
            music.openMenu()
            soundtrack.onLeave()
            settle()
            assertTrue(ownPlays)
            music.back()
            assertTrue(music.storyWaits)
            music.menuClosed(goOn = true)
            settle()
            assertFalse(music.storyWaits)
            assertEquals(emptyList(), sounding)
            assertTrue(ownPlays)
        }

    @Test
    fun goingToAnArtistKeepsTheStoryStillAndGivesTheUsersMusicBack() =
        story(ownPlaying = true) {
            open()
            music.openMenu()
            music.menuClosed(goOn = false)
            settle()
            assertTrue(music.storyWaits)
            assertEquals(emptyList(), sounding)
            assertTrue(ownPlays)
            soundtrack.onLeave()
            music.back()
            assertFalse(music.storyWaits)
        }

    /** Turns to the second song and calls [each] while both sound, until only one is left. */
    private fun Story.blend(each: (first: Voice, second: Voice) -> Unit) {
        soundtrack.selectChapter(1, false)
        val limit = patience()
        do {
            check(limit.hasNotPassedNow()) { "The blend never ended" }
            advance()
            if (voices.size == 2 && !voices[0].closed) each(voices[0], voices[1])
        } while (voices.size < 2 || voices.any { it.closed }.not())
    }

    @Test
    fun theLouderSongIsNamedDuringABlend() =
        story(blend = RecapBlend(SLOW_MS, null)) {
            open()
            val named = mutableSetOf<String?>()
            blend { first, second ->
                val song = music.song?.id
                named += song
                assertEquals(if (second.loudness >= first.loudness) "second" else "first", song, "${first.loudness} ${second.loudness}")
            }
            assertEquals(setOf<String?>("first", "second"), named)
        }

    @Test
    fun theMenuCanOpenDuringABlend() =
        story(blend = RecapBlend(SLOW_MS, null)) {
            open()
            var opened = false
            blend { first, second ->
                if (!opened && second.loudness > 0.2f) {
                    opened = true
                    music.openMenu()
                    assertEquals("first", music.song?.id)
                    advance()
                    assertEquals(emptyList(), sounding)
                    assertEquals("first", music.song?.id)
                    music.menuClosed(goOn = true)
                    assertEquals(listOf("first", "second"), sounding)
                }
            }
            assertTrue(opened)
            assertEquals(listOf("second"), sounding)
            assertEquals("second", music.song?.id)
        }

    @Test
    fun whatTheUserPlaysFromTheMenuEndsTheMusic() =
        story(ownPlaying = true) {
            open()
            music.openMenu()
            commands++
            state.value = PlaybackUiState(currentSong = song("chosen"), isPlaying = true, queue = listOf(song("chosen")))
            settle()
            music.menuClosed(goOn = true)
            settle()
            assertEquals(emptyList(), sounding)
            assertEquals(null, music.song)
            assertTrue(ownPlays)
        }

    @Test
    fun leavingFromTheMenuKeepsTheMusicSilent() =
        story {
            open()
            music.openMenu()
            music.menuClosed(goOn = false)
            settle()
            assertEquals(emptyList(), sounding)
            assertEquals(null, music.song)
        }

    @Test
    fun noSongIsNamedWhileTheMusicIsOff() =
        story {
            assertEquals(null, music.song)
            open()
            // T148: paused is not off; the line stays and says so.
            music.tap()
            assertEquals("first", music.song?.id)
            music.tap()
            assertEquals("first", music.song?.id)
            soundtrack.selectChapter(1, false)
            settle()
            assertEquals("second", music.song?.id)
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
    fun duringACallTheButtonStartsNothingEither() =
        story {
            phoneBusy = true
            music.tap()
            settle()
            assertFalse(soundtrack.enabled)
            phoneBusy = false
            music.tap()
            settle()
            music.tap()
            phoneBusy = true
            music.tap()
            assertEquals(emptyList(), sounding)
            phoneBusy = false
            music.tap()
            assertEquals(listOf("first"), sounding)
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
            Story(this, false, RecapBlend(QUICK_MS, null)).run {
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

    /** The owner's bug: a page whose song cannot be fetched is no reason to say that the music failed after a break. */
    @Test
    fun aPageWithoutItsSongIsNoFailureAfterABreak() =
        story {
            broken += "second"
            music.tap()
            settle()
            soundtrack.selectChapter(1, false)
            settle()
            assertEquals(listOf("first"), sounding, "the last page's song goes on")
            soundtrack.stop()
            assertFalse(music.failed)
        }

    @Test
    fun onAPageWhoseSongCannotBeFetchedAnotherOnePlays() =
        story(ownPlaying = true) {
            broken += "first"
            open()
            assertEquals(listOf("second"), sounding)
            assertEquals(1, fetched.count { it == "first" }, "a song that just failed is not fetched again")
            soundtrack.stop()
            music.tap()
            settle()
            assertEquals(listOf("second"), sounding)
            assertFalse(music.failed)
        }

    /** The owner's bug: the opening song was ready, but the story had moved on, and it was thrown away for one still to come. */
    @Test
    fun aSongThatIsReadyPlaysWhileTheNextPagesSongIsFetched() =
        story {
            download = CompletableDeferred()
            slow["second"] = CompletableDeferred()
            open()
            soundtrack.selectChapter(1, false)
            download?.complete(Unit)
            settle()
            assertEquals(listOf("first"), sounding)
            slow.getValue("second").complete(Unit)
            settle()
            assertEquals(listOf("second"), sounding)
        }

    @Test
    fun afterAShareTheMusicGoesOnWhereItWas() =
        story(ownPlaying = true) {
            open()
            share {
                assertEquals(emptyList(), sounding)
                assertFalse(ownPlays, "the user's own song must not start under the share sheet")
            }
            assertEquals(listOf("first"), sounding)
            assertEquals(1, voices.size, "the same voice goes on, nothing is fetched again")
            assertFalse(music.failed)
            soundtrack.stop()
            assertTrue(ownPlays)
        }

    @Test
    fun musicThatWasPausedStaysPausedAfterAShare() =
        story {
            open()
            music.tap()
            share()
            assertEquals(emptyList(), sounding)
            assertFalse(music.failed)
            music.tap()
            settle()
            assertEquals(listOf("first"), sounding)
        }

    /** The app that was shared to played a video, which takes the sound away from Ander. */
    @Test
    fun musicThatAnotherAppEndedStartsAgainAfterAShare() =
        story {
            open()
            share { soundtrack.stop(resume = false) }
            assertEquals(listOf("first"), sounding)
            assertFalse(music.failed)
        }

    @Test
    fun aSongTheUserPlayedDuringAShareIsNotTakenOver() =
        story {
            open()
            share {
                soundtrack.stop(resume = false)
                controller.togglePlayPause()
            }
            assertEquals(emptyList(), sounding)
            assertTrue(ownPlays)
        }

    @Test
    fun duringACallTheMusicWaitsForATapAfterAShare() =
        story {
            open()
            share { phoneBusy = true }
            assertEquals(emptyList(), sounding)
            assertFalse(music.failed)
        }

    /** Leaving any other way still ends the music and gives the user's own playback back, also after an earlier share. */
    @Test
    fun leavingWithoutSharingStillEndsTheMusic() =
        story(ownPlaying = true) {
            open()
            share()
            soundtrack.onLeave()
            assertTrue(ownPlays)
            music.back()
            settle()
            assertEquals(emptyList(), sounding)
            assertFalse(music.failed)
        }

    @Test
    fun aShareThatDidNotOpenIsNoTrip() =
        story(ownPlaying = true) {
            open()
            runCatchingShare()
            soundtrack.onLeave()
            assertTrue(ownPlays)
        }

    /** T139: fifteen pages can have fifteen songs. */
    @Test
    fun everyPageCanHaveItsOwnSong() {
        songs = RecapChapter.entries.map { song(it.name) }
        story {
            open()
            soundtrack.selectChapter(songs.lastIndex, false)
            settle()
            assertEquals(listOf(songs.last().id), sounding)
        }
    }

    @Test
    fun theNextSongWaitsForTheBeatAndStartsAtItsStrongPoint() {
        val blend = OnTheBeat(400)
        story(blend = blend) {
            open()
            assertEquals(5_000, voices.single().startedAt)
            assertEquals(setOf("first", "second"), blend.ready.toSet())
            soundtrack.selectChapter(1, false)
            // The page has turned; the song that plays goes on alone until its beat.
            passes(399)
            assertEquals(listOf("first"), sounding)
            assertEquals(1f, voices.first().loudness)
            passes(2)
            assertEquals(listOf("first", "second"), sounding)
            assertEquals(5_000, voices.last().startedAt)
            settle()
            assertEquals(listOf("second"), sounding)
            soundtrack.stop()
            assertEquals(1, blend.ends)
        }
    }

    @Test
    fun withoutABeatNearbyTheNextSongStartsAtOnce() =
        story(blend = OnTheBeat(null)) {
            open()
            soundtrack.selectChapter(1, false)
            passes(1)
            assertEquals(listOf("first", "second"), sounding)
        }

    @Test
    fun aPauseWhileTheNextSongWaitsForItsBeatHoldsTheChange() =
        story(blend = OnTheBeat(400)) {
            open()
            soundtrack.selectChapter(1, false)
            passes(200)
            music.tap()
            passes(5_000)
            assertEquals(emptyList(), sounding)
            assertEquals(listOf(false, false), voices.map { it.closed }, "the song that was heard is still there")
            assertEquals(1f, voices.first().loudness)
            music.tap()
            passes(1)
            assertEquals(listOf("first"), sounding, "the next song still waits for a beat")
            // The song that plays finds its pace, and then the beat is looked up again.
            passes(1_097)
            assertEquals(listOf("first"), sounding)
            passes(5)
            assertEquals(listOf("first", "second"), sounding)
            settle()
            assertEquals(listOf("second"), sounding)
        }

    /** A tap to pause and one to go on, both before the beat came. */
    @Test
    fun aShortPauseBeforeTheBeatDoesNotStartTheNextSongEarly() =
        story(blend = OnTheBeat(400)) {
            open()
            soundtrack.selectChapter(1, false)
            passes(100)
            music.tap()
            passes(100)
            music.tap()
            passes(250)
            assertEquals(listOf("first"), sounding)
            assertEquals(1, voices.sumOf { it.starts } - 1, "only the first song went on")
            settle()
            assertEquals(listOf("second"), sounding)
        }

    @Test
    fun aPauseInABlendHoldsBothSongsAndIsNoMeasureOfThePhone() {
        val blend = OnTheBeat(0, lengthMs = 1_200)
        story(blend = blend) {
            open()
            soundtrack.selectChapter(1, false)
            blendUntil { voices.size == 2 && voices[1].loudness > 0.1f }
            music.tap()
            passes(40)
            val levels = voices.map { it.loudness }
            // Longer than the whole blend, on the clock on the wall that it goes by.
            Thread.sleep(1_300)
            passes(5_000)
            assertEquals(emptyList(), sounding)
            assertEquals(listOf(false, false), voices.map { it.closed })
            assertEquals(levels, voices.map { it.loudness })
            music.tap()
            passes(1)
            assertEquals(listOf("first", "second"), sounding)
            assertTrue(voices[1].loudness < 0.9f, "the blend goes on where it was, at ${voices[1].loudness}")
            settle()
            assertEquals(listOf("second"), sounding)
            assertEquals(0, blend.measured)
        }
    }

    @Test
    fun aBlendWithoutAPauseIsMeasuredOnce() {
        val blend = OnTheBeat(0, lengthMs = 1_000)
        story(blend = blend) {
            open()
            soundtrack.selectChapter(1, false)
            settle()
            assertEquals(1, blend.measured)
        }
    }

    /** Pages can be turned faster than a blend takes: the sound must not jump back to a song that was nearly gone. */
    @Test
    fun anInterruptedBlendGoesOnFromTheLouderSong() {
        songs = songs + song("third")
        story(blend = RecapBlend(400, null)) {
            open()
            soundtrack.selectChapter(1, false)
            blendUntil { voices.size == 2 && voices[1].loudness > voices[0].loudness }
            val level = voices[1].loudness
            soundtrack.selectChapter(2, false)
            assertEquals(listOf(true, false), voices.map { it.closed })
            assertEquals(level, voices[1].loudness)
            settle()
            assertEquals(listOf("third"), sounding)
            assertEquals(1f, voices.last().loudness)
        }
    }

    @Test
    fun aBlendInterruptedEarlyKeepsTheOldSong() {
        songs = songs + song("third")
        story(blend = RecapBlend(2_000, null)) {
            open()
            soundtrack.selectChapter(1, false)
            blendUntil { voices.size == 2 && voices[1].loudness > 0f }
            assertTrue(voices[0].loudness > voices[1].loudness)
            soundtrack.selectChapter(2, false)
            assertEquals(listOf(false, true), voices.map { it.closed })
        }
    }

    private fun Story.turnTo(page: Int) {
        soundtrack.selectChapter(page, false)
        settle()
    }

    /** T145: two pages with the same song are one song that goes on. */
    @Test
    fun theSameSongOnTheNextPageGoesOnUntouched() {
        songs = listOf(song("first"), song("first"), song("second"))
        story(blend = OnTheBeat(0)) {
            open()
            turnTo(1)
            assertEquals(1, voices.size)
            assertEquals(1, voices.single().starts)
            assertEquals(1f, voices.single().loudness)
        }
    }

    /** T145: the owner's wish: a song that was heard before goes on where it stopped. */
    @Test
    fun aSongThatWasHeardBeforeGoesOnWhereItStopped() {
        songs = listOf(song("first"), song("second"), song("first"))
        story(blend = OnTheBeat(0)) {
            open()
            assertEquals(5_000, voices.last().startedAt)
            voices.last().position = 21_000
            turnTo(1)
            assertEquals(5_000, voices.last().startedAt, "a song that is new still starts at its strong point")
            voices.last().position = 33_000
            turnTo(2)
            assertEquals("first" to 21_000L, voices.last().path to voices.last().startedAt)
            voices.last().position = 40_000
            turnTo(1)
            assertEquals("second" to 33_000L, voices.last().path to voices.last().startedAt)
            turnTo(0)
            assertEquals("first" to 40_000L, voices.last().path to voices.last().startedAt)
        }
    }

    @Test
    fun aSongKeepsItsPlaceWithoutBeats() =
        story {
            open()
            voices.last().position = 21_000
            turnTo(1)
            assertEquals(0, voices.last().startedAt)
            turnTo(0)
            assertEquals(21_000, voices.last().startedAt)
        }

    @Test
    fun aSongKeepsItsPlaceOverAPageTurnedWhilePaused() =
        story {
            open()
            voices.last().position = 21_000
            music.tap()
            turnTo(1)
            music.tap()
            settle()
            turnTo(0)
            assertEquals(21_000, voices.last().startedAt)
        }

    /** T145: the page is turned back before the next song came in; that one was never heard. */
    @Test
    fun aSongThatNeverSoundedHasNoPlace() =
        story(blend = OnTheBeat(400)) {
            open()
            soundtrack.selectChapter(1, false)
            passes(100)
            turnTo(0)
            assertEquals(listOf("first"), sounding)
            assertEquals(1, voices.first().starts)
            turnTo(1)
            assertEquals(5_000, voices.last().startedAt)
        }

    @Test
    fun aSongKeepsItsPlaceWhenTheMusicStopsAndStartsAgain() =
        story {
            open()
            voices.last().position = 21_000
            soundtrack.stop()
            music.tap()
            settle()
            assertEquals(21_000, voices.last().startedAt)
        }

    @Test
    fun aSongThatPlayedToItsEndStartsAgain() =
        story(blend = OnTheBeat(0)) {
            open()
            voices.last().position = 200_000
            ends.last()()
            settle()
            assertEquals(2, voices.size)
            assertEquals(5_000, voices.last().startedAt)
        }

    @Test
    fun aSongThatEndedAsThePageTurnedHasNoPlaceEither() =
        story(blend = OnTheBeat(0)) {
            open()
            voices.last().position = 200_000
            ends.last()()
            turnTo(1)
            assertEquals(listOf("second"), sounding)
            turnTo(0)
            assertEquals("first" to 5_000L, voices.last().path to voices.last().startedAt)
        }

    /** T145: whatever the recap's player does, the user's own music comes back. */
    @Test
    fun aBrokenPlayerStillGivesOwnPlaybackBack() =
        story(ownPlaying = true) {
            open()
            voices.last().broken = true
            soundtrack.stop()
            assertTrue(ownPlays)
            assertFalse(soundtrack.enabled)
            assertTrue(voices.last().closed)
        }

    @Test
    fun aSongThatEndedJustBeforeTheMusicStoppedStartsAgain() =
        story(blend = OnTheBeat(0)) {
            open()
            voices.last().position = 200_000
            ends.last()()
            soundtrack.stop()
            music.tap()
            settle()
            assertEquals(2, voices.size)
            assertEquals(5_000, voices.last().startedAt)
        }

    @Test
    fun twoSongsThatEndInOneBlendBothStartAgain() =
        story(blend = OnTheBeat(0, SLOW_MS)) {
            open()
            soundtrack.selectChapter(1, false)
            blendUntil { voices.size == 2 && voices[1].loudness > 0.1f }
            for (n in 0..1) {
                voices[n].position = 200_000
                ends[n]()
            }
            settle()
            assertEquals("second" to 5_000L, voices.last().path to voices.last().startedAt)
            turnTo(0)
            assertEquals("first" to 5_000L, voices.last().path to voices.last().startedAt)
        }

    /** The page is turned on in the moment that the quieter song ends. */
    @Test
    fun aSongThatEndsAsABlendIsLeftStartsAgain() {
        songs = songs + song("third")
        story(blend = OnTheBeat(0, SLOW_MS)) {
            open()
            soundtrack.selectChapter(1, false)
            blendUntil { voices.size == 2 && voices[1].loudness > voices[0].loudness }
            voices[0].position = 200_000
            ends[0]()
            soundtrack.selectChapter(2, false)
            settle()
            turnTo(0)
            assertEquals("first" to 5_000L, voices.last().path to voices.last().startedAt)
        }
    }

    @Test
    fun aSongTurnedPastInSilenceHasNoPlace() {
        songs = songs + song("third")
        story(blend = OnTheBeat(0)) {
            open()
            voices.last().position = 21_000
            music.tap()
            turnTo(1)
            turnTo(2)
            music.tap()
            settle()
            assertEquals(listOf("third"), sounding)
            turnTo(1)
            assertEquals("second" to 5_000L, voices.last().path to voices.last().startedAt)
            turnTo(0)
            assertEquals("first" to 21_000L, voices.last().path to voices.last().startedAt)
        }
    }

    /** Turned to while the music was paused, and heard after it went on. */
    @Test
    fun aSongFirstHeardAfterAPauseHasAPlace() =
        story(blend = OnTheBeat(0)) {
            open()
            music.tap()
            turnTo(1)
            music.tap()
            settle()
            voices.last().position = 33_000
            turnTo(0)
            turnTo(1)
            assertEquals("second" to 33_000L, voices.last().path to voices.last().startedAt)
        }

    @Test
    fun aSongThatDidNotMoveHasNoPlace() =
        story(blend = OnTheBeat(0)) {
            open()
            turnTo(1)
            voices.last().position = 0
            turnTo(0)
            turnTo(1)
            assertEquals("second" to 5_000L, voices.last().path to voices.last().startedAt)
        }

    /** Both songs of a blend were heard, whichever goes on. */
    @Test
    fun stoppingInABlendKeepsBothPlaces() =
        story(blend = OnTheBeat(0, SLOW_MS)) {
            open()
            soundtrack.selectChapter(1, false)
            blendUntil { voices.size == 2 && voices[1].loudness > 0.1f }
            voices[0].position = 21_000
            voices[1].position = 33_000
            soundtrack.stop()
            music.tap()
            settle()
            assertEquals("second" to 33_000L, voices.last().path to voices.last().startedAt)
            turnTo(0)
            assertEquals("first" to 21_000L, voices.last().path to voices.last().startedAt)
        }

    /** With the recap's own blend: a new song starts at its strong point, one that comes back on the beat where it stopped. */
    @Test
    fun aSongGoesOnFromABeatOfItsOwn() {
        val beats =
            object : RecapSongAnalyzer {
                override suspend fun stored(song: SongItem) =
                    TrackAnalysis(
                        trackId = song.id,
                        durationMs = 180_000,
                        bpm = 120f,
                        beatConfidence = 0.5f,
                        beats = BeatGrid(250, 500f, List(355) { 0 }),
                        audibleStartMs = 100,
                        contentEndMs = 178_000,
                    )

                override suspend fun analyze(
                    song: SongItem,
                    path: String,
                ): TrackAnalysis? = null
            }
        story(blend = RecapBlend(QUICK_MS, beats)) {
            open()
            voices.last().position = 21_000
            turnTo(1)
            assertEquals("second" to 250L, voices.last().path to voices.last().startedAt)
            turnTo(0)
            assertEquals("first" to 20_750L, voices.last().path to voices.last().startedAt)
        }
    }

    /** T145: the places live in the soundtrack. Late numbers for the same year keep it, another year or Metrolist's Wrapped does not. */
    @OptIn(ExperimentalComposeUiApi::class)
    @Test
    fun everyStoryHasASoundtrackOfItsOwn() =
        story {
            var year by mutableStateOf<Int?>(2026)
            var pages by mutableStateOf(songs)
            val seen = mutableListOf<WrappedSoundtrack>()
            val owner =
                object : LifecycleOwner {
                    override val lifecycle = LifecycleRegistry.createUnsafe(this).apply { currentState = Lifecycle.State.RESUMED }
                }
            val scene =
                ImageComposeScene(10, 10) {
                    CompositionLocalProvider(LocalLifecycleOwner provides owner) {
                        val soundtrack = rememberWrappedSoundtrack(controller, pages, 0, false, story = year)
                        SideEffect { if (seen.lastOrNull() !== soundtrack) seen += soundtrack }
                    }
                }
            try {
                var now = 0L

                fun count(): Int {
                    Snapshot.sendApplyNotifications()
                    repeat(3) {
                        now += 20_000_000L
                        scene.render(now)
                    }
                    return seen.size
                }
                assertEquals(1, count())
                pages = pages + song("late")
                assertEquals(1, count())
                year = 2027
                assertEquals(2, count())
                year = null
                assertEquals(3, count())
            } finally {
                scene.close()
            }
        }

    // ---- T148 ----

    /** Taps Watch again on the second and last page. */
    private fun Story.watchAgain() {
        scope { music.startOver { inFront } }
        settle()
        advance()
        settle()
        // The page follows a moment later, as on the screen.
        soundtrack.selectChapter(0, false)
        settle()
    }

    @Test
    fun watchAgainStartsTheMusicOverWhilePlaying() =
        story(blend = OnTheBeat(null)) {
            open()
            soundtrack.selectChapter(1, false)
            settle()
            assertEquals(listOf("second"), sounding)
            watchAgain()
            assertEquals(listOf("first"), sounding)
            // Not at the place where each song was left: the story is a new one.
            assertEquals(5_000L, voices.last().startedAt)
            soundtrack.selectChapter(1, false)
            settle()
            assertEquals(listOf("second"), sounding)
            assertEquals(5_000L, voices.last().startedAt)
        }

    @Test
    fun watchAgainPlaysAfterTheLastSongHasEnded() =
        story(ownPlaying = true) {
            open()
            soundtrack.selectChapter(1, false)
            settle()
            ends.last()()
            settle()
            assertFalse(music.playing)
            watchAgain()
            assertTrue(music.playing)
            assertEquals(listOf("first"), sounding)
            assertFalse(ownPlays)
        }

    @Test
    fun watchAgainPlaysAfterAPause() =
        story {
            open()
            soundtrack.selectChapter(1, false)
            settle()
            music.tap()
            watchAgain()
            assertTrue(music.playing)
            assertEquals(listOf("first"), sounding)
        }

    @Test
    fun watchAgainStartsMusicThatWasOff() =
        story {
            soundtrack.selectChapter(1, false)
            watchAgain()
            assertTrue(music.playing)
            assertEquals(listOf("first"), sounding)
        }

    @Test
    fun watchAgainIsSilentDuringACall() =
        story {
            open()
            soundtrack.selectChapter(1, false)
            settle()
            music.tap()
            phoneBusy = true
            watchAgain()
            assertFalse(music.playing)
            assertEquals(emptyList(), sounding)
            assertFalse(music.storyWaits)
        }

    /** On the test's own clock, with a blend of two seconds; [blend] starts the next song on a beat. */
    private fun timed(
        blend: SoundtrackBlend = RecapBlend(2_000, null),
        test: Story.() -> Unit,
    ) = runTest { Story(this, false, blend, testTimeSource).test() }

    private fun Story.turnsByItself() {
        music.turns(early = true)
        soundtrack.selectChapter(1, false)
    }

    /** The page turns 1.3 seconds after the song was asked for. */
    @Test
    fun theBlendIsHalfDoneWhenThePageTurnsByItself() =
        timed {
            open()
            turnsByItself()
            passes(290)
            assertEquals(listOf("first"), sounding)
            passes(30)
            assertEquals(listOf("first", "second"), sounding)
            passes(980)
            for (voice in voices) assertEquals(0.71f, voice.loudness, 0.04f)
            music.turns(early = false)
            soundtrack.selectChapter(1, false)
            passes(1_100)
            assertEquals(listOf("second"), sounding)
            assertEquals(1f, voices.last().loudness)
            assertEquals(2, voices.size)
        }

    @Test
    fun beforeAPageThatTurnsByItselfThereIsTimeForABeat() {
        timed(OnTheBeat(590, 2_000)) {
            open()
            turnsByItself()
            passes(580)
            assertEquals(listOf("first"), sounding)
            passes(20)
            assertEquals(listOf("first", "second"), sounding)
        }
        // One that is too far off is not waited for; the blend is then in the middle all the same.
        timed(OnTheBeat(610, 2_000)) {
            open()
            turnsByItself()
            passes(290)
            assertEquals(listOf("first"), sounding)
            passes(20)
            assertEquals(listOf("first", "second"), sounding)
        }
    }

    @Test
    fun afterATapABeatIsWaitedForOnlyBriefly() {
        for ((beat, waits) in listOf(400L to true, 410L to false, 1_400L to false)) {
            timed(OnTheBeat(beat, 2_000)) {
                open()
                music.turns(early = false)
                soundtrack.selectChapter(1, false)
                passes(1)
                assertEquals(if (waits) listOf("first") else listOf("first", "second"), sounding, "$beat")
                passes(400)
                assertEquals(listOf("first", "second"), sounding, "$beat")
            }
        }
    }

    /** Paused before the next song sounds, and in the middle of the blend; the page turns meanwhile or not. */
    @Test
    fun aPauseInTheEarlySecondLeavesNoHalfBlend() {
        for (after in listOf(100L, 800L)) {
            for (turned in listOf(false, true)) {
                timed {
                    open()
                    turnsByItself()
                    passes(after)
                    music.tap()
                    passes(60)
                    val levels = voices.map { it.loudness }
                    passes(10_000)
                    assertEquals(emptyList(), sounding, "$after $turned")
                    assertEquals(levels, voices.map { it.loudness }, "$after $turned")
                    if (turned) {
                        music.turns(early = false)
                        soundtrack.selectChapter(1, false)
                    }
                    music.tap()
                    passes(3_500)
                    assertEquals(listOf("second"), sounding, "$after $turned")
                    assertEquals(1f, voices.last().loudness, "$after $turned")
                }
            }
        }
    }

    /** The user turns back in the early second. */
    @Test
    fun turningBackInTheEarlySecondEndsOnThatPagesSong() {
        songs = songs + song("third")
        timed {
            open()
            soundtrack.selectChapter(1, false)
            passes(2_500)
            music.turns(early = true)
            soundtrack.selectChapter(2, false)
            passes(800)
            music.turns(early = false)
            soundtrack.selectChapter(0, false)
            passes(3_000)
            assertEquals(listOf("first"), sounding)
            assertEquals(1f, voices.last().loudness)
        }
    }

    /** Its page still shows while the next song comes in; the button must not start the user's own player then. */
    @Test
    fun theLeadSongsButtonIsTheStorysOwnInTheEarlySecondToo() =
        timed {
            open()
            turnsByItself()
            passes(500)
            assertTrue(music.plays(song("first")))
            assertTrue(music.tapLead(song("first")))
            assertFalse(music.playing)
            assertTrue(music.tapLead(song("first")))
            passes(3_000)
            assertEquals(listOf("second"), sounding)
            assertFalse(music.plays(song("first")))
        }

    /** The song that ended is no longer paused by the user, but a call still keeps the story silent. */
    @Test
    fun aCallAfterTheLastSongHasEndedKeepsTheStorySilent() {
        fun rested(leave: Story.() -> Unit) =
            story {
                open()
                soundtrack.selectChapter(1, false)
                settle()
                ends.last()()
                settle()
                phoneBusy = true
                leave()
                assertFalse(music.playing)
                assertEquals(emptyList(), sounding)
                assertFalse(music.storyWaits)
                // After the call the button plays the page's song.
                phoneBusy = false
                music.tap()
                settle()
                assertTrue(music.playing)
                assertEquals(listOf("first"), sounding)
            }
        rested { watchAgain() }
        rested {
            soundtrack.selectChapter(0, false)
            settle()
        }
    }

    /** The song is there and its player is being made: the user's own playback waits already, and nothing sounds yet. */
    @Test
    fun aPauseWhileTheFirstSongIsMadeReadyLetsThePagesGoOn() =
        story {
            preparing = CompletableDeferred()
            scope { music.startByItself { inFront } }
            repeat(5) { advance() }
            assertTrue(music.storyWaits)
            music.tap()
            repeat(3) { advance() }
            assertTrue(soundtrack.enabled)
            assertFalse(music.playing)
            assertFalse(music.storyWaits)
            preparing?.complete(Unit)
            settle()
            assertEquals(emptyList(), sounding)
        }

    /** The app is left while the music is on its way back: that ends the music, as whenever the app is left. */
    @Test
    fun aReturnThatIsCutShortIsNotTriedAgain() =
        story(ownPlaying = true) {
            open()
            music.leaveFor()
            settle()
            val (track, again) = rebuilt()
            download = CompletableDeferred()
            var back: Job? = null
            scope {
                back = currentCoroutineContext()[Job]
                again.comeBack { true }
            }
            repeat(5) { advance() }
            assertTrue(again.storyWaits)
            back?.cancel()
            track.stop()
            repeat(3) { advance() }
            assertFalse(again.storyWaits)
            download?.complete(Unit)
            scope { again.comeBack { true } }
            repeat(30) { advance() }
            assertFalse(again.playing)
            assertTrue(ownPlays)
        }

    @Test
    fun theLineUnderTheMenuSaysWhatItSaidBefore() =
        story {
            open()
            assertFalse(music.showsPaused)
            music.openMenu()
            assertFalse(music.showsPaused, "it played")
            music.menuClosed(goOn = true)
            settle()
            music.tap()
            assertTrue(music.showsPaused)
            music.openMenu()
            assertTrue(music.showsPaused, "it was paused")
            music.menuClosed(goOn = false)
            assertEquals(null, sound.away, "paused music stays off after a trip")
        }

    /** The first page's time is counted from its first song on. */
    @Test
    fun thePagesWaitForTheFirstSong() =
        story {
            download = CompletableDeferred()
            open()
            passes(7_000)
            assertTrue(music.storyWaits)
            download?.complete(Unit)
            settle()
            advance()
            assertEquals(listOf("first"), sounding)
            assertFalse(music.storyWaits)
        }

    @Test
    fun thePagesNeverWaitLongForASong() =
        story {
            download = CompletableDeferred()
            open()
            assertTrue(music.storyWaits)
            passes(8_100)
            assertFalse(music.storyWaits)
        }

    @Test
    fun thePagesDoNotWaitForMusicThatCannotStart() {
        story {
            phoneBusy = true
            open()
            advance()
            assertFalse(music.storyWaits, "a call")
        }
        story {
            offline = true
            open()
            advance()
            assertFalse(music.storyWaits, "no connection")
        }
        story {
            soundtrack.setAllowed(false)
            open()
            passes(1_100)
            assertFalse(music.storyWaits, "the music is not allowed")
        }
        story {
            download = CompletableDeferred()
            open()
            music.tap()
            advance()
            assertFalse(music.storyWaits, "turned off by a tap")
        }
    }

    @Test
    fun theLeadSongsButtonIsTheStorysOwnWhileItPlaysThatSong() =
        story(ownPlaying = true) {
            assertFalse(music.tapLead(song("first")), "without the story's music it plays the song for real")
            open()
            assertTrue(music.plays(song("first")))
            assertFalse(music.plays(song("second")))
            assertTrue(music.tapLead(song("first")))
            assertFalse(music.plays(song("first")))
            assertEquals(emptyList(), sounding)
            assertFalse(ownPlays)
            assertTrue(music.tapLead(song("first")))
            assertEquals(listOf("first"), sounding)
            assertEquals(1, voices.size)
            assertFalse(music.tapLead(song("second")))
        }

    @Test
    fun aMenuOverPausedMusicLeavesItPaused() =
        story {
            open()
            music.tap()
            music.openMenu()
            assertTrue(music.menuOpen)
            music.menuClosed(goOn = true)
            settle()
            assertFalse(music.playing)
            assertEquals("first", music.song?.id)
        }

    /** The page is built anew when the user comes back from an artist, so nothing but [RecapSound] is left of it. */
    private fun Story.goToAnArtist(meanwhile: () -> Unit = {}): RecapMusic {
        open()
        voices.last().position = 21_000
        music.openMenu()
        music.menuClosed(goOn = false)
        settle()
        assertTrue(ownPlays)
        meanwhile()
        val (_, again) = rebuilt()
        scope { again.comeBack { true } }
        repeat(30) { advance() }
        return again
    }

    @Test
    fun theMusicGoesOnWhenTheUserIsBackFromAnArtist() =
        story(ownPlaying = true) {
            val again = goToAnArtist()
            assertTrue(again.playing)
            assertFalse(again.storyWaits)
            assertEquals(listOf("first"), sounding)
            assertEquals(21_000, voices.last().startedAt)
            assertFalse(ownPlays)
        }

    @Test
    fun whatTheUserPlayedAtTheArtistsIsNotTakenOver() =
        story(ownPlaying = true) {
            val again = goToAnArtist { commands++ }
            assertFalse(again.playing)
            assertFalse(again.storyWaits)
            assertTrue(ownPlays)
        }

    @Test
    fun musicThatWasPausedStaysOffAfterATrip() =
        story {
            open()
            music.tap()
            music.leaveFor()
            settle()
            val (_, again) = rebuilt()
            scope { again.comeBack { true } }
            repeat(10) { advance() }
            assertFalse(again.playing)
        }

    @Test
    fun theLastPagesSongEndsAndRests() =
        story(ownPlaying = true) {
            open()
            turnTo(1)
            ends.last()()
            settle()
            assertFalse(music.playing)
            assertEquals(2, voices.size, "it does not start again by itself")
            assertEquals("second", music.song?.id)
            assertFalse(ownPlays, "the user's own music waits until the story is left")
            music.tap()
            settle()
            assertEquals(listOf("second"), sounding)
            assertEquals(0, voices.last().startedAt)
            soundtrack.stop()
            assertTrue(ownPlays)
        }

    @Test
    fun aPageTurnedBackFromTheRestPlaysAgain() =
        story {
            open()
            turnTo(1)
            ends.last()()
            settle()
            turnTo(0)
            assertTrue(music.playing)
            assertEquals(listOf("first"), sounding)
        }

    @Test
    fun theLastSongFadesOutBeforeItEnds() =
        story {
            open()
            turnTo(1)
            val last = voices.last()
            last.length = 60_000
            last.position = 30_000
            passes(1_000)
            assertEquals(1f, last.loudness)
            last.position = 58_500
            passes(1_000)
            assertTrue(last.loudness in 0.3f..0.7f, "${last.loudness}")
            last.position = 60_000
            passes(1_000)
            assertEquals(0f, last.loudness)
        }

    /** Other pages' songs go round as before. */
    @Test
    fun onlyTheLastPagesSongFadesAndRests() =
        story {
            open()
            voices.last().length = 60_000
            voices.last().position = 59_900
            passes(1_000)
            assertEquals(1f, voices.last().loudness)
            ends.last()()
            settle()
            assertTrue(music.playing)
            assertEquals(2, voices.size)
        }

    /** The analysis is on the phone already but takes a moment to read; the song must not start before that. */
    @Test
    fun aSongWaitsForTheBeatsThePhoneAlreadyKnows() {
        val grid =
            TrackAnalysis(
                trackId = "s",
                durationMs = 180_000,
                bpm = 120f,
                beatConfidence = 0.5f,
                beats = BeatGrid(250, 500f, List(355) { 0 }),
                audibleStartMs = 100,
                contentEndMs = 178_000,
                introEndMs = 12_100,
            )
        val slow =
            object : RecapSongAnalyzer {
                override suspend fun stored(song: SongItem): TrackAnalysis {
                    kotlinx.coroutines.delay(100)
                    return grid
                }

                override suspend fun analyze(
                    song: SongItem,
                    path: String,
                ): TrackAnalysis? = null
            }
        story(blend = RecapBlend(QUICK_MS, slow)) {
            open()
            assertEquals(strongPoint(grid), voices.single().startedAt)
        }
    }

    private fun Story.runCatchingShare() {
        var opened = true
        runBlocking { opened = music.whileSharing { false } }
        assertFalse(opened)
    }

    private companion object {
        /** A blend that does not hold the tests up. */
        const val QUICK_MS = 60L
        const val SLOW_MS = 400L
    }
}
