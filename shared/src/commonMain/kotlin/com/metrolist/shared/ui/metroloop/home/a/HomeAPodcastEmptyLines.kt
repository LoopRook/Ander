/*
 * MetroLoop (Metrolist fork), GPL-3.0.
 * T77: how many lines Mural's empty "How long have you got?" message and its Try label really take. The page measures the
 * real strings (all three times, the phone's own font and text size) at the width they are drawn in, so the panel is made
 * as tall as the text needs instead of capping the text at a guess and cutting it.
 */

package com.metrolist.shared.ui.metroloop.home.a

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import com.metrolist.shared.generated.resources.Res
import com.metrolist.shared.generated.resources.metroloop_podcast_nothing_15
import com.metrolist.shared.generated.resources.metroloop_podcast_nothing_30
import com.metrolist.shared.generated.resources.metroloop_podcast_nothing_60
import com.metrolist.shared.generated.resources.metroloop_podcast_try_15
import com.metrolist.shared.generated.resources.metroloop_podcast_try_30
import com.metrolist.shared.generated.resources.metroloop_podcast_try_60
import com.metrolist.shared.settings.HomeStyle
import com.metrolist.shared.ui.metroloop.home.homeFontFamily
import com.metrolist.shared.ui.metroloop.home.homeTitleFamily
import com.metrolist.shared.ui.metroloop.home.homeTitleSpacing
import com.metrolist.shared.ui.metroloop.home.podcasts.ShowsMetrics
import com.metrolist.shared.ui.metroloop.home.podcasts.TimeChoice
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

/** The Try label of [choice]: each time has its own phrase, so the case is right ("Try an hour or more"). */
internal fun tryLabelRes(choice: TimeChoice): StringResource =
    when (choice) {
        TimeChoice.FIFTEEN -> Res.string.metroloop_podcast_try_15
        TimeChoice.THIRTY -> Res.string.metroloop_podcast_try_30
        TimeChoice.HOUR_PLUS -> Res.string.metroloop_podcast_try_60
    }

@Composable
internal fun rememberAEmptyLines(
    shows: ShowsMetrics,
    metrics: HomeAMetrics,
): AEmptyLines {
    val measurer = rememberTextMeasurer()
    val density = LocalDensity.current
    val family = homeFontFamily()
    val titleFamily = homeTitleFamily(HomeStyle.HOME_A)
    val messages =
        listOf(
            stringResource(Res.string.metroloop_podcast_nothing_15),
            stringResource(Res.string.metroloop_podcast_nothing_30),
            stringResource(Res.string.metroloop_podcast_nothing_60),
        )
    val labels = TimeChoice.entries.map { stringResource(tryLabelRes(it)) }
    return remember(messages, labels, shows, density.density, density.fontScale, family, titleFamily, metrics.scale) {
        val messageSp = shows.sp(PODCAST_A_EMPTY_SP)
        val messageStyle =
            TextStyle(
                fontFamily = titleFamily,
                fontWeight = FontWeight.ExtraBold,
                fontSize = messageSp.sp,
                lineHeight = (messageSp * PODCAST_A_EMPTY_LINE).sp,
                letterSpacing = homeTitleSpacing(HomeStyle.HOME_A, -0.04f).em,
            )
        val trySp = shows.sp(PODCAST_A_TRY_SP)
        val tryStyle =
            TextStyle(
                fontFamily = family,
                fontWeight = FontWeight.Bold,
                fontSize = trySp.sp,
                lineHeight = (trySp * PODCAST_A_TRY_LINE).sp,
            )
        val inner = PODCAST_A_PANEL_WIDTH - 2 * PODCAST_A_PANEL_PAD
        measuredAEmptyLines(messages, labels) { text, which ->
            val message = which == AEmptyText.MESSAGE
            val widthPx = with(density) { metrics.dp(if (message) inner else inner - 2 * PODCAST_A_TRY_PAD).roundToPx() }
            measurer
                .measure(
                    text = text,
                    style = if (message) messageStyle else tryStyle,
                    constraints = Constraints(maxWidth = widthPx.coerceAtLeast(1)),
                ).lineCount
        }
    }
}
