/*
 * MetroLoop (Metrolist fork), GPL-3.0.
 * T77: the Follow button saves once per show, shows that it is saving, and says so when a save fails. Names are invented.
 */

package com.metrolist.shared.ui.metroloop.home.podcasts

import com.metrolist.shared.model.PodcastItem
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runCurrent
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

@OptIn(ExperimentalCoroutinesApi::class)
class PodcastFollowerTest {
    private val show = PodcastItem(id = "a", title = "Show a", thumbnail = null)

    private fun makeFollower(
        scope: TestScope,
        save: suspend (PodcastItem) -> Result<*>,
        onFailure: () -> Unit = {},
    ) = PodcastFollower(launch = { block -> scope.launch { block() } }, save = save, onFailure = onFailure)

    @Test
    fun aSecondTapWhileSavingDoesNotSaveTwice() {
        val scope = TestScope(StandardTestDispatcher())
        val gate = CompletableDeferred<Unit>()
        var saves = 0
        val follower =
            makeFollower(
                scope,
                save = {
                    saves++
                    gate.await()
                    Result.success(it)
                },
            )
        follower.follow(show)
        scope.runCurrent()
        assertTrue(follower.isFollowing("a"))
        follower.follow(show)
        scope.runCurrent()
        gate.complete(Unit)
        scope.advanceUntilIdle()
        assertEquals(1, saves)
        // Saved: the button stays disabled until the page drops the pick, so a late tap cannot send a second like.
        assertTrue(follower.isFollowing("a"))
        follower.follow(show)
        scope.advanceUntilIdle()
        assertEquals(1, saves)
    }

    @Test
    fun aFailedResultIsReportedAndTheButtonIsFreeAgain() {
        val scope = TestScope(StandardTestDispatcher())
        var failures = 0
        val follower =
            makeFollower(scope, save = { Result.failure<PodcastItem>(IllegalStateException()) }, onFailure = { failures++ })
        follower.follow(show)
        scope.advanceUntilIdle()
        assertEquals(1, failures)
        assertFalse(follower.isFollowing("a"))
    }

    @Test
    fun aThrownErrorIsReportedToo() {
        val scope = TestScope(StandardTestDispatcher())
        var failures = 0
        val follower = makeFollower(scope, save = { error("boom") }, onFailure = { failures++ })
        follower.follow(show)
        scope.advanceUntilIdle()
        assertEquals(1, failures)
        assertFalse(follower.isFollowing("a"))
    }

    @Test
    fun aSavedShowReportsNothing() {
        val scope = TestScope(StandardTestDispatcher())
        var failures = 0
        val follower = makeFollower(scope, save = { Result.success(it) }, onFailure = { failures++ })
        follower.follow(show)
        scope.advanceUntilIdle()
        assertEquals(0, failures)
    }

    @Test
    fun aFailureWithNoScreenIsSwallowedAndTheButtonIsFreeAgain() {
        val scope = TestScope(StandardTestDispatcher())
        val follower =
            makeFollower(scope, save = { Result.failure<PodcastItem>(IllegalStateException()) }, onFailure = { error("no screen") })
        follower.follow(show)
        scope.advanceUntilIdle()
        assertFalse(follower.isFollowing("a"))
    }
}
