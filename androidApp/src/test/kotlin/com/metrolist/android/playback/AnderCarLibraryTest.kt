/*
 * MetroLoop (Metrolist fork), GPL-3.0.
 * T137: what Android Auto is told: the tabs, the cover hints, Three for today and the order of the buttons.
 */

package com.metrolist.android.playback

import android.app.Application
import android.content.ContextWrapper
import android.content.res.Resources
import android.os.Bundle
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.session.CommandButton
import androidx.media3.session.MediaConstants
import androidx.media3.session.MediaLibraryService.LibraryParams
import androidx.room3.Room
import androidx.sqlite.driver.AndroidSQLiteDriver
import com.metrolist.android.R
import com.metrolist.shared.db.MusicDatabase
import com.metrolist.shared.model.AlbumItem
import com.metrolist.shared.model.ArtistItem
import com.metrolist.shared.model.ArtistTiny
import com.metrolist.shared.model.SongItem
import com.metrolist.shared.settings.HomeStyle
import com.metrolist.shared.settings.Settings
import com.metrolist.shared.ui.metroloop.home.picks.CarPicks
import com.metrolist.shared.ui.metroloop.home.picks.PickKind
import com.metrolist.shared.ui.metroloop.home.picks.PickReason
import com.metrolist.shared.ui.metroloop.home.picks.TodayPick
import com.russhwolf.settings.MapSettings
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import java.io.File

private val catalog: Map<String, String> by lazy {
    listOf("strings.xml", "metroloop_strings.xml")
        .map { File("../shared/src/commonMain/composeResources/values/$it") }
        .flatMap { Regex("""<string name="(\w+)"[^>]*>(.*?)</string>""").findAll(it.readText()) }
        .associate { it.groupValues[1] to it.groupValues[2] }
}

@Suppress("DEPRECATION")
private class EnglishResources(
    base: Resources,
) : Resources(base.assets, base.displayMetrics, base.configuration) {
    private val names = R.string::class.java.fields.associate { it.getInt(null) to it.name }

    override fun getText(id: Int): CharSequence = catalog.getValue(names.getValue(id))
}

private const val GRID = MediaConstants.EXTRAS_VALUE_CONTENT_STYLE_GRID_ITEM

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33], application = Application::class)
class AnderCarLibraryTest {
    private val application = RuntimeEnvironment.getApplication()

    // Unit tests carry no Android resources, so the names come straight from the English catalogs.
    private val context =
        object : ContextWrapper(application) {
            private val english = EnglishResources(application.resources)

            override fun getResources(): Resources = english
        }
    private lateinit var database: MusicDatabase
    private var picks = CarPicks()
    private var refreshes = 0
    private var now = 1_000_000L

    private val library by lazy {
        AutomotiveMediaLibrary(
            context = context,
            database = database,
            cachedSongIds = { emptySet() },
            isNetworkConnected = { false },
            nowMs = { now },
            refreshLikes = { true },
            loadCarPicks = { picks },
            refreshCarPicks = { refreshes++ },
        )
    }

    @Before
    fun setUp() {
        Settings.replaceSharedForTest(Settings(MapSettings()))
        Settings.shared.metroLoopHomeStyle = HomeStyle.HOME_A
        database =
            Room
                .inMemoryDatabaseBuilder(application, MusicDatabase::class.java)
                .setDriver(AndroidSQLiteDriver())
                .build()
    }

    @After
    fun tearDown() {
        database.close()
        Settings.replaceSharedForTest(null)
    }

    private fun song(id: String) =
        SongItem(id = id, title = "Song $id", thumbnail = null, artists = listOf(ArtistTiny("UC1", "Artist")), album = null)

    private fun children(parent: String): List<MediaItem> = runBlocking { library.children(parent, 0, 100) }

    private fun MediaItem.style(key: String): Int = mediaMetadata.extras?.getInt(key, -1) ?: -1

    @Test
    fun theCarShowsAndersFourTabsInOrder() {
        val tabs = children(AutomotiveMediaIds.ROOT)

        assertEquals(listOf("Your Mix", "Liked", "Podcasts", "Library"), tabs.map { it.mediaMetadata.title.toString() })
        assertTrue(tabs.all { it.mediaMetadata.isBrowsable == true && it.mediaMetadata.artworkUri?.scheme == "android.resource" })
        assertFalse(
            (tabs + library.rootItem).any {
                it.mediaMetadata.title
                    .toString()
                    .contains("Metrolist")
            },
        )
    }

    @Test
    fun threeForTodayIsTheFirstThingInLibraryAndNoTabIsRepeatedThere() {
        val inside = children(AutomotiveMediaIds.COLLECTIONS).map { it.mediaId }

        assertEquals(AutomotiveMediaIds.THREE_FOR_TODAY, inside.first())
        assertTrue(AutomotiveMediaIds.HISTORY in inside && AutomotiveMediaIds.DOWNLOADS in inside)
        assertTrue(children(AutomotiveMediaIds.ROOT).none { it.mediaId in inside })
    }

    @Test
    fun aCarWithRoomForFewerTabsFindsTheRestInLibrary() {
        assertEquals(
            listOf(AutomotiveMediaIds.YOUR_MIX, AutomotiveMediaIds.COLLECTIONS),
            anderCarRoot(2, anderHome = true, podcastsHidden = false),
        )
        assertEquals(
            listOf(AutomotiveMediaIds.LIKED, AutomotiveMediaIds.PODCASTS, AutomotiveMediaIds.THREE_FOR_TODAY),
            anderCarLibrary(2, anderHome = true, podcastsHidden = false).take(3),
        )
    }

    @Test
    fun metrolistsHomeAndHiddenPodcastsChangeTheTabs() {
        assertEquals(
            listOf(AutomotiveMediaIds.HOME, AutomotiveMediaIds.LIKED, AutomotiveMediaIds.COLLECTIONS),
            anderCarRoot(4, anderHome = false, podcastsHidden = true),
        )
        assertFalse(AutomotiveMediaIds.THREE_FOR_TODAY in anderCarLibrary(4, anderHome = false, podcastsHidden = true))
    }

    private fun item(id: String): MediaItem? = runBlocking { library.item(id) }

    private fun shuffleOf(folder: String): MediaItem = MediaItem.Builder().setMediaId(AutomotiveMediaIds.shuffle(folder)).build()

    @Test
    fun aCarWithRoomForTwoKeepsAndersNameForLiked() {
        library.rootChildren(4)
        children(AutomotiveMediaIds.LIKED)
        assertEquals("Liked", library.queueTitle(shuffleOf(AutomotiveMediaIds.LIKED)))

        library.rootChildren(2)

        assertEquals("Liked", library.queueTitle(shuffleOf(AutomotiveMediaIds.LIKED)))
    }

    @Test
    fun yourMixKeepsItsNameWithoutTheTabsBeingRead() {
        children(AutomotiveMediaIds.YOUR_MIX)

        assertEquals("Your Mix", library.queueTitle(shuffleOf(AutomotiveMediaIds.YOUR_MIX)))
    }

    @Test
    fun lookingUpAnAlbumOrArtistAsksForNoNewPicks() {
        val album = AlbumItem(id = "MPREb_1", title = "Record", thumbnail = null, artists = listOf(ArtistTiny("UC1", "Artist")))
        picks = CarPicks(today = listOf(TodayPick(PickKind.GO_DEEPER, album, PickReason.FewSongs("Artist", 3))))

        assertEquals("Record", item(AutomotiveMediaIds.album("MPREb_1"))?.mediaMetadata?.title)
        item(AutomotiveMediaIds.album("MPREb_unknown"))
        item(AutomotiveMediaIds.artist("UCunknown"))

        assertEquals(0, refreshes)
    }

    @Test
    fun aTabThatIsSwitchedOffCannotBeLookedUp() {
        val tabs = listOf(AutomotiveMediaIds.YOUR_MIX, AutomotiveMediaIds.THREE_FOR_TODAY, AutomotiveMediaIds.PODCASTS)
        assertTrue(tabs.all { item(it) != null })

        Settings.shared.metroLoopHomeStyle = HomeStyle.METROLIST
        Settings.shared.hidePodcasts = true

        assertEquals(listOf(null, null, null), tabs.map(::item))
    }

    @Test
    fun songsAndEpisodesAskForCovers() {
        val covers = children(AutomotiveMediaIds.ROOT).dropLast(1) + children(AutomotiveMediaIds.COLLECTIONS).first()
        assertEquals(4, covers.size)
        covers.forEach {
            assertEquals(it.mediaId, GRID, it.style(MediaConstants.EXTRAS_KEY_CONTENT_STYLE_PLAYABLE))
            assertEquals(it.mediaId, GRID, it.style(MediaConstants.EXTRAS_KEY_CONTENT_STYLE_BROWSABLE))
        }

        val asked =
            LibraryParams
                .Builder()
                .setRecent(true)
                .setExtras(Bundle().apply { putInt("kept", 7) })
                .build()
        val answer = anderCarRootParams(asked)
        assertTrue(answer.isRecent)
        assertFalse(answer.isOffline || answer.isSuggested)
        assertEquals(
            MediaConstants.EXTRAS_VALUE_CONTENT_STYLE_CATEGORY_LIST_ITEM,
            answer.extras.getInt(MediaConstants.EXTRAS_KEY_CONTENT_STYLE_BROWSABLE),
        )
        assertEquals(7, answer.extras.getInt("kept"))
        assertEquals(GRID, answer.extras.getInt(MediaConstants.EXTRAS_KEY_CONTENT_STYLE_PLAYABLE))
        assertEquals(GRID, anderCarRootParams(null).extras.getInt(MediaConstants.EXTRAS_KEY_CONTENT_STYLE_PLAYABLE))
    }

    @Test
    fun yourMixIsShuffleThenTheSongsOfHomeInOrder() {
        picks = CarPicks(mix = listOf(song("a"), song("b"), song("c")))

        val items = children(AutomotiveMediaIds.YOUR_MIX)

        assertEquals(AutomotiveMediaIds.shuffle(AutomotiveMediaIds.YOUR_MIX), items.first().mediaId)
        assertEquals(listOf("a", "b", "c"), items.drop(1).map { AutomotiveMediaIds.songId(it.mediaId) })
        val queue = runBlocking { library.resolveSongQueue(items[2]) }
        assertEquals(listOf("a", "b", "c"), queue?.songs?.map { it.id })
        assertEquals(1, queue?.startIndex)
    }

    @Test
    fun threeForTodayShowsWhatIsSavedAndAsksForNewOnesBehindIt() {
        val album = AlbumItem(id = "MPREb_1", title = "Record", thumbnail = null, artists = listOf(ArtistTiny("UC1", "Artist")))
        val near = PickReason.FansAlsoLike("UC1", "Artist", "Neighbor")
        picks =
            CarPicks(
                today =
                    listOf(
                        TodayPick(PickKind.GO_DEEPER, album, PickReason.FewSongs("Artist", 3)),
                        TodayPick(PickKind.SOMEWHERE_NEAR, ArtistItem("UC2", "Neighbor", null), near),
                        TodayPick(PickKind.COME_BACK, song("s"), PickReason.LikedNotRecent),
                    ),
            )

        val items = children(AutomotiveMediaIds.THREE_FOR_TODAY)

        assertEquals(listOf("Record", "Neighbor", "Song s"), items.map { it.mediaMetadata.title.toString() })
        assertEquals(
            listOf("Go deeper \u00B7 Artist", "Somewhere near", "Come back \u00B7 Artist"),
            items.map { it.mediaMetadata.subtitle.toString() },
        )
        assertEquals(listOf(true, true, false), items.map { it.mediaMetadata.isBrowsable })
        assertEquals(1, refreshes)

        // The car reads the folder again when it is told of a change; that must not start the next refresh.
        children(AutomotiveMediaIds.THREE_FOR_TODAY)
        assertEquals(1, refreshes)
        now += CAR_PICKS_REFRESH_MS
        children(AutomotiveMediaIds.THREE_FOR_TODAY)
        assertEquals(2, refreshes)
    }

    @Test
    fun likeIsFirstAndStartRadioSecondInTheCarOnly() {
        fun order(inCar: Boolean) = mediaButtonOrder(inCar, "like", null, "repeat", "shuffle", "radio", "playlist")

        assertEquals(listOf("like", "radio", "repeat", "shuffle", "playlist"), order(inCar = true))
        assertEquals(listOf("like", "repeat", "shuffle", "radio", "playlist"), order(inCar = false))
        // Media3 leaves a button out of the car's list unless it may stand in the overflow; Start radio relies on this default.
        assertEquals(CommandButton.SLOT_OVERFLOW, CommandButton.getDefaultSlot(Player.COMMAND_INVALID, CommandButton.ICON_RADIO))
    }
}
