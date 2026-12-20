/*
 * MetroLoop (Metrolist fork), GPL-3.0.
 * T108: the Android parts of the Library in Mural and Slate: the buttons beside the title (downloads while any run, and
 * the plus that makes or imports a playlist) and the podcast side under the same title and filters.
 */

package com.metrolist.android.ui.metroloop

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.DropdownMenuGroup
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MenuDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import com.metrolist.android.playback.SongDownloadManager
import com.metrolist.android.playback.isRunnable
import com.metrolist.android.ui.screens.PodcastLibraryScreen
import com.metrolist.android.ui.screens.PodcastLibraryTab
import com.metrolist.shared.generated.resources.Res
import com.metrolist.shared.generated.resources.create_playlist
import com.metrolist.shared.generated.resources.downloads
import com.metrolist.shared.generated.resources.filter_channels
import com.metrolist.shared.generated.resources.filter_downloaded
import com.metrolist.shared.generated.resources.filter_episodes
import com.metrolist.shared.generated.resources.import_playlist
import com.metrolist.shared.generated.resources.new_playlist
import com.metrolist.shared.ui.components.FabMenuPopup
import com.metrolist.shared.ui.icons.MetrolistIcons
import com.metrolist.shared.ui.menu.groupedMenuItemShapes
import com.metrolist.shared.ui.metroloop.home.HomeLook
import com.metrolist.shared.ui.metroloop.library.LibraryChoice
import com.metrolist.shared.ui.metroloop.library.LibraryFrame
import com.metrolist.shared.ui.metroloop.library.LibraryIconButton
import com.metrolist.shared.ui.metroloop.library.LibraryTop
import com.metrolist.shared.ui.navigation.LocalNavigator
import com.metrolist.shared.ui.navigation.Screen
import com.metrolist.shared.ui.screens.LibraryFilter
import com.metrolist.shared.ui.screens.libraryContentText
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.koinInject

/** Downloads, only while one runs, and the plus. */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun LibraryTopActions(
    ink: Color,
    active: Boolean,
    onCreate: () -> Unit,
    onImport: () -> Unit,
) {
    val navigator = LocalNavigator.current
    val downloads by koinInject<SongDownloadManager>().requests.collectAsState()
    var menuOpen by remember { mutableStateOf(false) }
    if (downloads.any { it.state.isRunnable }) {
        LibraryIconButton(
            icon = MetrolistIcons.Outlined.Download,
            label = stringResource(Res.string.downloads),
            tint = ink,
            onClick = { navigator.navigate(Screen.Downloads) },
        )
    }
    Box {
        LibraryIconButton(
            icon = MetrolistIcons.Default.Add,
            label = stringResource(Res.string.new_playlist),
            tint = ink,
            onClick = { menuOpen = true },
        )
        FabMenuPopup(expanded = active && menuOpen, onDismissRequest = { menuOpen = false }) {
            DropdownMenuGroup(shapes = MenuDefaults.groupShape(0, 1)) {
                val rows = listOf(Res.string.create_playlist to onCreate, Res.string.import_playlist to onImport)
                rows.forEachIndexed { index, (label, action) ->
                    DropdownMenuItem(
                        text = { Text(stringResource(label)) },
                        shape = groupedMenuItemShapes(index, rows.size).shape,
                        onClick = {
                            menuOpen = false
                            action()
                        },
                    )
                }
            }
        }
    }
}

/** The podcast side: the same title and filters, its own three choices in the second row, then its rows. */
@Composable
internal fun LibraryPodcasts(
    look: HomeLook,
    topPadding: Dp,
    shownList: MutableState<LazyListState?>,
    onFilterChange: (LibraryFilter?) -> Unit,
    actions: @Composable () -> Unit,
    selectedTab: PodcastLibraryTab?,
    onTabChange: (PodcastLibraryTab?) -> Unit,
    onNavigateToPodcast: (String) -> Unit,
    onNavigateToArtist: (String) -> Unit,
    onNavigateToAutoPlaylist: (String) -> Unit,
) {
    val labels =
        mapOf(
            PodcastLibraryTab.EPISODES to stringResource(Res.string.filter_episodes),
            PodcastLibraryTab.CHANNELS to stringResource(Res.string.filter_channels),
            PodcastLibraryTab.DOWNLOADED to stringResource(Res.string.filter_downloaded),
        )
    // Lent to the page while these rows are shown, so a tap on the Library tab takes them back to the title.
    val listState = rememberLazyListState()
    DisposableEffect(listState) {
        shownList.value = listState
        onDispose { if (shownList.value === listState) shownList.value = null }
    }
    LibraryFrame(Modifier.fillMaxSize()) {
        PodcastLibraryScreen(
            selectedTab = selectedTab,
            onNavigateToPodcast = onNavigateToPodcast,
            onNavigateToArtist = onNavigateToArtist,
            onNavigateToAutoPlaylist = onNavigateToAutoPlaylist,
            topPadding = topPadding,
            listState = listState,
            header = {
                LibraryTop(
                    look = look,
                    text = libraryContentText(),
                    selectedFilter = LibraryFilter.PODCASTS,
                    onFilterChange = onFilterChange,
                    second =
                        PodcastLibraryTab.entries.map { tab ->
                            LibraryChoice(
                                label = labels.getValue(tab),
                                selected = tab == selectedTab,
                                onClick = { onTabChange(tab.takeUnless { it == selectedTab }) },
                            )
                        },
                    actions = actions,
                )
            },
        )
    }
}
