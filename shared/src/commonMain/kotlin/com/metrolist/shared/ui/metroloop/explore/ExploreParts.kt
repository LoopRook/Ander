/*
 * MetroLoop (Metrolist fork), GPL-3.0.
 * T109: what the Mural and Slate Search pages share: the sizes, the texts, one cover with its name, the three covers that
 * change places on "Three more", and the round or square play button.
 */

package com.metrolist.shared.ui.metroloop.explore

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import com.metrolist.shared.generated.resources.Res
import com.metrolist.shared.generated.resources.metroloop_explore_all
import com.metrolist.shared.generated.resources.metroloop_explore_charts
import com.metrolist.shared.generated.resources.metroloop_explore_charts_fact
import com.metrolist.shared.generated.resources.metroloop_explore_new
import com.metrolist.shared.generated.resources.metroloop_explore_new_fact
import com.metrolist.shared.generated.resources.metroloop_explore_people
import com.metrolist.shared.generated.resources.metroloop_explore_people_fact
import com.metrolist.shared.generated.resources.metroloop_explore_picked
import com.metrolist.shared.generated.resources.metroloop_explore_picked_fact
import com.metrolist.shared.generated.resources.metroloop_explore_top
import com.metrolist.shared.generated.resources.metroloop_explore_you
import com.metrolist.shared.generated.resources.metroloop_explore_you_fact
import com.metrolist.shared.generated.resources.metroloop_homeb_new_play_album
import com.metrolist.shared.model.AlbumItem
import com.metrolist.shared.model.ArtistItem
import com.metrolist.shared.model.Chip
import com.metrolist.shared.model.PlaylistItem
import com.metrolist.shared.model.SongItem
import com.metrolist.shared.model.YTItem
import com.metrolist.shared.model.displayThumbnailUrl
import com.metrolist.shared.settings.HomeStyle
import com.metrolist.shared.ui.components.images.AsyncImage
import com.metrolist.shared.ui.icons.MetrolistIcons
import com.metrolist.shared.ui.metroloop.PressWaits
import com.metrolist.shared.ui.metroloop.home.HomeLook
import com.metrolist.shared.ui.metroloop.home.b.homeBPanel
import com.metrolist.shared.ui.metroloop.home.homeTitleSpacing
import com.metrolist.shared.ui.metroloop.movesWhileWaiting
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource

/** What the page asks the app to do. */
@Stable
class ExploreActions(
    val open: (YTItem) -> Unit,
    /** A long press: the app's own menu for the item. */
    val menu: (YTItem) -> Unit,
    val play: (YTItem) -> Unit,
    val loadMood: (Chip) -> Unit,
    val retry: () -> Unit,
)

/**
 * The page's sizes: [scale] turns a design unit (a 392 wide phone) into dp. Text that is already large ([big]) keeps its
 * size when the phone's text size goes up; everything else ([small]) grows with it.
 */
internal class ExploreScale(
    val scale: Float,
    val fontScale: Float,
    val family: FontFamily,
    val titleFamily: FontFamily,
    val style: HomeStyle,
) {
    fun dp(design: Float): Dp = (design * scale).dp

    fun big(design: Float): TextUnit = (design * scale / fontScale.coerceAtLeast(1f)).sp

    fun small(design: Float): TextUnit = (design * scale).sp

    /** How many design units [lines] of [design] high text need at the phone's text size. */
    fun text(design: Float): Float = design * fontScale.coerceAtLeast(1f)
}

internal val HomeLook.isSlate: Boolean get() = style == HomeStyle.HOME_B

private val PopEasing = CubicBezierEasing(0.2f, 1.5f, 0.4f, 1f)
private val TurnEasing = CubicBezierEasing(0.22f, 0.8f, 0.26f, 1f)
private const val POP_MS = 480
private const val TURN_MS = 420
private const val STAGGER_MS = 70L

@Composable
internal fun wayName(kind: WayKind): String =
    stringResource(
        when (kind) {
            WayKind.NEW -> Res.string.metroloop_explore_new
            WayKind.CHARTS -> Res.string.metroloop_explore_charts
            WayKind.YOU -> Res.string.metroloop_explore_you
            WayKind.PEOPLE -> Res.string.metroloop_explore_people
            WayKind.PICKED -> Res.string.metroloop_explore_picked
        },
    )

/** The one line under a way's name: a fact from what is really in it. */
@Composable
internal fun wayFact(way: Way): String =
    when (way.kind) {
        WayKind.NEW -> pluralStringResource(Res.plurals.metroloop_explore_new_fact, way.items.size, way.items.size)
        WayKind.CHARTS -> stringResource(Res.string.metroloop_explore_charts_fact, way.items.first().title)
        WayKind.YOU -> pluralStringResource(Res.plurals.metroloop_explore_you_fact, way.items.size, way.items.size)
        WayKind.PEOPLE -> stringResource(Res.string.metroloop_explore_people_fact)
        WayKind.PICKED -> stringResource(Res.string.metroloop_explore_picked_fact)
    }

/** The link to the full list: "All 154", or "Top 50" for the charts. */
@Composable
internal fun wayCount(way: Way): String =
    stringResource(if (way.kind == WayKind.CHARTS) Res.string.metroloop_explore_top else Res.string.metroloop_explore_all, way.items.size)

/** Who made it, as short as it can be said. */
internal fun exploreLine(item: YTItem): String =
    when (item) {
        is AlbumItem -> item.artists.joinToString { it.name }
        is SongItem -> item.artists.joinToString { it.name }
        is PlaylistItem -> item.author ?: item.songCount.orEmpty()
        is ArtistItem -> item.subscribers.orEmpty()
        else -> ""
    }

internal fun exploreShape(
    look: HomeLook,
    radius: Dp,
): Shape = if (look.isSlate) RectangleShape else RoundedCornerShape(radius)

@Composable
internal fun ExploreCover(
    url: String?,
    look: HomeLook,
    modifier: Modifier,
    shape: Shape = RectangleShape,
    /** A cover already in memory stands there at once, with no empty frame before it. */
    atOnce: Boolean = false,
) {
    AsyncImage(url = url, previewUrl = url.takeIf { atOnce }, modifier = modifier.clip(shape).background(look.floor))
}

@Composable
internal fun ExploreText(
    text: String,
    color: Color,
    size: TextUnit,
    sizes: ExploreScale,
    modifier: Modifier = Modifier,
    weight: FontWeight = FontWeight.Normal,
    tracking: Float = 0f,
    lineHeight: Float = 1.3f,
    maxLines: Int = 1,
    /** A title: the style's title typeface, and its share of [tracking]. */
    title: Boolean = false,
) {
    Text(
        text = text,
        modifier = modifier,
        maxLines = maxLines,
        overflow = TextOverflow.Ellipsis,
        style =
            TextStyle(
                color = color,
                fontFamily = if (title) sizes.titleFamily else sizes.family,
                fontWeight = weight,
                fontSize = size,
                letterSpacing = (if (title) homeTitleSpacing(sizes.style, tracking) else tracking).em,
                lineHeight = size * lineHeight,
            ),
    )
}

/** A cover with its name and maker under it. */
@Composable
internal fun ExploreCell(
    item: YTItem,
    look: HomeLook,
    ink: Color,
    inkSoft: Color,
    sizes: ExploreScale,
    actions: ExploreActions,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier
            .movesWhileWaiting(PressWaits.key == item.id, look.isSlate)
            // Round at the cover only: a round corner at the bottom would cut into the maker's name.
            .clip(
                if (look.isSlate) RectangleShape else RoundedCornerShape(topStart = sizes.dp(16f), topEnd = sizes.dp(16f)),
            ).combinedClickable(role = Role.Button, onLongClick = { actions.menu(item) }, onClick = { actions.open(item) }),
    ) {
        ExploreCover(
            item.displayThumbnailUrl,
            look,
            Modifier.fillMaxWidth().aspectRatio(1f),
            exploreShape(look, sizes.dp(16f)),
        )
        ExploreText(
            item.title,
            ink,
            sizes.small(14f),
            sizes,
            Modifier.padding(top = sizes.dp(7f)),
            weight = FontWeight.Bold,
        )
        ExploreText(exploreLine(item), inkSoft, sizes.small(12.5f), sizes)
    }
}

/** One thing in a full list. [rank] is its place in the charts. */
@Composable
internal fun ExploreRow(
    item: YTItem,
    rank: Int?,
    look: HomeLook,
    ink: Color,
    inkSoft: Color,
    sizes: ExploreScale,
    actions: ExploreActions,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier
            .fillMaxWidth()
            .heightIn(min = sizes.dp(68f))
            .combinedClickable(role = Role.Button, onLongClick = { actions.menu(item) }, onClick = { actions.open(item) }),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(sizes.dp(14f)),
    ) {
        if (rank != null) {
            ExploreText(
                rank.toString(),
                ink,
                sizes.big(if (rank < 100) 22f else 17f),
                sizes,
                Modifier.size(width = sizes.dp(32f), height = sizes.dp(30f)),
                weight = if (look.isSlate) FontWeight.Bold else FontWeight.ExtraBold,
                tracking = -0.05f,
                title = true,
            )
        }
        ExploreCover(
            item.displayThumbnailUrl,
            look,
            Modifier.movesWhileWaiting(PressWaits.key == item.id, look.isSlate).size(sizes.dp(52f)),
            exploreShape(look, sizes.dp(15f)),
        )
        Column(Modifier.weight(1f)) {
            ExploreText(item.title, ink, sizes.small(15.5f), sizes, weight = FontWeight.Bold)
            ExploreText(exploreLine(item), inkSoft, sizes.small(13f), sizes)
        }
    }
}

/** Three covers across; a change of [swaps] brings the next ones in one after the other, popping (Mural) or turning (Slate). */
@Composable
internal fun ThreeCovers(
    items: List<YTItem>,
    swaps: Int,
    look: HomeLook,
    ink: Color,
    inkSoft: Color,
    sizes: ExploreScale,
    animationsOn: Boolean,
    actions: ExploreActions,
    modifier: Modifier = Modifier,
) {
    val first = remember { swaps }
    Row(modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(sizes.dp(12f))) {
        items.forEachIndexed { index, item ->
            val shown = remember(swaps) { Animatable(if (swaps == first || !animationsOn) 1f else 0f) }
            LaunchedEffect(shown) {
                if (shown.value < 1f) {
                    delay(index * STAGGER_MS)
                    shown.animateTo(1f, if (look.isSlate) tween(TURN_MS, easing = TurnEasing) else tween(POP_MS, easing = PopEasing))
                }
            }
            ExploreCell(
                item,
                look,
                ink,
                inkSoft,
                sizes,
                actions,
                Modifier.weight(1f).graphicsLayer {
                    val part = shown.value
                    alpha = part.coerceIn(0f, 1f)
                    if (look.isSlate) {
                        rotationY = (1f - part) * 80f
                        cameraDistance = 12f * density
                    } else {
                        scaleX = 0.6f + part * 0.4f
                        scaleY = scaleX
                        rotationZ = (part - 1f) * 8f
                    }
                },
            )
        }
        repeat(3 - items.size) { Spacer(Modifier.weight(1f)) }
    }
}

/** A button of the page's own, at least 48 dp tall. */
@Composable
internal fun ExploreButton(
    onClick: () -> Unit,
    modifier: Modifier,
    content: @Composable RowScope.() -> Unit,
) {
    Row(
        modifier.heightIn(min = 48.dp).combinedClickable(role = Role.Button, onClick = onClick),
        verticalAlignment = Alignment.CenterVertically,
        content = content,
    )
}

/** The play button's own name in [PressWaits], as the item's cover can be pressed too. */
fun explorePlayKey(item: YTItem): String = "play:${item.id}"

/** Plays [item]: a white disc in Mural, the red square in Slate. It moves while the music is on the way. */
@Composable
internal fun ExplorePlay(
    item: YTItem,
    look: HomeLook,
    size: Dp,
    actions: ExploreActions,
    modifier: Modifier = Modifier,
) {
    val place = modifier.movesWhileWaiting(PressWaits.key == explorePlayKey(item), look.isSlate)
    val box =
        if (look.isSlate) {
            place.size(size).homeBPanel(look, fill = look.accent)
        } else {
            place.size(size).clip(CircleShape).background(Color.White)
        }
    Box(
        box.combinedClickable(role = Role.Button, onClick = { actions.play(item) }),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            MetrolistIcons.Filled.PlayArrow,
            contentDescription = stringResource(Res.string.metroloop_homeb_new_play_album, item.title),
            tint = if (look.isSlate) look.onAccent else Color(0xFF141416),
            modifier = Modifier.size(size * 0.54f),
        )
    }
}

/** What one side is doing on the other's account, so that it does not lead in its turn. */
private class StepFollow {
    var names = false

    /** How many moves of the card are under way: a new one starts before the one it takes over from has ended. */
    var cardMoves = 0
    val cards: Boolean get() = cardMoves > 0
}

/** Both sides at rest and apart this long means a follower was stopped half-way. */
private const val STEP_REST_MS = 120L

/**
 * T111: the moods' names and their cards are two scrollers showing one choice. The one being moved leads and the other follows;
 * should they come to rest apart, the card goes to the [chosen] name.
 */
@Composable
internal fun KeepMoodsInStep(
    names: LazyListState,
    cards: PagerState,
    chosen: () -> Int,
    animationsOn: Boolean,
) {
    val choice by rememberUpdatedState(chosen)
    val follow = remember(names, cards) { StepFollow() }
    LaunchedEffect(names, cards, animationsOn) {
        suspend fun cardTo(index: Int) {
            if (cards.currentPage == index && cards.currentPageOffsetFraction == 0f) return
            follow.cardMoves++
            try {
                if (animationsOn) cards.animateScrollToPage(index) else cards.scrollToPage(index)
            } finally {
                follow.cardMoves--
            }
        }
        launch {
            snapshotFlow { choice() }.collectLatest { index ->
                if (!follow.names && (follow.cards || !cards.isScrollInProgress)) cardTo(index)
            }
        }
        launch {
            snapshotFlow { cards.currentPage }.collectLatest { page ->
                if (follow.cards || (names.isScrollInProgress && !follow.names) || choice() == page) return@collectLatest
                follow.names = true
                try {
                    if (animationsOn) names.animateScrollToItem(page) else names.scrollToItem(page)
                } finally {
                    follow.names = false
                }
            }
        }
        launch {
            fun apart() = !names.isScrollInProgress && !cards.isScrollInProgress && choice() != cards.currentPage
            // Not collectLatest: the card's own way back ends "apart" and would stop itself at its first step.
            snapshotFlow { apart() }.collect {
                while (apart()) {
                    delay(STEP_REST_MS)
                    // On its own, so that a finger that stops the card does not end this watch.
                    if (apart()) launch { cardTo(choice()) }.join()
                }
            }
        }
    }
}
