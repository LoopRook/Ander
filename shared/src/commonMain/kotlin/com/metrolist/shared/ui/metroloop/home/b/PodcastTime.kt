/*
 * MetroLoop (Metrolist fork), GPL-3.0.
 * T57: "How long have you got?" in style B's podcast side (measurements section 5): three panels that pop forward when
 * chosen, the result card and its red play button. The last choice is kept while the app is open.
 */

package com.metrolist.shared.ui.metroloop.home.b

import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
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
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.BaselineShift
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import com.metrolist.shared.generated.resources.Res
import com.metrolist.shared.generated.resources.metroloop_podcast_day_and_time
import com.metrolist.shared.generated.resources.metroloop_podcast_min
import com.metrolist.shared.generated.resources.metroloop_podcast_min_left
import com.metrolist.shared.generated.resources.metroloop_podcast_minutes
import com.metrolist.shared.generated.resources.metroloop_podcast_nothing_15
import com.metrolist.shared.generated.resources.metroloop_podcast_nothing_30
import com.metrolist.shared.generated.resources.metroloop_podcast_nothing_60
import com.metrolist.shared.generated.resources.metroloop_podcast_time_15
import com.metrolist.shared.generated.resources.metroloop_podcast_time_30
import com.metrolist.shared.generated.resources.metroloop_podcast_time_60
import com.metrolist.shared.generated.resources.metroloop_podcast_time_heading
import com.metrolist.shared.generated.resources.metroloop_podcast_try_15
import com.metrolist.shared.generated.resources.metroloop_podcast_try_30
import com.metrolist.shared.generated.resources.metroloop_podcast_try_60
import com.metrolist.shared.model.displayThumbnailUrl
import com.metrolist.shared.settings.HomeStyle
import com.metrolist.shared.ui.components.images.AsyncImage
import com.metrolist.shared.ui.metroloop.home.HomeLook
import com.metrolist.shared.ui.metroloop.home.homeFontFamily
import com.metrolist.shared.ui.metroloop.home.homeTitleFamily
import com.metrolist.shared.ui.metroloop.home.podcasts.Episode
import com.metrolist.shared.ui.metroloop.home.podcasts.PodcastHomeState
import com.metrolist.shared.ui.metroloop.home.podcasts.TimeChoice
import com.metrolist.shared.ui.metroloop.home.podcasts.leftMs
import com.metrolist.shared.ui.metroloop.home.podcasts.tryNextChoice
import org.jetbrains.compose.resources.stringResource

/** The last choice, kept while the app is open (30 at a cold start, as the mockup). */
object PodcastTimeMemory {
    var last: TimeChoice = TimeChoice.THIRTY
}

private val CardShape = RoundedCornerShape(2.dp)
private val PopEasing = CubicBezierEasing(0.2f, 1.1f, 0.35f, 1f)
private const val POP_MS = 500

// The detail line starts right of the red play button, which overlaps the card's bottom left.
private const val PLAY_CLEAR = 44f
private const val PANEL_PAD_TOP = 15f
private const val PANEL_PAD_X = 16f
private const val NUMBER_SP = 54f
private const val LABEL_ROOM = 16f
private const val LABEL_SP = 11.5f
private const val LABEL_LINE = 1.35f

// From the line's top down to its lowest letters; the rest of the line is empty.
private const val LABEL_LETTERS = 1.25f

// The theme's own 0.5 sp at the drawn size, so the letters come closer as the word gets smaller.
private const val LABEL_SPACING_EM = 0.5f / LABEL_SP
private const val WHOLE_MIN_SP = 6f
private const val RESULT_COVER = 92f
private const val RESULT_TITLE_SP = 27f
private const val RESULT_TITLE_WIDTH = 200f
private const val TRY_HEIGHT = 38f

@Composable
fun PodcastTime(
    state: PodcastHomeState,
    look: HomeLook,
    metrics: HomeBMetrics,
    sectionTop: Float,
    scroll: () -> Float,
    actions: HomeBPodcastActions,
    /** T146: sideways, where the units are small: the heading ends above the panels and the panels' words shrink until they are whole. */
    wholeWords: Boolean = false,
) {
    val animationsOn = LocalHomeBAnimations.current
    var choice by remember { mutableStateOf(PodcastTimeMemory.last) }
    // The offer depends on what the phone knows, so it is asked again when that changes.
    val offers = remember(state) { TimeChoice.entries.associateWith { actions.fits(it) } }
    val offer = offers[choice]
    val next = tryNextChoice(choice) { offers[it] }
    val choose: (TimeChoice) -> Unit = { panel ->
        choice = panel
        PodcastTimeMemory.last = panel
        actions.choose(panel)
    }
    Box(Modifier.fillMaxSize()) {
        PodcastHeading(
            stringResource(Res.string.metroloop_podcast_time_heading),
            look,
            metrics,
            PODCAST_TIME_HEADING_TOP,
            maxHeight = if (wholeWords) timeHeadingRoom() else null,
            minSp = if (wholeWords) WHOLE_MIN_SP else 14f,
        )
        Box(
            Modifier
                .offset(y = metrics.dp(PODCAST_TIME_SCENE_TOP))
                .height(metrics.dp(PODCAST_TIME_SCENE_HEIGHT))
                .fillMaxWidth()
                .podcastSceneTilt(sectionTop + PODCAST_TIME_SCENE_TOP, PODCAST_TIME_SCENE_HEIGHT, scroll, animationsOn, metrics),
        ) {
            for (panel in TimeChoice.entries) {
                TimePanel(
                    panel = panel,
                    active = choice,
                    look = look,
                    metrics = metrics,
                    animationsOn = animationsOn,
                    wholeWords = wholeWords,
                    onChoose = { choose(panel) },
                )
            }
            ResultCard(choice, offer, next, look, metrics, choose)
            if (offer != null) PodcastPlayButton(offer, TIME_PLAY, TIME_ORIGIN_Y, look, metrics, actions)
        }
    }
}

@Composable
private fun TimePanel(
    panel: TimeChoice,
    active: TimeChoice,
    look: HomeLook,
    metrics: HomeBMetrics,
    animationsOn: Boolean,
    wholeWords: Boolean,
    onChoose: () -> Unit,
) {
    val chosen = panel == active
    val z by animateFloatAsState(
        targetValue = timePanelZ(active, panel),
        animationSpec = if (animationsOn) tween(POP_MS, easing = PopEasing) else snap(),
        label = "timePanelDepth",
    )
    val place = timePanelPlace(panel, z)
    val minutes = timePanelMinutes(panel)
    val description =
        stringResource(
            when (panel) {
                TimeChoice.FIFTEEN -> Res.string.metroloop_podcast_time_15
                TimeChoice.THIRTY -> Res.string.metroloop_podcast_time_30
                TimeChoice.HOUR_PLUS -> Res.string.metroloop_podcast_time_60
            },
        )
    val ink = if (chosen) DarkInk else PodcastInk
    val inkSoft = if (chosen) DarkInkSoft else PodcastInkSoft
    val label = stringResource(Res.string.metroloop_podcast_minutes)
    val labelSp = if (wholeWords) wholeLabelSp(label, metrics.px(place.width - 2 * PANEL_PAD_X)) else LABEL_SP
    val labelRoom =
        if (wholeWords) {
            maxOf(LABEL_ROOM, with(LocalDensity.current) { (labelSp * LABEL_LETTERS).sp.toDp().value } / metrics.scale)
        } else {
            LABEL_ROOM
        }
    // The number shrinks to the panel's inner width and to the height left above the "minutes" line.
    val numberSp =
        rememberFittedSp(
            text = if (panel == TimeChoice.HOUR_PLUS) "60+" else minutes.toString(),
            maxSp = NUMBER_SP,
            minSp = if (wholeWords) WHOLE_MIN_SP else 24f,
            widthPx = metrics.px(place.width - 2 * PANEL_PAD_X),
            heightPx = metrics.px(place.height - 2 * PANEL_PAD_TOP - 5f - labelRoom),
            maxLines = 1,
            lineHeightFactor = 0.92f,
            letterSpacingEm = -0.05f,
        )
    val number: AnnotatedString =
        buildAnnotatedString {
            append(minutes.toString())
            if (panel == TimeChoice.HOUR_PLUS) {
                withStyle(
                    SpanStyle(fontSize = (numberSp * 0.62f).sp, baselineShift = BaselineShift(0.22f), letterSpacing = 0.sp),
                ) { append("+") }
            }
        }
    Box(
        Modifier
            .podcastDepth(place.copy(z = 0f), TIME_ORIGIN_Y, metrics) { z }
            .zIndex(z)
            .homeBPanel(look, dark = chosen)
            .semantics { contentDescription = description }
            .selectable(selected = chosen, interactionSource = null, indication = null, role = Role.RadioButton, onClick = onChoose),
    ) {
        Column(
            Modifier
                .padding(horizontal = metrics.dp(PANEL_PAD_X), vertical = metrics.dp(PANEL_PAD_TOP))
                .clearAndSetSemantics { },
        ) {
            Text(
                text = number,
                color = ink,
                fontFamily = homeTitleFamily(HomeStyle.HOME_B),
                fontWeight = FontWeight.Bold,
                fontSize = numberSp.sp,
                letterSpacing = (-0.05).em,
                lineHeight = (numberSp * 0.92f).sp,
                maxLines = 1,
                softWrap = false,
            )
            Spacer(Modifier.height(metrics.dp(5f)))
            Text(
                text = label,
                color = inkSoft,
                fontFamily = homeFontFamily(),
                fontWeight = FontWeight.Medium,
                fontSize = labelSp.sp,
                letterSpacing = if (wholeWords) LABEL_SPACING_EM.em else TextUnit.Unspecified,
                lineHeight = (labelSp * LABEL_LINE).sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

/** The size at which the word under a panel's number fits [widthPx], from the drawn size down. */
@Composable
private fun wholeLabelSp(
    label: String,
    widthPx: Int,
): Float =
    rememberFittedSp(
        text = label,
        maxSp = LABEL_SP,
        minSp = 4f,
        widthPx = widthPx,
        heightPx = Int.MAX_VALUE,
        maxLines = 1,
        lineHeightFactor = LABEL_LINE,
        letterSpacingEm = LABEL_SPACING_EM,
        weight = FontWeight.Medium,
        family = homeFontFamily(),
    )

@Composable
private fun ResultCard(
    choice: TimeChoice,
    offer: Episode?,
    next: TimeChoice?,
    look: HomeLook,
    metrics: HomeBMetrics,
    onChoose: (TimeChoice) -> Unit,
) {
    Box(
        Modifier
            .podcastDepth(TIME_RESULT, TIME_ORIGIN_Y, metrics)
            .zIndex(TIME_RESULT.z)
            .homeBPanel(look)
            .semantics(mergeDescendants = true) {},
    ) {
        Box(Modifier.fillMaxSize().clip(CardShape)) {
            if (offer == null) {
                val message =
                    stringResource(
                        when (choice) {
                            TimeChoice.FIFTEEN -> Res.string.metroloop_podcast_nothing_15
                            TimeChoice.THIRTY -> Res.string.metroloop_podcast_nothing_30
                            TimeChoice.HOUR_PLUS -> Res.string.metroloop_podcast_nothing_60
                        },
                    )
                val buttonRoom = if (next != null) TRY_HEIGHT + 10f else 0f
                val messageSp =
                    rememberFittedSp(
                        text = message,
                        maxSp = 24f,
                        minSp = 14f,
                        widthPx = metrics.px(TIME_RESULT.width - 2 * PANEL_PAD_X),
                        heightPx = metrics.px(TIME_RESULT.height - 2 * PANEL_PAD_TOP - buttonRoom),
                        maxLines = 2,
                        lineHeightFactor = 1.05f,
                        letterSpacingEm = -0.04f,
                    )
                Text(
                    text = message,
                    color = PodcastInk,
                    fontFamily = homeTitleFamily(HomeStyle.HOME_B),
                    fontWeight = FontWeight.Bold,
                    fontSize = messageSp.sp,
                    letterSpacing = (-0.04).em,
                    lineHeight = (messageSp * 1.05f).sp,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(horizontal = metrics.dp(PANEL_PAD_X), vertical = metrics.dp(PANEL_PAD_TOP)),
                )
                if (next != null) {
                    TryButton(
                        next = next,
                        look = look,
                        metrics = metrics,
                        onChoose = onChoose,
                        modifier =
                            Modifier
                                .align(Alignment.BottomStart)
                                .padding(start = metrics.dp(PANEL_PAD_X), bottom = metrics.dp(14f)),
                    )
                }
            } else {
                val title = offer.song.title
                val width = TIME_RESULT.width - 2 * PANEL_PAD_X
                val sp =
                    rememberFittedSp(
                        text = title,
                        maxSp = RESULT_TITLE_SP,
                        minSp = 16f,
                        widthPx = metrics.px(minOf(RESULT_TITLE_WIDTH, width)),
                        heightPx = metrics.px(TIME_RESULT.height - RESULT_COVER - PANEL_PAD_TOP),
                        maxLines = 3,
                        lineHeightFactor = 0.92f,
                        letterSpacingEm = -0.05f,
                    )
                AsyncImage(
                    url = offer.song.displayThumbnailUrl,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.align(Alignment.BottomEnd).size(metrics.dp(RESULT_COVER)),
                )
                Column(Modifier.padding(horizontal = metrics.dp(PANEL_PAD_X), vertical = metrics.dp(PANEL_PAD_TOP))) {
                    Text(
                        text = title,
                        color = PodcastInk,
                        fontFamily = homeTitleFamily(HomeStyle.HOME_B),
                        fontWeight = FontWeight.Bold,
                        fontSize = sp.sp,
                        letterSpacing = (-0.05).em,
                        lineHeight = (sp * 0.92f).sp,
                        maxLines = 3,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.widthIn(max = metrics.dp(RESULT_TITLE_WIDTH)),
                    )
                    Spacer(Modifier.height(metrics.dp(9f)))
                    Text(
                        text = episodeDetail(offer, null),
                        color = PodcastInkSoft,
                        fontFamily = homeFontFamily(),
                        fontWeight = FontWeight.Medium,
                        fontSize = 11.5.sp,
                        lineHeight = (11.5f * 1.35f).sp,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier =
                            Modifier
                                .padding(start = metrics.dp(PLAY_CLEAR))
                                .widthIn(max = metrics.dp(TIME_RESULT.width - 2 * PANEL_PAD_X - RESULT_COVER - PLAY_CLEAR)),
                    )
                }
            }
            if (offer != null) {
                // Always drawn inside the fixed box: an unstarted episode shows the empty track, never a shorter card.
                Box(
                    Modifier
                        .align(Alignment.BottomStart)
                        .padding(start = metrics.dp(TIME_PROGRESS_LEFT), bottom = metrics.dp(TIME_PROGRESS_BOTTOM))
                        .width(metrics.dp(TIME_PROGRESS_WIDTH))
                        .height(metrics.dp(TIME_PROGRESS_HEIGHT))
                        .clip(CardShape)
                        .background(PodcastInk.copy(alpha = 0.15f)),
                ) {
                    Box(
                        Modifier
                            .fillMaxHeight()
                            .fillMaxWidth(timeHeardShare(offer))
                            .background(PodcastInk),
                    )
                }
            }
        }
    }
}

/** The empty panel's one button: it switches to the next longer time that has something to offer. */
@Composable
private fun TryButton(
    next: TimeChoice,
    look: HomeLook,
    metrics: HomeBMetrics,
    onChoose: (TimeChoice) -> Unit,
    modifier: Modifier,
) {
    val text =
        stringResource(
            when (next) {
                TimeChoice.FIFTEEN -> Res.string.metroloop_podcast_try_15
                TimeChoice.THIRTY -> Res.string.metroloop_podcast_try_30
                TimeChoice.HOUR_PLUS -> Res.string.metroloop_podcast_try_60
            },
        )
    // The label shrinks to the card's inner width instead of clipping at large text sizes.
    val labelSp =
        rememberFittedSp(
            text = text,
            maxSp = 13f,
            minSp = 9f,
            widthPx = metrics.px(TIME_RESULT.width - 2 * PANEL_PAD_X - 2 * 12f),
            heightPx = metrics.px(TRY_HEIGHT - 10f),
            maxLines = 1,
            lineHeightFactor = 1.2f,
            letterSpacingEm = -0.02f,
            family = homeFontFamily(),
        )
    // The drawn panel stays 38 units; the touch target around it is never under 48 dp, as the side's other buttons.
    Box(
        modifier
            .heightIn(min = maxOf(48.dp, metrics.dp(TRY_HEIGHT)))
            .semantics(mergeDescendants = true) {}
            .clickable(role = Role.Button) { onChoose(next) },
        contentAlignment = Alignment.Center,
    ) {
        Box(
            Modifier
                .height(metrics.dp(TRY_HEIGHT))
                .widthIn(max = metrics.dp(TIME_RESULT.width - 2 * PANEL_PAD_X))
                .homeBPanel(look, dark = true)
                .padding(horizontal = metrics.dp(12f)),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = text,
                color = DarkInk,
                fontFamily = homeFontFamily(),
                fontWeight = FontWeight.Bold,
                fontSize = labelSp.sp,
                letterSpacing = (-0.02).em,
                lineHeight = (labelSp * 1.2f).sp,
                maxLines = 1,
                softWrap = false,
            )
        }
    }
}

/**
 * The line under an episode's title: "Show, 21 min left" once started, "Show, 84 min" before; with [dayText] first in a
 * list of days ("Today, 44 min"). The minutes are left out when the length is unknown.
 */
@Composable
internal fun episodeDetail(
    episode: Episode,
    dayText: String?,
): String {
    val started = (episode.positionMs ?: 0L) > 0L
    val minutes = wholeMinutes(if (started) episode.leftMs else episode.lengthMs)
    val minutesText =
        minutes?.let {
            if (started) stringResource(Res.string.metroloop_podcast_min_left, it) else stringResource(Res.string.metroloop_podcast_min, it)
        }
    val lead = dayText ?: episode.showName().takeIf { it.isNotBlank() }
    return when {
        lead != null && minutesText != null -> stringResource(Res.string.metroloop_podcast_day_and_time, lead, minutesText)
        lead != null -> lead
        else -> minutesText.orEmpty()
    }
}
