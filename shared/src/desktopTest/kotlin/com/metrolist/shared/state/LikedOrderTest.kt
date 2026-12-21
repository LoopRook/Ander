package com.metrolist.shared.state

import com.metrolist.shared.model.SongItem
import com.metrolist.shared.settings.Settings
import com.russhwolf.settings.MapSettings
import kotlinx.serialization.json.Json
import kotlin.test.Test
import kotlin.test.assertEquals

/** T121: a like confirmed by the account keeps the account's place, so a newer like made in another app sits on top. */
class LikedOrderTest {
    private fun song(id: String) = SongItem(id = id, title = id, artists = emptyList(), album = null, thumbnail = "")

    @Test
    fun aLikeTheAccountHasConfirmedNoLongerSitsAboveANewerOutsideLike() {
        Settings.replaceSharedForTest(Settings(MapSettings()))
        SongLikeState.refreshFromSettings()
        SongLikeState.activateCurrentAccount()
        SongLikeState.replaceLikesFromRemote(listOf(song("a"), song("b")))
        // Liked here, not yet seen by the account.
        Settings.shared.pendingSongVotesJson = Json.encodeToString(mapOf("c" to "LIKE"))
        SongLikeState.replaceLikesLocally(listOf(song("c"), song("a"), song("b")))
        assertEquals(listOf("c", "a", "b"), SongLikeState.likedSongs.value.map(SongItem::id))
        // Then liked "d" in another app: the account now lists d, c, a, b.
        SongLikeState.replaceLikesFromRemote(listOf(song("d"), song("c"), song("a"), song("b")))
        assertEquals(listOf("d", "c", "a", "b"), SongLikeState.likedSongRecency.value)
        assertEquals(listOf("d", "c", "a", "b"), SongLikeState.likedSongs.value.map(SongItem::id))
    }

    @Test
    fun aLikeTheAccountHasNotSeenYetStaysOnTop() {
        Settings.replaceSharedForTest(Settings(MapSettings()))
        SongLikeState.refreshFromSettings()
        SongLikeState.activateCurrentAccount()
        SongLikeState.replaceLikesFromRemote(listOf(song("a"), song("b")))
        Settings.shared.pendingSongVotesJson = Json.encodeToString(mapOf("c" to "LIKE"))
        SongLikeState.replaceLikesLocally(listOf(song("c"), song("a"), song("b")))
        SongLikeState.replaceLikesFromRemote(listOf(song("d"), song("a"), song("b")))
        assertEquals(listOf("c", "d", "a", "b"), SongLikeState.likedSongRecency.value)
    }
}
