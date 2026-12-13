/*
 * MetroLoop (Metrolist fork), GPL-3.0.
 * T76: "Your shows" in style B (Slate, mockup option B6): a slim list of floating panels, one per show with something
 * waiting (40 cover, name, one quiet line), then ONE caught-up panel with a chip for each of the other shows. A small
 * button beside the heading flips the order between New first and Time left. A panel opens the show's page.
 */

package com.metrolist.shared.ui.metroloop.home.b

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import com.metrolist.shared.generated.resources.Res
import com.metrolist.shared.generated.resources.metroloop_podcast_shows_heading
import com.metrolist.shared.generated.resources.metroloop_shows_caught_up
import com.metrolist.shared.generated.resources.metroloop_shows_sort_new
import com.metrolist.shared.generated.resources.metroloop_shows_sort_new_desc
import com.metrolist.shared.generated.resources.metroloop_shows_sort_time
import com.metrolist.shared.generated.resources.metroloop_shows_sort_time_desc
import com.metrolist.shared.model.displayThumbnailUrl
import com.metrolist.shared.settings.HomeShowsOrderB
import com.metrolist.shared.ui.components.images.AsyncImage
import com.metrolist.shared.ui.metroloop.home.HomeLook
import com.metrolist.shared.ui.metroloop.home.homeFontFamily
import com.metrolist.shared.ui.metroloop.home.podcasts.PodcastHomeState
import com.metrolist.shared.ui.metroloop.home.podcasts.ShowStatus
import com.metrolist.shared.ui.metroloop.home.podcasts.nextShowsOrder
import com.metrolist.shared.ui.metroloop.home.podcasts.showFactText
import com.metrolist.shared.ui.metroloop.home.podcasts.showStatuses
import com.metrolist.shared.ui.metroloop.home.podcasts.splitShows
import org.jetbrains.compose.resources.stringResource

private const val ROW_COVER = 40f
private const val ROW_PAD_START = 8f
private const val ROW_PAD_END = 14f
private const val ROW_GAP = 12f
private const val SORT_SIZE = 48f
private const val SORT_TOP = 27f
private val CoverShape = RoundedCornerShape(2.dp)
private val SoftInk = Color(0xCC141517)

/** The order button's label colour and background follow the look's ink. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PodcastShows(
    state: PodcastHomeState,
    look: HomeLook,
    metrics: HomeBMetrics,
    sectionTop: Float,
    sectionHeight: Float,
    scroll: () -> Float,
    order: HomeShowsOrderB,
    onOrder: (HomeShowsOrderB) -> Unit,
    actions: HomeBPodcastActions,
) {
    val statuses = remember(state) { showStatuses(state) }
    if (statuses.isEmpty()) return
    val split = remember(statuses, order) { splitShows(statuses, order) }
    val scenes = remember(statuses, sectionHeight) { showsScenesThatFit(podcastShowsScenes(statuses), sectionHeight) }
    val animationsOn = LocalHomeBAnimations.current
    Box(Modifier.fillMaxSize()) {
        PodcastHeading(stringResource(Res.string.metroloop_podcast_shows_heading), look, metrics, PODCAST_LIST_HEADING_TOP)
        SortButton(order, look, metrics) { onOrder(nextShowsOrder(order)) }
        scenes.forEach { scene ->
            Box(
                Modifier
                    .offset(y = metrics.dp(scene.top))
                    .fillMaxWidth()
                    .height(metrics.dp(scene.height))
                    .podcastSceneTilt(
                        sceneTop = sectionTop + scene.top,
                        sceneHeight = scene.height,
                        scroll = scroll,
                        animationsOn = animationsOn,
                        metrics = metrics,
                        tiltShare = if (scene is ShowsScene.Caught) SHOWS_FLAT_TILT_SHARE else 1f,
                    ),
            ) {
                when (scene) {
                    is ShowsScene.Rows -> {
                        for (i in 0 until scene.count) {
                            val status = split.waiting.getOrNull(scene.first + i) ?: continue
                            val place =
                                Place(
                                    SHOWS_PANEL_LEFT,
                                    SHOWS_FIRST_ROW_TOP + i * SHOWS_ROW_STEP,
                                    SHOWS_PANEL_WIDTH,
                                    SHOWS_ROW_HEIGHT,
                                    showsRowDepth(i),
                                )
                            ShowRow(status, place, scene.height / 2f, look, metrics) { actions.openShow(status.show.id) }
                        }
                    }

                    is ShowsScene.Caught -> {
                        CaughtPanel(split.caughtUp, look, metrics) { actions.openShow(it) }
                    }
                }
            }
        }
    }
}

/** One small button beside the heading: tap flips the order. Its icon and tiny label show the order now. */
@Composable
private fun SortButton(
    order: HomeShowsOrderB,
    look: HomeLook,
    metrics: HomeBMetrics,
    onClick: () -> Unit,
) {
    val label =
        stringResource(if (order == HomeShowsOrderB.NEW_FIRST) Res.string.metroloop_shows_sort_new else Res.string.metroloop_shows_sort_time)
    val description =
        stringResource(
            if (order == HomeShowsOrderB.NEW_FIRST) Res.string.metroloop_shows_sort_new_desc else Res.string.metroloop_shows_sort_time_desc,
        )
    val size = maxOf(48.dp, metrics.dp(SORT_SIZE))
    Box(
        Modifier
            .offset(x = metrics.dp(392f - 20f - SORT_SIZE), y = metrics.dp(SORT_TOP))
            .size(size)
            .clip(CoverShape)
            .background(look.ink.copy(alpha = 0.08f))
            .clickable(role = Role.Button, onClick = onClick)
            .clearAndSetSemantics {
                contentDescription = description
                role = Role.Button
            },
        contentAlignment = Alignment.Center,
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            SortGlyph(order, look.ink)
            Text(
                text = label,
                color = look.ink,
                fontFamily = homeFontFamily(),
                fontWeight = FontWeight.Bold,
                fontSize = 11.sp,
                maxLines = 1,
                modifier = Modifier.padding(top = 2.dp),
            )
        }
    }
}

/**
 * Three bars: New first draws them longest at the top (a list that starts with the most), Time left draws them shortest
 * at the top (least time first). The shape is the same bars read the other way up.
 */
@Composable
private fun SortGlyph(
    order: HomeShowsOrderB,
    color: Color,
) {
    Canvas(Modifier.size(width = 18.dp, height = 12.dp)) {
        val bar = size.height / 5f
        val lengths = if (order == HomeShowsOrderB.NEW_FIRST) listOf(1f, 0.68f, 0.36f) else listOf(0.36f, 0.68f, 1f)
        lengths.forEachIndexed { i, share ->
            drawRoundRect(
                color = color,
                topLeft = Offset(0f, i * 2f * bar),
                size = Size(size.width * share, bar),
                cornerRadius = CornerRadius(bar / 2f),
            )
        }
    }
}

@Composable
private fun ShowRow(
    status: ShowStatus,
    place: Place,
    originY: Float,
    look: HomeLook,
    metrics: HomeBMetrics,
    onOpen: () -> Unit,
) {
    val fact = showFactText(status)
    val shadow = homeBShadow(look)
    Row(
        Modifier
            .podcastDepth(place, originY, metrics)
            .zIndex(place.z)
            .homeBPanel(look)
            .clickable(role = Role.Button, onClick = onOpen)
            .padding(start = metrics.dp(ROW_PAD_START), end = metrics.dp(ROW_PAD_END)),
        horizontalArrangement = Arrangement.spacedBy(metrics.dp(ROW_GAP)),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        AsyncImage(
            url = status.show.displayThumbnailUrl,
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier =
                Modifier
                    .size(metrics.dp(ROW_COVER))
                    .shadow(8.dp, CoverShape, clip = false, ambientColor = shadow, spotColor = shadow)
                    .clip(CoverShape)
                    .clearAndSetSemantics {},
        )
        Column(Modifier.weight(1f)) {
            Text(
                text = status.show.title,
                color = PodcastInk,
                fontFamily = homeFontFamily(),
                fontWeight = FontWeight.Bold,
                fontSize = 15.sp,
                lineHeight = (15f * 1.15f).sp,
                letterSpacing = (-0.02).em,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = fact,
                color = SoftInk,
                fontFamily = homeFontFamily(),
                fontWeight = FontWeight.Medium,
                fontSize = 12.5.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(top = 2.dp),
            )
        }
    }
}

/** The one caught-up panel: flat (depth zero), as tall as its chips need, never split. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun CaughtPanel(
    caught: List<ShowStatus>,
    look: HomeLook,
    metrics: HomeBMetrics,
    onOpen: (String) -> Unit,
) {
    Column(
        Modifier
            .offset(x = metrics.dp(SHOWS_PANEL_LEFT), y = metrics.dp(SHOWS_CAUGHT_PANEL_TOP))
            .width(metrics.dp(SHOWS_PANEL_WIDTH))
            .homeBPanel(look)
            .padding(
                start = metrics.dp(SHOWS_CAUGHT_PAD_X),
                end = metrics.dp(SHOWS_CAUGHT_PAD_X),
                top = metrics.dp(SHOWS_CAUGHT_PAD_TOP),
                bottom = metrics.dp(SHOWS_CAUGHT_PAD_BOTTOM),
            ),
    ) {
        Text(
            text = stringResource(Res.string.metroloop_shows_caught_up),
            color = SoftInk,
            fontFamily = homeFontFamily(),
            fontWeight = FontWeight.Bold,
            fontSize = 12.5.sp,
            maxLines = 1,
            modifier = Modifier.padding(start = 2.dp, bottom = metrics.dp(SHOWS_CAUGHT_TITLE_GAP)).semantics { heading() },
        )
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(metrics.dp(SHOWS_CHIP_GAP)),
            verticalArrangement = Arrangement.spacedBy(metrics.dp(SHOWS_CHIP_GAP)),
        ) {
            caught.forEach { status -> CaughtChip(status, metrics) { onOpen(status.show.id) } }
        }
    }
}

@Composable
private fun CaughtChip(
    status: ShowStatus,
    metrics: HomeBMetrics,
    onOpen: () -> Unit,
) {
    Row(
        Modifier
            .heightIn(min = maxOf(48.dp, metrics.dp(SHOWS_CHIP_HEIGHT)))
            .clip(CoverShape)
            .background(PodcastInk.copy(alpha = 0.07f))
            .clickable(role = Role.Button, onClick = onOpen)
            .padding(start = metrics.dp(SHOWS_CHIP_PAD_START), end = metrics.dp(SHOWS_CHIP_PAD_END)),
        horizontalArrangement = Arrangement.spacedBy(metrics.dp(SHOWS_CHIP_COVER_GAP)),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        AsyncImage(
            url = status.show.displayThumbnailUrl,
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier.size(metrics.dp(SHOWS_CHIP_COVER)).clip(CoverShape).clearAndSetSemantics {},
        )
        Text(
            text = status.show.title,
            color = PodcastInk,
            fontFamily = homeFontFamily(),
            fontWeight = FontWeight.Bold,
            fontSize = 14.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f, fill = false),
        )
    }
}
