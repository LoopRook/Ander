/*
 * MetroLoop (Metrolist fork), GPL-3.0.
 * T76: Your shows as the quiet line list (mockup option A4). A show with something waiting is a row: 80 high, a 54 cover,
 * the cover's colour washing the row, the name and one quiet line. Shows that are caught up are pill chips under a
 * "Caught up" label. The order and the split are in podcasts/YourShows.kt; the sizes are in PodcastALayout.kt.
 */

package com.metrolist.shared.ui.metroloop.home.a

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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import com.metrolist.shared.generated.resources.Res
import com.metrolist.shared.generated.resources.metroloop_podcast_shows_heading
import com.metrolist.shared.generated.resources.metroloop_shows_caught_up
import com.metrolist.shared.model.displayThumbnailUrl
import com.metrolist.shared.settings.HomeShowsOrderB
import com.metrolist.shared.ui.components.images.AsyncImage
import com.metrolist.shared.ui.metroloop.home.HomeLook
import com.metrolist.shared.ui.metroloop.home.b.rememberCoverColour
import com.metrolist.shared.ui.metroloop.home.homeFontFamily
import com.metrolist.shared.ui.metroloop.home.mixSrgb
import com.metrolist.shared.ui.metroloop.home.podcasts.ShowStatus
import com.metrolist.shared.ui.metroloop.home.podcasts.showFactText
import com.metrolist.shared.ui.metroloop.home.podcasts.showStatuses
import com.metrolist.shared.ui.metroloop.home.podcasts.splitShows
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

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun PodcastAShowsList(
    area: HomeASlotArea,
    context: HomeAPodcastContext,
) {
    val look = context.look
    val metrics = area.metrics
    val split = remember(context.state) { splitShows(showStatuses(context.state), HomeShowsOrderB.NEW_FIRST) }
    Box(Modifier.fillMaxSize()) {
        PodcastAHeading(stringResource(Res.string.metroloop_podcast_shows_heading), look, metrics)
        Column(Modifier.offset(y = metrics.dp(PODCAST_A_ROW_TOP)).fillMaxWidth()) {
            split.waiting.forEachIndexed { index, status ->
                if (index > 0) Box(Modifier.size(metrics.dp(PODCAST_A_LIST_ROW_GAP)))
                ShowListRow(status, look, metrics) { context.actions.openShow(status.show.id) }
            }
            if (split.caughtUp.isNotEmpty()) {
                val top = if (split.waiting.isEmpty()) 0f else PODCAST_A_CAUGHT_TOP
                Text(
                    text = stringResource(Res.string.metroloop_shows_caught_up),
                    color = look.ink.copy(alpha = 0.72f),
                    fontFamily = homeFontFamily(),
                    fontWeight = FontWeight.Bold,
                    fontSize = 14.sp,
                    maxLines = 1,
                    modifier =
                        Modifier
                            .padding(
                                start = metrics.dp(PODCAST_A_CAUGHT_LABEL_SIDE),
                                top = metrics.dp(top),
                                bottom = metrics.dp(PODCAST_A_CAUGHT_LABEL_GAP),
                            ).semantics { heading() },
                )
                FlowRow(
                    modifier = Modifier.padding(horizontal = metrics.dp(PODCAST_A_CHIP_SIDE)),
                    horizontalArrangement = Arrangement.spacedBy(metrics.dp(PODCAST_A_CHIP_GAP)),
                    verticalArrangement = Arrangement.spacedBy(metrics.dp(PODCAST_A_CHIP_GAP)),
                ) {
                    split.caughtUp.forEach { status ->
                        CaughtUpChip(status, look, metrics) { context.actions.openShow(status.show.id) }
                    }
                }
            }
        }
    }
}

@Composable
private fun ShowListRow(
    status: ShowStatus,
    look: HomeLook,
    metrics: HomeAMetrics,
    onOpen: () -> Unit,
) {
    val url = status.show.displayThumbnailUrl
    val wash = podcastAWash(rememberCoverColour(url, look.panel), look)
    val fact = showFactText(status)
    Row(
        Modifier
            .fillMaxWidth()
            .heightIn(min = metrics.dp(PODCAST_A_LIST_ROW))
            .background(wash)
            .clickable(role = Role.Button, onClick = onOpen)
            .padding(horizontal = metrics.dp(PODCAST_A_LIST_PAD_X), vertical = metrics.dp(10f)),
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
                fontSize = 22.sp,
                lineHeight = (22f * 1.08f).sp,
                letterSpacing = (-0.03).em,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = fact,
                color = look.ink.copy(alpha = 0.84f),
                fontFamily = homeFontFamily(),
                fontWeight = FontWeight.Normal,
                fontSize = 15.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(top = metrics.dp(3f)),
            )
        }
    }
}

@Composable
private fun CaughtUpChip(
    status: ShowStatus,
    look: HomeLook,
    metrics: HomeAMetrics,
    onOpen: () -> Unit,
) {
    Row(
        Modifier
            .heightIn(min = maxOf(48.dp, metrics.dp(PODCAST_A_CHIP_HEIGHT)))
            .clip(RoundedCornerShape(metrics.dp(PODCAST_A_CHIP_HEIGHT / 2)))
            .background(look.ink.copy(alpha = if (look.isDark) 0.10f else 0.08f))
            .clickable(role = Role.Button, onClick = onOpen)
            .padding(start = metrics.dp(PODCAST_A_CHIP_PAD_START), end = metrics.dp(PODCAST_A_CHIP_PAD_END)),
        horizontalArrangement = Arrangement.spacedBy(metrics.dp(PODCAST_A_CHIP_COVER_GAP)),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        AsyncImage(
            url = status.show.displayThumbnailUrl,
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier =
                Modifier
                    .size(metrics.dp(PODCAST_A_CHIP_COVER))
                    .clip(RoundedCornerShape(metrics.dp(PODCAST_A_CHIP_COVER / 2)))
                    .clearAndSetSemantics {},
        )
        Text(
            text = status.show.title,
            color = look.ink,
            fontFamily = homeFontFamily(),
            fontWeight = FontWeight.Bold,
            fontSize = 15.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f, fill = false),
        )
    }
}
