/*
 * MetroLoop (Metrolist fork), GPL-3.0.
 * T61: "Three for today" in style A (measurements section 4). A card per pick in a fixed kind order, swiped left and
 * right; the corner says where you are, swiping never rejects anything, and "Not today" swaps the pick in place.
 * The card is white text on its own dark shade in every theme, and the date is the phone's.
 */

package com.metrolist.shared.ui.metroloop.home.a

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PageSize
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import com.metrolist.shared.generated.resources.Res
import com.metrolist.shared.generated.resources.metroloop_homea_play_item
import com.metrolist.shared.generated.resources.metroloop_homea_today_counter
import com.metrolist.shared.generated.resources.metroloop_picks_not_today
import com.metrolist.shared.generated.resources.metroloop_picks_today
import com.metrolist.shared.generated.resources.play
import com.metrolist.shared.model.AlbumItem
import com.metrolist.shared.model.EpisodeItem
import com.metrolist.shared.model.PlaylistItem
import com.metrolist.shared.model.SongItem
import com.metrolist.shared.model.YTItem
import com.metrolist.shared.model.displayThumbnailUrl
import com.metrolist.shared.model.toSongItem
import com.metrolist.shared.ui.components.images.AsyncImage
import com.metrolist.shared.ui.metroloop.home.b.TodayTap
import com.metrolist.shared.ui.metroloop.home.b.todayTap
import com.metrolist.shared.ui.metroloop.home.homeFontFamily
import com.metrolist.shared.ui.metroloop.home.picks.TodayPick
import com.metrolist.shared.ui.metroloop.home.picks.describe
import com.metrolist.shared.ui.navigation.LocalNavigator
import com.metrolist.shared.ui.navigation.Navigator
import com.metrolist.shared.ui.navigation.Screen
import com.metrolist.shared.ui.statistics.rememberStatisticsFormatter
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toLocalDateTime
import org.jetbrains.compose.resources.stringResource
import kotlin.time.Clock

/** The card's own colour behind its picture, and the shade over it: measurements section 4. */
private val CardSurface = Color(0xFF1B1B1F)
private val CardText = Color.White
private val CardReasonText = Color(0xE0FFFFFF)
private val CardShade =
    Brush.verticalGradient(
        0f to Color(0x66000000),
        0.26f to Color.Transparent,
        0.40f to Color.Transparent,
        0.82f to Color(0xE0000000),
    )
private val CardTextShadow = Shadow(Color(0x88000000), Offset(0f, 1f), 8f)
private val PlayButtonBackground = Color.White
private val PlayButtonText = Color(0xFF111111)
private val NotTodayBackground = Color(0x1FFFFFFF)

@Composable
fun HomeAToday(
    area: HomeASlotArea,
    context: HomeAMusicContext,
) {
    if (context.state.today.isEmpty()) return
    val cards = remember(context.state.today) { todayCards(context.state.today) }
    val metrics = area.metrics
    val look = context.look
    val actions = context.actions
    val navigator = LocalNavigator.current
    val formatter = rememberStatisticsFormatter()
    val date =
        remember(formatter) {
            formatter.date(
                Clock.System
                    .now()
                    .toLocalDateTime(TimeZone.currentSystemDefault())
                    .date,
            )
        }
    val pagerState = rememberPagerState { cards.size }

    // A replacement keeps the deck's length; should a kind be missing, stay on a card that still exists.
    LaunchedEffect(cards.size) {
        if (pagerState.currentPage > cards.lastIndex) {
            pagerState.scrollToPage(cards.lastIndex.coerceAtLeast(0))
        }
    }

    Box(Modifier.fillMaxSize()) {
        Text(
            text = stringResource(Res.string.metroloop_picks_today),
            color = look.ink,
            fontFamily = homeFontFamily(),
            fontWeight = FontWeight.ExtraBold,
            fontSize = 22.sp,
            letterSpacing = (-0.02).em,
            lineHeight = (HOME_A_HEADING_HEIGHT).sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier =
                Modifier
                    .padding(start = metrics.dp(HOME_A_SIDE_PADDING))
                    .semantics { heading() },
        )
        HorizontalPager(
            state = pagerState,
            pageSize = PageSize.Fixed(metrics.dp(TODAY_CARD_WIDTH)),
            contentPadding = PaddingValues(horizontal = metrics.dp(TODAY_CARD_SIDE)),
            key = { page -> cards[page].kind },
            modifier =
                Modifier
                    .padding(top = metrics.dp(HOME_A_HEADING_HEIGHT + HOME_A_HEADING_GAP))
                    .fillMaxWidth()
                    .height(metrics.dp(TODAY_A_CARD_HEIGHT)),
        ) { page ->
            val pick = cards.getOrNull(page) ?: return@HorizontalPager
            TodayCard(
                pick = pick,
                index = page,
                count = cards.size,
                date = date,
                metrics = metrics,
                actions = actions,
                navigator = navigator,
            )
        }
    }
}

@Composable
private fun TodayCard(
    pick: TodayPick,
    index: Int,
    count: Int,
    date: String,
    metrics: HomeAMetrics,
    actions: HomeAActions,
    navigator: Navigator,
) {
    val reason = pick.reason.describe()
    val title = pick.item.title
    val playLabel = stringResource(Res.string.metroloop_homea_play_item, title)
    val notTodayLabel = stringResource(Res.string.metroloop_picks_not_today)
    val corner = stringResource(Res.string.metroloop_homea_today_counter, index + 1, count)
    val fontFamily = homeFontFamily()
    val topLineStyle =
        TextStyle(
            fontFamily = fontFamily,
            fontWeight = FontWeight.Bold,
            fontSize = TODAY_TOP_LINE_SP.sp,
            lineHeight = (TODAY_TOP_LINE_SP * TODAY_TOP_LINE_LINE_FACTOR).sp,
            shadow = CardTextShadow,
        )

    Box(
        Modifier
            .fillMaxSize()
            .clip(RoundedCornerShape(metrics.dp(TODAY_CARD_RADIUS)))
            .background(CardSurface),
    ) {
        AsyncImage(
            url = pick.item.displayThumbnailUrl,
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize(),
        )
        Box(Modifier.fillMaxSize().background(CardShade))
        Row(
            Modifier
                .align(Alignment.TopStart)
                .fillMaxWidth()
                .padding(start = metrics.dp(TODAY_CARD_PAD), top = metrics.dp(TODAY_TOP_LINE_TOP), end = metrics.dp(TODAY_CARD_PAD)),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = date,
                style = topLineStyle,
                color = CardText,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f, fill = false),
            )
            Text(
                text = corner,
                style = topLineStyle,
                color = CardText,
                maxLines = 1,
            )
        }
        Column(
            Modifier
                .align(Alignment.BottomStart)
                .fillMaxWidth()
                .padding(start = metrics.dp(TODAY_CARD_PAD), end = metrics.dp(TODAY_CARD_PAD), bottom = metrics.dp(TODAY_CARD_PAD)),
        ) {
            Text(
                text = title,
                color = CardText,
                fontFamily = fontFamily,
                fontWeight = FontWeight.Black,
                fontSize = TODAY_TITLE_SP.sp,
                letterSpacing = (-0.05).em,
                lineHeight = (TODAY_TITLE_SP * TODAY_TITLE_LINE_FACTOR).sp,
                maxLines = TODAY_TITLE_MAX_LINES,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(metrics.dp(TODAY_TEXT_GAP)))
            Text(
                text = reason,
                color = CardReasonText,
                fontFamily = fontFamily,
                fontWeight = FontWeight.Normal,
                fontSize = TODAY_REASON_SP.sp,
                lineHeight = (TODAY_REASON_SP * TODAY_REASON_LINE_FACTOR).sp,
                maxLines = TODAY_REASON_MAX_LINES,
                overflow = TextOverflow.Ellipsis,
            )
            Row(
                Modifier.padding(top = metrics.dp(TODAY_BUTTONS_GAP)),
                horizontalArrangement = Arrangement.spacedBy(metrics.dp(10f)),
            ) {
                CardButton(
                    text = stringResource(Res.string.play),
                    background = PlayButtonBackground,
                    textColor = PlayButtonText,
                    label = playLabel,
                    metrics = metrics,
                    onClick = { playPick(pick, actions, navigator) },
                )
                CardButton(
                    text = notTodayLabel,
                    background = NotTodayBackground,
                    textColor = CardText,
                    label = notTodayLabel,
                    metrics = metrics,
                    onClick = { actions.notToday(pick.kind) },
                )
            }
        }
    }
}

@Composable
private fun CardButton(
    text: String,
    background: Color,
    textColor: Color,
    label: String,
    metrics: HomeAMetrics,
    onClick: () -> Unit,
) {
    Box(
        Modifier
            .height(metrics.dp(TODAY_BUTTON_HEIGHT))
            .widthIn(max = metrics.dp(TODAY_BUTTON_MAX_WIDTH))
            .clip(RoundedCornerShape(metrics.dp(TODAY_BUTTON_RADIUS)))
            .background(background)
            .semantics {
                contentDescription = label
                role = Role.Button
            }.clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = text,
            color = textColor,
            fontFamily = homeFontFamily(),
            fontWeight = FontWeight.Bold,
            fontSize = TODAY_REASON_SP.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(horizontal = metrics.dp(TODAY_BUTTON_SIDE)),
        )
    }
}

/** "Play" plays the pick itself; anything without a playable item opens the way its kind opens in style B. */
private fun playPick(
    pick: TodayPick,
    actions: HomeAActions,
    navigator: Navigator,
) {
    when (val item = pick.item) {
        is AlbumItem -> actions.playAlbum(item)
        is SongItem -> actions.playSongs(listOf(item), 0)
        is EpisodeItem -> item.toSongItem()?.let { actions.playSongs(listOf(it), 0) }
        is PlaylistItem -> navigator.navigate(Screen.Playlist(id = item.id, thumbnailHint = item.thumbnail))
        else -> openPick(pick, item, actions)
    }
}

private fun openPick(
    pick: TodayPick,
    item: YTItem,
    actions: HomeAActions,
) {
    when (todayTap(pick)) {
        TodayTap.OPEN_ALBUM -> actions.openAlbum(item.id)

        TodayTap.OPEN_ARTIST -> actions.openArtist(item.id)

        TodayTap.PLAY_SONG -> (item as? SongItem)?.let { actions.playSongs(listOf(it), 0) }

        // A page-backed item that is not a playlist has no playable song of its own here.
        TodayTap.OPEN_PLAYLIST -> Unit
    }
}
