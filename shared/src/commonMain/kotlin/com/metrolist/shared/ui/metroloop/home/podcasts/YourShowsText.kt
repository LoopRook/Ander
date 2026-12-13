/*
 * MetroLoop (Metrolist fork), GPL-3.0.
 * T76: the one quiet line under a show in Your shows ("1 new", "21 min left", "Started").
 */

package com.metrolist.shared.ui.metroloop.home.podcasts

import androidx.compose.runtime.Composable
import com.metrolist.shared.generated.resources.Res
import com.metrolist.shared.generated.resources.metroloop_homea_show_new
import com.metrolist.shared.generated.resources.metroloop_podcast_min_left
import com.metrolist.shared.generated.resources.metroloop_shows_started
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource

/** The fact line of a waiting show: the new count, else the minutes left, else "Started". */
@Composable
fun showFactText(status: ShowStatus): String =
    when {
        status.newCount > 0 -> pluralStringResource(Res.plurals.metroloop_homea_show_new, status.newCount, status.newCount)
        status.minutes != null -> stringResource(Res.string.metroloop_podcast_min_left, status.minutes)
        else -> stringResource(Res.string.metroloop_shows_started)
    }
