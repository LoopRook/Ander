/*
 * MetroLoop (Metrolist fork), GPL-3.0.
 * T137: Ander in Android Auto. Which tabs the car shows, what sits inside Library, the cover-style hints and the order of
 * the playing screen's buttons. Pure, so it is tested without a car; AutomotiveMediaLibrary and MusicService use it.
 */

package com.metrolist.android.playback

import android.content.Context
import android.net.Uri
import android.os.Bundle
import androidx.media3.session.CommandButton
import androidx.media3.session.MediaConstants
import androidx.media3.session.MediaLibraryService.LibraryParams
import com.metrolist.android.R
import com.metrolist.android.ui.metroloop.webPrefetchAllowed
import com.metrolist.shared.db.MusicDatabase
import com.metrolist.shared.ui.metroloop.home.picks.HomePicks
import com.metrolist.shared.ui.metroloop.home.picks.HomePicksHolder
import com.metrolist.shared.ui.metroloop.home.picks.PickKind
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** The car asks for the day's picks at most this often; [HomePicks] itself then only fetches what the day still lacks. */
internal const val CAR_PICKS_REFRESH_MS = 10L * 60_000L

/** Folders whose songs and episodes are shown as covers. */
internal val anderCarCoverFolders =
    setOf(AutomotiveMediaIds.YOUR_MIX, AutomotiveMediaIds.LIKED, AutomotiveMediaIds.PODCASTS, AutomotiveMediaIds.THREE_FOR_TODAY)

/**
 * The tabs before Library. With Metrolist's own Home there are no picks, so its Home takes the first place; with podcasts
 * hidden there is no Podcasts tab.
 */
private fun anderCarTabs(
    anderHome: Boolean,
    podcastsHidden: Boolean,
): List<String> =
    listOfNotNull(
        if (anderHome) AutomotiveMediaIds.YOUR_MIX else AutomotiveMediaIds.HOME,
        AutomotiveMediaIds.LIKED,
        AutomotiveMediaIds.PODCASTS.takeUnless { podcastsHidden },
    )

/** The top level. Android Auto asks for four; the app's own car screens ask for everything and get one flat list. */
internal fun anderCarRoot(
    childLimit: Int,
    anderHome: Boolean,
    podcastsHidden: Boolean,
): List<String> {
    val tabs = anderCarTabs(anderHome, podcastsHidden)
    if (childLimit == Int.MAX_VALUE) return tabs + anderCarLibrary(childLimit, anderHome, podcastsHidden)
    return tabs.take((childLimit - 1).coerceAtLeast(0)) + AutomotiveMediaIds.COLLECTIONS
}

/** Everything that is not a tab, Three for today first. A car with room for fewer tabs finds the missing ones on top. */
internal fun anderCarLibrary(
    childLimit: Int,
    anderHome: Boolean,
    podcastsHidden: Boolean,
): List<String> {
    val withoutRoom = anderCarTabs(anderHome, podcastsHidden).drop((childLimit - 1).coerceAtLeast(0))
    return withoutRoom +
        listOfNotNull(
            AutomotiveMediaIds.THREE_FOR_TODAY.takeIf { anderHome },
            AutomotiveMediaIds.PINNED_PLAYLISTS,
            AutomotiveMediaIds.HISTORY,
            AutomotiveMediaIds.DOWNLOADS,
            AutomotiveMediaIds.TOP,
            AutomotiveMediaIds.CACHED,
            AutomotiveMediaIds.UPLOADED,
            AutomotiveMediaIds.SONGS,
            AutomotiveMediaIds.ALBUMS,
            AutomotiveMediaIds.ARTISTS,
            AutomotiveMediaIds.PLAYLISTS,
            AutomotiveMediaIds.YOUTUBE_PLAYLISTS,
            AutomotiveMediaIds.HOME.takeIf { anderHome },
        )
}

/**
 * The answer to the car's first question. Media3 hands the car the extras of these params, not those of the root item, so
 * the cover style has to be here to count for every folder that does not say otherwise.
 */
internal fun anderCarRootParams(params: LibraryParams?): LibraryParams =
    LibraryParams
        .Builder()
        .setRecent(params?.isRecent == true)
        .setOffline(params?.isOffline == true)
        .setSuggested(params?.isSuggested == true)
        .setExtras(
            Bundle(params?.extras ?: Bundle.EMPTY).apply {
                putInt(MediaConstants.EXTRAS_KEY_CONTENT_STYLE_PLAYABLE, MediaConstants.EXTRAS_VALUE_CONTENT_STYLE_GRID_ITEM)
                putInt(MediaConstants.EXTRAS_KEY_CONTENT_STYLE_BROWSABLE, MediaConstants.EXTRAS_VALUE_CONTENT_STYLE_CATEGORY_LIST_ITEM)
            },
        ).build()

/** The line under a pick: its place in Three for today, the same words as on Home. */
internal fun PickKind.carLabel(context: Context): String =
    context.getString(
        when (this) {
            PickKind.GO_DEEPER -> R.string.metroloop_picks_go_deeper
            PickKind.SOMEWHERE_NEAR -> R.string.metroloop_picks_somewhere_near
            PickKind.COME_BACK -> R.string.metroloop_picks_come_back
        },
    )

/**
 * The buttons beside play. Android Auto puts the first one left of Previous, the second one right of Next and the rest
 * behind the three dots. The phone's notification reads the same list, so it keeps its own order while no car is connected.
 */
internal fun <T : Any> mediaButtonOrder(
    inCar: Boolean,
    like: T,
    previous: T?,
    repeat: T,
    shuffle: T,
    radio: T?,
    addToPlaylist: T?,
): List<T> =
    if (inCar) {
        listOfNotNull(like, radio, previous, repeat, shuffle, addToPlaylist)
    } else {
        listOfNotNull(like, previous, repeat, shuffle, radio, addToPlaylist)
    }

/**
 * Clients that place buttons by slot ignore the order above, so in the car Start radio also claims the place beside Next
 * and Repeat gives it up.
 */
internal fun radioButtonSlots(inCar: Boolean): IntArray =
    if (inCar) intArrayOf(CommandButton.SLOT_FORWARD_SECONDARY, CommandButton.SLOT_OVERFLOW) else intArrayOf(CommandButton.SLOT_OVERFLOW)

internal fun repeatButtonSlots(inCar: Boolean): IntArray =
    if (inCar) intArrayOf(CommandButton.SLOT_OVERFLOW) else intArrayOf(CommandButton.SLOT_FORWARD_SECONDARY, CommandButton.SLOT_OVERFLOW)

/** The app's own drawable behind an `android.resource://` address, for the app's own car screens. */
internal fun carResourceId(
    uri: Uri?,
    packageName: String,
): Int? =
    uri
        ?.takeIf { it.scheme == "android.resource" && it.authority == packageName }
        ?.lastPathSegment
        ?.toIntOrNull()

internal class CarSections<T>(
    val grid: List<T>,
    val rows: List<T>,
)

/** A folder on the app's own car screens. A cover folder is one grid in its own order; elsewhere folders come first, songs below. */
internal fun <T> carSections(
    items: List<T>,
    covers: Boolean,
    isFolder: (T) -> Boolean,
): CarSections<T> {
    if (covers) return CarSections(grid = items, rows = emptyList())
    val (folders, songs) = items.partition(isFolder)
    return CarSections(grid = folders, rows = songs)
}

/**
 * Who is browsing Ander for a car. Android Auto never says goodbye, and its connection can time out while the car is still
 * there, so a car's browser counts until the car itself is gone. The app's own car screens do say goodbye.
 */
internal class CarBrowsers<T : Any> {
    private val browsers = HashMap<T, Boolean>()

    val isEmpty: Boolean get() = browsers.isEmpty()

    fun opened(
        browser: T,
        ownScreens: Boolean,
    ) {
        browsers[browser] = ownScreens
    }

    fun closed(
        browser: T,
        carConnected: Boolean,
    ) {
        if (!carConnected || browsers[browser] == true) browsers.remove(browser)
    }

    fun carGone() {
        browsers.values.removeAll { ownScreens -> !ownScreens }
    }
}

/** The one [HomePicks] the phone's Home uses, so the car shows the same day. Its holder belongs to the main thread. */
internal suspend fun carHomePicks(
    context: Context,
    database: MusicDatabase,
): HomePicks {
    val appContext = context.applicationContext
    return withContext(Dispatchers.Main.immediate) { HomePicksHolder.get(database) { appContext.webPrefetchAllowed() } }
}
