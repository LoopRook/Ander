/*
 * MetroLoop (Metrolist fork), GPL-3.0.
 * T155: the History page of Mural and Slate (owner, option A). The newest day leads with a play button and its last songs;
 * the days before it are bands (Mural) or a group of panels (Slate), each with one fact, and open when tapped. Sorted
 * another way, or searched, it is one list under plain headings.
 */

package com.metrolist.shared.ui.metroloop.page

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.ContainedLoadingIndicator
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import com.metrolist.shared.generated.resources.Res
import com.metrolist.shared.generated.resources.artist
import com.metrolist.shared.generated.resources.history_empty
import com.metrolist.shared.generated.resources.history_no_search_results
import com.metrolist.shared.generated.resources.history_sort_date_listened
import com.metrolist.shared.generated.resources.history_sort_listening_time
import com.metrolist.shared.generated.resources.last_week
import com.metrolist.shared.generated.resources.menu_history
import com.metrolist.shared.generated.resources.metroloop_explore_closed
import com.metrolist.shared.generated.resources.metroloop_explore_open
import com.metrolist.shared.generated.resources.metroloop_page_empty_history_line
import com.metrolist.shared.generated.resources.metroloop_page_more
import com.metrolist.shared.generated.resources.metroloop_page_mostly
import com.metrolist.shared.generated.resources.metroloop_page_play_day
import com.metrolist.shared.generated.resources.n_song
import com.metrolist.shared.generated.resources.retry
import com.metrolist.shared.generated.resources.this_week
import com.metrolist.shared.generated.resources.title
import com.metrolist.shared.generated.resources.today
import com.metrolist.shared.generated.resources.yesterday
import com.metrolist.shared.model.HistoryDateBucket
import com.metrolist.shared.model.HistoryEntryUi
import com.metrolist.shared.model.HistorySortMode
import com.metrolist.shared.model.SortDirection
import com.metrolist.shared.ui.components.images.AsyncImage
import com.metrolist.shared.ui.components.isAiLabeled
import com.metrolist.shared.ui.icons.MetrolistIcons
import com.metrolist.shared.ui.metroloop.LocalPressMotion
import com.metrolist.shared.ui.metroloop.home.HomeEmptyNotice
import com.metrolist.shared.ui.metroloop.home.HomeEmptyNoticeView
import com.metrolist.shared.ui.metroloop.home.HomeLoadingSign
import com.metrolist.shared.ui.metroloop.home.a.podcastAWash
import com.metrolist.shared.ui.metroloop.home.b.homeBPanel
import com.metrolist.shared.ui.metroloop.home.b.rememberCoverColour
import com.metrolist.shared.ui.metroloop.home.softInk
import com.metrolist.shared.ui.screens.HistoryPageScope
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource

/** What the page shows. [days] is null while the list is searched or sorted another way. */
class HistoryPageState(
    val days: List<HistoryDay>?,
    /** The songs read so far of the days that are on the page, by [HistoryDay.key]. */
    val daySongs: Map<String, List<HistoryEntryUi>>,
    val sort: HistorySortMode,
    val direction: SortDirection,
    val selectedIds: Set<String>,
    val loading: Boolean,
    val error: String?,
    /** The room the bottom bar takes. */
    val bottom: Dp,
    /** How many songs an opened day starts with. */
    val firstSongs: Int,
)

class HistoryPageActions(
    val back: () -> Unit,
    val retry: () -> Unit,
    val sort: (HistorySortMode) -> Unit,
    val direction: (SortDirection) -> Unit,
    /** Shows up to this many songs of a day. */
    val showDay: (HistoryDay, Int) -> Unit,
    /** Plays a day from its newest song. */
    val playDay: (HistoryDay) -> Unit,
    /** Plays a song; with a day, from its place in that day. */
    val play: (HistoryDay?, HistoryEntryUi) -> Unit,
    val menu: (HistoryEntryUi) -> Unit,
    val toggle: (String) -> Unit,
    /** Null when everything has been read. */
    val loadMore: (() -> Unit)?,
)

/** How many more songs of a day one tap brings. */
private const val DAY_MORE = 100

@Composable
fun HistoryPage(
    kit: PageKit,
    state: HistoryPageState,
    scope: HistoryPageScope,
    actions: HistoryPageActions,
    formatMonth: (Long) -> String,
    topActions: @Composable RowScope.() -> Unit,
) {
    val list = rememberLazyListState()
    var open by rememberSaveable { mutableStateOf<String?>(null) }
    val days = state.days
    val lead = days?.firstOrNull()
    val names = days.orEmpty().associate { it.key to dayName(it, formatMonth) }
    val row: @Composable (HistoryEntryUi, HistoryDay?, Boolean, Modifier, PageKit) -> Unit = { entry, day, first, modifier, rowKit ->
        val selecting = scope.isSelecting
        PageRow(
            kit = rowKit,
            title = entry.title,
            line = listOfNotNull(entry.artists.takeIf(String::isNotBlank), scope.timeText(entry)).joinToString(" · "),
            cover = entry.thumbnailUrl,
            first = first,
            onClick = { if (selecting) actions.toggle(entry.id) else actions.play(day, entry) },
            onLongClick = { scope.onLongPress(entry) },
            onMenu = { actions.menu(entry) },
            checked = if (selecting) entry.id in state.selectedIds else null,
            isAiLabeled = isAiLabeled(entry.songId),
            modifier = modifier,
        )
    }
    // Mural: the open day's songs stand on its band, whose color is found once for all of them.
    val openWash = days?.drop(1)?.firstOrNull { it.key == open && !kit.slate }?.let { dayWash(kit, it) }
    // A day that opens above the panel that was tapped is brought into view.
    KeepOpenDayInView(kit, list, open, state.daySongs)
    val anything = lead != null || scope.groups.values.any { it.isNotEmpty() }
    // T160: the page's own shapes stand there until the first songs are read, which then fade in over them.
    var opening by remember { mutableStateOf(true) }
    val waits = opening && state.loading && !anything && state.error == null
    if (!waits) SideEffect { opening = false }
    val arrived = rememberHistoryArrival(waits)
    PageList(kit, list, state.bottom, Modifier.historyOpening(kit, list, arrived)) {
        item(key = HISTORY_HEAD, contentType = "head") {
            Column {
                PageTopRow(kit, actions.back, actions = topActions)
                PageTitle(kit, stringResource(Res.string.menu_history), Modifier.padding(bottom = 6.dp))
            }
        }
        if (state.error != null && anything) {
            item(key = "error", contentType = "error") {
                Column(Modifier.padding(bottom = 10.dp)) {
                    PageFact(kit, state.error)
                    PagePill(kit, stringResource(Res.string.retry), actions.retry, Modifier.padding(start = kit.headSide))
                }
            }
        }
        if (lead != null) {
            item(key = "lead", contentType = "lead") {
                val name = names.getValue(lead.key)
                PageLead(
                    kit,
                    PageLeadContent(
                        cover = lead.cover,
                        title = name,
                        line = dayFact(lead),
                        onPlay = { actions.playDay(lead) },
                        playLabel = stringResource(Res.string.metroloop_page_play_day, name),
                        waitKey = playDayKey(lead),
                    ),
                    mural = PageLeadSizes(height = 172.dp, title = 40f, cover = 0.dp, play = 60.dp),
                    slate = PageLeadSizes(height = 168.dp, title = 46f, cover = 168.dp, play = 60.dp),
                )
            }
        }
        val wholeHistory = days != null || state.sort != HistorySortMode.DATE_LISTENED
        if (!waits && (anything || !wholeHistory || state.sort != HistorySortMode.DATE_LISTENED)) {
            item(key = "sort", contentType = "sort") {
                PageSort(
                    kit,
                    options = HistorySortMode.entries,
                    selected = state.sort,
                    label = { sortName(it) },
                    onSelect = actions.sort,
                    direction = state.direction,
                    onDirection = actions.direction,
                )
            }
        }
        when {
            lead != null -> {
                daySongs(kit, lead, state, actions, row, Modifier)
                item(key = "days_gap", contentType = "gap") { Spacer(Modifier.height(24.dp)) }
                val rest = days.drop(1)
                if (kit.slate) {
                    slateDays(kit, rest, names, open, state, actions, row) { open = it }
                } else {
                    muralDays(kit, rest, names, open, openWash ?: kit.look.background, state, actions, row) { open = it }
                }
            }

            waits -> {
                item(key = "waits") { HistoryWaits() }
            }

            state.loading && !anything -> {
                item(key = "loading") { HomeLoadingSign(kit.look, 1f, LocalPressMotion.current, Modifier.padding(top = 12.dp)) }
            }

            !anything -> {
                item(key = "empty") { HistoryNotice(kit, state, searched = days == null, actions) }
            }

            else -> {
                sortedSongs(kit, scope, actions, row)
            }
        }
    }
}

/** What stands on the page instead of songs. */
@Composable
private fun HistoryNotice(
    kit: PageKit,
    state: HistoryPageState,
    searched: Boolean,
    actions: HistoryPageActions,
) {
    if (searched && state.error == null) {
        PageFact(kit, stringResource(Res.string.history_no_search_results), Modifier.padding(top = 8.dp))
        return
    }
    HomeEmptyNoticeView(
        if (state.error != null) HomeEmptyNotice.FAILED else HomeEmptyNotice.NOTHING,
        kit.look,
        1f,
        Modifier.padding(top = 20.dp),
        onRetry = actions.retry,
        title = state.error ?: stringResource(Res.string.history_empty),
        line = if (state.error != null) null else stringResource(Res.string.metroloop_page_empty_history_line),
    )
}

/** The whole list in the chosen order, under its headings where it has any. */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
private fun LazyListScope.sortedSongs(
    kit: PageKit,
    scope: HistoryPageScope,
    actions: HistoryPageActions,
    row: @Composable (HistoryEntryUi, HistoryDay?, Boolean, Modifier, PageKit) -> Unit,
) {
    scope.groups.entries.forEachIndexed { place, (name, entries) ->
        if (name.isNotEmpty()) {
            item(key = "heading_$name", contentType = "heading") { PageHeading(kit, name, top = if (place == 0) 4.dp else 28.dp) }
        }
        itemsIndexed(entries, key = { _, entry -> entry.id }, contentType = { _, _ -> OnSheet("sorted_$name", "song") }) { index, entry ->
            row(entry, null, index == 0, Modifier, kit)
        }
    }
    actions.loadMore?.let { more ->
        item(key = "more", contentType = "more") {
            LaunchedEffect(scope.groups.values.sumOf { it.size }) { more() }
            Box(Modifier.fillMaxWidth().padding(24.dp), contentAlignment = Alignment.Center) { ContainedLoadingIndicator() }
        }
    }
}

/** A day's songs and the button for the rest of them, on one sheet in Slate. */
private fun LazyListScope.daySongs(
    kit: PageKit,
    day: HistoryDay,
    state: HistoryPageState,
    actions: HistoryPageActions,
    row: @Composable (HistoryEntryUi, HistoryDay?, Boolean, Modifier, PageKit) -> Unit,
    modifier: Modifier,
    firstOnSheet: Boolean = true,
) {
    val songs = state.daySongs[day.key].orEmpty()
    itemsIndexed(songs, key = { _, entry -> entry.id }, contentType = { _, _ -> OnSheet(day.key, "song") }) { index, entry ->
        row(entry, day, firstOnSheet && index == 0, modifier, kit)
    }
    val left = day.count - songs.size
    if (songs.isNotEmpty() && left > 0) {
        item(key = "rest_${day.key}", contentType = OnSheet(day.key, "rest")) {
            PagePill(
                kit,
                stringResource(Res.string.metroloop_page_more, left),
                { actions.showDay(day, songs.size + DAY_MORE) },
                Modifier.padding(start = kit.side, top = 8.dp, bottom = 8.dp),
            )
        }
    }
}

/** Mural: each day is a band in its cover's color that opens in place. */
private fun LazyListScope.muralDays(
    kit: PageKit,
    days: List<HistoryDay>,
    names: Map<String, String>,
    open: String?,
    wash: Color,
    state: HistoryPageState,
    actions: HistoryPageActions,
    row: @Composable (HistoryEntryUi, HistoryDay?, Boolean, Modifier, PageKit) -> Unit,
    onOpen: (String?) -> Unit,
) {
    days.forEach { day ->
        val shown = open == day.key
        item(key = "day_${day.key}", contentType = "band") {
            MuralDay(kit, day, names.getValue(day.key), shown) {
                if (!shown) actions.showDay(day, state.firstSongs)
                onOpen(if (shown) null else day.key)
            }
        }
        if (shown) {
            val songs = state.daySongs[day.key].orEmpty()
            itemsIndexed(songs, key = { _, entry -> entry.id }, contentType = { _, _ -> "band_song" }) { _, entry ->
                val onWash =
                    remember(
                        kit,
                        wash,
                    ) { PageKit(kit.look.copy(inkSoft = softInk(kit.look.ink, wash), background = wash, backgroundTop = wash), kit) }
                row(entry, day, true, Modifier.background(wash), onWash)
            }
            item(key = "rest_${day.key}", contentType = "band_rest") {
                val left = day.count - songs.size
                Box(Modifier.fillMaxWidth().background(wash).heightIn(min = 16.dp)) {
                    if (left > 0 && songs.isNotEmpty()) {
                        PagePill(
                            kit,
                            stringResource(Res.string.metroloop_page_more, left),
                            { actions.showDay(day, songs.size + DAY_MORE) },
                            Modifier.padding(start = kit.side, top = 8.dp, bottom = 16.dp),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun dayWash(
    kit: PageKit,
    day: HistoryDay,
) = podcastAWash(rememberCoverColour(day.cover, kit.look.panel), kit.look)

@Composable
private fun MuralDay(
    kit: PageKit,
    day: HistoryDay,
    name: String,
    open: Boolean,
    onClick: () -> Unit,
) {
    val wash = dayWash(kit, day)
    val soft = remember(kit, wash) { softInk(kit.look.ink, wash) }
    val said = stringResource(if (open) Res.string.metroloop_explore_open else Res.string.metroloop_explore_closed)
    Row(
        Modifier
            .fillMaxWidth()
            .background(wash)
            .clickable(role = Role.Button, onClick = onClick)
            .semantics(mergeDescendants = true) { stateDescription = said }
            .heightIn(min = 80.dp)
            .padding(horizontal = 20.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        AsyncImage(day.cover, Modifier.size(54.dp).clip(kit.coverShape()))
        Column(Modifier.weight(1f)) {
            Text(name, style = kit.title(22.sp, kit.look.ink, -0.02f, line = 1.2f), maxLines = 2, overflow = TextOverflow.Ellipsis)
            Text(dayFact(day), style = kit.text(13.5f, soft), maxLines = 2, overflow = TextOverflow.Ellipsis)
        }
        Icon(
            if (open) MetrolistIcons.Outlined.KeyboardArrowUp else MetrolistIcons.Outlined.KeyboardArrowDown,
            contentDescription = null,
            tint = kit.look.ink,
            modifier = Modifier.size(24.dp),
        )
    }
}

/** One panel of a group in design units on a 411 wide page: its box, its name's size and its picture's side. */
internal class DaySpot(
    val x: Float,
    val y: Float,
    val width: Float,
    val height: Float,
    val title: Float,
    val picture: Float,
    val dark: Boolean = false,
    val z: Float = 2f,
    val inset: Float = 16f,
    val top: Float = 14f,
)

internal const val DAY_GROUP_WIDTH = 411f
internal const val DAY_GROUP_SIZE = 4

/** Where one to four days stand. The first is the largest. */
internal fun daySpots(count: Int): List<DaySpot> =
    when (count) {
        1 -> {
            listOf(DaySpot(12f, 0f, 387f, 150f, 34f, 110f, z = 3f))
        }

        2 -> {
            listOf(
                DaySpot(12f, 0f, 236f, 190f, 34f, 104f, z = 3f),
                DaySpot(236f, 26f, 163f, 180f, 25f, 78f, dark = true, z = 1f, inset = 28f),
            )
        }

        3 -> {
            listOf(
                DaySpot(12f, 0f, 236f, 190f, 34f, 104f, z = 3f),
                DaySpot(236f, 26f, 163f, 180f, 25f, 78f, dark = true, z = 1f, inset = 28f),
                DaySpot(20f, 176f, 360f, 130f, 25f, 84f, inset = 16f, top = 30f),
            )
        }

        else -> {
            listOf(
                DaySpot(12f, 0f, 236f, 190f, 34f, 104f, z = 3f),
                DaySpot(236f, 26f, 163f, 180f, 25f, 78f, dark = true, z = 1f, inset = 28f),
                DaySpot(20f, 176f, 190f, 164f, 25f, 72f, top = 30f),
                DaySpot(200f, 192f, 191f, 150f, 25f, 72f, inset = 26f, top = 30f),
            )
        }
    }

/** Slate: the days are groups of panels. The opened one lies on a sheet over its group. */
private fun LazyListScope.slateDays(
    kit: PageKit,
    days: List<HistoryDay>,
    names: Map<String, String>,
    open: String?,
    state: HistoryPageState,
    actions: HistoryPageActions,
    row: @Composable (HistoryEntryUi, HistoryDay?, Boolean, Modifier, PageKit) -> Unit,
    onOpen: (String?) -> Unit,
) {
    days.chunked(DAY_GROUP_SIZE).forEachIndexed { place, group ->
        val opened = group.firstOrNull { it.key == open }
        if (opened != null) {
            item(key = openKey(opened.key), contentType = OnSheet(opened.key, "open")) {
                SlateOpenDay(kit, opened, names.getValue(opened.key)) { onOpen(null) }
            }
            daySongs(kit, opened, state, actions, row, Modifier, firstOnSheet = false)
            item(key = "gap_$place", contentType = "gap") { Spacer(Modifier.height(24.dp)) }
        }
        item(key = "group_$place", contentType = "group") {
            SlateDayGroup(kit, group, names, open) { day ->
                val shown = open == day.key
                if (!shown) actions.showDay(day, state.firstSongs)
                onOpen(if (shown) null else day.key)
            }
        }
    }
}

private fun openKey(day: String) = "open_$day"

@Composable
private fun KeepOpenDayInView(
    kit: PageKit,
    list: LazyListState,
    open: String?,
    songs: Map<String, List<HistoryEntryUi>>,
) {
    var seen by remember { mutableStateOf(open) }
    val motion = LocalPressMotion.current
    val ready = open != null && songs[open] != null
    LaunchedEffect(open, ready) {
        if (open == null) seen = null
        if (open == null || !ready || seen == open || !kit.slate) return@LaunchedEffect
        seen = open
        val visible = list.layoutInfo.visibleItemsInfo
        val sheet = visible.firstOrNull { it.key == openKey(open) }
        if (sheet != null && sheet.offset >= 0) return@LaunchedEffect
        // The group keeps its place on screen, so the sheet has opened just above what is in view.
        val group = visible.firstOrNull { (it.key as? String)?.startsWith("group_") == true } ?: return@LaunchedEffect
        val before = songs.getValue(open).size + 3
        val target = (group.index - before).coerceAtLeast(0)
        if (motion) list.animateScrollToItem(target) else list.scrollToItem(target)
    }
}

@Composable
private fun SlateOpenDay(
    kit: PageKit,
    day: HistoryDay,
    name: String,
    onClose: () -> Unit,
) {
    val said = stringResource(Res.string.metroloop_explore_open)
    Row(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp)
            .clickable(role = Role.Button, onClick = onClose)
            .semantics(mergeDescendants = true) { stateDescription = said }
            .padding(start = 16.dp, top = 10.dp, end = 12.dp, bottom = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(name, style = kit.title(26.sp, kit.sheet.ink, -0.035f), maxLines = 2, overflow = TextOverflow.Ellipsis)
            Text(dayFact(day), Modifier.padding(top = 4.dp), style = kit.text(13.5f, kit.sheet.inkSoft))
        }
        Icon(MetrolistIcons.Outlined.KeyboardArrowUp, contentDescription = null, tint = kit.sheet.ink, modifier = Modifier.size(24.dp))
    }
}

@Composable
private fun SlateDayGroup(
    kit: PageKit,
    days: List<HistoryDay>,
    names: Map<String, String>,
    open: String?,
    onDay: (HistoryDay) -> Unit,
) {
    val spots = daySpots(days.size)
    val dark = remember(kit) { kit.onDarkPanel() }
    BoxWithConstraints(Modifier.fillMaxWidth().padding(bottom = 22.dp)) {
        val unit = maxWidth / DAY_GROUP_WIDTH
        Box(Modifier.fillMaxWidth().height(unit * spots.maxOf { it.y + it.height })) {
            days.forEachIndexed { index, day ->
                val spot = spots[index]
                val ink = if (spot.dark) dark.ink else kit.sheet.ink
                val soft = if (spot.dark) dark.inkSoft else kit.sheet.inkSoft
                val said = stringResource(if (open == day.key) Res.string.metroloop_explore_open else Res.string.metroloop_explore_closed)
                Box(
                    Modifier
                        .zIndex(spot.z)
                        .offset(unit * spot.x, unit * spot.y)
                        .size(unit * spot.width, unit * spot.height)
                        .homeBPanel(kit.look, dark = spot.dark)
                        .clipToBounds()
                        .clickable(role = Role.Button) { onDay(day) }
                        .semantics(mergeDescendants = true) { stateDescription = said },
                ) {
                    AsyncImage(day.cover, Modifier.align(Alignment.BottomEnd).size(unit * spot.picture))
                    Column(Modifier.padding(start = unit * spot.inset, top = unit * spot.top, end = 10.dp)) {
                        PanelTitle(kit, names.getValue(day.key), spot.title, ink, maxLines = 1)
                        val beside = spot.height - spot.picture < spot.top + spot.title + 40f
                        Text(
                            if (index == 0) dayFact(day) else pluralStringResource(Res.plurals.n_song, day.count, day.count),
                            Modifier
                                .padding(top = 6.dp)
                                .then(if (beside) Modifier.width(unit * (spot.width - spot.picture - spot.inset - 8f)) else Modifier),
                            style = kit.text(13.5f, soft, FontWeight.Normal),
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
        }
    }
}

/** The day's own name in [com.metrolist.shared.ui.metroloop.PressWaits]. */
fun playDayKey(day: HistoryDay): String = "history:${day.key}"

@Composable
private fun dayName(
    day: HistoryDay,
    formatMonth: (Long) -> String,
): String =
    when (day.bucket) {
        HistoryDateBucket.TODAY -> stringResource(Res.string.today)
        HistoryDateBucket.YESTERDAY -> stringResource(Res.string.yesterday)
        HistoryDateBucket.THIS_WEEK -> stringResource(Res.string.this_week)
        HistoryDateBucket.LAST_WEEK -> stringResource(Res.string.last_week)
        HistoryDateBucket.MONTH -> formatMonth(day.newestAt)
    }

@Composable
private fun dayFact(day: HistoryDay): String {
    val songs = pluralStringResource(Res.plurals.n_song, day.count, day.count)
    return day.mostly?.let { stringResource(Res.string.metroloop_page_mostly, songs, it) } ?: songs
}

@Composable
private fun sortName(sort: HistorySortMode): String =
    stringResource(
        when (sort) {
            HistorySortMode.DATE_LISTENED -> Res.string.history_sort_date_listened
            HistorySortMode.TITLE -> Res.string.title
            HistorySortMode.ARTIST -> Res.string.artist
            HistorySortMode.PLAY_TIME -> Res.string.history_sort_listening_time
        },
    )
