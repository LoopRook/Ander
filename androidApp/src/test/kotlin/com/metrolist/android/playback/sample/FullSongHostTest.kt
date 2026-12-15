package com.metrolist.android.playback.sample

import com.metrolist.android.models.PersistPlayerState
import com.metrolist.android.playback.canSkipToNext
import com.metrolist.shared.model.ArtistTiny
import com.metrolist.shared.model.SongItem
import com.metrolist.shared.playback.MusicQueueSnapshot
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** T87: the kept queue's storage, its format and the Android host. Invented songs only. */
class FullSongHostTest {
    fun song(id: String) = SongItem(id, "Song $id", null, listOf(ArtistTiny("UCA", "A")), null, duration = 200)

    fun state(
        ids: List<String> = listOf("a", "b", "c"),
        index: Int = 1,
    ): PersistPlayerState {
        val songs = ids.map(::song)
        return PersistPlayerState(
            playWhenReady = true,
            repeatMode = 2,
            shuffleModeEnabled = false,
            volume = 1f,
            currentPosition = 42_000L,
            currentMediaItemIndex = index,
            playbackState = 3,
            queueTitle = "Invented queue",
            queueSnapshot = MusicQueueSnapshot(songs, songs, index, false, songs.indices.toList()),
        )
    }

    private fun record(
        wasPlaying: Boolean = true,
        savedAtMs: Long = 0L,
    ) = KeptQueueRecord(wasPlaying = wasPlaying, state = state().copy(savedAtMs = savedAtMs))

    // ---- format ----

    @Test
    fun aKeptQueueSurvivesTheRoundTripWithIndexPositionModesTitleAndTime() {
        val back = decodeKeptQueue(encodeKeptQueue(record(savedAtMs = 777L)))
        assertNotNull(back)
        assertEquals(1, back!!.state.currentMediaItemIndex)
        assertEquals(42_000L, back.state.currentPosition)
        assertEquals(2, back.state.repeatMode)
        assertEquals("Invented queue", back.state.queueTitle)
        assertEquals(
            listOf("a", "b", "c"),
            back.state.queueSnapshot!!
                .displayedItems
                .map { it.id },
        )
        assertTrue(back.wasPlaying)
        assertEquals(777L, back.state.savedAtMs)
    }

    @Test
    fun aPausedQueueStaysPaused() {
        assertFalse(decodeKeptQueue(encodeKeptQueue(record(wasPlaying = false)))!!.wasPlaying)
    }

    @Test
    fun aCorruptOrUnreadableKeptQueueIsIgnoredWithoutACrash() {
        assertNull(decodeKeptQueue(""))
        assertNull(decodeKeptQueue("{"))
        assertNull(decodeKeptQueue("not json at all"))
        assertNull(decodeKeptQueue("[]"))
        assertNull(decodeKeptQueue("{\"wasPlaying\":true}"))
        assertNull(decodeKeptQueue(encodeKeptQueue(record()).dropLast(20)))
        assertNull(decodeKeptQueue("\u0000\u0000\u0000"))
    }

    @Test
    fun aKeptQueueFromAnotherVersionOrWithNoSongsIsIgnored() {
        assertNull(decodeKeptQueue(encodeKeptQueue(record().copy(version = 2))))
        val empty = PersistPlayerState(true, 0, false, 1f, 0L, 0, 3)
        assertNull(decodeKeptQueue(encodeKeptQueue(KeptQueueRecord(wasPlaying = true, state = empty))))
    }

    @Test
    fun theSongsFromTheCurrentOneOnwardKeepTheOwnersOrder() {
        assertEquals(listOf("b", "c"), songsFromCurrentOnward(state()).map { it.id })
        assertEquals(listOf("a", "b", "c"), songsFromCurrentOnward(state(index = 0)).map { it.id })
        assertEquals(emptyList<String>(), songsFromCurrentOnward(state(index = 9)).map { it.id })
    }

    // ---- storage ----

    @Test
    fun theLatestRequestWinsAndAClearNeverWaitsBehindAnOlderWrite() =
        runTest {
            val written = ArrayList<String>()
            val blockedOnce = booleanArrayOf(true)
            val scope = CoroutineScope(UnconfinedTestDispatcher(testScheduler))
            val storage =
                KeptQueueStorage(scope, sink = { written += it }, retryDelayMs = 10, maxTries = 3)
            // A write that fails for a while, then a clear arrives: only the clear may land.
            val failing =
                KeptQueueStorage(
                    scope,
                    sink = { if (blockedOnce[0]) throw IllegalStateException("disk") else written += it },
                    retryDelayMs = 10,
                    maxTries = 3,
                )
            failing.write(record(savedAtMs = 1))
            failing.clear()
            blockedOnce[0] = false
            failing.awaitIdle()
            advanceTimeBy(100)
            assertTrue("a stale write must not land after a clear", written.none { it.isNotEmpty() })
            storage.write(record(savedAtMs = 2))
            storage.clear()
            storage.awaitIdle()
            assertEquals("", written.last())
        }

    @Test
    fun aFailedClearIsTriedAgainAndRemembered() =
        runTest {
            var fails = 2
            val written = ArrayList<String>()
            val storage =
                KeptQueueStorage(
                    CoroutineScope(UnconfinedTestDispatcher(testScheduler)),
                    sink = {
                        if (fails > 0) {
                            fails--
                            throw IllegalStateException("disk")
                        }
                        written += it
                    },
                    retryDelayMs = 10,
                    maxTries = 5,
                )
            storage.clear()
            advanceTimeBy(50)
            storage.awaitIdle()
            assertEquals(listOf(""), written)
            assertNull(storage.failed)
        }

    @Test
    fun aClearThatNeverSucceedsIsRememberedAndTriedAgainAtTheNextNormalSave() =
        runTest {
            var diskWorks = false
            val written = ArrayList<String>()
            val storage =
                KeptQueueStorage(
                    CoroutineScope(UnconfinedTestDispatcher(testScheduler)),
                    sink = { if (diskWorks) written += it else throw IllegalStateException("disk") },
                    retryDelayMs = 10,
                    maxTries = 3,
                )
            storage.clear()
            advanceTimeBy(100)
            storage.awaitIdle()
            assertEquals("", storage.failed)
            diskWorks = true
            storage.retryFailed()
            storage.awaitIdle()
            assertEquals(listOf(""), written)
            assertNull(storage.failed)
        }

    @Test
    fun restoreWaitsForWritesStillInFlightAndNeverReadsADroppedQueue() =
        runTest {
            var stored = encodeKeptQueue(record())
            val storage =
                KeptQueueStorage(
                    CoroutineScope(UnconfinedTestDispatcher(testScheduler)),
                    sink = { stored = it },
                    retryDelayMs = 10,
                    maxTries = 3,
                )
            storage.clear()
            assertNull(takeKeptQueue(storage, read = { stored }, clear = { stored = "" }))
        }

    @Test
    fun aKeptQueueIsTakenOnceAndClearedEvenWhenItIsCorrupt() =
        runTest {
            val storage = KeptQueueStorage(CoroutineScope(UnconfinedTestDispatcher(testScheduler)), sink = {})
            var stored = encodeKeptQueue(record(savedAtMs = 5))
            val first = takeKeptQueue(storage, read = { stored }, clear = { stored = "" })
            assertEquals(5L, first!!.state.savedAtMs)
            assertEquals("", stored)
            assertNull(takeKeptQueue(storage, read = { stored }, clear = { stored = "" }))
            stored = "{broken"
            assertNull(takeKeptQueue(storage, read = { stored }, clear = { stored = "" }))
            assertEquals("", stored)
        }

    @Test
    fun anUnreadableOrUnclearableStorageNeverStopsTheRestore() =
        runTest {
            val storage = KeptQueueStorage(CoroutineScope(UnconfinedTestDispatcher(testScheduler)), sink = {})
            assertNull(takeKeptQueue(storage, read = { throw IllegalStateException("read") }, clear = {}))
            val raw = encodeKeptQueue(record())
            assertNotNull(takeKeptQueue(storage, read = { raw }, clear = { throw IllegalStateException("clear") }))
        }

    // ---- host ----

    private class Rig(
        scope: TestScope,
        var keys: List<Long> = listOf(1L, 2L, 3L),
        persist: Boolean = true,
        var playTakes: Boolean = true,
        val prepareFails: Int = 0,
        val rawOk: Boolean = true,
        val commitOk: Boolean = true,
    ) {
        val written = ArrayList<String>()
        val calls = ArrayList<String>()
        var edited = 0
        var prepares = 0
        val dispatcher = UnconfinedTestDispatcher(scope.testScheduler)
        val storage = KeptQueueStorage(CoroutineScope(dispatcher), sink = { written += it })
        val host =
            AndroidFullSongHost(
                storage = storage,
                scope = CoroutineScope(dispatcher),
                prepareContext = dispatcher,
                snapshot = { FullSongHostTest().state() },
                liveSession = { "live-session" },
                queueKeys = { keys },
                playOne = {
                    calls += "one(${it.id})"
                    if (playTakes) keys = listOf(100L + keys.size)
                },
                playNormal = { calls += "normal(${it.id})" },
                prepare = {
                    prepares++
                    if (prepares <= prepareFails) throw IllegalStateException("decode failed")
                    "prepared"
                },
                rawPrepared = { if (rawOk) "raw" else null },
                commit = { prepared, play, live, afterFailure ->
                    if (prepared != "raw" || commitOk) {
                        calls += "commit($prepared,$play,$live,$afterFailure)"
                        keys = listOf(1L, 2L, 3L)
                    }
                    commitOk
                },
                appendToLive = { songs -> calls += "append(${songs.joinToString(",") { it.id }})" },
                queueEdited = { edited++ },
                persistQueue = { persist },
            )
    }

    @Test
    fun keepingWritesTheQueueWithItsTimeAndTheReturnClearsItOnlyAfterItIsBack() =
        runTest {
            val rig = Rig(this)
            rig.host.keepQueue(wasPlaying = false)
            assertEquals(1, rig.written.size)
            val stored = decodeKeptQueue(rig.written.single())!!
            assertFalse(stored.wasPlaying)
            assertFalse(stored.state.playWhenReady)
            assertTrue(rig.host.playFullSong(song("x")))
            rig.host.returnKept(play = false)
            assertEquals(listOf("one(x)", "commit(prepared,false,live-session,false)"), rig.calls)
            assertEquals("", rig.written.last())
        }

    @Test
    fun theReturnUsesTheResultPreparedWhileTheFullSongPlayedAndPreparesNothingAgain() =
        runTest {
            val rig = Rig(this)
            rig.host.keepQueue(true)
            assertEquals(1, rig.prepares)
            rig.host.returnKept(play = true, afterFailure = true)
            assertEquals(1, rig.prepares)
            assertEquals(listOf("commit(prepared,true,live-session,true)"), rig.calls)
        }

    @Test
    fun aReturnPressedBeforeThePreparedResultIsReadyPreparesRightThere() =
        runTest {
            val rig = Rig(this, prepareFails = 1) // the background attempt fails, so nothing is held
            rig.host.keepQueue(true)
            rig.host.returnKept(true)
            assertEquals(2, rig.prepares)
            assertEquals(listOf("commit(prepared,true,live-session,false)"), rig.calls)
        }

    @Test
    fun whenPreparingFailsTwiceTheSavedSongsAsTheyAreComeBack() =
        runTest {
            val rig = Rig(this, prepareFails = 3)
            rig.host.keepQueue(true)
            rig.host.returnKept(true)
            assertEquals(listOf("commit(raw,true,live-session,false)"), rig.calls)
            assertEquals("", rig.written.last())
        }

    @Test
    fun aReturnThatCannotBeCommittedKeepsTheRecordInMemoryAndInStorage() =
        runTest {
            val rig = Rig(this, prepareFails = 3, commitOk = false)
            rig.host.keepQueue(true)
            rig.host.returnKept(true)
            assertTrue("nothing was cleared", rig.written.none { it.isEmpty() })
            // It can still be returned later (or merged), because it was not forgotten.
            rig.host.mergeKept()
            assertEquals(listOf("append(b,c)"), rig.calls)
        }

    @Test
    fun aSecondFullSongStraightAfterTheEndKeepsTheOwnersQueueAndStillReturnsToIt() =
        runTest {
            val rig = Rig(this)
            rig.host.keepQueue(true)
            rig.host.playFullSong(song("f1"))
            rig.host.returnKept(true)
            assertEquals(listOf(1L, 2L, 3L), rig.keys)
            rig.host.keepQueue(true) // the second Full song keeps what is live now: the owner's queue
            rig.host.playFullSong(song("f2"))
            rig.host.returnKept(true)
            assertEquals(2, rig.calls.count { it.startsWith("commit") })
            assertEquals("", rig.written.last())
        }

    @Test
    fun castStraightAfterTheReturnHasNothingToMergeAndTheOwnersQueueIsLive() =
        runTest {
            val rig = Rig(this)
            rig.host.keepQueue(true)
            rig.host.playFullSong(song("f1"))
            rig.host.returnKept(true)
            rig.host.mergeKept()
            assertEquals(listOf("one(f1)", "commit(prepared,true,live-session,false)"), rig.calls)
        }

    @Test
    fun droppingClearsTheStorageAndRestoresNothing() =
        runTest {
            val rig = Rig(this)
            rig.host.keepQueue(true)
            rig.host.dropKept()
            rig.host.returnKept(true)
            assertEquals(emptyList<String>(), rig.calls)
            assertEquals("", rig.written.last())
        }

    @Test
    fun mergingAddsTheOwnersSongsFromTheCurrentOneBehindTheLiveQueueAndClearsTheCopy() =
        runTest {
            val rig = Rig(this)
            rig.host.keepQueue(true)
            rig.host.playFullSong(song("x"))
            rig.host.mergeKept()
            assertEquals(listOf("one(x)", "append(b,c)"), rig.calls)
            assertEquals("", rig.written.last())
            rig.host.returnKept(true)
            assertEquals(2, rig.calls.size)
        }

    @Test
    fun withTheSavedQueueSwitchedOffNothingIsWrittenToStorage() =
        runTest {
            val rig = Rig(this, persist = false)
            rig.host.keepQueue(true)
            assertTrue(rig.written.isEmpty())
            rig.host.returnKept(true)
            assertEquals(listOf("commit(prepared,true,live-session,false)"), rig.calls)
        }

    @Test
    fun anEditOfTheOneSongQueueIsReportedOnceAndAnUnchangedQueueNever() =
        runTest {
            val rig = Rig(this)
            rig.host.keepQueue(true)
            rig.host.playFullSong(song("x"))
            val made = rig.keys
            rig.host.onQueueKeys(made)
            assertEquals(0, rig.edited)
            assertFalse(rig.host.queueChangedSinceMade())
            rig.keys = made + 7L
            assertTrue("the synchronous check sees an add before any event", rig.host.queueChangedSinceMade())
            rig.host.onQueueKeys(made + 7L)
            rig.host.onQueueKeys(emptyList())
            assertEquals(1, rig.edited)
        }

    @Test
    fun aFailedSecondFullSongKeepsWatchingTheFirstOnesQueue() =
        runTest {
            val rig = Rig(this)
            rig.host.keepQueue(true)
            rig.host.playFullSong(song("f1"))
            rig.playTakes = false
            assertFalse(rig.host.playFullSong(song("blocked")))
            rig.keys = listOf(900L) // the owner plays something else
            assertTrue(rig.host.queueChangedSinceMade())
            rig.host.onQueueKeys(rig.keys)
            assertEquals(1, rig.edited)
        }

    @Test
    fun theQueueWeMakeOurselvesIsNotAnEdit() =
        runTest {
            val rig = Rig(this)
            rig.host.keepQueue(true)
            rig.host.onQueueKeys(listOf(55L))
            rig.host.playFullSong(song("x"))
            rig.host.returnKept(true)
            rig.host.onQueueKeys(listOf(1L, 2L, 3L))
            assertEquals(0, rig.edited)
        }

    @Test
    fun aPlayThatDidNotReplaceTheQueueIsRefused() =
        runTest {
            val rig = Rig(this, playTakes = false)
            rig.host.keepQueue(true)
            assertFalse(rig.host.playFullSong(song("x")))
        }

    @Test
    fun normalPlayKeepsNothing() =
        runTest {
            val rig = Rig(this)
            rig.host.playNormally(song("y"))
            assertEquals(listOf("normal(y)"), rig.calls)
            assertTrue(rig.written.isEmpty())
        }

    @Test
    fun hasQueueFollowsTheQueue() =
        runTest {
            assertTrue(Rig(this).host.hasQueue)
            assertFalse(Rig(this, keys = emptyList()).host.hasQueue)
        }

    @Test
    fun aFullSongMakesNextPossibleOnItsOneSongQueueButNotForALockedGuest() {
        val one = listOf(song("only"))
        val queue = MusicQueueSnapshot(one, one, 0, false, listOf(0))
        assertFalse("outside a Full song, a one-song queue has no next", canSkipToNext(true, false, queue, 0, false))
        assertTrue("a Full song's next returns the kept queue", canSkipToNext(true, false, queue, 0, false, fullSongActive = true))
        assertFalse("a guest in Listen Together stays locked", canSkipToNext(true, false, queue, 0, true, fullSongActive = true))
        val two = listOf(song("a"), song("b"))
        val pair = MusicQueueSnapshot(two, two, 0, false, listOf(0, 1))
        assertTrue("outside a Full song a multi-song queue still has next", canSkipToNext(true, false, pair, 0, false))
    }
}
