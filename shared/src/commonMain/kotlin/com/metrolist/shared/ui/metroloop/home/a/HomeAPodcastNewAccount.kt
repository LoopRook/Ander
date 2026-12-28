/*
 * MetroLoop (Metrolist fork), GPL-3.0.
 * T77: style A's page for an owner who follows no show (empty-states-v2, state 1): "Find your first show", a search box
 * that opens the app's own search, and picks from YouTube Music in a sideways row, each with a Follow button. Every
 * position and height is from podcasts/NewAccountLayout.kt; this file only draws. A part with nothing to say (no picks)
 * is not drawn, and the page ends under the search box.
 */

package com.metrolist.shared.ui.metroloop.home.a

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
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
import com.metrolist.shared.ui.metroloop.home.homeTitleSpacing
import com.metrolist.shared.ui.metroloop.home.podcasts.AUTHOR_LINE
import com.metrolist.shared.ui.metroloop.home.podcasts.NEW_ACCOUNT_HEADING_LINE
import com.metrolist.shared.ui.metroloop.home.podcasts.NewAccountLayout
import com.metrolist.shared.ui.metroloop.home.podcasts.NewAccountStyle
import com.metrolist.shared.ui.metroloop.home.podcasts.ShowsMetrics
import com.metrolist.shared.ui.metroloop.home.podcasts.TITLE_LINE
import com.metrolist.shared.ui.metroloop.home.podcasts.newAccountLayout
import com.metrolist.shared.ui.metroloop.home.podcasts.newAccountPicks
import org.jetbrains.compose.resources.stringResource

@Composable
internal fun PodcastANewAccount(
    area: HomeASlotArea,
    context: HomeAPodcastContext,
) {
    val look = context.look
    val metrics = area.metrics
    val density = LocalDensity.current
    val shows = ShowsMetrics(metrics.scale, density.fontScale)
    val picks = remember(context.state) { newAccountPicks(context.state) }
    val layout = remember(shows, picks.size) { newAccountLayout(shows, NewAccountStyle.MURAL, picks.size) }
    Box(Modifier.fillMaxSize()) {
        Headline(layout, look, metrics, density)
        SearchBox(layout, look, metrics, context)
        val labelTop = layout.labelTop
        val picksTop = layout.picksTop
        if (picks.isNotEmpty() && labelTop != null && picksTop != null) {
            PicksLabel(layout, labelTop, look, metrics)
            PicksRow(picks, layout, picksTop, look, metrics, context)
        }
    }
}

/** "Find your first show": two lines at the most, its text size capped so two lines always hold it. */
@Composable
private fun Headline(
    layout: NewAccountLayout,
    look: HomeLook,
    metrics: HomeAMetrics,
    density: Density,
) {
    val sp = layout.texts.getValue("heading")
    CompositionLocalProvider(LocalDensity provides Density(density.density, layout.headingFontScale)) {
        Text(
            text = stringResource(Res.string.metroloop_podcast_find_first_show),
            color = look.accent,
            fontFamily = homeTitleFamily(HomeStyle.HOME_A),
            fontWeight = FontWeight.Black,
            fontSize = sp.sp,
            lineHeight = (sp * NEW_ACCOUNT_HEADING_LINE).sp,
            letterSpacing = homeTitleSpacing(HomeStyle.HOME_A, -0.04f).em,
            maxLines = layout.headingLines,
            overflow = TextOverflow.Ellipsis,
            modifier =
                Modifier
                    .offset(y = metrics.dp(layout.headingTop))
                    .fillMaxWidth()
                    .height(metrics.dp(layout.headingHeight))
                    .padding(horizontal = metrics.dp(layout.side))
                    .semantics { heading() },
        )
    }
}

@Composable
private fun SearchBox(
    layout: NewAccountLayout,
    look: HomeLook,
    metrics: HomeAMetrics,
    context: HomeAPodcastContext,
) {
    val label = stringResource(Res.string.metroloop_newacc_search)
    val sp = layout.texts.getValue("search")
    Row(
        Modifier
            .offset(y = metrics.dp(layout.searchTop))
            .padding(horizontal = metrics.dp(layout.side))
            .fillMaxWidth()
            .height(metrics.dp(layout.searchHeight))
            .clip(RoundedCornerShape(percent = 50))
            .background(look.ink.copy(alpha = 0.09f))
            .semantics(mergeDescendants = true) { contentDescription = label }
            .clickable(role = Role.Button, onClick = context.actions.openSearch)
            .padding(horizontal = metrics.dp(18f)),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            MetrolistIcons.Outlined.Search,
            contentDescription = null,
            tint = look.inkSoft,
            modifier = Modifier.size(metrics.dp(22f)),
        )
        Spacer(Modifier.width(metrics.dp(12f)))
        Text(
            text = label,
            color = look.inkSoft,
            fontFamily = homeFontFamily(),
            fontWeight = FontWeight.Medium,
            fontSize = sp.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f).clearAndSetSemantics {},
        )
    }
}

@Composable
private fun PicksLabel(
    layout: NewAccountLayout,
    top: Float,
    look: HomeLook,
    metrics: HomeAMetrics,
) {
    val sp = layout.texts.getValue("label")
    Text(
        text = stringResource(Res.string.metroloop_newacc_picks),
        color = look.ink.copy(alpha = 0.72f),
        fontFamily = homeFontFamily(),
        fontWeight = FontWeight.Bold,
        fontSize = sp.sp,
        lineHeight = (sp * 1.4f).sp,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        modifier =
            Modifier
                .offset(y = metrics.dp(top))
                .fillMaxWidth()
                .padding(horizontal = metrics.dp(layout.side))
                .semantics { heading() },
    )
}

@Composable
private fun PicksRow(
    picks: List<PodcastItem>,
    layout: NewAccountLayout,
    top: Float,
    look: HomeLook,
    metrics: HomeAMetrics,
    context: HomeAPodcastContext,
) {
    Row(
        Modifier
            .offset(y = metrics.dp(top))
            .fillMaxWidth()
            .height(metrics.dp(layout.cardHeight))
            .horizontalScroll(rememberScrollState())
            .padding(horizontal = metrics.dp(layout.side)),
        horizontalArrangement = Arrangement.spacedBy(metrics.dp(layout.cardGap)),
    ) {
        for (show in picks) PickCard(show, layout, look, metrics, context)
    }
}

@Composable
private fun PickCard(
    show: PodcastItem,
    layout: NewAccountLayout,
    look: HomeLook,
    metrics: HomeAMetrics,
    context: HomeAPodcastContext,
) {
    val titleSp = layout.texts.getValue("title")
    val authorSp = layout.texts.getValue("author")
    val followSp = layout.texts.getValue("follow")
    val followLabel = stringResource(Res.string.metroloop_newacc_follow)
    val followDesc = stringResource(Res.string.metroloop_newacc_follow_desc, show.title)
    val following = context.actions.isFollowing(show.id)
    Column(Modifier.width(metrics.dp(layout.cardWidth)).fillMaxSize()) {
        Column(
            Modifier
                .weight(1f)
                .clickable(role = Role.Button) { context.actions.openShow(show.id) },
        ) {
            AsyncImage(
                url = show.displayThumbnailUrl,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.size(metrics.dp(layout.coverSize)).clip(RoundedCornerShape(metrics.dp(24f))).clearAndSetSemantics {},
            )
            Spacer(Modifier.height(metrics.dp(8f)))
            Text(
                text = show.title,
                color = look.ink,
                fontFamily = homeFontFamily(),
                fontWeight = FontWeight.Bold,
                fontSize = titleSp.sp,
                lineHeight = (titleSp * TITLE_LINE).sp,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            val author = show.author
            if (!author.isNullOrBlank()) {
                Text(
                    text = author,
                    color = look.inkSoft,
                    fontFamily = homeFontFamily(),
                    fontWeight = FontWeight.Normal,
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
                .clip(RoundedCornerShape(percent = 50))
                .background(look.ink.copy(alpha = if (following) 0.05f else 0.10f))
                .semantics { contentDescription = followDesc }
                .clickable(enabled = !following, role = Role.Button) { context.actions.follow(show) },
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = followLabel,
                color = if (following) look.inkSoft else look.ink,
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
