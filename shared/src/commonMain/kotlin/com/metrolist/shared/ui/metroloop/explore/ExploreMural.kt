/*
 * MetroLoop (Metrolist fork), GPL-3.0.
 * T109: the Mural side of the Search page: each way in is a band in its lead cover's colour that opens in place, and the
 * moods are giant words that slide past over one big picture card.
 */

package com.metrolist.shared.ui.metroloop.explore

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.snapping.SnapPosition
import androidx.compose.foundation.gestures.snapping.rememberSnapFlingBehavior
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.metrolist.shared.generated.resources.Res
import com.metrolist.shared.generated.resources.metroloop_explore_closed
import com.metrolist.shared.generated.resources.metroloop_explore_mood_for
import com.metrolist.shared.generated.resources.metroloop_explore_open
import com.metrolist.shared.generated.resources.metroloop_explore_three_more
import com.metrolist.shared.model.Chip
import com.metrolist.shared.model.YTItem
import com.metrolist.shared.model.displayThumbnailUrl
import com.metrolist.shared.ui.icons.MetrolistIcons
import com.metrolist.shared.ui.metroloop.home.HomeLook
import com.metrolist.shared.ui.metroloop.home.a.podcastAWash
import com.metrolist.shared.ui.metroloop.home.b.rememberCoverColour
import com.metrolist.shared.ui.metroloop.home.softInk
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.stringResource
import kotlin.math.abs

private val SIDE = 20f
private const val CARD_SIDE = 12f
private const val OPEN_MS = 500
private val OpenEasing = CubicBezierEasing(0.2f, 1f, 0.3f, 1f)
private val PlusEasing = CubicBezierEasing(0.2f, 1.2f, 0.35f, 1f)
private const val WORD_GAP = 26f
private const val WORD_FADED = 0.5f
private const val FADE_MS = 300

/** The ways in as bands, one open at most. */
@Composable
internal fun MuralWays(
    ways: List<Way>,
    look: HomeLook,
    sizes: ExploreScale,
    animationsOn: Boolean,
    actions: ExploreActions,
) {
    Column(verticalArrangement = Arrangement.spacedBy(sizes.dp(3f))) {
        ways.forEach { way -> MuralBand(way, look, sizes, animationsOn, actions) }
    }
}

@Composable
private fun MuralBand(
    way: Way,
    look: HomeLook,
    sizes: ExploreScale,
    animationsOn: Boolean,
    actions: ExploreActions,
) {
    val open = ExploreHolder.open == way.kind
    val cover = way.items.first().displayThumbnailUrl
    val wash = podcastAWash(rememberCoverColour(cover, look.panel), look)
    // Readable on this band's own tint, not only on the page.
    val soft = remember(look, wash) { softInk(look.ink, wash) }
    val turn by animateFloatAsState(
        if (open) 45f else 0f,
        if (animationsOn) tween(OPEN_MS, easing = PlusEasing) else snap(),
        label = "exploreBand",
    )
    val openText = stringResource(if (open) Res.string.metroloop_explore_open else Res.string.metroloop_explore_closed)
    Column(Modifier.fillMaxWidth().background(wash)) {
        Row(
            Modifier
                .fillMaxWidth()
                .heightIn(min = sizes.dp(80f))
                .clickable(role = Role.Button) { ExploreHolder.open = if (open) null else way.kind }
                .semantics(mergeDescendants = true) { stateDescription = openText }
                .padding(horizontal = sizes.dp(SIDE), vertical = sizes.dp(8f)),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(sizes.dp(14f)),
        ) {
            ExploreCover(cover, look, Modifier.size(sizes.dp(54f)), RoundedCornerShape(sizes.dp(20f)))
            Column(Modifier.weight(1f)) {
                ExploreText(
                    wayName(way.kind),
                    look.ink,
                    sizes.small(22f),
                    sizes,
                    weight = FontWeight.ExtraBold,
                    tracking = -0.03f,
                    title = true,
                    lineHeight = 1.23f,
                )
                ExploreText(wayFact(way), soft, sizes.small(14.5f), sizes, lineHeight = 1.38f)
            }
            Icon(
                MetrolistIcons.Filled.Add,
                contentDescription = null,
                tint = look.ink,
                modifier = Modifier.size(sizes.dp(26f)).graphicsLayer { rotationZ = turn },
            )
        }
        AnimatedVisibility(
            visible = open,
            enter = expandVertically(if (animationsOn) tween(OPEN_MS, easing = OpenEasing) else snap()),
            exit = shrinkVertically(if (animationsOn) tween(OPEN_MS, easing = OpenEasing) else snap()),
        ) {
            val swaps = ExploreHolder.swaps[way.kind] ?: 0
            Column(Modifier.fillMaxWidth().padding(horizontal = sizes.dp(SIDE))) {
                // The lead is already on the band, so the first three start after it.
                ThreeCovers(
                    threeOf(way.items, swaps, skipLead = true),
                    swaps,
                    look,
                    look.ink,
                    soft,
                    sizes,
                    animationsOn,
                    actions,
                    Modifier.padding(top = sizes.dp(4f)),
                )
                Row(
                    Modifier.fillMaxWidth().padding(top = sizes.dp(12f), bottom = sizes.dp(14f)),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    ExploreButton(
                        onClick = { ExploreHolder.swaps[way.kind] = swaps + 1 },
                        modifier = Modifier.weight(1f, fill = false).clip(CircleShape).background(look.ink),
                    ) {
                        Icon(
                            MetrolistIcons.Filled.Shuffle,
                            contentDescription = null,
                            tint = look.background,
                            modifier = Modifier.padding(start = sizes.dp(16f), end = sizes.dp(8f)).size(sizes.dp(22f)),
                        )
                        ExploreText(
                            stringResource(Res.string.metroloop_explore_three_more),
                            look.background,
                            sizes.small(15f),
                            sizes,
                            Modifier.padding(end = sizes.dp(20f)),
                            weight = FontWeight.Bold,
                        )
                    }
                    ExploreButton(onClick = { ExploreHolder.show(ExploreList.OfWay(way.kind)) }, modifier = Modifier) {
                        ExploreText(wayCount(way), look.ink, sizes.small(15f), sizes, weight = FontWeight.Bold)
                        Icon(
                            MetrolistIcons.AutoMirrored.Filled.KeyboardArrowRight,
                            contentDescription = null,
                            tint = look.ink,
                            modifier = Modifier.padding(start = sizes.dp(4f)).size(sizes.dp(22f)),
                        )
                    }
                }
            }
        }
    }
}

/** The row item whose left edge stands nearest the page's side. */
private fun LazyListState.leftmost(): Int = layoutInfo.visibleItemsInfo.minByOrNull { abs(it.offset) }?.index ?: firstVisibleItemIndex

/** Giant words that slide sideways; the one at the left is chosen, and the card under them shows its first playlist. */
@Composable
internal fun MuralMoods(
    moods: List<Chip>,
    picks: Map<String, MoodPicks>,
    look: HomeLook,
    sizes: ExploreScale,
    animationsOn: Boolean,
    actions: ExploreActions,
    size: MuralMoodSizes = MuralMoodSizes(), // MetroLoop: T138 smaller sideways
) {
    val start = remember(moods) { moods.indexOfFirst { it.title == ExploreHolder.mood }.coerceAtLeast(0) }
    val state = rememberLazyListState(start)
    val scope = rememberCoroutineScope()
    val chosen by remember(state, moods) { derivedStateOf { state.leftmost().coerceIn(moods.indices) } }
    LaunchedEffect(state, moods) {
        snapshotFlow { chosen to state.isScrollInProgress }.filter { !it.second }.collect { (index, _) ->
            ExploreHolder.mood = moods[index].title
            actions.loadMood(moods[index])
        }
    }
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val end: Dp = (maxWidth - sizes.dp(SIDE + 60f)).coerceAtLeast(0.dp)
        LazyRow(
            state = state,
            contentPadding = PaddingValues(start = sizes.dp(SIDE), end = end),
            horizontalArrangement = Arrangement.spacedBy(sizes.dp(WORD_GAP)),
            flingBehavior = rememberSnapFlingBehavior(state, SnapPosition.Start),
        ) {
            itemsIndexed(moods, key = { _, mood -> mood.title }) { index, mood ->
                val shown by animateFloatAsState(
                    if (index == chosen) 1f else WORD_FADED,
                    if (animationsOn) tween(FADE_MS) else snap(),
                    label = "exploreWord",
                )
                Box(
                    Modifier
                        .heightIn(min = sizes.dp(size.row))
                        .semantics(mergeDescendants = true) { selected = index == chosen }
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                            role = Role.Tab,
                        ) { scope.launch { if (animationsOn) state.animateScrollToItem(index) else state.scrollToItem(index) } },
                    contentAlignment = Alignment.Center,
                ) {
                    ExploreText(
                        mood.title.lowercase(),
                        look.ink,
                        sizes.big(size.word),
                        sizes,
                        Modifier.graphicsLayer { alpha = shown },
                        tracking = -0.07f,
                        lineHeight = 1.13f,
                    )
                }
            }
        }
    }
    // T111: the card swipes to the next mood too, as Home's three for today do.
    val cards = rememberPagerState(start) { moods.size }
    KeepMoodsInStep(state, cards, { chosen }, animationsOn)
    HorizontalPager(
        state = cards,
        contentPadding = PaddingValues(horizontal = sizes.dp(CARD_SIDE)),
        pageSpacing = sizes.dp(CARD_SIDE),
        beyondViewportPageCount = 1,
        key = { page -> moods[page].title },
        modifier = Modifier.padding(top = sizes.dp(6f)).fillMaxWidth(),
    ) { page ->
        val mood = moods[page]
        MuralLeadCard(
            item = picks[mood.title]?.items?.firstOrNull(),
            caption = stringResource(Res.string.metroloop_explore_mood_for, mood.title.lowercase()),
            look = look,
            sizes = sizes,
            height = size.card,
            titleSize = size.title,
            actions = actions,
            modifier = if (page == cards.currentPage) Modifier else Modifier.clearAndSetSemantics { },
            side = 0f,
            onClick = { ExploreHolder.show(ExploreList.OfMood(mood.title)) },
        )
    }
}

/** One big picture with its name on it and a play button: the moods' card, and the head of every full list. */
@Composable
internal fun MuralLeadCard(
    item: YTItem?,
    caption: String,
    look: HomeLook,
    sizes: ExploreScale,
    height: Float,
    titleSize: Float,
    actions: ExploreActions,
    modifier: Modifier = Modifier,
    side: Float = CARD_SIDE,
    onClick: (() -> Unit)? = null,
) {
    val label = item?.let { "$caption: ${it.title}" } ?: caption
    Box(
        modifier
            .padding(horizontal = sizes.dp(side))
            .fillMaxWidth()
            .height(sizes.dp(height))
            .clip(RoundedCornerShape(sizes.dp(32f)))
            .background(look.panelDark)
            .clickable(enabled = item != null, role = Role.Button) { if (onClick != null) onClick() else item?.let(actions.open) }
            .semantics { contentDescription = label },
    ) {
        if (item != null) ExploreCover(item.displayThumbnailUrl, look, Modifier.fillMaxSize(), atOnce = true)
        Box(
            Modifier
                .fillMaxSize()
                .background(Brush.verticalGradient(0.35f to Color.Transparent, 0.87f to Color(0xE0000000), 1f to Color(0xE0000000))),
        )
        Row(
            Modifier
                .align(Alignment.BottomStart)
                .fillMaxWidth()
                .padding(start = sizes.dp(22f), end = sizes.dp(22f), bottom = sizes.dp(24f)),
            verticalAlignment = Alignment.Bottom,
            horizontalArrangement = Arrangement.spacedBy(sizes.dp(12f)),
        ) {
            Column(Modifier.weight(1f)) {
                ExploreText(caption, Color.White, sizes.small(13.5f), sizes)
                if (item != null) {
                    ExploreText(
                        item.title,
                        Color.White,
                        sizes.big(titleSize),
                        sizes,
                        Modifier.padding(top = sizes.dp(5f), bottom = sizes.dp(5f)),
                        weight = FontWeight.Black,
                        tracking = -0.05f,
                        title = true,
                        lineHeight = 1f,
                        maxLines = 3,
                    )
                    ExploreText(exploreLine(item), Color.White, sizes.small(14.5f), sizes)
                }
            }
            if (item != null) ExplorePlay(item, look, sizes.dp(62f).coerceAtLeast(48.dp), actions)
        }
    }
}
