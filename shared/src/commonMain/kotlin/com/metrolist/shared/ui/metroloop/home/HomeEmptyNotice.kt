/*
 * MetroLoop (Metrolist fork), GPL-3.0.
 * T90: a calm line for the music page of Mural and Slate when a finished refresh left no part to show, so a first start
 * is never a blank page. One decision, one look, both styles; it follows the podcast page's empty states (T77): the
 * style's own type (Inter, ExtraBold heading with the same tight tracking), text sizes scaled like [ShowsMetrics], and a
 * box as tall as the real text needs, so large text wraps instead of being cut.
 */

package com.metrolist.shared.ui.metroloop.home

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import com.metrolist.shared.generated.resources.Res
import com.metrolist.shared.generated.resources.metroloop_home_empty_failed_line
import com.metrolist.shared.generated.resources.metroloop_home_empty_failed_title
import com.metrolist.shared.generated.resources.metroloop_home_empty_nothing_line
import com.metrolist.shared.generated.resources.metroloop_home_empty_nothing_title
import com.metrolist.shared.generated.resources.metroloop_home_empty_offline_line
import com.metrolist.shared.generated.resources.metroloop_home_empty_offline_title
import com.metrolist.shared.generated.resources.metroloop_home_empty_try_again
import com.metrolist.shared.settings.HomeStyle
import com.metrolist.shared.ui.metroloop.home.b.homeBPanel
import com.metrolist.shared.ui.metroloop.home.picks.HomePicksState
import com.metrolist.shared.ui.metroloop.home.podcasts.ShowsMetrics
import org.jetbrains.compose.resources.stringResource

enum class HomeEmptyNotice { OFFLINE, NOTHING, FAILED }

/**
 * Whether Your Mix is a part of the page. Online it is one as soon as there is a leader (its songs may still be on the
 * way: "Getting ready"); without one it needs a mix with songs, whose covers are drawn instead. On the offline view it is
 * one only when it has songs that can play, so a mix with nothing playable is neither drawn nor counted, and the other
 * parts (or the offline line) take its place.
 */
fun mixIsAPart(state: HomePicksState): Boolean =
    if (state.offline) {
        state.mix?.songs?.isNotEmpty() == true
    } else {
        state.leaders.isNotEmpty() || (state.mix?.songs?.isNotEmpty() == true && state.mixSettled)
    }

/**
 * Which line the music page shows, or null for none. [settled] is true once the page's first refresh has returned;
 * [loading] is true while any refresh runs, all of it (the page's `loading` and the quiet work after it); [hasParts] is
 * true when at least one part has data; [failed] is true when the last refresh could not read the phone or the home
 * request failed. Nothing shows before the first refresh has finished or while one runs (no flash), and nothing shows
 * once any part has data. Offline wins over a failure: nothing could have loaded.
 */
fun homeEmptyNotice(
    settled: Boolean,
    loading: Boolean,
    hasParts: Boolean,
    online: Boolean,
    failed: Boolean = false,
): HomeEmptyNotice? =
    when {
        !settled || loading || hasParts -> null
        !online -> HomeEmptyNotice.OFFLINE
        failed -> HomeEmptyNotice.FAILED
        else -> HomeEmptyNotice.NOTHING
    }

/** Where the line starts, under the top row (design units, the same 92 both styles reserve) and the gap below it. */
const val HOME_EMPTY_GAP = 36f
private const val SIDE = 20f
private const val HEADING_SP = 28f
private const val HEADING_LINE = 1.1f
private const val LINE_SP = 16f
private const val LINE_LINE = 1.4f
private const val LINE_GAP = 10f
private const val RETRY_GAP = 18f
private const val RETRY_PAD = 22f
private const val DISABLED_ALPHA = 0.5f
private val RetryInkDark = Color(0xFF141517)

/** The heading and line, in the style's ink. [scale] is the page's design scale. Not cut at any text size: it wraps. */
@Composable
fun HomeEmptyNoticeView(
    notice: HomeEmptyNotice,
    look: HomeLook,
    scale: Float,
    modifier: Modifier = Modifier,
    onRetry: () -> Unit = {},
    retryEnabled: Boolean = true,
    // T109: the Search page says the same two things in its own words.
    title: String? = null,
    line: String? = null,
) {
    val shows = ShowsMetrics(scale, LocalDensity.current.fontScale)
    val heading =
        title ?: stringResource(
            when (notice) {
                HomeEmptyNotice.OFFLINE -> Res.string.metroloop_home_empty_offline_title
                HomeEmptyNotice.NOTHING -> Res.string.metroloop_home_empty_nothing_title
                HomeEmptyNotice.FAILED -> Res.string.metroloop_home_empty_failed_title
            },
        )
    val text =
        line ?: stringResource(
            when (notice) {
                HomeEmptyNotice.OFFLINE -> Res.string.metroloop_home_empty_offline_line
                HomeEmptyNotice.NOTHING -> Res.string.metroloop_home_empty_nothing_line
                HomeEmptyNotice.FAILED -> Res.string.metroloop_home_empty_failed_line
            },
        )
    val retryLabel = stringResource(Res.string.metroloop_home_empty_try_again)
    val family = homeFontFamily()
    val headingSp = shows.sp(HEADING_SP)
    val lineSp = shows.sp(LINE_SP)
    Column(modifier.fillMaxWidth().padding(horizontal = (SIDE * scale).dp)) {
        BasicText(
            text = heading,
            style =
                TextStyle(
                    color = look.ink,
                    fontFamily = homeTitleFamily(look.style),
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = headingSp.sp,
                    lineHeight = (headingSp * HEADING_LINE).sp,
                    letterSpacing = homeTitleSpacing(look.style, -0.04f).em,
                ),
            modifier = Modifier.semantics { heading() },
        )
        Spacer(Modifier.height((LINE_GAP * scale).dp))
        BasicText(
            text = text,
            style =
                TextStyle(
                    color = look.ink,
                    fontFamily = family,
                    fontWeight = FontWeight.Medium,
                    fontSize = lineSp.sp,
                    lineHeight = (lineSp * LINE_LINE).sp,
                ),
        )
        if (notice == HomeEmptyNotice.FAILED) {
            Spacer(Modifier.height((RETRY_GAP * scale).dp))
            // Slate keeps red for play, so there the button is a plain square panel that stands out from the wall.
            val slate = look.style == HomeStyle.HOME_B
            val fill = if (look.isDark) look.panel else look.panelDark
            val surface =
                if (slate) {
                    Modifier.alpha(if (retryEnabled) 1f else DISABLED_ALPHA).homeBPanel(look, fill = fill).clip(RoundedCornerShape(2.dp))
                } else {
                    Modifier.clip(CircleShape).background(if (retryEnabled) look.accent else look.accent.copy(alpha = DISABLED_ALPHA))
                }
            // At least 48 dp each way; off while a refresh runs, so a second tap cannot queue a second refresh.
            Box(
                Modifier
                    .heightIn(min = 48.dp)
                    .widthIn(min = 48.dp)
                    .then(surface)
                    .semantics { contentDescription = retryLabel }
                    .clickable(enabled = retryEnabled, role = Role.Button, onClickLabel = retryLabel, onClick = onRetry)
                    .padding(horizontal = (RETRY_PAD * scale).dp),
                contentAlignment = Alignment.Center,
            ) {
                BasicText(
                    text = retryLabel,
                    style =
                        TextStyle(
                            color = if (slate) readableInk(fill, RetryInkDark, Color.White) else look.onAccent,
                            fontFamily = family,
                            fontWeight = FontWeight.Bold,
                            fontSize = lineSp.sp,
                        ),
                    modifier = Modifier.clearAndSetSemantics {},
                )
            }
        }
    }
}
