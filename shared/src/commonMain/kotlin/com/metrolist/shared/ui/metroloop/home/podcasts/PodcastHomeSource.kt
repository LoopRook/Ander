/*
 * MetroLoop (Metrolist fork), GPL-3.0.
 * T56: everything the podcast side needs from the phone and YouTube, behind one small interface so the rules can be
 * driven by a fake in tests. The real one is at the bottom of this file.
 * T67: [localChanges] follows the phone's own flows, so progress and saves show without a refresh or a side switch.
 */

package com.metrolist.shared.ui.metroloop.home.podcasts

import com.metrolist.shared.api.YouTubeRepository
import com.metrolist.shared.auth.AuthManager
import com.metrolist.shared.db.MusicDatabase
import com.metrolist.shared.model.EpisodeItem
import com.metrolist.shared.model.HomeSection
import com.metrolist.shared.model.PodcastItem
import com.metrolist.shared.state.GlobalYouTube
import com.metrolist.shared.youtube.playback.PlaybackNetworkStateStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first

/** YouTube Music's Podcasts page. It is the same page with and without the "FEmusic_podcasts" alias. */
private const val PODCASTS_BROWSE_ID = "FEmusic_non_music_audio"

/** What YouTube Music's Podcasts page offers, in the order the page lists it. */
data class PodcastsPage(
    val shows: List<PodcastItem> = emptyList(),
    val episodes: List<EpisodeItem> = emptyList(),
)

/** The shows and episodes of a parsed Podcasts page, in page order and deduplicated. Song rows are not episodes. */
internal fun podcastsPageOf(sections: List<HomeSection>): PodcastsPage {
    val items = sections.flatMap { it.items }
    return PodcastsPage(
        shows = items.filterIsInstance<PodcastItem>().distinctBy { it.id },
        episodes = items.filterIsInstance<EpisodeItem>().distinctBy { it.id },
    )
}

/**
 * What the podcast service needs from the phone and YouTube Music. Each method either answers or throws; an empty
 * answer means "there is nothing", never "the request failed".
 */
interface PodcastHomeSource {
    suspend fun facts(now: Long): PodcastFacts

    /**
     * Emits whenever the phone's episode progress, saved episodes, subscribed podcasts or bookmarked podcast channels
     * change. It carries no data and does no read: the service settles a burst and then asks [facts] once. No network.
     */
    fun localChanges(): Flow<Unit>

    /** One saved show's first page. Throws when the request fails, so the show is not marked checked. */
    suspend fun showPage(showId: String): List<EpisodeItem>

    /** YouTube Music's Podcasts page. Throws when the request fails, so the day is not marked checked. */
    suspend fun podcastsPage(): PodcastsPage

    fun account(): String

    fun online(): Boolean
}

/** Where the real podcast side reads. Only the first page is requested, one browse per show per day. */
class YouTubePodcastHomeSource(
    private val database: MusicDatabase,
    private val youtube: YouTubeRepository = GlobalYouTube.repository,
) : PodcastHomeSource {
    override suspend fun facts(now: Long): PodcastFacts = database.podcastFacts(now)

    override fun localChanges(): Flow<Unit> =
        combine(
            database.dao().episodeListeningProgress(),
            database.dao().savedPodcastEpisodesByCreateDateAsc(),
            database.dao().subscribedPodcasts(),
            database.dao().bookmarkedPodcastChannels(),
        ) { _, _, _, _ -> }

    override suspend fun showPage(showId: String): List<EpisodeItem> {
        check(online()) { "Offline" }
        return youtube.getPodcastPages(showId).first().episodes
    }

    override suspend fun podcastsPage(): PodcastsPage {
        check(online()) { "Offline" }
        return podcastsPageOf(youtube.getHomePageData(browseId = PODCASTS_BROWSE_ID).sections)
    }

    override fun account(): String = AuthManager().dataSyncId

    override fun online(): Boolean = PlaybackNetworkStateStore.current.connected
}
