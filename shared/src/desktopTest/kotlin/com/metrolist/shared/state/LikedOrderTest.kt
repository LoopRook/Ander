package com.metrolist.shared.state

import com.metrolist.shared.model.SongItem
import com.metrolist.shared.settings.Settings
import com.metrolist.shared.viewmodels.LIBRARY_REFRESH_TTL_MILLIS
import com.russhwolf.settings.MapSettings
import kotlinx.serialization.json.Json
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** T121: a like confirmed by the account keeps the account's place, and likes are fetched when the app comes back. */
class LikedOrderTest {
    private fun song(id: String) = SongItem(id = id, title = id, artists = emptyList(), album = null, thumbnail = "")

    private fun pending(): Map<String, String> = Json.decodeFromString(Settings.shared.pendingSongVotesJson.ifBlank { "{}" })

    @BeforeTest
    fun setUp() {
        Settings.replaceSharedForTest(Settings(MapSettings()))
        SongLikeState.refreshFromSettings()
        SongLikeState.activateCurrentAccount()
        SongLikeState.replaceLikesFromRemote(listOf(song("a"), song("b")))
        // Liked here, not yet seen by the account.
        Settings.shared.pendingSongVotesJson = Json.encodeToString(mapOf("c" to "LIKE"))
        SongLikeState.replaceLikesLocally(listOf(song("c"), song("a"), song("b")))
    }

    @AfterTest
    fun tearDown() {
        Settings.replaceSharedForTest(null)
        SongLikeState.refreshFromSettings()
    }

    @Test
    fun aLikeTheAccountHasConfirmedNoLongerSitsAboveANewerOutsideLike() {
        assertEquals(listOf("c", "a", "b"), SongLikeState.likedSongs.value.map(SongItem::id))
        // Then liked "d" in another app: the account now lists d, c, a, b.
        SongLikeState.replaceLikesFromRemote(listOf(song("d"), song("c"), song("a"), song("b")))
        assertEquals(listOf("d", "c", "a", "b"), SongLikeState.likedSongRecency.value)
        assertEquals(listOf("d", "c", "a", "b"), SongLikeState.likedSongs.value.map(SongItem::id))
        assertEquals(emptyMap(), pending())
    }

    @Test
    fun aLikeTheAccountHasNotSeenYetStaysOnTop() {
        SongLikeState.replaceLikesFromRemote(listOf(song("d"), song("a"), song("b")))
        assertEquals(listOf("c", "d", "a", "b"), SongLikeState.likedSongRecency.value)
        assertEquals(listOf("c", "d", "a", "b"), SongLikeState.likedSongs.value.map(SongItem::id))
        assertEquals(mapOf("c" to "LIKE"), pending())
    }

    @Test
    fun comingBackFetchesAtMostOnceEveryFiveMinutesAndNeverWhenSignedOut() {
        var fetches = 0
        val fetch: () -> Unit = { fetches++ }
        assertFalse(SongLikeState.refreshLikesOnResume(nowMs = 1_000_000L, signedIn = false, refresh = fetch))
        assertTrue(SongLikeState.refreshLikesOnResume(nowMs = 1_000_000L, signedIn = true, refresh = fetch))
        // A vote still waits for the account, yet coming back again soon does not fetch again.
        assertFalse(SongLikeState.refreshLikesOnResume(nowMs = 1_000_000L + 60_000L, signedIn = true, refresh = fetch))
        assertTrue(
            SongLikeState.refreshLikesOnResume(nowMs = 1_000_000L + LIBRARY_REFRESH_TTL_MILLIS, signedIn = true, refresh = fetch),
        )
        assertEquals(2, fetches)
    }
}
