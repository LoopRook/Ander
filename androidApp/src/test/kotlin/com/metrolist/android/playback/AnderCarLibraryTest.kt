/*
 * MetroLoop (Metrolist fork), GPL-3.0.
 * T137: what Android Auto is told: the tabs, the cover hints, Three for today and the order of the buttons.
 */

package com.metrolist.android.playback

import android.app.Application
import android.content.ContextWrapper
import android.content.res.Resources
import android.net.Uri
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
import kotlinx.coroutines.flow.flowOf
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
    private var updates = emptyList<CarPicks>()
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
            carPickUpdates = { flowOf(*updates.toTypedArray()) },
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
    fun theCarHearsOfEveryVisibleChangeAndNothingElse() {
        val first = CarPicks(listOf(song("a")), listOf(TodayPick(PickKind.GO_DEEPER, song("t"), PickReason.LikedNotRecent)))
        val otherKind = first.copy(today = first.today.map { it.copy(kind = PickKind.COME_BACK) })
        val otherTitle = otherKind.copy(mix = listOf(song("a").copy(title = "New name")))
        picks = first
        updates = listOf(first, otherKind, otherKind, otherTitle, otherTitle.copy(mix = emptyList()))
        val told = mutableListOf<Pair<String, Int>>()

        runBlocking { library.observePicks { folder, count -> told += folder to count } }

        assertEquals(
            listOf(AutomotiveMediaIds.THREE_FOR_TODAY to 1, AutomotiveMediaIds.YOUR_MIX to 2, AutomotiveMediaIds.YOUR_MIX to 0),
            told,
        )
    }

    @Test
    fun thePicksAreWatchedOnlyWhileACarOrItsScreensAreThere() {
        val browsers = CarBrowsers<String>()
        browsers.opened("car", ownScreens = false)
        browsers.opened("screens", ownScreens = true)

        browsers.closed("car", carConnected = true)
        browsers.closed("screens", carConnected = true)
        assertFalse("the car is still connected", browsers.isEmpty)
        browsers.carGone()
        assertTrue(browsers.isEmpty)

        browsers.opened("screens", ownScreens = true)
        browsers.carGone()
        assertFalse(browsers.isEmpty)
        browsers.closed("screens", carConnected = false)
        assertTrue(browsers.isEmpty)
    }

    @Test
    fun theAppsOwnCarScreensFindTheTabIconsAndShuffle() {
        picks = CarPicks(mix = listOf(song("a")))
        val icons = (children(AutomotiveMediaIds.ROOT) + children(AutomotiveMediaIds.YOUR_MIX).first()).map { it.mediaMetadata.artworkUri }

        assertEquals(
            listOf(
                R.drawable.ic_car_your_mix,
                R.drawable.ic_car_liked,
                R.drawable.ic_car_podcasts,
                R.drawable.ic_car_library,
                R.drawable.shuffle,
            ),
            icons.map { carResourceId(it, context.packageName) },
        )
        assertEquals(null, carResourceId(Uri.parse("android.resource://another.app/7"), context.packageName))
        assertEquals(null, carResourceId(Uri.parse("content://${context.packageName}/7"), context.packageName))
    }

    @Test
    fun aCoverFolderIsOneGridInItsOwnOrder() {
        val items = listOf("album/", "artist/", "song")

        val covers = carSections(items, covers = true) { it.endsWith("/") }
        assertEquals(items to emptyList<String>(), covers.grid to covers.rows)
        val list = carSections(items.reversed(), covers = false) { it.endsWith("/") }
        assertEquals(listOf("artist/", "album/") to listOf("song"), list.grid to list.rows)
    }

    @Test
    fun theTabsWithoutRoomMoveToLibraryAndHiddenOnesAreGone() {
        assertEquals(listOf("Your Mix", "Library"), library.rootChildren(2).map { it.mediaMetadata.title.toString() })
        assertEquals(
            listOf("Liked", "Podcasts", "Three for today"),
            library.libraryChildren(2).take(3).map { it.mediaMetadata.title.toString() },
        )
        assertEquals(library.libraryChildren(4).size + 2, library.libraryChildren(2).size)

        Settings.shared.hidePodcasts = true
        assertFalse((library.rootChildren(4) + library.libraryChildren(4)).any { it.mediaId == AutomotiveMediaIds.PODCASTS })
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
        assertEquals(
            listOf("like", "radio", "previous", "repeat", "shuffle", "playlist"),
            mediaButtonOrder(true, "like", "previous", "repeat", "shuffle", "radio", "playlist"),
        )
        val besideNext = listOf(CommandButton.SLOT_FORWARD_SECONDARY, CommandButton.SLOT_OVERFLOW)
        val overflow = listOf(CommandButton.SLOT_OVERFLOW)
        assertEquals(besideNext to overflow, radioButtonSlots(true).toList() to repeatButtonSlots(true).toList())
        assertEquals(overflow to besideNext, radioButtonSlots(false).toList() to repeatButtonSlots(false).toList())
        // Media3 leaves a button out of the car's list unless it may stand in the overflow; Add to playlist relies on this default.
        assertEquals(CommandButton.SLOT_OVERFLOW, CommandButton.getDefaultSlot(Player.COMMAND_INVALID, CommandButton.ICON_PLAYLIST_ADD))
    }
}
