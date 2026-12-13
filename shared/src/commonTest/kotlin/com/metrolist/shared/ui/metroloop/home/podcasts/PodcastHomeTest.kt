/*
 * MetroLoop (Metrolist fork), GPL-3.0.
 * T56: the podcast side's service. A fake source stands in for the database and YouTube, so hiding, failures and
 * the request limit are tested without a phone or a network.
 */

package com.metrolist.shared.ui.metroloop.home.podcasts

import com.metrolist.shared.model.EpisodeItem
import com.metrolist.shared.model.PodcastItem
import com.metrolist.shared.model.SongItem
import com.metrolist.shared.settings.HomeStyle
import com.metrolist.shared.settings.Settings
import com.russhwolf.settings.MapSettings
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.TimeZone
import kotlinx.datetime.minus
import kotlinx.datetime.toInstant
import kotlinx.datetime.toLocalDateTime
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Clock
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Instant

@OptIn(ExperimentalCoroutinesApi::class)
class PodcastHomeTest {
    private val settings = Settings(MapSettings())
    private var zone = TimeZone.of("Europe/Berlin")
    private var now = LocalDateTime(2026, 12, 12, 10, 0).toInstant(zone)
    private val clock =
        object : Clock {
            override fun now(): Instant = now
        }
    private val source = FakePodcastSource()
    private lateinit var home: PodcastHome

    @BeforeTest
    fun setUp() {
        Settings.replaceSharedForTest(settings)
        settings.metroLoopHomeStyle = HomeStyle.HOME_B
        settings.hidePodcasts = false
    }

    @AfterTest
    fun tearDown() {
        Settings.replaceSharedForTest(null)
    }

    @Test
    fun nothingIsFetchedWhenPodcastsAreHidden() =
        runTest {
            home = newHome()
            source.factsValue =
                PodcastFacts(
                    unfinished = listOf(Episode(song("e1"), "Sample show", 600_000, 0, 100)),
                    saved = emptyList(),
                    shows = listOf(show("Sample show")),
                )
            settings.hidePodcasts = true

            home.refresh()

            assertTrue(source.calls.isEmpty())
            val shown = home.state.value
            assertTrue(shown.carryOn.isEmpty())
            assertTrue(shown.newEpisodes.isEmpty())

            settings.hidePodcasts = false
            settings.metroLoopHomeStyle = HomeStyle.METROLIST
            home.refresh()
            assertTrue(source.calls.isEmpty())
        }

    @Test
    fun oneFailedShowLeavesTheRest() =
        runTest {
            home = newHome()
            val yesterday = today().minus(1, DateTimeUnit.DAY)
            source.factsValue = PodcastFacts(emptyList(), emptyList(), listOf(show("good"), show("bad")))
            source.pages["good"] = listOf(item("g1", "today"))
            source.fail = { it == "bad" }
            settings.metroloopHomePodcastsJson =
                episodeStoreJson.encodeToString(
                    EpisodeStore(
                        checked = mapOf("good" to yesterday, "bad" to yesterday),
                        account = "account-a",
                    ),
                )

            home.refresh()

            val store = episodeStoreJson.decodeFromString<EpisodeStore>(settings.metroloopHomePodcastsJson)
            assertEquals(today(), store.checked["good"])
            assertEquals(yesterday, store.checked["bad"])
            val news = home.state.value.newEpisodes
            assertEquals(
                setOf("g1"),
                news.flatMapTo(HashSet()) { group -> group.episodes.map { it.song.id } },
            )
        }

    @Test
    fun noMoreThanThreeRequestsAtOnce() =
        runTest {
            home = newHome()
            val shows = (1..25).map { show("show" + it) }
            source.factsValue = PodcastFacts(emptyList(), emptyList(), shows)
            shows.forEachIndexed { index, show -> source.pages[show.id] = listOf(item("e" + index, "today")) }
            source.delayMs = 10

            home.refresh()

            assertEquals(25, source.calls.count { it.startsWith("page:") })
            assertEquals(3, source.maxInFlight)
            val store = episodeStoreJson.decodeFromString<EpisodeStore>(settings.metroloopHomePodcastsJson)
            assertEquals(25, store.checked.size)
        }

    @Test
    fun theShowCapIsPerDayNotPerRefresh() =
        runTest {
            home = newHome()
            val shows = (1..30).map { show("show" + it) }
            source.factsValue = PodcastFacts(emptyList(), emptyList(), shows)

            home.refresh()
            home.refresh()

            assertEquals(25, source.calls.count { it.startsWith("page:") })
            val store = episodeStoreJson.decodeFromString<EpisodeStore>(settings.metroloopHomePodcastsJson)
            assertTrue(store.checked.isEmpty())
        }

    @Test
    fun aFailingShowWaitsBeforeItIsAskedAgain() =
        runTest {
            home = newHome()
            source.factsValue = PodcastFacts(emptyList(), emptyList(), listOf(show("good"), show("bad")))
            source.fail = { it == "bad" }

            home.refresh()
            assertEquals(2, source.calls.count { it.startsWith("page:") })

            now = now.plus(10.minutes)
            home.refresh()
            assertEquals(2, source.calls.count { it.startsWith("page:") })

            now = now.plus(21.minutes)
            home.refresh()
            assertEquals(3, source.calls.count { it.startsWith("page:") })
        }

    @Test
    fun anotherAccountThrowsTheStoreAway() =
        runTest {
            home = newHome()
            val store =
                EpisodeStore(
                    seen = listOf(SeenEpisode(Episode(song("e1"), "Sample show", 600_000, 0, 100), today(), today(), old = false)),
                    checked = mapOf("Sample show" to today()),
                    account = "account-a",
                )
            settings.metroloopHomePodcastsJson = episodeStoreJson.encodeToString(store)
            source.accountId = "account-b"
            source.offline = true
            source.factsValue = PodcastFacts(emptyList(), emptyList(), listOf(show("Sample show")))

            home.refresh()

            val kept = episodeStoreJson.decodeFromString<EpisodeStore>(settings.metroloopHomePodcastsJson)
            assertEquals("account-b", kept.account)
            assertTrue(kept.seen.isEmpty())
            assertTrue(kept.checked.isEmpty())
        }

    @Test
    fun aRefreshThatFinishesAfterHidingDoesNotPublish() =
        runTest {
            home = newHome()
            source.factsValue =
                PodcastFacts(
                    unfinished = listOf(Episode(song("e1"), "Sample show", 600_000, 0, 100)),
                    saved = emptyList(),
                    shows = listOf(show("Sample show")),
                )
            source.gates["page:Sample show"] = CompletableDeferred()

            val job = launch { home.refresh() }
            runCurrent()
            settings.hidePodcasts = true
            source.gates.getValue("page:Sample show").complete(Unit)
            job.join()

            val shown = home.state.value
            assertTrue(shown.carryOn.isEmpty())
            assertTrue(shown.shows.isEmpty())
        }

    @Test
    fun progressUpdatesWithoutRefresh() =
        runTest {
            // The owner's case: an episode plays while the podcast side stays open, then they return from the
            // player. The side must update by itself, with no side switch and no refresh.
            home = newHome()
            source.offline = true
            source.factsValue = factsWith(episode("e1", positionMs = 1_560_000L))
            home.refresh()
            runCurrent()
            val first = home.state.value
            assertEquals(34L * 60_000L, first.carryOn.single().leftMs)
            assertNull(home.fits(TimeChoice.THIRTY))

            source.writePosition("e1", 2_400_000L)
            runCurrent()
            advanceTimeBy(1_001)
            runCurrent()

            val updated = home.state.value
            assertEquals(20L * 60_000L, updated.carryOn.single().leftMs)
            assertEquals("e1", home.fits(TimeChoice.THIRTY)?.song?.id)
            assertNull(home.fits(TimeChoice.FIFTEEN))
            assertEquals(0, source.calls.count { it.startsWith("page:") })
            assertEquals(2, source.calls.count { it == "facts" })
        }

    @Test
    fun savingAShowUpdatesShowsWithoutNetwork() =
        runTest {
            home = newHome()
            source.offline = true
            source.factsValue = PodcastFacts(emptyList(), emptyList(), listOf(show("a")))
            home.refresh()
            runCurrent()
            val first = home.state.value
            assertEquals(listOf("a"), first.shows.map { it.first.id })

            source.writeFacts(PodcastFacts(emptyList(), emptyList(), listOf(show("a"), show("b"))))
            runCurrent()
            advanceTimeBy(1_001)
            runCurrent()

            val updated = home.state.value
            assertEquals(setOf("a", "b"), updated.shows.mapTo(HashSet()) { it.first.id })
            assertEquals(0, source.calls.count { it.startsWith("page:") })
        }

    @Test
    fun liveUpdatesAreDebounced() =
        runTest {
            home = newHome()
            source.offline = true
            source.factsValue = PodcastFacts(emptyList(), emptyList(), emptyList())
            home.refresh()
            runCurrent()
            val first = home.state.value
            assertTrue(first.carryOn.isEmpty())
            val readsBefore = source.calls.count { it == "facts" }

            source.writeFacts(factsWith(episode("a")))
            source.writeFacts(factsWith(episode("b")))
            source.writeFacts(factsWith(episode("c")))
            runCurrent()
            advanceTimeBy(999)
            runCurrent()
            val before = home.state.value
            assertTrue(before.carryOn.isEmpty())
            assertEquals(readsBefore, source.calls.count { it == "facts" }, "the burst is settled before the read")

            advanceTimeBy(2)
            runCurrent()
            val after = home.state.value
            val only = after.carryOn.single()
            assertEquals("c", only.song.id)
            assertEquals(readsBefore + 1, source.calls.count { it == "facts" }, "one read for the whole burst")
        }

    @Test
    fun nothingObservedWhenPodcastsHidden() =
        runTest {
            home = newHome()
            source.offline = true
            source.factsValue = factsWith(episode("e1"))
            home.refresh()
            runCurrent()
            assertEquals(1, source.changes.subscriptionCount.value)
            val visible = home.state.value
            assertTrue(visible.carryOn.isNotEmpty())

            settings.hidePodcasts = true
            source.writeFacts(factsWith(episode("e2")))
            runCurrent()
            advanceTimeBy(1_001)
            runCurrent()

            val hidden = home.state.value
            assertTrue(hidden.carryOn.isEmpty())
            assertEquals(0, source.changes.subscriptionCount.value)
        }

    @Test
    fun hidingAndShowingRestartsObservation() =
        runTest {
            home = newHome()
            source.offline = true
            source.factsValue = factsWith(episode("e1", positionMs = 1_560_000L))
            home.refresh()
            runCurrent()
            assertEquals(1, source.changes.subscriptionCount.value)

            home.setVisible(false)
            runCurrent()
            assertEquals(0, source.changes.subscriptionCount.value)
            val kept = home.state.value
            assertTrue(kept.carryOn.isNotEmpty(), "the last state stays for the trip back")

            home.setVisible(true)
            runCurrent()
            assertEquals(1, source.changes.subscriptionCount.value)
            source.writePosition("e1", 2_400_000L)
            runCurrent()
            advanceTimeBy(1_001)
            runCurrent()
            val updated = home.state.value
            assertEquals(20L * 60_000L, updated.carryOn.single().leftMs)
        }

    @Test
    fun aHiddenRefreshStopsObservation() =
        runTest {
            home = newHome()
            source.offline = true
            source.factsValue = factsWith(episode("e1"))
            home.refresh()
            runCurrent()
            assertEquals(1, source.changes.subscriptionCount.value)

            settings.hidePodcasts = true
            home.refresh()
            runCurrent()

            assertEquals(0, source.changes.subscriptionCount.value)
            val hidden = home.state.value
            assertTrue(hidden.carryOn.isEmpty())
        }

    @Test
    fun aSlowRefreshDoesNotOverwriteLiveData() =
        runTest {
            home = newHome()
            source.factsValue = factsWith(episode("e1", positionMs = 1_560_000L))
            source.gates["page:Sample show"] = CompletableDeferred()

            val job = launch { home.refresh() }
            runCurrent()
            source.writePosition("e1", 2_400_000L)
            runCurrent()
            advanceTimeBy(1_001)
            runCurrent()

            source.gates.getValue("page:Sample show").complete(Unit)
            job.join()
            runCurrent()

            val shown = home.state.value
            assertEquals(20L * 60_000L, shown.carryOn.single().leftMs)
        }

    @Test
    fun aThrowingLiveSourceKeepsTheLastState() =
        runTest {
            home = newHome()
            source.offline = true
            source.factsValue = factsWith(episode("e1"))
            source.changesError = IllegalStateException("boom")
            home.refresh()
            runCurrent()

            assertEquals(1, source.changeReads)
            val shown = home.state.value
            assertTrue(shown.carryOn.isNotEmpty(), "the last good state is kept")
        }

    private fun TestScope.newHome(): PodcastHome =
        PodcastHome(
            source,
            clock,
            { zone },
            backgroundScope,
            settings,
            Dispatchers.Unconfined,
            StandardTestDispatcher(testScheduler),
        ).also { home = it }

    private fun today(): LocalDate = now.toLocalDateTime(zone).date

    private fun episode(
        id: String,
        positionMs: Long = 0L,
    ) = Episode(song(id), "Sample show", 3_600_000L, positionMs, lastPlayed = 1L)

    private fun factsWith(vararg episodes: Episode) = PodcastFacts(episodes.toList(), emptyList(), listOf(show("Sample show")))

    private fun song(id: String) =
        SongItem(
            id = id,
            title = "Episode " + id,
            thumbnail = null,
            artists = emptyList(),
            album = null,
            duration = 600,
            musicVideoType = "MUSIC_VIDEO_TYPE_PODCAST_EPISODE",
            podcastId = "Sample show",
        )

    private fun item(
        id: String,
        date: String?,
    ) = EpisodeItem(
        id = id,
        title = "Episode " + id,
        thumbnail = null,
        publishDateText = date,
        duration = 600,
        podcastId = "good",
    )

    private fun show(id: String) =
        PodcastItem(
            id = id,
            title = "Show " + id,
            thumbnail = null,
            libraryAddedAt = 1,
        )

    private class FakePodcastSource : PodcastHomeSource {
        var factsValue = PodcastFacts(emptyList(), emptyList(), emptyList())
        var offline = false
        var accountId = "account-a"
        val pages = HashMap<String, List<EpisodeItem>>()
        var fail: (String) -> Boolean = { false }
        var delayMs = 0L
        val gates = HashMap<String, CompletableDeferred<Unit>>()
        val changes = MutableSharedFlow<Unit>(extraBufferCapacity = 64)
        var changesError: Throwable? = null
        var changeReads = 0
        val calls = mutableListOf<String>()
        var inFlight = 0
        var maxInFlight = 0

        override suspend fun facts(now: Long): PodcastFacts {
            calls += "facts"
            return factsValue
        }

        override fun localChanges(): Flow<Unit> =
            flow {
                changeReads++
                changesError?.let { throw it }
                emitAll(changes)
            }

        /** A playback-position write: the facts change and the source reports a change, as Room does. */
        fun writePosition(
            id: String,
            positionMs: Long,
        ) {
            factsValue =
                factsValue.copy(
                    unfinished =
                        factsValue.unfinished.map { episode ->
                            if (episode.song.id == id) episode.copy(positionMs = positionMs) else episode
                        },
                )
            changes.tryEmit(Unit)
        }

        fun writeFacts(value: PodcastFacts) {
            factsValue = value
            changes.tryEmit(Unit)
        }

        override suspend fun showPage(showId: String): List<EpisodeItem> {
            calls += "page:" + showId
            inFlight++
            if (inFlight > maxInFlight) maxInFlight = inFlight
            try {
                gates["page:" + showId]?.await()
                if (delayMs > 0) delay(delayMs)
                if (fail(showId)) throw IllegalStateException("failed request")
                return pages[showId].orEmpty()
            } finally {
                inFlight--
            }
        }

        override fun account(): String = accountId

        override fun online(): Boolean = !offline
    }
}
