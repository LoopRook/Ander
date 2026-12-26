/*
 * MetroLoop (Metrolist fork), GPL-3.0.
 * T109: the Slate side of the Search page: the ways in are overlapping panels, one of which grows in place, and the moods
 * stand on Your Mix's wheel of names beside a small stack of cover, panel and play button.
 */

package com.metrolist.shared.ui.metroloop.explore

import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import com.metrolist.shared.generated.resources.Res
import com.metrolist.shared.generated.resources.close
import com.metrolist.shared.generated.resources.metroloop_explore_closed
import com.metrolist.shared.generated.resources.metroloop_explore_mood_for
import com.metrolist.shared.generated.resources.metroloop_explore_three_more
import com.metrolist.shared.model.Chip
import com.metrolist.shared.model.YTItem
import com.metrolist.shared.model.displayThumbnailUrl
import com.metrolist.shared.ui.icons.MetrolistIcons
import com.metrolist.shared.ui.metroloop.home.HomeLook
import com.metrolist.shared.ui.metroloop.home.b.HomeBMetrics
import com.metrolist.shared.ui.metroloop.home.b.MixWheel
import com.metrolist.shared.ui.metroloop.home.b.WHEEL_HEIGHT
import com.metrolist.shared.ui.metroloop.home.b.WHEEL_ROW_HEIGHT
import com.metrolist.shared.ui.metroloop.home.b.homeBPanel
import com.metrolist.shared.ui.metroloop.home.b.nearestRow
import com.metrolist.shared.ui.metroloop.library.LibraryIconButton
import com.metrolist.shared.ui.metroloop.library.onSheet
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.stringResource

/** One panel's place and sizes in design units: its box, its name's size and left edge, and its picture's side. */
internal data class SlateSpot(
    val x: Float,
    val y: Float,
    val width: Float,
    val height: Float,
    val title: Float,
    val picture: Float,
    val z: Float,
    val inset: Float = 16f,
    /** The room the line under the name gets, so it stays clear of the picture. */
    val fact: Float = 150f,
    /** The room its name gets: less where the next panel lies over this one. */
    val name: Float = OPEN_WIDTH,
)

private const val OPEN_WIDTH = 360f
private const val OPEN_GAP = 18f
private const val CLOSED_SMALL = 128f

/** The side a closed panel's picture is laid out at; the drawing scales it, so it is never fetched for a size it grows out of. */
private const val PICTURE = 116f

/** How tall the open panel is: its name, three covers with two lines of text under each, and the buttons. */
internal fun slateOpenHeight(
    text: (Float) -> Float,
    button: Float = 48f,
): Float = 62f + 101f + text(45f) + 14f + button

/**
 * Where the [count] panels stand. Closed they overlap in the approved scene; with [open] chosen it takes the width of the
 * page and the others line up under it. [text] turns a height of text into what it needs at the phone's text size, so a
 * large size makes the panels taller, never the text cut.
 */
internal fun slateSpots(
    count: Int,
    open: Int?,
    /** A button's height: on a narrow phone 48 dp is more than 48 of the page's own units. */
    button: Float = 48f,
    text: (Float) -> Float,
): List<SlateSpot> {
    val extra = text(50f) - 50f
    if (open != null && open in 0 until count) {
        val tall = slateOpenHeight(text, button)
        val small = CLOSED_SMALL + extra
        val row =
            when (count - 1) {
                3 -> listOf(Triple(14f, 0f, 122f), Triple(133f, 8f, 122f), Triple(253f, -4f, 125f))
                2 -> listOf(Triple(14f, 0f, 180f), Triple(190f, 8f, 188f))
                else -> listOf(Triple(16f, 0f, OPEN_WIDTH))
            }
        var next = 0
        return List(count) { index ->
            if (index == open) {
                SlateSpot(16f, 0f, OPEN_WIDTH, tall, 34f, 0f, 5f)
            } else {
                val (x, down, width) = row[next++]
                SlateSpot(x, tall + OPEN_GAP + down, width, small, 19f, 50f, next.toFloat())
            }
        }
    }
    val second = 262f + extra
    val lead = SlateSpot(16f, 0f, 238f, 246f + extra, 40f, 116f, 3f)
    val dark = SlateSpot(236f, 34f, 142f, 196f + extra, 25f, 78f, 1f, inset = 30f, fact = 100f)
    return when (count) {
        0 -> {
            emptyList()
        }

        1 -> {
            listOf(SlateSpot(16f, 0f, OPEN_WIDTH, 196f + extra, 40f, 116f, 1f, fact = 200f))
        }

        2 -> {
            listOf(lead, dark)
        }

        3 -> {
            listOf(lead, dark, SlateSpot(14f, second, 364f, 142f + extra, 27f, 104f, 2f, fact = 200f))
        }

        else -> {
            listOf(
                lead,
                dark,
                SlateSpot(14f, second, 172f, 142f + extra, 25f, 62f, 2f, fact = 90f, name = 138f),
                SlateSpot(174f, second - 30f, 206f, 150f + extra, 27f, 74f, 4f, fact = 110f),
            )
        }
    }
}

private val MoveEasing = CubicBezierEasing(0.22f, 0.8f, 0.26f, 1f)
private const val MOVE_MS = 450

private fun move(animationsOn: Boolean): FiniteAnimationSpec<Float> = if (animationsOn) tween(MOVE_MS, easing = MoveEasing) else snap()

/** The ways in as one overlapping scene. The second panel is the dark one. */
@Composable
internal fun SlateWays(
    ways: List<Way>,
    look: HomeLook,
    sizes: ExploreScale,
    animationsOn: Boolean,
    actions: ExploreActions,
) {
    val shown = ways.take(4)
    val open = shown.indexOfFirst { it.kind == ExploreHolder.open }.takeIf { it >= 0 }
    val spots = remember(shown.size, open, sizes) { slateSpots(shown.size, open, maxOf(48f, 48f / sizes.scale), sizes::text) }
    val height by animateFloatAsState(spots.maxOfOrNull { it.y + it.height } ?: 0f, move(animationsOn), label = "slateScene")
    Box(Modifier.fillMaxWidth().height(sizes.dp(height))) {
        shown.forEachIndexed { index, way ->
            SlatePanel(
                way,
                spots[index],
                dark = index == 1,
                open = index == open,
                anyOpen = open != null,
                look,
                sizes,
                animationsOn,
                actions,
            )
        }
    }
}

@Composable
private fun SlatePanel(
    way: Way,
    spot: SlateSpot,
    dark: Boolean,
    open: Boolean,
    anyOpen: Boolean,
    look: HomeLook,
    sizes: ExploreScale,
    animationsOn: Boolean,
    actions: ExploreActions,
) {
    val spec = move(animationsOn)
    val x by animateFloatAsState(spot.x, spec, label = "x")
    val y by animateFloatAsState(spot.y, spec, label = "y")
    val width by animateFloatAsState(spot.width, spec, label = "width")
    val height by animateFloatAsState(spot.height, spec, label = "height")
    val title by animateFloatAsState(spot.title, spec, label = "title")
    val picture by animateFloatAsState(if (open) 0f else spot.picture, spec, label = "picture")
    val inside by animateFloatAsState(if (open) 1f else 0f, spec, label = "inside")
    val panel = remember(look, dark) { if (dark) look.copy(panel = look.panelDark).onSheet() else look.onSheet() }
    val name = wayName(way.kind)
    val fact = wayFact(way)
    val closedText = stringResource(Res.string.metroloop_explore_closed)
    Box(
        Modifier
            .zIndex(spot.z)
            .offset(sizes.dp(x), sizes.dp(y))
            .size(sizes.dp(width), sizes.dp(height))
            .homeBPanel(look, dark = dark)
            .clipToBounds()
            .then(
                if (open) {
                    Modifier
                } else {
                    Modifier
                        .clickable(role = Role.Button) { ExploreHolder.open = way.kind }
                        .semantics(mergeDescendants = true) {
                            contentDescription = "$name, $fact"
                            stateDescription = closedText
                        }
                },
            ),
    ) {
        if (inside < 1f) {
            val layoutDirection = LocalLayoutDirection.current
            ExploreCover(
                way.items.first().displayThumbnailUrl,
                look,
                Modifier.align(Alignment.BottomEnd).size(sizes.dp(PICTURE)).graphicsLayer {
                    alpha = 1f - inside
                    scaleX = picture / PICTURE
                    scaleY = scaleX
                    // The end corner, which is the left one in a language written from right to left.
                    transformOrigin = TransformOrigin(if (layoutDirection == LayoutDirection.Rtl) 0f else 1f, 1f)
                },
            )
        }
        Column(Modifier.padding(start = sizes.dp(spot.inset), top = sizes.dp(15f), end = sizes.dp(if (open) 52f else 8f))) {
            ExploreText(
                name,
                panel.ink,
                sizes.big(title),
                sizes,
                Modifier.widthIn(max = sizes.dp(spot.name)),
                weight = FontWeight.Bold,
                tracking = -0.05f,
                title = true,
                lineHeight = 1f,
                maxLines = if (open) 1 else 2,
            )
            if (!anyOpen) {
                ExploreText(
                    fact,
                    panel.inkSoft,
                    sizes.small(13f),
                    sizes,
                    Modifier.padding(top = sizes.dp(6f)).widthIn(max = sizes.dp(spot.fact)),
                    lineHeight = 1.3f,
                    maxLines = 3,
                )
            }
        }
        if (open) {
            SlateOpen(way, panel, look, dark, sizes, animationsOn, actions, Modifier.graphicsLayer { alpha = inside })
            LibraryIconButton(
                icon = MetrolistIcons.Filled.Close,
                label = stringResource(Res.string.close),
                tint = panel.ink,
                onClick = { ExploreHolder.open = null },
                modifier = Modifier.align(Alignment.TopEnd).padding(top = 2.dp, end = 2.dp),
            )
        }
    }
}

@Composable
private fun SlateOpen(
    way: Way,
    panel: HomeLook,
    look: HomeLook,
    dark: Boolean,
    sizes: ExploreScale,
    animationsOn: Boolean,
    actions: ExploreActions,
    modifier: Modifier,
) {
    val swaps = ExploreHolder.swaps[way.kind] ?: 0
    Column(
        // Laid out at its full width from the start: the panel uncovers it while it grows, and the covers are fetched once, at
        // the size they end up.
        modifier
            .wrapContentSize(Alignment.TopStart, unbounded = true)
            .width(sizes.dp(OPEN_WIDTH))
            .padding(start = sizes.dp(16f), end = sizes.dp(16f), top = sizes.dp(62f)),
    ) {
        ThreeCovers(
            threeOf(way.items, swaps, skipLead = false),
            swaps,
            look,
            panel.ink,
            panel.inkSoft,
            sizes,
            animationsOn,
            actions,
        )
        Row(
            Modifier.fillMaxWidth().padding(top = sizes.dp(10f)),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            // The button is the panel's opposite: dark on the white panel, white on the dark one.
            val button = remember(look, dark) { if (dark) look.onSheet() else look.copy(panel = look.panelDark).onSheet() }
            ExploreButton(
                onClick = { ExploreHolder.swaps[way.kind] = swaps + 1 },
                modifier = Modifier.weight(1f, fill = false).homeBPanel(look, dark = !dark, highlight = false),
            ) {
                Icon(
                    MetrolistIcons.Filled.Shuffle,
                    contentDescription = null,
                    tint = button.ink,
                    modifier = Modifier.padding(start = sizes.dp(14f), end = sizes.dp(8f)).size(sizes.dp(22f)),
                )
                ExploreText(
                    stringResource(Res.string.metroloop_explore_three_more),
                    button.ink,
                    sizes.small(15f),
                    sizes,
                    Modifier.padding(end = sizes.dp(18f)),
                    weight = FontWeight.Bold,
                )
            }
            ExploreButton(onClick = { ExploreHolder.show(ExploreList.OfWay(way.kind)) }, modifier = Modifier) {
                ExploreText(
                    wayCount(way),
                    panel.ink,
                    sizes.small(15f),
                    sizes,
                    Modifier.padding(horizontal = sizes.dp(4f)),
                    weight = FontWeight.Medium,
                )
                Icon(
                    MetrolistIcons.AutoMirrored.Filled.KeyboardArrowRight,
                    contentDescription = null,
                    tint = panel.ink,
                    modifier = Modifier.size(sizes.dp(20f)),
                )
            }
        }
    }
}

private const val MOOD_WHEEL_WIDTH = 196f
private const val MOOD_WHEEL_PAD = 22f
private const val MOOD_WHEEL_SP = 33f
private const val MARK_HEIGHT = 36f

/** The stack beside the wheel, and the room left and right of it that its shadows need while it slides. */
private const val STACK_WIDTH = 178f
private const val STACK_HEIGHT = 212f
private const val STACK_START = 14f
private const val STACK_END = 20f

/** The moods on a wheel of names, with the chosen one's first playlist beside it. */
@Composable
internal fun SlateMoods(
    moods: List<Chip>,
    picks: Map<String, MoodPicks>,
    look: HomeLook,
    sizes: ExploreScale,
    metrics: HomeBMetrics,
    animationsOn: Boolean,
    actions: ExploreActions,
) {
    val start = remember(moods) { moods.indexOfFirst { it.title == ExploreHolder.mood }.coerceAtLeast(0) }
    val state = rememberLazyListState(start)
    val scope = rememberCoroutineScope()
    val rowPx = with(LocalDensity.current) { metrics.dp(WHEEL_ROW_HEIGHT).toPx() }
    val cards = rememberPagerState(start) { moods.size }
    KeepMoodsInStep(state, cards, { state.nearestRow(rowPx, moods.size) }, animationsOn)
    Box(Modifier.fillMaxWidth().height(sizes.dp(226f))) {
        // T111: the stack swipes sideways to the next mood, and the wheel turns along. It lies under the wheel, whose edge it overlaps,
        // so the wheel keeps its own taps and turns.
        HorizontalPager(
            state = cards,
            contentPadding = PaddingValues(start = sizes.dp(STACK_START), end = sizes.dp(STACK_END)),
            pageSpacing = sizes.dp(STACK_START + STACK_END),
            beyondViewportPageCount = 1,
            key = { page -> moods[page].title },
            modifier = Modifier.align(Alignment.TopEnd).size(sizes.dp(STACK_START + STACK_WIDTH + STACK_END), sizes.dp(STACK_HEIGHT)),
        ) { page ->
            val mood = moods[page]
            SlateMoodStack(
                mood,
                picks[mood.title]?.items?.firstOrNull(),
                look,
                sizes,
                actions,
                Modifier
                    // Gone before it reaches the names, so their edge never cuts it.
                    .graphicsLayer { alpha = (1f + 2.5f * cards.getOffsetDistanceInPages(page)).coerceIn(0f, 1f) }
                    .then(if (page == cards.currentPage) Modifier else Modifier.clearAndSetSemantics { }),
            )
        }
        MixWheel(
            names = remember(moods) { moods.map { it.title } },
            look = look,
            metrics = metrics,
            state = state,
            onNearest = {},
            onSettled = { index ->
                ExploreHolder.mood = moods[index].title
                actions.loadMood(moods[index])
            },
            onTap = { index -> scope.launch { if (animationsOn) state.animateScrollToItem(index) else state.scrollToItem(index) } },
            width = MOOD_WHEEL_WIDTH,
            pad = MOOD_WHEEL_PAD,
            maxSp = MOOD_WHEEL_SP,
        )
        Box(
            Modifier
                .offset(sizes.dp(12f), sizes.dp((WHEEL_HEIGHT - MARK_HEIGHT) / 2))
                .size(sizes.dp(5f), sizes.dp(MARK_HEIGHT))
                .background(look.accent),
        )
    }
}

/** A mood's first playlist: its cover, its name on a panel lying over the corner, and the play button. */
@Composable
private fun SlateMoodStack(
    mood: Chip,
    item: YTItem?,
    look: HomeLook,
    sizes: ExploreScale,
    actions: ExploreActions,
    modifier: Modifier = Modifier,
) {
    val caption = stringResource(Res.string.metroloop_explore_mood_for, mood.title)
    Box(modifier.size(sizes.dp(STACK_WIDTH), sizes.dp(STACK_HEIGHT))) {
        Box(
            Modifier
                .fillMaxSize()
                .clickable(enabled = item != null, role = Role.Button) { ExploreHolder.show(ExploreList.OfMood(mood.title)) }
                .semantics { contentDescription = item?.let { "$caption: ${it.title}" } ?: caption },
        ) {
            Box(Modifier.align(Alignment.TopEnd).size(sizes.dp(150f)).homeBPanel(look, highlight = false)) {
                if (item != null) ExploreCover(item.displayThumbnailUrl, look, Modifier.fillMaxSize(), atOnce = true)
            }
            if (item != null) {
                val panel = remember(look) { look.onSheet() }
                Column(
                    Modifier
                        .offset(y = sizes.dp(92f))
                        .width(sizes.dp(150f))
                        .height(sizes.dp(108f))
                        .homeBPanel(look)
                        .padding(horizontal = sizes.dp(14f), vertical = sizes.dp(13f)),
                ) {
                    ExploreText(
                        item.title,
                        panel.ink,
                        sizes.big(20f),
                        sizes,
                        weight = FontWeight.Bold,
                        tracking = -0.05f,
                        lineHeight = 1f,
                        maxLines = 2,
                    )
                    ExploreText(
                        exploreLine(item),
                        panel.inkSoft,
                        sizes.small(12.5f),
                        sizes,
                        Modifier.padding(top = sizes.dp(6f)).widthIn(max = sizes.dp(102f)),
                    )
                }
            }
        }
        if (item != null) {
            // Below the title's second line, over the panel's corner.
            ExplorePlay(item, look, sizes.dp(62f).coerceAtLeast(48.dp), actions, Modifier.offset(sizes.dp(122f), sizes.dp(148f)))
        }
    }
}
