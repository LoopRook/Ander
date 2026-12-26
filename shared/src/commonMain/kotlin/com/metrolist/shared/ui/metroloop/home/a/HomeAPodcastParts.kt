/*
 * MetroLoop (Metrolist fork), GPL-3.0.
 * T63: style A's podcast parts (research/style-a-measurements.md section 10): Carry on with the Also unfinished row, the
 * How long panel whose colour comes from the picked episode's cover, and Your shows (T80: grouped by day, part-played rows
 * and the merged Library chips, no separate New episodes part). The page draws the title and places each part; this file
 * only fills its slot. Card and panel text is white in every theme.
 */

package com.metrolist.shared.ui.metroloop.home.a

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.indication
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import com.metrolist.shared.generated.resources.Res
import com.metrolist.shared.generated.resources.metroloop_homea_also_unfinished
import com.metrolist.shared.generated.resources.metroloop_homea_carry_on
import com.metrolist.shared.generated.resources.metroloop_homea_carry_on_show
import com.metrolist.shared.generated.resources.metroloop_homea_put_on_top
import com.metrolist.shared.generated.resources.metroloop_homea_show_new
import com.metrolist.shared.generated.resources.metroloop_podcast_day_and_time
import com.metrolist.shared.generated.resources.metroloop_podcast_min
import com.metrolist.shared.generated.resources.metroloop_podcast_min_left
import com.metrolist.shared.generated.resources.metroloop_podcast_minutes
import com.metrolist.shared.generated.resources.metroloop_podcast_nothing_15
import com.metrolist.shared.generated.resources.metroloop_podcast_nothing_30
import com.metrolist.shared.generated.resources.metroloop_podcast_nothing_60
import com.metrolist.shared.generated.resources.metroloop_podcast_play
import com.metrolist.shared.generated.resources.metroloop_podcast_shows_heading
import com.metrolist.shared.generated.resources.metroloop_podcast_time_15
import com.metrolist.shared.generated.resources.metroloop_podcast_time_30
import com.metrolist.shared.generated.resources.metroloop_podcast_time_60
import com.metrolist.shared.generated.resources.metroloop_podcast_time_heading
import com.metrolist.shared.generated.resources.metroloop_podcast_try_15
import com.metrolist.shared.generated.resources.metroloop_podcast_try_30
import com.metrolist.shared.generated.resources.metroloop_podcast_try_60
import com.metrolist.shared.model.PodcastItem
import com.metrolist.shared.model.displayThumbnailUrl
import com.metrolist.shared.settings.HomeShowsLookA
import com.metrolist.shared.settings.HomeStyle
import com.metrolist.shared.ui.components.images.AsyncImage
import com.metrolist.shared.ui.icons.MetrolistIcons
import com.metrolist.shared.ui.metroloop.home.HomeLook
import com.metrolist.shared.ui.metroloop.home.b.PODCAST_CARRY_MAX
import com.metrolist.shared.ui.metroloop.home.b.PodcastTimeMemory
import com.metrolist.shared.ui.metroloop.home.b.dayWord
import com.metrolist.shared.ui.metroloop.home.b.dayWordText
import com.metrolist.shared.ui.metroloop.home.b.rememberCoverColour
import com.metrolist.shared.ui.metroloop.home.b.showName
import com.metrolist.shared.ui.metroloop.home.b.swapLead
import com.metrolist.shared.ui.metroloop.home.b.timePanelMinutes
import com.metrolist.shared.ui.metroloop.home.b.wholeMinutes
import com.metrolist.shared.ui.metroloop.home.homeFontFamily
import com.metrolist.shared.ui.metroloop.home.homeTitleFamily
import com.metrolist.shared.ui.metroloop.home.homeTitleSpacing
import com.metrolist.shared.ui.metroloop.home.podcasts.Episode
import com.metrolist.shared.ui.metroloop.home.podcasts.MarkPlayedMenu
import com.metrolist.shared.ui.metroloop.home.podcasts.ShowsMetrics
import com.metrolist.shared.ui.metroloop.home.podcasts.TimeChoice
import com.metrolist.shared.ui.metroloop.home.podcasts.canMarkPlayed
import com.metrolist.shared.ui.metroloop.home.podcasts.leftMs
import com.metrolist.shared.ui.metroloop.home.podcasts.markPlayedAction
import com.metrolist.shared.ui.metroloop.home.podcasts.nothingNewDays
import com.metrolist.shared.ui.metroloop.home.podcasts.swipeAwayToPlayed
import com.metrolist.shared.ui.metroloop.home.podcasts.swipeThresholdDp
import com.metrolist.shared.ui.metroloop.home.podcasts.tryNextChoice
import com.metrolist.shared.ui.metroloop.home.sidewaysTouch
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toLocalDateTime
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource
import kotlin.time.Clock

// The card and the How long panel are pictures or their cover in every theme, so their text is fixed white.
private val CardInk = Color.White
private val CardInkSoft = Color(0xD0FFFFFF)
private val CardTrack = Color(0x3DFFFFFF)
private val PanelButtonFill = Color(0x21FFFFFF)
private val PanelOnButton = Color(0xFF111111)
private val CaptionInk = Color(0xFF16171A)
private val CaptionInkSoft = Color(0xFF4A4D55)
private val CaptionLight = Color.White
private val CaptionDark = Color(0xFFF2F1EE)
private val BadgeLight = Color(0xFF141416)
private val ProgressLight = Color(0xFF141416)
private val ProgressLightTrack = Color(0x26141416)

/** The shade on the Carry on picture: transparent to 20%, near black from 80% (measurements section 10). */
private val CardShade =
    Brush.verticalGradient(
        0f to Color.Transparent,
        0.2f to Color.Transparent,
        0.8f to Color(0xE0000000),
        1f to Color(0xE0000000),
    )

/**
 * The card's and the Also row's shared order: ids only, so a refreshed episode is drawn with its fresh time left. The
 * two parts are separate slots in style A, so the order they swap lives here (style B keeps it inside its one part).
 * Nothing here writes while composition runs: each slot remembers the current ids in a [SideEffect], and reads the
 * order only through [resolve].
 */
private object PodcastACarryOrderMemory {
    private var ids: List<String> = emptyList()
    private var order by mutableStateOf(emptyList<String>())

    /** The order for [episodes], reset to the first [PODCAST_CARRY_MAX] when the ids changed in the last effect. */
    fun resolve(episodes: List<Episode>): List<String> {
        val top = carryTopIds(episodes)
        return if (top == ids) order else top
    }

    /** Told after composition which episodes are on offer; an empty list (or a new set) resets the order. */
    fun remember(episodes: List<Episode>) {
        val top = carryTopIds(episodes)
        if (top != ids) {
            ids = top
            order = top
        }
    }

    /** Puts the episode at [index] into the card, as the mockup does with no transition. */
    fun swap(
        episodes: List<Episode>,
        index: Int,
    ) {
        val top = carryTopIds(episodes)
        if (top != ids) {
            ids = top
            order = top
        }
        order = swapLead(order, index)
    }

    private fun carryTopIds(episodes: List<Episode>): List<String> = episodes.take(PODCAST_CARRY_MAX).map { it.song.id }
}

@Composable
internal fun PodcastACarryOn(
    area: HomeASlotArea,
    context: HomeAPodcastContext,
) {
    val episodes = context.state.carryOn
    SideEffect { PodcastACarryOrderMemory.remember(episodes) }
    if (episodes.isEmpty()) return
    val lead = podcastACarryShown(episodes, PodcastACarryOrderMemory.resolve(episodes)).firstOrNull() ?: return
    val metrics = area.metrics
    val minutes = wholeMinutes(lead.leftMs)
    val show = lead.showName()
    val label =
        if (show.isBlank()) {
            stringResource(Res.string.metroloop_homea_carry_on)
        } else {
            stringResource(Res.string.metroloop_homea_carry_on_show, show)
        }
    Box(Modifier.fillMaxSize()) {
        Box(
            Modifier
                .offset(x = metrics.dp(PODCAST_A_CARRY_LEFT))
                .size(width = metrics.dp(PODCAST_A_CARRY_WIDTH), height = metrics.dp(PODCAST_A_CARRY_HEIGHT))
                .clip(RoundedCornerShape(metrics.dp(PODCAST_A_CARRY_RADIUS)))
                // T80: a swipe either way marks the episode played; TalkBack gets "Mark as played" as an action.
                .swipeAwayToPlayed(
                    enabled = canMarkPlayed(lead),
                    resetKey = lead.song.id,
                    thresholdDp = swipeThresholdDp(metrics.scale),
                    animationsOn = context.animationsOn,
                    onPlayed = { context.swipes.markPlayed(lead) },
                ).markPlayedAction(canMarkPlayed(lead)) { context.swipes.markPlayed(lead) },
        ) {
            AsyncImage(
                url = lead.song.displayThumbnailUrl,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
            Box(Modifier.fillMaxSize().background(CardShade))
            Column(
                Modifier
                    .align(Alignment.BottomStart)
                    .fillMaxWidth()
                    .padding(
                        start = metrics.dp(PODCAST_A_CARRY_PAD),
                        end = metrics.dp(PODCAST_A_CARRY_PAD),
                        bottom = metrics.dp(PODCAST_A_CARRY_PAD),
                    ).semantics(mergeDescendants = true) {},
            ) {
                Text(
                    text = label,
                    color = CardInkSoft,
                    fontFamily = homeFontFamily(),
                    fontWeight = FontWeight.Normal,
                    fontSize = 13.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = lead.song.title,
                    color = CardInk,
                    fontFamily = homeTitleFamily(HomeStyle.HOME_A),
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = 28.sp,
                    lineHeight = (28f * 1.08f).sp,
                    letterSpacing = homeTitleSpacing(HomeStyle.HOME_A, -0.035f).em,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier =
                        Modifier
                            .padding(
                                top = metrics.dp(2f),
                                end = metrics.dp(PODCAST_A_CARRY_TITLE_CLEAR),
                                bottom = metrics.dp(14f),
                            ),
                )
                Box(
                    Modifier
                        .fillMaxWidth()
                        .height(metrics.dp(PODCAST_A_PROGRESS_HEIGHT))
                        .clip(RoundedCornerShape(metrics.dp(PODCAST_A_PROGRESS_RADIUS)))
                        .background(CardTrack),
                ) {
                    Box(
                        Modifier
                            .fillMaxHeight()
                            .fillMaxWidth(podcastAHeardShare(lead))
                            .background(CardInk),
                    )
                }
                if (minutes != null) {
                    Text(
                        text = stringResource(Res.string.metroloop_podcast_min_left, minutes),
                        color = CardInkSoft,
                        fontFamily = homeFontFamily(),
                        fontWeight = FontWeight.Normal,
                        fontSize = 13.sp,
                        maxLines = 1,
                        modifier = Modifier.padding(top = metrics.dp(8f)),
                    )
                }
            }
            PlayCircle(
                size = PODCAST_A_CARRY_PLAY,
                metrics = area.metrics,
                episode = lead,
                action = context.actions,
                modifier =
                    Modifier
                        .align(Alignment.BottomEnd)
                        .padding(
                            end = metrics.dp(PODCAST_A_CARRY_PLAY_RIGHT),
                            bottom = metrics.dp(PODCAST_A_CARRY_PLAY_BOTTOM),
                        ),
            )
        }
    }
}

/**
 * T138: the same episode on a phone held sideways: one card from [top] (under the round buttons, T146) to the mini player, the show
 * at its top and the title, the minutes and play at its bottom. "Carry on" stands above it as a heading. Swiping it away marks it
 * played, as upright.
 */
@Composable
internal fun PodcastACarryOnSideways(
    metrics: HomeAMetrics,
    context: HomeAPodcastContext,
    top: Float,
) {
    val episodes = context.state.carryOn
    SideEffect { PodcastACarryOrderMemory.remember(episodes) }
    val lead = podcastACarryShown(episodes, PodcastACarryOrderMemory.resolve(episodes)).firstOrNull() ?: return
    val minutes = wholeMinutes(lead.leftMs)
    val show = lead.showName()
    Box(
        Modifier
            .offset(x = metrics.dp(PODCAST_A_CARRY_LEFT), y = metrics.dp(top))
            .size(width = metrics.dp(364f), height = metrics.dp(CARRY_SIDEWAYS_BOTTOM - top))
            .clip(RoundedCornerShape(metrics.dp(PODCAST_A_CARRY_RADIUS)))
            .swipeAwayToPlayed(
                enabled = canMarkPlayed(lead),
                resetKey = lead.song.id,
                thresholdDp = swipeThresholdDp(metrics.scale),
                animationsOn = context.animationsOn,
                onPlayed = { context.swipes.markPlayed(lead) },
            ).markPlayedAction(canMarkPlayed(lead)) { context.swipes.markPlayed(lead) },
    ) {
        AsyncImage(
            url = lead.song.displayThumbnailUrl,
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize(),
        )
        Box(Modifier.fillMaxSize().background(CardTopShade))
        Box(Modifier.fillMaxSize().background(CardShade))
        Text(
            text = show,
            color = CardInk,
            fontFamily = homeFontFamily(),
            fontWeight = FontWeight.Bold,
            fontSize = 14.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(horizontal = metrics.dp(PODCAST_A_CARRY_PAD), vertical = metrics.dp(18f)),
        )
        Column(
            Modifier
                .align(Alignment.BottomStart)
                .fillMaxWidth()
                .padding(start = metrics.dp(PODCAST_A_CARRY_PAD), end = metrics.dp(98f), bottom = metrics.dp(18f))
                .semantics(mergeDescendants = true) {},
        ) {
            Text(
                text = lead.song.title,
                color = CardInk,
                fontFamily = homeTitleFamily(HomeStyle.HOME_A),
                fontWeight = FontWeight.Black,
                fontSize = 32.sp,
                lineHeight = 33.sp,
                letterSpacing = homeTitleSpacing(HomeStyle.HOME_A, -0.045f).em,
                maxLines = 3,
                overflow = TextOverflow.Ellipsis,
            )
            if (minutes != null) {
                Text(
                    text = stringResource(Res.string.metroloop_podcast_min_left, minutes),
                    color = CardInk,
                    fontFamily = homeFontFamily(),
                    fontWeight = FontWeight.Normal,
                    fontSize = 14.sp,
                    maxLines = 1,
                    modifier = Modifier.padding(top = metrics.dp(6f)),
                )
            }
        }
        val touch = sidewaysTouch(CARRY_SIDEWAYS_PLAY, metrics.scale, CARRY_SIDEWAYS_PLAY + 2 * CARRY_SIDEWAYS_PLAY_PAD)
        val pad = metrics.dp(CARRY_SIDEWAYS_PLAY_PAD - (touch - CARRY_SIDEWAYS_PLAY) / 2f)
        PlayCircle(
            size = CARRY_SIDEWAYS_PLAY,
            metrics = metrics,
            episode = lead,
            action = context.actions,
            modifier = Modifier.align(Alignment.BottomEnd).padding(end = pad, bottom = pad),
            touch = touch,
        )
    }
}

/** The sideways card's play button and its room to the card's edges. T146: the touch area grows into that room. */
internal const val CARRY_SIDEWAYS_PLAY = 64f
internal const val CARRY_SIDEWAYS_PLAY_PAD = 18f

/** Where the sideways card ends, in the fixed column's units. */
private const val CARRY_SIDEWAYS_BOTTOM = 325f

/** T138: keeps the line at the top of the sideways card readable on a light cover. */
private val CardTopShade = Brush.verticalGradient(0f to Color(0x66000000), 0.3f to Color.Transparent)

@Composable
internal fun PodcastAAlso(
    area: HomeASlotArea,
    context: HomeAPodcastContext,
) {
    val episodes = context.state.carryOn
    SideEffect { PodcastACarryOrderMemory.remember(episodes) }
    if (episodes.size <= 1) return
    val rows = podcastAAlsoRow(episodes, PodcastACarryOrderMemory.resolve(episodes))
    if (rows.isEmpty()) return
    val look = context.look
    val metrics = area.metrics
    Box(Modifier.fillMaxSize()) {
        PodcastAHeading(stringResource(Res.string.metroloop_homea_also_unfinished), look, metrics)
        Row(
            Modifier
                .offset(y = metrics.dp(PODCAST_A_ROW_TOP))
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = metrics.dp(PODCAST_A_SIDE)),
            horizontalArrangement = Arrangement.spacedBy(metrics.dp(PODCAST_A_ROW_GAP)),
        ) {
            rows.forEachIndexed { index, episode ->
                AlsoCard(
                    episode = episode,
                    look = look,
                    metrics = metrics,
                    onClick = { PodcastACarryOrderMemory.swap(episodes, index + 1) },
                    onPlayed = { context.swipes.markPlayed(episode) },
                )
            }
        }
    }
}

@Composable
@OptIn(ExperimentalFoundationApi::class)
private fun AlsoCard(
    episode: Episode,
    look: HomeLook,
    metrics: HomeAMetrics,
    onClick: () -> Unit,
    onPlayed: () -> Unit,
) {
    val label = stringResource(Res.string.metroloop_homea_put_on_top, episode.song.title)
    val minutes = wholeMinutes(episode.leftMs)
    // T80: this row scrolls sideways, so a sideways swipe would fight the scroll. A long press opens "Mark as played".
    var menu by remember { mutableStateOf(false) }
    val canMark = canMarkPlayed(episode)
    Column(
        Modifier
            .width(metrics.dp(PODCAST_A_ALSO_ITEM))
            .semantics { contentDescription = label }
            .markPlayedAction(canMark, onPlayed)
            .combinedClickable(role = Role.Button, onClick = onClick, onLongClick = if (canMark) ({ menu = true }) else null),
    ) {
        MarkPlayedMenu(expanded = menu, onDismiss = { menu = false }, onPlayed = onPlayed)
        AsyncImage(
            url = episode.song.displayThumbnailUrl,
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier =
                Modifier
                    .size(metrics.dp(PODCAST_A_ALSO_COVER))
                    .clip(RoundedCornerShape(metrics.dp(PODCAST_A_ALSO_COVER_RADIUS)))
                    .clearAndSetSemantics {},
        )
        Text(
            text = episode.song.title,
            color = look.ink,
            fontFamily = homeFontFamily(),
            fontWeight = FontWeight.Bold,
            fontSize = 14.5.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(top = metrics.dp(8f)).clearAndSetSemantics {},
        )
        Box(
            Modifier
                .padding(top = metrics.dp(8f))
                .fillMaxWidth()
                .height(metrics.dp(PODCAST_A_ALSO_BAR_HEIGHT))
                .clip(RoundedCornerShape(metrics.dp(PODCAST_A_ALSO_BAR_HEIGHT / 2f)))
                .background(progressTrack(look))
                .clearAndSetSemantics {},
        ) {
            Box(
                Modifier
                    .fillMaxHeight()
                    .fillMaxWidth(podcastAHeardShare(episode))
                    .background(progressFill(look)),
            )
        }
        if (minutes != null) {
            Text(
                text = stringResource(Res.string.metroloop_podcast_min_left, minutes),
                color = look.inkSoft,
                fontFamily = homeFontFamily(),
                fontWeight = FontWeight.Normal,
                fontSize = 13.sp,
                maxLines = 1,
                modifier = Modifier.padding(top = metrics.dp(5f)).clearAndSetSemantics {},
            )
        }
    }
}

@Composable
internal fun PodcastAHowLong(
    area: HomeASlotArea,
    context: HomeAPodcastContext,
) {
    val look = context.look
    val metrics = area.metrics
    var choice by remember { mutableStateOf(PodcastTimeMemory.last) }
    // The offer depends on what the phone knows, so it is asked again when that changes (as style B does).
    val offer = remember(choice, context.state) { context.actions.fits(choice) }
    // T77: an empty panel offers the next longer time that has something to play.
    val tryNext = remember(choice, context.state) { tryNextChoice(choice) { context.actions.fits(it) } }
    val shows = ShowsMetrics(metrics.scale, LocalDensity.current.fontScale)
    val cover = offer?.song?.displayThumbnailUrl
    val panelColour =
        podcastAPanelColor(
            rememberCoverColour(cover, look.panelDark),
        )
    val panel by animateColorAsState(
        targetValue = panelColour,
        animationSpec = if (area.animationsOn) tween(350) else snap(),
        label = "podcastAPanel",
    )
    Box(Modifier.fillMaxSize()) {
        PodcastAHeading(stringResource(Res.string.metroloop_podcast_time_heading), look, metrics)
        Column(
            Modifier
                .offset(x = metrics.dp(PODCAST_A_PANEL_LEFT), y = metrics.dp(PODCAST_A_ROW_TOP))
                .size(width = metrics.dp(PODCAST_A_PANEL_WIDTH), height = metrics.dp(podcastAPanelHeight(shows, context.emptyLines)))
                .clip(RoundedCornerShape(metrics.dp(PODCAST_A_PANEL_RADIUS)))
                .background(panel)
                .padding(metrics.dp(PODCAST_A_PANEL_PAD)),
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(metrics.dp(PODCAST_A_FIT_GAP))) {
                for (panelChoice in TimeChoice.entries) {
                    FitButton(
                        choice = panelChoice,
                        chosen = panelChoice == choice,
                        metrics = metrics,
                        modifier = Modifier.weight(1f),
                        onChoose = {
                            choice = panelChoice
                            PodcastTimeMemory.last = panelChoice
                            context.actions.choose(panelChoice)
                        },
                    )
                }
            }
            Spacer(Modifier.height(metrics.dp(PODCAST_A_PANEL_GAP)))
            if (offer == null) {
                val message =
                    stringResource(
                        when (choice) {
                            TimeChoice.FIFTEEN -> Res.string.metroloop_podcast_nothing_15
                            TimeChoice.THIRTY -> Res.string.metroloop_podcast_nothing_30
                            TimeChoice.HOUR_PLUS -> Res.string.metroloop_podcast_nothing_60
                        },
                    )
                val emptySp = shows.sp(PODCAST_A_EMPTY_SP)
                BasicText(
                    text = message,
                    style =
                        TextStyle(
                            color = CardInk,
                            fontFamily = homeTitleFamily(HomeStyle.HOME_A),
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = emptySp.sp,
                            lineHeight = (emptySp * PODCAST_A_EMPTY_LINE).sp,
                            letterSpacing = homeTitleSpacing(HomeStyle.HOME_A, -0.04f).em,
                        ),
                    // The panel was measured from these very lines (rememberAEmptyLines), so nothing is cut or shrunk. If a
                    // real render is ever taller than that count, the last line ends in an ellipsis instead of a hard clip.
                    maxLines = context.emptyLines.message,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(top = metrics.dp(PODCAST_A_EMPTY_TOP)),
                )
                if (tryNext != null) {
                    Spacer(Modifier.height(metrics.dp(PODCAST_A_EMPTY_GAP)))
                    TryButton(tryNext, shows, metrics, context.emptyLines.tryLabel) {
                        choice = tryNext
                        PodcastTimeMemory.last = tryNext
                        context.actions.choose(tryNext)
                    }
                }
            } else {
                HowLongResult(
                    episode = offer,
                    metrics = metrics,
                    action = context.actions,
                )
            }
        }
    }
}

/** The empty panel's one button, "Try 30 minutes": a white pill, as tall as its label's real lines need, never under 48 dp. */
@Composable
private fun TryButton(
    next: TimeChoice,
    shows: ShowsMetrics,
    metrics: HomeAMetrics,
    lines: Int,
    onClick: () -> Unit,
) {
    val text = stringResource(tryLabelRes(next))
    val sp = shows.sp(PODCAST_A_TRY_SP)
    Box(
        Modifier
            .height(metrics.dp(podcastATryHeight(shows, lines)))
            .clip(RoundedCornerShape(percent = 50))
            .background(Color.White)
            .semantics { contentDescription = text }
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = metrics.dp(PODCAST_A_TRY_PAD)),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = text,
            color = PanelOnButton,
            fontFamily = homeFontFamily(),
            fontWeight = FontWeight.Bold,
            fontSize = sp.sp,
            lineHeight = (sp * PODCAST_A_TRY_LINE).sp,
            maxLines = lines,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.clearAndSetSemantics {},
        )
    }
}

@Composable
private fun FitButton(
    choice: TimeChoice,
    chosen: Boolean,
    metrics: HomeAMetrics,
    modifier: Modifier,
    onChoose: () -> Unit,
) {
    val label =
        stringResource(
            when (choice) {
                TimeChoice.FIFTEEN -> Res.string.metroloop_podcast_time_15
                TimeChoice.THIRTY -> Res.string.metroloop_podcast_time_30
                TimeChoice.HOUR_PLUS -> Res.string.metroloop_podcast_time_60
            },
        )
    val ink = if (chosen) PanelOnButton else CardInk
    Box(
        modifier
            .height(metrics.dp(PODCAST_A_FIT_HEIGHT))
            .clip(RoundedCornerShape(metrics.dp(PODCAST_A_FIT_RADIUS)))
            .background(if (chosen) CardInk else PanelButtonFill)
            .semantics { contentDescription = label }
            .selectable(
                selected = chosen,
                interactionSource = null,
                indication = null,
                role = Role.RadioButton,
                onClick = onChoose,
            ),
        contentAlignment = Alignment.Center,
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.clearAndSetSemantics {}) {
            BasicText(
                text = if (choice == TimeChoice.HOUR_PLUS) "60+" else timePanelMinutes(choice).toString(),
                style =
                    TextStyle(
                        color = ink,
                        fontFamily = homeTitleFamily(HomeStyle.HOME_A),
                        fontWeight = FontWeight.Black,
                        fontSize = PODCAST_A_FIT_NUMBER_SP.sp,
                        lineHeight = PODCAST_A_FIT_NUMBER_SP.sp,
                        letterSpacing = homeTitleSpacing(HomeStyle.HOME_A, -0.06f).em,
                    ),
                maxLines = 1,
                autoSize = TextAutoSize.StepBased(minFontSize = 20.sp, maxFontSize = PODCAST_A_FIT_NUMBER_SP.sp, stepSize = 1.sp),
            )
            Text(
                text = stringResource(Res.string.metroloop_podcast_minutes),
                color = ink,
                fontFamily = homeFontFamily(),
                fontWeight = FontWeight.Medium,
                fontSize = PODCAST_A_FIT_LABEL_SP.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(top = metrics.dp(3f)),
            )
        }
    }
}

@Composable
private fun HowLongResult(
    episode: Episode,
    metrics: HomeAMetrics,
    action: HomeAPodcastActions,
) {
    // The panel's result row is 78 tall; at larger text one line each keeps it inside.
    val fontScale = LocalDensity.current.fontScale
    val titleLines = if (fontScale > 1.15f) 1 else 2
    val detailLines = if (fontScale > 1.15f) 1 else 2
    val detail = podcastADetail(episode)
    Row(
        Modifier.height(metrics.dp(PODCAST_A_RESULT_HEIGHT)),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        AsyncImage(
            url = episode.song.displayThumbnailUrl,
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier =
                Modifier
                    .size(metrics.dp(PODCAST_A_RESULT_COVER))
                    .clip(RoundedCornerShape(metrics.dp(PODCAST_A_RESULT_COVER_RADIUS)))
                    .clearAndSetSemantics {},
        )
        Spacer(Modifier.width(metrics.dp(PODCAST_A_RESULT_GAP)))
        Column(Modifier.weight(1f).semantics(mergeDescendants = true) {}) {
            Text(
                text = episode.song.title,
                color = CardInk,
                fontFamily = homeFontFamily(),
                fontWeight = FontWeight.Bold,
                fontSize = 19.sp,
                lineHeight = (19f * 1.12f).sp,
                letterSpacing = (-0.025).em,
                maxLines = titleLines,
                overflow = TextOverflow.Ellipsis,
            )
            if (detail.isNotEmpty()) {
                Text(
                    text = detail,
                    color = CardInkSoft,
                    fontFamily = homeFontFamily(),
                    fontWeight = FontWeight.Normal,
                    fontSize = 13.sp,
                    lineHeight = (13f * 1.3f).sp,
                    maxLines = detailLines,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            // Always drawn: an unstarted episode shows the empty track, so the row never changes height.
            Box(
                Modifier
                    .padding(top = metrics.dp(PODCAST_A_RESULT_BAR_GAP))
                    .fillMaxWidth()
                    .height(metrics.dp(PODCAST_A_RESULT_BAR_HEIGHT))
                    .clip(RoundedCornerShape(metrics.dp(PODCAST_A_RESULT_BAR_HEIGHT / 2f)))
                    .background(CardTrack),
            ) {
                Box(
                    Modifier
                        .fillMaxHeight()
                        .fillMaxWidth(podcastAHeardShare(episode))
                        .background(CardInk),
                )
            }
        }
        Spacer(Modifier.width(metrics.dp(PODCAST_A_RESULT_GAP)))
        PlayCircle(
            size = PODCAST_A_RESULT_PLAY,
            metrics = metrics,
            episode = episode,
            action = action,
        )
    }
}

@Composable
private fun PlayCircle(
    size: Float,
    metrics: HomeAMetrics,
    episode: Episode,
    action: HomeAPodcastActions,
    modifier: Modifier = Modifier,
    /** T146: the size of the touch area around the circle, in design units. */
    touch: Float = size,
) {
    val label = stringResource(Res.string.metroloop_podcast_play, episode.song.title)
    val source = remember { MutableInteractionSource() }
    Box(
        modifier
            .size(metrics.dp(touch))
            .semantics { contentDescription = label }
            .clickable(interactionSource = source, indication = null, role = Role.Button, onClick = { action.play(episode.song) })
            .padding(metrics.dp((touch - size) / 2f))
            .clip(CircleShape)
            .background(CardInk)
            .indication(source, LocalIndication.current),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            MetrolistIcons.Filled.PlayArrow,
            contentDescription = null,
            tint = PanelOnButton,
            modifier = Modifier.size(metrics.dp(size / 2f)),
        )
    }
}

@Composable
internal fun PodcastAShows(
    area: HomeASlotArea,
    context: HomeAPodcastContext,
) {
    val shows = context.state.shows
    if (shows.isEmpty()) return
    if (context.showsLook == HomeShowsLookA.LIST) {
        PodcastAShowsList(area, context)
        return
    }
    val look = context.look
    val metrics = area.metrics
    // Read again on each refresh, so "Today" stays right across midnight.
    val day =
        remember(context.state) {
            Clock.System
                .now()
                .toLocalDateTime(TimeZone.currentSystemDefault())
                .date
        }
    // T77: the sideways row says "Nothing new in N days." too, under the heading, and the row sits below it.
    val noteDays = remember(context.state, context.inputs) { nothingNewDays(context.state, context.inputs) }
    val showsMetrics = ShowsMetrics(metrics.scale, LocalDensity.current.fontScale)
    val rowTop = PODCAST_A_ROW_TOP + if (noteDays != null) podcastANoteHeight(showsMetrics) + PODCAST_A_NOTE_GAP else 0f
    Box(Modifier.fillMaxSize()) {
        PodcastAHeading(
            stringResource(Res.string.metroloop_podcast_shows_heading),
            look,
            metrics,
        )
        if (noteDays != null) {
            Box(Modifier.offset(y = metrics.dp(PODCAST_A_ROW_TOP))) { ShowsNote(noteDays, look, showsMetrics, metrics) }
        }
        Row(
            Modifier
                .offset(y = metrics.dp(rowTop))
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = metrics.dp(PODCAST_A_SIDE)),
            horizontalArrangement = Arrangement.spacedBy(metrics.dp(PODCAST_A_ROW_GAP)),
        ) {
            shows.forEach { (show, newest) ->
                ShowCard(
                    show = show,
                    newest = newest,
                    today = day,
                    newCount = podcastAShowNewCount(context.state, show.id),
                    look = look,
                    metrics = metrics,
                    onOpen = { context.actions.openShow(show.id) },
                )
            }
        }
    }
}

@Composable
private fun ShowCard(
    show: PodcastItem,
    newest: LocalDate?,
    today: LocalDate,
    newCount: Int?,
    look: HomeLook,
    metrics: HomeAMetrics,
    onOpen: () -> Unit,
) {
    val day = dayWord(newest, today)?.let { dayWordText(it) }
    Column(
        Modifier
            .width(metrics.dp(PODCAST_A_SHOWS_ITEM))
            .clickable(role = Role.Button, onClick = onOpen),
    ) {
        Box(Modifier.fillMaxWidth()) {
            AsyncImage(
                url = show.displayThumbnailUrl,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier =
                    Modifier
                        .size(metrics.dp(PODCAST_A_SHOWS_COVER))
                        .clip(RoundedCornerShape(metrics.dp(PODCAST_A_SHOWS_COVER_RADIUS)))
                        .clearAndSetSemantics {},
            )
            if (newCount != null) {
                Text(
                    text = pluralStringResource(Res.plurals.metroloop_homea_show_new, newCount, newCount),
                    color = if (look.isDark) BadgeLight else Color.White,
                    fontFamily = homeFontFamily(),
                    fontWeight = FontWeight.Bold,
                    fontSize = 12.sp,
                    maxLines = 1,
                    modifier =
                        Modifier
                            .align(Alignment.TopEnd)
                            .padding(top = metrics.dp(PODCAST_A_BADGE_TOP), end = metrics.dp(PODCAST_A_BADGE_RIGHT))
                            .clip(RoundedCornerShape(metrics.dp(PODCAST_A_BADGE_RADIUS)))
                            .background(if (look.isDark) Color.White else BadgeLight)
                            .padding(horizontal = metrics.dp(9f), vertical = metrics.dp(2f)),
                )
            }
        }
        Text(
            text = show.title,
            color = look.ink,
            fontFamily = homeFontFamily(),
            fontWeight = FontWeight.Bold,
            fontSize = 15.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(top = metrics.dp(9f)),
        )
        if (day != null) {
            Text(
                text = day,
                color = look.inkSoft,
                fontFamily = homeFontFamily(),
                fontWeight = FontWeight.Normal,
                fontSize = 13.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
internal fun PodcastAHeading(
    text: String,
    look: HomeLook,
    metrics: HomeAMetrics,
    top: Float = 0f,
    /** T80: design units kept clear at the right edge, for the sort icon. */
    endReserve: Float = PODCAST_A_SIDE,
) {
    val density = LocalDensity.current
    val shows = ShowsMetrics(metrics.scale, density.fontScale)
    val sp = podcastAHeadingSp(shows)
    CompositionLocalProvider(LocalDensity provides Density(density.density, podcastAHeadingFontScale(shows))) {
        Text(
            text = text,
            color = look.accent,
            fontFamily = homeTitleFamily(HomeStyle.HOME_A),
            fontWeight = FontWeight.ExtraBold,
            fontSize = sp.sp,
            lineHeight = (sp * PODCAST_A_HEADING_LINE).sp,
            letterSpacing = homeTitleSpacing(HomeStyle.HOME_A, -0.02f).em,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier =
                Modifier
                    .padding(start = metrics.dp(PODCAST_A_SIDE), top = metrics.dp(top), end = metrics.dp(endReserve))
                    .semantics { heading() },
        )
    }
}

/**
 * The line under an episode: "Show, 10 min left" once started, "Show, 40 min" before; [day] replaces the show name for
 * TalkBack ("Today, 10 min left"). The rules are [podcastAMinutes]'s, and the strings and order are style B's.
 */
@Composable
private fun podcastADetail(
    episode: Episode,
    day: String? = null,
): String {
    val minutes = podcastAMinutes(episode)
    val minutesText =
        minutes?.let {
            stringResource(
                if (it.left) Res.string.metroloop_podcast_min_left else Res.string.metroloop_podcast_min,
                it.minutes,
            )
        }
    val lead = day ?: episode.showName().takeIf { it.isNotBlank() }
    return when {
        lead != null && minutesText != null -> stringResource(Res.string.metroloop_podcast_day_and_time, lead, minutesText)
        lead != null -> lead
        else -> minutesText.orEmpty()
    }
}

/** The Also row's progress fill: the lettering colour in Custom, else the page's own black or white. */
private fun progressFill(look: HomeLook): Color =
    when {
        look.isCustom -> look.accent
        look.isDark -> Color.White
        else -> ProgressLight
    }

/** The Also row's progress track: 15% of the page's ink on light, 24% of white on dark. */
private fun progressTrack(look: HomeLook): Color = if (look.isDark) CardTrack else ProgressLightTrack
