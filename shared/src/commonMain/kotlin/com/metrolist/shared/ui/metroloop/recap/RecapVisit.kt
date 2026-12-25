/*
 * MetroLoop (Metrolist fork), GPL-3.0.
 * T148: one opening of the recap. Its numbers are read once and then stand still, also when the user goes to an artist from it and
 * comes back; what changes meanwhile shows at the next opening.
 */

package com.metrolist.shared.ui.metroloop.recap

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import com.metrolist.shared.api.lastfm.LastFmListen
import com.metrolist.shared.generated.resources.Res
import com.metrolist.shared.generated.resources.metroloop_recap_empty
import com.metrolist.shared.generated.resources.wrapped_lastfm_failed
import com.metrolist.shared.generated.resources.wrapped_sync_failed
import com.metrolist.shared.ui.statistics.StatisticsDateRange
import com.metrolist.shared.ui.wrapped.ReleaseYears
import com.metrolist.shared.ui.wrapped.computeListeningAge
import kotlinx.coroutines.delay
import org.jetbrains.compose.resources.stringResource
import kotlin.random.Random

/** The story waits this long for the plays that YouTube and Last.fm still have. */
internal const val RECAP_SYNC_WAIT_MS = 3_000L

/** What the story's music needs to go on after the user went somewhere from the story. */
internal class RecapSound {
    /** Where each song stopped. */
    val places = mutableMapOf<String, Long>()

    /** The commands the user's own player had been given when the story was left with its music on; null otherwise. */
    var away: Long? = null
}

@Stable
internal class RecapVisit(
    val range: StatisticsDateRange,
) {
    val sound = RecapSound()

    var years = ReleaseYears()
        private set

    /** Null until the numbers stand. */
    var story by mutableStateOf<RecapStory?>(null)
        private set

    /** The story of what was read until now; from here on nothing in it changes. */
    fun freeze(
        data: RecapData,
        years: ReleaseYears,
    ) {
        if (story != null) return
        this.years = years
        story = told(data, years, null)
    }

    /**
     * [years] came from YouTube while the story was open. The pages that need them may still come in at the end, before the last one,
     * as long as the story, at [page], has not got that far. A page that is there stays as it is.
     */
    fun late(
        years: ReleaseYears,
        page: Int,
    ) {
        val now = story ?: return
        this.years = years
        val next = told(now.data, years, now)
        val first = next.chapters.indices.firstOrNull { next.chapters[it] != now.chapters.getOrNull(it) } ?: return
        if (page < first) story = next
    }

    private fun told(
        data: RecapData,
        years: ReleaseYears,
        now: RecapStory?,
    ): RecapStory {
        val year = range.start.year
        val age =
            now?.age ?: computeListeningAge(data.snapshot.songs, data.snapshot.albums, years.songs, years.albums, years.songAlbums, year)
        val personality =
            now?.personality ?: recapPersonality(recapReadings(data, range, years.songs), recapTypeSet(year, RECAP_TYPE_SETS))
        return RecapStory(data, range, age, personality)
    }
}

/** The opening that is on, and what the last one read from Last.fm: that can take longer than a story waits. */
private object RecapVisits {
    var id: Long? = null
    var visit: RecapVisit? = null
    var listenedAs: String? = null
    var listens: List<LastFmListen> = emptyList()
}

/** What Last.fm told about [user] and [range]'s year in an earlier opening. */
internal fun keptListens(
    user: String?,
    range: StatisticsDateRange,
): List<LastFmListen> = if (user != null && RecapVisits.listenedAs == "$user ${range.start}") RecapVisits.listens else emptyList()

internal fun keepListens(
    user: String,
    range: StatisticsDateRange,
    listens: List<LastFmListen>,
) {
    RecapVisits.listenedAs = "$user ${range.start}"
    RecapVisits.listens = listens
}

/**
 * This opening's visit. The navigator takes the story down while an artist's page is over it and keeps only what is saved, so the
 * visit is found again by its saved number. As in [FreshEachOpening], the navigator's word on a new opening counts.
 */
@Composable
internal fun rememberRecapVisit(range: StatisticsDateRange): RecapVisit {
    val latest = RecapOpenings.latest
    var seen by rememberSaveable { mutableStateOf(latest) }
    var id by rememberSaveable { mutableLongStateOf(Random.nextLong()) }
    if (latest != null && seen != latest) {
        seen = latest
        id = Random.nextLong()
    }
    return remember(id) {
        RecapVisits.visit?.takeIf { RecapVisits.id == id } ?: RecapVisit(range).also {
            RecapVisits.id = id
            RecapVisits.visit = it
        }
    }
}

/** Starts the story with [data] when everything is in ([complete]), or when it has waited long enough. */
@Composable
internal fun FreezeRecap(
    visit: RecapVisit,
    data: RecapData?,
    years: ReleaseYears,
    complete: Boolean,
) {
    var waited by remember(visit) { mutableStateOf(false) }
    LaunchedEffect(visit) {
        delay(RECAP_SYNC_WAIT_MS)
        waited = true
    }
    LaunchedEffect(visit, data, years, complete || waited) {
        if (data != null && data.snapshot.totals.playCount > 0 && (complete || waited)) visit.freeze(data, years)
    }
}

/** Why there is no story, with what may be missing. */
@Composable
internal fun recapEmptyText(
    syncFailed: Boolean,
    lastFmFailed: Boolean,
): String =
    listOfNotNull(
        stringResource(Res.string.metroloop_recap_empty),
        stringResource(Res.string.wrapped_sync_failed).takeIf { syncFailed },
        stringResource(Res.string.wrapped_lastfm_failed).takeIf { lastFmFailed },
    ).joinToString("\n\n")
