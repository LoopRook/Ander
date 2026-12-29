/*
 * MetroLoop (Metrolist fork), GPL-3.0.
 * T47: the picks service. A fake source stands in for YouTube and the database, so the rules about days, failures,
 * saved days, accounts and blocking are tested without a phone or a network.
 */

package com.metrolist.shared.ui.metroloop.home.picks

import com.metrolist.shared.model.AlbumItem
import com.metrolist.shared.model.AlbumTiny
import com.metrolist.shared.model.ArtistItem
import com.metrolist.shared.model.ArtistPageResult
import com.metrolist.shared.model.ArtistTiny
import com.metrolist.shared.model.HomeSection
import com.metrolist.shared.model.SongItem
import com.metrolist.shared.model.YTItem
import com.metrolist.shared.settings.BlockedContent
import com.metrolist.shared.settings.HomeStyle
import com.metrolist.shared.settings.Settings
import com.metrolist.shared.ui.metroloop.home.mixIsAPart
import com.russhwolf.settings.MapSettings
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.yield
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toInstant
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Clock
import kotlin.time.Duration.Companion.days
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Instant

class HomePicksTest {
    private val settings = Settings(MapSettings())
    private var zone = TimeZone.of("Europe/Berlin")
    private var now = LocalDateTime(2026, 12, 10, 10, 0).toInstant(zone)
    private val clock =
        object : Clock {
            override fun now(): Instant {
                onNow()
                return now
            }
        }
    private var onNow: () -> Unit = {}
    private val source = FakePicksSource()
    private var prefetchAllowed = true
    private var scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
    private lateinit var picks: HomePicks

    @BeforeTest
    fun setUp() {
        Settings.replaceSharedForTest(settings)
        settings.metroLoopHomeStyle = HomeStyle.HOME_A
        settings.lastResolvedContentLanguage = "de-DE"
        picks = newPicks()
    }

    @AfterTest
    fun tearDown() {
        scope.cancel()
        Settings.replaceSharedForTest(null)
    }

    private fun newPicks(): HomePicks =
        HomePicks(source, clock, { zone }, scope, settings, Dispatchers.Unconfined, prefetchAllowed = { prefetchAllowed })

    /**
     * A picks service whose retry timers run on the test scheduler. The scope is always cancelled, also when an
     * assertion fails, so a waiting retry cannot outlive the test; the timeout fails a runaway chain instead of hanging.
     */
    private fun timedTest(block: suspend TestScope.(HomePicks, CoroutineScope) -> Unit) =
        runTest(timeout = 2.minutes) {
            val dispatcher = StandardTestDispatcher(testScheduler)
            val timedScope = CoroutineScope(SupervisorJob() + dispatcher)
            val timed =
                HomePicks(
                    source,
                    clock,
                    { zone },
                    timedScope,
                    settings,
                    dispatcher,
                    testScheduler.timeSource,
                    prefetchAllowed = { prefetchAllowed },
                )
            try {
                this.block(timed, timedScope)
            } finally {
                timedScope.cancel()
            }
        }

    /** The web's start takes turns by date; on this one it is the most played artist. */
    private fun startAtTheTopArtist() {
        now = LocalDateTime(2026, 12, 12, 10, 0).toInstant(zone)
    }

    @Test
    fun picksChangeOnceADay() =
        runTest {
            configureRealistic()
            picks.refresh()
            assertEquals(LocalDate(2026, 12, 10), picks.state.value.day)
            val firstMix = assertNotNull(picks.state.value.mix)

            now = LocalDateTime(2026, 12, 10, 23, 59).toInstant(zone)
            picks.refresh()
            assertEquals(LocalDate(2026, 12, 10), picks.state.value.day)

            now = LocalDateTime(2026, 12, 11, 0, 1).toInstant(zone)
            picks.refresh()
            assertEquals(LocalDate(2026, 12, 11), picks.state.value.day)
            val secondMix = assertNotNull(picks.state.value.mix)
            assertTrue(firstMix.songs.map { it.id } != secondMix.songs.map { it.id }, "the new day really makes a new mix")

            // The same instant seen in New York is still 10 December; the picks change once, not on every look.
            zone = TimeZone.of("America/New_York")
            picks.refresh()
            assertEquals(LocalDate(2026, 12, 11), picks.state.value.day)
            assertEquals(secondMix, picks.state.value.mix)
        }

    @Test
    fun aPlayDuringTheDayDoesNotChangeTheMix() =
        runTest {
            configureRealistic()
            picks.refresh()
            val mix = assertNotNull(picks.state.value.mix)
            val leaders = picks.state.value.leaders
            val radioCalls = source.calls.count { it.startsWith("radio:") }

            source.factsValue = richerFacts()
            now = LocalDateTime(2026, 12, 10, 12, 0).toInstant(zone)
            picks.refresh()

            assertEquals(mix, picks.state.value.mix)
            assertEquals(leaders, picks.state.value.leaders)
            assertEquals(radioCalls, source.calls.count { it.startsWith("radio:") })
        }

    @Test
    fun otherLeadersAreReadyAfterRefresh() =
        runTest {
            configureRealistic()
            picks.refresh()
            val leaders = picks.state.value.leaders
            assertTrue(leaders.size > 1, "there are other leaders to prepare")
            assertEquals(
                leaders.map { it.id }.toSet(),
                savedPicks().mixSettled,
                "every leader's mix is settled by the refresh",
            )
            val radioCalls = source.calls.count { it.startsWith("radio:") }

            leaders.forEach { leader ->
                picks.lead(leader.id)
                assertEquals(
                    leader.id,
                    picks.state.value.mix
                        ?.leaderId,
                )
                assertNotNull(
                    picks.state.value.mix
                        ?.songs
                        ?.lastOrNull(),
                    "the leader's mix shows at once",
                )
            }

            assertEquals(radioCalls, source.calls.count { it.startsWith("radio:") }, "a ready leader is not fetched again")
        }

    @Test
    fun preparedMixesStayForTheDay() =
        runTest {
            configureRealistic()
            picks.refresh()
            val leaders = picks.state.value.leaders
            val radioCalls = source.calls.count { it.startsWith("radio:") }
            assertEquals(
                leaders.map { it.id }.toSet(),
                savedPicks().mixes.keys,
                "the saved day holds each leader's mix by ID",
            )

            val restarted = newPicks()
            restarted.refresh()

            assertEquals(radioCalls, source.calls.count { it.startsWith("radio:") }, "a restart on the same day refetches no mix")
            leaders.forEach { leader ->
                restarted.lead(leader.id)
                assertEquals(
                    leader.id,
                    restarted.state.value.mix
                        ?.leaderId,
                )
            }
            assertEquals(radioCalls, source.calls.count { it.startsWith("radio:") })
        }

    @Test
    fun preparingMixesKeepsToThreeRequests() =
        runTest {
            configureRealistic()
            source.delayMs = 5
            picks.refresh()

            assertTrue(source.maxInFlight <= 3, "at most three requests at once, saw ${source.maxInFlight}")
            assertTrue(source.maxRadioInFlight <= 1, "one leader at a time, saw ${source.maxRadioInFlight} radios at once")
            assertTrue(
                source.calls.count { it.startsWith("radio:") } >= picks.state.value.leaders.size,
                "preparing asked for every leader's radio",
            )
            assertEquals(
                picks.state.value.leaders
                    .map { it.id }
                    .toSet(),
                savedPicks().mixSettled,
            )
        }

    @Test
    fun loadingEndsBeforePreparingFinishes() =
        runTest {
            configureRealistic()
            val facts = richFacts()
            val leaders = mixLeaders(facts)
            val dayLeader = assertNotNull(leaderOfTheDay(leaders, LocalDate(2026, 12, 10)))
            val preparedFirst = leadersOfTheDay(leaders, LocalDate(2026, 12, 10))[1]
            val gate = gate("radio:${preparedFirst.id}")
            val job = launch { picks.refresh() }
            runCurrent()

            assertFalse(picks.state.value.loading, "the page stops loading before preparation ends")
            assertNotNull(picks.state.value.mix, "the day's mix is already shown")
            assertEquals(1, source.calls.count { it == "radio:${preparedFirst.id}" }, "preparation is still running")
            assertFalse(preparedFirst.id in savedPicks().mixSettled)

            gate.complete(Unit)
            job.join()
            assertTrue(preparedFirst.id in savedPicks().mixSettled)
        }

    @Test
    fun preparingRunsAlongsideTheArtistCheck() =
        runTest {
            configureRealistic()
            val facts = richFacts()
            val today = LocalDate(2026, 12, 10)
            val leaders = mixLeaders(facts)
            val dayLeader = assertNotNull(leaderOfTheDay(leaders, today))
            val preparedFirst = leadersOfTheDay(leaders, today)[1]
            val usedByVisibleParts =
                deeperArtistsToday(facts, today)
                    .mapTo(HashSet()) { it.id }
                    .apply {
                        add(assertNotNull(nearFavourite(leaders, dayLeader, today)).id)
                        add(leaders.first().id)
                    }
            val checkPage =
                artistsToCheck(facts, ReleaseStore(), today)
                    .map { it.id }
                    .first { it !in usedByVisibleParts }
            val radioGate = gate("radio:${preparedFirst.id}")
            val pageGate = gate("artist:$checkPage")
            val job = launch { picks.refresh() }
            runCurrent()

            assertEquals(1, source.calls.count { it == "radio:${preparedFirst.id}" }, "preparing is fetching a leader")
            assertEquals(1, source.calls.count { it == "artist:$checkPage" }, "the daily check is fetching a page")
            assertTrue(source.inFlight >= 2, "preparing and the check are in flight together, saw ${source.inFlight}")

            radioGate.complete(Unit)
            pageGate.complete(Unit)
            job.join()
            assertTrue(source.maxInFlight <= 3, "still at most three requests at once, saw ${source.maxInFlight}")
        }

    @Test
    fun leadWhilePreparingSharesTheRequest() =
        runTest {
            configureRealistic()
            val facts = richFacts()
            val leaders = mixLeaders(facts)
            val dayLeader = assertNotNull(leaderOfTheDay(leaders, LocalDate(2026, 12, 10)))
            val target = leaders.first { it.id != dayLeader.id }
            val gate = gate("radio:${target.id}")
            val job = launch { picks.refresh() }
            runCurrent()
            assertEquals(1, source.calls.count { it == "radio:${target.id}" }, "preparation is fetching the leader")

            val tap = launch { picks.lead(target.id) }
            runCurrent()
            assertEquals(1, source.calls.count { it == "radio:${target.id}" }, "the tap waits for the running request")

            gate.complete(Unit)
            tap.join()
            job.join()
            assertEquals(1, source.calls.count { it == "radio:${target.id}" }, "one shared request for the leader")
            assertEquals(
                target.id,
                picks.state.value.mix
                    ?.leaderId,
            )
        }

    @Test
    fun metrolistStyleStopsPreparing() =
        runTest {
            configureRealistic()
            val facts = richFacts()
            val leaders = mixLeaders(facts)
            val dayLeader = assertNotNull(leaderOfTheDay(leaders, LocalDate(2026, 12, 10)))
            val target = leadersOfTheDay(leaders, LocalDate(2026, 12, 10))[1]
            val later = leaders.filter { it.id != dayLeader.id && it.id != target.id }
            val gate = gate("radio:${target.id}")
            val job = launch { picks.refresh() }
            runCurrent()
            assertEquals(1, source.calls.count { it == "radio:${target.id}" }, "preparation is fetching the leader")

            settings.metroLoopHomeStyle = HomeStyle.METROLIST
            gate.complete(Unit)
            job.join()

            assertTrue(
                later.none { leader -> source.calls.any { it == "radio:${leader.id}" } },
                "no leader is prepared after the style changes",
            )
        }

    @Test
    fun aFirstFailureInsideLeadIsRetriedLater() =
        runTest {
            configureRealistic()
            val facts = richFacts()
            val leaders = mixLeaders(facts)
            val dayLeader = assertNotNull(leaderOfTheDay(leaders, LocalDate(2026, 12, 10)))
            val target = leaders.first { it.id != dayLeader.id }
            val gate = gate("radio:${dayLeader.id}")
            val job = launch { picks.refresh() }
            runCurrent()
            job.cancelAndJoin()
            gate.complete(Unit)
            runCurrent()

            source.radios[target.id] = emptyList()
            picks.lead(target.id)
            assertEquals(
                target.id,
                picks.state.value.mix
                    ?.leaderId,
            )
            assertEquals(1, source.calls.count { it == "radio:${target.id}" }, "the first attempt inside lead failed")
            assertFalse(target.id in savedPicks().mixSettled)

            now += 31.minutes
            source.radios[target.id] = (1..5).map { song("retry-$it", "Retry $it", target.id, target.name) }
            picks.lead(target.id)
            assertEquals(2, source.calls.count { it == "radio:${target.id}" }, "lead retries a first failure later")
            assertTrue(target.id in savedPicks().mixSettled)
        }

    @Test
    fun aFailedLeaderIsTriedAgainOnLead() =
        runTest {
            configureRealistic()
            val dayLeader = assertNotNull(leaderOfTheDay(mixLeaders(richFacts()), LocalDate(2026, 12, 10)))
            val target = mixLeaders(richFacts()).first { it.id != dayLeader.id }
            source.radios[target.id] = emptyList()
            picks.refresh()

            assertFalse(target.id in savedPicks().mixSettled, "a failed radio leaves the leader unsettled")
            assertEquals(1, source.calls.count { it == "radio:${target.id}" }, "preparing tried the failed leader once")

            picks.lead(target.id)
            assertEquals(
                target.id,
                picks.state.value.mix
                    ?.leaderId,
            )
            assertEquals(2, source.calls.count { it == "radio:${target.id}" }, "a tap asks the failed leader again at once")

            now += 31.minutes
            source.radios[target.id] = (1..5).map { song("again-$it", "Again $it", target.id, target.name) }
            picks.lead(target.id)
            assertEquals(3, source.calls.count { it == "radio:${target.id}" }, "lead retries the failed leader later")
            assertTrue(target.id in savedPicks().mixSettled)
        }

    @Test
    fun cancellingRefreshStopsPreparing() =
        runTest {
            configureRealistic()
            val dayLeader = assertNotNull(leaderOfTheDay(mixLeaders(richFacts()), LocalDate(2026, 12, 10)))
            val leaders = mixLeaders(richFacts())
            val target = leadersOfTheDay(leaders, LocalDate(2026, 12, 10))[1]
            val later = leaders.filter { it.id != dayLeader.id && it.id != target.id }
            val gate = gate("radio:${target.id}")
            val job = launch { picks.refresh() }
            runCurrent()

            assertEquals(1, source.calls.count { it == "radio:${target.id}" }, "preparing reached the gate")
            job.cancelAndJoin()
            gate.complete(Unit)
            runCurrent()

            assertTrue(later.none { it.id in savedPicks().mixSettled }, "no later leader was prepared after the cancel")
            assertTrue(later.none { leader -> source.calls.count { it == "radio:${leader.id}" } > 0 })
            assertFalse(target.id in savedPicks().mixSettled)
        }

    @Test
    fun aFailedLeaderIsRetriedAfterCoolOff() =
        timedTest { timed, _ ->
            configureRealistic()
            val facts = richFacts()
            val leaders = mixLeaders(facts)
            val dayLeader = assertNotNull(leaderOfTheDay(leaders, LocalDate(2026, 12, 10)))
            val target = leaders.first { it.id != dayLeader.id }

            source.radios[target.id] = emptyList()
            timed.refresh()
            assertEquals(1, source.calls.count { it == "radio:${target.id}" })
            assertFalse(target.id in savedPicks().mixSettled)

            source.radios[target.id] = (1..5).map { song("retry-$it", "Retry $it", target.id, target.name) }
            now += 31.minutes
            advanceTimeBy(31.minutes)
            runCurrent()

            assertEquals(2, source.calls.count { it == "radio:${target.id}" }, "the retry after the cool-off asked again")
            assertTrue(target.id in savedPicks().mixSettled)
            assertEquals(5, savedPicks().mixes.getValue(target.id).newToYou)
        }

    @Test
    fun aLeaderThatAlwaysFailsSettlesAfterThreeTries() =
        timedTest { timed, _ ->
            configureRealistic()
            val facts = richFacts()
            val leaders = mixLeaders(facts)
            val dayLeader = assertNotNull(leaderOfTheDay(leaders, LocalDate(2026, 12, 10)))
            val target = leaders.first { it.id != dayLeader.id }

            source.radios[target.id] = emptyList()
            timed.refresh()
            assertEquals(1, source.calls.count { it == "radio:${target.id}" })
            assertFalse(target.id in savedPicks().mixSettled)

            repeat(2) {
                now += 31.minutes
                advanceTimeBy(31.minutes)
                runCurrent()
            }

            assertEquals(3, source.calls.count { it == "radio:${target.id}" }, "three tries at most")
            assertTrue(target.id in savedPicks().mixSettled, "a radio that always fails still settles")
            assertEquals(0, savedPicks().mixes.getValue(target.id).newToYou, "the settled mix is the history-only one")

            now += 31.minutes
            advanceTimeBy(31.minutes)
            runCurrent()
            assertEquals(3, source.calls.count { it == "radio:${target.id}" }, "no fourth try")
        }

    @Test
    fun leadingAnUnsettledLeaderAsksAgainAtOnce() =
        runTest {
            configureRealistic()
            val facts = richFacts()
            val leaders = mixLeaders(facts)
            val dayLeader = assertNotNull(leaderOfTheDay(leaders, LocalDate(2026, 12, 10)))
            val target = leaders.first { it.id != dayLeader.id }
            source.radios[target.id] = emptyList()
            picks.refresh()
            assertEquals(1, source.calls.count { it == "radio:${target.id}" })
            assertFalse(target.id in savedPicks().mixSettled)

            picks.lead(target.id)
            assertEquals(
                2,
                source.calls.count { it == "radio:${target.id}" },
                "a tap asks again at once, also inside the cool-off",
            )
            assertEquals(
                target.id,
                picks.state.value.mix
                    ?.leaderId,
            )
            assertFalse(picks.state.value.mixSettled, "the unfinished mix is not shown as finished")

            source.radios[target.id] = (1..5).map { song("lead-$it", "Lead $it", target.id, target.name) }
            now += 2.minutes
            picks.lead(target.id)
            assertTrue(picks.state.value.mixSettled)
            assertTrue(target.id in savedPicks().mixSettled)
        }

    @Test
    fun triesAreSavedAndSurviveARestart() =
        runTest {
            configureRealistic()
            val facts = richFacts()
            val leaders = mixLeaders(facts)
            val dayLeader = assertNotNull(leaderOfTheDay(leaders, LocalDate(2026, 12, 10)))
            val target = leaders.first { it.id != dayLeader.id }
            source.radios[target.id] = emptyList()

            picks.refresh()
            assertEquals(1, savedPicks().mixTries[target.id], "the first try is saved with the day")

            newPicks().refresh()
            assertEquals(2, savedPicks().mixTries[target.id])

            newPicks().refresh()
            assertEquals(3, savedPicks().mixTries[target.id])
            assertTrue(target.id in savedPicks().mixSettled, "the third try settles the history-only mix")

            newPicks().refresh()
            assertEquals(3, source.calls.count { it == "radio:${target.id}" }, "a restart grants no fourth try")
        }

    @Test
    fun anOfflineRetryDoesNotSpendAnAttempt() =
        timedTest { timed, _ ->
            configureRealistic()
            val facts = richFacts()
            val leaders = mixLeaders(facts)
            val dayLeader = assertNotNull(leaderOfTheDay(leaders, LocalDate(2026, 12, 10)))
            val target = leaders.first { it.id != dayLeader.id }

            source.radios[target.id] = emptyList()
            timed.refresh()
            assertEquals(1, source.calls.count { it == "radio:${target.id}" })

            source.offline = true
            now += 31.minutes
            advanceTimeBy(31.minutes)
            runCurrent()
            assertEquals(1, source.calls.count { it == "radio:${target.id}" }, "an offline retry asks nothing")
            assertFalse(target.id in savedPicks().mixSettled)

            source.offline = false
            source.radios[target.id] = (1..5).map { song("back-$it", "Back $it", target.id, target.name) }
            now += 31.minutes
            advanceTimeBy(31.minutes)
            runCurrent()
            assertEquals(2, source.calls.count { it == "radio:${target.id}" }, "the next online retry counts and succeeds")
            assertTrue(target.id in savedPicks().mixSettled)
        }

    @Test
    fun anOfflineMixWithDownloadedSongsIsSettled() =
        runTest {
            source.factsValue =
                ListeningFacts(
                    songs =
                        (1..3).map { index ->
                            val value = song("known-$index", "Known $index", "UCLeader", "Leader", downloaded = true)
                            KnownSong(value, setOf(value.id), 1, now.toEpochMilliseconds() - DAY_MS, false, true)
                        },
                    artists = listOf(KnownArtist("UCLeader", "Leader", null, 5, 3, 0)),
                    coveredSince = now.toEpochMilliseconds() - 30L * DAY_MS,
                )
            source.radios["UCLeader"] = emptyList()
            picks.refresh()
            assertEquals(
                listOf("UCLeader"),
                picks.state.value.leaders
                    .map { it.id },
            )
            assertFalse("UCLeader" in savedPicks().mixSettled)
            assertEquals(
                3,
                picks.state.value.mix
                    ?.songs
                    ?.size,
            )

            assertFalse(picks.state.value.offline)
            source.offline = true
            picks.refresh()
            assertTrue(picks.state.value.offline, "the offline view says so")
            assertTrue(picks.state.value.mixSettled, "an offline mix with downloaded songs is playable")
            assertEquals(
                3,
                picks.state.value.mix
                    ?.songs
                    ?.size,
            )

            picks.lead("UCLeader")
            assertTrue(picks.state.value.mixSettled)
            assertFalse("UCLeader" in savedPicks().mixSettled, "the saved record stays unsettled")
        }

    @Test
    fun aFailedFactsReadReschedulesTheRetry() =
        timedTest { timed, _ ->
            configureRealistic()
            val facts = richFacts()
            val leaders = mixLeaders(facts)
            val dayLeader = assertNotNull(leaderOfTheDay(leaders, LocalDate(2026, 12, 10)))
            val target = leaders.first { it.id != dayLeader.id }

            source.radios[target.id] = emptyList()
            timed.refresh()
            assertEquals(1, source.calls.count { it == "radio:${target.id}" })

            source.fail = { it == "facts" }
            now += 31.minutes
            advanceTimeBy(31.minutes)
            runCurrent()
            assertEquals(1, source.calls.count { it == "radio:${target.id}" }, "the failed facts read asked no radio")
            assertFalse(target.id in savedPicks().mixSettled)

            source.fail = { false }
            source.radios[target.id] = (1..5).map { song("facts-$it", "Facts $it", target.id, target.name) }
            now += 31.minutes
            advanceTimeBy(31.minutes)
            runCurrent()
            assertEquals(2, source.calls.count { it == "radio:${target.id}" }, "the chain went on after the facts read failed")
            assertTrue(target.id in savedPicks().mixSettled)
        }

    // T90: the page's "Home didn't load" line and its Try again button read these two flows.
    @Test
    fun aFailedFactsReadOrHomeRequestIsReportedUntilTheNextGoodRefresh() =
        runTest {
            assertFalse(picks.busy.value)
            source.fail = { it == "facts" }
            picks.refresh()
            assertTrue(picks.loadFailed.value, "the phone's facts could not be read")
            assertFalse(picks.busy.value, "the whole refresh has returned")

            source.fail = { it == "home" }
            picks.refresh()
            assertTrue(picks.loadFailed.value, "no history, and the home request failed")

            source.fail = { false }
            picks.refresh()
            assertTrue(picks.loadFailed.value, "an ordinary refresh waits out the pause after a failure")
            picks.tryAgain()
            assertFalse(picks.loadFailed.value, "the Try again button asks at once, and a good answer clears it")
            assertFalse(picks.busy.value)
        }

    @Test
    fun offlineMixIsAPartOnlyWhenItHasSongsThatCanPlay() {
        val leader = KnownArtist("UCLeader", "Leader", null, 5, 3, 0)
        val playable = YourMix("UCLeader", listOf(song("m1", "Mix 1", "UCLeader", "Leader", downloaded = true)), emptySet())
        val empty = YourMix("UCLeader", emptyList(), emptySet())
        // online: a leader is enough, the songs may still be on the way ("Getting ready")
        assertTrue(mixIsAPart(HomePicksState(leaders = listOf(leader), mix = empty)))
        // offline: nothing playable, so no mix part, whatever the leaders say
        assertFalse(mixIsAPart(HomePicksState(leaders = listOf(leader), mix = empty, offline = true)))
        assertFalse(mixIsAPart(HomePicksState(leaders = listOf(leader), mix = null, offline = true)))
        assertTrue(mixIsAPart(HomePicksState(leaders = listOf(leader), mix = playable, mixSettled = true, offline = true)))
    }

    @Test
    fun rapidTapsDoNotSpendExtraAttempts() =
        runTest {
            configureRealistic()
            val facts = richFacts()
            val leaders = mixLeaders(facts)
            val dayLeader = assertNotNull(leaderOfTheDay(leaders, LocalDate(2026, 12, 10)))
            val target = leaders.first { it.id != dayLeader.id }
            source.radios[target.id] = emptyList()
            picks.refresh()
            assertEquals(1, source.calls.count { it == "radio:${target.id}" })

            picks.lead(target.id)
            assertEquals(2, source.calls.count { it == "radio:${target.id}" }, "the first tap asks at once")
            picks.lead(target.id)
            picks.lead(target.id)
            assertEquals(
                2,
                source.calls.count { it == "radio:${target.id}" },
                "later taps inside the same minute share the answer",
            )
            assertFalse(target.id in savedPicks().mixSettled)
        }

    @Test
    fun aRefreshDoesNotPushBackTheWaitingRetry() =
        timedTest { timed, _ ->
            configureRealistic()
            val facts = richFacts()
            val leaders = mixLeaders(facts)
            val dayLeader = assertNotNull(leaderOfTheDay(leaders, LocalDate(2026, 12, 10)))
            val target = leaders.first { it.id != dayLeader.id }

            source.radios[target.id] = emptyList()
            timed.refresh()
            assertEquals(1, source.calls.count { it == "radio:${target.id}" })
            source.radios[target.id] = (1..5).map { song("pushed-$it", "Pushed $it", target.id, target.name) }

            now += 10.minutes
            advanceTimeBy(10.minutes)
            runCurrent()
            timed.refresh()
            assertEquals(1, source.calls.count { it == "radio:${target.id}" }, "the refresh waits out the cool-off")

            now += 21.minutes
            advanceTimeBy(21.minutes)
            runCurrent()
            assertEquals(2, source.calls.count { it == "radio:${target.id}" }, "the retry waited from the first failure")
            assertTrue(target.id in savedPicks().mixSettled)
        }

    @Test
    fun timersAreCancelledOnADayChange() =
        timedTest { timed, timedScope ->
            configureRealistic()
            val facts = richFacts()
            val leaders = mixLeaders(facts)
            val dayLeader = assertNotNull(leaderOfTheDay(leaders, LocalDate(2026, 12, 10)))
            val target = leaders.first { it.id != dayLeader.id }
            runCurrent()
            val parent = timedScope.coroutineContext[Job]!!

            source.radios[target.id] = emptyList()
            timed.refresh()
            runCurrent()
            val waiting = parent.children.count { it.isActive }
            assertTrue(waiting >= 2, "the radio retry is waiting")

            now += 1.days
            timed.lead(dayLeader.id)
            runCurrent()
            assertEquals(waiting - 1, parent.children.count { it.isActive }, "the old day's retry is cancelled")
        }

    @Test
    fun wideningFindsAStrangerViaTheNextLeader() =
        runTest {
            val facts = nearFacts()
            source.factsValue = facts
            val day = LocalDate(2026, 12, 10)
            val leaders = mixLeaders(facts)
            val mixLeader = assertNotNull(leaderOfTheDay(leaders, day))
            val near = assertNotNull(nearFavourite(leaders, mixLeader, day))
            nearPage(near.id)
            nearPage(mixLeader.id, listOf(ArtistItem("UCStranger", "Stranger", null)))
            nearStranger("UCStranger")

            picks.refresh()

            assertTrue(kindNames().contains(PickKind.SOMEWHERE_NEAR), "the next leader's stranger fills the card")
            assertTrue("today:SOMEWHERE_NEAR" in savedPicks().made)
            assertEquals(1, source.calls.count { it == "artist:UCStranger" })
        }

    @Test
    fun wideningFindsAStrangerViaTheSecondHop() =
        runTest {
            val facts = nearFacts(known = 1)
            source.factsValue = facts
            val day = LocalDate(2026, 12, 10)
            val leaders = mixLeaders(facts)
            val mixLeader = assertNotNull(leaderOfTheDay(leaders, day))
            val near = assertNotNull(nearFavourite(leaders, mixLeader, day))
            nearPage(near.id, listOf(ArtistItem("UCKnown1", "Known 1", null)))
            nearPage("UCKnown1", listOf(ArtistItem("UCSecondHop", "Second Hop", null)))
            nearPage(mixLeader.id)
            nearStranger("UCSecondHop")

            picks.refresh()

            assertTrue(kindNames().contains(PickKind.SOMEWHERE_NEAR), "a stranger of a stranger fills the card")
            assertEquals(1, source.calls.count { it == "artist:UCSecondHop" })
        }

    @Test
    fun theNearPageCapHolds() =
        runTest {
            val facts = nearFacts(leaders = 3, known = 15)
            source.factsValue = facts
            val day = LocalDate(2026, 12, 10)
            val leaders = mixLeaders(facts)
            val knownIds = (1..15).map { "UCKnown$it" }
            leaders.forEachIndexed { index, leader ->
                val similar = (1..5).map { n -> "UCKnown${index * 5 + n}" }
                nearPage(leader.id, similar.map { ArtistItem(it, "Known $it", null) })
            }
            knownIds.forEach { nearPage(it) }

            picks.refresh()

            val strangerCalls = source.calls.count { call -> knownIds.any { call == "artist:$it" } }
            assertEquals(10, strangerCalls, "the twelve-page budget stops the widening")
            assertFalse(kindNames().contains(PickKind.SOMEWHERE_NEAR))
            assertTrue("today:SOMEWHERE_NEAR" in savedPicks().made)
        }

    @Test
    fun allKnownSettlesNearEmpty() =
        runTest {
            val facts = nearFacts(known = 2)
            source.factsValue = facts
            val day = LocalDate(2026, 12, 10)
            val leaders = mixLeaders(facts)
            val mixLeader = assertNotNull(leaderOfTheDay(leaders, day))
            val near = assertNotNull(nearFavourite(leaders, mixLeader, day))
            val known = listOf(ArtistItem("UCKnown1", "Known 1", null), ArtistItem("UCKnown2", "Known 2", null))
            nearPage(near.id, known)
            nearPage(mixLeader.id, known)
            nearPage("UCKnown1")
            nearPage("UCKnown2")

            picks.refresh()

            assertFalse(kindNames().contains(PickKind.SOMEWHERE_NEAR))
            assertTrue("today:SOMEWHERE_NEAR" in savedPicks().made)
            assertEquals(1, savedPicks().todayTries["SOMEWHERE_NEAR"], "the empty kind is counted for its retry")
        }

    @Test
    fun aFailedNearRetryFindsThePick() =
        timedTest { timed, _ ->
            val facts = nearFacts()
            source.factsValue = facts
            val day = LocalDate(2026, 12, 10)
            val leaders = mixLeaders(facts)
            val mixLeader = assertNotNull(leaderOfTheDay(leaders, day))
            val near = assertNotNull(nearFavourite(leaders, mixLeader, day))
            nearPage(near.id, listOf(ArtistItem("UCStranger", "Stranger", null)))
            nearPage(mixLeader.id, listOf(ArtistItem("UCStranger", "Stranger", null)))
            nearStranger("UCStranger")
            source.fail = { it == "artist:UCStranger" }

            timed.refresh()
            assertFalse(kindNames(timed).contains(PickKind.SOMEWHERE_NEAR))
            assertFalse("today:SOMEWHERE_NEAR" in savedPicks().made)
            assertEquals(1, savedPicks().todayTries["SOMEWHERE_NEAR"])

            source.fail = { false }
            now += 31.minutes
            advanceTimeBy(31.minutes)
            runCurrent()

            assertTrue(kindNames(timed).contains(PickKind.SOMEWHERE_NEAR), "the failed kind retries and fills")
            assertTrue("today:SOMEWHERE_NEAR" in savedPicks().made)
            assertEquals(1, savedPicks().todayTries["SOMEWHERE_NEAR"], "a successful retry needs no extra try")
        }

    @Test
    fun theMissingNearKindReturnsToToday() =
        timedTest { timed, _ ->
            val facts = nearFacts(known = 1)
            source.factsValue = facts
            val day = LocalDate(2026, 12, 10)
            val leaders = mixLeaders(facts)
            val mixLeader = assertNotNull(leaderOfTheDay(leaders, day))
            val near = assertNotNull(nearFavourite(leaders, mixLeader, day))
            nearPage(near.id, listOf(ArtistItem("UCKnown1", "Known 1", null)))
            nearPage(mixLeader.id, listOf(ArtistItem("UCKnown1", "Known 1", null)))
            nearStranger("UCKnown1")

            timed.refresh()
            assertFalse(kindNames(timed).contains(PickKind.SOMEWHERE_NEAR))

            // The same stranger is no longer known, so the waiting retry can use them.
            source.factsValue = nearFacts()
            now += 31.minutes
            advanceTimeBy(31.minutes)
            runCurrent()

            assertTrue(kindNames(timed).contains(PickKind.SOMEWHERE_NEAR), "the missing card comes back")
            assertTrue("today:SOMEWHERE_NEAR" in savedPicks().made)
        }

    @Test
    fun anOfflineTodayRetryDoesNotCount() =
        timedTest { timed, _ ->
            val facts = nearFacts(known = 1)
            source.factsValue = facts
            val day = LocalDate(2026, 12, 10)
            val leaders = mixLeaders(facts)
            val mixLeader = assertNotNull(leaderOfTheDay(leaders, day))
            val near = assertNotNull(nearFavourite(leaders, mixLeader, day))
            nearPage(near.id, listOf(ArtistItem("UCKnown1", "Known 1", null)))
            nearPage(mixLeader.id)
            nearStranger("UCKnown1")

            timed.refresh()
            assertEquals(1, savedPicks().todayTries["SOMEWHERE_NEAR"])

            source.offline = true
            now += 31.minutes
            advanceTimeBy(31.minutes)
            runCurrent()
            assertEquals(1, savedPicks().todayTries["SOMEWHERE_NEAR"], "an offline retry spends no try")

            source.offline = false
            source.factsValue = nearFacts()
            now += 31.minutes
            advanceTimeBy(31.minutes)
            runCurrent()
            assertTrue(kindNames(timed).contains(PickKind.SOMEWHERE_NEAR), "the online retry fills the card")
            assertEquals(1, savedPicks().todayTries["SOMEWHERE_NEAR"], "the successful retry needs no extra try")
        }

    @Test
    fun aTodayKindThatAlwaysFailsStopsAfterThreeTries() =
        timedTest { timed, _ ->
            val facts = nearFacts()
            source.factsValue = facts
            val day = LocalDate(2026, 12, 10)
            val leaders = mixLeaders(facts)
            val mixLeader = assertNotNull(leaderOfTheDay(leaders, day))
            val near = assertNotNull(nearFavourite(leaders, mixLeader, day))
            nearPage(near.id, listOf(ArtistItem("UCStranger", "Stranger", null)))
            nearPage(mixLeader.id, listOf(ArtistItem("UCStranger", "Stranger", null)))
            nearStranger("UCStranger")
            source.fail = { it == "artist:UCStranger" }

            timed.refresh()
            repeat(2) {
                now += 31.minutes
                advanceTimeBy(31.minutes)
                runCurrent()
            }

            assertEquals(3, savedPicks().todayTries["SOMEWHERE_NEAR"])
            assertTrue("today:SOMEWHERE_NEAR" in savedPicks().made, "an always-failing kind is left out after three tries")
            assertEquals(3, source.calls.count { it == "artist:UCStranger" })

            now += 31.minutes
            advanceTimeBy(31.minutes)
            runCurrent()
            assertEquals(3, source.calls.count { it == "artist:UCStranger" }, "no fourth try")
        }

    @Test
    fun todayTriesAreSavedWithTheDay() =
        runTest {
            val facts = nearFacts(known = 1)
            source.factsValue = facts
            val day = LocalDate(2026, 12, 10)
            val leaders = mixLeaders(facts)
            val mixLeader = assertNotNull(leaderOfTheDay(leaders, day))
            val near = assertNotNull(nearFavourite(leaders, mixLeader, day))
            nearPage(near.id, listOf(ArtistItem("UCKnown1", "Known 1", null)))
            nearPage(mixLeader.id, listOf(ArtistItem("UCKnown1", "Known 1", null)))
            nearPage("UCKnown1")

            picks.refresh()

            assertEquals(1, savedPicks().todayTries["SOMEWHERE_NEAR"])
            newPicks().refresh()
            assertEquals(1, savedPicks().todayTries["SOMEWHERE_NEAR"], "the saved day keeps the try count")
        }

    @Test
    fun refreshesDuringThePageCoolOffSpendNoTry() =
        runTest {
            val facts = nearFacts()
            source.factsValue = facts
            val day = LocalDate(2026, 12, 10)
            val leaders = mixLeaders(facts)
            val mixLeader = assertNotNull(leaderOfTheDay(leaders, day))
            val near = assertNotNull(nearFavourite(leaders, mixLeader, day))
            nearPage(near.id, listOf(ArtistItem("UCStranger", "Stranger", null)))
            nearPage(mixLeader.id, listOf(ArtistItem("UCStranger", "Stranger", null)))
            nearStranger("UCStranger")
            source.fail = { it == "artist:UCStranger" }

            picks.refresh()
            assertEquals(1, savedPicks().todayTries["SOMEWHERE_NEAR"])
            assertFalse("today:SOMEWHERE_NEAR" in savedPicks().made)

            // Two refreshes while the failed page cools down: no request is made, so no try is spent.
            source.fail = { false }
            now += 5.minutes
            picks.refresh()
            now += 5.minutes
            picks.refresh()

            assertEquals(
                1,
                savedPicks().todayTries["SOMEWHERE_NEAR"],
                "a refresh with a cooling page spends no try",
            )
            assertEquals(1, source.calls.count { it == "artist:UCStranger" }, "the cooling page was not asked again")
            assertFalse("today:SOMEWHERE_NEAR" in savedPicks().made, "the card is still waiting, not settled empty")
        }

    @Test
    fun theSecondHopSkipsKnownArtists() =
        runTest {
            val facts = nearFacts(known = 2)
            source.factsValue = facts
            val day = LocalDate(2026, 12, 10)
            val leaders = mixLeaders(facts)
            val mixLeader = assertNotNull(leaderOfTheDay(leaders, day))
            val near = assertNotNull(nearFavourite(leaders, mixLeader, day))
            nearPage(near.id, listOf(ArtistItem("UCKnown1", "Known 1", null)))
            nearPage("UCKnown1", listOf(ArtistItem("UCKnown2", "Known 2", null), ArtistItem("UCSecondHop", "Second Hop", null)))
            nearPage("UCKnown2")
            nearPage(mixLeader.id)
            nearStranger("UCSecondHop")

            picks.refresh()

            assertTrue(kindNames().contains(PickKind.SOMEWHERE_NEAR))
            assertEquals(0, source.calls.count { it == "artist:UCKnown2" }, "a known second-hop artist is not fetched")
        }

    @Test
    fun aTodayRetryWaitsForARefresh() =
        timedTest { timed, _ ->
            val facts = nearFacts()
            source.factsValue = facts
            val day = LocalDate(2026, 12, 10)
            val leaders = mixLeaders(facts)
            val mixLeader = assertNotNull(leaderOfTheDay(leaders, day))
            val near = assertNotNull(nearFavourite(leaders, mixLeader, day))
            nearPage(near.id, listOf(ArtistItem("UCStranger", "Stranger", null)))
            nearPage(mixLeader.id, listOf(ArtistItem("UCStranger", "Stranger", null)))
            nearStranger("UCStranger")
            source.fail = { it == "artist:UCStranger" }

            timed.refresh()
            assertEquals(1, source.calls.count { it == "artist:UCStranger" })
            source.fail = { false }
            runCurrent()

            now += 10.minutes
            advanceTimeBy(10.minutes)
            runCurrent()
            val gate = gate("facts")
            val job = launch { timed.refresh() }
            runCurrent()
            assertEquals(1, source.calls.count { it == "artist:UCStranger" }, "the refresh itself asks nothing new")

            now += 21.minutes
            advanceTimeBy(21.minutes)
            runCurrent()
            assertEquals(
                1,
                source.calls.count { it == "artist:UCStranger" },
                "the retry waits while a refresh holds the lock",
            )

            gate.complete(Unit)
            job.join()
            runCurrent()
            assertEquals(2, source.calls.count { it == "artist:UCStranger" }, "the retry runs after the refresh")
        }

    @Test
    fun aStaleRetryDoesNotBlockTheNewDaysRetry() =
        timedTest { timed, _ ->
            val facts = nearFacts()
            source.factsValue = facts
            val day = LocalDate(2026, 12, 10)
            val leaders = mixLeaders(facts)
            val mixLeader = assertNotNull(leaderOfTheDay(leaders, day))
            val near = assertNotNull(nearFavourite(leaders, mixLeader, day))
            nearPage(near.id, listOf(ArtistItem("UCStranger", "Stranger", null)))
            nearPage(mixLeader.id, listOf(ArtistItem("UCStranger", "Stranger", null)))
            nearStranger("UCStranger")
            source.fail = { it == "artist:UCStranger" }

            timed.refresh()
            assertEquals(1, savedPicks().todayTries["SOMEWHERE_NEAR"])
            source.fail = { false }
            val pageGate = gate("artist:UCStranger")

            now += 31.minutes
            advanceTimeBy(31.minutes)
            runCurrent()
            assertEquals(
                2,
                source.calls.count { it == "artist:UCStranger" },
                "the retry is waiting on its page request",
            )

            source.accountId = "account-b"
            pageGate.complete(Unit)
            runCurrent()

            // Account B's refresh meets the stranger as known, so it settles empty and waits for its own retry.
            val base = nearFacts()
            source.factsValue =
                ListeningFacts(
                    base.songs,
                    base.artists + KnownArtist("UCStranger", "Stranger", null, 0, 0, 0),
                    base.coveredSince,
                )
            timed.refresh()
            assertEquals("account-b", savedPicks().account)
            assertEquals(1, savedPicks().todayTries["SOMEWHERE_NEAR"])

            // The stranger is unknown again, so account B's own retry can fill the card.
            source.factsValue = nearFacts()
            now += 31.minutes
            advanceTimeBy(31.minutes)
            runCurrent()

            assertTrue(
                kindNames(timed).contains(PickKind.SOMEWHERE_NEAR),
                "the stale retry did not block the new account's retry",
            )
        }

    @Test
    fun blockedAfterSavingIsGone() =
        runTest {
            configureRealistic()
            picks.refresh()
            val blocked =
                picks.state.value.leaders
                    .first()
                    .id
            settings.blockedArtistIds = blocked

            picks.refresh()

            assertTrue(
                picks.state.value.leaders
                    .none { it.id == blocked },
            )
            assertTrue(
                picks.state.value.mix
                    ?.songs
                    .orEmpty()
                    .none { song -> song.artists.any { it.id == blocked } },
            )
            assertTrue(
                picks.state.value.today.none { pick ->
                    val item = pick.item
                    (item is SongItem && item.artists.any { it.id == blocked }) ||
                        (item is AlbumItem && item.artists.any { it.id == blocked }) ||
                        namesArtist(pick.reason, blocked)
                },
            )
            assertTrue(
                picks.state.value.used
                    .none { song -> song.artists.any { it.id == blocked } },
            )
        }

    @Test
    fun anotherAccountStartsClean() =
        runTest {
            configureRealistic()
            picks.refresh()
            val oldLeader =
                picks.state.value.leaders
                    .first()
                    .id
            assertTrue(settings.metroloopHomePicksJson.contains(oldLeader))

            source.accountId = "account-b"
            source.factsValue = otherFacts()
            picks.refresh()

            assertEquals(
                listOf("UCother"),
                picks.state.value.leaders
                    .map { it.id },
            )
            assertFalse(settings.metroloopHomePicksJson.contains(oldLeader))
            assertTrue(settings.metroloopHomePicksJson.contains("UCother"))
        }

    @Test
    fun oneFailureLeavesTheRest() =
        runTest {
            configureRealistic()
            val dayLeader = leaderOfTheDay(mixLeaders(richFacts()), LocalDate(2026, 12, 10))
            assertNotNull(dayLeader)
            source.fail = { it == "radio:${dayLeader.id}" }
            picks.refresh()

            assertNotNull(picks.state.value.mix)
            assertTrue(
                picks.state.value.today
                    .isNotEmpty(),
            )
            assertTrue(
                picks.state.value.releases
                    .isNotEmpty(),
            )
            val firstRadioCalls = source.calls.count { it == "radio:${dayLeader.id}" }
            val homeCalls = source.calls.count { it == "home" }

            source.fail = { false }
            now = LocalDateTime(2026, 12, 10, 12, 0).toInstant(zone)
            picks.refresh()

            assertEquals(firstRadioCalls + 1, source.calls.count { it == "radio:${dayLeader.id}" })
            assertEquals(homeCalls, source.calls.count { it == "home" })
        }

    @Test
    fun artistPagesAreFetchedOnceADay() =
        runTest {
            configureRealistic()
            picks.refresh()
            picks.refresh()

            val pageCalls = source.calls.filter { it.startsWith("artist:") }
            assertTrue(pageCalls.size >= 5, "the day fetched artist pages")
            assertEquals(pageCalls.size, pageCalls.toSet().size, "every artist page was fetched once")
        }

    @Test
    fun noMoreThanThreeRequestsAtOnce() =
        runTest {
            configureRealistic()
            source.delayMs = 5
            picks.refresh()
            assertTrue(source.maxInFlight <= 3, "at most three requests at once, saw ${source.maxInFlight}")
            assertTrue(source.maxInFlight >= 2, "the parts do run beside each other")
        }

    @Test
    fun nothingIsFetchedWithMetrolistsStyle() =
        runTest {
            configureRealistic()
            settings.metroLoopHomeStyle = HomeStyle.METROLIST
            picks.refresh()

            assertTrue(source.calls.isEmpty())
            assertEquals("", settings.metroloopHomePicksJson)
            assertEquals("", settings.metroloopHomeReleasesJson)
        }

    @Test
    fun offlineShowsDownloadsOnly() =
        runTest {
            configureRealistic()
            picks.refresh()
            assertTrue(
                picks.state.value.today
                    .any { it.item is AlbumItem },
                "today kinds=" +
                    picks.state.value.today
                        .map { it.kind.name + ":" + it.item.id },
            )
            assertNotNull(picks.state.value.web)

            source.offline = true
            picks.refresh()

            assertNull(picks.state.value.web)
            assertTrue(
                picks.state.value.releases
                    .isEmpty(),
            )
            assertTrue(
                picks.state.value.mix
                    ?.songs
                    .orEmpty()
                    .isNotEmpty(),
            )
            assertTrue(
                picks.state.value.mix
                    ?.songs
                    .orEmpty()
                    .all { it.downloadedAt != null },
            )
            assertTrue(
                picks.state.value.today
                    .isNotEmpty(),
                "offline today=" +
                    picks.state.value.today
                        .map { it.kind.name + ":" + it.item.id } +
                    " saved=" + settings.metroloopHomePicksJson.take(1500),
            )
            assertTrue(
                picks.state.value.today.all { pick ->
                    val item = pick.item
                    when (item) {
                        is SongItem -> item.downloadedAt != null
                        is AlbumItem -> item.isDownloaded
                        else -> false
                    }
                },
            )
        }

    private fun network(online: Boolean) {
        source.offline = !online
        source.connection.value = online
    }

    private fun factsCalls(): Int = source.calls.count { it == "facts" }

    private fun shownKinds(from: HomePicks): Set<PickKind> =
        from.state.value.today
            .map { it.kind }
            .toSet()

    @Test
    fun anOfflineRefreshDropsTheAlbumPickAndTheNextOnlineRefreshBringsItBack() =
        runTest {
            // T78: the "one panel and a hole" state. Offline keeps only downloaded picks, so an album pick leaves the page
            // while the saved day still holds it; the page shows it again only once a refresh runs online.
            configureRealistic()
            picks.refresh()
            val full = shownKinds(picks)
            val albumKinds =
                picks.state.value.today
                    .filter { it.item is AlbumItem }
                    .map { it.kind }
                    .toSet()
            assertTrue(albumKinds.isNotEmpty(), "the day has an album pick")

            source.offline = true
            picks.refresh()
            val offline = picks.state.value.today
            assertTrue(offline.none { it.item is AlbumItem }, "an album pick is not a download, so offline hides it")
            assertTrue(offline.all { (it.item as? SongItem)?.downloadedAt != null }, "only downloaded songs stay")
            assertTrue(albumKinds.none { it in offline.map { pick -> pick.kind } })
            assertTrue(offline.size < full.size)

            source.offline = false
            picks.refresh()
            assertEquals(full, shownKinds(picks))
        }

    @Test
    fun theConnectionComingBackRefreshesAnOfflineViewOnceItHeld() =
        timedTest { timed, _ ->
            configureRealistic()
            timed.refresh()
            val full = shownKinds(timed)
            assertTrue(full.size > 1)
            advanceTimeBy(60_000) // the first refresh is long enough ago

            network(online = false)
            timed.refresh()
            assertTrue(shownKinds(timed).size < full.size, "offline shows only downloads")
            val before = factsCalls()

            network(online = true)
            advanceTimeBy(2_900)
            runCurrent()
            assertEquals(before, factsCalls(), "not before the connection has held for 3 s")
            assertTrue(shownKinds(timed).size < full.size)

            advanceTimeBy(200)
            runCurrent()
            assertEquals(before + 1, factsCalls(), "one refresh once it held")
            assertEquals(full, shownKinds(timed))

            // Nothing is asked again when the connection later flaps while the page is whole.
            network(online = false)
            runCurrent()
            network(online = true)
            advanceTimeBy(60_000)
            runCurrent()
            assertEquals(before + 1, factsCalls())
        }

    @Test
    fun aBurstOfFlapsMakesOneRefresh() =
        timedTest { timed, _ ->
            configureRealistic()
            timed.refresh()
            advanceTimeBy(60_000)
            network(online = false)
            timed.refresh()
            val before = factsCalls()

            repeat(4) {
                network(online = true)
                advanceTimeBy(1_000)
                runCurrent()
                network(online = false)
                advanceTimeBy(1_000)
                runCurrent()
            }
            assertEquals(before, factsCalls(), "no refresh while it keeps dropping")

            network(online = true)
            advanceTimeBy(3_100)
            runCurrent()
            assertEquals(before + 1, factsCalls(), "one refresh after it finally held")
            advanceTimeBy(120_000)
            runCurrent()
            assertEquals(before + 1, factsCalls(), "and never a second one")
        }

    @Test
    fun aRefreshThatEndedOfflineWhileTheConnectionCameBackIsNotLost() =
        timedTest { timed, _ ->
            configureRealistic()
            timed.refresh()
            val full = shownKinds(timed)
            advanceTimeBy(60_000)
            // The refresh sees "offline" at its check; the connection is back right after it published the offline view.
            source.onlineAnswers.addAll(listOf(false, true))
            source.offline = false
            val before = factsCalls()
            timed.refresh()
            assertTrue(shownKinds(timed).size < full.size, "this refresh ended on the offline view")
            assertEquals(before + 1, factsCalls())

            advanceTimeBy(3_100)
            runCurrent()
            assertEquals(before + 2, factsCalls(), "the refresh that ended offline is repeated once")
            assertEquals(full, shownKinds(timed))
        }

    @Test
    fun aReconnectRefreshThatThrowsDoesNotBlockTheNextOne() =
        timedTest { timed, _ ->
            configureRealistic()
            timed.refresh()
            val full = shownKinds(timed)
            advanceTimeBy(60_000)
            network(online = false)
            timed.refresh()
            val before = factsCalls()

            // The reconnect refresh fails with an exception (here: the account cannot be read).
            source.accountThrows = true
            network(online = true)
            advanceTimeBy(3_100)
            runCurrent()
            assertEquals(1, timed.reconnectFailures)
            assertEquals(before, factsCalls())
            assertTrue(shownKinds(timed).size < full.size, "the offline view stays marked")

            // A later reconnect still refreshes.
            source.accountThrows = false
            network(online = false)
            runCurrent()
            network(online = true)
            advanceTimeBy(3_100)
            runCurrent()
            assertEquals(before + 1, factsCalls())
            assertEquals(full, shownKinds(timed))
        }

    @Test
    fun aClosedServiceStopsWatchingTheConnection() =
        timedTest { timed, _ ->
            configureRealistic()
            timed.refresh()
            advanceTimeBy(60_000)
            network(online = false)
            timed.refresh()
            val before = factsCalls()

            timed.close()
            network(online = true)
            advanceTimeBy(120_000)
            runCurrent()
            assertEquals(before, factsCalls())
        }

    @Test
    fun aRefreshThatFinishedOnlineJustBeforeMakesTheReconnectWait() =
        timedTest { timed, _ ->
            configureRealistic()
            timed.refresh()
            val full = shownKinds(timed)
            network(online = false)
            timed.refresh()
            val before = factsCalls()
            advanceTimeBy(10_000) // the online refresh finished 10 s ago, on the test's own time

            network(online = true)
            advanceTimeBy(19_900)
            runCurrent()
            assertEquals(before, factsCalls(), "not within 30 s of the last online refresh")
            advanceTimeBy(300)
            runCurrent()
            assertEquals(before + 1, factsCalls())
            assertEquals(full, shownKinds(timed))
        }

    @Test
    fun emptyHistoryUsesYouTubesPicks() =
        runTest {
            source.factsValue = ListeningFacts(emptyList(), emptyList(), null)
            val quick = (1..40).map { song("quick-$it", "Quick $it", "UCquick", "Quick Artist") }
            source.home =
                listOf(
                    HomeSection("Quick picks", quick, browseId = "FEmusic_quickpicks"),
                    HomeSection("Forgotten", quick.take(5), browseId = "FEmusic_forgotten_favorites"),
                )
            picks.refresh()

            assertTrue(
                picks.state.value.leaders
                    .isEmpty(),
            )
            val mix = assertNotNull(picks.state.value.mix)
            assertEquals("UCquick", mix.leaderId)
            assertEquals(quick.map { it.id }, mix.songs.map { it.id })
            assertEquals(quick.size, mix.newToYou)
            assertTrue(source.calls.none { it.startsWith("radio:") })
        }

    @Test
    fun aSignedOutPageWithoutQuickPicksUsesItsFirstLongSongList() =
        runTest {
            val popular = (1..20).map { song("pop-$it", "Popular $it", "UCpop$it", "Popular Artist $it") }
            source.home =
                listOf(
                    HomeSection("Too short", (1..3).map { song("few-$it") }),
                    HomeSection("Song mixes", popular),
                )
            picks.refresh()
            val mix = assertNotNull(picks.state.value.mix)
            assertEquals(popular.map { it.id }, mix.songs.map { it.id })
        }

    /** A record from an older build may say "settled" for a mix that never had songs, under no artist at all. */
    @Test
    fun aListWhoseFirstSongHasNoArtistPageStillFillsAMixSettledEmpty() =
        runTest {
            picks.refresh()
            settings.metroloopHomePicksJson =
                homePicksJson.encodeToString(savedPicks().copy(leaderId = "", mixSettled = setOf("")))
            val popular = (1..20).map { song("pop-$it", "Popular $it", "", "Popular Artist $it") }
            source.home = listOf(HomeSection("Song mixes", popular))
            newPicks().also { it.refresh() }.let { fresh ->
                assertEquals(
                    popular.map { it.id },
                    fresh.state.value.mix
                        ?.songs
                        ?.map { it.id },
                )
            }
        }

    @Test
    fun aFirstPageWithoutASongListIsAskedAgainAtTheNextVisit() =
        runTest {
            source.home = listOf(HomeSection("Too short", (1..3).map { song("few-$it") }))
            picks.refresh()
            assertNull(picks.state.value.mix)
            assertTrue(savedPicks().mixSettled.isEmpty(), "a page without a list settles nothing")

            val popular = (1..20).map { song("pop-$it", "Popular $it", "UCpop$it", "Popular Artist $it") }
            source.home = listOf(HomeSection("Song mixes", popular))
            picks.refresh()
            assertEquals(
                popular.map { it.id },
                picks.state.value.mix
                    ?.songs
                    ?.map { it.id },
            )

            // Once there is a list it stays for the day, whatever the page shows next.
            source.home = listOf(HomeSection("Song mixes", popular.reversed()))
            picks.refresh()
            assertEquals(
                popular.map { it.id },
                picks.state.value.mix
                    ?.songs
                    ?.map { it.id },
            )
        }

    @Test
    fun theFirstPlaysOfSomeoneNewFillHomeTheSameDay() =
        runTest {
            val popular = (1..20).map { song("pop-$it", "Popular $it", "UCpop$it", "Popular Artist $it") }
            source.home = listOf(HomeSection("Song mixes", popular))
            picks.refresh()
            assertTrue(
                picks.state.value.leaders
                    .isEmpty(),
            )
            assertNull(picks.state.value.web)

            // The same day, after playing: the mix, the web and the empty cards are asked for again.
            configureRealistic()
            picks.refresh()
            val state = picks.state.value
            assertTrue(state.leaders.isNotEmpty())
            assertNotNull(state.web)
            assertTrue(state.today.isNotEmpty())
            val mix = assertNotNull(state.mix)
            assertTrue(mix.songs.none { it.id.startsWith("pop-") }, "YouTube's own list is gone")
            assertTrue(mix.leaderId in state.leaders.map { it.id })
        }

    @Test
    fun aFewLeadersGrowWithoutChangingTheOnesAlreadyShown() =
        runTest {
            val facts = richFacts()
            configureRealistic()
            source.factsValue = ListeningFacts(facts.songs, facts.artists.take(1), facts.coveredSince)
            picks.refresh()
            val before = picks.state.value
            assertEquals(1, before.leaders.size)

            source.factsValue = facts
            picks.refresh()
            val after = picks.state.value
            assertTrue(after.leaders.size > 1)
            assertEquals(before.leaders.first().id, after.leaders.first().id)
            assertEquals(before.mix, after.mix)
        }

    @Test
    fun savedPicksSurviveSavingAndLoading() {
        val leader = KnownArtist("UCleader1", "Leader One", null, 9, 10, 3)
        val mix = YourMix("UCleader1", listOf(song("m1"), song("m2")), setOf("m2"))
        val picks =
            listOf(
                TodayPick(PickKind.GO_DEEPER, album("a1", "Album One"), PickReason.FewSongs("Leader One", 2)),
                TodayPick(
                    PickKind.SOMEWHERE_NEAR,
                    song("n1"),
                    PickReason.FansAlsoLike("UCleader1", "Leader One", "Near Artist"),
                ),
                TodayPick(PickKind.COME_BACK, song("b1"), PickReason.PlayedALot(9)),
                TodayPick(PickKind.COME_BACK, song("b2"), PickReason.FromRecap(2023)),
                TodayPick(PickKind.COME_BACK, song("b3"), PickReason.YouTubeForgotten),
                TodayPick(PickKind.COME_BACK, song("b4"), PickReason.LikedNotRecent),
            )
        val releases =
            ReleaseReason.entries.mapIndexed { index, reason ->
                NewRelease(
                    album("r$index", "Release $index"),
                    reason,
                    "UCleader1",
                    "Leader One",
                    if (reason == ReleaseReason.LIKE_AN_ARTIST_YOU_PLAY) "UCfavourite" else null,
                )
            }
        val saved =
            SavedPicks(
                day = LocalDate(2026, 12, 10),
                account = "account-a",
                language = "de-DE",
                leaders = listOf(leader),
                leaderId = "UCleader1",
                mixes = mapOf("UCleader1" to mix),
                mixSettled = setOf("UCleader1"),
                today = picks,
                used = listOf(song("u1"), song("u2")),
                releases = releases,
                web = WebStop(ArtistItem("UCleader1", "Leader One", null), listOf(ArtistItem("UCnear1", "Near", null))),
                sample = Sample(song("m1"), 60_000, 15_000),
                visited = listOf("UCleader1"),
                hidden = listOf(NotToday("h1", LocalDate(2026, 12, 9))),
                made = setOf("leaders", "mix", "today:GO_DEEPER", "today:SOMEWHERE_NEAR", "today:COME_BACK", "used", "web", "releases"),
                recaps = mapOf(2023 to listOf(song("c1"))),
                recapsOn = LocalDate(2026, 12, 9),
            )

        val text = homePicksJson.encodeToString(saved)
        val withUnknown = text.dropLast(1) + ",\"aKeyFromTheFuture\":42}"
        assertEquals(saved, homePicksJson.decodeFromString<SavedPicks>(withUnknown))

        val store =
            ReleaseStore(
                startedOn = LocalDate(2026, 12, 10),
                seen =
                    listOf(
                        SeenRelease(album("a1", "Album One"), LocalDate(2026, 12, 10), "UCleader1", false),
                        SeenRelease(album("a2", "Album Two"), LocalDate(2026, 11, 1), null, true),
                    ),
                checked = mapOf("UCleader1" to LocalDate(2026, 12, 10)),
            )
        val storeText = releaseStoreJson.encodeToString(store).dropLast(1) + ",\"aKeyFromTheFuture\":42}"
        assertEquals(store, releaseStoreJson.decodeFromString<ReleaseStore>(storeText))
    }

    private fun namesArtist(
        reason: PickReason,
        artistId: String,
    ): Boolean =
        when (reason) {
            is PickReason.FansAlsoLike -> reason.favouriteId == artistId
            else -> false
        }

    private fun savedPicks(): SavedPicks = homePicksJson.decodeFromString(settings.metroloopHomePicksJson)

    private fun savedStore(): ReleaseStore = releaseStoreJson.decodeFromString(settings.metroloopHomeReleasesJson)

    private fun gate(name: String): CompletableDeferred<Unit> = CompletableDeferred<Unit>().also { source.gates[name] = it }

    @Test
    fun aFailedRecapFetchIsNotSavedForAWeek() =
        runTest {
            configureRealistic(includeOldPlay = false)
            source.home = source.home.filterNot { it.browseId == "FEmusic_forgotten_favorites" }
            source.fail = { it == "recaps" }
            picks.refresh()

            val first = savedPicks()
            assertNull(first.recapsOn)
            assertFalse("today:COME_BACK" in first.made)
            assertFalse("used" in first.made)
            assertTrue(
                picks.state.value.today
                    .none { it.kind == PickKind.COME_BACK },
            )
            assertTrue(
                picks.state.value.used
                    .isEmpty(),
            )
            assertEquals(1, source.calls.count { it == "recaps" })

            picks.refresh()
            assertEquals(1, source.calls.count { it == "recaps" }, "a failed recap fetch is not asked again at once")

            now += 31.minutes
            picks.refresh()
            assertEquals(2, source.calls.count { it == "recaps" }, "the retry happens after half an hour")
        }

    @Test
    fun anEmptyRecapAnswerIsAskedAgainTheNextDay() =
        runTest {
            configureRealistic(includeOldPlay = false)
            val recaps = source.recapMap
            source.recapMap = emptyMap()
            picks.refresh()
            assertEquals(1, source.calls.count { it == "recaps" })

            source.recapMap = recaps
            now += 1.days
            picks.refresh()
            assertEquals(2, source.calls.count { it == "recaps" }, "an empty week of recaps is not kept")
            assertTrue(savedPicks().recaps.isNotEmpty())

            now += 1.days
            picks.refresh()
            assertEquals(2, source.calls.count { it == "recaps" }, "recaps that came back are kept for the week")
        }

    @Test
    fun aBlockedArtistLeavesThePageAtOnceDuringARefresh() =
        runTest {
            configureRealistic()
            val releaseGate = gate("releases")
            val job = launch { picks.refresh() }
            runCurrent()
            assertTrue(
                picks.state.value.leaders
                    .any { it.id == "UCleader1" },
            )

            BlockedContent.blockArtist("UCleader1", "Leader One")

            assertEquals(
                null,
                picks.state.value.leaders
                    .firstOrNull { it.id == "UCleader1" },
            )
            assertTrue(
                picks.state.value.mix
                    ?.songs
                    .orEmpty()
                    .none { song -> song.artists.any { it.id == "UCleader1" } },
            )

            releaseGate.complete(Unit)
            job.join()

            assertEquals(
                null,
                picks.state.value.leaders
                    .firstOrNull { it.id == "UCleader1" },
            )
            assertTrue(savedPicks().leaders.none { it.id == "UCleader1" })
        }

    @Test
    fun leadWorksDuringARefresh() =
        runTest {
            configureRealistic()
            val dayLeader = assertNotNull(leaderOfTheDay(mixLeaders(richFacts()), LocalDate(2026, 12, 10)))
            val radioGate = gate("radio:${dayLeader.id}")
            val job = launch { picks.refresh() }
            runCurrent()
            val target = savedPicks().leaders.first { it.id != dayLeader.id }.id

            picks.lead(target)
            radioGate.complete(Unit)
            job.join()

            assertEquals(
                target,
                picks.state.value.mix
                    ?.leaderId,
                "the late day-leader mix does not overwrite the tap",
            )
        }

    @Test
    fun goToWorksDuringARefresh() =
        runTest {
            configureRealistic()
            val pageGate = gate("artist:UCleader1")
            val job = launch { picks.refresh() }
            runCurrent()

            picks.goTo(ArtistItem("UCdeep1", "Deep 1", null))
            assertEquals(
                "UCdeep1",
                picks.state.value.web
                    ?.centre
                    ?.id,
            )

            pageGate.complete(Unit)
            job.join()
            assertEquals(
                "UCdeep1",
                picks.state.value.web
                    ?.centre
                    ?.id,
                "the late web answer does not overwrite the tap",
            )
        }

    @Test
    fun notTodayWorksDuringARefresh() =
        runTest {
            configureRealistic()
            val releaseGate = gate("releases")
            val job = launch { picks.refresh() }
            runCurrent()
            val old =
                picks.state.value.today
                    .firstOrNull { it.kind == PickKind.GO_DEEPER }
            assertNotNull(old)

            picks.notToday(PickKind.GO_DEEPER)

            assertTrue(savedPicks().hidden.any { it.itemId == old.item.id })
            assertTrue(
                picks.state.value.today
                    .none { it.kind == PickKind.GO_DEEPER && it.item.id == old.item.id },
            )
            releaseGate.complete(Unit)
            job.join()
        }

    @Test
    fun aCancelledRefreshKeepsItsFinishedParts() =
        runTest {
            configureRealistic()
            val releaseGate = gate("releases")
            val job = launch { picks.refresh() }
            runCurrent()

            job.cancelAndJoin()

            val saved = savedPicks()
            assertTrue(saved.mixSettled.isNotEmpty())
            assertTrue(saved.today.isNotEmpty())
            assertTrue(saved.used.isNotEmpty())
            assertTrue(
                picks.state.value.today
                    .isNotEmpty(),
            )
            releaseGate.complete(Unit)
        }

    @Test
    fun anAccountSwitchDuringARefreshWritesNothingForTheOldAccount() =
        runTest {
            configureRealistic()
            val releaseGate = gate("releases")
            val job = launch { picks.refresh() }
            runCurrent()

            source.accountId = "account-b"
            releaseGate.complete(Unit)
            job.join()

            if (settings.metroloopHomePicksJson.isNotBlank()) {
                assertEquals("account-a", savedPicks().account, "nothing is written for account b from account a's refresh")
            }
            if (settings.metroloopHomeReleasesJson.isNotBlank()) {
                assertEquals("account-a", savedStore().account)
            }

            source.factsValue = otherFacts()
            picks.refresh()
            assertEquals("account-b", savedPicks().account)
            assertFalse(settings.metroloopHomePicksJson.contains("UCleader1"))
            assertEquals("account-b", savedStore().account)
        }

    @Test
    fun aLanguageChangeStartsCleanAndRefetchesPages() =
        runTest {
            configureRealistic()
            picks.refresh()
            val pageCalls = source.calls.count { it == "artist:UCleader1" }

            settings.lastResolvedContentLanguage = "fr-FR"
            picks.refresh()

            assertEquals("fr-FR", savedPicks().language)
            assertTrue(source.calls.count { it == "artist:UCleader1" } > pageCalls, "the page cache belongs to the language")
        }

    @Test
    fun aSecondArtistSharingTheFirstArtistsSongGetsADifferentSample() =
        runTest {
            configureRealistic()
            startAtTheTopArtist()
            val near = (1..3).map { ArtistItem("UCnear$it", "Near $it", null) }
            val shared = song("shared-hit", "Shared Hit", "UCleader1", "Leader One", duration = 200)
            val leaderOwn = song("leader1-own", "Leader Own", "UCleader1", "Leader One", duration = 200)
            source.pages["UCleader1"] =
                page(
                    ArtistItem("UCleader1", "Leader One", null),
                    popular = listOf(shared, leaderOwn),
                    similar = near,
                )
            picks.refresh()
            assertEquals(
                "shared-hit",
                picks.state.value.sample
                    ?.song
                    ?.id,
            )

            val nearOwn = song("share1-own", "Share Own", "UCshare1", "Share 1", duration = 200)
            source.pages["UCshare1"] =
                page(
                    ArtistItem("UCshare1", "Share 1", null),
                    popular = listOf(shared, nearOwn),
                    similar = listOf(ArtistItem("UCshareNext", "Share Next", null)),
                )
            assertEquals(WebMoveResult.MOVED, picks.goTo(ArtistItem("UCshare1", "Share 1", null)))
            assertEquals(
                "UCshare1",
                picks.state.value.web
                    ?.centre
                    ?.id,
            )
            assertEquals(
                "share1-own",
                picks.state.value.sample
                    ?.song
                    ?.id,
                "the shared song is not sampled for the second artist",
            )
        }

    @Test
    fun aLateMoveAnswerAfterANewerMoveIsDropped() =
        runTest {
            configureRealistic()
            val similar = listOf(ArtistItem("UCafter", "After", null))
            source.pages["UCmove1"] =
                page(
                    ArtistItem("UCmove1", "Move One", null),
                    popular = listOf(song("m1-pop", "Move One Song", "UCmove1", "Move One", duration = 200)),
                    similar = similar,
                )
            source.pages["UCmove2"] =
                page(
                    ArtistItem("UCmove2", "Move Two", null),
                    popular = listOf(song("m2-pop", "Move Two Song", "UCmove2", "Move Two", duration = 200)),
                    similar = similar,
                )
            picks.refresh()
            val gate = gate("artist:UCmove1")
            var first: WebMoveResult? = null
            val job = launch { first = picks.goTo(ArtistItem("UCmove1", "Move One", null)) }
            runCurrent()
            assertEquals(WebMoveResult.MOVED, picks.goTo(ArtistItem("UCmove2", "Move Two", null)))
            assertEquals(
                "UCmove2",
                picks.state.value.web
                    ?.centre
                    ?.id,
            )
            gate.complete(Unit)
            runCurrent()
            job.join()
            assertEquals(
                "UCmove2",
                picks.state.value.web
                    ?.centre
                    ?.id,
                "the newer artist stays in the middle",
            )
            assertEquals(
                "m2-pop",
                picks.state.value.sample
                    ?.song
                    ?.id,
                "the late answer for the older artist is dropped",
            )
        }

    @Test
    fun aMoveAfterMidnightWorksOnTheShownPicksAndComingBackMakesTheNewDay() =
        runTest {
            configureRealistic()
            now = LocalDateTime(2026, 12, 10, 23, 50).toInstant(zone)
            picks.refresh()

            now = LocalDateTime(2026, 12, 11, 0, 14).toInstant(zone)
            assertEquals(WebMoveResult.MOVED, picks.goTo(ArtistItem("UCdeep1", "Deep 1", null)))
            assertEquals(
                "UCdeep1",
                picks.state.value.web
                    ?.centre
                    ?.id,
            )
            val shown =
                picks.state.value.mix
                    ?.leaderId
            val other =
                picks.state.value.leaders
                    .first { it.id != shown }
            picks.lead(other.id)
            assertEquals(
                other.id,
                picks.state.value.mix
                    ?.leaderId,
            )

            picks.refreshIfNewDay()
            assertEquals(LocalDate(2026, 12, 11), picks.state.value.day)
        }

    @Test
    fun aFallbackToTheTopArtistIsNotCalledMostPlayed() =
        runTest {
            configureRealistic()
            val facts = richFacts()
            val top = mixLeaders(facts).first()
            val before = webStartCandidates(facts, LocalDate(2026, 12, 10)).takeWhile { it.id != top.id }
            assertTrue(before.isNotEmpty(), "this day starts at another artist, with the top one as a stand-in")
            before.forEach { source.pages[it.id] = page(ArtistItem(it.id, it.name, null), similar = emptyList()) }

            picks.refresh()

            val web = assertNotNull(picks.state.value.web)
            assertEquals(top.id, web.centre.id)
            assertFalse(web.mostPlayed)
        }

    @Test
    fun aLeaderTapFromYesterdayDoesNotWriteOntoTodaysRecord() =
        runTest {
            configureRealistic()
            now = LocalDateTime(2026, 12, 10, 23, 50).toInstant(zone)
            picks.refresh()
            val yesterday = savedPicks()
            val shown =
                picks.state.value.mix
                    ?.leaderId
            val other = yesterday.mixSettled.first { it != yesterday.leaderId && it != shown }

            now = LocalDateTime(2026, 12, 11, 0, 14).toInstant(zone)
            val today = yesterday.copy(day = LocalDate(2026, 12, 11))
            // Another refresh saves today's record after the tap has read yesterday's.
            onNow = {
                onNow = {}
                settings.metroloopHomePicksJson = homePicksJson.encodeToString(today)
            }
            picks.lead(other)

            assertEquals(today.leaderId, savedPicks().leaderId)
        }

    @Test
    fun aLeaderTapAfterMidnightOnAnUnfinishedMixMakesTheNewDay() =
        runTest {
            configureRealistic()
            val facts = richFacts()
            val leaders = mixLeaders(facts)
            val dayLeader = assertNotNull(leaderOfTheDay(leaders, LocalDate(2026, 12, 10)))
            val target = leaders.first { it.id != dayLeader.id }
            source.radios[target.id] = emptyList()
            now = LocalDateTime(2026, 12, 10, 23, 50).toInstant(zone)
            picks.refresh()
            assertFalse(target.id in savedPicks().mixSettled)

            now = LocalDateTime(2026, 12, 11, 0, 14).toInstant(zone)
            picks.lead(target.id)

            assertEquals(LocalDate(2026, 12, 11), picks.state.value.day)
        }

    @Test
    fun aFailedFactsOnANewDayKeepsYesterdaysPicks() =
        runTest {
            configureRealistic()
            picks.refresh()
            val day = picks.state.value.day
            val mix = picks.state.value.mix

            now = LocalDateTime(2026, 12, 11, 10, 0).toInstant(zone)
            source.fail = { it == "facts" }
            picks.refresh()

            assertEquals(day, picks.state.value.day)
            assertEquals(mix, picks.state.value.mix)
            assertTrue(
                picks.state.value.today
                    .isNotEmpty(),
            )
        }

    @Test
    fun theCarShowsYesterdayUntilTheNewDayIsAnswered() =
        runTest {
            configureRealistic()
            picks.refresh()
            val mix = assertNotNull(picks.state.value.mix)
            val today = picks.state.value.today
            assertTrue(today.isNotEmpty())
            assertEquals(CarPicks(mix.songs, today), picks.carPicks())

            // The app starts on a new day and has asked nothing yet; then every request fails.
            now = LocalDateTime(2026, 12, 11, 7, 0).toInstant(zone)
            picks = newPicks()
            assertEquals(CarPicks(mix.songs, today), picks.carPicks())
            source.fail = { it != "facts" }
            picks.refresh()
            assertEquals(LocalDate(2026, 12, 11), savedPicks().day)
            assertTrue(!picks.state.value.mixSettled, "the phone's Home is still waiting")
            assertEquals(mix.songs, picks.carPicks().mix)
            assertEquals(today.map { it.kind }, picks.carPicks().today.map { it.kind })
            assertEquals(picks.carPicks(), newPicks().carPicks(), "also after a restart")

            // Once the day is answered, the car shows what the phone shows.
            source.fail = { false }
            picks.tryAgain()
            assertTrue(picks.state.value.mixSettled)
            val newSongs = assertNotNull(picks.state.value.mix).songs
            assertEquals(newSongs, picks.carPicks().mix)
            assertEquals(picks.state.value.today, picks.carPicks().today)
            assertTrue(mix.songs != newSongs)
        }

    @Test
    fun aPickPutAwayDoesNotComeBackInTheCar() {
        fun pick(
            kind: PickKind,
            id: String,
        ) = TodayPick(kind, song(id), PickReason.LikedNotRecent)
        val yesterday = listOf(pick(PickKind.GO_DEEPER, "a"), pick(PickKind.SOMEWHERE_NEAR, "b"), pick(PickKind.COME_BACK, "c"))
        val day = LocalDate(2026, 12, 11)
        val saved = SavedPicks(day = day, account = "account-a", language = "de-DE", previousToday = yesterday)

        assertEquals(yesterday, saved.carToday())
        assertEquals(listOf("b", "c"), saved.copy(hidden = listOf(NotToday("a", day))).carToday().map { it.item.id })
        // Answered with nothing today: the phone shows no such pick, so neither does the car.
        assertEquals(listOf("a", "c"), saved.copy(made = setOf(madeKey(PickKind.SOMEWHERE_NEAR))).carToday().map { it.item.id })
        // Today's own pick wins, and yesterday's copy of it under another kind goes.
        val own = listOf(pick(PickKind.COME_BACK, "a"))
        assertEquals(listOf("b", "a"), saved.copy(today = own).carToday().map { it.item.id })
    }

    @Test
    fun offlineTheCarShowsOnlyWhatThePhoneShows() =
        runTest {
            configureRealistic(downloads = false)
            picks.refresh()
            assertTrue(picks.carPicks().mix.isNotEmpty())
            assertTrue(picks.carPicks().today.isNotEmpty())

            source.offline = true
            picks.refresh()

            val phone = picks.state.value
            assertTrue(phone.offline)
            assertTrue(
                phone.mix
                    ?.songs
                    .orEmpty()
                    .isEmpty(),
                "nothing in this library is downloaded",
            )
            assertEquals(CarPicks(emptyList(), phone.today), picks.carPicks())
        }

    @Test
    fun notTodayOnANewDayDoesNotBringYesterdaysPickBack() =
        runTest {
            configureRealistic()
            picks.refresh()
            val yesterday =
                picks
                    .carPicks()
                    .today
                    .first { it.kind == PickKind.GO_DEEPER }

            now = LocalDateTime(2026, 12, 11, 7, 0).toInstant(zone)
            picks.refresh()
            val own =
                picks
                    .carPicks()
                    .today
                    .first { it.kind == PickKind.GO_DEEPER }
            assertTrue(own.item.id != yesterday.item.id)

            // The next one cannot be fetched, so the place stays empty, on the phone and in the car.
            source.fail = { true }
            picks.notToday(PickKind.GO_DEEPER)

            assertTrue(PickKind.GO_DEEPER !in kindNames())
            assertEquals(kindNames(), picks.carPicks().today.map { it.kind })
            assertEquals(kindNames(), newPicks().carPicks().today.map { it.kind }, "also after a restart")
        }

    @Test
    fun putAwayOfflineTheCarStillFollowsThePhone() =
        runTest {
            configureRealistic()
            picks.refresh()
            now = LocalDateTime(2026, 12, 11, 7, 0).toInstant(zone)
            source.fail = { it.startsWith("radio:") }
            picks.refresh()

            fun phone(): CarPicks {
                val shown = picks.state.value
                return CarPicks(mix = shown.mix?.songs ?: emptyList(), today = shown.today)
            }
            assertTrue(phone().mix != picks.carPicks().mix, "yesterday's mix stands in while online")

            source.offline = true
            picks.refresh()
            assertEquals(phone(), picks.carPicks())
            picks.notToday(PickKind.GO_DEEPER)

            assertEquals(phone(), picks.carPicks())
        }

    @Test
    fun theCarHearsOfItsOwnChangesOnly() =
        runTest {
            configureRealistic()
            picks.refresh()
            val heard = mutableListOf<CarPicks>()
            val states = mutableListOf<HomePicksState>()
            val listening =
                listOf(
                    launch(Dispatchers.Unconfined) { picks.carUpdates.collect { heard += it } },
                    launch(Dispatchers.Unconfined) { picks.state.collect { states += it } },
                )
            assertEquals(listOf(picks.carPicks()), heard)

            picks.refresh()

            assertTrue(states.size > 1, "Home itself changed")
            assertEquals(1, heard.size)

            source.offline = true
            picks.refresh()

            assertEquals(picks.carPicks(), heard.last())
            assertTrue(heard.size > 1)
            listening.forEach { it.cancel() }
        }

    @Test
    fun theCarHasNoPicksWithMetrolistsHome() =
        runTest {
            configureRealistic()
            picks.refresh()
            settings.metroLoopHomeStyle = HomeStyle.METROLIST
            assertEquals(CarPicks(), picks.carPicks())
        }

    @Test
    fun aFailedSongDetailsLeavesTheWebUnsettled() =
        runTest {
            configureRealistic()
            startAtTheTopArtist()
            source.fail = { it.startsWith("details:") }
            picks.refresh()

            assertEquals(
                30_000L,
                picks.state.value.sample
                    ?.startMs,
            )
            assertFalse("web" in savedPicks().made)

            now += 31.minutes
            source.fail = { false }
            picks.refresh()

            assertEquals(
                80_000L,
                picks.state.value.sample
                    ?.startMs,
            )
            assertTrue("web" in savedPicks().made)
        }

    @Test
    fun aBlockedFavouriteDisappearsFromAReleaseReason() =
        runTest {
            configureRealistic()
            picks.refresh()
            val liked =
                savedPicks().releases.firstOrNull { it.reason == ReleaseReason.LIKE_AN_ARTIST_YOU_PLAY }
            assertNotNull(liked)
            val favouriteId = assertNotNull(liked.favouriteId)
            val favouriteName = liked.artist.orEmpty()

            BlockedContent.blockArtist(favouriteId, favouriteName)
            picks.refresh()

            assertTrue(
                picks.state.value.releases.none {
                    it.reason == ReleaseReason.LIKE_AN_ARTIST_YOU_PLAY && it.favouriteId == favouriteId
                },
            )
            assertTrue(
                savedPicks().releases.none {
                    it.reason == ReleaseReason.LIKE_AN_ARTIST_YOU_PLAY && it.artist == favouriteName
                },
            )
        }

    @Test
    fun aFailedRequestIsRetriedAtMostEveryThirtyMinutes() =
        runTest {
            configureRealistic(includeOldPlay = false)
            source.home = source.home.filterNot { it.browseId == "FEmusic_forgotten_favorites" }
            source.fail = { it == "home" || it == "recaps" }
            picks.refresh()
            assertEquals(1, source.calls.count { it == "home" })

            picks.refresh()
            assertEquals(1, source.calls.count { it == "home" }, "not on every refresh")

            now += 31.minutes
            picks.refresh()
            assertEquals(2, source.calls.count { it == "home" })
        }

    @Test
    fun aFailedRadioForATappedLeaderIsRetriedLater() =
        runTest {
            configureRealistic()
            source.radios["UCleader2"] = emptyList()
            picks.refresh()
            assertFalse("UCleader2" in savedPicks().mixSettled)
            assertEquals(1, source.calls.count { it == "radio:UCleader2" }, "preparing tried the failed leader once")

            picks.lead("UCleader2")
            assertEquals(
                "UCleader2",
                picks.state.value.mix
                    ?.leaderId,
            )
            assertFalse("UCleader2" in savedPicks().mixSettled)
            assertEquals(2, source.calls.count { it == "radio:UCleader2" }, "a tap asks again at once")

            now += 31.minutes
            picks.lead("UCleader1")
            picks.lead("UCleader2")
            assertEquals(3, source.calls.count { it == "radio:UCleader2" }, "the later tap tries again")
            assertTrue("UCleader2" in savedPicks().mixSettled, "after three tries the history-only mix settles")

            source.offline = true
            val radiosBefore = source.calls.count { it.startsWith("radio:") }
            picks.lead("UCleader2")
            assertEquals(
                "UCleader2",
                picks.state.value.mix
                    ?.leaderId,
            )
            assertEquals(radiosBefore, source.calls.count { it.startsWith("radio:") })
        }

    @Test
    fun aTimeZoneMovedBackKeepsTapsWorking() =
        runTest {
            configureRealistic()
            now = LocalDateTime(2026, 12, 11, 10, 0).toInstant(zone)
            picks.refresh()
            assertEquals(LocalDate(2026, 12, 11), picks.state.value.day)

            zone = TimeZone.of("America/New_York")
            now = LocalDateTime(2026, 12, 11, 3, 0).toInstant(TimeZone.of("Europe/Berlin"))

            picks.lead("UCleader2")
            assertEquals(
                "UCleader2",
                picks.state.value.mix
                    ?.leaderId,
            )
            picks.goTo(ArtistItem("UCdeep1", "Deep 1", null))
            assertEquals(
                "UCdeep1",
                picks.state.value.web
                    ?.centre
                    ?.id,
            )
        }

    @Test
    fun savedPicksFillMissingThumbnailsFromSongCoversWithoutNetwork() =
        runTest {
            val today = LocalDate(2026, 12, 10)
            val saved =
                SavedPicks(
                    day = today,
                    account = "account-a",
                    language = "de-DE",
                    leaders =
                        listOf(
                            KnownArtist("UCleader1", "Leader One", null, 9, 3, 1),
                            KnownArtist("UCleader2", "Leader Two", "https://existing.test/leader2", 5, 2, 0),
                        ),
                    leaderId = "UCleader1",
                    mixes =
                        mapOf(
                            "UCleader1" to YourMix("UCleader1", listOf(song("m1", "Mix 1", "UCleader1", "Leader One")), emptySet()),
                            "UCleader2" to YourMix("UCleader2", listOf(song("m2", "Mix 2", "UCleader2", "Leader Two")), emptySet()),
                        ),
                    mixSettled = setOf("UCleader1", "UCleader2"),
                    web =
                        WebStop(
                            centre = ArtistItem("UCleader1", "Leader One", null),
                            around =
                                listOf(
                                    ArtistItem("UCnear1", "Near 1", null),
                                    ArtistItem("UCnear2", "Near 2", "https://existing.test/near2"),
                                ),
                        ),
                    made =
                        setOf(
                            "leaders",
                            "used",
                            "web",
                            "releases",
                            "today:GO_DEEPER",
                            "today:SOMEWHERE_NEAR",
                            "today:COME_BACK",
                        ),
                )
            settings.metroloopHomePicksJson = homePicksJson.encodeToString(saved)
            settings.metroloopHomeReleasesJson =
                releaseStoreJson.encodeToString(ReleaseStore(checked = mapOf("UCleader1" to today), account = "account-a"))
            val leaderSong =
                SongItem("s-l1", "Leader Track", "https://cover.test/leader1", listOf(ArtistTiny("UCleader1", "Leader One")), null)
            val nearSong =
                SongItem("s-n1", "Near Track", "https://cover.test/near1", listOf(ArtistTiny("UCnear1", "Near 1")), null)
            source.factsValue =
                ListeningFacts(
                    songs =
                        listOf(
                            KnownSong(leaderSong, setOf(leaderSong.id), 4, 1_000L, liked = true, downloaded = false),
                            KnownSong(nearSong, setOf(nearSong.id), 2, 1_000L, liked = false, downloaded = false),
                        ),
                    artists = listOf(KnownArtist("UCleader1", "Leader One", null, 4, 1, 1)),
                    coveredSince = now.toEpochMilliseconds() - 10L * DAY_MS,
                )
            source.fail = { it != "facts" }

            picks.refresh()

            assertEquals(listOf("facts"), source.calls)
            val leaders = picks.state.value.leaders
            assertEquals("https://cover.test/leader1", leaders.first { it.id == "UCleader1" }.thumbnail)
            assertEquals("https://existing.test/leader2", leaders.first { it.id == "UCleader2" }.thumbnail)
            val web = assertNotNull(picks.state.value.web)
            assertEquals("https://cover.test/leader1", web.centre.thumbnail)
            assertEquals("https://cover.test/near1", web.around.first { it.id == "UCnear1" }.thumbnail)
            assertEquals("https://existing.test/near2", web.around.first { it.id == "UCnear2" }.thumbnail)
            assertEquals("https://cover.test/leader1", savedPicks().web?.centre?.thumbnail)
        }

    @Test
    fun webTriesNextStartArtistWhenFirstHasNoSimilar() =
        runTest {
            configureRealistic()
            startAtTheTopArtist()
            source.pages["UCleader1"] =
                page(
                    ArtistItem("UCleader1", "Leader One", null),
                    albums = listOf(album("alb-l1", "Album L1", "2026", "UCleader1")),
                    similar = emptyList(),
                )

            picks.refresh()

            val web = assertNotNull(picks.state.value.web)
            assertEquals("UCleader2", web.centre.id)
            assertTrue(web.around.isNotEmpty())

            // When the first three candidates all have no usable similar artists, stop after three tries and leave web out.
            settings.metroloopHomePicksJson = ""
            settings.metroloopHomeReleasesJson = ""
            picks = newPicks()
            for (id in listOf("UCleader1", "UCleader2", "UCleader3")) {
                source.pages[id] =
                    page(
                        ArtistItem(id, id, null),
                        albums = listOf(album("alb-$id", "Album $id", "2026", id)),
                        similar = emptyList(),
                    )
            }
            source.pages["UCback"] =
                page(
                    ArtistItem("UCback", "Come Back Artist", null),
                    albums = listOf(album("alb-back", "Album Back", "2026", "UCback")),
                    similar = listOf(ArtistItem("UCbackNear", "Back Near", null)),
                )

            picks.refresh()

            assertNull(picks.state.value.web)
            assertTrue("web" in savedPicks().made)
        }

    @Test
    fun goToArtistWithNoSimilarKeepsCurrentWebAndReturnsNoSimilar() =
        runTest {
            configureRealistic()
            startAtTheTopArtist()
            picks.refresh()
            val before = assertNotNull(picks.state.value.web)
            assertEquals("UCleader1", before.centre.id)

            val noSimilar = picks.goTo(ArtistItem("UCnear1", "Near 1", null))
            assertEquals(WebMoveResult.NO_SIMILAR, noSimilar)
            assertEquals(before, picks.state.value.web)

            val moved = picks.goTo(ArtistItem("UCdeep1", "Deep 1", null))
            assertEquals(WebMoveResult.MOVED, moved)
            val after = assertNotNull(picks.state.value.web)
            assertEquals("UCdeep1", after.centre.id)
        }

    @Test
    fun theWebStatePublishesTheArtistsVisitedToday() =
        runTest {
            configureRealistic()
            startAtTheTopArtist()
            picks.refresh()
            assertEquals(emptyList<String>(), picks.state.value.visited)

            // A move with no similar artists keeps the saved web, so it is not a visit.
            assertEquals(WebMoveResult.NO_SIMILAR, picks.goTo(ArtistItem("UCnear1", "Near 1", null)))
            assertEquals(emptyList<String>(), picks.state.value.visited)

            assertEquals(WebMoveResult.MOVED, picks.goTo(ArtistItem("UCdeep1", "Deep 1", null)))
            assertEquals(listOf("UCdeep1"), picks.state.value.visited)

            // The saved list is what style A reads when its page comes back after the podcast side covered it.
            picks.refresh()
            assertEquals(listOf("UCdeep1"), picks.state.value.visited)
        }

    @Test
    fun prefetchAsksForTheFiveOuterPagesOnce() =
        runTest {
            configureRealistic()
            picks.refresh()
            val outer = (1..5).map { "UCpref$it" }
            installPrefetchWeb(outer)
            picks.refresh()
            source.calls.clear()

            picks.prefetchWeb()
            runCurrent()

            outer.forEach { id ->
                assertEquals(1, source.calls.count { it == "artist:$id" }, "page for $id asked once")
                assertEquals(1, source.calls.count { it == "details:$id-pop" }, "details for $id asked once")
            }
            picks.prefetchWeb()
            runCurrent()
            outer.forEach { id ->
                assertEquals(1, source.calls.count { it == "artist:$id" }, "a second in-view call asks no page again")
                assertEquals(1, source.calls.count { it == "details:$id-pop" }, "a second in-view call asks no details again")
            }
        }

    @Test
    fun movingToAPrefetchedArtistMakesNoPageRequest() =
        runTest {
            configureRealistic()
            picks.refresh()
            val outer = (1..5).map { "UCpref$it" }
            installPrefetchWeb(outer)
            picks.refresh()
            source.calls.clear()
            picks.prefetchWeb()
            runCurrent()
            val pagesBefore = source.calls.count { it.startsWith("artist:") }
            val detailsBefore = source.calls.count { it.startsWith("details:") }

            val result = picks.goTo(ArtistItem(outer.first(), "Outer ${outer.first()}", null))

            assertEquals(WebMoveResult.MOVED, result)
            assertEquals(
                outer.first(),
                picks.state.value.web
                    ?.centre
                    ?.id,
            )
            assertEquals(pagesBefore, source.calls.count { it.startsWith("artist:") }, "the prefetched page was reused")
            assertEquals(detailsBefore, source.calls.count { it.startsWith("details:") }, "the prefetched details were reused")
        }

    @Test
    fun movingOnCancelsTheRemainingPrefetch() =
        runTest {
            configureRealistic()
            picks.refresh()
            val outer = (1..5).map { "UCpref$it" }
            installPrefetchWeb(outer)
            picks.refresh()
            source.calls.clear()
            val gates = outer.associateWith { gate("artist:$it") }
            picks.prefetchWeb()
            runCurrent()
            val started = outer.filter { id -> source.calls.count { it == "artist:$id" } == 1 }
            assertEquals(2, started.size, "two outer pages are asked at once")

            val result = picks.goTo(ArtistItem("UCdeep1", "Deep 1", null))
            assertEquals(WebMoveResult.MOVED, result)
            runCurrent()
            repeat(4) { yield() }

            val afterMove = outer.filter { id -> source.calls.count { it == "artist:$id" } == 1 }
            assertEquals(started.toSet(), afterMove.toSet(), "the old prefetch starts no page after the move")
            assertEquals(0, source.inFlight, "the cancelled prefetch requests are gone")
            assertTrue(gates.values.none { it.isCompleted }, "the cancelled requests did not finish")
        }

    @Test
    fun aPrefetchFailureNeverCoolsTheTap() =
        runTest {
            configureRealistic()
            picks.refresh()
            val outer = (1..5).map { "UCpref$it" }
            installPrefetchWeb(outer)
            picks.refresh()
            source.calls.clear()
            source.fail = { it == "artist:UCpref1" || it == "details:UCpref2-pop" }

            picks.prefetchWeb()
            runCurrent()

            assertEquals(1, source.calls.count { it == "artist:UCpref1" })
            assertEquals(1, source.calls.count { it == "details:UCpref2-pop" })

            source.fail = { false }
            assertEquals(
                WebMoveResult.MOVED,
                picks.goTo(ArtistItem("UCpref1", "Outer UCpref1", null)),
                "the owner's tap retries the page the prefetch failed",
            )
            assertEquals(2, source.calls.count { it == "artist:UCpref1" })

            assertEquals(
                WebMoveResult.MOVED,
                picks.goTo(ArtistItem("UCpref2", "Outer UCpref2", null)),
                "the owner's tap retries the details the prefetch failed",
            )
            assertEquals(2, source.calls.count { it == "details:UCpref2-pop" })
        }

    @Test
    fun aTapStartedBeforeAPrefetchFailureStillSucceeds() =
        runTest {
            configureRealistic()
            picks.refresh()
            val outer = (1..5).map { "UCpref$it" }
            installPrefetchWeb(outer)
            picks.refresh()
            source.calls.clear()
            val gate = gate("artist:UCpref1")
            var attempts = 0
            source.fail = { name -> name == "artist:UCpref1" && attempts++ == 0 }

            picks.prefetchWeb()
            runCurrent()
            var result: WebMoveResult? = null
            val tap = launch { result = picks.goTo(ArtistItem("UCpref1", "Outer UCpref1", null)) }
            runCurrent()
            gate.complete(Unit)
            runCurrent()
            tap.join()

            assertEquals(WebMoveResult.MOVED, result)
            assertEquals(2, source.calls.count { it == "artist:UCpref1" }, "the tap asks again after the prefetch failure")
        }

    @Test
    fun aTapDuringARunningPrefetchMakesOneRequest() =
        runTest {
            configureRealistic()
            picks.refresh()
            val outer = (1..5).map { "UCpref$it" }
            installPrefetchWeb(outer)
            picks.refresh()
            source.calls.clear()
            val gate = gate("artist:UCpref1")

            picks.prefetchWeb()
            runCurrent()
            var result: WebMoveResult? = null
            val tap = launch { result = picks.goTo(ArtistItem("UCpref1", "Outer UCpref1", null)) }
            runCurrent()
            gate.complete(Unit)
            runCurrent()
            tap.join()

            assertEquals(WebMoveResult.MOVED, result)
            assertEquals(1, source.calls.count { it == "artist:UCpref1" }, "the tap shares the prefetch's request")
            assertEquals(1, source.calls.count { it == "details:UCpref1-pop" }, "the tap shares the prefetch's details")
        }

    @Test
    fun aRefreshDuringPrefetchDoesNotWaitForIt() =
        runTest {
            configureRealistic()
            picks.refresh()
            val outer = (1..5).map { "UCpref$it" }
            installPrefetchWeb(outer)
            picks.refresh()
            source.calls.clear()
            val gates = outer.associateWith { gate("artist:$it") }
            picks.prefetchWeb()
            runCurrent()

            picks.refresh()

            assertNotNull(picks.state.value.day)
            assertTrue(gates.values.none { it.isCompleted }, "the refresh did not wait for the blocked prefetch")
        }

    @Test
    fun prefetchRunsAtMostTwoAtATime() =
        runTest {
            configureRealistic()
            picks.refresh()
            val outer = (1..5).map { "UCpref$it" }
            installPrefetchWeb(outer)
            picks.refresh()
            source.calls.clear()
            val gates = outer.associateWith { gate("artist:$it") }
            picks.prefetchWeb()
            runCurrent()
            assertEquals(2, outer.count { id -> source.calls.count { it == "artist:$id" } == 1 })
            val firstStarted = outer.filter { id -> source.calls.count { it == "artist:$id" } == 1 }
            gates.getValue(firstStarted.first()).complete(Unit)
            runCurrent()
            repeat(3) { yield() }
            assertEquals(3, outer.count { id -> source.calls.count { it == "artist:$id" } == 1 }, "the next page starts when a slot frees")
            assertTrue(source.inFlight <= 2, "at most two prefetches at once, saw ${source.inFlight}")
            outer.forEach { id -> gates.getValue(id).complete(Unit) }
            runCurrent()
            repeat(5) { yield() }
            outer.forEach { id ->
                assertEquals(1, source.calls.count { it == "artist:$id" })
                assertEquals(1, source.calls.count { it == "details:$id-pop" })
            }
        }

    @Test
    fun prefetchIsSkippedWhenDataSaverBlocksMeteredData() =
        runTest {
            configureRealistic()
            picks.refresh()
            val outer = (1..5).map { "UCpref$it" }
            installPrefetchWeb(outer)
            picks.refresh()
            source.calls.clear()
            prefetchAllowed = false

            picks.prefetchWeb()
            runCurrent()

            assertTrue(source.calls.none { it.startsWith("artist:") }, "no page requested when blocked")
            assertTrue(source.calls.none { it.startsWith("details:") }, "no details requested when blocked")
            prefetchAllowed = true
            picks.prefetchWeb()
            runCurrent()
            outer.forEach { id -> assertEquals(1, source.calls.count { it == "artist:$id" }) }
        }

    @Test
    fun theDaysOwnRequestsAreNotDelayedBehindAPrefetch() =
        runTest {
            configureRealistic()
            picks.refresh()
            val outer = (1..5).map { "UCpref$it" }
            installPrefetchWeb(outer)
            picks.refresh()
            val settled = savedPicks()
            settings.metroloopHomePicksJson =
                homePicksJson.encodeToString(settled.copy(mixSettled = settled.mixSettled - "UCleader2"))
            source.calls.clear()
            val gates = outer.associateWith { gate("artist:$it") }
            picks.prefetchWeb()
            runCurrent()
            assertEquals(2, outer.count { id -> source.calls.count { it == "artist:$id" } == 1 })

            picks.lead("UCleader2")
            runCurrent()

            assertEquals(
                1,
                source.calls.count { it == "radio:UCleader2" },
                "the day's own request ran while prefetch requests were blocked",
            )
            assertEquals(
                "UCleader2",
                picks.state.value.mix
                    ?.leaderId,
            )
            assertTrue("UCleader2" in savedPicks().mixSettled)
            assertTrue(gates.values.none { it.isCompleted }, "the prefetch requests are still blocked")
        }

    @Test
    fun aMoveWithoutKeptFactsReadsFreshAndTheNextMoveUsesTheKeptCopy() =
        timedTest { timed, timedScope ->
            configureRealistic()
            timed.refresh()
            val dispatcher = StandardTestDispatcher(testScheduler)
            val restarted =
                HomePicks(
                    source,
                    clock,
                    { zone },
                    timedScope,
                    settings,
                    dispatcher,
                    testScheduler.timeSource,
                    prefetchAllowed = { prefetchAllowed },
                )
            source.calls.clear()
            val gate = gate("facts")
            var result: WebMoveResult? = null
            val job = launch { result = restarted.goTo(ArtistItem("UCleader2", "Leader Two", null)) }
            runCurrent()
            assertEquals(1, source.calls.count { it == "facts" }, "with no kept copy the move reads facts")
            gate.complete(Unit)
            runCurrent()
            job.join()
            assertEquals(WebMoveResult.MOVED, result)
            source.calls.clear()

            assertEquals(WebMoveResult.MOVED, restarted.goTo(ArtistItem("UCleader3", "Leader Three", null)))
            assertEquals(0, source.calls.count { it == "facts" }, "the second move returns without a facts read")
            runCurrent()
            assertEquals(1, source.calls.count { it == "facts" }, "one background refresh follows")
        }

    @Test
    fun aSlowBackgroundFactsReadNeverDelaysAMove() =
        timedTest { timed, _ ->
            configureRealistic()
            timed.refresh()
            source.calls.clear()
            val gate = gate("facts")

            assertEquals(WebMoveResult.MOVED, timed.goTo(ArtistItem("UCleader2", "Leader Two", null)))
            assertEquals(0, source.calls.count { it == "facts" }, "the move does not start the facts read itself")
            runCurrent()
            assertEquals(1, source.calls.count { it == "facts" }, "the background read is waiting")
            assertFalse(gate.isCompleted)

            assertEquals(WebMoveResult.MOVED, timed.goTo(ArtistItem("UCleader3", "Leader Three", null)))
            assertEquals(1, source.calls.count { it == "facts" }, "the slow background read did not delay the move")
            assertFalse(gate.isCompleted)
            gate.complete(Unit)
            runCurrent()
        }

    @Test
    fun twoMovesStartOnlyOneBackgroundFactsRead() =
        timedTest { timed, _ ->
            configureRealistic()
            timed.refresh()
            source.calls.clear()
            val gate = gate("facts")

            assertEquals(WebMoveResult.MOVED, timed.goTo(ArtistItem("UCleader2", "Leader Two", null)))
            assertEquals(WebMoveResult.MOVED, timed.goTo(ArtistItem("UCleader3", "Leader Three", null)))
            runCurrent()
            assertEquals(1, source.calls.count { it == "facts" }, "only one background facts read is started")
            assertFalse(gate.isCompleted)
            gate.complete(Unit)
            runCurrent()
        }

    @Test
    fun anAccountChangeForcesAFreshFactsRead() =
        runTest {
            configureRealistic()
            picks.refresh()
            source.calls.clear()
            source.accountId = "account-b"

            assertEquals(WebMoveResult.MOVED, picks.goTo(ArtistItem("UCleader2", "Leader Two", null)))

            assertEquals(1, source.calls.count { it == "facts" }, "the new account reads fresh facts")
        }

    @Test
    fun aBlockedContentChangeForcesAFreshFactsRead() =
        runTest {
            configureRealistic()
            picks.refresh()
            BlockedContent.blockArtist("UCblockedtest", "Blocked Test Artist")
            yield()
            source.calls.clear()

            assertEquals(WebMoveResult.MOVED, picks.goTo(ArtistItem("UCleader2", "Leader Two", null)))

            assertEquals(1, source.calls.count { it == "facts" }, "the blocked content change clears kept facts")
        }

    @Test
    fun aLanguageChangeForcesAFreshFactsRead() =
        runTest {
            configureRealistic()
            picks.refresh()
            source.calls.clear()
            settings.lastResolvedContentLanguage = "fr-FR"

            assertEquals(WebMoveResult.MOVED, picks.goTo(ArtistItem("UCleader2", "Leader Two", null)))

            assertEquals(1, source.calls.count { it == "facts" }, "the new language reads fresh facts")
        }

    @Test
    fun factsOlderThanTenMinutesAreNotUsed() =
        timedTest { timed, _ ->
            configureRealistic()
            timed.refresh()
            source.calls.clear()
            now += 11.minutes

            assertEquals(WebMoveResult.MOVED, timed.goTo(ArtistItem("UCleader2", "Leader Two", null)))
            assertEquals(1, source.calls.count { it == "facts" }, "a stale kept copy is not used")

            source.calls.clear()
            assertEquals(WebMoveResult.MOVED, timed.goTo(ArtistItem("UCleader3", "Leader Three", null)))
            assertEquals(0, source.calls.count { it == "facts" }, "the fresh read is kept for the next move")
            runCurrent()
        }

    @Test
    fun keptFactsAreFreedWhenTheyExpire() =
        timedTest { timed, _ ->
            configureRealistic()
            timed.refresh()
            source.calls.clear()

            advanceTimeBy(10.minutes)
            runCurrent()
            assertEquals(WebMoveResult.MOVED, timed.goTo(ArtistItem("UCleader2", "Leader Two", null)))

            assertEquals(1, source.calls.count { it == "facts" }, "the expired copy is gone before the move")
        }

    @Test
    fun aFactsReadThatStartsBeforeAResetCannotFillTheKeptCopyAfterIt() =
        timedTest { timed, _ ->
            configureRealistic()
            timed.refresh()
            source.calls.clear()
            val gate = gate("facts")
            val refresh = launch { timed.refresh() }
            runCurrent()
            assertEquals(1, source.calls.count { it == "facts" })

            BlockedContent.contentFiltersChanged()
            runCurrent()
            gate.complete(Unit)
            runCurrent()
            refresh.join()
            source.calls.clear()

            assertEquals(WebMoveResult.MOVED, timed.goTo(ArtistItem("UCleader2", "Leader Two", null)))

            assertEquals(1, source.calls.count { it == "facts" }, "the read from before the reset was not kept")
        }

    @Test
    fun aPrefetchStoppedByOfflineRunsAgainWhenTheConnectionReturns() =
        runTest {
            configureRealistic()
            picks.refresh()
            val outer = (1..5).map { "UCpref$it" }
            installPrefetchWeb(outer)
            picks.refresh()
            source.calls.clear()
            source.offline = true
            picks.prefetchWeb()
            assertTrue(source.calls.none { it.startsWith("artist:") }, "offline prefetch asks nothing")

            source.offline = false
            source.connection.value = false
            yield()
            source.connection.value = true
            yield()

            outer.forEach { id -> assertEquals(1, source.calls.count { it == "artist:$id" }) }
        }

    private fun installPrefetchWeb(outerIds: List<String>) {
        val web = WebStop(ArtistItem("UChub", "Hub", null), outerIds.map { ArtistItem(it, "Outer $it", null) })
        val saved = savedPicks()
        settings.metroloopHomePicksJson = homePicksJson.encodeToString(saved.copy(web = web))
        outerIds.forEach { id ->
            val popular = song("$id-pop", "Popular $id", id, "Outer $id", duration = null)
            source.pages[id] =
                page(
                    ArtistItem(id, "Outer $id", null),
                    popular = listOf(popular),
                    similar = listOf(ArtistItem("${id}next", "Next $id", null)),
                )
            source.detailSongs[popular.id] = popular.copy(duration = 204)
        }
    }

    // ---- The owner's phone, as a fixture: hundreds of songs, several places for the picks to come from. ----

    // ---- T74: "Somewhere near" widening and the Today retry, on a small, invented history. ----

    private fun nearFacts(
        leaders: Int = 2,
        known: Int = 0,
    ): ListeningFacts {
        val songs = ArrayList<KnownSong>()
        val artists = ArrayList<KnownArtist>()
        repeat(leaders) { index ->
            val id = "UCLead${index + 1}"
            val value = song("$id-s0", "Song ${index + 1}", id, "Leader ${index + 1}")
            songs += KnownSong(value, setOf(value.id), 3, now.toEpochMilliseconds() - DAY_MS, false, false)
            artists += KnownArtist(id, "Leader ${index + 1}", null, 9 - index, 1, 0)
        }
        repeat(known) { index -> artists += KnownArtist("UCKnown${index + 1}", "Known ${index + 1}", null, 0, 0, 0) }
        return ListeningFacts(songs, artists, now.toEpochMilliseconds() - 30L * DAY_MS)
    }

    private fun nearPage(
        id: String,
        similar: List<ArtistItem> = emptyList(),
    ) {
        val name =
            source.factsValue.artists
                .firstOrNull { it.id == id }
                ?.name ?: id
        source.pages[id] = page(ArtistItem(id, name, null), similar = similar)
    }

    private fun nearStranger(id: String) {
        val release = album("alb-$id", "Release $id", "2025", id)
        source.pages[id] =
            page(
                ArtistItem(id, "Stranger $id", null),
                listOf(song("$id-pop", "Popular $id", id, "Stranger $id")),
                listOf(release),
            )
        source.albumLists[release.id] = listOf(song("$id-t", "Track $id", id, "Stranger $id"))
    }

    private fun kindNames(picks: HomePicks = this.picks): List<PickKind> =
        picks.state.value.today
            .map { it.kind }

    private fun configureRealistic(
        includeOldPlay: Boolean = true,
        downloads: Boolean = true,
    ) {
        val all = factsOf(0, includeOldPlay)
        val songs = all.songs.map { it.copy(song = it.song.copy(downloadedAt = null), downloaded = false) }
        val facts = if (downloads) all else ListeningFacts(songs, all.artists, all.coveredSince)
        source.factsValue = facts
        val fresh = (1..40).map { song("fresh-$it", "Fresh $it", "UCfresh", "Fresh Artist") }
        facts.artists.forEach { source.radios[it.id] = fresh }
        source.radios["UCother"] = (1..30).map { song("other-$it", "Other $it", "UCother", "Other Leader") }

        val near = (1..3).map { ArtistItem("UCnear$it", "Near $it", null) }
        val popular =
            facts.songs
                .filter { it.song.artists.any { artist -> artist.id == "UCleader1" } }
                .take(5)
                .mapIndexed { index, known -> if (index == 0) known.song.copy(duration = null) else known.song }
        val knownPages =
            facts.artists.map { artist ->
                val releases =
                    listOf(
                        album("alb-${artist.id}-1", "Album ${artist.name} 1", "2026", artist.id),
                        album("alb-${artist.id}-2", "Album ${artist.name} 2", "2025", artist.id),
                    )
                releases.forEach { release ->
                    source.albumLists[release.id] =
                        (1..6).map { track ->
                            song("${release.id}-t$track", "${release.title} track $track", artist.id, artist.name)
                        }
                }
                source.pages[artist.id] =
                    page(
                        ArtistItem(artist.id, artist.name, null),
                        if (artist.id == "UCleader1") popular else emptyList(),
                        releases,
                        when {
                            artist.id.startsWith("UCleader") -> near
                            artist.id == "UCdeep1" -> listOf(ArtistItem("UCdeepNear1", "Deep Near 1", null))
                            else -> emptyList()
                        },
                    )
            }
        assertTrue(knownPages.size > 5)
        near.forEach { artist ->
            val release = album("alb-${artist.id}-1", "New ${artist.title}", "2025", artist.id)
            source.albumLists[release.id] =
                (1..6).map { song("${release.id}-t$it", "${release.title} $it", artist.id, artist.title) }
            source.pages[artist.id] =
                page(artist, listOf(song("${artist.id}-pop", "Popular ${artist.title}", artist.id, artist.title)), listOf(release))
        }
        source.detailSongs[popular.first().id] = popular.first().copy(duration = 240)

        val youtubeAlbums =
            listOf(
                album("yt-1", "YouTube Release One", "2026", artistId = "UCyoutube1"),
                album("yt-2", "YouTube Release Two", "2019", artistId = "UCyoutube2"),
                // A neighbour of the first leader: the release reason is "Leader One fans like Near 1".
                album("yt-3", "Near Release", "2026", artistId = "UCnear1"),
            )
        source.releaseList = youtubeAlbums
        val quick = fresh.take(20) + popular.take(5)
        source.home =
            listOf(
                HomeSection("Quick picks", quick, browseId = "FEmusic_quickpicks"),
                HomeSection(
                    "Forgotten favourites",
                    (1..10).map { song("forgotten-$it", "Forgotten $it", "UCforgotten", "Forgotten Artist") },
                    browseId = "FEmusic_forgotten_favorites",
                ),
                HomeSection("New releases", youtubeAlbums, browseId = "FEmusic_new_releases"),
            )
        source.recapMap =
            mapOf(
                2023 to (1..60).map { song("recap23-$it", "Recap 2023 $it", "UCrecap", "Recap Artist") },
                2024 to (1..60).map { song("recap24-$it", "Recap 2024 $it", "UCrecap", "Recap Artist") },
            )
    }

    private fun richFacts(): ListeningFacts = factsOf(extraLeaderPlays = 0)

    private fun richerFacts(): ListeningFacts = factsOf(extraLeaderPlays = 40)

    private fun factsOf(
        extraLeaderPlays: Int,
        includeOldPlay: Boolean = true,
    ): ListeningFacts {
        val songs = ArrayList<KnownSong>()
        val artists = ArrayList<KnownArtist>()

        fun addLeader(
            id: String,
            name: String,
            plays: Int,
            count: Int,
        ) {
            repeat(count) { index ->
                val value = song("$id-s$index", "Song $id $index", id, name, duration = 180L + index % 60, downloaded = index == 1)
                songs +=
                    KnownSong(
                        song = value,
                        ids = setOf(value.id),
                        plays = 1 + index % 5,
                        latestPossiblePlay = now.toEpochMilliseconds() - (index % 5).toLong() * DAY_MS,
                        liked = index % 7 == 0,
                        downloaded = value.downloadedAt != null,
                    )
            }
            artists += KnownArtist(id, name, null, plays + extraLeaderPlays, count, count / 3)
        }

        addLeader("UCleader1", "Leader One", 9, 300)
        addLeader("UCleader2", "Leader Two", 5, 80)
        addLeader("UCleader3", "Leader Three", 3, 40)
        repeat(8) { number ->
            val id = "UCdeep${number + 1}"
            val name = "Deep ${number + 1}"
            repeat(2) { index ->
                val value = song("$id-s$index", "Deep song $id $index", id, name)
                songs += KnownSong(value, setOf(value.id), 1, now.toEpochMilliseconds() - DAY_MS, false, false)
            }
            artists += KnownArtist(id, name, null, 1, 2, 0)
        }
        val back = song("UCback-s0", "Old Favourite", "UCback", "Come Back Artist", duration = 210, downloaded = true)
        if (includeOldPlay) {
            songs +=
                KnownSong(
                    song = back,
                    ids = setOf(back.id),
                    plays = 7,
                    latestPossiblePlay = now.toEpochMilliseconds() - 90L * DAY_MS,
                    liked = true,
                    downloaded = true,
                )
            artists += KnownArtist("UCback", "Come Back Artist", null, 2, 1, 1)
        }
        return ListeningFacts(songs, artists, now.toEpochMilliseconds() - 30L * DAY_MS)
    }

    /** [richFacts] where every song has its own cover and every artist a photo. */
    private fun coveredFacts(extraLeaderPlays: Int = 0): ListeningFacts {
        val facts = factsOf(extraLeaderPlays)
        return ListeningFacts(
            songs =
                facts.songs.mapIndexed { index, known ->
                    known.copy(
                        song = known.song.copy(thumbnail = "https://covers.test/${known.song.id}"),
                        plays = known.plays + if (extraLeaderPlays > 0) index % 3 else 0,
                    )
                },
            artists = facts.artists.map { it.copy(thumbnail = "https://photos.test/${it.id}") },
            coveredSince = facts.coveredSince,
        )
    }

    private fun assertCardShowsToday(state: HomePicksState) {
        val mix = assertNotNull(state.mix)
        val covers = state.leaders.map { assertNotNull(it.thumbnail) }
        state.leaders.forEach {
            assertTrue(
                it.thumbnail.orEmpty().startsWith("https://covers.test/${it.id}-s"),
                "${it.id} shows its own song",
            )
        }
        assertEquals(covers.size, covers.toSet().size)
        assertEquals(mix.leaderId, state.leaders.first().id)
        assertEquals(mix.songs.first().thumbnail, covers.first(), "the lead picture is the opening song's cover")
    }

    @Test
    fun theMixCardShowsSongCoversThatChangeEveryDay() =
        runTest {
            configureRealistic()
            source.factsValue = coveredFacts()
            val led = ArrayList<String>()
            val shown = ArrayList<List<String>>()
            repeat(9) {
                picks.refresh()
                assertCardShowsToday(picks.state.value)
                led += assertNotNull(picks.state.value.mix).leaderId
                shown +=
                    picks.state.value.leaders
                        .take(5)
                        .map { it.id }
                now += 1.days
            }
            assertEquals(9, led.toSet().size, "every leader has a day")
            shown.zipWithNext { today, tomorrow -> assertTrue(today.toSet() != tomorrow.toSet(), "other artists the next day") }
        }

    @Test
    fun theMixCardStaysTheSameWhenTheMixIsMadeAgainLater() =
        runTest {
            configureRealistic()
            source.factsValue = coveredFacts()
            source.fail = { it.startsWith("radio:") }
            picks.refresh()
            val leaders = picks.state.value.leaders
            assertCardShowsToday(picks.state.value)

            source.factsValue = coveredFacts(extraLeaderPlays = 40)
            source.fail = { false }
            now += 31.minutes
            picks.refresh()
            assertTrue(picks.state.value.mixSettled, "the mix was made again")
            assertEquals(leaders, picks.state.value.leaders)
            assertCardShowsToday(picks.state.value)
        }

    @Test
    fun aDaySavedBeforeTheMixCardGetsItsCoversTheSameDay() =
        runTest {
            configureRealistic()
            val facts = coveredFacts()
            source.factsValue = facts
            val opener = facts.songs.first { it.song.id == "UCleader2-s7" }.song
            settings.metroloopHomePicksJson =
                homePicksJson.encodeToString(
                    SavedPicks(
                        day = LocalDate(2026, 12, 10),
                        account = "account-a",
                        language = "de-DE",
                        leaders = mixLeaders(facts),
                        leaderId = "UCleader2",
                        mixes = mapOf("UCleader2" to YourMix("UCleader2", listOf(opener), emptySet())),
                        mixSettled = setOf("UCleader2"),
                        made = setOf("leaders"),
                    ),
                )
            picks = newPicks()
            picks.refresh()
            val mix = assertNotNull(picks.state.value.mix)
            assertEquals("UCleader2", mix.leaderId)
            assertEquals(listOf(opener), mix.songs)
            assertCardShowsToday(picks.state.value)
        }

    private fun songRadioCalls() = source.calls.filter { it.startsWith("songradio:") }

    @Test
    fun anArtistWithoutARadioGetsNewSongsFromTheirSongs() =
        runTest {
            configureRealistic()
            val facts = richFacts()
            val dayLeader = assertNotNull(leaderOfTheDay(mixLeaders(facts), LocalDate(2026, 12, 10)))
            source.radios[dayLeader.id] = emptyList()
            // Half of each answer is known already, in any artist's radio.
            source.songRadioAnswer =
                { seed ->
                    facts.songs.take(10).map { it.song } +
                        (1..12).map { song("$seed-new$it", "New $seed $it", "UCnew", "New Artist") }
                }
            picks.refresh()

            val mix = savedPicks().mixes.getValue(dayLeader.id)
            assertEquals(10, mix.newToYou)
            assertEquals(
                mix.songs.size,
                mix.songs
                    .map { it.id }
                    .toSet()
                    .size,
            )
            assertTrue(dayLeader.id in savedPicks().mixSettled, "one answer is enough")
            val seed = songRadioCalls().single().removePrefix("songradio:")
            assertTrue(seed.startsWith("${dayLeader.id}-s"), "the song is theirs")
        }

    @Test
    fun aSecondSongIsAskedWhenTheFirstGivesTooFew() =
        runTest {
            configureRealistic()
            source.radios["UCleader1"] = emptyList()
            source.songRadioAnswer = { seed -> (1..6).map { song("$seed-new$it", "New $seed $it", "UCnew", "New Artist") } }
            val seeds = HashSet<String>()
            repeat(3) {
                source.calls.clear()
                picks.refresh()
                assertEquals(2, songRadioCalls().toSet().size)
                assertEquals(10, savedPicks().mixes.getValue("UCleader1").newToYou)
                seeds += songRadioCalls().first()
                now += 1.days
            }
            assertTrue(seeds.size > 1, "another day starts from another song")
        }

    @Test
    fun aFailedRadioIsNeverStoredAsNoNewSongs() =
        timedTest { timed, _ ->
            configureRealistic()
            val dayLeader = assertNotNull(leaderOfTheDay(mixLeaders(richFacts()), LocalDate(2026, 12, 10)))
            source.fail = { it.startsWith("radio:") }
            timed.refresh()
            assertFalse(timed.state.value.mixSettled)
            repeat(4) {
                now += 31.minutes
                advanceTimeBy(31.minutes)
                runCurrent()
            }
            assertFalse(dayLeader.id in savedPicks().mixSettled, "a bad connection does not finish the day")
            assertTrue(timed.state.value.mixSettled, "the known songs can be played meanwhile")
            assertTrue(songRadioCalls().isEmpty(), "a failure is not an artist without a radio")

            source.fail = { false }
            now += 31.minutes
            advanceTimeBy(31.minutes)
            runCurrent()
            assertTrue(dayLeader.id in savedPicks().mixSettled)
            assertEquals(10, savedPicks().mixes.getValue(dayLeader.id).newToYou)
        }

    @Test
    fun aFailedSongRadioIsAskedAgain() =
        timedTest { timed, _ ->
            configureRealistic()
            source.radios["UCleader1"] = emptyList()
            source.songRadioAnswer = { seed -> (1..12).map { song("$seed-new$it", "New $seed $it", "UCnew", "New Artist") } }
            source.fail = { it.startsWith("songradio:") }
            timed.refresh()
            assertFalse("UCleader1" in savedPicks().mixSettled)
            assertNull(savedPicks().mixTries["UCleader1"], "a failure is no answer")
            source.fail = { false }
            now += 31.minutes
            advanceTimeBy(31.minutes)
            runCurrent()
            assertEquals(10, savedPicks().mixes.getValue("UCleader1").newToYou)
        }

    private fun otherFacts(): ListeningFacts {
        val value = song("other-known", "Other Song", "UCother", "Other Leader")
        return ListeningFacts(
            songs = listOf(KnownSong(value, setOf(value.id), 3, now.toEpochMilliseconds() - DAY_MS, false, false)),
            artists = listOf(KnownArtist("UCother", "Other Leader", null, 5, 1, 0)),
            coveredSince = now.toEpochMilliseconds() - 30L * DAY_MS,
        )
    }

    private fun song(
        id: String,
        title: String = "Song $id",
        artistId: String = "UCa",
        artistName: String = "Artist $artistId",
        duration: Long? = 200L,
        downloaded: Boolean = false,
    ): SongItem =
        SongItem(
            id = id,
            title = title,
            thumbnail = null,
            artists = listOf(ArtistTiny(artistId, artistName)),
            album = AlbumTiny("alb", "Album"),
            duration = duration,
            downloadedAt = if (downloaded) 1L else null,
        )

    private fun album(
        id: String,
        title: String,
        year: String? = "2026",
        artistId: String = "UCleader1",
        type: String = "Album",
    ): AlbumItem =
        AlbumItem(
            id = id,
            title = title,
            thumbnail = null,
            artists = listOf(ArtistTiny(artistId, "Artist $artistId")),
            year = year,
            type = type,
            songCount = 6,
        )

    private fun page(
        artist: ArtistItem,
        popular: List<SongItem> = emptyList(),
        albums: List<AlbumItem> = emptyList(),
        similar: List<ArtistItem> = emptyList(),
    ): ArtistPageResult {
        val sections = LinkedHashMap<String, List<YTItem>>()
        sections["header"] = listOf(artist)
        if (popular.isNotEmpty()) sections["Songs"] = popular
        if (albums.isNotEmpty()) sections["Albums"] = albums
        if (similar.isNotEmpty()) sections["Fans might also like"] = similar
        return ArtistPageResult(sections)
    }

    private class FakePicksSource : HomePicksSource {
        var factsValue = ListeningFacts(emptyList(), emptyList(), null)
        var offline = false
        val connection = MutableStateFlow(true)
        var accountThrows = false

        /** Answers `online()` gives first, one per call; when empty it follows [offline]. */
        val onlineAnswers = ArrayDeque<Boolean>()
        var accountId = "account-a"
        var home: List<HomeSection> = emptyList()
        var recapMap: Map<Int, List<SongItem>> = emptyMap()
        var releaseList: List<AlbumItem> = emptyList()
        val pages = HashMap<String, ArtistPageResult>()
        val radios = HashMap<String, List<SongItem>>()
        var songRadioAnswer: (String) -> List<SongItem> = { emptyList() }
        val albumLists = HashMap<String, List<SongItem>>()
        val detailSongs = HashMap<String, SongItem>()
        var fail: (String) -> Boolean = { false }
        var delayMs = 0L
        val gates = HashMap<String, CompletableDeferred<Unit>>()
        val calls = mutableListOf<String>()
        var inFlight = 0
        var maxInFlight = 0
        var radioInFlight = 0
        var maxRadioInFlight = 0

        private suspend fun <T> call(
            name: String,
            value: () -> T,
        ): T {
            calls += name
            inFlight++
            if (inFlight > maxInFlight) maxInFlight = inFlight
            if (name.startsWith("radio:")) {
                radioInFlight++
                if (radioInFlight > maxRadioInFlight) maxRadioInFlight = radioInFlight
            }
            try {
                gates[name]?.await()
                if (delayMs > 0) delay(delayMs)
                if (fail(name)) throw IllegalStateException("failed request")
                return value()
            } finally {
                inFlight--
                if (name.startsWith("radio:")) radioInFlight--
            }
        }

        override suspend fun facts(now: Long): ListeningFacts = call("facts") { factsValue }

        override suspend fun artist(id: String): ArtistPageResult = call("artist:$id") { pages[id] ?: ArtistPageResult(emptyMap()) }

        override suspend fun artistRadio(id: String): List<SongItem> = call("radio:$id") { radios[id].orEmpty() }

        override suspend fun songRadio(id: String): List<SongItem> = call("songradio:$id") { songRadioAnswer(id) }

        override suspend fun album(id: String): List<SongItem> = call("album:$id") { albumLists[id].orEmpty() }

        override suspend fun songDetails(id: String): SongItem? = call("details:$id") { detailSongs[id] }

        override suspend fun homeSections(): List<HomeSection> = call("home") { home }

        override suspend fun recaps(): Map<Int, List<SongItem>> = call("recaps") { recapMap }

        override suspend fun newReleases(): List<AlbumItem> = call("releases") { releaseList }

        override fun account(): String {
            if (accountThrows) throw IllegalStateException("cannot read the account")
            return accountId
        }

        override fun online(): Boolean = onlineAnswers.removeFirstOrNull() ?: !offline

        override val connections: Flow<Boolean> get() = connection
    }
}
