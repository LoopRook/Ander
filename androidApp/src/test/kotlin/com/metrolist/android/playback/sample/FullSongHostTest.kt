package com.metrolist.android.playback.sample

import com.metrolist.android.models.PersistPlayerState
import com.metrolist.shared.model.ArtistTiny
import com.metrolist.shared.model.SongItem
import com.metrolist.shared.playback.MusicQueueSnapshot
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** T87: the kept queue's storage format and the Android host. Invented songs only. */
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

    private fun record(wasPlaying: Boolean = true) = KeptQueueRecord(wasPlaying = wasPlaying, state = state())

    @Test
    fun aKeptQueueSurvivesTheRoundTripWithIndexPositionModesAndTitle() {
        val back = decodeKeptQueue(encodeKeptQueue(record()))
        assertNotNull(back)
        assertEquals(1, back!!.state.currentMediaItemIndex)
        assertEquals(42_000L, back.state.currentPosition)
        assertEquals(2, back.state.repeatMode)
        assertEquals("Invented queue", back.state.queueTitle)
        assertEquals(listOf("a", "b", "c"), back.state.queueSnapshot!!.displayedItems.map { it.id })
        assertTrue(back.wasPlaying)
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

    private class Rig(
        var keys: List<Long> = listOf(1L, 2L, 3L),
        persist: Boolean = true,
        var playTakes: Boolean = true,
    ) {
        val written = ArrayList<String>()
        val calls = ArrayList<String>()
        var edited = 0
        val storage =
            KeptQueueStorage(CoroutineScope(Dispatchers.Unconfined)) { written += it }
        val host =
            AndroidFullSongHost(
                storage = storage,
                snapshot = { state() },
                queueKeys = { keys },
                playOne = {
                    calls += "one(${it.id})"
                    if (playTakes) keys = listOf(100L + keys.size)
                },
                playNormal = { calls += "normal(${it.id})" },
                restore = { st, play ->
                    calls += "restore(${st.currentMediaItemIndex},$play)"
                    keys = listOf(1L, 2L, 3L)
                },
                queueEdited = { edited++ },
                persistQueue = { persist },
            )

        private fun state() = FullSongHostTest().state()
    }

    @Test
    fun keepingWritesTheQueueAndTheReturnClearsItAndRestoresIt() {
        val rig = Rig()
        rig.host.keepQueue(wasPlaying = false)
        assertEquals(1, rig.written.size)
        val stored = decodeKeptQueue(rig.written.single())!!
        assertFalse(stored.wasPlaying)
        assertFalse(stored.state.playWhenReady)
        assertEquals(1, stored.state.currentMediaItemIndex)
        assertTrue(rig.host.playFullSong(FullSongHostTest().song("x")))
        rig.host.returnKept(play = false)
        assertEquals(listOf("one(x)", "restore(1,false)"), rig.calls)
        assertEquals("", rig.written.last())
        assertEquals(2, rig.written.size)
    }

    @Test
    fun theReturnPlaysOnlyWhenAsked() {
        val rig = Rig()
        rig.host.keepQueue(true)
        rig.host.returnKept(play = true)
        assertEquals(listOf("restore(1,true)"), rig.calls)
    }

    @Test
    fun droppingClearsTheStorageAndRestoresNothing() {
        val rig = Rig()
        rig.host.keepQueue(true)
        rig.host.dropKept()
        rig.host.returnKept(true)
        assertEquals(emptyList<String>(), rig.calls)
        assertEquals("", rig.written.last())
    }

    @Test
    fun withTheSavedQueueSwitchedOffNothingIsWrittenToStorage() {
        val rig = Rig(persist = false)
        rig.host.keepQueue(true)
        assertTrue(rig.written.isEmpty())
        rig.host.returnKept(true)
        assertEquals(listOf("restore(1,true)"), rig.calls)
    }

    @Test
    fun anEditOfTheOneSongQueueIsReportedOnceAndAnUnchangedQueueNever() {
        val rig = Rig()
        rig.host.keepQueue(true)
        rig.host.playFullSong(FullSongHostTest().song("x"))
        val made = rig.keys
        rig.host.onQueueKeys(made)
        assertEquals(0, rig.edited)
        rig.host.onQueueKeys(made + 7L) // add or play next
        rig.host.onQueueKeys(emptyList()) // remove
        assertEquals(1, rig.edited)
    }

    @Test
    fun theQueueWeMakeOurselvesIsNotAnEdit() {
        val rig = Rig()
        rig.host.keepQueue(true)
        // The player's own change while the host plays the song arrives before the host knows the new keys.
        rig.host.onQueueKeys(listOf(55L))
        rig.host.playFullSong(FullSongHostTest().song("x"))
        rig.host.returnKept(true)
        rig.host.onQueueKeys(listOf(1L, 2L, 3L))
        assertEquals(0, rig.edited)
    }

    @Test
    fun aPlayThatDidNotReplaceTheQueueIsRefused() {
        val rig = Rig(playTakes = false)
        rig.host.keepQueue(true)
        assertFalse(rig.host.playFullSong(FullSongHostTest().song("x")))
    }

    @Test
    fun normalPlayKeepsNothing() {
        val rig = Rig()
        rig.host.playNormally(FullSongHostTest().song("y"))
        assertEquals(listOf("normal(y)"), rig.calls)
        assertTrue(rig.written.isEmpty())
    }

    @Test
    fun hasQueueFollowsTheQueue() {
        assertTrue(Rig().host.hasQueue)
        assertFalse(Rig(keys = emptyList()).host.hasQueue)
    }
}
