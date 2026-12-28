package com.metrolist.shared.state

import com.metrolist.shared.api.musicvideo.MusicVideoCounterpart
import com.metrolist.shared.api.musicvideo.parseAlbumVideoLinks
import com.metrolist.shared.model.AlbumTiny
import com.metrolist.shared.model.ArtistTiny
import com.metrolist.shared.model.SongItem
import com.metrolist.shared.settings.Settings
import com.russhwolf.settings.MapSettings
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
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
        seconds: Long? = null,
        album: String? = null,
    ) = SongItem(
        id = id,
        title = title,
        artists = listOf(ArtistTiny(null, artist)),
        album = album?.let { AlbumTiny(it, "") },
        thumbnail = "",
        musicVideoType = type,
        duration = seconds,
    )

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
    fun likedMusicPlaysAndCountsWhatItsPageListsAndOtherCollectionsPlayEverything() {
        like(video, other, album)
        assertEquals(0, LikedDoubles.hiddenCount())
        LikedDoubles.learn(listOf(link("s", "v", omv), link("v", "s", atv)))
        val all = SongLikeState.likedSongs.value
        assertEquals(listOf("o", "s"), ids(LikedDoubles.toPlay("liked", all)))
        assertEquals(listOf("o", "s"), ids(LikedDoubles.toPlay("auto:liked", all)))
        assertEquals(listOf("v", "o", "s"), ids(LikedDoubles.toPlay("auto:downloaded", all)))
        assertEquals(1, LikedDoubles.hiddenCount())
        assertEquals(listOf("v", "o", "s"), ids(SongLikeState.likedSongs.value), "nothing is unliked")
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
        val answer: suspend (SongItem) -> List<MusicVideoCounterpart> = {
            asked += it.id
            emptyList()
        }
        runBlocking {
            LikedDoubles.check(pauseMs = 0, ask = answer)
            LikedDoubles.check(pauseMs = 0, ask = answer)
        }
        assertEquals(listOf("s"), asked, "the video has no album to ask about")
        // Kept for the next start of the app.
        val saved = Json.decodeFromString<VideoLinks>(Settings.shared.metroLoopVideoLinksJson)
        assertEquals(VideoLinks(asked = setOf("s")), saved)
    }

    /** One track row of an album page, cut down from a real answer. */
    private fun row(
        plays: String,
        type: String,
        credits: String?,
    ) = """{"musicResponsiveListItemRenderer":{
        "flexColumns":[{"musicResponsiveListItemFlexColumnRenderer":{"text":{"runs":[{"text":"Blue","navigationEndpoint":{"watchEndpoint":
        {"videoId":"$plays","watchEndpointMusicSupportedConfigs":{"watchEndpointMusicConfig":{"musicVideoType":"$type"}}}}}]}}}],
        "menu":{"menuRenderer":{"items":[
        {"menuNavigationItemRenderer":{"navigationEndpoint":{"browseEndpoint":{"browseId":"UCartist"}}}},
        {"menuNavigationItemRenderer":{"navigationEndpoint":{"browseEndpoint":{"browseId":"${credits ?: "none"}"}}}}]}},
        "playlistItemData":{"videoId":"$plays"}}}"""

    private fun albumPage(vararg rows: String) =
        Json.decodeFromString<JsonObject>("""{"contents":{"musicShelfRenderer":{"contents":[${rows.joinToString(",")}]}}}""")

    @Test
    fun theAlbumPageNamesBothTheVideoItPlaysAndTheSongItself() {
        like(album, video, other)
        val page = albumPage(row("o", atv, "MPTCo"), row("v", omv, "MPTCs"), row("x", omv, null))
        runBlocking { LikedDoubles.check(pauseMs = 0) { parseAlbumVideoLinks(page).orEmpty() } }
        assertEquals(mapOf("v" to "s"), LikedDoubles.currentLinks().songOfVideo)
        assertEquals(listOf("s", "o"), ids(LikedDoubles.withoutLinkedVideos(SongLikeState.likedSongs.value)))
        assertEquals(null, parseAlbumVideoLinks(albumPage()), "a page without tracks is no answer")
    }

    @Test
    fun songsTheFirstBuildAskedInVainAreAskedAgainAndItsLinksStay() {
        like(album, video)
        Settings.shared.metroLoopVideoLinksJson = """{"songOfVideo":{"x":"y"},"asked":["s","v"]}"""
        runBlocking { LikedDoubles.check(pauseMs = 0) { listOf(link("s", "v", omv), link("v", "s", atv)) } }
        assertEquals(mapOf("x" to "y", "v" to "s"), LikedDoubles.currentLinks().songOfVideo)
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
    fun differentSongsWithTheSameWordsAfterTheDashAreNoDoubles() {
        fun pairs(vararg songs: SongItem) = findLikedDoubles(songs.toList(), emptyMap()).map { ids(it.copies) }

        fun upload(
            id: String,
            title: String,
            seconds: Long,
        ) = song(id, title, "Fan Channel", omv, seconds)
        val symphony = upload("v", "Symphony [With Lyrics] (A.B.A Theme) - Guilty Gear Strive OST", 354)
        val carve = upload("w", "Let Me Carve Your Way [With Lyrics] (Zato Theme) - Guilty Gear Strive OST", 361)
        val song = song("s", "Symphony", "Game Studio", atv, 357)
        assertEquals(emptyList(), pairs(symphony, carve))
        assertEquals(listOf(listOf("v", "s")), pairs(symphony, carve, song))
        assertEquals(emptyList(), pairs(symphony, song("s", "Symphony", "Game Studio", atv, 200)), "another song called that")
        assertEquals(emptyList(), pairs(upload("a", "One - Fan Channel Cover", 200), upload("b", "Two - Fan Channel Cover", 200)))
        assertEquals(emptyList(), pairs(upload("a", "One - Fan Channel", 200), upload("b", "Two - Fan Channel", 200)))
        val covers = listOf("One", "Two / Second Name", "Three")
        assertEquals(
            emptyList(),
            pairs(*covers.map { song(it, "【MV】$it - Singer【COVER】", "Singer (Group)", omv, 200) }.toTypedArray()),
        )
        assertEquals(emptyList(), pairs(upload("a", "X + Y Mashup - Fan Channel", 200), upload("b", "Z Mashup - Fan Channel", 200)))
    }

    @Test
    fun theArtistInFrontOfTheDashCountsAlsoTogetherWithAnother() {
        fun pairs(vararg songs: SongItem) = findLikedDoubles(songs.toList(), emptyMap()).map { ids(it.copies) }
        assertEquals(listOf(listOf("s", "v")), pairs(album, song("v", "Other x Artist - Blue", "Artist", omv)))
        assertEquals(listOf(listOf("s", "v")), pairs(album, song("v", "Blue - Artist", "Artist", omv)))
        assertEquals(listOf(listOf("a", "b")), pairs(song("a", "X - Blue", "One", omv), song("b", "X - Blue (Lyrics)", "Two", omv)))
        assertEquals(emptyList(), pairs(album, song("v", "Someone - Blue", "Some Channel", omv)))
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
