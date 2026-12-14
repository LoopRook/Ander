/*
 * MetroLoop (Metrolist fork), GPL-3.0.
 * T76/T80: the words of Your shows: the one quiet line under a show ("2 new · Episode title", "21 min left · Episode
 * title") and the name of a day group.
 */

package com.metrolist.shared.ui.metroloop.home.podcasts

import androidx.compose.runtime.Composable
import com.metrolist.shared.generated.resources.Res
import com.metrolist.shared.generated.resources.metroloop_homea_show_new
import com.metrolist.shared.generated.resources.metroloop_podcast_min_left
import com.metrolist.shared.generated.resources.metroloop_shows_days_ago
import com.metrolist.shared.generated.resources.metroloop_shows_fact_title
import com.metrolist.shared.generated.resources.metroloop_shows_started
import com.metrolist.shared.ui.metroloop.home.b.DayWord
import com.metrolist.shared.ui.metroloop.home.b.dayWord
import com.metrolist.shared.ui.metroloop.home.b.dayWordText
import kotlinx.datetime.LocalDate
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource

/**
 * How a day group is named: a day word (today, yesterday, a weekday inside the last week), a count of days for an older
 * one, or nothing when the day is not known.
 */
sealed interface ShowsDayLabel {
    data class Word(
        val word: DayWord,
    ) : ShowsDayLabel

    data class DaysAgo(
        val days: Int,
    ) : ShowsDayLabel

    data object Unknown : ShowsDayLabel
}

fun showsDayLabel(
    day: LocalDate?,
    today: LocalDate,
): ShowsDayLabel {
    if (day == null) return ShowsDayLabel.Unknown
    dayWord(day, today)?.let { return ShowsDayLabel.Word(it) }
    val ago = (today.toEpochDays() - day.toEpochDays()).toInt()
    // A day ahead of today (a clock set back) is still today's news.
    return if (ago > 0) ShowsDayLabel.DaysAgo(ago) else ShowsDayLabel.Word(DayWord.Today)
}

/** The label's text, or null when the day is unknown. */
@Composable
fun showsDayLabelText(label: ShowsDayLabel): String? =
    when (label) {
        is ShowsDayLabel.Word -> dayWordText(label.word)
        is ShowsDayLabel.DaysAgo -> pluralStringResource(Res.plurals.metroloop_shows_days_ago, label.days, label.days)
        ShowsDayLabel.Unknown -> null
    }

/**
 * The fact line of a waiting show: the new count, else the minutes left, else "Started". With the episode a tap plays,
 * its title follows after a dot, so the row says what a tap will do.
 */
@Composable
fun showFactText(status: ShowStatus): String {
    val fact =
        when {
            status.newCount > 0 -> pluralStringResource(Res.plurals.metroloop_homea_show_new, status.newCount, status.newCount)
            status.minutes != null -> stringResource(Res.string.metroloop_podcast_min_left, status.minutes)
            else -> stringResource(Res.string.metroloop_shows_started)
        }
    val title =
        status.playEpisode
            ?.song
            ?.title
            ?.takeIf { it.isNotBlank() } ?: return fact
    return stringResource(Res.string.metroloop_shows_fact_title, fact, title)
}
