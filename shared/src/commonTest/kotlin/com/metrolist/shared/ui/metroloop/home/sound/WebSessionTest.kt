/*
 * MetroLoop (Metrolist fork), GPL-3.0.
 * T88: the web session's rules. Invented artists and songs only.
 */

package com.metrolist.shared.ui.metroloop.home.sound

import com.metrolist.shared.model.ArtistItem
import com.metrolist.shared.model.ArtistTiny
import com.metrolist.shared.model.SongItem
import com.metrolist.shared.ui.metroloop.home.picks.Sample
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

@OptIn(ExperimentalCoroutinesApi::class)
class WebSessionTest {
    private class FakeSound : WebSound {
        val mutable = MutableStateFlow(WebSoundState())
        override val state: StateFlow<WebSoundState> = mutable
        val calls = mutableListOf<String>()

        override fun progress(): Float = 0f

        override fun play(
            artistId: String,
            sample: Sample,
        ) {
            calls += "play:$artistId:${sample.lengthMs}"
            mutable.value =
                mutable.value.copy(phase = ClipPhase.PLAYING, artistId = artistId, song = sample.song, lengthMs = sample.lengthMs)
        }

        override fun pause() {
            calls += "pause"
            endClip()
        }

        override fun stop() {
            calls += "stop"
            endClip()
        }

        private fun endClip() {
            if (mutable.value.phase == ClipPhase.LOADING || mutable.value.phase == ClipPhase.PLAYING) {
                mutable.value = WebSoundState(clipsAllowed = mutable.value.clipsAllowed)
            }
        }

        override fun fullSong(
            artistId: String,
            song: SongItem,
        ) {
            calls += "full:$artistId"
            mutable.value = WebSoundState(ClipPhase.FULL_SONG, artistId, song, clipsAllowed = mutable.value.clipsAllowed)
        }

        override fun warmUp(song: SongItem) {
            calls += "warm:${song.id}"
        }
    }

    private class FakeHost(
        override val sound: FakeSound?,
    ) : WebSessionHost {
        var pauseToggles = 0

        override fun toggleFullSongPause() {
            pauseToggles++
        }

        override fun fullSongProgress(): Float = 0f

        override val playing: StateFlow<Boolean> = MutableStateFlow(true)
    }

    private class Rig(
        scope: TestScope,
        val sound: FakeSound = FakeSound(),
        var seconds: Int = 15,
        withSound: Boolean = true,
    ) {
        val host = FakeHost(if (withSound) sound else null)
        val likes = mutableListOf<String>()
        val liked = mutableSetOf<String>()
        val session =
            WebSession(
                scope = scope,
                host = { host },
                sampleSeconds = { seconds },
                toggleLike = { song ->
                    likes += song.id
                    if (!liked.remove(song.id)) liked += song.id
                    song.id in liked
                },
            )
    }

    private fun artist(n: Int) = ArtistItem("UC$n", "Artist $n", "pic$n")

    private fun sample(
        n: Int,
        seconds: Int = 200,
        lengthMs: Long = 15_000,
    ) = Sample(
        SongItem("song$n", "Song $n", null, listOf(ArtistTiny("UC$n", "Artist $n")), null, duration = seconds.toLong()),
        60_000,
        lengthMs,
    )

    private fun TestScope.rig() = Rig(this)

    private fun Rig.start() {
        session.onWeb(artist(1), sample(1))
        session.onViewFraction(1f)
        sound.calls.clear()
    }

    private fun Rig.plays() = sound.calls.filter { it.startsWith("play:") }

    @Test
    fun anOuterTapWaitsAndTheSampleThenPlaysOnce() =
        runTest {
            val r = rig()
            r.start()
            r.session.onOuterTap(artist(2))
            assertEquals(
                artist(2).id,
                r.session.state.value.pending
                    ?.artistId,
            )
            assertTrue(r.plays().isEmpty())
            r.session.onWeb(artist(2), sample(2))
            assertEquals(listOf("play:UC2:15000"), r.plays())
            assertNull(r.session.state.value.pending)
            // The same answer again (a refresh of the picks) plays nothing more.
            r.session.onWeb(artist(2), sample(2))
            assertEquals(1, r.plays().size)
        }

    @Test
    fun aLaterTapAlwaysWinsAndAnOlderAnswerNeverPlays() =
        runTest {
            val r = rig()
            r.start()
            r.session.onOuterTap(artist(2))
            r.session.onOuterTap(artist(3))
            r.session.onWeb(artist(2), sample(2))
            assertTrue(r.plays().isEmpty())
            r.session.onWeb(artist(3), sample(3))
            assertEquals(listOf("play:UC3:15000"), r.plays())
        }

    @Test
    fun aSampleThatComesAfterTheLoadLimitNeverPlays() =
        runTest {
            val r = rig()
            r.start()
            r.session.onOuterTap(artist(2))
            advanceTimeBy(CLIP_LOAD_TIMEOUT_MS + 1)
            runCurrent()
            assertNull(r.session.state.value.pending)
            r.session.onWeb(artist(2), sample(2))
            assertTrue(r.plays().isEmpty())
        }

    @Test
    fun aSampleJustInsideTheLimitPlays() =
        runTest {
            val r = rig()
            r.start()
            r.session.onOuterTap(artist(2))
            advanceTimeBy(CLIP_LOAD_TIMEOUT_MS - 1)
            runCurrent()
            r.session.onWeb(artist(2), sample(2))
            assertEquals(1, r.plays().size)
        }

    @Test
    fun anArtistWithNoSamplePlaysNothingAndTheOldClipEnds() =
        runTest {
            val r = rig()
            r.start()
            r.session.onMiddleTap()
            assertEquals(1, r.plays().size)
            r.sound.calls.clear()
            r.session.onOuterTap(artist(2))
            // The old clip goes on until the web has moved.
            assertTrue("stop" !in r.sound.calls)
            r.session.onWeb(artist(2), null)
            assertEquals(listOf("stop"), r.sound.calls)
            assertTrue(r.plays().isEmpty())
        }

    @Test
    fun afterAMoveTheCardHeartAndFullSongBelongToTheNewArtist() =
        runTest {
            val r = rig()
            r.start()
            r.session.onMiddleTap()
            r.sound.calls.clear()
            r.session.onOuterTap(artist(2))
            r.session.onWeb(artist(2), sample(2))
            val v = r.session.view(r.sound.state.value, fullSongPlaying = false)
            assertEquals("UC2", v.artistId)
            assertEquals("Artist 2", v.artistName)
            assertEquals("Song 2", v.songTitle)
            assertEquals(listOf("play:UC2:15000"), r.plays())
            r.session.onHeartTap()
            assertEquals(listOf("song2"), r.likes)
            r.session.onFullSongTap()
            assertTrue("full:UC2" in r.sound.calls)
            assertFalse("full:UC1" in r.sound.calls)
        }

    @Test
    fun anOlderWebAnswerWhileANewerTapWaitsNeverShowsItsCardOrActsAsIt() =
        runTest {
            val r = rig()
            r.start()
            r.session.onMiddleTap()
            r.sound.calls.clear()
            r.session.onOuterTap(artist(2))
            r.session.onOuterTap(artist(3))
            r.session.onWeb(artist(2), sample(2))
            val v = r.session.view(r.sound.state.value, fullSongPlaying = false)
            assertFalse(v.hasCard)
            assertTrue(r.plays().isEmpty())
            r.session.onHeartTap()
            r.session.onFullSongTap()
            assertTrue(r.likes.isEmpty())
            assertFalse("full:UC2" in r.sound.calls)
            r.session.onWeb(artist(3), sample(3))
            val done = r.session.view(r.sound.state.value, fullSongPlaying = false)
            assertEquals("UC3", done.artistId)
            assertEquals("Song 3", done.songTitle)
            assertEquals(listOf("play:UC3:15000"), r.plays())
        }

    @Test
    fun theOldClipGoesOnUntilTheNextOneStartsSoTheMusicIsHeldOnce() =
        runTest {
            val r = rig()
            r.start()
            r.session.onMiddleTap()
            r.sound.calls.clear()
            r.session.onOuterTap(artist(2))
            r.session.onWeb(artist(2), sample(2))
            // One play replaces the clip: no stop in between.
            assertEquals(listOf("play:UC2:15000"), r.sound.calls)
        }

    @Test
    fun aMoveThatDidNotHappenStopsWaitingAndLeavesTheClipOfTheStillShownArtist() =
        runTest {
            val r = rig()
            r.start()
            r.session.onMiddleTap()
            r.sound.calls.clear()
            r.session.onOuterTap(artist(2))
            r.session.onMoveFinished("UC2", moved = false)
            assertNull(r.session.state.value.pending)
            assertTrue(r.sound.calls.isEmpty())
        }

    @Test
    fun aMoveThatFinishedLeavesTheWaitingToTheSample() =
        runTest {
            val r = rig()
            r.start()
            r.session.onOuterTap(artist(2))
            r.session.onMoveFinished("UC2", moved = true)
            assertEquals(
                "UC2",
                r.session.state.value.pending
                    ?.artistId,
            )
        }

    @Test
    fun clipsNotAllowedMeansAnOuterTapOnlyMovesTheWeb() =
        runTest {
            val r = rig()
            r.start()
            r.sound.mutable.value = WebSoundState(clipsAllowed = false)
            r.session.onOuterTap(artist(2))
            assertNull(r.session.state.value.pending)
            r.session.onWeb(artist(2), sample(2))
            r.session.onMiddleTap()
            assertTrue(r.sound.calls.isEmpty())
        }

    @Test
    fun clipsNotAllowedKeepsFullSongAndTheHeart() =
        runTest {
            val r = rig()
            r.start()
            r.sound.mutable.value = WebSoundState(clipsAllowed = false)
            r.session.onFullSongTap()
            assertEquals(listOf("full:UC1"), r.sound.calls)
            r.session.onHeartTap()
            assertEquals(listOf("song1"), r.likes)
        }

    @Test
    fun theMiddlePausesAClipThatPlays() =
        runTest {
            val r = rig()
            r.start()
            r.session.onMiddleTap()
            r.session.onMiddleTap()
            assertEquals(listOf("play:UC1:15000", "pause"), r.sound.calls)
        }

    @Test
    fun theMiddlePlaysTheClipAgainWhenNothingPlays() =
        runTest {
            val r = rig()
            r.start()
            r.session.onMiddleTap()
            r.session.onMiddleTap()
            r.session.onMiddleTap()
            assertEquals(2, r.plays().size)
        }

    @Test
    fun theMiddleDoesNothingWithoutASample() =
        runTest {
            val r = rig()
            r.session.onWeb(artist(1), null)
            r.session.onMiddleTap()
            assertTrue(r.sound.calls.isEmpty())
        }

    @Test
    fun theMiddlePausesAndResumesAFullSongForThatArtist() =
        runTest {
            val r = rig()
            r.start()
            r.session.onFullSongTap()
            r.session.onMiddleTap()
            r.session.onMiddleTap()
            assertEquals(2, r.host.pauseToggles)
            assertEquals(listOf("full:UC1"), r.sound.calls)
        }

    @Test
    fun aFullSongForAnotherArtistLeavesTheMiddleToTheClip() =
        runTest {
            val r = rig()
            r.start()
            r.session.onFullSongTap()
            r.session.onOuterTap(artist(2))
            r.session.onWeb(artist(2), sample(2))
            r.session.onMiddleTap()
            assertEquals(0, r.host.pauseToggles)
            assertTrue(r.plays().isNotEmpty())
        }

    @Test
    fun theFullSongButtonDoesNothingWhileThatSongPlays() =
        runTest {
            val r = rig()
            r.start()
            r.session.onFullSongTap()
            r.session.onFullSongTap()
            assertEquals(listOf("full:UC1"), r.sound.calls)
        }

    @Test
    fun theMiddleCancelsAWaitingTap() =
        runTest {
            val r = rig()
            r.start()
            r.session.onOuterTap(artist(2))
            r.session.onMiddleTap()
            assertNull(r.session.state.value.pending)
            r.session.onWeb(artist(2), sample(2))
            assertTrue(r.plays().isEmpty())
        }

    @Test
    fun lessThanAQuarterInViewEndsTheClipAndCancelsAWaitingTap() =
        runTest {
            val r = rig()
            r.start()
            r.session.onMiddleTap()
            r.session.onOuterTap(artist(2))
            r.session.onViewFraction(0.24f)
            assertNull(r.session.state.value.pending)
            assertEquals("stop", r.sound.calls.last())
            r.session.onWeb(artist(2), sample(2))
            assertEquals(1, r.plays().size)
        }

    @Test
    fun exactlyAQuarterInViewStaysIn() =
        runTest {
            val r = rig()
            r.start()
            r.session.onViewFraction(0.25f)
            assertFalse("stop" in r.sound.calls)
        }

    @Test
    fun leavingHomeEndsTheClipButNotTheFullSong() =
        runTest {
            val r = rig()
            r.start()
            r.session.onMiddleTap()
            r.session.onLeaveHome()
            assertEquals(ClipPhase.IDLE, r.sound.state.value.phase)
            r.session.onFullSongTap()
            r.session.onLeaveHome()
            r.session.onViewFraction(0.1f)
            assertEquals(ClipPhase.FULL_SONG, r.sound.state.value.phase)
        }

    @Test
    fun comingIntoViewWarmsUpOnceWithTheMiddleSong() =
        runTest {
            val r = rig()
            r.session.onWeb(artist(1), sample(1))
            r.session.onViewFraction(0.5f)
            r.session.onViewFraction(0.6f)
            assertEquals(listOf("warm:song1"), r.sound.calls)
            r.session.onViewFraction(0.1f)
            r.session.onViewFraction(0.5f)
            assertEquals(listOf("warm:song1", "stop", "warm:song1"), r.sound.calls)
        }

    @Test
    fun theWarmUpWaitsForASampleWhenThereIsNoneYet() =
        runTest {
            val r = rig()
            r.session.onWeb(artist(1), null)
            r.session.onViewFraction(1f)
            assertTrue(r.sound.calls.isEmpty())
            r.session.onWeb(artist(1), sample(1))
            assertEquals(listOf("warm:song1"), r.sound.calls)
        }

    @Test
    fun noPlayerMeansNoSoundAndNoWaiting() =
        runTest {
            val r = Rig(this, withSound = false)
            r.session.onWeb(artist(1), sample(1))
            r.session.onViewFraction(1f)
            r.session.onOuterTap(artist(2))
            r.session.onMiddleTap()
            r.session.onFullSongTap()
            assertNull(r.session.state.value.pending)
            assertTrue(r.sound.calls.isEmpty())
        }

    @Test
    fun theClipLengthSettingIsReadAtEachPlayWithNoNewRequest() =
        runTest {
            val r = rig()
            r.start()
            r.seconds = 30
            r.session.onMiddleTap()
            assertEquals(listOf("play:UC1:30000"), r.sound.calls)
            r.session.onMiddleTap()
            r.seconds = 10
            r.session.onMiddleTap()
            assertEquals("play:UC1:10000", r.sound.calls.last())
        }

    @Test
    fun theTrailKeepsArtistsOldestFirstAndSurvivesAnOpenedPage() =
        runTest {
            val r = rig()
            r.start()
            r.session.onOuterTap(artist(2))
            r.session.onWeb(artist(2), sample(2))
            r.session.onLeaveHome()
            r.session.onViewFraction(1f)
            r.session.onOuterTap(artist(1))
            r.session.onWeb(artist(1), sample(1))
            assertEquals(
                listOf("UC1", "UC2"),
                r.session.state.value.trail.artists
                    .map { it.id },
            )
            assertEquals("UC1", r.session.state.value.trail.currentId)
        }

    @Test
    fun aTapOnTheTrailPlaysLikeAnyTap() =
        runTest {
            val r = rig()
            r.start()
            r.session.onOuterTap(artist(2))
            r.session.onWeb(artist(2), sample(2))
            r.sound.calls.clear()
            r.session.onOuterTap(artist(1))
            r.session.onWeb(artist(1), sample(1))
            assertEquals(listOf("play:UC1:15000"), r.plays())
        }

    @Test
    fun theHeartLikesTheSongAndRingsTheArtistOnTheTrail() =
        runTest {
            val r = rig()
            r.start()
            r.session.onHeartTap()
            assertEquals(listOf("song1"), r.likes)
            assertTrue(
                r.session.state.value.trail.artists
                    .single()
                    .liked,
            )
            assertTrue(r.session.view(WebSoundState(), false).liked)
            r.session.onHeartTap()
            assertFalse(
                r.session.state.value.trail.artists
                    .single()
                    .liked,
            )
        }

    @Test
    fun aLikeMadeElsewhereRingsTheArtistToo() =
        runTest {
            val r = rig()
            r.start()
            r.session.onOuterTap(artist(2))
            r.session.onWeb(artist(2), sample(2))
            r.session.onLikedIds(setOf("song1"))
            val ring =
                r.session.state.value.trail.artists
                    .associate { it.id to it.liked }
            assertEquals(mapOf("UC1" to true, "UC2" to false), ring)
            r.session.onLikedIds(emptySet())
            assertTrue(
                r.session.state.value.trail.artists
                    .none { it.liked },
            )
        }

    @Test
    fun anArtistVisitedWithALikedSongStartsWithARing() =
        runTest {
            val r = rig()
            r.session.onLikedIds(setOf("song1"))
            r.session.onWeb(artist(1), sample(1))
            assertTrue(
                r.session.state.value.trail.artists
                    .single()
                    .liked,
            )
        }

    // ---- what the card and the line show ----

    private fun view(
        sound: WebSoundState,
        pending: PendingTap? = null,
        liked: Boolean = false,
        fullPlaying: Boolean = true,
        centre: ArtistItem? = artist(1),
        sample: Sample? = sample(1),
    ) = webCardView(centre, sample, sound, pending, liked, fullPlaying)

    @Test
    fun theCardShowsTheSongAndArtistAndTheLineWaitsQuietly() {
        val v = view(WebSoundState())
        assertEquals("Song 1", v.songTitle)
        assertEquals("Artist 1", v.artistName)
        assertEquals(LineKind.NONE, v.line)
        assertEquals(MiddleState.QUIET, v.middle)
    }

    @Test
    fun loadingDrawsAtMostAFaintLineAndNoSpinnerState() {
        val v = view(WebSoundState(ClipPhase.LOADING, "UC1"))
        assertEquals(LineKind.FAINT, v.line)
        assertEquals(MiddleState.LOADING, v.middle)
        assertTrue(v.clipOn)
    }

    @Test
    fun aPlayingClipDrawsItsLineAndTheMiddleSaysItPlays() {
        val v = view(WebSoundState(ClipPhase.PLAYING, "UC1"))
        assertEquals(LineKind.CLIP, v.line)
        assertEquals(MiddleState.CLIP, v.middle)
    }

    @Test
    fun aClipOfAnotherArtistDrawsNothingOnThisMiddle() {
        val v = view(WebSoundState(ClipPhase.PLAYING, "UC9"))
        assertEquals(LineKind.NONE, v.line)
        assertFalse(v.clipOn)
    }

    @Test
    fun aFullSongShowsItsStateAndWhetherItPlaysOrIsPaused() {
        val on = view(WebSoundState(ClipPhase.FULL_SONG, "UC1"), fullPlaying = true)
        assertTrue(on.fullSongOn)
        assertEquals(LineKind.FULL, on.line)
        assertEquals(MiddleState.FULL_PLAYING, on.middle)
        assertEquals(MiddleState.FULL_PAUSED, view(WebSoundState(ClipPhase.FULL_SONG, "UC1"), fullPlaying = false).middle)
        assertFalse(view(WebSoundState(ClipPhase.FULL_SONG, "UC9")).fullSongOn)
    }

    @Test
    fun whileATapWaitsForItsWebTheCardIsCalmAndEmpty() {
        val v = view(WebSoundState(ClipPhase.PLAYING, "UC1"), pending = PendingTap("UC2", 1))
        assertFalse(v.hasCard)
        assertNull(v.songTitle)
        assertEquals(LineKind.NONE, v.line)
    }

    @Test
    fun clipsNotAllowedIsPassedToTheStyles() {
        assertFalse(view(WebSoundState(clipsAllowed = false)).clipsAllowed)
    }

    // ---- the review's fixes (H1, H2, H3, M5, M6, L4) ----

    @Test
    fun noClipStartsWhileLessThanAQuarterIsInView() =
        runTest {
            val r = rig()
            r.start()
            r.session.onViewFraction(0.1f)
            r.sound.calls.clear()
            // An outer tap out of view only moves the web: nothing waits, nothing plays.
            r.session.onOuterTap(artist(2))
            assertNull(r.session.state.value.pending)
            r.session.onWeb(artist(2), sample(2))
            r.session.onMiddleTap()
            assertTrue(r.plays().isEmpty())
        }

    @Test
    fun aSampleThatArrivesAfterTheWebScrolledOutOfViewNeverPlays() =
        runTest {
            val r = rig()
            r.start()
            r.session.onOuterTap(artist(2))
            r.session.onViewFraction(0.2f)
            r.session.onWeb(artist(2), sample(2))
            assertTrue(r.plays().isEmpty())
            assertNull(r.session.state.value.pending)
        }

    @Test
    fun theMiddleStillStopsAClipOutOfViewButNeverStartsOne() =
        runTest {
            val r = rig()
            r.start()
            r.session.onMiddleTap()
            r.session.onViewFraction(0.1f)
            assertEquals(ClipPhase.IDLE, r.sound.state.value.phase)
            r.session.onMiddleTap()
            assertEquals(1, r.plays().size)
        }

    @Test
    fun aFullSongStartsOutOfView() =
        runTest {
            val r = rig()
            r.start()
            r.session.onViewFraction(0f)
            r.session.onFullSongTap()
            assertEquals(ClipPhase.FULL_SONG, r.sound.state.value.phase)
        }

    @Test
    fun afterLeavingHomeTheSessionLearnsTheViewOnlyWhenTheStyleTellsIt() =
        runTest {
            val r = rig()
            r.start()
            r.session.onLeaveHome()
            val before = r.session.resync.value
            r.session.onHomeBack()
            assertEquals(before + 1, r.session.resync.value)
            // The style tells the true fraction again, even though its own last value did not change.
            r.session.onOuterTap(artist(2))
            assertNull(r.session.state.value.pending)
            r.session.onViewFraction(1f)
            r.session.onOuterTap(artist(2))
            assertEquals(
                "UC2",
                r.session.state.value.pending
                    ?.artistId,
            )
        }

    @Test
    fun aMoveThatLandsAfterTheWaitEndsStopsTheOldClipAndPlaysNothing() =
        runTest {
            val r = rig()
            r.start()
            r.session.onMiddleTap()
            r.sound.calls.clear()
            r.session.onOuterTap(artist(2))
            advanceTimeBy(CLIP_LOAD_TIMEOUT_MS + 1)
            runCurrent()
            // The old clip still plays: the middle has not changed.
            assertEquals(ClipPhase.PLAYING, r.sound.state.value.phase)
            r.session.onWeb(artist(2), sample(2))
            assertEquals(listOf("stop"), r.sound.calls)
            assertEquals(ClipPhase.IDLE, r.sound.state.value.phase)
        }

    @Test
    fun aMiddleThatChangesOnItsOwnEndsAClipOfAnotherArtist() =
        runTest {
            val r = rig()
            r.start()
            r.session.onMiddleTap()
            r.session.onWeb(artist(5), sample(5))
            assertEquals(ClipPhase.IDLE, r.sound.state.value.phase)
        }

    @Test
    fun anOlderWebArrivingWhileALaterTapWaitsLeavesTheClipToTheLaterTap() =
        runTest {
            val r = rig()
            r.start()
            r.session.onMiddleTap()
            r.sound.calls.clear()
            r.session.onOuterTap(artist(2))
            r.session.onOuterTap(artist(3))
            r.session.onWeb(artist(2), sample(2))
            assertTrue(r.sound.calls.isEmpty())
            r.session.onWeb(artist(3), sample(3))
            assertEquals(listOf("play:UC3:15000"), r.sound.calls)
        }

    @Test
    fun theFinishOfAnOlderMoveNeverEndsALaterTapsWait() =
        runTest {
            val r = rig()
            r.start()
            r.session.onOuterTap(artist(2))
            r.session.onOuterTap(artist(3))
            r.session.onMoveFinished("UC2", moved = false)
            assertEquals(
                "UC3",
                r.session.state.value.pending
                    ?.artistId,
            )
        }

    @Test
    fun aMiddleTapDuringAMoveNeverTouchesTheOldArtistsSong() =
        runTest {
            val r = rig()
            r.start()
            r.session.onFullSongTap()
            r.session.onOuterTap(artist(2))
            r.session.onMiddleTap()
            assertEquals(0, r.host.pauseToggles)
            assertNull(r.session.state.value.pending)
            r.session.onWeb(artist(2), sample(2))
            assertTrue(r.plays().isEmpty())
        }

    @Test
    fun anArtistWithNoSampleEndsTheWaitAtOnceAndHasItsOwnState() =
        runTest {
            val r = rig()
            r.start()
            r.session.onOuterTap(artist(2))
            r.session.onWeb(artist(2), null)
            assertNull(r.session.state.value.pending)
            val v = r.session.view(WebSoundState(), false)
            assertTrue(v.noSample)
            assertTrue(v.hasCard)
            assertEquals("Artist 2", v.artistName)
            assertNull(v.songTitle)
            // No dead buttons: the middle, the heart and Full song do nothing.
            r.sound.calls.clear()
            r.session.onMiddleTap()
            r.session.onHeartTap()
            r.session.onFullSongTap()
            assertTrue(r.sound.calls.isEmpty())
            assertTrue(r.likes.isEmpty())
        }

    @Test
    fun aPausedFullSongReachesTheView() {
        val v = view(WebSoundState(ClipPhase.FULL_SONG, "UC1"), fullPlaying = false)
        assertTrue(v.fullSongOn)
        assertTrue(v.fullSongPaused)
        assertFalse(view(WebSoundState(ClipPhase.FULL_SONG, "UC1"), fullPlaying = true).fullSongPaused)
        assertFalse(view(WebSoundState()).fullSongPaused)
    }

    @Test
    fun theHeartAndFullSongDoNothingWhileTheCardIsWaiting() =
        runTest {
            val r = rig()
            r.start()
            r.session.onOuterTap(artist(2))
            r.session.onHeartTap()
            r.session.onFullSongTap()
            assertTrue(r.likes.isEmpty())
            assertTrue("full:UC1" !in r.sound.calls)
        }

    @Test
    fun aCardWithASampleIsNotNoSample() {
        assertFalse(view(WebSoundState()).noSample)
        assertTrue(view(WebSoundState(), sample = null).noSample)
        assertFalse(view(WebSoundState(), pending = PendingTap("UC2", 1), sample = null).noSample)
    }
}
