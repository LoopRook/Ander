/*
 * MetroLoop (Metrolist fork), GPL-3.0.
 * T61: "It's been a while" in style A (measurements section 8): up to four song rows with a 52 cover, a title and
 * the artist. Fewer songs show fewer rows and no song hides the whole part, which the page metrics already decide.
 * A tap plays the list from that row.
 */

package com.metrolist.shared.ui.metroloop.home.a

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import com.metrolist.shared.generated.resources.Res
import com.metrolist.shared.generated.resources.metroloop_homea_row_desc
import com.metrolist.shared.generated.resources.metroloop_homeb_new_play_album
import com.metrolist.shared.generated.resources.metroloop_picks_used
import com.metrolist.shared.model.SongItem
import com.metrolist.shared.model.displayThumbnailUrl
import com.metrolist.shared.settings.HomeStyle
import com.metrolist.shared.ui.components.images.AsyncImage
import com.metrolist.shared.ui.metroloop.home.HomeLook
import com.metrolist.shared.ui.metroloop.home.homeFontFamily
import com.metrolist.shared.ui.metroloop.home.homeTitleFamily
import com.metrolist.shared.ui.metroloop.home.homeTitleSpacing
import org.jetbrains.compose.resources.stringResource

@Composable
fun HomeAUsed(
    area: HomeASlotArea,
    context: HomeAMusicContext,
) {
    val used = context.state.used
    if (used.isEmpty()) return
    val rows = used.take(usedRowCount(used))
    val metrics = area.metrics
    val look = context.look
    val actions = context.actions

    Box(Modifier.fillMaxSize()) {
        Text(
            text = stringResource(Res.string.metroloop_picks_used),
            color = look.ink,
            fontFamily = homeTitleFamily(HomeStyle.HOME_A),
            fontWeight = FontWeight.ExtraBold,
            fontSize = 22.sp,
            letterSpacing = homeTitleSpacing(HomeStyle.HOME_A, -0.02f).em,
            lineHeight = (HOME_A_HEADING_HEIGHT).sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier =
                Modifier
                    .padding(start = metrics.dp(HOME_A_SIDE_PADDING))
                    .semantics { heading() },
        )
        Column(
            Modifier
                .padding(top = metrics.dp(HOME_A_HEADING_HEIGHT + HOME_A_HEADING_GAP))
                .fillMaxWidth(),
        ) {
            rows.forEachIndexed { index, song ->
                UsedRow(
                    song = song,
                    index = index,
                    rows = rows,
                    metrics = metrics,
                    look = look,
                    actions = actions,
                )
            }
        }
    }
}

@Composable
private fun UsedRow(
    song: SongItem,
    index: Int,
    rows: List<SongItem>,
    metrics: HomeAMetrics,
    look: HomeLook,
    actions: HomeAActions,
) {
    val subtitle = usedSongLine(song)
    val rowDesc =
        if (subtitle.isEmpty()) {
            song.title
        } else {
            stringResource(Res.string.metroloop_homea_row_desc, song.title, subtitle)
        }
    val playLabel = stringResource(Res.string.metroloop_homeb_new_play_album, song.title)

    Row(
        Modifier
            .fillMaxWidth()
            .height(maxOf(metrics.dp(USED_A_ROW_HEIGHT), 48.dp))
            .semantics(mergeDescendants = true) {
                contentDescription = rowDesc
                role = Role.Button
            }.clickable(onClickLabel = playLabel) { actions.playSongs(rows, index) }
            .padding(horizontal = metrics.dp(USED_ROW_SIDE), vertical = metrics.dp(7f)),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        AsyncImage(
            url = song.displayThumbnailUrl,
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier =
                Modifier
                    .size(metrics.dp(USED_COVER_SIZE))
                    .clip(RoundedCornerShape(metrics.dp(USED_COVER_RADIUS)))
                    .background(look.panel),
        )
        Spacer(Modifier.width(metrics.dp(USED_ROW_GAP)))
        Column(Modifier.weight(1f)) {
            Text(
                text = song.title,
                color = look.ink,
                fontFamily = homeFontFamily(),
                fontWeight = FontWeight.Bold,
                fontSize = USED_TITLE_SP.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = subtitle,
                color = look.inkSoft,
                fontFamily = homeFontFamily(),
                fontWeight = FontWeight.Normal,
                fontSize = USED_SUBTITLE_SP.sp,
                lineHeight = (USED_SUBTITLE_SP * 1.4f).sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}
