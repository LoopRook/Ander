package com.metrolist.shared.state

import com.metrolist.shared.api.musicvideo.MusicVideoCounterpart
import com.metrolist.shared.model.ArtistTiny
import com.metrolist.shared.model.SongItem
import com.metrolist.shared.settings.Settings
import com.russhwolf.settings.MapSettings
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.Json
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** T156: only a pair YouTube links itself is hidden from the Liked list; a shared name is only ever a suggestion. */
class LikedDoublesTest {
    private val atv = "MUSIC_VIDEO_TYPE_ATV"
    private val omv = "MUSIC_VIDEO_TYPE_OMV"

    private fun song(
        id: String,
        title: String = id,
        artist: String = "Artist",
        type: String? = atv,
    ) = SongItem(id = id, title = title, artists = listOf(ArtistTiny(null, artist)), album = null, thumbnail = "", musicVideoType = type)

    private val album = song("s", "Blue")
    private val video = song("v", "Artist - Blue (Official Video)", type = omv)
    private val other = song("o", "Green")

    private fun link(
        from: String,
        to: String,
        toType: String? = null,
    ) = MusicVideoCounterpart(from, to, toType, null)

    private fun ids(songs: List<SongItem>) = songs.map(SongItem::id)

    private fun like(vararg songs: SongItem) {
        SongLikeState.replaceLikesLocally(songs.toList())
        Settings.shared.pendingSongVotesJson = "{}"
    }

    @BeforeTest
    fun setUp() {
        Settings.replaceSharedForTest(Settings(MapSettings()))
        SongLikeState.refreshFromSettings()
        SongLikeState.activateCurrentAccount()
    }

    @AfterTest
    fun tearDown() {
        Settings.replaceSharedForTest(null)
        SongLikeState.refreshFromSettings()
    }

    @Test
    fun aLinkIsCertainOnlyWhenOneSideIsTheSongAndTheOtherTheVideo() {
        assertEquals(mapOf("v" to "s"), certainVideoLinks(listOf(link("s", "v", omv), link("v", "s", atv))) { null })
        assertEquals(mapOf("v" to "s"), certainVideoLinks(listOf(link("s", "v", omv))) { if (it == "s") atv else null })
        assertEquals(emptyMap(), certainVideoLinks(listOf(link("s", "v", omv))) { null }, "what the other one is isn't known")
        assertEquals(emptyMap(), certainVideoLinks(listOf(link("a", "b", omv), link("b", "a", omv))) { null }, "two videos")
        assertEquals(emptyMap(), certainVideoLinks(listOf(link("a", "b", atv), link("b", "a", atv))) { null }, "two songs")
    }

    @Test
    fun theVideoLeavesTheListOnlyWhileItsSongIsInItAndNameTwinsStay() {
        val links = mapOf("v" to "s")
        assertEquals(listOf("o", "s"), ids(listOf(video, other, album).withoutLinkedVideos(links)))
        assertEquals(listOf("v", "o"), ids(listOf(video, other).withoutLinkedVideos(links)))
        assertEquals(listOf("v", "o", "s"), ids(listOf(video, other, album).withoutLinkedVideos(emptyMap())))
    }

    @Test
    fun hidingAVideoKeepsItLikedAndSortingByHandKeepsItsPlace() {
        like(video, other, album)
        runBlocking { LikedDoubles.check(pauseMs = 0) { listOf(link("s", "v", omv), link("v", "s", atv)) } }
        val shown = runBlocking { LikedDoubles.shown(flowOf(SongLikeState.likedSongs.value)).first() }
        assertEquals(listOf("o", "s"), ids(shown))
        assertEquals(setOf("v", "o", "s"), SongLikeState.likedSongIds.value)
        assertEquals("{}", Settings.shared.pendingSongVotesJson, "nothing goes to the account")
        assertEquals(listOf("s", "v", "o"), ids(withHiddenLikes(listOf(album, other), listOf(video, other, album))))
    }

    @Test
    fun linksKeptFromAnEarlierStartAreUsedAtOnce() {
        Settings.shared.metroLoopVideoLinksJson = Json.encodeToString(VideoLinks(mapOf("v" to "s")))
        val shown = runBlocking { LikedDoubles.shown(flowOf(listOf(video, other, album))).first() }
        assertEquals(listOf("o", "s"), ids(shown))
    }

    @Test
    fun youTubeIsAskedOnceAndOnlyAboutSongsThatShareAName() {
        like(album, video, other)
        val asked = mutableListOf<String>()
        val answer: suspend (String) -> List<MusicVideoCounterpart> = {
            asked += it
            emptyList()
        }
        runBlocking {
            LikedDoubles.check(pauseMs = 0, ask = answer)
            LikedDoubles.check(pauseMs = 0, ask = answer)
        }
        assertEquals(listOf("v", "s"), asked)
        // Kept for the next start of the app.
        val saved = Json.decodeFromString<VideoLinks>(Settings.shared.metroLoopVideoLinksJson)
        assertEquals(VideoLinks(asked = setOf("v", "s")), saved)
    }

    @Test
    fun aFailedQuestionIsAskedAgainLaterAndAFewInARowStopTheRound() {
        like(*(1..5).flatMap { listOf(song("s$it", "Name $it"), song("v$it", "Name $it", type = omv)) }.toTypedArray())
        var asked = 0
        runBlocking {
            LikedDoubles.check(pauseMs = 0) {
                asked++
                error("offline")
            }
        }
        assertEquals(3, asked)
        assertTrue(LikedDoubles.currentLinks().asked.isEmpty())
    }

    @Test
    fun aPairThatComesAlongWithAQueueIsKeptOnlyWhenBothAreLiked() {
        like(album, video)
        LikedDoubles.learn(listOf(link("s", "v", omv), link("x", "y", omv), link("y", "x", atv)))
        assertEquals(mapOf("v" to "s"), LikedDoubles.currentLinks().songOfVideo)
    }

    @Test
    fun linkedPairsComeFirstWithTheSongInFront() {
        val twin = song("t", "Green", type = null)
        val doubles = findLikedDoubles(listOf(other, video, twin, album), mapOf("v" to "s"))
        assertEquals(listOf(true to listOf("s", "v"), false to listOf("o", "t")), doubles.map { it.linked to ids(it.copies) })
    }

    @Test
    fun aSharedNameCountsOnlyWithASharedArtistAndNotForAnotherVersion() {
        fun pairs(vararg songs: SongItem) = findLikedDoubles(songs.toList(), emptyMap()).map { ids(it.copies) }
        assertEquals(listOf(listOf("s", "v")), pairs(album, video))
        assertEquals(listOf(listOf("s", "v")), pairs(album, song("v", "Artist - Blue (Official Video)", "Some Channel", omv)))
        assertEquals(listOf(listOf("s", "v")), pairs(album, song("v", "Blue", "ArtistVEVO", omv)))
        assertEquals(emptyList(), pairs(album, song("b", "Blue", "Someone Else")))
        assertEquals(emptyList(), pairs(album, song("b", "Blue (Live)"), song("c", "Blue (Remix)")))
    }

    @Test
    fun unlikingOneCopyLeavesTheOtherAndShowsAVideoWhoseSongIsGone() {
        like(album, video, other)
        LikedDoubles.learn(listOf(link("s", "v", omv)))
        assertTrue(SongLikeState.removeLike("s"))
        assertEquals(setOf("v", "o"), SongLikeState.likedSongIds.value)
        assertEquals(mapOf("s" to "INDIFFERENT"), Json.decodeFromString<Map<String, String>>(Settings.shared.pendingSongVotesJson))
        assertEquals(listOf("v", "o"), ids(LikedDoubles.withoutLinkedVideos(SongLikeState.likedSongs.value)))
        assertEquals(emptyList(), LikedDoubles.find(SongLikeState.likedSongs.value))
    }
}
