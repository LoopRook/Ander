/*
 * MetroLoop (Metrolist fork), GPL-3.0.
 * T109: the Search page before anything is typed, in Mural and Slate: the title, the search box, the ways in, the moods, and
 * the full list behind each of them.
 */

package com.metrolist.shared.ui.metroloop.explore

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil3.SingletonImageLoader
import coil3.compose.LocalPlatformContext
import coil3.request.CachePolicy
import coil3.request.ImageRequest
import coil3.size.Scale
import com.metrolist.shared.generated.resources.Res
import com.metrolist.shared.generated.resources.back
import com.metrolist.shared.generated.resources.metroloop_explore_box
import com.metrolist.shared.generated.resources.metroloop_explore_failed_title
import com.metrolist.shared.generated.resources.metroloop_explore_mood_for
import com.metrolist.shared.generated.resources.metroloop_explore_mood_heading
import com.metrolist.shared.generated.resources.metroloop_explore_number_one
import com.metrolist.shared.generated.resources.metroloop_explore_offline_line
import com.metrolist.shared.generated.resources.metroloop_home_empty_failed_line
import com.metrolist.shared.generated.resources.search
import com.metrolist.shared.generated.resources.voice_search
import com.metrolist.shared.model.YTItem
import com.metrolist.shared.model.displayThumbnailUrl
import com.metrolist.shared.ui.icons.MetrolistIcons
import com.metrolist.shared.ui.metroloop.PressWaits
import com.metrolist.shared.ui.metroloop.home.HomeEmptyNotice
import com.metrolist.shared.ui.metroloop.home.HomeEmptyNoticeView
import com.metrolist.shared.ui.metroloop.home.HomeLook
import com.metrolist.shared.ui.metroloop.home.b.homeBMetrics
import com.metrolist.shared.ui.metroloop.home.b.homeBPanel
import com.metrolist.shared.ui.metroloop.home.fadeUnderClock
import com.metrolist.shared.ui.metroloop.home.homeFontFamily
import com.metrolist.shared.ui.metroloop.home.scrolledPx
import com.metrolist.shared.ui.metroloop.library.LibraryIconButton
import com.metrolist.shared.ui.metroloop.library.libraryBackground
import com.metrolist.shared.ui.metroloop.library.librarySheet
import com.metrolist.shared.ui.metroloop.library.librarySide
import com.metrolist.shared.ui.metroloop.library.libraryTopPadding
import com.metrolist.shared.ui.metroloop.library.onSheet
import com.metrolist.shared.ui.metroloop.movesWhileWaiting
import org.jetbrains.compose.resources.stringResource
import kotlin.math.abs

private const val DESIGN_WIDTH = 392f
private const val SIDE = 20f
private const val LIST_FADE_MS = 220
private const val ACROSS = 3
private const val NEAR_MOODS = 2

/** What the page shows apart from the ways and moods themselves. */
@Immutable
data class ExploreStatus(
    val online: Boolean,
    val animationsOn: Boolean,
    /** The room the bottom bar and the mini player take. */
    val bottomInset: Dp,
)

/** The whole page: the ways in, or one full list over it. The caller closes the list on Back with [ExploreHolder.closeList]. */
@Composable
fun ExplorePage(
    state: ExploreState,
    picks: Map<String, MoodPicks>,
    look: HomeLook,
    status: ExploreStatus,
    actions: ExploreActions,
    modifier: Modifier = Modifier,
) {
    val family = homeFontFamily()
    val fontScale = LocalDensity.current.fontScale
    BoxWithConstraints(modifier.fillMaxSize().libraryBackground(look)) {
        val sizes = remember(maxWidth, fontScale, family) { ExploreScale(maxWidth.value / DESIGN_WIDTH, fontScale, family) }
        AnimatedContent(
            targetState = ExploreHolder.list,
            transitionSpec = {
                val spec = if (status.animationsOn) tween<Float>(LIST_FADE_MS) else snap()
                fadeIn(spec) togetherWith fadeOut(spec)
            },
            label = "exploreList",
        ) { list ->
            val content = list?.let { listContent(it, state, picks) }
            if (content == null) {
                WaysIn(state, picks, look, sizes, status, actions)
            } else {
                FullList(content, look, sizes, status, actions)
            }
        }
    }
}

@Composable
private fun WaysIn(
    state: ExploreState,
    picks: Map<String, MoodPicks>,
    look: HomeLook,
    sizes: ExploreScale,
    status: ExploreStatus,
    actions: ExploreActions,
) {
    val scroll = rememberScrollState(ExploreHolder.scrollValue)
    LaunchedEffect(scroll) { snapshotFlow { scroll.value }.collect { ExploreHolder.scrollValue = it } }
    Column(
        Modifier
            .fillMaxSize()
            .fadeUnderClock { scroll.value }
            .verticalScroll(scroll)
            .padding(top = libraryTopPadding(), bottom = status.bottomInset + sizes.dp(28f)),
    ) {
        PageTitle(stringResource(Res.string.search), look, sizes)
        SearchBox(look, sizes, actions)
        Spacer(Modifier.height(sizes.dp(22f)))
        when {
            state.ways.isNotEmpty() && look.isSlate -> {
                SlateWays(state.ways, look, sizes, status.animationsOn, actions)
            }

            state.ways.isNotEmpty() -> {
                MuralWays(state.ways, look, sizes, status.animationsOn, actions)
            }

            state.moods.isEmpty() && state.failed && !state.loading -> {
                HomeEmptyNoticeView(
                    if (status.online) HomeEmptyNotice.FAILED else HomeEmptyNotice.OFFLINE,
                    look,
                    sizes.scale,
                    Modifier.padding(top = sizes.dp(14f)),
                    onRetry = actions.retry,
                    title = if (status.online) stringResource(Res.string.metroloop_explore_failed_title) else null,
                    line =
                        stringResource(
                            if (status.online) Res.string.metroloop_home_empty_failed_line else Res.string.metroloop_explore_offline_line,
                        ),
                )
            }

            // Room for what is coming, so nothing jumps when it arrives.
            else -> {
                Spacer(Modifier.height(sizes.dp(if (look.isSlate) 416f else 329f)))
            }
        }
        if (state.moods.isNotEmpty()) {
            ExploreHeading(
                stringResource(Res.string.metroloop_explore_mood_heading),
                look,
                sizes,
                Modifier.padding(top = sizes.dp(if (look.isSlate) 30f else 34f), bottom = sizes.dp(if (look.isSlate) 8f else 0f)),
            )
            MoodCoversAhead(state, picks, look, sizes)
            // Other moods start afresh at the chosen one: a wheel left where it was would point at another name.
            key(state.moods) {
                if (look.isSlate) {
                    val metrics = remember(sizes) { homeBMetrics(sizes.scale * DESIGN_WIDTH) }
                    SlateMoods(state.moods, picks, look, sizes, metrics, status.animationsOn, actions)
                } else {
                    MuralMoods(state.moods, picks, look, sizes, status.animationsOn, actions)
                }
            }
        }
    }
}

/**
 * Fetches the card cover of every other mood that has been read, the nearest first and at the size the card shows it. Only
 * the near ones are kept in memory, as Mural's are as wide as the page; the rest wait on disk.
 */
@Composable
private fun MoodCoversAhead(
    state: ExploreState,
    picks: Map<String, MoodPicks>,
    look: HomeLook,
    sizes: ExploreScale,
) {
    val context = LocalPlatformContext.current
    val (width, height) =
        with(LocalDensity.current) {
            if (look.isSlate) {
                sizes.dp(150f).roundToPx() to sizes.dp(150f).roundToPx()
            } else {
                sizes.dp(DESIGN_WIDTH - 24f).roundToPx() to sizes.dp(260f).roundToPx()
            }
        }
    val asked = remember(width) { mutableMapOf<String, Boolean>() }
    val chosen = ExploreHolder.mood
    LaunchedEffect(state.moods, picks, width, chosen) {
        val at = state.moods.indexOfFirst { it.title == chosen }.coerceAtLeast(0)
        state.moods.withIndex().sortedBy { abs(it.index - at) }.forEach { (index, mood) ->
            // The card fetches its own.
            if (index == at) return@forEach
            val url = picks[mood.title]?.items?.firstOrNull()?.displayThumbnailUrl ?: return@forEach
            val near = abs(index - at) <= NEAR_MOODS
            if (asked[url] == true || asked[url] == near) return@forEach
            asked[url] = near
            SingletonImageLoader.get(context).enqueue(
                ImageRequest
                    .Builder(context)
                    .data(url)
                    .size(width, height)
                    .scale(Scale.FILL)
                    .memoryCachePolicy(if (near) CachePolicy.ENABLED else CachePolicy.READ_ONLY)
                    .listener(onError = { _, _ -> asked.remove(url) })
                    .build(),
            )
        }
    }
}

@Composable
private fun PageTitle(
    text: String,
    look: HomeLook,
    sizes: ExploreScale,
) {
    val slate = look.isSlate
    val size =
        when {
            text.length <= 9 -> if (slate) 52f else 66f
            text.length <= 13 -> if (slate) 48f else 52f
            else -> 42f
        }
    ExploreText(
        text,
        if (slate) look.ink else look.accent,
        sizes.big(size),
        sizes,
        Modifier
            .padding(start = sizes.dp(if (slate) 34f else 18f), end = sizes.dp(SIDE))
            .padding(top = sizes.dp(if (slate) 14f else 6f), bottom = sizes.dp(if (slate) 20f else 14f))
            .semantics { heading() },
        weight = if (slate) FontWeight.Bold else FontWeight.Black,
        tracking = if (slate) -0.05f else -0.06f,
        lineHeight = 1.05f,
        maxLines = 2,
    )
}

@Composable
internal fun ExploreHeading(
    text: String,
    look: HomeLook,
    sizes: ExploreScale,
    modifier: Modifier = Modifier,
) {
    val slate = look.isSlate
    ExploreText(
        text,
        look.ink,
        sizes.small(if (slate) 24f else 22f),
        sizes,
        modifier.padding(horizontal = sizes.dp(SIDE)).semantics { heading() },
        weight = if (slate) FontWeight.Bold else FontWeight.ExtraBold,
        tracking = if (slate) -0.04f else -0.02f,
        maxLines = 2,
    )
}

/** Looks like a field, but a tap opens the real one with the keyboard. */
@Composable
private fun SearchBox(
    look: HomeLook,
    sizes: ExploreScale,
    actions: ExploreActions,
) {
    val sheet = remember(look) { look.onSheet() }
    val hint = stringResource(Res.string.metroloop_explore_box)
    val label = stringResource(Res.string.search) + ", " + hint
    val box = Modifier.padding(horizontal = sizes.dp(SIDE)).fillMaxWidth().heightIn(min = sizes.dp(56f))
    Row(
        (if (look.isSlate) box.homeBPanel(look) else box.clip(CircleShape).background(look.panel))
            .clickable(role = Role.Button, onClick = actions.type)
            .semantics { contentDescription = label }
            .padding(start = sizes.dp(18f), end = sizes.dp(4f)),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(sizes.dp(12f)),
    ) {
        Icon(MetrolistIcons.Filled.Search, contentDescription = null, tint = sheet.inkSoft, modifier = Modifier.size(sizes.dp(24f)))
        ExploreText(hint, sheet.inkSoft, sizes.small(16f), sizes, Modifier.weight(1f).clearAndSetSemantics { })
        LibraryIconButton(
            icon = MetrolistIcons.Rounded.Mic,
            label = stringResource(Res.string.voice_search),
            tint = sheet.ink,
            onClick = actions.microphone,
        )
    }
}

/** Whether [list] has something to show; a list whose way or mood is gone is not on screen. */
fun canShow(
    list: ExploreList,
    state: ExploreState,
    picks: Map<String, MoodPicks>,
): Boolean =
    when (list) {
        is ExploreList.OfWay -> state.ways.any { it.kind == list.kind }
        is ExploreList.OfMood -> picks[list.mood]?.items?.isNotEmpty() == true
    }

/** What a full list draws: its lead on top, then the rest. */
private class ListContent(
    val key: Any,
    val title: String,
    val caption: String,
    val items: List<YTItem>,
    val ranked: Boolean,
)

@Composable
private fun listContent(
    list: ExploreList,
    state: ExploreState,
    picks: Map<String, MoodPicks>,
): ListContent? =
    when (list) {
        is ExploreList.OfWay -> {
            state.ways.firstOrNull { it.kind == list.kind }?.let { way ->
                val charts = way.kind == WayKind.CHARTS
                val caption = if (charts) stringResource(Res.string.metroloop_explore_number_one) else wayFact(way)
                ListContent(list, wayName(way.kind), caption, way.items, ranked = charts)
            }
        }

        is ExploreList.OfMood -> {
            picks[list.mood]?.items?.takeIf { it.isNotEmpty() }?.let { items ->
                ListContent(list, list.mood, stringResource(Res.string.metroloop_explore_mood_for, list.mood.lowercase()), items, false)
            }
        }
    }

@Composable
private fun FullList(
    content: ListContent,
    look: HomeLook,
    sizes: ExploreScale,
    status: ExploreStatus,
    actions: ExploreActions,
) {
    val state = rememberLazyListState()
    val slate = look.isSlate
    val sheet = remember(look) { if (slate) look.onSheet() else look }
    val rest = content.items.drop(1)
    val side = librarySide(look)
    val lead = content.items.first()
    // Slate lists on its white sheet, which starts at the first row; the head above it is one item.
    LazyColumn(
        state = state,
        modifier = Modifier.fillMaxSize().fadeUnderClock { state.scrolledPx() }.librarySheet(look, state, 1),
        contentPadding = PaddingValues(top = libraryTopPadding(), bottom = status.bottomInset + sizes.dp(36f)),
    ) {
        item(key = "head") {
            Column(Modifier.padding(bottom = sizes.dp(if (slate) 26f else 18f))) {
                LibraryIconButton(
                    icon = MetrolistIcons.AutoMirrored.Filled.ArrowBack,
                    label = stringResource(Res.string.back),
                    tint = look.ink,
                    onClick = ExploreHolder::closeList,
                    modifier = Modifier.padding(start = sizes.dp(8f)),
                )
                PageTitle(content.title, look, sizes)
                if (slate) {
                    SlateLead(lead, content.caption, look, sizes, actions)
                } else {
                    MuralLeadCard(lead, content.caption, look, sizes, height = 376f, titleSize = 36f, actions)
                }
            }
        }
        if (slate || content.ranked) {
            itemsIndexed(rest) { index, item ->
                ExploreRow(
                    item,
                    if (content.ranked) index + 2 else null,
                    look,
                    sheet.ink,
                    sheet.inkSoft,
                    sizes,
                    actions,
                    Modifier.padding(horizontal = side),
                )
            }
        } else {
            itemsIndexed(rest.chunked(ACROSS)) { _, row ->
                Row(
                    Modifier.fillMaxWidth().padding(horizontal = side).padding(bottom = sizes.dp(18f)),
                    horizontalArrangement = Arrangement.spacedBy(sizes.dp(12f)),
                ) {
                    row.forEach { ExploreCell(it, look, look.ink, look.inkSoft, sizes, actions, Modifier.weight(1f)) }
                    repeat(ACROSS - row.size) { Spacer(Modifier.weight(1f)) }
                }
            }
        }
    }
}

/** Slate's head of a full list: the cover, a white panel with its name over it, and the red play square. */
@Composable
private fun SlateLead(
    item: YTItem,
    caption: String,
    look: HomeLook,
    sizes: ExploreScale,
    actions: ExploreActions,
) {
    val sheet = remember(look) { look.onSheet() }
    Box(Modifier.fillMaxWidth().height(sizes.dp(300f))) {
        Box(
            Modifier
                .fillMaxSize()
                .clickable(role = Role.Button) { actions.open(item) }
                .semantics { contentDescription = "$caption: ${item.title}" },
        ) {
            Box(
                Modifier
                    .offset(x = sizes.dp(120f))
                    .movesWhileWaiting(PressWaits.key == item.id, slate = true)
                    .size(sizes.dp(250f))
                    .homeBPanel(look, highlight = false),
            ) {
                ExploreCover(item.displayThumbnailUrl, look, Modifier.fillMaxSize())
            }
            Column(
                Modifier
                    .offset(sizes.dp(16f), sizes.dp(150f))
                    .width(sizes.dp(196f))
                    .heightIn(min = sizes.dp(122f))
                    .homeBPanel(look)
                    .padding(horizontal = sizes.dp(16f), vertical = sizes.dp(15f)),
            ) {
                ExploreText(caption, sheet.inkSoft, sizes.small(12.5f), sizes)
                ExploreText(
                    item.title,
                    sheet.ink,
                    sizes.big(27f),
                    sizes,
                    Modifier.padding(top = sizes.dp(4f)),
                    weight = FontWeight.Bold,
                    tracking = -0.05f,
                    lineHeight = 1f,
                    maxLines = 2,
                )
                ExploreText(exploreLine(item), sheet.inkSoft, sizes.small(13f), sizes, Modifier.padding(top = sizes.dp(6f)))
            }
        }
        ExplorePlay(item, look, sizes.dp(96f), actions, Modifier.offset(sizes.dp(236f), sizes.dp(196f)))
    }
}
