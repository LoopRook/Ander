/*
 * MetroLoop (Metrolist fork), GPL-3.0.
 * T143: the app's song menu for the song the recap's story plays.
 */

package com.metrolist.android.ui.metroloop

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import com.metrolist.android.playback.LocalPlayerConnection
import com.metrolist.android.ui.menu.SongMenu
import com.metrolist.shared.model.SongItem
import com.metrolist.shared.state.SongLikeState
import com.metrolist.shared.ui.components.PopupContent
import com.metrolist.shared.ui.components.isLikedAsState
import com.metrolist.shared.ui.metroloop.recap.RecapSongMenu
import com.metrolist.shared.ui.metroloop.recap.rememberRecapPlaylistPicker
import com.metrolist.shared.ui.navigation.LocalNavigator
import com.metrolist.shared.ui.navigation.Screen
import org.koin.compose.koinInject

private class AskedMenu(
    val song: SongItem,
    val closed: (goOn: Boolean) -> Unit,
)

/**
 * The story goes on when the menu closes. Playing something from it leaves the story ([leaveStory]), so the player's own bar is
 * there again; an artist or album opens over it.
 */
@Composable
internal fun rememberRecapSongMenu(leaveStory: () -> Unit): RecapSongMenu {
    val navigator = LocalNavigator.current
    val player = LocalPlayerConnection.current
    var asked by remember { mutableStateOf<AskedMenu?>(null) }
    var picking by remember { mutableStateOf<AskedMenu?>(null) }
    val pickPlaylist =
        rememberRecapPlaylistPicker(koinInject()) {
            picking?.closed?.invoke(true)
            picking = null
        }

    // The menu's own rows close it a second time after what they do; only the first time counts.
    fun close(goOn: Boolean) {
        val menu = asked ?: return
        asked = null
        menu.closed(goOn)
    }

    fun open(screen: Screen) {
        close(goOn = false)
        navigator.navigate(screen)
    }
    PopupContent(asked) { menu ->
        val song = menu.song
        SongMenu(
            song = song,
            isLiked = SongLikeState.isLikedAsState(song.id),
            onDismiss = { close(goOn = true) },
            onPlay = {
                player?.playSong(song, "")
                close(goOn = false)
                leaveStory()
            },
            onStartRadio = {
                player?.startRadio(song)
                close(goOn = false)
                leaveStory()
            },
            onPlayNext = { player?.addToQueue(song, playNext = true) },
            onAddToQueue = { player?.addToQueue(song) },
            onAddToPlaylist = {
                picking = asked
                asked = null
                pickPlaylist(song)
            },
            onLike = { SongLikeState.toggleLike(song) },
            onGoToArtist = { open(Screen.Artist(it)) },
            onGoToAlbum = song.album?.id?.let { id -> { open(Screen.Album(id)) } },
        )
    }
    return { song, closed -> asked = AskedMenu(song, closed) }
}
