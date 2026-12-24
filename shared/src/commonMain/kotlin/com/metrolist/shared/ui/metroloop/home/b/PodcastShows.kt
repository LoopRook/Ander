/*
 * MetroLoop (Metrolist fork), GPL-3.0.
 * T76/T80: "Your shows" in style B (Slate, round 19 option 3): shows with new episodes are floating panels under the day of
 * the month (at most three days), then the part-played panels, then ONE flat chip panel under a small "Library" title. Each
 * waiting panel has a play button; the panel itself opens the show. A part-played panel swipes away to mark it played. An
 * icon beside the heading (a calendar or a clock) flips the order. Every size comes from PodcastShowsLayout.kt.
 */

package com.metrolist.shared.ui.metroloop.home.b

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import com.metrolist.shared.generated.resources.Res
import com.metrolist.shared.generated.resources.metroloop_podcast_play
import com.metrolist.shared.generated.resources.metroloop_podcast_popular_heading
import com.metrolist.shared.generated.resources.metroloop_podcast_shows_heading
import com.metrolist.shared.generated.resources.metroloop_shows_chip_new_desc
import com.metrolist.shared.generated.resources.metroloop_shows_library
import com.metrolist.shared.generated.resources.metroloop_shows_nothing_new
import com.metrolist.shared.generated.resources.metroloop_shows_part_played
import com.metrolist.shared.generated.resources.metroloop_shows_row_day_desc
import com.metrolist.shared.generated.resources.metroloop_shows_row_desc
import com.metrolist.shared.model.PodcastItem
import com.metrolist.shared.model.displayThumbnailUrl
import com.metrolist.shared.settings.HomeShowsOrderB
import com.metrolist.shared.ui.components.images.AsyncImage
import com.metrolist.shared.ui.icons.MetrolistIcons
import com.metrolist.shared.ui.metroloop.home.HomeLook
import com.metrolist.shared.ui.metroloop.home.homeFontFamily
import com.metrolist.shared.ui.metroloop.home.podcasts.PlayedSwipeHolder
import com.metrolist.shared.ui.metroloop.home.podcasts.PodcastHomeState
import com.metrolist.shared.ui.metroloop.home.podcasts.SHOWS_CHIP_COLUMNS
import com.metrolist.shared.ui.metroloop.home.podcasts.ShowChip
import com.metrolist.shared.ui.metroloop.home.podcasts.ShowStatus
import com.metrolist.shared.ui.metroloop.home.podcasts.ShowsInputs
import com.metrolist.shared.ui.metroloop.home.podcasts.ShowsMetrics
import com.metrolist.shared.ui.metroloop.home.podcasts.ShowsSortButton
import com.metrolist.shared.ui.metroloop.home.podcasts.canMarkPlayed
import com.metrolist.shared.ui.metroloop.home.podcasts.chipGridCells
import com.metrolist.shared.ui.metroloop.home.podcasts.markPlayedAction
import com.metrolist.shared.ui.metroloop.home.podcasts.nextShowsOrder
import com.metrolist.shared.ui.metroloop.home.podcasts.nothingNewDays
import com.metrolist.shared.ui.metroloop.home.podcasts.showFactText
import com.metrolist.shared.ui.metroloop.home.podcasts.showsDayLabel
import com.metrolist.shared.ui.metroloop.home.podcasts.showsDayLabelText
import com.metrolist.shared.ui.metroloop.home.podcasts.swipeAwayToPlayed
import com.metrolist.shared.ui.metroloop.home.podcasts.swipeThresholdDp
import com.metrolist.shared.ui.metroloop.home.podcasts.yourShowsModelFor
import org.jetbrains.compose.resources.stringResource

private val CoverShape = RoundedCornerShape(2.dp)
private val SoftInk = Color(0xCC141517)

/** What Your shows needs from its page besides the state: the inputs of the model, the order change and the swipes. */
class ShowsPageContext(
    val inputs: ShowsInputs,
    val onOrder: (HomeShowsOrderB) -> Unit,
    val swipes: PlayedSwipeHolder,
    val actions: HomeBPodcastActions,
    /** T138: how far the sort icon moves in for the sideways page's round buttons; 0 upright. */
    val sortShift: Float = 0f,
)

@Composable
fun PodcastShows(
    state: PodcastHomeState,
    look: HomeLook,
    metrics: HomeBMetrics,
    sectionTop: Float,
    sectionHeight: Float,
    scroll: () -> Float,
    page: ShowsPageContext,
) {
    val model = remember(state, page.inputs) { yourShowsModelFor(state, page.inputs) }
    if (model.isEmpty) return
    val shows = ShowsMetrics(metrics.scale, LocalDensity.current.fontScale)
    val noteDays = remember(state, page.inputs) { nothingNewDays(state, page.inputs) }
    val scenes =
        remember(model, sectionHeight, shows, noteDays) {
            showsScenesThatFit(podcastShowsScenes(model, shows, note = noteDays != null), sectionHeight)
        }
    val animationsOn = LocalHomeBAnimations.current
    val sort = showsSortBox(shows)
    Box(Modifier.fillMaxSize()) {
        PodcastHeading(
            text = stringResource(Res.string.metroloop_podcast_shows_heading),
            look = look,
            metrics = metrics,
            top = PODCAST_LIST_HEADING_TOP,
            endReserve = showsHeadingReserve(shows) + page.sortShift,
        )
        ShowsSortButton(
            order = page.inputs.order,
            color = look.ink,
            box = metrics.dp(sort.size),
            glyph = metrics.dp(SHOWS_SORT_GLYPH),
            onClick = { page.onOrder(nextShowsOrder(page.inputs.order)) },
            modifier = Modifier.offset(x = metrics.dp(sort.left - page.sortShift), y = metrics.dp(sort.top)),
        )
        if (noteDays != null) {
            val noteSp = shows.sp(SHOWS_NOTE_SP)
            Text(
                text = stringResource(Res.string.metroloop_shows_nothing_new, noteDays),
                color = SoftInk,
                fontFamily = homeFontFamily(),
                fontWeight = FontWeight.Medium,
                fontSize = noteSp.sp,
                lineHeight = (noteSp * SHOWS_NOTE_LINE).sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier =
                    Modifier
                        .offset(x = metrics.dp(20f), y = metrics.dp(SHOWS_NOTE_TOP))
                        .width(metrics.dp(352f)),
            )
        }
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
                        flat = scene is ShowsScene.Chips,
                    ),
            ) {
                when (scene) {
                    is ShowsScene.Rows -> RowsScene(scene, look, metrics, shows, page)
                    is ShowsScene.Chips -> ChipsPanel(scene, look, metrics, shows, page.actions)
                }
            }
        }
    }
}

@Composable
private fun RowsScene(
    scene: ShowsScene.Rows,
    look: HomeLook,
    metrics: HomeBMetrics,
    shows: ShowsMetrics,
    page: ShowsPageContext,
) {
    val today = page.inputs.today
    val dayText = if (scene.kind == ShowsRowsKind.DAY && today != null) showsDayLabelText(showsDayLabel(scene.day, today)) else null
    if (scene.labelled) {
        val sp = shows.sp(SHOWS_TITLE_SP)
        Text(
            text = stringResource(Res.string.metroloop_shows_part_played),
            color = SoftInk,
            fontFamily = homeFontFamily(),
            fontWeight = FontWeight.Bold,
            fontSize = sp.sp,
            lineHeight = (sp * 1.4f).sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier =
                Modifier
                    .offset(x = metrics.dp(SHOWS_PANEL_LEFT + 2f), y = metrics.dp(SHOWS_LABEL_TOP))
                    .width(metrics.dp(SHOWS_PANEL_WIDTH))
                    .semantics { heading() },
        )
    }
    val number =
        scene.day
            ?.takeIf { scene.kind == ShowsRowsKind.DAY && scene.numbered }
            ?.dayNumber()
            ?.toString()
    if (number != null) {
        val sp =
            rememberFittedSp(
                number,
                shows.sp(SHOWS_DAY_NUMBER_MAX_SP),
                shows.sp(SHOWS_DAY_NUMBER_MIN_SP),
                metrics.px(SHOWS_DAY_NUMBER_WIDTH),
                metrics.px(scene.rowHeight),
                1,
                1f,
                -0.06f,
            )
        Text(
            text = number,
            color = look.ink,
            fontFamily = homeFontFamily(),
            fontWeight = FontWeight.Bold,
            fontSize = sp.sp,
            letterSpacing = (-0.06).em,
            lineHeight = sp.sp,
            maxLines = 1,
            softWrap = false,
            modifier =
                Modifier
                    .offset(x = metrics.dp(SHOWS_DAY_NUMBER_LEFT), y = metrics.dp(scene.firstRowTop + SHOWS_DAY_NUMBER_TOP))
                    .width(metrics.dp(SHOWS_DAY_NUMBER_WIDTH))
                    .clearAndSetSemantics {},
        )
    }
    scene.shows.forEachIndexed { i, status ->
        val place = Place(scene.left, scene.firstRowTop + i * scene.step, scene.width, scene.rowHeight, showsRowDepth(i))
        WaitingRow(status, scene.kind != ShowsRowsKind.DAY, dayText, place, scene.height / 2f, look, metrics, shows, page)
    }
}

/** A waiting show: its cover, name and one quiet line, and a play button. The panel opens the show; the button plays. */
@Composable
private fun WaitingRow(
    status: ShowStatus,
    part: Boolean,
    dayText: String?,
    place: Place,
    originY: Float,
    look: HomeLook,
    metrics: HomeBMetrics,
    shows: ShowsMetrics,
    page: ShowsPageContext,
) {
    val shadow = homeBShadow(look)
    val fact = showFactText(status)
    val name = status.show.title
    val description =
        if (dayText != null) {
            stringResource(Res.string.metroloop_shows_row_day_desc, name, fact, dayText)
        } else {
            stringResource(Res.string.metroloop_shows_row_desc, name, fact)
        }
    val episode = status.playEpisode
    val actions = page.actions
    val swipeable = part && status.partEpisode?.let { canMarkPlayed(it) } == true
    val mark: () -> Unit = { status.partEpisode?.let { page.swipes.markPlayed(it) } }
    val nameSp = shows.sp(SHOWS_NAME_SP)
    val factSp = shows.sp(SHOWS_FACT_SP)
    Row(
        Modifier
            .swipeAwayToPlayed(
                enabled = swipeable,
                resetKey = status.partEpisode?.song?.id,
                thresholdDp = swipeThresholdDp(metrics.scale),
                animationsOn = LocalHomeBAnimations.current,
                onPlayed = mark,
            ).markPlayedAction(swipeable, mark)
            .podcastDepth(place, originY, metrics)
            .zIndex(place.z)
            .homeBPanel(look),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Row(
            Modifier
                .weight(1f)
                .fillMaxHeight()
                .clickable(role = Role.Button) { actions.openShow(status.show.id) }
                .padding(start = metrics.dp(SHOWS_ROW_PAD_START))
                .semantics(mergeDescendants = true) { contentDescription = description },
            horizontalArrangement = Arrangement.spacedBy(metrics.dp(SHOWS_ROW_GAP_INSIDE)),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            AsyncImage(
                url = status.show.displayThumbnailUrl,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier =
                    Modifier
                        .size(metrics.dp(SHOWS_ROW_COVER))
                        .shadow(8.dp, CoverShape, clip = false, ambientColor = shadow, spotColor = shadow)
                        .clip(CoverShape)
                        .clearAndSetSemantics {},
            )
            Column(Modifier.weight(1f).clearAndSetSemantics {}) {
                Text(
                    text = name,
                    color = PodcastInk,
                    fontFamily = homeFontFamily(),
                    fontWeight = FontWeight.Bold,
                    fontSize = nameSp.sp,
                    lineHeight = (nameSp * SHOWS_NAME_LINE).sp,
                    letterSpacing = (-0.02).em,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = fact,
                    color = SoftInk,
                    fontFamily = homeFontFamily(),
                    fontWeight = FontWeight.Medium,
                    fontSize = factSp.sp,
                    lineHeight = (factSp * SHOWS_FACT_LINE).sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(top = metrics.dp(SHOWS_FACT_GAP)),
                )
            }
        }
        if (episode != null) {
            val playLabel = stringResource(Res.string.metroloop_podcast_play, episode.song.title)
            val playSize = showsPlaySize(shows)
            Box(
                Modifier
                    .padding(start = metrics.dp(SHOWS_PLAY_LEFT), end = metrics.dp(SHOWS_ROW_PAD_END))
                    .size(metrics.dp(playSize))
                    .clip(CoverShape)
                    .background(look.accent)
                    .semantics { contentDescription = playLabel }
                    .clickable(role = Role.Button) { actions.play(episode.song) },
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    MetrolistIcons.Filled.PlayArrow,
                    contentDescription = null,
                    tint = look.onAccent,
                    modifier =
                        Modifier.size(
                            metrics.dp(playSize / 2f),
                        ),
                )
            }
        }
    }
}

/**
 * "Popular on YouTube Music": the Podcasts page's shows as slim rows, without a fact line or a play button. The height
 * comes from [podcastSuggestedHeight]; the rows that fit a held slot are drawn whole, as Your shows' scenes are.
 */
@Composable
fun PodcastSuggested(
    shows: List<PodcastItem>,
    look: HomeLook,
    metrics: HomeBMetrics,
    sectionTop: Float,
    sectionHeight: Float,
    scroll: () -> Float,
    actions: HomeBPodcastActions,
) {
    if (shows.isEmpty()) return
    val rows = ShowsMetrics(metrics.scale, LocalDensity.current.fontScale)
    val scene = remember(shows.size, rows) { podcastSuggestedScenes(shows.size, rows).firstOrNull() } ?: return
    if (showsScenesThatFit(listOf(scene), sectionHeight).isEmpty()) return
    val animationsOn = LocalHomeBAnimations.current
    val shadow = homeBShadow(look)
    val nameSp = rows.sp(SHOWS_NAME_SP)
    Box(Modifier.fillMaxSize()) {
        PodcastHeading(stringResource(Res.string.metroloop_podcast_popular_heading), look, metrics, PODCAST_LIST_HEADING_TOP)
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
                ),
        ) {
            for (i in 0 until minOf(SHOWS_SCENE_MAX_ROWS, shows.size)) {
                val show = shows.getOrNull(i) ?: continue
                val place =
                    Place(SHOWS_PANEL_LEFT, SHOWS_FIRST_ROW_TOP + i * scene.step, SHOWS_PANEL_WIDTH, scene.rowHeight, showsRowDepth(i))
                Row(
                    Modifier
                        .podcastDepth(place, scene.height / 2f, metrics)
                        .zIndex(place.z)
                        .homeBPanel(look)
                        .clickable(role = Role.Button) { actions.openShow(show.id) }
                        .padding(start = metrics.dp(8f), end = metrics.dp(14f)),
                    horizontalArrangement = Arrangement.spacedBy(metrics.dp(12f)),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    AsyncImage(
                        url = show.displayThumbnailUrl,
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier =
                            Modifier
                                .size(metrics.dp(40f))
                                .shadow(8.dp, CoverShape, clip = false, ambientColor = shadow, spotColor = shadow)
                                .clip(CoverShape)
                                .clearAndSetSemantics {},
                    )
                    Text(
                        text = show.title,
                        color = PodcastInk,
                        fontFamily = homeFontFamily(),
                        fontWeight = FontWeight.Bold,
                        fontSize = nameSp.sp,
                        lineHeight = (nameSp * SHOWS_NAME_LINE).sp,
                        letterSpacing = (-0.02).em,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }
    }
}

/** The one chip panel: flat (depth zero), exactly as tall as the layout says, never split. A last chip alone is full width. */
@Composable
private fun ChipsPanel(
    scene: ShowsScene.Chips,
    look: HomeLook,
    metrics: HomeBMetrics,
    shows: ShowsMetrics,
    actions: HomeBPodcastActions,
) {
    val titleSp = shows.sp(SHOWS_TITLE_SP)
    Column(
        Modifier
            .offset(x = metrics.dp(SHOWS_PANEL_LEFT), y = metrics.dp(SHOWS_CAUGHT_PANEL_TOP))
            .width(metrics.dp(SHOWS_PANEL_WIDTH))
            .height(metrics.dp(scene.panelHeight))
            .homeBPanel(look)
            .padding(
                start = metrics.dp(SHOWS_CAUGHT_PAD_X),
                end = metrics.dp(SHOWS_CAUGHT_PAD_X),
                top = metrics.dp(SHOWS_CAUGHT_PAD_TOP),
            ),
    ) {
        Text(
            text = stringResource(Res.string.metroloop_shows_library),
            color = SoftInk,
            fontFamily = homeFontFamily(),
            fontWeight = FontWeight.Bold,
            fontSize = titleSp.sp,
            lineHeight = (titleSp * 1.4f).sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.height(metrics.dp(scene.titleHeight)).padding(start = 2.dp).semantics { heading() },
        )
        Box(Modifier.height(metrics.dp(SHOWS_CAUGHT_TITLE_GAP)))
        Column(verticalArrangement = Arrangement.spacedBy(metrics.dp(SHOWS_CHIP_GAP))) {
            for (row in 0 until scene.rows) {
                Row(
                    Modifier.fillMaxWidth().height(metrics.dp(scene.chipHeight)),
                    horizontalArrangement = Arrangement.spacedBy(metrics.dp(SHOWS_CHIP_GAP)),
                ) {
                    chipGridCells(scene.chips, row, SHOWS_CHIP_COLUMNS).forEach { cell ->
                        LibraryChip(
                            cell.chip,
                            look,
                            metrics,
                            shows,
                            Modifier.weight(cell.share),
                        ) { actions.openShow(cell.chip.status.show.id) }
                    }
                }
            }
        }
    }
}

@Composable
private fun LibraryChip(
    chip: ShowChip,
    look: HomeLook,
    metrics: HomeBMetrics,
    shows: ShowsMetrics,
    modifier: Modifier,
    onOpen: () -> Unit,
) {
    val title = chip.status.show.title
    val description = if (chip.newDot) stringResource(Res.string.metroloop_shows_chip_new_desc, title) else title
    val sp = shows.sp(SHOWS_CHIP_SP)
    Row(
        modifier
            .fillMaxHeight()
            .clip(CoverShape)
            .background(PodcastInk.copy(alpha = 0.07f))
            .semantics(mergeDescendants = true) { contentDescription = description }
            .clickable(role = Role.Button, onClick = onOpen)
            .padding(start = metrics.dp(SHOWS_CHIP_PAD_START), end = metrics.dp(SHOWS_CHIP_PAD_END)),
        horizontalArrangement = Arrangement.spacedBy(metrics.dp(SHOWS_CHIP_COVER_GAP)),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        AsyncImage(
            url = chip.status.show.displayThumbnailUrl,
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier.size(metrics.dp(SHOWS_CHIP_COVER)).clip(CoverShape).clearAndSetSemantics {},
        )
        Text(
            text = title,
            color = PodcastInk,
            fontFamily = homeFontFamily(),
            fontWeight = FontWeight.Bold,
            fontSize = sp.sp,
            lineHeight = (sp * 1.4f).sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f, fill = false).clearAndSetSemantics {},
        )
        if (chip.newDot) {
            Box(
                Modifier
                    .offset(x = metrics.dp(-2f))
                    .size(metrics.dp(SHOWS_DOT))
                    .clip(CircleShape)
                    .background(look.accent)
                    .clearAndSetSemantics {},
            )
        }
    }
}
