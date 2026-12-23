/*
 * MetroLoop (Metrolist fork), GPL-3.0.
 * T136: the day and month names Ander's pages write dates with (Three for today, the recap).
 */

package com.metrolist.shared.ui.metroloop.home

import androidx.compose.runtime.Composable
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
import com.metrolist.shared.generated.resources.metroloop_podcast_friday
import com.metrolist.shared.generated.resources.metroloop_podcast_monday
import com.metrolist.shared.generated.resources.metroloop_podcast_saturday
import com.metrolist.shared.generated.resources.metroloop_podcast_sunday
import com.metrolist.shared.generated.resources.metroloop_podcast_thursday
import com.metrolist.shared.generated.resources.metroloop_podcast_tuesday
import com.metrolist.shared.generated.resources.metroloop_podcast_wednesday
import kotlinx.datetime.DayOfWeek
import kotlinx.datetime.Month
import org.jetbrains.compose.resources.stringResource

@Composable
internal fun weekdayName(day: DayOfWeek): String =
    stringResource(
        when (day) {
            DayOfWeek.MONDAY -> Res.string.metroloop_podcast_monday
            DayOfWeek.TUESDAY -> Res.string.metroloop_podcast_tuesday
            DayOfWeek.WEDNESDAY -> Res.string.metroloop_podcast_wednesday
            DayOfWeek.THURSDAY -> Res.string.metroloop_podcast_thursday
            DayOfWeek.FRIDAY -> Res.string.metroloop_podcast_friday
            DayOfWeek.SATURDAY -> Res.string.metroloop_podcast_saturday
            DayOfWeek.SUNDAY -> Res.string.metroloop_podcast_sunday
        },
    )

@Composable
internal fun monthName(month: Month): String =
    stringResource(
        when (month) {
            Month.JANUARY -> Res.string.metroloop_homea_month_january
            Month.FEBRUARY -> Res.string.metroloop_homea_month_february
            Month.MARCH -> Res.string.metroloop_homea_month_march
            Month.APRIL -> Res.string.metroloop_homea_month_april
            Month.MAY -> Res.string.metroloop_homea_month_may
            Month.JUNE -> Res.string.metroloop_homea_month_june
            Month.JULY -> Res.string.metroloop_homea_month_july
            Month.AUGUST -> Res.string.metroloop_homea_month_august
            Month.SEPTEMBER -> Res.string.metroloop_homea_month_september
            Month.OCTOBER -> Res.string.metroloop_homea_month_october
            Month.NOVEMBER -> Res.string.metroloop_homea_month_november
            Month.DECEMBER -> Res.string.metroloop_homea_month_december
        },
    )
