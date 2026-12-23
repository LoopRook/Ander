/*
 * MetroLoop (Metrolist fork), GPL-3.0.
 * T136: when Home shows the December card for "Your year so far", and what it does.
 */

package com.metrolist.android.ui.metroloop

import android.widget.Toast
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import com.metrolist.shared.db.MusicDatabase
import com.metrolist.shared.generated.resources.Res
import com.metrolist.shared.generated.resources.metroloop_recap_hidden
import com.metrolist.shared.settings.Settings
import com.metrolist.shared.ui.metroloop.recap.RecapCard
import com.metrolist.shared.ui.metroloop.recap.RecapCardHolder
import com.metrolist.shared.ui.metroloop.recap.recapCardDue
import kotlinx.coroutines.CancellationException
import kotlinx.datetime.TimeZone
import kotlinx.datetime.todayIn
import org.jetbrains.compose.resources.stringResource
import kotlin.time.Clock

/** The card for Home, or null when it is not December, it was swiped away this year, or nothing was played yet. */
@Composable
fun rememberRecapCard(
    database: MusicDatabase,
    open: () -> Unit,
): RecapCard? {
    val today = Clock.System.todayIn(TimeZone.currentSystemDefault())
    val settings = Settings.shared
    val due = recapCardDue(today, settings.wrappedCardDismissedYear)
    // The statistics are only read while the card can show.
    LaunchedEffect(database, today, due) {
        if (!due) return@LaunchedEffect
        try {
            RecapCardHolder.load(database, today)
        } catch (error: CancellationException) {
            throw error
        } catch (_: Exception) {
            // Home goes without the card; the recap itself says what went wrong when it is opened.
        }
    }
    val context = LocalContext.current.applicationContext
    val hidden = stringResource(Res.string.metroloop_recap_hidden)
    val facts = RecapCardHolder.facts
    if (!due || facts == null) return null
    return remember(facts, today, open, hidden, context) {
        RecapCard(facts, open) {
            settings.wrappedCardDismissedYear = today.year
            Toast.makeText(context, hidden, Toast.LENGTH_LONG).show()
        }
    }
}
