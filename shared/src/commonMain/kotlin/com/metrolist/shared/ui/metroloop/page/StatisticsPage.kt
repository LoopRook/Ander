/*
 * MetroLoop (Metrolist fork), GPL-3.0.
 * T155: Statistics in Mural and Slate (owner, option A). How long you listened leads, then the artist you played most,
 * your top songs in order, albums, artists, the days and the hours. The full lists behind it are here too.
 */

package com.metrolist.shared.ui.metroloop.page

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.pullToRefresh
import androidx.compose.material3.pulltorefresh.rememberPullToRefreshState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import com.metrolist.shared.generated.resources.Res
import com.metrolist.shared.generated.resources.metroloop_page_most_on
import com.metrolist.shared.generated.resources.metroloop_page_mostly_around
import com.metrolist.shared.generated.resources.metroloop_recap_title_short
import com.metrolist.shared.generated.resources.metroloop_stats_all
import com.metrolist.shared.generated.resources.metroloop_stats_day
import com.metrolist.shared.generated.resources.metroloop_stats_day_year
import com.metrolist.shared.generated.resources.metroloop_stats_empty_line
import com.metrolist.shared.generated.resources.metroloop_stats_first
import com.metrolist.shared.generated.resources.metroloop_stats_most_played
import com.metrolist.shared.generated.resources.metroloop_stats_of_listening
import com.metrolist.shared.generated.resources.metroloop_stats_plays_of
import com.metrolist.shared.generated.resources.metroloop_stats_range
import com.metrolist.shared.generated.resources.metroloop_stats_top_songs
import com.metrolist.shared.generated.resources.metroloop_stats_your_most_played
import com.metrolist.shared.generated.resources.more_options_for
import com.metrolist.shared.generated.resources.n_album
import com.metrolist.shared.generated.resources.n_artist
import com.metrolist.shared.generated.resources.n_song
import com.metrolist.shared.generated.resources.no_playable_items
import com.metrolist.shared.generated.resources.retry
import com.metrolist.shared.generated.resources.share
import com.metrolist.shared.generated.resources.shuffle
import com.metrolist.shared.generated.resources.statistics
import com.metrolist.shared.generated.resources.statistics_activity
import com.metrolist.shared.generated.resources.statistics_calendar_mode
import com.metrolist.shared.generated.resources.statistics_choose_dates
import com.metrolist.shared.generated.resources.statistics_continuous_mode
import com.metrolist.shared.generated.resources.statistics_listening_habits
import com.metrolist.shared.generated.resources.statistics_no_data
import com.metrolist.shared.generated.resources.statistics_plays
import com.metrolist.shared.generated.resources.statistics_top_albums
import com.metrolist.shared.generated.resources.statistics_top_artists
import com.metrolist.shared.state.AlbumLikeState
import com.metrolist.shared.ui.components.RefreshIndicator
import com.metrolist.shared.ui.components.images.AsyncImage
import com.metrolist.shared.ui.components.isAiLabeled
import com.metrolist.shared.ui.components.isLikedAsState
import com.metrolist.shared.ui.components.menuAnchorSemantics
import com.metrolist.shared.ui.icons.MetrolistIcons
import com.metrolist.shared.ui.metroloop.LocalPressMotion
import com.metrolist.shared.ui.metroloop.PressWaits
import com.metrolist.shared.ui.metroloop.home.HomeEmptyNotice
import com.metrolist.shared.ui.metroloop.home.HomeEmptyNoticeView
import com.metrolist.shared.ui.metroloop.home.HomeLoadingSign
import com.metrolist.shared.ui.metroloop.home.HomeLook
import com.metrolist.shared.ui.metroloop.home.a.MixCoverShape
import com.metrolist.shared.ui.metroloop.home.a.MixShapeKind
import com.metrolist.shared.ui.metroloop.home.b.homeBPanel
import com.metrolist.shared.ui.metroloop.library.ChoiceRow
import com.metrolist.shared.ui.metroloop.library.LibraryChoice
import com.metrolist.shared.ui.screens.StatisticsDetail
import com.metrolist.shared.ui.screens.StatisticsItem
import com.metrolist.shared.ui.screens.StatisticsPeriod
import com.metrolist.shared.ui.screens.StatisticsUiState
import com.metrolist.shared.ui.screens.hasMeasuredPlayTime
import com.metrolist.shared.ui.screens.periodLabel
import com.metrolist.shared.ui.screens.statisticsDuration
import com.metrolist.shared.ui.statistics.ActivityHeatmap
import com.metrolist.shared.ui.statistics.StatisticsDateRange
import com.metrolist.shared.ui.statistics.StatisticsDateRangePicker
import com.metrolist.shared.ui.statistics.StatisticsPeriodMode
import com.metrolist.shared.ui.statistics.calendarRange
import com.metrolist.shared.ui.statistics.canExportStatistics
import com.metrolist.shared.ui.statistics.epochRange
import com.metrolist.shared.ui.statistics.rememberStatisticsFormatter
import com.metrolist.shared.utils.isPullToRefreshSupported
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZoneContext
import kotlinx.datetime.daysUntil
import kotlinx.datetime.plus
import kotlinx.datetime.toLocalDateTime
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource
import kotlin.math.roundToInt
import kotlin.time.Clock
import kotlin.time.Instant

/** Songs shown before the link to all of them. */
private const val TOP_SONGS = 5

/** A period this short shows a bar for each day; a longer one is the calendar of squares. */
private const val DAY_BARS = 8

private val ArtistShapes: List<Shape> =
    listOf(MixCoverShape(MixShapeKind.FLOWER), MixCoverShape(MixShapeKind.CIRCLE), MixCoverShape(MixShapeKind.COOKIE))

class StatisticsPageActions(
    val back: (() -> Unit)?,
    val period: (StatisticsPeriod) -> Unit,
    val mode: (StatisticsPeriodMode) -> Unit,
    val dates: (StatisticsDateRange) -> Unit,
    val shuffle: () -> Unit,
    val share: () -> Unit,
    val yourYear: (() -> Unit)?,
    val refresh: (() -> Unit)?,
    val open: (StatisticsItem) -> Unit,
    val menu: ((StatisticsItem) -> Unit)?,
    val all: (StatisticsDetail) -> Unit,
)

@Composable
internal fun StatisticsPage(
    look: HomeLook,
    state: StatisticsUiState,
    bottom: Dp,
    actions: StatisticsPageActions,
) {
    val kit = rememberPageKit(look, state.artists.firstOrNull()?.thumbnailUrl)
    val list = rememberLazyListState()
    val dates = statisticsDates(state.period, state.dateRange, state.mode)
    PageBackground(kit) {
        PullToRefresh(state.isLoading, list.canScrollBackward, actions.refresh) {
            PageList(kit, list, bottom, Modifier.alpha(if (state.isLoading && state.hasLoaded) 0.7f else 1f)) {
                item(key = "head", contentType = "head") {
                    Column {
                        PageTopRow(kit, actions.back ?: {}) {
                            if (state.canExportStatistics()) {
                                PageIconButton(kit, MetrolistIcons.Outlined.Share, stringResource(Res.string.share), actions.share)
                            }
                            actions.yourYear?.let { YourYear(kit, it) }
                        }
                        PageTitle(kit, stringResource(Res.string.statistics))
                    }
                }
                item(key = "period", contentType = "period") {
                    Column(Modifier.padding(top = 8.dp)) {
                        ChoiceRow(
                            kit.look,
                            StatisticsPeriod.entries.map { period ->
                                LibraryChoice(
                                    periodLabel(period),
                                    selected = state.dateRange == null && state.period == period,
                                ) { actions.period(period) }
                            },
                        )
                        DatesLine(kit, statisticsPeriodLine(state.period, state.dateRange, state.mode), state, actions)
                    }
                }
                state.errorMessage?.let { message ->
                    item(key = "error", contentType = "error") {
                        val retry = actions.refresh
                        if (!state.hasLoaded && retry != null) {
                            PageFailed(kit, stringResource(Res.string.statistics), onRetry = retry)
                            return@item
                        }
                        Column(Modifier.padding(bottom = 12.dp)) {
                            PageFact(kit, message)
                            actions.refresh?.let {
                                PagePill(
                                    kit,
                                    stringResource(Res.string.retry),
                                    it,
                                    Modifier.padding(start = kit.headSide),
                                    enabled = !state.isLoading,
                                )
                            }
                        }
                    }
                }
                when {
                    !state.hasLoaded && state.errorMessage == null -> {
                        item(key = "loading") { HomeLoadingSign(kit.look, 1f, LocalPressMotion.current, Modifier.padding(top = 12.dp)) }
                    }

                    state.totalPlays == 0 && state.errorMessage == null -> {
                        item(key = "empty") {
                            HomeEmptyNoticeView(
                                HomeEmptyNotice.NOTHING,
                                kit.look,
                                1f,
                                Modifier.padding(top = 20.dp),
                                onRetry = {},
                                title = stringResource(Res.string.statistics_no_data),
                                line = stringResource(Res.string.metroloop_stats_empty_line),
                            )
                        }
                    }

                    state.totalPlays > 0 -> {
                        numbers(kit, state, dates, actions)
                    }
                }
            }
        }
    }
}

private fun LazyListScope.numbers(
    kit: PageKit,
    state: StatisticsUiState,
    dates: StatisticsDateRange?,
    actions: StatisticsPageActions,
) {
    item(key = "lead", contentType = "lead") {
        if (kit.slate) SlateNumbers(kit, state, actions) else MuralNumbers(kit, state, actions)
    }
    if (state.tracks.isNotEmpty()) {
        item(key = "songs", contentType = "heading") { PageHeading(kit, stringResource(Res.string.metroloop_stats_top_songs)) }
        itemsIndexed(state.tracks.take(TOP_SONGS), key = {
            _,
            item,
            ->
            item.id
        }, contentType = { _, _ -> OnSheet("songs", "row") }) { index, item ->
            StatisticsRow(kit, item, index + 1, first = index == 0, statisticsLine(item), actions.open, actions.menu)
        }
        item(key = "all_songs", contentType = OnSheet("songs", "link")) {
            AllLink(
                kit,
                pluralStringResource(Res.plurals.n_song, state.tracks.size, state.tracks.size),
            ) { actions.all(StatisticsDetail.TRACKS) }
        }
    }
    if (state.albums.isNotEmpty()) {
        item(key = "albums", contentType = "heading") { PageHeading(kit, stringResource(Res.string.statistics_top_albums)) }
        item(key = "top_albums", contentType = OnSheet("albums", "three")) { TopThree(kit, state.albums, actions) }
        item(key = "all_albums", contentType = OnSheet("albums", "link")) {
            AllLink(
                kit,
                pluralStringResource(Res.plurals.n_album, state.albumCount, state.albumCount),
            ) { actions.all(StatisticsDetail.ALBUMS) }
        }
    }
    if (state.artists.isNotEmpty()) {
        item(key = "artists", contentType = "heading") { PageHeading(kit, stringResource(Res.string.statistics_top_artists)) }
        item(key = "top_artists", contentType = OnSheet("artists", "three")) { TopThree(kit, state.artists, actions) }
        item(key = "all_artists", contentType = OnSheet("artists", "link")) {
            AllLink(
                kit,
                pluralStringResource(Res.plurals.n_artist, state.artistCount, state.artistCount),
            ) { actions.all(StatisticsDetail.ARTISTS) }
        }
    }
    item(key = "days", contentType = "heading") {
        val formatter = rememberStatisticsFormatter()
        val busiest = remember(state.dailyStats) { busiestWeekday(state.dailyStats) }
        PageHeading(
            kit,
            busiest?.let { stringResource(Res.string.metroloop_page_most_on, formatter.weekdayName(it)) }
                ?: stringResource(Res.string.statistics_activity),
        )
    }
    item(key = "days_chart", contentType = OnSheet("days", "days")) { Days(kit, state, dates) }
    item(key = "hours", contentType = "heading") {
        val formatter = rememberStatisticsFormatter()
        val busiest =
            state.hourlyStats
                .filterValues { it > 0 }
                .maxByOrNull { it.value }
                ?.key
        PageHeading(
            kit,
            busiest?.let { stringResource(Res.string.metroloop_page_mostly_around, formatter.hour(it)) }
                ?: stringResource(Res.string.statistics_listening_habits),
        )
    }
    item(key = "hours_chart", contentType = OnSheet("hours", "hours")) { Hours(kit, state.hourlyStats) }
}

/** The date of the most plays on its weekday, over the whole period. */
internal fun busiestWeekday(daily: Map<String, Int>): LocalDate? =
    daily.entries
        .filter { it.value > 0 }
        .mapNotNull { (day, count) -> runCatching { LocalDate.parse(day) }.getOrNull()?.let { it to count } }
        .groupBy { it.first.dayOfWeek }
        .maxByOrNull { (_, days) -> days.sumOf { it.second } }
        ?.value
        ?.first()
        ?.first

@Composable
private fun PullToRefresh(
    isLoading: Boolean,
    scrolled: Boolean,
    onRefresh: (() -> Unit)?,
    content: @Composable () -> Unit,
) {
    val state = rememberPullToRefreshState()
    var refreshing by remember { mutableStateOf(false) }
    val loading by rememberUpdatedState(isLoading)
    LaunchedEffect(refreshing) {
        if (!refreshing) return@LaunchedEffect
        withTimeoutOrNull(1_500L) { snapshotFlow { loading }.first { it } }
        snapshotFlow { loading }.first { !it }
        refreshing = false
    }
    Box(
        Modifier.fillMaxSize().pullToRefresh(
            isRefreshing = refreshing,
            enabled = isPullToRefreshSupported && onRefresh != null && !scrolled,
            onRefresh = {
                refreshing = true
                if (!loading) onRefresh?.invoke()
            },
            state = state,
        ),
    ) {
        content()
        if (isPullToRefreshSupported && onRefresh != null) {
            RefreshIndicator(state = state, isRefreshing = refreshing, modifier = Modifier.align(Alignment.TopCenter))
        }
    }
}

@Composable
private fun YourYear(
    kit: PageKit,
    onClick: () -> Unit,
) {
    Box(
        Modifier
            .then(if (kit.slate) Modifier.homeBPanel(kit.look) else Modifier.clip(CircleShape).background(kit.look.panel))
            .clickable(role = Role.Button, onClick = onClick)
            .heightIn(min = 48.dp)
            .padding(horizontal = 16.dp),
        contentAlignment = Alignment.Center,
    ) { Text(stringResource(Res.string.metroloop_recap_title_short), style = kit.text(14.5f, kit.sheet.ink, FontWeight.Bold)) }
}

/** The dates the numbers are of. A tap opens Continuous, Calendar and Choose dates. */
@Composable
private fun DatesLine(
    kit: PageKit,
    text: String,
    state: StatisticsUiState,
    actions: StatisticsPageActions,
) {
    var expanded by remember { mutableStateOf(false) }
    var choosing by remember { mutableStateOf(false) }
    if (choosing) StatisticsDateRangePicker(state.dateRange, actions.dates, onDismiss = { choosing = false })
    Box(Modifier.padding(start = kit.headSide, end = 20.dp)) {
        Row(
            Modifier.clickable { expanded = true }.menuAnchorSemantics(expanded).heightIn(min = 48.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text(text, Modifier.weight(1f, fill = false), style = kit.text(14.5f, kit.look.ink, FontWeight.Medium))
            Icon(MetrolistIcons.Outlined.KeyboardArrowDown, contentDescription = null, tint = kit.look.ink, modifier = Modifier.size(22.dp))
        }
        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            StatisticsPeriodMode.entries.forEach { mode ->
                DropdownMenuItem(
                    text = {
                        Text(
                            stringResource(
                                when (mode) {
                                    StatisticsPeriodMode.CONTINUOUS -> Res.string.statistics_continuous_mode
                                    StatisticsPeriodMode.CALENDAR -> Res.string.statistics_calendar_mode
                                },
                            ),
                        )
                    },
                    leadingIcon = { Tick(state.dateRange == null && state.mode == mode) },
                    onClick = {
                        expanded = false
                        actions.mode(mode)
                    },
                )
            }
            DropdownMenuItem(
                text = { Text(stringResource(Res.string.statistics_choose_dates)) },
                leadingIcon = { Tick(state.dateRange != null) },
                onClick = {
                    expanded = false
                    choosing = true
                },
            )
        }
    }
}

@Composable
private fun Tick(shown: Boolean) {
    if (shown) {
        Icon(
            MetrolistIcons.Default.Check,
            contentDescription = null,
            modifier = Modifier.size(20.dp),
        )
    } else {
        Spacer(Modifier.size(20.dp))
    }
}

/** The first and last day the numbers are of; null for everything. */
internal fun statisticsDates(
    period: StatisticsPeriod,
    dateRange: StatisticsDateRange?,
    mode: StatisticsPeriodMode,
): StatisticsDateRange? {
    if (dateRange != null) return dateRange
    if (period == StatisticsPeriod.ALL) return null
    if (mode == StatisticsPeriodMode.CALENDAR) return period.calendarRange()
    val zone = TimeZoneContext.System.currentTimeZone()
    val (start, end) = period.epochRange()
    return StatisticsDateRange(
        Instant.fromEpochMilliseconds(start).toLocalDateTime(zone).date,
        Instant.fromEpochMilliseconds(end).toLocalDateTime(zone).date,
    )
}

/** "Dec 21 to Dec 27", with the year where it is not this one. */
@Composable
fun statisticsPeriodLine(
    period: StatisticsPeriod,
    dateRange: StatisticsDateRange?,
    mode: StatisticsPeriodMode,
): String {
    val range = statisticsDates(period, dateRange, mode) ?: return periodLabel(StatisticsPeriod.ALL)
    val from = shortDate(range.start)
    return if (range.start == range.end) from else stringResource(Res.string.metroloop_stats_range, from, shortDate(range.end))
}

@Composable
private fun shortDate(date: LocalDate): String {
    val month = rememberStatisticsFormatter().month(date)
    val thisYear =
        Clock.System
            .now()
            .toLocalDateTime(TimeZoneContext.System.currentTimeZone())
            .year
    return if (date.year == thisYear) {
        stringResource(Res.string.metroloop_stats_day, month, date.day)
    } else {
        stringResource(Res.string.metroloop_stats_day_year, month, date.day, date.year.toString())
    }
}

/** What the page's one big number is: the time, or the plays where no play was ever timed. */
@Composable
private fun bigNumber(state: StatisticsUiState): String =
    if (hasMeasuredPlayTime(
            state.totalTimeMs,
        )
    ) {
        statisticsDuration(state.totalTimeMs)
    } else {
        rememberStatisticsFormatter().number(state.totalPlays.toLong())
    }

@Composable
private fun ofSongs(state: StatisticsUiState): String =
    pluralStringResource(
        Res.plurals.metroloop_stats_plays_of,
        state.totalPlays,
        pluralStringResource(Res.plurals.n_song, state.tracks.size, state.tracks.size),
    )

@Composable
private fun playsText(count: Int): String = pluralStringResource(Res.plurals.statistics_plays, count, count)

@Composable
private fun MuralNumbers(
    kit: PageKit,
    state: StatisticsUiState,
    actions: StatisticsPageActions,
) {
    val timed = hasMeasuredPlayTime(state.totalTimeMs)
    Column {
        Row(
            Modifier.fillMaxWidth().padding(start = 20.dp, end = 20.dp, top = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            FittedText(
                bigNumber(state),
                kit.title(kit.big(84f), kit.look.ink, -0.055f, black = true, line = 1.05f),
                smallest = kit.big(36f),
                maxLines = 1,
                modifier = Modifier.weight(1f),
            )
            if (state.tracks.isNotEmpty()) {
                PagePlay(
                    kit,
                    64.dp,
                    stringResource(Res.string.shuffle),
                    actions.shuffle,
                    icon = MetrolistIcons.Default.Shuffle,
                    enabled = !state.isLoading,
                )
            }
        }
        val plays = rememberStatisticsFormatter().number(state.totalPlays.toLong())
        PageFact(kit, if (timed) "$plays ${ofSongs(state)}" else ofSongs(state))
        state.artists.firstOrNull()?.let { artist ->
            PageLead(
                kit,
                PageLeadContent(
                    cover = artist.thumbnailUrl,
                    title = artist.title,
                    line = stringResource(Res.string.metroloop_stats_your_most_played, playsText(artist.plays)),
                    onClick = { actions.open(artist) },
                    onLongClick = actions.menu?.let { { it(artist) } },
                ),
                mural = PageLeadSizes(height = 200.dp, title = 40f, cover = 0.dp),
                slate = PageLeadSizes(height = 200.dp, title = 40f, cover = 0.dp),
            )
        }
    }
}

private const val GROUP_WIDTH = 411f

/** Slate: the time on the large panel, the artist on the dark one behind it, the plays on a small one in front. */
@Composable
private fun SlateNumbers(
    kit: PageKit,
    state: StatisticsUiState,
    actions: StatisticsPageActions,
) {
    val timed = hasMeasuredPlayTime(state.totalTimeMs)
    val artist = state.artists.firstOrNull()
    val dark = remember(kit) { kit.onDarkPanel() }
    BoxWithConstraints(Modifier.fillMaxWidth().padding(top = 4.dp)) {
        val unit = maxWidth / GROUP_WIDTH
        Box(Modifier.fillMaxWidth().height(unit * if (artist != null || timed) 334f else 192f)) {
            Box(
                Modifier
                    .zIndex(2f)
                    .offset(unit * 12f)
                    .size(unit * 387f, unit * 170f)
                    .homeBPanel(kit.look),
            ) {
                Column(Modifier.padding(start = 16.dp, end = 16.dp, top = 14.dp)) {
                    FittedText(
                        bigNumber(state),
                        kit.title(kit.big(92f), kit.sheet.ink, -0.035f, line = 1f),
                        smallest = kit.big(36f),
                        maxLines = 1,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Text(
                        if (timed) stringResource(Res.string.metroloop_stats_of_listening) else ofSongs(state),
                        Modifier.padding(top = 8.dp, end = 84.dp),
                        style = kit.text(13.5f, kit.sheet.inkSoft),
                        maxLines = 2,
                    )
                }
            }
            if (state.tracks.isNotEmpty()) {
                PagePlay(
                    kit,
                    64.dp,
                    stringResource(Res.string.shuffle),
                    actions.shuffle,
                    Modifier.zIndex(4f).align(Alignment.TopEnd).offset(x = unit * -32f, y = unit * 192f - 64.dp),
                    icon = MetrolistIcons.Default.Shuffle,
                    enabled = !state.isLoading,
                )
            }
            if (artist != null) {
                Box(
                    Modifier
                        .zIndex(1f)
                        .offset(unit * 120f, unit * 152f)
                        .size(unit * 279f, unit * 174f)
                        .homeBPanel(kit.look, dark = true)
                        .combinedClickable(role = Role.Button, onLongClick = actions.menu?.let { { it(artist) } }) { actions.open(artist) },
                ) {
                    AsyncImage(artist.thumbnailUrl, Modifier.align(Alignment.BottomEnd).size(unit * 104f))
                    Column(Modifier.padding(start = unit * 44f, top = unit * 34f)) {
                        // Clear of the red square over the panel's corner.
                        PanelTitle(kit, artist.title, 28f, dark.ink, Modifier.padding(end = unit * 20f + 72.dp), maxLines = 1)
                        Text(
                            stringResource(Res.string.metroloop_stats_most_played, playsText(artist.plays)),
                            Modifier.padding(top = 6.dp, end = unit * 104f + 10.dp),
                            style = kit.text(13.5f, dark.inkSoft),
                            maxLines = 4,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
            if (timed) {
                Column(
                    Modifier
                        .zIndex(3f)
                        .offset(unit * 22f, unit * 188f)
                        .size(unit * 130f, unit * 118f)
                        .homeBPanel(kit.look)
                        .semantics(mergeDescendants = true) {}
                        .padding(start = 16.dp, top = 14.dp, end = 10.dp),
                ) {
                    PanelTitle(kit, rememberStatisticsFormatter().number(state.totalPlays.toLong()), 46f, kit.sheet.ink, maxLines = 1)
                    Text(
                        ofSongs(state),
                        Modifier.padding(top = 4.dp),
                        style = kit.text(13.5f, kit.sheet.inkSoft),
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}

@Composable
private fun AllLink(
    kit: PageKit,
    what: String,
    onClick: () -> Unit,
) = PageLink(kit, stringResource(Res.string.metroloop_stats_all, what), onClick)

@Composable
private fun TopThree(
    kit: PageKit,
    items: List<StatisticsItem>,
    actions: StatisticsPageActions,
) {
    PageThree(
        kit,
        items.take(3).mapIndexed { index, item ->
            PageCell(
                key = item.id,
                cover = item.thumbnailUrl,
                title = item.title,
                line = playsText(item.plays),
                onClick = { actions.open(item) },
                onLongClick = actions.menu?.let { { it(item) } },
                shape = if (item.circularArtwork) ArtistShapes[index % ArtistShapes.size] else null,
                isLiked = isLikedAlbum(item),
            )
        },
    )
}

@Composable
private fun isLikedAlbum(item: StatisticsItem): Boolean = item.album?.id?.let { AlbumLikeState.isLikedAsState(it) } == true

@Composable
private fun statisticsLine(item: StatisticsItem): String =
    listOfNotNull(item.artists?.takeIf(String::isNotBlank), playsText(item.plays)).joinToString(" · ")

@Composable
private fun StatisticsRow(
    kit: PageKit,
    item: StatisticsItem,
    rank: Int,
    first: Boolean,
    line: String,
    onOpen: (StatisticsItem) -> Unit,
    onMenu: ((StatisticsItem) -> Unit)?,
    enabled: Boolean = true,
) {
    PageRow(
        kit = kit,
        title = item.title,
        line = line,
        onClick = { onOpen(item) },
        cover = item.thumbnailUrl,
        coverShape = if (item.circularArtwork && !kit.slate) ArtistShapes[(rank - 1) % ArtistShapes.size] else kit.coverShape(),
        rank = rank,
        first = first,
        enabled = enabled && item.isClickable,
        onLongClick = onMenu?.let { { it(item) } },
        onMenu = onMenu?.let { { it(item) } },
        isAiLabeled = item.id.startsWith("track:") && isAiLabeled(item.id.removePrefix("track:")),
        isLiked = isLikedAlbum(item),
    )
}

/** A bar for each day of a short period, else the calendar of squares in the page's own colors. */
@Composable
private fun Days(
    kit: PageKit,
    state: StatisticsUiState,
    dates: StatisticsDateRange?,
) {
    val span = dates?.let { it.start.daysUntil(it.end) + 1 }
    if (dates == null || span == null || span > DAY_BARS) {
        val ink = kit.sheet.ink
        val ground = if (kit.slate) kit.look.panel else kit.look.background
        MaterialTheme(
            colorScheme =
                MaterialTheme.colorScheme.copy(
                    primary = ink,
                    primaryContainer = lerp(ground, ink, 0.24f),
                    surfaceContainerHighest = lerp(ground, ink, 0.1f),
                    onSurface = ink,
                    onSurfaceVariant = kit.listSoft,
                    outline = lerp(ground, ink, 0.5f),
                ),
        ) {
            Box(Modifier.padding(horizontal = kit.side, vertical = 12.dp)) { ActivityHeatmap(state.dailyStats, state.period, dates) }
        }
        return
    }
    val formatter = rememberStatisticsFormatter()
    val days = remember(dates) { (0 until span).map { dates.start.plus(it, DateTimeUnit.DAY) } }
    val counts = days.map { state.dailyStats[it.toString()] ?: 0 }
    val names = days.map { formatter.weekday(it) }
    Bars(
        kit,
        counts,
        height = 96.dp,
        gap = 10.dp,
        name = { "${formatter.weekdayName(days[it])}, ${shortDate(days[it])}" },
        label = stringResource(Res.string.statistics_activity),
    ) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            names.forEach {
                Text(
                    it,
                    Modifier.weight(1f),
                    style = kit.text(12.5f, kit.listSoft),
                    textAlign = TextAlign.Center,
                    maxLines = 1,
                    softWrap = false,
                )
            }
        }
    }
}

@Composable
private fun Hours(
    kit: PageKit,
    hourly: Map<Int, Int>,
) {
    val formatter = rememberStatisticsFormatter()
    Bars(
        kit,
        (0..23).map { hourly[it]?.coerceAtLeast(0) ?: 0 },
        height = 120.dp,
        gap = 4.dp,
        name = { formatter.hour(it) },
        label = stringResource(Res.string.statistics_listening_habits),
    ) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            listOf(0, 12, 23).forEach { Text(formatter.hour(it), style = kit.text(12.5f, kit.listSoft), maxLines = 1) }
        }
    }
}

/** Bars with the highest one dark. Touching one, or sliding over them, names it and its plays above the chart. */
@Composable
private fun Bars(
    kit: PageKit,
    counts: List<Int>,
    height: Dp,
    gap: Dp,
    name: @Composable (Int) -> String,
    label: String,
    axis: @Composable () -> Unit,
) {
    val most = counts.max().coerceAtLeast(1)
    var chosen by remember(counts) { mutableIntStateOf(counts.indexOf(counts.max())) }
    val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    val said = "${name(chosen)}: ${playsText(counts[chosen])}"
    val ink = kit.sheet.ink
    val quiet = lerp(if (kit.slate) kit.look.panel else kit.look.background, ink, 0.24f)
    Column(Modifier.padding(horizontal = kit.side).padding(top = if (kit.slate) 12.dp else 2.dp, bottom = 14.dp)) {
        Text(said, Modifier.clearAndSetSemantics {}, style = kit.text(14.5f, ink, FontWeight.Medium))

        fun at(
            x: Float,
            width: Int,
        ): Int {
            val place = (x / width.coerceAtLeast(1) * counts.size).toInt().coerceIn(counts.indices)
            return if (rtl) counts.lastIndex - place else place
        }
        Row(
            Modifier
                .fillMaxWidth()
                .padding(top = 12.dp)
                .height(height)
                .pointerInput(counts) { detectTapGestures { chosen = at(it.x, size.width) } }
                .pointerInput(counts) { detectHorizontalDragGestures { change, _ -> chosen = at(change.position.x, size.width) } }
                .semantics {
                    contentDescription = label
                    stateDescription = said
                    progressBarRangeInfo =
                        ProgressBarRangeInfo(chosen.toFloat(), 0f..counts.lastIndex.toFloat(), (counts.size - 2).coerceAtLeast(0))
                    setProgress {
                        chosen = it.roundToInt().coerceIn(counts.indices)
                        true
                    }
                },
            horizontalArrangement = Arrangement.spacedBy(gap),
            verticalAlignment = Alignment.Bottom,
        ) {
            counts.forEachIndexed { index, count ->
                Box(
                    Modifier
                        .weight(1f)
                        .fillMaxHeight((count.toFloat() / most).coerceAtLeast(0.03f))
                        .clip(if (kit.slate) RectangleShape else RoundedCornerShape(5.dp))
                        .background(if (index == chosen) ink else quiet),
                )
            }
        }
        Spacer(Modifier.height(6.dp))
        Box(Modifier.clearAndSetSemantics {}) { axis() }
    }
}

/** The full list behind a link on Statistics: number 1 leads, the rest follow in order. */
@Composable
internal fun StatisticsListPage(
    look: HomeLook,
    detail: StatisticsDetail,
    items: List<StatisticsItem>,
    count: Int,
    period: String?,
    bottom: Dp,
    isLoading: Boolean,
    /** Album songs are on their way. */
    isGathering: Boolean,
    nothingToPlay: Boolean,
    errorMessage: String?,
    onBack: () -> Unit,
    /** Null for artists, which have no songs of their own here. */
    onPlay: ((shuffle: Boolean) -> Unit)?,
    onOpen: (StatisticsItem) -> Unit,
    onMenu: ((StatisticsItem) -> Unit)?,
) {
    val first = items.firstOrNull()
    val kit = rememberPageKit(look, first?.thumbnailUrl)
    val list = rememberLazyListState()
    val waitKey = "statistics:${detail.name}"
    LaunchedEffect(isGathering) { if (isGathering) PressWaits.hold(waitKey) { awaitCancellation() } }
    PageBackground(kit) {
        PageList(kit, list, bottom, Modifier.alpha(if (isLoading && items.isNotEmpty()) 0.7f else 1f)) {
            item(key = "head", contentType = "head") {
                Column {
                    PageTopRow(kit, onBack)
                    PageTitle(
                        kit,
                        pluralStringResource(
                            when (detail) {
                                StatisticsDetail.TRACKS -> Res.plurals.n_song
                                StatisticsDetail.ALBUMS -> Res.plurals.n_album
                                StatisticsDetail.ARTISTS -> Res.plurals.n_artist
                            },
                            count,
                            count,
                        ),
                    )
                    period?.let { PageFact(kit, it) }
                    errorMessage?.let { PageFact(kit, it) }
                }
            }
            when {
                first != null -> {
                    item(key = "first", contentType = "lead") {
                        PageLead(
                            kit,
                            PageLeadContent(
                                cover = first.thumbnailUrl,
                                title = first.title,
                                line = stringResource(Res.string.metroloop_stats_first, playsText(first.plays)),
                                onPlay = onPlay?.takeIf { !isLoading && errorMessage == null }?.let { { it(false) } },
                                waitKey = waitKey,
                                onClick = { if (first.isClickable && !isLoading) onOpen(first) },
                                onLongClick = onMenu?.let { { it(first) } },
                            ),
                            mural = PageLeadSizes(height = 180.dp, title = 34f, cover = 0.dp, play = 60.dp),
                            slate = PageLeadSizes(height = 160.dp, title = 36f, cover = 140.dp),
                        )
                    }
                    item(key = "acts", contentType = "acts") {
                        Row(
                            Modifier.fillMaxWidth().padding(start = if (kit.slate) 16.dp else 8.dp, end = 8.dp, top = 8.dp, bottom = 4.dp),
                        ) {
                            onPlay?.let {
                                PageIconButton(
                                    kit,
                                    MetrolistIcons.Default.Shuffle,
                                    stringResource(Res.string.shuffle),
                                    { it(true) },
                                    enabled = !isLoading && !isGathering && errorMessage == null,
                                )
                            }
                            Spacer(Modifier.weight(1f))
                            onMenu?.let { menu ->
                                PageIconButton(
                                    kit,
                                    MetrolistIcons.Default.MoreVert,
                                    stringResource(Res.string.more_options_for, first.title),
                                    { menu(first) },
                                )
                            }
                        }
                    }
                    if (nothingToPlay) item(key = "nothing") { PageFact(kit, stringResource(Res.string.no_playable_items)) }
                    itemsIndexed(items.drop(1), key = {
                        _,
                        item,
                        ->
                        item.id
                    }, contentType = { _, _ -> OnSheet("all", "row") }) { index, item ->
                        val time = item.playTimeMs.takeIf(::hasMeasuredPlayTime)?.let { statisticsDuration(it) }
                        val line = listOfNotNull(playsText(item.plays), time, item.artists?.takeIf(String::isNotBlank)).joinToString(" · ")
                        StatisticsRow(kit, item, index + 2, first = index == 0, line, onOpen, onMenu, enabled = !isLoading)
                    }
                }

                isLoading -> {
                    item(key = "loading") { HomeLoadingSign(kit.look, 1f, LocalPressMotion.current, Modifier.padding(top = 12.dp)) }
                }

                errorMessage == null -> {
                    item(key = "empty") { PageFact(kit, stringResource(Res.string.statistics_no_data), Modifier.padding(top = 8.dp)) }
                }
            }
        }
    }
}
