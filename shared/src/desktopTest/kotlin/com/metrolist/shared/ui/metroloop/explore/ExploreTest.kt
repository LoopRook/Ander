/*
 * MetroLoop (Metrolist fork), GPL-3.0.
 * T109: which ways the Search page offers, what Three more shows, how the data is kept, and where Slate's panels stand.
 */

package com.metrolist.shared.ui.metroloop.explore

import com.metrolist.shared.model.AlbumItem
import com.metrolist.shared.model.Chip
import com.metrolist.shared.model.HomePageData
import com.metrolist.shared.model.HomeSection
import com.metrolist.shared.model.PlaylistItem
import com.metrolist.shared.model.SongItem
import com.metrolist.shared.model.YTItem
import com.metrolist.shared.model.filterPodcastChips
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class ExploreTest {
    private fun album(id: String) = AlbumItem(id = id, title = "Album $id", thumbnail = null, artists = emptyList())

    private fun song(id: String) = SongItem(id = id, title = "Song $id", thumbnail = null, artists = emptyList(), album = null)

    private fun playlist(id: String) = PlaylistItem(id = id, title = "List $id", thumbnail = null)

    private fun section(
        items: List<YTItem>,
        browseId: String? = null,
    ) = HomeSection(title = "x", items = items, browseId = browseId)

    private val fresh = listOf(section((1..6).map { album("n$it") }))
    private val charts = listOf(section((1..5).map { album("c$it") }))
    private val own = section((1..4).map { playlist("VLRDTMAK$it") })
    private val people = section((1..5).map { playlist("VLPL$it") }, browseId = "FEmusic_community_playlists")
    private val editors = section((1..7).map { playlist("VLRDCLAK$it") })

    private fun kinds(ways: List<Way>) = ways.map { it.kind }

    @Test
    fun signedInShowsAllFourWays() {
        val ways = exploreWays(listOf(own, people, editors), fresh, charts)
        assertEquals(listOf(WayKind.NEW, WayKind.CHARTS, WayKind.YOU, WayKind.PEOPLE), kinds(ways))
    }

    @Test
    fun signedOutGetsTheEditorsPlaylistsInstead() {
        val ways = exploreWays(listOf(editors), fresh, charts)
        assertEquals(listOf(WayKind.NEW, WayKind.CHARTS, WayKind.PICKED), kinds(ways))
    }

    @Test
    fun aWayWithTooLittleIsLeftOut() {
        val ways = exploreWays(listOf(section((1..3).map { playlist("RDTMAK$it") })), fresh, emptyList())
        assertEquals(listOf(WayKind.NEW), kinds(ways))
    }

    @Test
    fun theChartKeepsItsRankAndNothingStandsTwice() {
        val shared = album("c1")
        val ways = exploreWays(emptyList(), listOf(section(listOf(shared) + (1..4).map { album("n$it") })), charts)
        assertEquals(
            "c1",
            ways
                .first { it.kind == WayKind.CHARTS }
                .items
                .first()
                .id,
        )
        assertFalse(ways.first { it.kind == WayKind.NEW }.items.any { it.id == "c1" })
    }

    @Test
    fun withoutAnAlbumChartTheSongsCount() {
        val ways = exploreWays(emptyList(), emptyList(), listOf(section((1..5).map { song("s$it") })))
        assertEquals(listOf("s1", "s2", "s3", "s4", "s5"), ways.single().items.map { it.id })
    }

    @Test
    fun threeMoreGoesRoundAndNeverRepeatsACoverAtOnce() {
        val items = (0..4).toList()
        assertEquals(listOf(1, 2, 3), threeOf(items, 0, skipLead = true))
        assertEquals(listOf(4, 0, 1), threeOf(items, 1, skipLead = true))
        assertEquals(listOf(0, 1, 2), threeOf(items, 0, skipLead = false))
        (0..20).forEach { assertEquals(3, threeOf(items, it, skipLead = true).toSet().size) }
    }

    private inner class Source : ExploreSource {
        var owner = "a"
        var asked = 0
        var moodsAsked = 0
        var fail = false
        var whileMood: suspend () -> Unit = {}
        var cancelOnce = false
        var duringHome: () -> Unit = {}

        override suspend fun home(params: String?): HomePageData {
            if (params != null) {
                moodsAsked++
                whileMood()
                if (fail) error("down")
                return HomePageData(sections = listOf(section((1..3).map { playlist("m$it") })))
            }
            asked++
            if (cancelOnce) {
                cancelOnce = false
                throw CancellationException("the session changed")
            }
            if (fail) error("down")
            duringHome()
            return HomePageData(
                chips =
                    listOf(
                        Chip("Podcasts", "p", "FEmusic_podcasts"),
                        Chip("Relax", "r"),
                        Chip("Sleep", "s", "FEmusic_home"),
                        // YouTube can send one name twice, and categories that live on pages of their own.
                        Chip("Relax", "r2"),
                        Chip("Jazz", "j", "FEmusic_moods_and_genres_category"),
                    ),
                sections = firstSections,
                continuation = "0".takeIf { later.isNotEmpty() },
            )
        }

        /** Home's later pages, in order. With none, Home is one page. */
        var later: List<List<HomeSection>> = emptyList()
        var firstSections = listOf(own)
        var onLater: () -> Unit = {}
        var chartsDown = false
        var laterDown = false

        override suspend fun moreHome(
            first: HomePageData,
            token: String,
        ): Pair<List<HomeSection>, String?> {
            // The later pages are asked for at once; their answers come after the first ones.
            delay(1)
            onLater()
            if (laterDown) error("down")
            val at = token.toInt()
            return later[at] to (at + 1).takeIf { it < later.size }?.toString()
        }

        override suspend fun browse(browseId: String): List<HomeSection> {
            if (fail) error("down")
            if (browseId == CHARTS && chartsDown) error("down")
            return if (browseId == CHARTS) charts else fresh
        }

        override fun owner() = owner

        override fun online() = true
    }

    @Test
    fun aFreshPageIsNotReadAgainUntilItIsOldOrTheAccountChanges() =
        runTest {
            val source = Source()
            var now = 0L
            val explore = Explore(source) { now }
            explore.refresh()
            explore.refresh()
            assertEquals(1, source.asked)
            assertEquals(
                listOf("Relax", "Sleep"),
                explore.state.value.moods
                    .map { it.title },
            )
            now = 31 * 60_000L
            explore.refresh()
            assertEquals(2, source.asked)
            source.owner = "b"
            explore.refresh()
            assertEquals(3, source.asked)
        }

    @Test
    fun aMissingLaterPageIsAskedForAgainAndNeverTakesAWayAway() =
        runTest {
            val source = Source().apply { later = listOf(listOf(section((1..4).map { playlist("RDCLAKp$it") }))) }
            val explore = Explore(source) { 0L }
            explore.refresh()
            val whole = explore.state.value.ways
            assertTrue(WayKind.PICKED in kinds(whole))
            source.laterDown = true
            explore.refresh(force = true)
            assertEquals(whole, explore.state.value.ways)
            // not fresh: the next opening asks again
            explore.refresh()
            assertEquals(3, source.asked)
            source.laterDown = false
            explore.refresh()
            assertEquals(4, source.asked)
            explore.refresh()
            assertEquals(4, source.asked)
        }

    @Test
    fun theMoodsLendTheirPlaylistsWhenHomeHasTooFewOfTheEditors() {
        val ways = exploreWays(listOf(own), listOf(section((1..4).map { album("n$it") })), emptyList())
        val picks =
            mapOf(
                "Relax" to answer("r1", "r2", "r3", "r4"),
                "Sleep" to answer("r1", "s2", "s3"),
                "Gone" to MoodPicks(listOf(playlist("g1"), playlist("g2")), failed = true),
            )
        val picked = checkNotNull(pickedFromMoods(ways, picks))
        assertEquals(WayKind.PICKED, picked.kind)
        // r1 and s2 lead the two cards, and a failed answer lends nothing
        assertEquals(setOf("r2", "r3", "r4", "s3"), picked.items.map { it.id }.toSet())
        assertEquals(null, pickedFromMoods(ways, mapOf("Relax" to answer("r1", "r2"))))
    }

    @Test
    fun aReadingThatMissedAPageNeverSwapsARowForPicked() =
        runTest {
            val source = Source().apply { firstSections = listOf(own, people) }
            val explore = Explore(source) { 0L }
            explore.refresh()
            val whole = explore.state.value.ways
            assertTrue(WayKind.PEOPLE in kinds(whole))
            source.firstSections = listOf(own)
            source.later = listOf(listOf(people))
            source.laterDown = true
            explore.refresh(force = true)
            assertEquals(whole, explore.state.value.ways)
        }

    @Test
    fun theWheelGoesToTheNextMoodWhenItsMoodIsHidden() {
        val all = listOf("A", "B", "C", "D").map { Chip(it, it) }
        assertEquals("C", shownMood(all, all - all[1], "B"))
        assertEquals("C", shownMood(all, listOf(all[0], all[2]), "D"))
        assertEquals("A", shownMood(all, all, "A"))
    }

    @Test
    fun aMoodWithoutAPlaylistHasNoCard() {
        val moods = listOf(Chip("Relax", "r"), Chip("Commute", "c"), Chip("Sleep", "s"), Chip("Focus", "f"))
        val picks =
            mapOf(
                "Relax" to answer("a"),
                "Commute" to MoodPicks(emptyList(), failed = false),
                "Sleep" to MoodPicks(emptyList(), failed = true),
            )
        // a failed one is tried again, and one not read yet may still have some
        assertEquals(listOf("Relax", "Sleep", "Focus"), moodsWithPlaylists(moods, picks).map { it.title })
    }

    @Test
    fun aFailureSaysSoAndALaterOneKeepsWhatIsShown() =
        runTest {
            val source = Source().apply { fail = true }
            val explore = Explore(source) { 0L }
            explore.refresh()
            assertTrue(explore.state.value.failed)
            assertFalse(explore.state.value.loading)
            source.fail = false
            explore.refresh()
            assertFalse(explore.state.value.failed)
            val ways = explore.state.value.ways
            source.fail = true
            explore.refresh(force = true)
            assertEquals(ways, explore.state.value.ways)
            assertFalse(explore.state.value.failed)
        }

    @Test
    fun aSessionChangeWhileLoadingIsAskedOnceMore() =
        runTest {
            val source = Source().apply { cancelOnce = true }
            val explore = Explore(source) { 0L }
            explore.refresh()
            assertEquals(2, source.asked)
            assertEquals(2, explore.state.value.moods.size)
        }

    @Test
    fun anotherAccountsAnswerIsDropped() =
        runTest {
            val source = Source()
            source.duringHome = { source.owner = "b" }
            val explore = Explore(source) { 0L }
            explore.refresh()
            assertTrue(
                explore.state.value.ways
                    .isEmpty(),
            )
        }

    /** What the page showed each time a later page of Home came in, and at the end. */
    private suspend fun shownWhileReading(source: Source): List<ExploreState> {
        val explore = Explore(source) { 0L }
        val shown = mutableListOf<ExploreState>()
        source.onLater = { shown += explore.state.value }
        explore.refresh()
        return shown + explore.state.value
    }

    @Test
    fun theFirstAnswersShowBeforeHomesLaterPagesAreRead() =
        runTest {
            val shown = shownWhileReading(Source().apply { later = listOf(listOf(people), listOf(editors)) })
            assertEquals(listOf(WayKind.NEW, WayKind.CHARTS, WayKind.YOU), kinds(shown.first().ways))
            // The moods stand under the ways, so they wait while a way may still come.
            assertTrue(shown.first().moods.isEmpty())
            assertEquals(listOf(WayKind.NEW, WayKind.CHARTS, WayKind.YOU, WayKind.PEOPLE), kinds(shown.last().ways))
            assertEquals(2, shown.last().moods.size)
        }

    @Test
    fun nothingThatIsShownMovesWhenTheRestArrives() =
        runTest {
            val pages = listOf(own, people, editors)
            for (first in pages + listOf(section(emptyList()))) {
                for (rest in listOf(pages, pages.reversed(), listOf(editors), listOf(people), listOf(own))) {
                    val source =
                        Source().apply {
                            firstSections = listOf(first)
                            later = rest.map { listOf(it) }
                        }
                    val shown = shownWhileReading(source)
                    val end = shown.last()
                    shown.forEach { early ->
                        assertEquals(kinds(early.ways), kinds(end.ways).take(early.ways.size))
                        early.ways.zip(end.ways).forEach { (a, b) -> assertEquals(a.items, b.items.take(a.items.size)) }
                        if (early.moods.isNotEmpty()) assertEquals(early.ways.size, end.ways.size)
                    }
                    // Reading in two steps ends where reading it all at once does.
                    assertEquals(exploreWays(listOf(first) + rest, fresh, charts), end.ways)
                }
            }
        }

    @Test
    fun aMissingChartHoldsTheFirstAnswersBack() =
        runTest {
            val source =
                Source().apply {
                    later = listOf(listOf(people))
                    chartsDown = true
                }
            val shown = shownWhileReading(source)
            assertTrue(shown.first().ways.isEmpty())
            assertEquals(listOf(WayKind.NEW, WayKind.YOU, WayKind.PEOPLE), kinds(shown.last().ways))
        }

    @Test
    fun aReadingOverAnOldPageNeverShrinksIt() =
        runTest {
            val source = Source().apply { later = listOf(listOf(people)) }
            val explore = Explore(source) { 0L }
            explore.refresh()
            var during = 0
            source.onLater = {
                during =
                    explore.state.value.ways.size
            }
            explore.refresh(force = true)
            assertEquals(4, during)
        }

    @Test
    fun anotherAccountTakesTheFirstAnswersAwayAgain() =
        runTest {
            val source = Source().apply { later = listOf(listOf(people)) }
            source.onLater = { source.owner = "b" }
            val explore = Explore(source) { 0L }
            explore.refresh()
            assertEquals(ExploreState(), explore.state.value)
        }

    private fun leads(
        picks: Map<String, MoodPicks>,
        blocked: String? = null,
    ) = picks.allowed { items -> items.filterNot { it.id == blocked } }.mapValues {
        it.value.items
            .firstOrNull()
            ?.id
    }

    private fun answer(vararg ids: String) = MoodPicks(ids.map { playlist(it) }, failed = false)

    @Test
    fun everyMoodShowsAPlaylistOfItsOwnWhileThereIsOne() {
        val picks = mapOf("Relax" to answer("a", "b", "c"), "Sleep" to answer("VLa", "b", "c"), "Focus" to answer("a", "VLb", "c"))
        assertEquals(mapOf("Relax" to "a", "Sleep" to "b", "Focus" to "c"), leads(picks))
        // Nothing is lost, the rest keeps its order, and the fourth has none of its own left.
        val more = picks + ("Party" to answer("b", "a")) + ("Sad" to answer())
        val shown = more.allowed { it }
        assertEquals(listOf("c", "a", "VLb"), shown.getValue("Focus").items.map { it.id })
        assertEquals(listOf("b", "a"), shown.getValue("Party").items.map { it.id })
        assertEquals(emptyList(), shown.getValue("Sad").items)
    }

    @Test
    fun aMoodReadLaterNeverChangesACardThatIsThere() {
        val answers = listOf("Relax" to answer("a", "b"), "Sleep" to answer("a", "b", "c"), "Focus" to answer("b", "a", "d"))
        val seen = mutableMapOf<String, String?>()
        var picks = emptyMap<String, MoodPicks>()
        for (next in answers) {
            picks = picks + next
            val now = leads(picks)
            seen.forEach { (mood, lead) -> assertEquals(lead, now[mood]) }
            seen.putAll(now)
        }
        // Read again with the same answer, in another order.
        for (next in answers.reversed()) picks = picks + next
        assertEquals(seen, leads(picks).toMap())
    }

    @Test
    fun aMoodThatFailedFirstTakesNoCardFromOneReadBeforeItsRetry() =
        runTest {
            val source = Source().apply { firstSections = listOf(own, people) }
            val explore = Explore(source) { 0L }
            explore.refresh()
            val (relax, sleep) = explore.state.value.moods
            source.fail = true
            explore.loadMood(relax)
            source.fail = false
            explore.loadMood(sleep)
            val before = leads(explore.moodPicks.value).getValue(sleep.title)
            explore.loadMood(relax)
            val after = leads(explore.moodPicks.value)
            assertEquals(before, after[sleep.title])
            assertTrue(after[relax.title] != null && after[relax.title] != before)
        }

    @Test
    fun aBlockedPlaylistTakesNoMoodsPlace() {
        val picks = mapOf("Relax" to answer("a", "b", "c"), "Sleep" to answer("a", "b", "c"))
        assertEquals(mapOf("Relax" to "b", "Sleep" to "c"), leads(picks, blocked = "a"))
    }

    @Test
    fun aMoodIsReadOnceAndAFailedOneAgain() =
        runTest {
            val source = Source().apply { firstSections = listOf(own, people) }
            val explore = Explore(source) { 0L }
            explore.refresh()
            val relax =
                explore.state.value.moods
                    .first()
            source.fail = true
            explore.loadMood(relax)
            assertTrue(
                explore.moodPicks.value
                    .getValue("Relax")
                    .failed,
            )
            source.fail = false
            explore.loadMood(relax)
            explore.loadMood(relax)
            assertEquals(2, source.moodsAsked)
            assertEquals(
                3,
                explore.moodPicks.value
                    .getValue("Relax")
                    .items.size,
            )
        }

    @Test
    fun aMoodIsReadAgainOnceItIsOldAndAFailureKeepsItsCovers() =
        runTest {
            val source = Source().apply { firstSections = listOf(own, people) }
            var now = 0L
            val explore = Explore(source) { now }
            explore.refresh()
            val relax =
                explore.state.value.moods
                    .first()
            explore.loadMood(relax)
            now = 31 * 60_000L
            source.fail = true
            explore.loadMood(relax)
            assertEquals(2, source.moodsAsked)
            assertEquals(
                3,
                explore.moodPicks.value
                    .getValue("Relax")
                    .items.size,
            )
        }

    @Test
    fun aMoodAskedForTwiceAtOnceIsReadOnce() =
        runTest {
            val source =
                Source().apply {
                    firstSections = listOf(own, people)
                    whileMood = { delay(100) }
                }
            val explore = Explore(source) { 0L }
            explore.refresh()
            val relax =
                explore.state.value.moods
                    .first()
            launch { explore.loadMood(relax) }
            launch { explore.loadMood(relax) }
            testScheduler.advanceUntilIdle()
            assertEquals(1, source.moodsAsked)
        }

    @Test
    fun theMoodsAreReadAheadAndStopAtAFailure() =
        runTest {
            val source = Source().apply { firstSections = listOf(own, people) }
            val explore = Explore(source) { 0L }
            explore.refresh()
            explore.loadMoodsAhead("Sleep")
            assertEquals(
                listOf("Sleep", "Relax"),
                explore.moodPicks.value.keys
                    .toList(),
            )
            explore.loadMoodsAhead("Relax")
            assertEquals(2, source.moodsAsked)

            val down = Source().apply { firstSections = listOf(own, people) }
            val other = Explore(down) { 0L }
            other.refresh()
            down.fail = true
            other.loadMoodsAhead(null)
            assertEquals(1, down.moodsAsked)
        }

    @Test
    fun aFailureEndsReadingAheadEvenWhereOldCoversAreKept() =
        runTest {
            val source = Source()
            var now = 0L
            val explore = Explore(source) { now }
            explore.refresh()
            explore.loadMoodsAhead(null)
            now = 31 * 60_000L
            source.fail = true
            explore.loadMoodsAhead(null)
            assertEquals(3, source.moodsAsked)
        }

    @Test
    fun aMoodBeingTriedAgainDoesNotEndReadingAhead() =
        runTest {
            val source = Source().apply { firstSections = listOf(own, people) }
            val explore = Explore(source) { 0L }
            explore.refresh()
            val relax =
                explore.state.value.moods
                    .first()
            source.fail = true
            explore.loadMood(relax)
            source.fail = false
            source.whileMood = { delay(100) }
            launch { explore.loadMood(relax) }
            testScheduler.runCurrent()
            explore.loadMoodsAhead("Relax")
            assertFalse(
                explore.moodPicks.value
                    .getValue("Sleep")
                    .failed,
            )
        }

    @Test
    fun anotherAccountsMoodIsNotReadForThisOne() =
        runTest {
            val source = Source().apply { firstSections = listOf(own, people) }
            val explore = Explore(source) { 0L }
            explore.refresh()
            val relax =
                explore.state.value.moods
                    .first()
            source.owner = "b"
            explore.loadMood(relax)
            assertEquals(0, source.moodsAsked)
            assertTrue(explore.moodPicks.value.isEmpty())
        }

    @Test
    fun whatIsBlockedLaterGoesAndAWayLeftWithTooLittleGoesToo() {
        val releases = Way(WayKind.NEW, (1..5).map { album("n$it") })
        val state = ExploreState(ways = listOf(releases, Way(WayKind.YOU, (1..4).map { playlist("p$it") })))
        val shown = state.allowed { items -> items.filterNot { it.id == "n1" || it.id == "p1" } }
        assertEquals(listOf(WayKind.NEW), shown.ways.map { it.kind })
        assertEquals(
            listOf("n2", "n3", "n4", "n5"),
            shown.ways
                .single()
                .items
                .map { it.id },
        )
    }

    @Test
    fun podcastsIsNoMoodInAnyLanguage() {
        // As YouTube sent them on 2026-12-19: both are filters of Home itself, and only the choice tells them apart.
        val podcasts = "ggNCSgQIDBADSgQIBxABSgQIBRABSgQIChABSgQIDRABSgQIDhABSgQICRABSgQICBABSgQIBBABSgQIBhABSgQIAxAB"
        val relax = "ggNCSgQIDBABSgQIBxADSgQIBRABSgQIChABSgQIDRABSgQIDhABSgQICRABSgQICBABSgQIBBABSgQIBhABSgQIAxAB"
        val chips = listOf(Chip("Podcast-uri", podcasts, "FEmusic_home"), Chip("Relaxare", relax, "FEmusic_home"), Chip("Odd", "!"))
        assertEquals(listOf("Relaxare", "Odd"), homeMoods(chips).map { it.title })
        assertEquals(listOf("Relaxare", "Odd"), chips.filterPodcastChips(hidePodcasts = true).map { it.title })
    }

    @Test
    fun aSlateNameStaysClearOfThePanelLyingOverIt() {
        listOf<(Float) -> Float>({ it }, { it * 2f }).forEach { text ->
            (1..4).forEach { count ->
                val spots = slateSpots(count, null, text = text)
                spots.forEach { under ->
                    val nameTop = under.y + 15f
                    val nameBottom = nameTop + text(under.title) * 2
                    val nameEnd = under.x + under.inset + minOf(under.name, under.width - under.inset - 8f)
                    val over = spots.filter { it.z > under.z && it.x > under.x && it.y < nameBottom && it.y + it.height > nameTop }
                    over.forEach {
                        assertTrue(nameEnd <= it.x, "$count: $under runs under $it")
                    }
                }
            }
        }
    }

    @Test
    fun slatePanelsStayOnThePage() {
        listOf<(Float) -> Float>({ it }, { it * 2f }).forEach { text ->
            (1..4).forEach { count ->
                (listOf(null) + (0 until count)).forEach { open ->
                    val spots = slateSpots(count, open, text = text)
                    assertEquals(count, spots.size)
                    spots.forEach {
                        assertTrue(it.x >= 0f && it.x + it.width <= 392f, "$count $open $it")
                        assertTrue(it.y >= 0f, "$count $open $it")
                    }
                    if (open != null) {
                        val end = spots[open].y + spots[open].height
                        assertTrue(spots.filterIndexed { i, _ -> i != open }.all { it.y >= end }, "$count $open")
                    }
                }
            }
        }
    }

    @Test
    fun slateMatchesTheApprovedScene() {
        val spots = slateSpots(4, null) { it }
        // The mockup's own left, top, width and height.
        val scene =
            listOf(
                listOf(16f, 0f, 238f, 246f),
                listOf(236f, 34f, 142f, 196f),
                listOf(14f, 262f, 172f, 142f),
                listOf(174f, 232f, 206f, 150f),
            )
        assertEquals(scene, spots.map { listOf(it.x, it.y, it.width, it.height) })
    }
}
