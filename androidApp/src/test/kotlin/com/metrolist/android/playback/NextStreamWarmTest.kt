package com.metrolist.android.playback

import androidx.media3.common.Player
import com.metrolist.shared.model.SongItem
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.take
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

// MetroLoop: T81. On cellular the next track's stream address is looked up a moment into the current track.
@OptIn(ExperimentalCoroutinesApi::class)
class NextStreamWarmTest {
    private fun warm(
        position: Long = NEXT_STREAM_WARM_DELAY_MS,
        next: String? = "b",
        repeat: Int = Player.REPEAT_MODE_OFF,
        stopAfter: Boolean = false,
        connected: Boolean = true,
        cellular: Boolean = true,
    ) = shouldWarmNextStream(position, next, repeat, stopAfter, connected, cellular)

    @Test
    fun itWarmsOnCellularOnceTheTrackHasPlayedAMoment() {
        assertTrue(warm())
        assertFalse(warm(position = NEXT_STREAM_WARM_DELAY_MS - 1))
    }

    @Test
    fun itNeverWarmsOffCellularOfflineOrWhenThereIsNothingToPlayNext() {
        assertFalse(warm(cellular = false))
        assertFalse(warm(connected = false))
        assertFalse(warm(next = null))
        assertFalse(warm(repeat = Player.REPEAT_MODE_ONE))
        assertFalse(warm(stopAfter = true))
    }

    @Test
    fun theWarmUpStartsBeforeThePreloadSoASkipFindsTheAddress() {
        assertTrue(NEXT_STREAM_WARM_DELAY_MS < NEXT_TRACK_PRELOAD_DELAY_MS)
    }

    private fun song(id: String) = SongItem(id, "title", null, emptyList(), null)

    @Test
    fun aTargetIsEmittedOnceForATrackHoweverLongItPlaysAndAgainForTheNextOne() =
        runTest(UnconfinedTestDispatcher()) {
            val position = MutableStateFlow(0L)
            val index = MutableStateFlow(0)
            var instance = 1L
            val songs = flowOf(listOf(song("a"), song("b"), song("c")))
            val out = mutableListOf<NextStreamWarmTarget?>()
            val job =
                launch {
                    nextStreamWarmTargets(
                        playbackPosition = position,
                        currentMediaItemIndex = index,
                        songQueue = songs,
                        repeatMode = MutableStateFlow(Player.REPEAT_MODE_OFF),
                        network = MutableStateFlow(WarmNetwork(connected = true, cellular = true)),
                        currentPlaybackInstanceId = { instance },
                        hasMore = { false },
                        stopAfterCurrentSong = { false },
                    ).toList(out)
                }
            position.value = 500L
            position.value = 1_600L
            position.value = 3_000L
            position.value = 9_000L
            // The next track starts: a new instance, the position back to 0, then the index moves on.
            instance = 2L
            position.value = 0L
            index.value = 1
            position.value = 2_000L
            job.cancel()
            assertEquals(listOf(null, NextStreamWarmTarget(1L, "b"), null, NextStreamWarmTarget(2L, "c")), out)
        }

    @Test
    fun noTargetOnAWifiNetworkOrBeforeThePlayerHasAnInstance() =
        runTest(UnconfinedTestDispatcher()) {
            val wifi =
                nextStreamWarmTargets(
                    playbackPosition = flowOf(10_000L),
                    currentMediaItemIndex = flowOf(0),
                    songQueue = flowOf(listOf(song("a"), song("b"))),
                    repeatMode = flowOf(Player.REPEAT_MODE_OFF),
                    network = flowOf(WarmNetwork(connected = true, cellular = false)),
                    currentPlaybackInstanceId = { 1L },
                    hasMore = { false },
                    stopAfterCurrentSong = { false },
                ).take(1).toList()
            assertNull(wifi.single())
            val noInstance =
                nextStreamWarmTargets(
                    playbackPosition = flowOf(10_000L),
                    currentMediaItemIndex = flowOf(0),
                    songQueue = flowOf(listOf(song("a"), song("b"))),
                    repeatMode = flowOf(Player.REPEAT_MODE_OFF),
                    network = flowOf(WarmNetwork(connected = true, cellular = true)),
                    currentPlaybackInstanceId = { 0L },
                    hasMore = { false },
                    stopAfterCurrentSong = { false },
                ).take(1).toList()
            assertNull(noInstance.single())
        }
}
