/*
 * MetroLoop (Metrolist fork), GPL-3.0.
 * T56: the podcast side's plain rules. Every unit is named: [Episode.lengthMs] and [Episode.positionMs] are
 * milliseconds, while [SongItem.duration] is seconds and never used here.
 */

package com.metrolist.shared.ui.metroloop.home.podcasts

import com.metrolist.shared.model.EpisodeItem
import com.metrolist.shared.model.PodcastItem
import com.metrolist.shared.model.SongItem
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.LocalDate
import kotlinx.datetime.minus
import kotlinx.datetime.plus
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class PodcastPicksTest {
    private val today = LocalDate(2026, 12, 12)

    @Test
    fun unknownLengthNeverFits() {
        val episodes =
            listOf(
                Episode(song("a"), "Sample show", lengthMs = -1_000, positionMs = 0, lastPlayed = null),
                Episode(song("b"), "Sample show", lengthMs = 0, positionMs = 0, lastPlayed = null),
            )
        assertTrue(episodes.all { it.leftMs == null })
        for (choice in TimeChoice.entries) {
            val facts = PodcastFacts(episodes, episodes, emptyList())
            assertNull(fitsIn(choice, facts, episodes), choice.name)
        }
    }

    @Test
    fun finishedEpisodesAreNotCarriedOn() {
        val finished = Episode(song("a"), "Sample show", lengthMs = 600_000, positionMs = 580_000, lastPlayed = 300)
        val kept = Episode(song("b"), "Sample show", lengthMs = 600_000, positionMs = 569_000, lastPlayed = 200)
        val carried = carryOn(PodcastFacts(listOf(finished, kept), emptyList(), emptyList()))
        assertEquals(listOf("b"), carried.map { it.song.id })
    }

    @Test
    fun carryOnIsLatestPlayedFirst() {
        val a = Episode(song("a"), "Sample show", lengthMs = 600_000, positionMs = 0, lastPlayed = 100)
        val b = Episode(song("b"), "Sample show", lengthMs = 600_000, positionMs = 0, lastPlayed = 300)
        val c = Episode(song("c"), "Sample show", lengthMs = 600_000, positionMs = 0, lastPlayed = 200)
        val carried = carryOn(PodcastFacts(listOf(a, c, b), emptyList(), emptyList()))
        assertEquals(listOf("b", "c", "a"), carried.map { it.song.id })
    }

    @Test
    fun fifteenThirtyAndHourPlus() {
        // Windows: FIFTEEN up to 20 minutes, THIRTY 15 to 44 minutes, HOUR_PLUS 40 minutes and up with no top limit.
        val expected =
            mapOf(
                14 to setOf(TimeChoice.FIFTEEN),
                15 to setOf(TimeChoice.FIFTEEN, TimeChoice.THIRTY),
                20 to setOf(TimeChoice.FIFTEEN, TimeChoice.THIRTY),
                21 to setOf(TimeChoice.THIRTY),
                39 to setOf(TimeChoice.THIRTY),
                40 to setOf(TimeChoice.THIRTY, TimeChoice.HOUR_PLUS),
                44 to setOf(TimeChoice.THIRTY, TimeChoice.HOUR_PLUS),
                45 to setOf(TimeChoice.HOUR_PLUS),
                55 to setOf(TimeChoice.HOUR_PLUS),
            )
        for ((minutes, open) in expected) {
            for (choice in TimeChoice.entries) {
                assertEquals(choice in open, fits(choice, minutes), choice.name + " for " + minutes)
            }
        }
    }

    @Test
    fun windowsUseTheSameWholeMinuteRoundingAsTheLabels() {
        val fourteenHalf = 14 * 60_000L + 30_000L
        val twentyHalf = 20 * 60_000L + 30_000L
        val thirtyNineHalf = 39 * 60_000L + 30_000L
        val fortyFourHalf = 44 * 60_000L + 30_000L
        val expected =
            mapOf(
                fourteenHalf to setOf(TimeChoice.FIFTEEN, TimeChoice.THIRTY),
                twentyHalf to setOf(TimeChoice.THIRTY),
                thirtyNineHalf to setOf(TimeChoice.THIRTY, TimeChoice.HOUR_PLUS),
                fortyFourHalf to setOf(TimeChoice.HOUR_PLUS),
            )
        for ((left, open) in expected) {
            for (choice in TimeChoice.entries) {
                assertEquals(choice in open, fitsAt(choice, left), choice.name + " for " + left + " ms")
            }
        }
    }

    @Test
    fun closestStartedEpisodeWinsInsideCarryOn() {
        val laterFar = withLeft("far", 5, lastPlayed = 200)
        val earlierClose = withLeft("close", 15, lastPlayed = 100)
        val facts = PodcastFacts(listOf(laterFar, earlierClose), emptyList(), emptyList())
        assertEquals(listOf("far", "close"), carryOn(facts).map { it.song.id })
        assertEquals("close", fitsIn(TimeChoice.FIFTEEN, facts, emptyList())?.song?.id)
    }

    @Test
    fun closestUnstartedEpisodeWinsAcrossSources() {
        val fresh = withLeft("new", 10)
        val closerSaved = withLeft("saved", 15)
        val none = PodcastFacts(emptyList(), emptyList(), emptyList())
        assertEquals(
            "saved",
            fitsIn(TimeChoice.FIFTEEN, PodcastFacts(emptyList(), listOf(closerSaved), emptyList()), listOf(fresh))?.song?.id,
        )
        val closerSuggestion = withLeft("suggested", 15)
        assertEquals(
            "suggested",
            fitsIn(TimeChoice.FIFTEEN, none, listOf(fresh), listOf(closerSuggestion))?.song?.id,
        )
        val farSaved = withLeft("far", 5)
        assertEquals(
            "suggested",
            fitsIn(
                TimeChoice.FIFTEEN,
                PodcastFacts(emptyList(), listOf(farSaved), emptyList()),
                emptyList(),
                listOf(closerSuggestion),
            )?.song?.id,
        )
    }

    @Test
    fun startedFitBeforeCloserNewOnesInsideTheWindow() {
        val started = withLeft("started", 8, lastPlayed = 100)
        val fresh = withLeft("new", 28)
        val facts = PodcastFacts(listOf(started), emptyList(), emptyList())
        // 8 minutes is below THIRTY's 15 minute floor, so the 28 minute new episode is offered instead.
        assertEquals("new", fitsIn(TimeChoice.THIRTY, facts, listOf(fresh))?.song?.id)
        assertEquals("started", fitsIn(TimeChoice.FIFTEEN, facts, listOf(fresh))?.song?.id)
    }

    @Test
    fun hourPlusTakesFortyAndUpAndPicksTheClosestToSixty() {
        assertTrue(fits(TimeChoice.HOUR_PLUS, 55))
        assertFalse(fits(TimeChoice.HOUR_PLUS, 31))
        val fortyTwo = PodcastFacts(emptyList(), listOf(withLeft("42", 42)), emptyList())
        assertEquals("42", fitsIn(TimeChoice.THIRTY, fortyTwo, emptyList())?.song?.id)
        assertEquals("42", fitsIn(TimeChoice.HOUR_PLUS, fortyTwo, emptyList())?.song?.id)
        // |70 - 60| = 10 is closer than |42 - 60| = 18.
        val both = PodcastFacts(emptyList(), listOf(withLeft("42", 42), withLeft("70", 70)), emptyList())
        assertEquals("70", fitsIn(TimeChoice.HOUR_PLUS, both, emptyList())?.song?.id)
        assertEquals("42", fitsIn(TimeChoice.THIRTY, both, emptyList())?.song?.id)
    }

    @Test
    fun startedBeatsACloserUnstartedEpisode() {
        val started = withLeft("started", 20, lastPlayed = 50)
        val fresh = withLeft("new", 30)
        val facts = PodcastFacts(listOf(started), emptyList(), emptyList())
        assertEquals("started", fitsIn(TimeChoice.THIRTY, facts, listOf(fresh))?.song?.id)
    }

    @Test
    fun tiesKeepSourceOrder() {
        val a = withLeft("a", 10)
        val b = withLeft("b", 20)
        val none = PodcastFacts(emptyList(), emptyList(), emptyList())
        // Both are 5 minutes from FIFTEEN's 15 minute target: the first in source order wins.
        assertEquals("a", fitsIn(TimeChoice.FIFTEEN, none, listOf(a, b))?.song?.id)
        assertEquals("b", fitsIn(TimeChoice.FIFTEEN, none, listOf(b, a))?.song?.id)
        // Saved before suggestions.
        assertEquals(
            "a",
            fitsIn(TimeChoice.FIFTEEN, PodcastFacts(emptyList(), listOf(a), emptyList()), emptyList(), listOf(b))?.song?.id,
        )
        // Carry on order: the latest played episode comes first.
        val later = withLeft("later", 10, lastPlayed = 200)
        val earlier = withLeft("earlier", 20, lastPlayed = 100)
        val carried = PodcastFacts(listOf(earlier, later), emptyList(), emptyList())
        assertEquals("later", fitsIn(TimeChoice.FIFTEEN, carried, emptyList())?.song?.id)
    }

    @Test
    fun nextLongerTryChoiceUsesTheSameWindows() {
        fun next(
            choice: TimeChoice,
            minutes: Int,
        ): TimeChoice? {
            val facts = PodcastFacts(listOf(withLeft("e", minutes, lastPlayed = 10)), emptyList(), emptyList())
            return tryNextChoice(choice) { fitsIn(it, facts, emptyList()) }
        }
        assertEquals(TimeChoice.THIRTY, next(TimeChoice.FIFTEEN, 42))
        assertEquals(TimeChoice.HOUR_PLUS, next(TimeChoice.FIFTEEN, 45))
        assertEquals(TimeChoice.THIRTY, next(TimeChoice.FIFTEEN, 31))
        assertEquals(TimeChoice.HOUR_PLUS, next(TimeChoice.THIRTY, 55))
        assertNull(next(TimeChoice.THIRTY, 31))
        assertNull(next(TimeChoice.HOUR_PLUS, 42))
    }

    @Test
    fun unfinishedFitsBeforeNew() {
        val unfinished = withLeft("u", 10)
        val new = withLeft("n", 5)
        val facts = PodcastFacts(listOf(unfinished), emptyList(), emptyList())
        assertEquals("u", fitsIn(TimeChoice.FIFTEEN, facts, listOf(new))?.song?.id)
    }

    @Test
    fun nothingFitsSaysSo() {
        val facts =
            PodcastFacts(
                unfinished = listOf(withLeft("u", 45)),
                saved = listOf(withLeft("s", 45)),
                shows = emptyList(),
            )
        assertNull(fitsIn(TimeChoice.FIFTEEN, facts, listOf(withLeft("n", 45))))
        assertNull(fitsIn(TimeChoice.THIRTY, facts, listOf(withLeft("n", 45))))
    }

    @Test
    fun finishedEpisodesNeverFit() {
        val finishedSaved = Episode(song("s"), "Sample show", 600_000, 590_000, lastPlayed = null)
        val finishedNew = Episode(song("n"), "Sample show", 600_000, 595_000, lastPlayed = null)
        for (choice in TimeChoice.entries) {
            assertNull(fitsIn(choice, PodcastFacts(emptyList(), listOf(finishedSaved), emptyList()), listOf(finishedNew)))
        }
    }

    @Test
    fun anEpisodeAgedOverSevenDaysIsNotNews() {
        val store =
            EpisodeStore(checked = mapOf("Sample show" to today.minus(10, DateTimeUnit.DAY)))
                .withShowPage(
                    "Sample show",
                    listOf(item("old", "21 days ago"), item("fresh", "2 days ago")),
                    today,
                )
        val groups = newEpisodes(store, today)
        assertEquals(
            setOf("fresh"),
            groups.flatMapTo(HashSet()) { group -> group.episodes.map { it.song.id } },
        )
        assertEquals(listOf(today.minus(2, DateTimeUnit.DAY)), groups.map { it.day })
    }

    @Test
    fun theThirtyDayPoolHoldsWhatAWiderWindowNeedsAndAgesAnUnreadableDayByItsFirstSight() {
        val store =
            EpisodeStore(checked = mapOf("Sample show" to today.minus(40, DateTimeUnit.DAY)))
                .withShowPage(
                    "Sample show",
                    listOf(item("old21", "21 days ago"), item("fresh", "2 days ago"), item("undated", null)),
                    today,
                )

        fun ids(groups: List<DayGroup>) = groups.flatMapTo(HashSet()) { group -> group.episodes.map { it.song.id } }
        assertEquals(setOf("fresh", "undated"), ids(newEpisodes(store, today)))
        val pool = newEpisodes(store, today, NEWS_KEEP_DAYS, splitUnreadable = true)
        assertEquals(setOf("fresh", "old21", "undated"), ids(pool))
        // Newest day first; the unreadable day last, and it knows the day it was first seen.
        assertEquals(listOf(today.minus(2, DateTimeUnit.DAY), today.minus(21, DateTimeUnit.DAY), null), pool.map { it.day })
        assertEquals(listOf(null, null, today), pool.map { it.seen })
        // The 7 day list is the same news with the window applied.
        assertEquals(setOf("fresh", "undated"), ids(newEpisodes(store, today, 7, splitUnreadable = true)))
    }

    @Test
    fun anEmptyFirstPageMarksNothingChecked() {
        val empty = EpisodeStore().withShowPage("Sample show", emptyList(), today)
        assertTrue("Sample show" !in empty.checked)
        val tomorrow = today.plus(1, DateTimeUnit.DAY)
        val later = empty.withShowPage("Sample show", (1..200).map { item("e" + it, "today") }, tomorrow)
        assertTrue(later.seen.all { it.old })
        assertTrue(newEpisodes(later, tomorrow).isEmpty())
    }

    @Test
    fun firstCheckOfAShowIsNotNews() {
        val items = (1..200).map { item("e" + it, "today") }
        val store = EpisodeStore().withShowPage("Sample show", items, today)
        assertEquals(200, store.seen.size)
        assertTrue(store.seen.all { it.old })
        assertEquals(today, store.checked["Sample show"])
        assertTrue(newEpisodes(store, today).isEmpty())
    }

    @Test
    fun aNewEpisodeStaysSevenDays() {
        val start = today.minus(9, DateTimeUnit.DAY)
        var store = EpisodeStore(checked = mapOf("Sample show" to start))
        store = store.withShowPage("Sample show", listOf(item("late", "today")), today.minus(6, DateTimeUnit.DAY))
        val firstSeen = today.minus(6, DateTimeUnit.DAY)
        assertEquals(setOf("late"), newEpisodes(store, firstSeen).flatMapTo(HashSet()) { group -> group.episodes.map { it.song.id } })
        assertEquals(1, newEpisodes(store, today).size)
        assertTrue(newEpisodes(store, today.plus(1, DateTimeUnit.DAY)).isEmpty())
    }

    @Test
    fun theWindowSettingDecidesHowOldNewsMayBe() {
        // One episode first seen 0, 2, 6, 13 and 29 days ago, all on their own day, none played.
        val ages = listOf(0, 2, 6, 13, 29)
        val store =
            EpisodeStore(
                seen =
                    ages.map { ago ->
                        val day = today.minus(ago, DateTimeUnit.DAY)
                        SeenEpisode(episode("e$ago", "Sample show"), day, day, old = false)
                    },
            )

        fun ids(window: Int) = newEpisodes(store, today, window).flatMap { group -> group.episodes.map { it.song.id } }.toSet()
        assertEquals(setOf("e0", "e2"), ids(3))
        assertEquals(setOf("e0", "e2", "e6"), ids(7))
        assertEquals(setOf("e0", "e2", "e6", "e13"), ids(14))
        assertEquals(setOf("e0", "e2", "e6", "e13", "e29"), ids(30))
        // The default is the seven days the page always had.
        assertEquals(ids(7), newEpisodes(store, today).flatMap { group -> group.episodes.map { it.song.id } }.toSet())
    }

    @Test
    fun theStoreKeepsNewsForThirtyDaysSoTheLongestWindowHasData() {
        val day = today.minus(20, DateTimeUnit.DAY)
        val kept = SeenEpisode(episode("kept", "Sample show"), day, day, old = false)
        val gone = today.minus(31, DateTimeUnit.DAY).let { SeenEpisode(episode("gone", "Sample show"), it, it, old = false) }
        val store =
            EpisodeStore(seen = listOf(kept, gone), checked = mapOf("Sample show" to today.minus(1, DateTimeUnit.DAY)))
                .withShowPage("Sample show", listOf(item("x", "today")), today)
        // The 20 day old one is still whole (its title is kept), the 31 day old one is cut down to what matching needs.
        assertEquals(
            "Episode kept",
            store.seen
                .first { it.episode.song.id == "kept" }
                .episode.song.title,
        )
        assertTrue(store.seen.first { it.episode.song.id == "gone" }.old)
        assertEquals(
            "",
            store.seen
                .first { it.episode.song.id == "gone" }
                .episode.song.title,
        )
        assertEquals(setOf("kept"), newEpisodes(store, today, 30).flatMap { group -> group.episodes.map { it.song.id } }.toSet() - "x")
    }

    @Test
    fun onlyUnplayedNewsIsKept() {
        val started = Episode(song("started"), "Sample show", 600_000, 120_000, lastPlayed = 5)
        val fresh = episode("fresh", "Sample show")
        val done = episode("done", "Sample show")
        val partial = episode("partial", "Sample show")
        val groups = listOf(DayGroup(today, listOf(started, fresh, done)), DayGroup(today.minus(1, DateTimeUnit.DAY), listOf(partial)))
        val facts = PodcastFacts(unfinished = listOf(partial), saved = emptyList(), shows = emptyList(), finished = setOf("done"))
        val kept = groups.unplayed(facts)
        // The started one (a saved position), the finished one and the one in Carry on are not new; an empty day goes.
        assertEquals(listOf(listOf("fresh")), kept.map { group -> group.episodes.map { it.song.id } })
        assertEquals(listOf(today), kept.map { it.day })
    }

    @Test
    fun showsAreNewestFirst() {
        val a = show("a", savedAt = 100)
        val b = show("b", savedAt = 200)
        val c = show("c", savedAt = 300)
        val store =
            EpisodeStore(
                seen =
                    listOf(
                        SeenEpisode(episode("a1", "a"), today.minus(2, DateTimeUnit.DAY), today.minus(2, DateTimeUnit.DAY), old = false),
                        SeenEpisode(episode("b1", "b"), today.minus(1, DateTimeUnit.DAY), today.minus(1, DateTimeUnit.DAY), old = false),
                    ),
            )
        val ordered = yourShows(PodcastFacts(emptyList(), emptyList(), listOf(c, b, a)), store)
        assertEquals(listOf("b", "a", "c"), ordered.map { it.first.id })
        assertEquals(today.minus(1, DateTimeUnit.DAY), ordered.first().second)
        assertNull(ordered.last().second)
    }

    @Test
    fun storeSurvivesSavingAndLoading() {
        val store =
            EpisodeStore(
                seen =
                    listOf(
                        SeenEpisode(
                            episode = Episode(song("e1"), "Sample show", 1_200_000, 0, 100),
                            day = today.minus(1, DateTimeUnit.DAY),
                            firstSeen = today.minus(1, DateTimeUnit.DAY),
                            old = false,
                        ),
                    ),
                checked = mapOf("Sample show" to today),
                account = "account-a",
            )
        val text = episodeStoreJson.encodeToString(store)
        assertEquals(store, episodeStoreJson.decodeFromString<EpisodeStore>(text))
    }

    @Test
    fun anEpisodeWithoutAShowIsNeverCarriedOnOrPicked() {
        val video = Episode(song("v"), null, lengthMs = 600_000, positionMs = 100_000, lastPlayed = 900)
        val episode = Episode(song("e"), "Sample show", lengthMs = 1_800_000, positionMs = 100_000, lastPlayed = 100)
        val facts = PodcastFacts(listOf(video, episode), listOf(video), emptyList())

        assertEquals(listOf("e"), carryOn(facts).map { it.song.id })
        assertEquals("e", fitsIn(TimeChoice.THIRTY, facts, listOf(video))?.song?.id)
        assertNull(fitsIn(TimeChoice.THIRTY, PodcastFacts(listOf(video), listOf(video), emptyList()), listOf(video)))
    }

    @Test
    fun anEpisodeWithoutAShowIsNotNews() {
        val store =
            EpisodeStore(
                seen =
                    listOf(
                        SeenEpisode(Episode(song("v"), null, 600_000, 0, null), today, today, old = false),
                        SeenEpisode(episode("e1", "Sample show"), today, today, old = false),
                    ),
            )
        assertEquals(
            setOf("e1"),
            newEpisodes(store, today).flatMapTo(HashSet()) { group -> group.episodes.map { it.song.id } },
        )
    }

    @Test
    fun suggestionsOnlyBelowThreeShows() {
        val store =
            EpisodeStore(
                suggestedShows = (1..9).map { show("s$it", savedAt = null) },
                suggestedEpisodes = (1..15).map { suggested("e$it") },
            )

        val noShows = podcastSuggestions(PodcastFacts(emptyList(), emptyList(), emptyList()), store)
        assertEquals(6, noShows.shows.size)
        assertEquals((1..10).map { "e$it" }, noShows.episodes.map { it.song.id })

        val twoShows = podcastSuggestions(PodcastFacts(emptyList(), emptyList(), listOf(show("s1", null), show("mine", null))), store)
        assertEquals(listOf("s2", "s3", "s4", "s5", "s6", "s7"), twoShows.shows.map { it.id })

        val threeShows =
            podcastSuggestions(
                PodcastFacts(emptyList(), emptyList(), listOf(show("a", null), show("b", null), show("c", null))),
                store,
            )
        assertTrue(threeShows.shows.isEmpty())
        assertTrue(threeShows.episodes.isEmpty())
    }

    @Test
    fun blockedHeardOrSavedSuggestionsGiveTheirPlaceToTheNext() {
        val store =
            EpisodeStore(
                suggestedShows = (1..8).map { show("s$it", savedAt = null) },
                suggestedEpisodes = (1..12).map { suggested("e$it") },
            )
        val facts =
            PodcastFacts(
                unfinished = emptyList(),
                saved = listOf(Episode(song("e2"), "Sample show", 600_000, 0, lastPlayed = null)),
                shows = emptyList(),
                finished = setOf("e3"),
            )

        val picked =
            podcastSuggestions(
                facts,
                store,
                isShowBlocked = { it.id == "s1" },
                isEpisodeBlocked = { it.song.id == "e1" },
            )

        // The blocked show and the heard episode leave before the six and ten cuts, so the next ones take their places.
        assertEquals((2..7).map { "s$it" }, picked.shows.map { it.id })
        assertEquals((4..12).map { "e$it" }, picked.episodes.map { it.song.id })
    }

    @Test
    fun howLongCandidatesAreSharedAndIncludeSuggestions() {
        val onlySuggestion = PodcastHomeState(suggestedEpisodes = listOf(suggested("s1")))
        assertEquals(listOf("s1"), timeCandidates(onlySuggestion).map { it.song.id })
        assertTrue(hasTimeOffer(onlySuggestion))
        assertFalse(hasTimeOffer(PodcastHomeState(suggestedEpisodes = listOf(Episode(song("u"), "Sample show", null, 0, null)))))
    }

    @Test
    fun hasTimeOfferNeedsAnEpisodeThatCanActuallyFit() {
        val finished = Episode(song("f"), "Sample show", lengthMs = 600_000, positionMs = 595_000, lastPlayed = 10)
        val noShow = Episode(song("v"), null, lengthMs = 600_000, positionMs = 0, lastPlayed = null)
        assertFalse(hasTimeOffer(PodcastHomeState(carryOn = listOf(finished))))
        assertFalse(hasTimeOffer(PodcastHomeState(saved = listOf(finished))))
        assertFalse(hasTimeOffer(PodcastHomeState(suggestedEpisodes = listOf(noShow))))
        val zero = Episode(song("z"), "Sample show", lengthMs = 0, positionMs = 0, lastPlayed = null)
        assertFalse(hasTimeOffer(PodcastHomeState(newEpisodes = listOf(DayGroup(today, listOf(zero))))))
        assertTrue(hasTimeOffer(PodcastHomeState(saved = listOf(withLeft("ok", 15)))))
    }

    @Test
    fun fitsInUsesSuggestedEpisodesLast() {
        val own = withLeft("own", 10)
        val suggestion = withLeft("s", 20)
        val none = PodcastFacts(emptyList(), emptyList(), emptyList())

        // Both are 5 minutes from FIFTEEN's target, so saved wins the tie over suggestions.
        assertEquals(
            "own",
            fitsIn(TimeChoice.FIFTEEN, PodcastFacts(emptyList(), listOf(own), emptyList()), emptyList(), listOf(suggestion))?.song?.id,
        )
        assertEquals("s", fitsIn(TimeChoice.FIFTEEN, none, emptyList(), listOf(suggestion))?.song?.id)
        assertNull(fitsIn(TimeChoice.HOUR_PLUS, none, emptyList(), listOf(suggestion)))

        val withoutShow = Episode(song("v"), null, 1_800_000, 0, lastPlayed = null)
        val withoutLength = Episode(song("u"), "Sample show", null, 0, lastPlayed = null)
        assertNull(fitsIn(TimeChoice.THIRTY, none, emptyList(), listOf(withoutShow)))
        assertNull(fitsIn(TimeChoice.THIRTY, none, emptyList(), listOf(withoutLength)))
    }

    private fun fits(
        choice: TimeChoice,
        minutesLeft: Int,
    ): Boolean = fitsAt(choice, minutesLeft * 60_000L)

    private fun fitsAt(
        choice: TimeChoice,
        leftMs: Long,
    ): Boolean {
        val facts = PodcastFacts(emptyList(), listOf(withLeftMs("x", leftMs)), emptyList())
        return fitsIn(choice, facts, emptyList()) != null
    }

    private fun withLeft(
        id: String,
        minutes: Int,
        lastPlayed: Long? = null,
    ): Episode = Episode(song(id), "Sample show", minutes * 60_000L + 1_000L, 1_000L, lastPlayed = lastPlayed)

    private fun withLeftMs(
        id: String,
        leftMs: Long,
    ): Episode = Episode(song(id), "Sample show", leftMs, 0, lastPlayed = null)

    private fun suggested(id: String): Episode = Episode(song(id), "Sample show", 600_000, 0, lastPlayed = null)

    private fun song(id: String) =
        SongItem(
            id = id,
            title = "Episode " + id,
            thumbnail = null,
            artists = emptyList(),
            album = null,
            duration = 1_200,
            musicVideoType = "MUSIC_VIDEO_TYPE_PODCAST_EPISODE",
            podcastId = "Sample show",
        )

    private fun episode(
        id: String,
        showId: String,
    ) = Episode(song(id), showId, 600_000, 0, lastPlayed = null)

    private fun item(
        id: String,
        date: String?,
    ) = EpisodeItem(
        id = id,
        title = "Episode " + id,
        thumbnail = null,
        publishDateText = date,
        duration = 1_200,
        podcastId = "Sample show",
    )

    private fun show(
        id: String,
        savedAt: Long?,
    ) = PodcastItem(
        id = id,
        title = "Show " + id,
        thumbnail = null,
        libraryAddedAt = savedAt,
    )
}
