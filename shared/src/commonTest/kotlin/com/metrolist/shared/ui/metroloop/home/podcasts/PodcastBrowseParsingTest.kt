/*
 * MetroLoop (Metrolist fork), GPL-3.0.
 * T66: reading YouTube Music's Podcasts page. The response below is the signed-out shape (a browse with a shelf of
 * shows and a shelf of episodes) with invented names, hosts and ids; it carries nothing from an account.
 */

package com.metrolist.shared.ui.metroloop.home.podcasts

import com.metrolist.innertubex.InnerTube
import com.metrolist.shared.api.YouTubeRepository
import com.metrolist.shared.auth.YouTubeSyncState
import com.metrolist.shared.model.EpisodeItem
import com.metrolist.shared.model.PodcastItem
import com.metrolist.shared.settings.Settings
import com.russhwolf.settings.MapSettings
import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.headersOf
import io.ktor.serialization.kotlinx.json.json
import kotlinx.coroutines.runBlocking
import kotlinx.datetime.LocalDate
import kotlinx.serialization.json.Json
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals

class PodcastBrowseParsingTest {
    @BeforeTest
    fun setUp() {
        Settings.replaceSharedForTest(Settings(MapSettings()))
    }

    @AfterTest
    fun tearDown() {
        Settings.replaceSharedForTest(null)
        YouTubeSyncState.clear()
    }

    @Test
    fun aSignedOutPodcastsPageGivesItsShowsAndEpisodes() =
        runBlocking {
            val page = repository().getHomePageData(browseId = PODCASTS_BROWSE_ID)

            val podcasts = podcastsPageOf(page.sections)

            // The duplicated card is kept once; the plain song row is not an episode.
            assertEquals(listOf("MPSPshow-one", "MPSPshow-two"), podcasts.shows.map { it.id })
            assertEquals(listOf("episode-one", "episode-noshow"), podcasts.episodes.map { it.id })
            assertEquals("MPSPshow-one", podcasts.episodes.first().podcastId)
        }

    @Test
    fun anEpisodeWithoutAShowIsStoredAsNothing() {
        val page =
            PodcastsPage(
                shows = listOf(SHOW),
                episodes =
                    listOf(
                        episode("episode-linked", showId = "MPSPshow-one"),
                        episode("episode-noshow", showId = null),
                    ),
            )

        val store = EpisodeStore().withSuggestions(page, LocalDate(2026, 12, 12))

        assertEquals(listOf("MPSPshow-one"), store.suggestedShows.map { it.id })
        assertEquals(listOf("episode-linked"), store.suggestedEpisodes.map { it.song.id })
    }

    private fun episode(
        id: String,
        showId: String?,
    ) = EpisodeItem(
        id = id,
        title = "Invented episode " + id,
        thumbnail = null,
        duration = 1_200,
        podcastId = showId,
    )

    private fun repository(): YouTubeRepository {
        val client =
            HttpClient(
                MockEngine {
                    respond(
                        content = SIGNED_OUT_PODCASTS_RESPONSE,
                        status = HttpStatusCode.OK,
                        headers = headersOf(HttpHeaders.ContentType, "application/json"),
                    )
                },
            ) {
                install(ContentNegotiation) { json(Json { ignoreUnknownKeys = true }) }
            }
        return YouTubeRepository(InnerTube(client, retryDelay = {}))
    }

    private companion object {
        const val PODCASTS_BROWSE_ID = "FEmusic_non_music_audio"

        val SHOW =
            PodcastItem(
                id = "MPSPshow-one",
                title = "Invented show one",
                thumbnail = null,
                author = "Invented host one",
            )

        // The signed-out page shape: a tab section list with a carousel of show cards and a shelf of episode rows.
        const val SIGNED_OUT_PODCASTS_RESPONSE =
            """
            {"contents":{"singleColumnBrowseResultsRenderer":{"tabs":[{"tabRenderer":{"content":{"sectionListRenderer":{"contents":[
              {"musicCarouselShelfRenderer":{
                "header":{"musicCarouselShelfBasicHeaderRenderer":{"title":{"runs":[{"text":"Invented shelf"}]}}},
                "contents":[
                  {"musicTwoRowItemRenderer":{
                    "title":{"runs":[{"text":"Invented show one"}]},
                    "navigationEndpoint":{"browseEndpoint":{"browseId":"MPSPshow-one"}},
                    "subtitle":{"runs":[{"text":"Invented host one"}]}
                  }},
                  {"musicTwoRowItemRenderer":{
                    "title":{"runs":[{"text":"Invented show one"}]},
                    "navigationEndpoint":{"browseEndpoint":{"browseId":"MPSPshow-one"}}
                  }},
                  {"musicTwoRowItemRenderer":{
                    "title":{"runs":[{"text":"Invented show two"}]},
                    "navigationEndpoint":{"browseEndpoint":{"browseId":"MPSPshow-two"}},
                    "subtitle":{"runs":[{"text":"Invented host two"}]}
                  }}
                ]
              }},
              {"musicShelfRenderer":{
                "title":{"runs":[{"text":"Invented episodes"}]},
                "contents":[
                  {"musicMultiRowListItemRenderer":{
                    "onTap":{"watchEndpoint":{"videoId":"episode-one","watchEndpointMusicSupportedConfigs":{
                      "watchEndpointMusicConfig":{"musicVideoType":"MUSIC_VIDEO_TYPE_PODCAST_EPISODE"}}}},
                    "title":{"runs":[{"text":"Invented episode one"}]},
                    "secondSubtitle":{"runs":[{"text":"Invented show one","navigationEndpoint":{
                      "browseEndpoint":{"browseId":"MPSPshow-one"}}}]},
                    "fixedColumns":[{"musicResponsiveListItemFixedColumnRenderer":{"text":{"runs":[{"text":"20 min"}]}}}]
                  }},
                  {"musicMultiRowListItemRenderer":{
                    "onTap":{"watchEndpoint":{"videoId":"episode-noshow","watchEndpointMusicSupportedConfigs":{
                      "watchEndpointMusicConfig":{"musicVideoType":"MUSIC_VIDEO_TYPE_PODCAST_EPISODE"}}}},
                    "title":{"runs":[{"text":"Invented episode with no show"}]},
                    "secondSubtitle":{"runs":[{"text":"Invented host one","navigationEndpoint":{
                      "browseEndpoint":{"browseId":"UCinventedhost"}}}]}
                  }},
                  {"musicResponsiveListItemRenderer":{
                    "flexColumns":[{"musicResponsiveListItemFlexColumnRenderer":{
                      "text":{"runs":[{"text":"Invented video"}]}
                    }}],
                    "playlistItemData":{"videoId":"video-one"}
                  }}
                ]
              }}
            ]}}}}]}}}
            """
    }
}
