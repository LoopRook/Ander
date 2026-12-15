/*
 * MetroLoop (Metrolist fork), GPL-3.0.
 * T90: a calm line for the music page of Mural and Slate when a finished refresh left no part to show, so a first start
 * is never a blank page. One decision, one look, both styles; it follows the podcast page's empty states (T77): the
 * style's own type (Inter, ExtraBold heading with the same tight tracking), text sizes scaled like [ShowsMetrics], and a
 * box as tall as the real text needs, so large text wraps instead of being cut.
 */

package com.metrolist.shared.ui.metroloop.home

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import com.metrolist.shared.generated.resources.Res
import com.metrolist.shared.generated.resources.metroloop_home_empty_nothing_line
import com.metrolist.shared.generated.resources.metroloop_home_empty_nothing_title
import com.metrolist.shared.generated.resources.metroloop_home_empty_offline_line
import com.metrolist.shared.generated.resources.metroloop_home_empty_offline_title
import com.metrolist.shared.ui.metroloop.home.podcasts.ShowsMetrics
import org.jetbrains.compose.resources.stringResource

enum class HomeEmptyNotice { OFFLINE, NOTHING }

/**
 * Which line the music page shows, or null for none. [settled] is true once the page's first refresh has returned;
 * [loading] is true while any refresh runs; [hasParts] is true when at least one part has data. Nothing shows before the
 * first refresh has finished or while one runs (no flash), and nothing shows once any part has data.
 */
fun homeEmptyNotice(
    settled: Boolean,
    loading: Boolean,
    hasParts: Boolean,
    online: Boolean,
): HomeEmptyNotice? =
    when {
        !settled || loading || hasParts -> null
        online -> HomeEmptyNotice.NOTHING
        else -> HomeEmptyNotice.OFFLINE
    }

/** Where the line starts, under the top row (design units, the same 92 both styles reserve) and the gap below it. */
const val HOME_EMPTY_GAP = 36f
private const val SIDE = 20f
private const val HEADING_SP = 28f
private const val HEADING_LINE = 1.1f
private const val LINE_SP = 16f
private const val LINE_LINE = 1.4f
private const val LINE_GAP = 10f

/** The heading and line, in the style's ink. [scale] is the page's design scale. Not cut at any text size: it wraps. */
@Composable
fun HomeEmptyNoticeView(
    notice: HomeEmptyNotice,
    look: HomeLook,
    scale: Float,
    modifier: Modifier = Modifier,
) {
    val shows = ShowsMetrics(scale, LocalDensity.current.fontScale)
    val title =
        stringResource(
            if (notice ==
                HomeEmptyNotice.OFFLINE
            ) {
                Res.string.metroloop_home_empty_offline_title
            } else {
                Res.string.metroloop_home_empty_nothing_title
            },
        )
    val line =
        stringResource(
            if (notice ==
                HomeEmptyNotice.OFFLINE
            ) {
                Res.string.metroloop_home_empty_offline_line
            } else {
                Res.string.metroloop_home_empty_nothing_line
            },
        )
    val family = homeFontFamily()
    val headingSp = shows.sp(HEADING_SP)
    val lineSp = shows.sp(LINE_SP)
    Column(modifier.fillMaxWidth().padding(horizontal = (SIDE * scale).dp)) {
        BasicText(
            text = title,
            style =
                TextStyle(
                    color = look.ink,
                    fontFamily = family,
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = headingSp.sp,
                    lineHeight = (headingSp * HEADING_LINE).sp,
                    letterSpacing = (-0.04).em,
                ),
            modifier = Modifier.semantics { heading() },
        )
        Spacer(Modifier.height((LINE_GAP * scale).dp))
        BasicText(
            text = line,
            style =
                TextStyle(
                    color = look.ink,
                    fontFamily = family,
                    fontWeight = FontWeight.Medium,
                    fontSize = lineSp.sp,
                    lineHeight = (lineSp * LINE_LINE).sp,
                ),
        )
    }
}
