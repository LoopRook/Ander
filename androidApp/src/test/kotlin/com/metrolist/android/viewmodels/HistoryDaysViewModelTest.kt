// MetroLoop (Metrolist fork), GPL-3.0.
package com.metrolist.android.viewmodels

import com.metrolist.android.data.HistoryEntry
import com.metrolist.shared.ui.metroloop.page.HistoryMark
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import kotlinx.coroutines.withTimeout
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import java.time.LocalDateTime
import java.time.ZoneId
import java.util.concurrent.CopyOnWriteArrayList

/** T155: the days of the History page in Mural and Slate, as the view model reads them. */
@OptIn(ExperimentalCoroutinesApi::class)
class HistoryDaysViewModelTest {
    private var now = at(day = 16, hour = 20)

    /** Newest first. */
    private var plays = List(150) { now - it * 60_000L }

    /** Reading everything waits for this. */
    private var wholeHistory = CompletableDeferred(Unit)

    /** Reading the hundred rows of the list waits for this. */
    private var rows = CompletableDeferred(Unit)

    /** What was asked of the history, in order. */
    private val outlines = CopyOnWriteArrayList<Int?>()
    private val pages = CopyOnWriteArrayList<Int>()

    @Before
    fun useTestMain() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @After
    fun restoreMain() = Dispatchers.resetMain()

    private fun at(
        day: Int,
        hour: Int,
    ) = LocalDateTime
        .of(2026, 12, day, hour, 0)
        .atZone(ZoneId.systemDefault())
        .toInstant()
        .toEpochMilli()

    private fun entry(playedAt: Long) = HistoryEntry(playedAt, "s$playedAt", "Song", "Ada", null, null, null, null, playedAt, "LOCAL", null)

    private fun viewModel(scope: CoroutineScope) =
        HistoryViewModel(
            readPage = { limit, offset, _, _, _ ->
                pages += limit
                if (limit == 100) rows.await()
                plays.drop(offset).take(limit).map(::entry)
            },
            readIds = { emptySet() },
            delete = { _, _ -> },
            update = { _, _, _, _ -> },
            sync = { false },
            canDeleteRemote = { false },
            applicationScope = scope,
            readOutline = { limit ->
                outlines += limit
                if (limit == null) wholeHistory.await()
                plays.take(limit ?: plays.size).map { HistoryMark("Ada", it) }
            },
            now = { now },
        )

    private suspend fun HistoryViewModel.settled(newest: Long) =
        withTimeout(10_000) { uiState.first { !it.isLoading && it.days?.firstOrNull()?.newestAt == newest } }

    @Test
    fun aNewDayStartsShortThoughTodayWasOpenedUpYesterday() =
        runBlocking<Unit> {
            val model = viewModel(this)
            model.setShowsDays(true)
            model.loadHistory()
            val today = model.settled(plays.first())
            assertEquals(HISTORY_DAY_FIRST, today.daySongs["TODAY"]?.size)
            model.showDay(today.days!!.first(), 104)
            withTimeout(10_000) { model.uiState.first { it.daySongs["TODAY"]?.size == 104 } }

            now = at(day = 17, hour = 20)
            plays = List(120) { now - it * 60_000L } + plays
            model.loadHistory()
            val next = model.settled(now)
            assertEquals(HISTORY_DAY_FIRST, next.daySongs["TODAY"]?.size)
        }

    @Test
    fun aDayThatStaysOpenOverMidnightKeepsItsSongs() =
        runBlocking<Unit> {
            plays = List(20) { now - it * 60_000L } + List(20) { at(day = 15, hour = 20) - it * 60_000L }
            val model = viewModel(this)
            model.setShowsDays(true)
            model.loadHistory()
            val before = model.settled(plays.first())
            model.showDay(before.days!![1], 20)
            withTimeout(10_000) { model.uiState.first { it.daySongs["YESTERDAY"]?.size == 20 } }

            now = at(day = 17, hour = 20)
            plays = listOf(now) + plays
            model.loadHistory()
            assertEquals(HISTORY_DAY_FIRST, model.settled(now).daySongs["YESTERDAY"]?.size)
        }

    @Test
    fun aLongHistoryShowsItsNewestDaysBeforeAllOfItIsRead() =
        runBlocking<Unit> {
            wholeHistory = CompletableDeferred()
            plays = List(30) { now - it * 60_000L } + List(900) { at(day = 15, hour = 20) - it * 60_000L }
            val model = viewModel(this)
            model.setShowsDays(true)
            model.loadHistory()
            val early = model.settled(plays.first())
            assertEquals(listOf("TODAY" to 30), early.days!!.map { it.key to it.count })
            assertEquals(HISTORY_DAY_FIRST, early.daySongs["TODAY"]?.size)

            wholeHistory.complete(Unit)
            val all = withTimeout(10_000) { model.uiState.first { it.days?.size == 2 } }
            assertEquals(listOf("TODAY" to 30, "YESTERDAY" to 900), all.days!!.map { it.key to it.count })
        }

    /** T160 */
    @Test
    fun theNewestDayDoesNotWaitForTheListsRows() =
        runBlocking<Unit> {
            rows = CompletableDeferred()
            val model = viewModel(this)
            model.setShowsDays(true)
            model.loadHistory()
            val first = withTimeout(10_000) { model.uiState.first { it.days != null } }
            assertEquals(HISTORY_DAY_FIRST, first.daySongs["TODAY"]?.size)
            assertEquals(emptyList<Any>(), first.entries)
            rows.complete(Unit)
            assertEquals(100, model.settled(plays.first()).entries.size)
        }

    /** T160 */
    @Test
    fun openingAShortHistoryReadsItOnce() =
        runBlocking<Unit> {
            val model = viewModel(this)
            model.setShowsDays(true)
            model.loadHistory()
            model.settled(plays.first())
            delay(300)
            assertEquals(listOf<Int?>(OUTLINE_FIRST), outlines.toList())
            assertEquals(listOf(HISTORY_DAY_FIRST, 100), pages.toList())
        }

    /** T160 */
    @Test
    fun aDayOpenedBeforeTheRowsAreReadKeepsItsSongs() =
        runBlocking<Unit> {
            rows = CompletableDeferred()
            plays = List(20) { now - it * 60_000L } + List(20) { at(day = 15, hour = 20) - it * 60_000L }
            val model = viewModel(this)
            model.setShowsDays(true)
            model.loadHistory()
            val first = withTimeout(10_000) { model.uiState.first { it.days?.size == 2 } }
            model.showDay(first.days!![1], 20)
            withTimeout(10_000) { model.uiState.first { it.daySongs["YESTERDAY"]?.size == 20 } }
            rows.complete(Unit)
            assertEquals(20, model.settled(plays.first()).daySongs["YESTERDAY"]?.size)
        }

    @Test
    fun reloadingNeverTakesOlderDaysOffThePage() =
        runBlocking<Unit> {
            plays = List(30) { now - it * 60_000L } + List(900) { at(day = 15, hour = 20) - it * 60_000L }
            val model = viewModel(this)
            model.setShowsDays(true)
            model.loadHistory()
            withTimeout(10_000) { model.uiState.first { it.days?.size == 2 } }
            wholeHistory = CompletableDeferred()
            model.loadHistory()
            delay(300)
            val shown = model.uiState.value
            assertEquals(2, shown.days?.size)
            wholeHistory.complete(Unit)
        }
}
