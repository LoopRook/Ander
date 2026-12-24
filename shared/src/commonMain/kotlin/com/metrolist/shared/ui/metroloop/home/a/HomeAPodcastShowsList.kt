/*
 * MetroLoop (Metrolist fork), GPL-3.0.
 * T76/T80: Your shows in style A (Mural, round 19 option 5). Shows with new episodes are rows under small day labels (at
 * most three days), then part-played rows, then one merged grid of chips under a small "Library" label. A tap on a row
 * plays its episode (or opens the show when the play buttons are on); a part-played row swipes away to mark it played. The
 * order and the grouping are in podcasts/YourShows.kt and every position is in PodcastALayout.kt: this file only draws.
 */

package com.metrolist.shared.ui.metroloop.home.a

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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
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
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import com.metrolist.shared.generated.resources.Res
import com.metrolist.shared.generated.resources.metroloop_podcast_play
import com.metrolist.shared.generated.resources.metroloop_podcast_shows_heading
import com.metrolist.shared.generated.resources.metroloop_shows_action_open
import com.metrolist.shared.generated.resources.metroloop_shows_action_play
import com.metrolist.shared.generated.resources.metroloop_shows_chip_new_desc
import com.metrolist.shared.generated.resources.metroloop_shows_library
import com.metrolist.shared.generated.resources.metroloop_shows_nothing_new
import com.metrolist.shared.generated.resources.metroloop_shows_part_played
import com.metrolist.shared.model.displayThumbnailUrl
import com.metrolist.shared.ui.components.images.AsyncImage
import com.metrolist.shared.ui.icons.MetrolistIcons
import com.metrolist.shared.ui.metroloop.home.HomeLook
import com.metrolist.shared.ui.metroloop.home.b.rememberCoverColour
import com.metrolist.shared.ui.metroloop.home.homeFontFamily
import com.metrolist.shared.ui.metroloop.home.mixSrgb
import com.metrolist.shared.ui.metroloop.home.podcasts.ShowChip
import com.metrolist.shared.ui.metroloop.home.podcasts.ShowStatus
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
import kotlinx.datetime.LocalDate
import org.jetbrains.compose.resources.stringResource

/** How much of the cover's colour washes a row: 34% over near black, 26% over the light page, 28% over a custom page. */
internal fun podcastAWash(
    cover: Color,
    look: HomeLook,
): Color =
    when {
        look.isCustom -> mixSrgb(cover, look.background, 0.28f)
        look.isDark -> mixSrgb(cover, Color(0xFF111111), 0.34f)
        else -> mixSrgb(cover, Color(0xFFF3F3F5), 0.26f)
    }

/** T138: how far the sort icon, ending at [right], moves in for the sideways page's buttons; 0 upright and further down. */
internal fun sidewaysSortShift(
    area: SidewaysArea?,
    right: Float,
): Float = if (area == null || area.headingReserve <= 0f) 0f else maxOf(0f, right - (area.width - area.headingReserve - 14f))

@Composable
internal fun PodcastAShowsList(
    area: HomeASlotArea,
    context: HomeAPodcastContext,
) {
    val look = context.look
    val metrics = area.metrics
    val shows = ShowsMetrics(metrics.scale, LocalDensity.current.fontScale)
    // The same model and layout the page measured the slot with, so what is drawn is exactly as tall as it was given.
    val model = remember(context.state, context.inputs) { yourShowsModelFor(context.state, context.inputs) }
    val noteDays = remember(context.state, context.inputs) { nothingNewDays(context.state, context.inputs) }
    val layout = remember(model, shows, noteDays) { podcastAShowsLayout(model, shows, note = noteDays != null) }
    val today = context.inputs.today
    val sort = podcastASortBox(shows)
    // MetroLoop: T138 sideways the two round buttons stand at the end of this line, so the sort icon moves in front of them.
    val sortShift = sidewaysSortShift(area.sideways, HOME_A_DESIGN_WIDTH - PODCAST_A_SIDE)
    Box(Modifier.fillMaxSize()) {
        PodcastAHeading(
            text = stringResource(Res.string.metroloop_podcast_shows_heading),
            look = look,
            metrics = metrics,
            endReserve = podcastASortReserve(shows) + sortShift,
        )
        ShowsSortButton(
            order = context.inputs.order,
            color = look.ink,
            box = metrics.dp(sort.size),
            glyph = metrics.dp(PODCAST_A_SORT_GLYPH),
            onClick = { context.onShowsOrder(nextShowsOrder(context.inputs.order)) },
            modifier = Modifier.offset(x = metrics.dp(sort.left - sortShift), y = metrics.dp(sort.top)),
        )
        layout.items.forEach { item ->
            Box(Modifier.offset(y = metrics.dp(item.top)).fillMaxWidth().height(metrics.dp(item.height))) {
                when (item) {
                    is AShowsNote -> {
                        if (noteDays != null) ShowsNote(noteDays, look, shows, metrics)
                    }

                    is AShowsLabel -> {
                        ShowsLabel(item, today, look, shows, metrics)
                    }

                    is AShowsRow -> {
                        ShowListRow(item.status, item.part, look, shows, metrics, context)
                    }

                    is AShowsChips -> {
                        ChipGrid(item, look, shows, metrics, context)
                    }
                }
            }
        }
    }
}

/** T77: "Nothing new in 7 days." in the quiet line's look: 15 sp, ink at 72%. */
@Composable
internal fun ShowsNote(
    days: Int,
    look: HomeLook,
    shows: ShowsMetrics,
    metrics: HomeAMetrics,
) {
    val sp = shows.sp(PODCAST_A_NOTE_SP)
    Text(
        text = stringResource(Res.string.metroloop_shows_nothing_new, days),
        color = look.ink.copy(alpha = 0.72f),
        fontFamily = homeFontFamily(),
        fontWeight = FontWeight.Normal,
        fontSize = sp.sp,
        lineHeight = (sp * PODCAST_A_NOTE_LINE).sp,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        modifier = Modifier.padding(horizontal = metrics.dp(PODCAST_A_CAUGHT_LABEL_SIDE)),
    )
}

/** A small label in the "Caught up" style: 14 bold, ink at 72%, no rule line. */
@Composable
private fun ShowsLabel(
    item: AShowsLabel,
    today: LocalDate?,
    look: HomeLook,
    shows: ShowsMetrics,
    metrics: HomeAMetrics,
) {
    val text =
        when (item.kind) {
            AShowsLabelKind.PART -> stringResource(Res.string.metroloop_shows_part_played)
            AShowsLabelKind.LIBRARY -> stringResource(Res.string.metroloop_shows_library)
            AShowsLabelKind.DAY -> today?.let { showsDayLabelText(showsDayLabel(item.day, it)) }
        } ?: return
    val sp = shows.sp(PODCAST_A_CAUGHT_SP)
    Text(
        text = text,
        color = look.ink.copy(alpha = 0.72f),
        fontFamily = homeFontFamily(),
        fontWeight = FontWeight.Bold,
        fontSize = sp.sp,
        lineHeight = (sp * 1.4f).sp,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        modifier =
            Modifier
                .padding(
                    start = metrics.dp(PODCAST_A_CAUGHT_LABEL_SIDE),
                    end = metrics.dp(PODCAST_A_CAUGHT_LABEL_SIDE),
                ).semantics {
                    heading()
                },
    )
}

@Composable
private fun ShowListRow(
    status: ShowStatus,
    part: Boolean,
    look: HomeLook,
    shows: ShowsMetrics,
    metrics: HomeAMetrics,
    context: HomeAPodcastContext,
) {
    val url = status.show.displayThumbnailUrl
    val wash = podcastAWash(rememberCoverColour(url, look.panel), look)
    val fact = showFactText(status)
    val episode = status.playEpisode
    val actions = context.actions
    val play: () -> Unit = { if (episode != null) actions.play(episode.song) else actions.openShow(status.show.id) }
    val open: () -> Unit = { actions.openShow(status.show.id) }
    val buttons = context.playButtons && episode != null
    val swipeable = part && status.partEpisode?.let { canMarkPlayed(it) } == true
    val mark: () -> Unit = { status.partEpisode?.let { context.swipes.markPlayed(it) } }
    val rowAction =
        if (buttons) {
            stringResource(
                Res.string.metroloop_shows_action_open,
            )
        } else {
            stringResource(Res.string.metroloop_shows_action_play)
        }
    val nameSp = shows.sp(PODCAST_A_LIST_NAME_SP)
    val factSp = shows.sp(PODCAST_A_LIST_FACT_SP)
    Row(
        Modifier
            .fillMaxSize()
            .swipeAwayToPlayed(
                enabled = swipeable,
                resetKey = status.partEpisode?.song?.id,
                thresholdDp = swipeThresholdDp(metrics.scale),
                animationsOn = context.animationsOn,
                onPlayed = mark,
            ).markPlayedAction(swipeable, mark)
            .background(wash),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Row(
            Modifier
                .weight(1f)
                .fillMaxHeight()
                .clickable(role = Role.Button, onClickLabel = rowAction, onClick = if (buttons) open else play)
                .padding(
                    start = metrics.dp(PODCAST_A_LIST_PAD_X),
                    top = metrics.dp(PODCAST_A_LIST_PAD_Y),
                    bottom = metrics.dp(PODCAST_A_LIST_PAD_Y),
                    end = metrics.dp(if (buttons) 0f else PODCAST_A_LIST_PAD_X),
                ).semantics(mergeDescendants = true) {},
            horizontalArrangement = Arrangement.spacedBy(metrics.dp(PODCAST_A_LIST_GAP)),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            AsyncImage(
                url = url,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier =
                    Modifier
                        .size(metrics.dp(PODCAST_A_LIST_COVER))
                        .clip(RoundedCornerShape(metrics.dp(PODCAST_A_LIST_COVER_RADIUS)))
                        .clearAndSetSemantics {},
            )
            Column(Modifier.weight(1f)) {
                Text(
                    text = status.show.title,
                    color = look.ink,
                    fontFamily = homeFontFamily(),
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = nameSp.sp,
                    lineHeight = (nameSp * PODCAST_A_LIST_NAME_LINE).sp,
                    letterSpacing = (-0.03).em,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = fact,
                    color = look.ink.copy(alpha = 0.84f),
                    fontFamily = homeFontFamily(),
                    fontWeight = FontWeight.Normal,
                    fontSize = factSp.sp,
                    lineHeight = (factSp * PODCAST_A_LIST_FACT_LINE).sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(top = metrics.dp(PODCAST_A_LIST_TEXT_GAP)),
                )
            }
        }
        if (buttons && episode != null) {
            RowPlayButton(episode.song.title, look, metrics, shows, play)
        }
    }
}

/** The round play button of a row: it plays, and the row itself then opens the show. */
@Composable
private fun RowPlayButton(
    title: String,
    look: HomeLook,
    metrics: HomeAMetrics,
    shows: ShowsMetrics,
    onPlay: () -> Unit,
) {
    val description = stringResource(Res.string.metroloop_podcast_play, title)
    val size = podcastAPlaySize(shows)
    Box(
        Modifier
            .padding(start = metrics.dp(PODCAST_A_PLAY_LEFT), end = metrics.dp(PODCAST_A_PLAY_RIGHT))
            .size(metrics.dp(size))
            .clip(CircleShape)
            .background(if (look.isDark) Color.White else look.ink)
            .semantics { contentDescription = description }
            .clickable(role = Role.Button, onClick = onPlay),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            MetrolistIcons.Filled.PlayArrow,
            contentDescription = null,
            tint = if (look.isDark) Color(0xFF111111) else Color.White,
            modifier = Modifier.size(metrics.dp(size / 2f)),
        )
    }
}

/** The merged grid: rows of two, and a last chip alone on its row takes the full width. */
@Composable
private fun ChipGrid(
    item: AShowsChips,
    look: HomeLook,
    shows: ShowsMetrics,
    metrics: HomeAMetrics,
    context: HomeAPodcastContext,
) {
    Column(
        Modifier.fillMaxWidth().padding(horizontal = metrics.dp(PODCAST_A_CHIP_SIDE)),
        verticalArrangement = Arrangement.spacedBy(metrics.dp(PODCAST_A_CHIP_GAP)),
    ) {
        for (row in 0 until item.rows) {
            Row(
                Modifier.fillMaxWidth().height(metrics.dp(item.chipHeight)),
                horizontalArrangement = Arrangement.spacedBy(metrics.dp(PODCAST_A_CHIP_GAP)),
            ) {
                chipGridCells(item.chips, row).forEach { cell ->
                    LibraryChip(cell.chip, look, shows, metrics, item.chipHeight, context.chipTint, Modifier.weight(cell.share)) {
                        context.actions.openShow(cell.chip.status.show.id)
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
    shows: ShowsMetrics,
    metrics: HomeAMetrics,
    heightUnits: Float,
    tint: Boolean,
    modifier: Modifier,
    onOpen: () -> Unit,
) {
    val url = chip.status.show.displayThumbnailUrl
    val fill =
        if (tint) {
            podcastAWash(rememberCoverColour(url, look.panel), look)
        } else {
            look.ink.copy(alpha = if (look.isDark) 0.10f else 0.08f)
        }
    val description =
        if (chip.newDot) {
            stringResource(
                Res.string.metroloop_shows_chip_new_desc,
                chip.status.show.title,
            )
        } else {
            chip.status.show.title
        }
    val sp = shows.sp(PODCAST_A_CHIP_SP)
    Row(
        modifier
            .fillMaxSize()
            // The radius comes from the height the layout gave this chip, so it is a pill at every text size.
            .clip(RoundedCornerShape(metrics.dp(heightUnits / 2f)))
            .background(fill)
            .semantics(mergeDescendants = true) { contentDescription = description }
            .clickable(role = Role.Button, onClick = onOpen)
            .padding(start = metrics.dp(PODCAST_A_CHIP_PAD_START), end = metrics.dp(PODCAST_A_CHIP_PAD_END)),
        horizontalArrangement = Arrangement.spacedBy(metrics.dp(PODCAST_A_CHIP_COVER_GAP)),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        AsyncImage(
            url = url,
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier =
                Modifier
                    .size(metrics.dp(PODCAST_A_CHIP_COVER))
                    .clip(RoundedCornerShape(metrics.dp(PODCAST_A_CHIP_COVER / 2)))
                    .clearAndSetSemantics {},
        )
        Text(
            text = chip.status.show.title,
            color = look.ink,
            fontFamily = homeFontFamily(),
            fontWeight = FontWeight.Bold,
            fontSize = sp.sp,
            lineHeight = (sp * 1.4f).sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f, fill = false).clearAndSetSemantics {},
        )
        if (chip.newDot) {
            // Pulled in by 4 so the dot sits 6 from the name, as the mockup has it.
            Box(
                Modifier
                    .offset(x = metrics.dp(PODCAST_A_DOT_PULL))
                    .size(metrics.dp(PODCAST_A_DOT))
                    .clip(CircleShape)
                    .background(look.accent)
                    .clearAndSetSemantics {},
            )
        }
    }
}
