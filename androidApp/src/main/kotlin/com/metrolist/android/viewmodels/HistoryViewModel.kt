package com.metrolist.android.viewmodels

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.metrolist.android.data.HistoryEntry
import com.metrolist.android.data.PlayHistoryRepository
import com.metrolist.shared.model.HistoryEntryUi
import com.metrolist.shared.model.HistorySortMode
import com.metrolist.shared.model.SortDirection
import com.metrolist.shared.model.defaultDirection
import com.metrolist.shared.state.GlobalYouTubeRepository
import com.metrolist.shared.ui.metroloop.page.HistoryDay
import com.metrolist.shared.ui.metroloop.page.HistoryMark
import com.metrolist.shared.ui.metroloop.page.historyDays
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZoneContext
import kotlinx.datetime.toLocalDateTime
import kotlin.time.Instant

data class HistoryUiState(
    val entries: List<HistoryEntry> = emptyList(),
    val displayedEntries: List<HistoryEntry> = emptyList(),
    val uiEntries: List<HistoryEntryUi> = emptyList(),
    val uiDisplayedEntries: List<HistoryEntryUi> = emptyList(),
    val query: String = "",
    val sortMode: HistorySortMode = HistorySortMode.DATE_LISTENED,
    val sortDirection: SortDirection = SortDirection.DESCENDING,
    val selectedIds: Set<Long> = emptySet(),
    val isLoading: Boolean = true,
    val hasMore: Boolean = false,
    val isDeleting: Boolean = false,
    val canDeleteRemote: Boolean = false,
    val error: HistoryError? = null,
    // MetroLoop: T155 Mural and Slate: the days, and the songs read so far of each; null while they do not apply
    val days: List<HistoryDay>? = null,
    val daySongs: Map<String, List<HistoryEntryUi>> = emptyMap(),
)

enum class HistoryError { LOAD, DELETE }

class HistoryViewModel internal constructor(
    private val readPage: suspend (Int, Int, String, HistorySortMode, SortDirection) -> List<HistoryEntry>,
    private val readIds: suspend (String) -> Set<Long>,
    private val delete: suspend (Set<Long>, Boolean) -> Unit,
    private val update: suspend (Long, String, String, String?) -> Unit,
    private val sync: suspend () -> Boolean,
    private val canDeleteRemote: () -> Boolean,
    private val applicationScope: CoroutineScope,
    private val readOutline: suspend (Int?) -> List<HistoryMark> = { emptyList() }, // MetroLoop: T155
    private val now: () -> Long = System::currentTimeMillis, // MetroLoop: T155
) : ViewModel() {
    constructor(repository: PlayHistoryRepository, applicationScope: CoroutineScope) : this(
        repository::getHistoryPage,
        repository::getHistoryIds,
        repository::deleteHistoryEntries,
        repository::updateHistoryEntry,
        repository::syncFromYouTubeHistory,
        { GlobalYouTubeRepository.instance.isHistorySyncEnabled() },
        applicationScope,
        { limit -> repository.getHistoryOutline(limit).map { HistoryMark(it.artists, it.playedAt, it.thumbnailUrl) } }, // MetroLoop: T155
    )

    private val _uiState = MutableStateFlow(HistoryUiState())
    val uiState: StateFlow<HistoryUiState> = _uiState.asStateFlow()
    private var loadJob: Job? = null
    private var pageJob: Job? = null
    private var selectionJob: Job? = null
    private val pageSize = 100
    private var failedDeletion: Pair<Set<Long>, Boolean>? = null

    // MetroLoop: T155 how many songs of each day the page shows; only read while the page is drawn in Mural or Slate
    private var showsDays = false
    private val dayLimits = mutableMapOf<String, Int>()
    private var dayLimitsDate: LocalDate? = null
    private var dayJob: Job? = null

    // MetroLoop: T160 the screen asks for the first load. One started here as well was thrown away, and the real one waited for it.

    fun loadHistory() = reload(syncRemote = true)

    private suspend fun page(
        state: HistoryUiState,
        offset: Int = 0,
    ) = readPage(pageSize, offset, state.query, state.sortMode, state.sortDirection)

    private suspend fun publish(
        entries: List<HistoryEntry>,
        hasMore: Boolean,
        early: DaysRead? = null, // MetroLoop: T160 the days already on the page
    ) {
        // Offset pages can overlap when playback inserts a newer history row.
        val uniqueEntries = entries.distinctBy(HistoryEntry::id)
        val rows = withContext(Dispatchers.Default) { uniqueEntries.map { it.toUi() } }

        fun show(
            days: List<HistoryDay>?,
            songs: Map<String, List<HistoryEntryUi>>,
        ) {
            _uiState.value =
                _uiState.value.copy(
                    days = days,
                    daySongs = songs,
                    entries = uniqueEntries,
                    displayedEntries = uniqueEntries,
                    uiEntries = rows,
                    uiDisplayedEntries = rows,
                    hasMore = hasMore,
                    isLoading = false,
                )
        }
        // MetroLoop: T160 a day opened since then keeps its songs, and a short history is not read a second time
        if (early != null) show(_uiState.value.days, _uiState.value.daySongs)
        if (early?.whole != true) readDays().let { show(it?.days, it?.songs.orEmpty()) }
    }

    private fun HistoryEntry.toUi() =
        HistoryEntryUi(
            id.toString(),
            songId,
            title,
            artists,
            album,
            thumbnailUrl,
            playedAt,
            remoteFeedbackToken,
            playTimeMs,
            remoteDateLabel,
            remoteOrder,
            hasEstimatedDate = source == "YOUTUBE" && playTimeMs == null,
        )

    // MetroLoop: T155 the days with the songs shown of each, only for the whole history, newest first; with [limit], the days
    // that are complete within that many songs, or null where that leaves none
    private suspend fun readDays(limit: Int? = null): DaysRead? {
        val state = _uiState.value
        if (!showsDays || !state.showsWholeHistory) return null
        val marks = readOutline(limit)
        val whole = limit == null || marks.size < limit
        val nowMs = now()
        val zone = TimeZoneContext.System.currentTimeZone()
        val found = withContext(Dispatchers.Default) { historyDays(marks, nowMs, zone) }
        val days = if (whole) found else found.dropLast(1)
        if (!whole && days.isEmpty()) return null
        // "Today" is another day after midnight. A day that is open keeps its first songs, so it is never left empty.
        val today = Instant.fromEpochMilliseconds(nowMs).toLocalDateTime(zone).date
        if (today != dayLimitsDate) {
            dayLimits.keys.toList().forEach { dayLimits[it] = HISTORY_DAY_FIRST }
            dayLimitsDate = today
        }
        days.firstOrNull()?.let { newest -> dayLimits.getOrPut(newest.key) { HISTORY_DAY_FIRST } }
        return DaysRead(days, days.mapNotNull { day -> dayLimits[day.key]?.let { day.key to readDay(day, it) } }.toMap(), whole)
    }

    private class DaysRead(
        val days: List<HistoryDay>,
        val songs: Map<String, List<HistoryEntryUi>>,
        /** Every day is in it. */
        val whole: Boolean,
    )

    private suspend fun readDay(
        day: HistoryDay,
        limit: Int,
    ): List<HistoryEntryUi> =
        readPage(minOf(limit, day.count), day.start, "", HistorySortMode.DATE_LISTENED, SortDirection.DESCENDING).map { it.toUi() }

    /** MetroLoop: T155 the page is drawn with days ([shown]) or as Metrolist's one list. */
    fun setShowsDays(shown: Boolean) {
        if (showsDays == shown) return
        showsDays = shown
        if (shown && !_uiState.value.isLoading) reload()
    }

    /** MetroLoop: T155 shows up to [limit] songs of [day]. */
    fun showDay(
        day: HistoryDay,
        limit: Int,
    ) {
        dayLimits[day.key] = limit
        val previous = dayJob
        dayJob =
            viewModelScope.launch {
                previous?.join()
                try {
                    val songs = readDay(day, limit)
                    _uiState.value = _uiState.value.copy(daySongs = _uiState.value.daySongs + (day.key to songs))
                } catch (error: CancellationException) {
                    throw error
                } catch (_: Exception) {
                    _uiState.value = _uiState.value.copy(error = HistoryError.LOAD)
                }
            }
    }

    /** MetroLoop: T155 every song of [day], for playing it; [andOn] goes on with the days before it, as a tap on a song does. */
    suspend fun songsFrom(
        day: HistoryDay,
        andOn: Boolean,
    ): List<HistoryEntryUi> =
        readPage(
            if (andOn) maxOf(pageSize, day.count) else day.count,
            day.start,
            "",
            HistorySortMode.DATE_LISTENED,
            SortDirection.DESCENDING,
        ).map { it.toUi() }

    private fun reload(syncRemote: Boolean = false) {
        loadJob?.cancel()
        pageJob?.cancel()
        selectionJob?.cancel()
        _uiState.value = _uiState.value.copy(isLoading = true, error = null)
        val state = _uiState.value
        loadJob =
            viewModelScope.launch {
                try {
                    // MetroLoop: T160 an empty page starts with its newest days; the rows are only for selecting and the other orders
                    val early = if (state.days == null) readDays(OUTLINE_FIRST) else null
                    if (early != null) _uiState.value = _uiState.value.copy(days = early.days, daySongs = early.songs)
                    val local = page(state)
                    publish(local, local.size == pageSize, early)
                    _uiState.value = _uiState.value.copy(canDeleteRemote = canDeleteRemote())
                    if (syncRemote) {
                        val synced =
                            try {
                                sync()
                            } catch (error: CancellationException) {
                                throw error
                            } catch (_: Exception) {
                                false
                            }
                        if (synced) {
                            pageJob?.cancel()
                            val refreshed = page(state)
                            publish(refreshed, refreshed.size == pageSize)
                        }
                    }
                } catch (error: CancellationException) {
                    throw error
                } catch (_: Exception) {
                    _uiState.value = _uiState.value.copy(isLoading = false, error = HistoryError.LOAD)
                }
            }
    }

    fun retry() {
        val failed = failedDeletion
        if (_uiState.value.error == HistoryError.DELETE && failed != null) {
            deleteEntries(failed.first, failed.second)
        } else {
            loadHistory()
        }
    }

    fun setQuery(query: String) {
        if (_uiState.value.query == query) return
        _uiState.value = _uiState.value.copy(query = query, selectedIds = emptySet())
        reload()
    }

    fun setSortMode(sortMode: HistorySortMode) {
        if (_uiState.value.sortMode == sortMode) return
        _uiState.value = _uiState.value.copy(sortMode = sortMode, sortDirection = sortMode.defaultDirection, selectedIds = emptySet())
        reload()
    }

    fun setSortDirection(direction: SortDirection) {
        if (_uiState.value.sortDirection == direction) return
        _uiState.value = _uiState.value.copy(sortDirection = direction)
        reload()
    }

    fun toggleSelection(id: Long) {
        selectionJob?.cancel()
        val selected = _uiState.value.selectedIds
        _uiState.value = _uiState.value.copy(selectedIds = if (id in selected) selected - id else selected + id)
    }

    fun selectAll(ids: Set<Long>) {
        selectionJob?.cancel()
        if (ids.isEmpty() || !_uiState.value.hasMore) {
            _uiState.value = _uiState.value.copy(selectedIds = ids)
            return
        }
        val query = _uiState.value.query
        selectionJob =
            viewModelScope.launch {
                try {
                    val selected = readIds(query)
                    _uiState.value = _uiState.value.copy(selectedIds = selected)
                } catch (error: CancellationException) {
                    throw error
                } catch (_: Exception) {
                    _uiState.value = _uiState.value.copy(error = HistoryError.LOAD)
                }
            }
    }

    fun loadMore() {
        if (!_uiState.value.hasMore || _uiState.value.isLoading || pageJob?.isActive == true || _uiState.value.isDeleting) return
        val state = _uiState.value
        pageJob =
            viewModelScope.launch {
                try {
                    val next = page(state, state.entries.size)
                    publish(state.entries + next, next.size == pageSize)
                } catch (error: CancellationException) {
                    throw error
                } catch (_: Exception) {
                    _uiState.value = _uiState.value.copy(error = HistoryError.LOAD)
                }
            }
    }

    fun deleteEntry(
        id: Long,
        deleteRemote: Boolean,
    ) = deleteEntries(setOf(id), deleteRemote)

    fun deleteEntries(
        ids: Set<Long>,
        deleteRemote: Boolean,
    ) {
        if (ids.isEmpty() || _uiState.value.isDeleting) return
        pageJob?.cancel()
        selectionJob?.cancel()
        loadJob?.cancel()
        _uiState.value = _uiState.value.copy(isDeleting = true, isLoading = false, error = null)
        val result = applicationScope.async(Dispatchers.Main.immediate) { delete(ids, deleteRemote) }
        viewModelScope.launch {
            try {
                result.await()
                failedDeletion = null
                _uiState.value = _uiState.value.copy(selectedIds = emptySet())
                val state = _uiState.value
                val limit = maxOf(pageSize, state.entries.size)
                try {
                    val refreshed = readPage(limit, 0, state.query, state.sortMode, state.sortDirection)
                    publish(refreshed, refreshed.size == limit)
                } catch (error: CancellationException) {
                    throw error
                } catch (_: Exception) {
                    publish(state.entries.filterNot { it.id in ids }, state.hasMore)
                    _uiState.value = _uiState.value.copy(error = HistoryError.LOAD)
                }
            } catch (error: CancellationException) {
                throw error
            } catch (_: Exception) {
                failedDeletion = ids to deleteRemote
                _uiState.value = _uiState.value.copy(error = HistoryError.DELETE)
            } finally {
                _uiState.value = _uiState.value.copy(isDeleting = false)
            }
        }
    }

    fun updateEntry(
        id: Long,
        title: String,
        artists: String,
        album: String?,
    ) {
        val result = applicationScope.async(Dispatchers.Main.immediate) { update(id, title, artists, album) }
        viewModelScope.launch {
            result.await()
            reload()
        }
    }
}

/** MetroLoop: T155 how many songs of the newest day, or of a day just opened, stand on the page. */
const val HISTORY_DAY_FIRST = 4

/** MetroLoop: T155 how many songs are looked at for the days that show first. */
internal const val OUTLINE_FIRST = 500

private val HistoryUiState.showsWholeHistory: Boolean
    get() = query.isBlank() && sortMode == HistorySortMode.DATE_LISTENED && sortDirection == SortDirection.DESCENDING
