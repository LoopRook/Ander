/*
 * MetroLoop (Metrolist fork), GPL-3.0.
 * T77: style B's page for an owner who follows no show (empty-states-v2, state 1): one panel with "Find your first show"
 * and a search box that opens the app's own search, then picks from YouTube Music as panels two across, each with a Follow
 * button. Every position and height is from podcasts/NewAccountLayout.kt; this file only draws. The panels sit flat (no
 * tilt), as the Library chip panel does. A part with nothing to say (no picks) is not drawn.
 */

package com.metrolist.shared.ui.metroloop.home.b

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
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
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import com.metrolist.shared.generated.resources.Res
import com.metrolist.shared.generated.resources.metroloop_newacc_follow
import com.metrolist.shared.generated.resources.metroloop_newacc_follow_desc
import com.metrolist.shared.generated.resources.metroloop_newacc_picks
import com.metrolist.shared.generated.resources.metroloop_newacc_search
import com.metrolist.shared.generated.resources.metroloop_podcast_find_first_show
import com.metrolist.shared.model.PodcastItem
import com.metrolist.shared.model.displayThumbnailUrl
import com.metrolist.shared.settings.HomeStyle
import com.metrolist.shared.ui.components.images.AsyncImage
import com.metrolist.shared.ui.icons.MetrolistIcons
import com.metrolist.shared.ui.metroloop.home.HomeLook
import com.metrolist.shared.ui.metroloop.home.homeFontFamily
import com.metrolist.shared.ui.metroloop.home.homeTitleFamily
import com.metrolist.shared.ui.metroloop.home.podcasts.AUTHOR_LINE
import com.metrolist.shared.ui.metroloop.home.podcasts.NEW_ACCOUNT_HEADING_LINE
import com.metrolist.shared.ui.metroloop.home.podcasts.NewAccountLayout
import com.metrolist.shared.ui.metroloop.home.podcasts.NewAccountStyle
import com.metrolist.shared.ui.metroloop.home.podcasts.PodcastHomeState
import com.metrolist.shared.ui.metroloop.home.podcasts.ShowsMetrics
import com.metrolist.shared.ui.metroloop.home.podcasts.TITLE_LINE
import com.metrolist.shared.ui.metroloop.home.podcasts.chipGridRow
import com.metrolist.shared.ui.metroloop.home.podcasts.newAccountLayout
import com.metrolist.shared.ui.metroloop.home.podcasts.newAccountPicks
import org.jetbrains.compose.resources.stringResource

private val Sunken = Color(0x14141517)
private val PickShape = RoundedCornerShape(2.dp)

@Composable
fun PodcastNewAccount(
    state: PodcastHomeState,
    look: HomeLook,
    metrics: HomeBMetrics,
    actions: HomeBPodcastActions,
) {
    val density = LocalDensity.current
    val shows = ShowsMetrics(metrics.scale, density.fontScale)
    val picks = remember(state) { newAccountPicks(state) }
    val layout = remember(shows, picks.size) { newAccountLayout(shows, NewAccountStyle.SLATE, picks.size) }
    Box(Modifier.fillMaxSize()) {
        HeadlinePanel(layout, look, metrics, density, actions)
        val labelTop = layout.labelTop
        val picksTop = layout.picksTop
        if (picks.isNotEmpty() && labelTop != null && picksTop != null) {
            val sp = layout.texts.getValue("label")
            Text(
                text = stringResource(Res.string.metroloop_newacc_picks),
                color = PodcastInkSoft,
                fontFamily = homeFontFamily(),
                fontWeight = FontWeight.Bold,
                fontSize = sp.sp,
                lineHeight = (sp * 1.4f).sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier =
                    Modifier
                        .offset(x = metrics.dp(layout.side + 2f), y = metrics.dp(labelTop))
                        .width(metrics.dp(392f - 2 * layout.side))
                        .semantics { heading() },
            )
            Column(
                Modifier
                    .offset(x = metrics.dp(layout.side), y = metrics.dp(picksTop))
                    .width(metrics.dp(392f - 2 * layout.side)),
                verticalArrangement = Arrangement.spacedBy(metrics.dp(layout.cardGap)),
            ) {
                for (row in 0 until layout.rows) {
                    val gap = metrics.dp(layout.cardGap)
                    Row(Modifier.height(metrics.dp(layout.cardHeight)), horizontalArrangement = Arrangement.spacedBy(gap)) {
                        for (show in chipGridRow(picks, row, layout.columns)) {
                            PickPanel(show, layout, look, metrics, actions)
                        }
                    }
                }
            }
        }
    }
}

/** One panel: "Find your first show" (two lines at the most, its text size capped) over the search box. */
@Composable
private fun HeadlinePanel(
    layout: NewAccountLayout,
    look: HomeLook,
    metrics: HomeBMetrics,
    density: Density,
    actions: HomeBPodcastActions,
) {
    val label = stringResource(Res.string.metroloop_newacc_search)
    val headingSp = layout.texts.getValue("heading")
    val searchSp = layout.texts.getValue("search")
    Box(
        Modifier
            .offset(x = metrics.dp(layout.side))
            .width(metrics.dp(392f - 2 * layout.side))
            .height(metrics.dp(layout.panelHeight))
            .homeBPanel(look),
    ) {
        CompositionLocalProvider(LocalDensity provides Density(density.density, layout.headingFontScale)) {
            Text(
                text = stringResource(Res.string.metroloop_podcast_find_first_show),
                color = PodcastInk,
                fontFamily = homeTitleFamily(HomeStyle.HOME_B),
                fontWeight = FontWeight.Bold,
                fontSize = headingSp.sp,
                lineHeight = (headingSp * NEW_ACCOUNT_HEADING_LINE).sp,
                letterSpacing = (-0.04).em,
                maxLines = layout.headingLines,
                overflow = TextOverflow.Ellipsis,
                modifier =
                    Modifier
                        .offset(y = metrics.dp(layout.headingTop))
                        .fillMaxWidth()
                        .height(metrics.dp(layout.headingHeight))
                        .padding(horizontal = metrics.dp(16f))
                        .semantics { heading() },
            )
        }
        Row(
            Modifier
                .offset(y = metrics.dp(layout.searchTop))
                .padding(horizontal = metrics.dp(16f))
                .fillMaxWidth()
                .height(metrics.dp(layout.searchHeight))
                .clip(PickShape)
                .background(Sunken)
                .semantics(mergeDescendants = true) { contentDescription = label }
                .clickable(role = Role.Button, onClick = actions.openSearch)
                .padding(horizontal = metrics.dp(14f)),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                MetrolistIcons.Outlined.Search,
                contentDescription = null,
                tint = PodcastInkSoft,
                modifier = Modifier.size(metrics.dp(22f)),
            )
            Spacer(Modifier.width(metrics.dp(12f)))
            Text(
                text = label,
                color = PodcastInkSoft,
                fontFamily = homeFontFamily(),
                fontWeight = FontWeight.Medium,
                fontSize = searchSp.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f).clearAndSetSemantics {},
            )
        }
    }
}

@Composable
private fun PickPanel(
    show: PodcastItem,
    layout: NewAccountLayout,
    look: HomeLook,
    metrics: HomeBMetrics,
    actions: HomeBPodcastActions,
) {
    val titleSp = layout.texts.getValue("title")
    val authorSp = layout.texts.getValue("author")
    val followSp = layout.texts.getValue("follow")
    val followLabel = stringResource(Res.string.metroloop_newacc_follow)
    val followDesc = stringResource(Res.string.metroloop_newacc_follow_desc, show.title)
    val following = actions.isFollowing(show.id)
    Column(
        Modifier
            .width(metrics.dp(layout.cardWidth))
            .fillMaxSize()
            .homeBPanel(look)
            .padding(metrics.dp(layout.cardPad)),
    ) {
        Column(Modifier.weight(1f).clickable(role = Role.Button) { actions.openShow(show.id) }) {
            AsyncImage(
                url = show.displayThumbnailUrl,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.size(metrics.dp(layout.coverSize)).clip(PickShape).clearAndSetSemantics {},
            )
            Spacer(Modifier.height(metrics.dp(8f)))
            Text(
                text = show.title,
                color = PodcastInk,
                fontFamily = homeFontFamily(),
                fontWeight = FontWeight.Bold,
                fontSize = titleSp.sp,
                lineHeight = (titleSp * TITLE_LINE).sp,
                letterSpacing = (-0.02).em,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            val author = show.author
            if (!author.isNullOrBlank()) {
                Text(
                    text = author,
                    color = PodcastInkSoft,
                    fontFamily = homeFontFamily(),
                    fontWeight = FontWeight.Medium,
                    fontSize = authorSp.sp,
                    lineHeight = (authorSp * AUTHOR_LINE).sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(top = metrics.dp(2f)),
                )
            }
        }
        Spacer(Modifier.height(metrics.dp(10f)))
        Box(
            Modifier
                .fillMaxWidth()
                .height(metrics.dp(layout.followHeight))
                .clip(PickShape)
                .background(if (following) Color(0x0A141517) else Sunken)
                .semantics { contentDescription = followDesc }
                .clickable(enabled = !following, role = Role.Button) { actions.follow(show) },
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = followLabel,
                color = if (following) PodcastInkSoft else PodcastInk,
                fontFamily = homeFontFamily(),
                fontWeight = FontWeight.Bold,
                fontSize = followSp.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.clearAndSetSemantics {},
            )
        }
    }
}
