/*
 * MetroLoop (Metrolist fork), GPL-3.0.
 * T109: the Search tab before anything is typed, while Mural or Slate is on: the shared page with the app's player, screens
 * and menus behind it.
 */

package com.metrolist.android.ui.metroloop

import android.provider.Settings.Global
import androidx.activity.compose.BackHandler
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import com.metrolist.android.LocalMiniPlayerBottomInset
import com.metrolist.android.playback.LocalPlayerConnection
import com.metrolist.android.ui.utils.playSong
import com.metrolist.shared.model.AlbumItem
import com.metrolist.shared.model.ArtistItem
import com.metrolist.shared.model.PlaylistItem
import com.metrolist.shared.model.SongItem
import com.metrolist.shared.model.YTItem
import com.metrolist.shared.settings.BlockedContent
import com.metrolist.shared.ui.metroloop.LocalPressMotion
import com.metrolist.shared.ui.metroloop.PressWaits
import com.metrolist.shared.ui.metroloop.explore.ExploreActions
import com.metrolist.shared.ui.metroloop.explore.ExploreHolder
import com.metrolist.shared.ui.metroloop.explore.ExplorePage
import com.metrolist.shared.ui.metroloop.explore.ExploreStatus
import com.metrolist.shared.ui.metroloop.explore.allowed
import com.metrolist.shared.ui.metroloop.explore.canShow
import com.metrolist.shared.ui.metroloop.explore.explorePlayKey
import com.metrolist.shared.ui.metroloop.home.HomeLook
import com.metrolist.shared.ui.metroloop.home.LocalAnderHomeSideways
import com.metrolist.shared.ui.metroloop.home.bar.homeBarSearchRoom
import com.metrolist.shared.ui.navigation.Navigator
import com.metrolist.shared.ui.navigation.Screen
import com.metrolist.shared.youtube.playback.PlaybackNetworkStateStore
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
internal fun ExploreRoute(
    look: HomeLook,
    navigator: Navigator,
    scope: CoroutineScope,
    onMenu: (YTItem) -> Unit,
) {
    val context = LocalContext.current
    val player = LocalPlayerConnection.current
    val loaded by ExploreHolder.explore.state.collectAsState()
    val loadedPicks by ExploreHolder.explore.moodPicks.collectAsState()
    // Something blocked or hidden since the page was read goes at once.
    val blocked by BlockedContent.version.collectAsState()
    val state = remember(loaded, blocked) { loaded.allowed() }
    val picks = remember(loadedPicks, blocked) { loadedPicks.allowed() }
    val network by PlaybackNetworkStateStore.state.collectAsState()
    // Read again when a connection comes back; inside half an hour this asks nothing.
    LaunchedEffect(network.connected, blocked) {
        ExploreHolder.refresh()
        if (network.connected) ExploreHolder.retryMood()
    }
    // Every mood is read while the page is open, so its card is there when the wheel stops. Leaving the page ends it.
    LaunchedEffect(network.connected, loaded.moods) {
        if (network.connected) withContext(Dispatchers.Default) { ExploreHolder.explore.loadMoodsAhead(ExploreHolder.mood) }
    }
    val animationsOn = remember(context) { Global.getFloat(context.contentResolver, Global.ANIMATOR_DURATION_SCALE, 1f) != 0f }
    // Back closes the full list, then the part that is open in place, and only then leaves the page.
    BackHandler(enabled = ExploreHolder.open != null && state.ways.any { it.kind == ExploreHolder.open }) { ExploreHolder.open = null }
    val list = ExploreHolder.list
    val listShown = list != null && canShow(list, state, picks)
    LaunchedEffect(list, listShown) { if (list != null && !listShown) ExploreHolder.closeList() }
    BackHandler(enabled = listShown, onBack = ExploreHolder::closeList)
    val actions =
        remember(navigator, player, scope, onMenu) {
            ExploreActions(
                open = { item ->
                    when (item) {
                        is SongItem -> {
                            scope.launch {
                                PressWaits.hold(item.id) {
                                    playSong(item, player, scope)
                                    player?.awaitMusic()
                                }
                            }
                        }

                        is AlbumItem -> {
                            navigator.navigate(Screen.Album(item.id))
                        }

                        is ArtistItem -> {
                            navigator.navigate(Screen.Artist(item.id))
                        }

                        is PlaylistItem -> {
                            navigator.navigate(Screen.Playlist(item.id, thumbnailHint = item.thumbnail))
                        }

                        else -> {
                            Unit
                        }
                    }
                },
                menu = onMenu,
                play = { item ->
                    scope.launch {
                        PressWaits.hold(explorePlayKey(item)) {
                            when (item) {
                                is SongItem -> {
                                    playSong(item, player, scope)
                                    player?.awaitMusic()
                                }

                                is AlbumItem -> {
                                    player?.run { awaitMusic(playAlbum(item.id, item.title)) }
                                }

                                is PlaylistItem -> {
                                    player?.run { awaitMusic(playPlaylist(item.id, item.title)) }
                                }

                                else -> {
                                    Unit
                                }
                            }
                        }
                    }
                },
                loadMood = ExploreHolder::loadMood,
                retry = { ExploreHolder.refresh(force = true) },
            )
        }
    CompositionLocalProvider(LocalPressMotion provides animationsOn) {
        ExplorePage(
            state = state,
            picks = picks,
            look = look,
            status =
                ExploreStatus(
                    online = network.connected,
                    animationsOn = animationsOn,
                    bottomInset = LocalMiniPlayerBottomInset.current,
                    // MetroLoop: T138 sideways the row stands beside the mini player, inside its room
                    searchRoom = if (LocalAnderHomeSideways.current) 0.dp else homeBarSearchRoom(LocalDensity.current),
                ),
            actions = actions,
        )
    }
}
