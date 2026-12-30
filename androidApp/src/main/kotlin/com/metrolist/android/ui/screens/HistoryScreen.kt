package com.metrolist.android.ui.screens

import android.widget.Toast
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import com.metrolist.android.LocalMiniPlayerBottomInset
import com.metrolist.android.deviceconnect.AndroidDeviceConnect
import com.metrolist.android.playback.LocalPlayerConnection
import com.metrolist.android.ui.menu.SongMenu
import com.metrolist.android.ui.metroloop.OpenedPageSearch
import com.metrolist.android.ui.metroloop.openedPageBottom
import com.metrolist.android.viewmodels.HISTORY_DAY_FIRST
import com.metrolist.android.viewmodels.HistoryError
import com.metrolist.android.viewmodels.HistoryViewModel
import com.metrolist.shared.db.MusicDatabase
import com.metrolist.shared.generated.resources.Res
import com.metrolist.shared.generated.resources.delete_failed
import com.metrolist.shared.generated.resources.device_connect_unshareable_queue
import com.metrolist.shared.generated.resources.edit_history_entry
import com.metrolist.shared.generated.resources.error_unknown
import com.metrolist.shared.generated.resources.history
import com.metrolist.shared.generated.resources.remove_from_history
import com.metrolist.shared.generated.resources.search_history
import com.metrolist.shared.model.BuiltinPlaylist
import com.metrolist.shared.model.HistoryEntryUi
import com.metrolist.shared.model.toSongItem
import com.metrolist.shared.settings.Settings
import com.metrolist.shared.state.SongLikeState
import com.metrolist.shared.ui.components.PlayerMenuAction
import com.metrolist.shared.ui.components.PopupContent
import com.metrolist.shared.ui.components.isLikedAsState
import com.metrolist.shared.ui.icons.MetrolistIcons
import com.metrolist.shared.ui.menu.BuiltinPlaylistMenuButton
import com.metrolist.shared.ui.metroloop.PressWaits
import com.metrolist.shared.ui.metroloop.page.HistoryDay
import com.metrolist.shared.ui.metroloop.page.HistoryPage
import com.metrolist.shared.ui.metroloop.page.HistoryPageActions
import com.metrolist.shared.ui.metroloop.page.HistoryPageState
import com.metrolist.shared.ui.metroloop.page.PageBackground
import com.metrolist.shared.ui.metroloop.page.openedPageLook
import com.metrolist.shared.ui.metroloop.page.playDayKey
import com.metrolist.shared.ui.metroloop.page.rememberPageKit
import com.metrolist.shared.ui.navigation.Screen
import com.metrolist.shared.ui.screens.DeleteHistoryDialog
import com.metrolist.shared.ui.screens.EditHistoryDialog
import com.metrolist.shared.ui.screens.HistoryContent
import com.metrolist.shared.utils.formatHistoryMonth
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.stringResource
import org.koin.androidx.compose.koinViewModel
import org.koin.compose.koinInject

@Composable
fun HistoryScreen(
    onNavigateBack: () -> Unit,
    route: Any = Screen.History, // MetroLoop: T155 how the bottom bar finds this page's search
    viewModel: HistoryViewModel = koinViewModel(),
) {
    // MetroLoop: T155 Mural's and Slate's own page, in place of the bar and the list. Known before the load starts, which it steers.
    val pageLook = openedPageLook()
    LaunchedEffect(pageLook != null) { viewModel.setShowsDays(pageLook != null) }
    LaunchedEffect(
        Settings.shared.innerTubeCookie,
        Settings.shared.dataSyncId,
        Settings.shared.innerTubeAuthUser,
        Settings.shared.ytmSync,
        Settings.shared.pauseListenHistory,
    ) { viewModel.loadHistory() }
    val uiState by viewModel.uiState.collectAsState()
    val playerConnection = LocalPlayerConnection.current ?: return
    var menuEntry by remember { mutableStateOf<HistoryEntryUi?>(null) }
    var editEntry by remember { mutableStateOf<HistoryEntryUi?>(null) }
    var deleteEntry by remember { mutableStateOf<HistoryEntryUi?>(null) }
    val entries = uiState.uiEntries
    val displayedEntries = uiState.uiDisplayedEntries
    val historyTitle = stringResource(Res.string.history)
    val error =
        when (uiState.error) {
            HistoryError.DELETE -> stringResource(Res.string.delete_failed)
            HistoryError.LOAD -> stringResource(Res.string.error_unknown)
            null -> null
        }
    val context = LocalContext.current
    val unshareableQueue = stringResource(Res.string.device_connect_unshareable_queue)

    val scope = rememberCoroutineScope()
    val playDay = { day: HistoryDay, from: HistoryEntryUi? ->
        scope.launch {
            PressWaits.hold(playDayKey(day)) {
                val remote = AndroidDeviceConnect.manager.remote
                if (from != null && from.songId.startsWith("local_") && remote.isActive) {
                    Toast.makeText(context, unshareableQueue, Toast.LENGTH_SHORT).show()
                    return@hold
                }
                val songs =
                    viewModel
                        .songsFrom(day, andOn = from != null)
                        .filterNot { it.songId.startsWith("local_") && remote.willStartRemotePlayback && it.id != from?.id }
                val index = if (from == null) 0 else songs.indexOfFirst { it.id == from.id }
                if (index in songs.indices) {
                    playerConnection.playQueue(
                        songs = songs.map(HistoryEntryUi::toSongItem),
                        startIndex = index,
                        queueTitle = historyTitle,
                        finite = true,
                        shuffleModeEnabled = false,
                    )
                }
            }
        }
        Unit
    }
    val playEntry = { entry: HistoryEntryUi ->
        val remote = AndroidDeviceConnect.manager.remote
        val isLocal = entry.songId.startsWith("local_")
        if (isLocal && remote.isActive) {
            Toast.makeText(context, unshareableQueue, Toast.LENGTH_SHORT).show()
        } else {
            val queueEntries =
                if (!isLocal && remote.willStartRemotePlayback) {
                    displayedEntries.filterNot { it.songId.startsWith("local_") }
                } else {
                    displayedEntries
                }
            val index = queueEntries.indexOfFirst { it.id == entry.id }
            if (index >= 0) {
                playerConnection.playQueue(
                    songs = queueEntries.map(HistoryEntryUi::toSongItem),
                    startIndex = index,
                    queueTitle = historyTitle,
                    finite = true,
                    shuffleModeEnabled = false,
                )
            }
        }
    }

    HistoryContent(
        page =
            pageLook?.let { look ->
                { pageScope ->
                    val kit = rememberPageKit(look, uiState.days?.firstOrNull()?.cover)
                    PageBackground(kit) {
                        HistoryPage(
                            kit = kit,
                            state =
                                HistoryPageState(
                                    days = uiState.days,
                                    daySongs = uiState.daySongs,
                                    sort = uiState.sortMode,
                                    direction = uiState.sortDirection,
                                    selectedIds =
                                        remember(
                                            uiState.selectedIds,
                                        ) { uiState.selectedIds.mapTo(mutableSetOf(), Long::toString) },
                                    loading = uiState.isLoading,
                                    error = error,
                                    bottom = openedPageBottom(searches = true),
                                    firstSongs = HISTORY_DAY_FIRST,
                                    query = uiState.query,
                                ),
                            scope = pageScope,
                            actions =
                                HistoryPageActions(
                                    back = onNavigateBack,
                                    retry = viewModel::retry,
                                    sort = viewModel::setSortMode,
                                    direction = viewModel::setSortDirection,
                                    showDay = viewModel::showDay,
                                    playDay = { playDay(it, null) },
                                    play = { day, entry -> if (day != null) playDay(day, entry) else playEntry(entry) },
                                    menu = { menuEntry = it },
                                    toggle = { viewModel.toggleSelection(it.toLong()) },
                                    loadMore = if (uiState.hasMore) viewModel::loadMore else null,
                                ),
                            formatMonth = { formatHistoryMonth(it) },
                            topActions = { BuiltinPlaylistMenuButton(BuiltinPlaylist.HISTORY, koinInject<MusicDatabase>()) },
                        )
                        OpenedPageSearch(
                            look = look,
                            place = route,
                            hint = stringResource(Res.string.search_history),
                            query = uiState.query,
                            onQueryChange = viewModel::setQuery,
                            shown =
                                !pageScope.isSelecting &&
                                    (!uiState.days.isNullOrEmpty() || uiState.entries.isNotEmpty() || uiState.query.isNotEmpty()),
                        )
                    }
                }
            },
        headerActions = { BuiltinPlaylistMenuButton(BuiltinPlaylist.HISTORY, koinInject<MusicDatabase>()) },
        entries = entries,
        onLoadMore = if (uiState.hasMore) viewModel::loadMore else null,
        displayedEntries = displayedEntries,
        query = uiState.query,
        sortMode = uiState.sortMode,
        sortDirection = uiState.sortDirection,
        onSortDirectionChange = viewModel::setSortDirection,
        selectedIds = uiState.selectedIds.mapTo(mutableSetOf(), Long::toString),
        isLoading = uiState.isLoading,
        isDeleting = uiState.isDeleting,
        error = error,
        canDeleteRemote = uiState.canDeleteRemote,
        onQueryChange = viewModel::setQuery,
        onSortChange = viewModel::setSortMode,
        onRefresh = viewModel::retry,
        onPlay = playEntry,
        onSongMenu = { menuEntry = it },
        onToggleSelection = { viewModel.toggleSelection(it.toLong()) },
        onSelectAll = { viewModel.selectAll(it.mapTo(mutableSetOf(), String::toLong)) },
        onUpdate = { entry, title, artists, album ->
            viewModel.updateEntry(entry.id.toLong(), title, artists, album)
        },
        onDelete = { entry, alsoRemote ->
            viewModel.deleteEntry(entry.id.toLong(), deleteRemote = alsoRemote)
        },
        onDeleteSelected = { ids, alsoRemote ->
            viewModel.deleteEntries(ids.mapTo(mutableSetOf(), String::toLong), deleteRemote = alsoRemote)
        },
        formatMonth = { formatHistoryMonth(it) },
        onNavigateBack = onNavigateBack,
        showInlineEntryMenu = false,
        contentPadding = PaddingValues(bottom = LocalMiniPlayerBottomInset.current),
    )
    menuEntry?.let { entry ->
        val song = entry.toSongItem()
        SongMenu(
            song = song,
            isLiked = SongLikeState.isLikedAsState(song.id),
            onDismiss = { menuEntry = null },
            onStartRadio = { playerConnection.startRadio(song) },
            onPlayNext = { playerConnection.addToQueue(song, playNext = true) },
            onAddToQueue = { playerConnection.addToQueue(song) },
            onLike = { SongLikeState.toggleLike(song) },
            showEditAction = false,
            entryActions =
                listOf(
                    PlayerMenuAction(MetrolistIcons.Outlined.Edit, stringResource(Res.string.edit_history_entry)) {
                        menuEntry = null
                        editEntry = entry
                    },
                    PlayerMenuAction(MetrolistIcons.Outlined.Delete, stringResource(Res.string.remove_from_history)) {
                        menuEntry = null
                        deleteEntry = entry
                    },
                ),
        )
    }
    PopupContent(editEntry) { entry ->
        EditHistoryDialog(
            entry = entry,
            onDismiss = { editEntry = null },
            onSave = { title, artists, album ->
                viewModel.updateEntry(entry.id.toLong(), title, artists, album)
                editEntry = null
            },
        )
    }
    PopupContent(deleteEntry) { entry ->
        DeleteHistoryDialog(
            entry = entry,
            canDeleteRemote = uiState.canDeleteRemote && !entry.remoteFeedbackToken.isNullOrBlank(),
            onDismiss = { deleteEntry = null },
            onDelete = { alsoRemote ->
                viewModel.deleteEntry(entry.id.toLong(), deleteRemote = alsoRemote)
                deleteEntry = null
            },
        )
    }
}
