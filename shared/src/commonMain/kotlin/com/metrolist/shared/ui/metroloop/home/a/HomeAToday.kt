/*
 * MetroLoop (Metrolist fork), GPL-3.0.
 * T61: "Three for today" in style A (measurements section 4). A card per pick in a fixed kind order, swiped left and
 * right; the corner says where you are, swiping never rejects anything, and "Not today" keeps the card in its place
 * with its buttons off until the replacement arrives (or the wait times out). The card is white text on its own dark
 * shade in every theme, and the date is the phone's, short and without a year.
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
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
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
import com.metrolist.shared.generated.resources.metroloop_homea_month_april
import com.metrolist.shared.generated.resources.metroloop_homea_month_august
import com.metrolist.shared.generated.resources.metroloop_homea_month_december
import com.metrolist.shared.generated.resources.metroloop_homea_month_february
import com.metrolist.shared.generated.resources.metroloop_homea_month_january
import com.metrolist.shared.generated.resources.metroloop_homea_month_july
import com.metrolist.shared.generated.resources.metroloop_homea_month_june
import com.metrolist.shared.generated.resources.metroloop_homea_month_march
import com.metrolist.shared.generated.resources.metroloop_homea_month_may
import com.metrolist.shared.generated.resources.metroloop_homea_month_november
import com.metrolist.shared.generated.resources.metroloop_homea_month_october
import com.metrolist.shared.generated.resources.metroloop_homea_month_september
import com.metrolist.shared.generated.resources.metroloop_homea_open
import com.metrolist.shared.generated.resources.metroloop_homea_today_counter
import com.metrolist.shared.generated.resources.metroloop_homea_today_date
import com.metrolist.shared.generated.resources.metroloop_homeb_new_play_album
import com.metrolist.shared.generated.resources.metroloop_homeb_web_open_artist
import com.metrolist.shared.generated.resources.metroloop_picks_not_today
import com.metrolist.shared.generated.resources.metroloop_picks_today
import com.metrolist.shared.generated.resources.metroloop_podcast_friday
import com.metrolist.shared.generated.resources.metroloop_podcast_monday
import com.metrolist.shared.generated.resources.metroloop_podcast_saturday
import com.metrolist.shared.generated.resources.metroloop_podcast_sunday
import com.metrolist.shared.generated.resources.metroloop_podcast_thursday
import com.metrolist.shared.generated.resources.metroloop_podcast_tuesday
import com.metrolist.shared.generated.resources.metroloop_podcast_wednesday
import com.metrolist.shared.generated.resources.play
import com.metrolist.shared.model.AlbumItem
import com.metrolist.shared.model.EpisodeItem
import com.metrolist.shared.model.PlaylistItem
import com.metrolist.shared.model.SongItem
import com.metrolist.shared.model.YTItem
import com.metrolist.shared.model.displayThumbnailUrl
import com.metrolist.shared.model.toSongItem
import com.metrolist.shared.ui.components.images.AsyncImage
import com.metrolist.shared.ui.metroloop.PressWaits
import com.metrolist.shared.ui.metroloop.home.b.TodayTap
import com.metrolist.shared.ui.metroloop.home.b.todayTap
import com.metrolist.shared.ui.metroloop.home.homeFontFamily
import com.metrolist.shared.ui.metroloop.home.picks.PickKind
import com.metrolist.shared.ui.metroloop.home.picks.TodayPick
import com.metrolist.shared.ui.metroloop.home.picks.describe
import com.metrolist.shared.ui.metroloop.home.sidewaysTextFactor
import com.metrolist.shared.ui.metroloop.movesWhileWaiting
import com.metrolist.shared.ui.navigation.LocalNavigator
import com.metrolist.shared.ui.navigation.Navigator
import com.metrolist.shared.ui.navigation.Screen
import kotlinx.coroutines.delay
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.DayOfWeek
import kotlinx.datetime.LocalDate
import kotlinx.datetime.Month
import kotlinx.datetime.TimeZone
import kotlinx.datetime.atStartOfDayIn
import kotlinx.datetime.plus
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
private val DisabledAlpha = 0.45f
private val MinimumButtonHeight = 48.dp

@Composable
fun HomeAToday(
    area: HomeASlotArea,
    context: HomeAMusicContext,
) {
    val pending = HomeATodayPending.state.value
    var timeoutTick by remember { mutableIntStateOf(0) }
    val nowMs =
        remember(pending, timeoutTick) {
            if (pending == null) 0L else Clock.System.now().toEpochMilliseconds()
        }

    // A pending card must not outlive the page: leaving Home drops it instead of keeping a dead section.
    DisposableEffect(Unit) {
        onDispose { HomeATodayPending.state.value = null }
    }
    LaunchedEffect(pending) {
        if (pending != null) {
            delay(TODAY_NOT_TODAY_TIMEOUT_MS)
            timeoutTick++
        }
    }

    val base = todayDeck(context.state.today, pending, page = 0, nowMs)
    if (base.cards.isEmpty()) {
        // The timeout left nothing to draw: clear the pending mark so the page can drop the section as style B does.
        LaunchedEffect(Unit) { HomeATodayPending.state.value = null }
        return
    }
    val pagerState = rememberPagerState { base.cards.size }
    val deck = todayDeck(context.state.today, pending, pagerState.currentPage, nowMs)
    LaunchedEffect(deck.pendingKind) {
        if (deck.pendingKind == null && HomeATodayPending.state.value != null) {
            HomeATodayPending.state.value = null
        }
    }

    val metrics = area.metrics
    val look = context.look
    val actions = context.actions
    val navigator = LocalNavigator.current
    val date = todayDateText(rememberTodayDate())
    // MetroLoop: T138 a phone held sideways has a wide, low card.
    val sideways = area.sideways
    val textFactor = sidewaysTextFactor(LocalDensity.current.fontScale, metrics.scale)
    val size = remember(sideways?.width, textFactor) { sideways?.let { todayASidewaysCard(it.width, textFactor) } ?: TodayAUprightCard }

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
                    .padding(start = metrics.dp(size.headingLeft), end = metrics.dp(sideways?.headingReserve ?: 0f))
                    .semantics { heading() },
        )
        HorizontalPager(
            state = pagerState,
            pageSize = PageSize.Fixed(metrics.dp(size.width)),
            contentPadding = PaddingValues(horizontal = metrics.dp(size.side)),
            pageSpacing = metrics.dp(TODAY_CARD_GAP),
            key = { page -> deck.cards[page].kind },
            modifier =
                Modifier
                    .padding(top = metrics.dp(size.top))
                    .fillMaxWidth()
                    .height(metrics.dp(size.height)),
        ) { page ->
            val pick = deck.cards.getOrNull(page) ?: return@HorizontalPager
            TodayCard(
                pick = pick,
                index = page,
                count = deck.cards.size,
                pendingKind = deck.pendingKind,
                date = date,
                metrics = metrics,
                size = size,
                actions = actions,
                navigator = navigator,
                onNotToday = {
                    if (HomeATodayPending.state.value == null) {
                        HomeATodayPending.state.value =
                            TodayPending(pick, Clock.System.now().toEpochMilliseconds())
                        actions.notToday(pick.kind)
                    }
                },
                modifier = if (page == pagerState.currentPage) Modifier else Modifier.clearAndSetSemantics { },
            )
        }
    }
}

@Composable
private fun TodayCard(
    pick: TodayPick,
    index: Int,
    count: Int,
    pendingKind: PickKind?,
    date: String,
    metrics: HomeAMetrics,
    size: TodayACardSize,
    actions: HomeAActions,
    navigator: Navigator,
    onNotToday: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val reason = pick.reason.describe()
    val title = pick.item.title
    val playable = pick.item is AlbumItem || pick.item is SongItem || pick.item is EpisodeItem
    val actionLabel =
        if (playable) {
            stringResource(Res.string.metroloop_homeb_new_play_album, title)
        } else {
            stringResource(Res.string.metroloop_homeb_web_open_artist, title)
        }
    val notTodayLabel = stringResource(Res.string.metroloop_picks_not_today)
    val counter = todayCounter(index, count)
    val corner = stringResource(Res.string.metroloop_homea_today_counter, counter.first, counter.second)
    val fontFamily = homeFontFamily()
    val topLineStyle =
        TextStyle(
            fontFamily = fontFamily,
            fontWeight = FontWeight.Bold,
            fontSize = TODAY_TOP_LINE_SP.sp,
            lineHeight = (TODAY_TOP_LINE_SP * TODAY_TOP_LINE_LINE_FACTOR).sp,
            shadow = CardTextShadow,
        )
    val replacing = pendingKind == pick.kind

    Box(
        modifier
            .fillMaxSize()
            .clip(RoundedCornerShape(metrics.dp(size.radius)))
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
                .padding(start = metrics.dp(TODAY_CARD_PAD), top = metrics.dp(size.topLineTop), end = metrics.dp(TODAY_CARD_PAD)),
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
                .padding(start = metrics.dp(TODAY_CARD_PAD), end = metrics.dp(TODAY_CARD_PAD), bottom = metrics.dp(size.bottomPad)),
        ) {
            Text(
                text = title,
                color = CardText,
                fontFamily = fontFamily,
                fontWeight = FontWeight.Black,
                fontSize = size.titleSp.sp,
                letterSpacing = (-0.05).em,
                lineHeight = (size.titleSp * TODAY_TITLE_LINE_FACTOR).sp,
                maxLines = size.titleLines,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(metrics.dp(size.textGap)))
            Text(
                text = reason,
                color = CardReasonText,
                fontFamily = fontFamily,
                fontWeight = FontWeight.Normal,
                fontSize = TODAY_REASON_SP.sp,
                lineHeight = (TODAY_REASON_SP * TODAY_REASON_LINE_FACTOR).sp,
                maxLines = size.reasonLines,
                overflow = TextOverflow.Ellipsis,
            )
            Row(
                Modifier.padding(top = metrics.dp(size.buttonsGap)),
                horizontalArrangement = Arrangement.spacedBy(metrics.dp(10f)),
            ) {
                CardButton(
                    text = stringResource(if (playable) Res.string.play else Res.string.metroloop_homea_open),
                    background = PlayButtonBackground,
                    textColor = PlayButtonText,
                    label = actionLabel,
                    enabled = !replacing,
                    metrics = metrics,
                    height = size.buttonHeight,
                    waiting = PressWaits.key == pick.item.id,
                    onClick = {
                        if (playable) {
                            playPick(pick, actions)
                        } else {
                            openPick(pick, pick.item, actions, navigator)
                        }
                    },
                )
                CardButton(
                    text = notTodayLabel,
                    background = NotTodayBackground,
                    textColor = CardText,
                    label = notTodayLabel,
                    enabled = pendingKind == null,
                    metrics = metrics,
                    height = size.buttonHeight,
                    onClick = onNotToday,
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
    enabled: Boolean,
    metrics: HomeAMetrics,
    height: Float,
    waiting: Boolean = false,
    onClick: () -> Unit,
) {
    Box(
        Modifier
            .movesWhileWaiting(waiting, slate = false)
            .height(maxOf(metrics.dp(height), MinimumButtonHeight))
            .widthIn(min = MinimumButtonHeight, max = metrics.dp(TODAY_BUTTON_MAX_WIDTH))
            .alpha(if (enabled) 1f else DisabledAlpha)
            .clip(RoundedCornerShape(metrics.dp(TODAY_BUTTON_RADIUS)))
            .background(background)
            .semantics {
                contentDescription = label
                role = Role.Button
            }.clickable(enabled = enabled, onClick = onClick),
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

/** Playable picks play themselves; an artist or a page-backed pick opens what style B opens for the same pick. */
private fun playPick(
    pick: TodayPick,
    actions: HomeAActions,
) {
    when (val item = pick.item) {
        is AlbumItem -> actions.playAlbum(item)
        is SongItem -> actions.playSongs(listOf(item), 0)
        is EpisodeItem -> item.toSongItem()?.let { actions.playSongs(listOf(it), 0) }
        else -> Unit
    }
}

private fun openPick(
    pick: TodayPick,
    item: YTItem,
    actions: HomeAActions,
    navigator: Navigator,
) {
    when (todayTap(pick)) {
        TodayTap.OPEN_ALBUM -> {
            actions.openAlbum(item.id)
        }

        TodayTap.OPEN_ARTIST -> {
            actions.openArtist(item.id)
        }

        TodayTap.PLAY_SONG -> {
            (item as? SongItem)?.let { actions.playSongs(listOf(it), 0) }
        }

        TodayTap.OPEN_PLAYLIST -> {
            if (item is PlaylistItem) {
                navigator.navigate(Screen.Playlist(id = item.id, thumbnailHint = item.thumbnail))
            }
        }
    }
}

/** The phone's local day, moved on at midnight while Home stays open. */
@Composable
private fun rememberTodayDate(): LocalDate {
    var date by remember {
        mutableStateOf(
            Clock.System
                .now()
                .toLocalDateTime(TimeZone.currentSystemDefault())
                .date,
        )
    }
    LaunchedEffect(Unit) {
        while (true) {
            val now = Clock.System.now()
            val zone = TimeZone.currentSystemDefault()
            val nextMidnight =
                now
                    .toLocalDateTime(zone)
                    .date
                    .plus(1, DateTimeUnit.DAY)
                    .atStartOfDayIn(zone)
            delay((nextMidnight - now).inWholeMilliseconds.coerceAtLeast(1_000L))
            date =
                Clock.System
                    .now()
                    .toLocalDateTime(TimeZone.currentSystemDefault())
                    .date
        }
    }
    return date
}

/** Short date with no year, ordered by the translation: weekday, day number, month. */
@Composable
private fun todayDateText(date: LocalDate): String {
    val weekday =
        when (date.dayOfWeek) {
            DayOfWeek.MONDAY -> stringResource(Res.string.metroloop_podcast_monday)
            DayOfWeek.TUESDAY -> stringResource(Res.string.metroloop_podcast_tuesday)
            DayOfWeek.WEDNESDAY -> stringResource(Res.string.metroloop_podcast_wednesday)
            DayOfWeek.THURSDAY -> stringResource(Res.string.metroloop_podcast_thursday)
            DayOfWeek.FRIDAY -> stringResource(Res.string.metroloop_podcast_friday)
            DayOfWeek.SATURDAY -> stringResource(Res.string.metroloop_podcast_saturday)
            DayOfWeek.SUNDAY -> stringResource(Res.string.metroloop_podcast_sunday)
        }
    val month =
        when (date.month) {
            Month.JANUARY -> stringResource(Res.string.metroloop_homea_month_january)
            Month.FEBRUARY -> stringResource(Res.string.metroloop_homea_month_february)
            Month.MARCH -> stringResource(Res.string.metroloop_homea_month_march)
            Month.APRIL -> stringResource(Res.string.metroloop_homea_month_april)
            Month.MAY -> stringResource(Res.string.metroloop_homea_month_may)
            Month.JUNE -> stringResource(Res.string.metroloop_homea_month_june)
            Month.JULY -> stringResource(Res.string.metroloop_homea_month_july)
            Month.AUGUST -> stringResource(Res.string.metroloop_homea_month_august)
            Month.SEPTEMBER -> stringResource(Res.string.metroloop_homea_month_september)
            Month.OCTOBER -> stringResource(Res.string.metroloop_homea_month_october)
            Month.NOVEMBER -> stringResource(Res.string.metroloop_homea_month_november)
            Month.DECEMBER -> stringResource(Res.string.metroloop_homea_month_december)
        }
    return stringResource(Res.string.metroloop_homea_today_date, weekday, date.day, month)
}
