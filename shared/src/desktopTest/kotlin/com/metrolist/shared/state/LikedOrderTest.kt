package com.metrolist.shared.state

import com.metrolist.shared.model.SongItem
import com.metrolist.shared.settings.Settings
import com.metrolist.shared.viewmodels.LIBRARY_REFRESH_TTL_MILLIS
import com.russhwolf.settings.MapSettings
import kotlinx.coroutines.flow.MutableStateFlow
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

    @Suppress("UNCHECKED_CAST")
    private fun savedOrder() =
        SongLikeState::class.java
            .getDeclaredField("_likedSongRecency")
            .apply { isAccessible = true }
            .get(SongLikeState) as MutableStateFlow<List<String>>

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
    fun aLikeTheAccountHasNotSeenYetStaysAboveTheLikesBeforeItAndBelowNewerOnes() {
        SongLikeState.replaceLikesFromRemote(listOf(song("a"), song("b")))
        assertEquals(listOf("c", "a", "b"), SongLikeState.likedSongRecency.value)
        SongLikeState.replaceLikesFromRemote(listOf(song("d"), song("a"), song("b")))
        assertEquals(listOf("d", "c", "a", "b"), SongLikeState.likedSongRecency.value)
        assertEquals(listOf("d", "c", "a", "b"), SongLikeState.likedSongs.value.map(SongItem::id))
        assertEquals(mapOf("c" to "LIKE"), pending())
    }

    @Test
    fun aSongTheAccountNeverListsKeepsItsPlaceAtEverySync() {
        SongLikeState.replaceLikesLocally(listOf(song("a"), song("x"), song("b")))
        Settings.shared.pendingSongVotesJson = Json.encodeToString(mapOf("x" to "LIKE"))
        SongLikeState.replaceLikesFromRemote(listOf(song("a"), song("b")))
        assertEquals(listOf("a", "x", "b"), SongLikeState.likedSongRecency.value)
        SongLikeState.replaceLikesFromRemote(listOf(song("n"), song("a"), song("b")))
        assertEquals(listOf("n", "a", "x", "b"), SongLikeState.likedSongRecency.value)
        assertEquals(listOf("n", "a", "x", "b"), SongLikeState.likedSongs.value.map(SongItem::id))
        // The song under it was unliked and liked again in another app, so it no longer marks the place.
        SongLikeState.replaceLikesFromRemote(listOf(song("b"), song("n"), song("a")))
        assertEquals(listOf("b", "n", "a", "x"), SongLikeState.likedSongRecency.value)
    }

    @Test
    fun importedSongsGoWhereTheImportPutsThemAndALikeMadeHereGoesOnTop() {
        SongLikeState.captureLikeImporter()(listOf(song("x"), song("y")))
        assertEquals(listOf("c", "a", "b", "x", "y"), SongLikeState.likedSongRecency.value)
        assertTrue(SongLikeState.addLike(song("z")))
        assertEquals(listOf("z", "c", "a", "b", "x", "y"), SongLikeState.likedSongRecency.value)
    }

    @Test
    fun aLikeMadeHereGoesOnTopOfTheOrderByDateEvenInAListSortedByHand() {
        SongLikeState.replaceLikesLocally(listOf(song("b"), song("a"), song("c")), orderCustomized = true)
        assertTrue(SongLikeState.addLike(song("z")))
        assertEquals(listOf("z", "c", "a", "b"), SongLikeState.likedSongRecency.value)
        assertEquals(listOf("z", "b", "a", "c"), SongLikeState.likedSongs.value.map(SongItem::id))
    }

    @Test
    fun theOneTimeRepairPutsALikeStuckOnTopBackByItsDate() {
        SongLikeState.replaceLikesLocally(emptyList())
        SongLikeState.replaceLikesLocally(listOf(song("x"), song("a"), song("b"), song("c"), song("d")))
        Settings.shared.pendingSongVotesJson = Json.encodeToString(mapOf("x" to "LIKE", "q" to "INDIFFERENT"))
        val newestFirst = listOf("a", "b", "x", "c", "d")
        SongLikeState.repairLikedOrder(newestFirst)
        assertEquals(listOf("a", "b", "x", "c", "d"), SongLikeState.likedSongRecency.value)
        assertEquals(listOf("a", "b", "x", "c", "d"), SongLikeState.likedSongs.value.map(SongItem::id))
        assertEquals(mapOf("x" to "LIKE", "q" to "INDIFFERENT"), pending(), "no vote is added, dropped or sent")
        // The next sync, whose list still lacks it, leaves it there.
        SongLikeState.replaceLikesFromRemote(listOf(song("n"), song("a"), song("b"), song("c"), song("d")))
        assertEquals(listOf("n", "a", "b", "x", "c", "d"), SongLikeState.likedSongs.value.map(SongItem::id))
        // Only once.
        SongLikeState.repairLikedOrder(listOf("x", "n", "a", "b", "c", "d"))
        assertEquals(listOf("n", "a", "b", "x", "c", "d"), SongLikeState.likedSongRecency.value)
    }

    @Test
    fun theRepairKeepsAListSortedByHandAndMovesNothingWithoutADate() {
        SongLikeState.replaceLikesLocally(listOf(song("c"), song("b"), song("a")), orderCustomized = true)
        SongLikeState.repairLikedOrder(listOf("a", "b", "c"))
        assertEquals(listOf("a", "b", "c"), SongLikeState.likedSongRecency.value)
        assertEquals(listOf("c", "b", "a"), SongLikeState.likedSongs.value.map(SongItem::id))
        assertEquals(listOf("y", "a", "b"), placeWaitingLikesByDate(listOf("y", "a", "b"), setOf("y"), listOf("a", "b")))
    }

    @Test
    fun theRepairKeepsEveryLikeWhenTheTwoSavedListsDoNotMatch() {
        val liked = listOf("x", "a", "m", "b", "n").map(::song)
        SongLikeState.replaceLikesLocally(liked)
        Settings.shared.pendingSongVotesJson = Json.encodeToString(mapOf("x" to "LIKE"))
        // An app start loads the two saved lists as they are. "m" and "n" are missing from the order; "gone" isn't liked.
        savedOrder().value = listOf("x", "gone", "a", "b")
        assertEquals(listOf("x", "a", "m", "b", "n"), SongLikeState.likedSongs.value.map(SongItem::id))
        assertEquals(listOf("x", "gone", "a", "b"), SongLikeState.likedSongRecency.value)
        SongLikeState.repairLikedOrder(listOf("a", "x", "b"))
        assertEquals(listOf("a", "x", "m", "b", "n"), SongLikeState.likedSongs.value.map(SongItem::id))
        assertEquals(mapOf("x" to "LIKE"), pending())
    }

    @Test
    fun songsImportedWhileTheAccountsListLoadsDoNotJumpToTheTop() {
        val (generation, snapshot) = SongLikeState.beginRemoteRefresh()
        SongLikeState.captureLikeImporter()(listOf(song("x")))
        assertTrue(SongLikeState.addLike(song("z")))
        assertTrue(SongLikeState.applyRemoteRefresh(generation, listOf(song("d"), song("a"), song("b")), snapshot))
        assertEquals(listOf("z", "d", "c", "a", "b", "x"), SongLikeState.likedSongRecency.value)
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
