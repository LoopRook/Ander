/*
 * MetroLoop (Metrolist fork), GPL-3.0.
 * T164: an artist page without a radio is an empty answer; anything that went wrong is thrown. The pages are made up.
 */

package com.metrolist.shared.api

import com.metrolist.innertubex.InnerTube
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
import kotlinx.serialization.json.Json
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class ArtistRadioTest {
    @BeforeTest
    fun setUp() {
        Settings.replaceSharedForTest(Settings(MapSettings()))
    }

    @AfterTest
    fun tearDown() {
        Settings.replaceSharedForTest(null)
    }

    @Test
    fun aChannelWithoutARadioIsEmptyAndAFailureIsThrown() =
        runBlocking {
            val channel = """{"header":{"musicVisualHeaderRenderer":{"title":{"runs":[{"text":"Invented channel"}]}}}}"""
            assertEquals(emptyList(), repository(channel).artistRadioOrThrow("UCinvented"))

            val withRadio =
                """{"header":{"musicImmersiveHeaderRenderer":{"startRadioButton":{"buttonRenderer":{"navigationEndpoint":""" +
                    """{"watchEndpoint":{"playlistId":"RDEMinvented"}}}}}}}"""
            val failures =
                listOf(
                    repository("{}"),
                    repository(channel, HttpStatusCode.InternalServerError),
                    repository(withRadio, next = HttpStatusCode.InternalServerError),
                )
            failures.forEachIndexed { index, repository ->
                assertTrue(runCatching { repository.artistRadioOrThrow("UCinvented") }.isFailure, "failure $index is thrown")
                assertEquals(emptyList(), repository.startArtistRadio("UCinvented"), "the artist page's own button stays as it was")
            }
        }

    private fun repository(
        page: String,
        status: HttpStatusCode = HttpStatusCode.OK,
        next: HttpStatusCode = HttpStatusCode.OK,
    ): YouTubeRepository {
        val client =
            HttpClient(
                MockEngine { request ->
                    val isNext = request.url.encodedPath.endsWith("/next")
                    respond(
                        content = if (isNext) "{}" else page,
                        status = if (isNext) next else status,
                        headers = headersOf(HttpHeaders.ContentType, "application/json"),
                    )
                },
            ) {
                install(ContentNegotiation) { json(Json { ignoreUnknownKeys = true }) }
            }
        return YouTubeRepository(InnerTube(client, retryDelay = {}))
    }
}
