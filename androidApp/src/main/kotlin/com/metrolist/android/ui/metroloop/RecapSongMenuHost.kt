/*
 * MetroLoop (Metrolist fork), GPL-3.0.
 * T143: the app's song menu for the song the recap's story plays.
 */

package com.metrolist.android.ui.metroloop

import android.content.Intent
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import com.metrolist.android.playback.LocalPlayerConnection
import com.metrolist.android.ui.menu.SongMenu
import com.metrolist.android.utils.startActivitySafely
import com.metrolist.shared.generated.resources.Res
import com.metrolist.shared.generated.resources.share_song
import com.metrolist.shared.model.SongItem
import com.metrolist.shared.state.SongLikeState
import com.metrolist.shared.ui.components.PopupContent
import com.metrolist.shared.ui.components.isLikedAsState
import com.metrolist.shared.ui.metroloop.recap.RecapMenuStory
import com.metrolist.shared.ui.metroloop.recap.RecapSongMenu
import com.metrolist.shared.ui.metroloop.recap.rememberRecapPlaylistPicker
import com.metrolist.shared.ui.navigation.LocalNavigator
import com.metrolist.shared.ui.navigation.Screen
import com.metrolist.shared.utils.ShareUrls
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.koinInject

private class AskedMenu(
    val song: SongItem,
    val story: RecapMenuStory,
)

/**
 * The story goes on when the menu closes. Playing something from it leaves the story ([leaveStory]), so the player's own bar is
 * there again; an artist or album opens over it.
 */
@Composable
internal fun rememberRecapSongMenu(leaveStory: () -> Unit): RecapSongMenu {
    val context = LocalContext.current
    val shareText = stringResource(Res.string.share_song)
    val navigator = LocalNavigator.current
    val player = LocalPlayerConnection.current
    var asked by remember { mutableStateOf<AskedMenu?>(null) }
    var picking by remember { mutableStateOf<AskedMenu?>(null) }
    val pickPlaylist =
        rememberRecapPlaylistPicker(koinInject()) {
            picking?.story?.menuClosed(goOn = true)
            picking = null
        }

    // The menu's own rows close it a second time after what they do; only the first time counts.
    fun close(goOn: Boolean) {
        val menu = asked ?: return
        asked = null
        menu.story.menuClosed(goOn)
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
            onPlayNext = { menu.story.addToQueue { player?.addToQueue(song, playNext = true) } },
            onAddToQueue = { menu.story.addToQueue { player?.addToQueue(song) } },
            onAddToPlaylist = {
                picking = asked
                asked = null
                pickPlaylist(song)
            },
            onShare = {
                val link =
                    Intent(Intent.ACTION_SEND).apply {
                        type = "text/plain"
                        putExtra(Intent.EXTRA_TEXT, ShareUrls.song(song.id))
                    }
                val sheet = Intent.createChooser(link, shareText).apply { addFlags(Intent.FLAG_ACTIVITY_NEW_TASK) }
                if (context.startActivitySafely(sheet)) menu.story.shareSheetOpened()
            },
            onLike = { SongLikeState.toggleLike(song) },
            onGoToArtist = { open(Screen.Artist(it)) },
            onGoToAlbum = song.album?.id?.let { id -> { open(Screen.Album(id)) } },
        )
    }
    return { song, story -> asked = AskedMenu(song, story) }
}
