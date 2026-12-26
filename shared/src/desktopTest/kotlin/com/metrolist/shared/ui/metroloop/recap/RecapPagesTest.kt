// MetroLoop (Metrolist fork), GPL-3.0.
package com.metrolist.shared.ui.metroloop.recap

import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.InternalComposeUiApi
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.toComposeImageBitmap
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.PointerType
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.unit.dp
import com.metrolist.shared.model.ArtistTiny
import com.metrolist.shared.model.SongItem
import com.metrolist.shared.settings.HomeStyle
import com.metrolist.shared.settings.Settings
import com.metrolist.shared.ui.metroloop.home.HomeLookInput
import com.metrolist.shared.ui.metroloop.home.resolveHomeLook
import com.metrolist.shared.ui.wrapped.ListeningAgeData
import com.russhwolf.settings.MapSettings
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlinx.datetime.LocalDate
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.minutes

private const val FRAME_MS = 20L
private const val BAR_FRAMES = 90
private val playing = SongItem("s1", "Glass Weather", null, listOf(ArtistTiny(null, "Kestrel Bloom")), null)

/** The pages follow the story: it can have fewer chapters, and one can come or go while it is open. */
@OptIn(ExperimentalComposeUiApi::class, InternalComposeUiApi::class, ExperimentalCoroutinesApi::class)
class RecapPagesTest {
    private val all = RecapChapter.entries.toList()
    private val withoutAge = all - RecapChapter.LISTENING_AGE
    private lateinit var pager: PagerState
    private var story by mutableStateOf(story(all))
    private val shared = mutableListOf<ImageBitmap>()
    private var sheet: CompletableDeferred<Boolean>? = null
    private var covered by mutableStateOf(false)
    private var nowPlaying by mutableStateOf<RecapNowPlaying?>(null)

    /** T148: the pages the story said it was on its way to, and whether it had its time. */
    private val turns = mutableListOf<Int>()
    private val earlyTurns = mutableListOf<Int>()
    private var ended = false
    private var again = 0
    private var screenReader by mutableStateOf(false)
    private var animated = false

    /** Whether a drawn frame takes its time on the clock too. */
    private var ownClock = false

    /** The phone's share sheet: takes the picture, and stays open as long as [sheet] is not done. */
    private suspend fun share(image: ImageBitmap): Boolean {
        shared += image
        return sheet?.await() ?: true
    }

    private val handlerBefore = Thread.getDefaultUncaughtExceptionHandler()

    /** A crash while drawing stops the pages without failing the test by itself: Compose hands it to this handler. */
    @Volatile
    private var crash: Throwable? = null

    @BeforeTest
    fun setUp() {
        Settings.replaceSharedForTest(Settings(MapSettings()))
        Thread.setDefaultUncaughtExceptionHandler { _, error -> crash = crash ?: error }
        // A cover that is slow to load shows a placeholder, which moves on the main thread. A test has none of its own.
        Dispatchers.setMain(Dispatchers.Unconfined)
    }

    @AfterTest
    fun tearDown() {
        Dispatchers.resetMain()
        Thread.setDefaultUncaughtExceptionHandler(handlerBefore)
        Settings.replaceSharedForTest(null)
    }

    private fun story(chapters: List<RecapChapter>): RecapStory {
        val age = ListeningAgeData(31, 2013, 2010).takeIf { RecapChapter.LISTENING_AGE in chapters }
        // Pictures that are not there: every page draws without them too.
        return RecapStory(fullRecapYear(), recapRange(LocalDate(2026, 12, 22)), age, recapNightOwl(), chapters)
    }

    private inner class Page(
        private val scene: ImageComposeScene,
    ) {
        private var nowMs = 0L

        suspend fun run(millis: Long) =
            repeat((millis / FRAME_MS).toInt()) {
                nowMs += FRAME_MS
                // Freed right away: a test draws thousands of frames, and the garbage collector does not see their size.
                scene.render(nowMs * 1_000_000).close()
                delay(if (ownClock) FRAME_MS else 1)
                crash?.let { throw AssertionError("The pages crashed", it) }
            }

        suspend fun tapForward() = tap(Offset(380f, 812f))

        suspend fun tapShare() = tap(Offset(345f, 82f))

        /** The last page's own button, beside Save as playlist, on both looks. */
        suspend fun tapSharePill() = tap(Offset(310f, 745f))

        /** The end of the line that names the playing song; without the line this is a tap that goes on. */
        suspend fun tapLine() = tap(Offset(350f, 780f))

        suspend fun tap(at: Offset) {
            scene.sendPointerEvent(PointerEventType.Press, at, timeMillis = nowMs, type = PointerType.Touch)
            run(FRAME_MS)
            scene.sendPointerEvent(PointerEventType.Release, at, timeMillis = nowMs, type = PointerType.Touch)
            run(800)
        }

        /** Everything a screen reader finds. */
        fun nodes(): List<SemanticsNode> {
            fun SemanticsNode.all(): List<SemanticsNode> = listOf(this) + children.flatMap { it.all() }
            return scene.semanticsOwners.flatMap { it.rootSemanticsNode.all() }
        }

        fun picture() = scene.render(nowMs * 1_000_000).use { it.toComposeImageBitmap().toPixelMap() }

        fun reads(text: String): Boolean =
            nodes().any { node ->
                node.config.getOrNull(SemanticsProperties.Text)?.any { it.text == text } == true ||
                    node.config.getOrNull(SemanticsProperties.ContentDescription)?.contains(text) == true
            }

        suspend fun finger(
            type: PointerEventType,
            x: Float,
        ) {
            scene.sendPointerEvent(type, Offset(x, 400f), timeMillis = nowMs, type = PointerType.Touch)
            run(FRAME_MS)
        }

        suspend fun goTo(chapter: RecapChapter) {
            pager.requestScrollToPage(story.chapters.indexOf(chapter))
            run(200)
            on(chapter)
        }

        fun on(chapter: RecapChapter) {
            assertEquals(story.chapters.size, pager.pageCount)
            assertEquals(chapter, story.chapters[pager.currentPage])
            assertEquals(chapter, story.chapters[pager.settledPage])
        }
    }

    /** On both looks, with and without animations. */
    private fun open(
        chapters: List<RecapChapter>,
        clock: (suspend CoroutineScope.() -> Unit) -> Unit = { runBlocking { it() } },
        test: suspend Page.() -> Unit,
    ) {
        for (style in listOf(HomeStyle.HOME_A, HomeStyle.HOME_B)) {
            for (animationsOn in listOf(true, false)) {
                story = story(chapters)
                turns.clear()
                earlyTurns.clear()
                animated = animationsOn
                val look = resolveHomeLook(HomeLookInput(style = style, cover = Color(0xFF9FA8B8)))
                clock {
                    val scene =
                        ImageComposeScene(392, 820, coroutineContext = coroutineContext) {
                            val shown = story
                            val count = remember { mutableIntStateOf(shown.chapters.size) }
                            pager = rememberPagerState { count.intValue }
                            // As the soundtrack does around the real pages.
                            LaunchedEffect(pager.settledPage) {}
                            MaterialTheme {
                                RecapPages(
                                    story = shown,
                                    look = look,
                                    pager = pager,
                                    pageCount = count,
                                    music = null,
                                    animationsOn = animationsOn,
                                    bottomPadding = 0.dp,
                                    covered = covered,
                                    leadPlaying = false,
                                    playLead = {},
                                    save = {},
                                    saveState = RecapSave.READY,
                                    onBack = {},
                                    shareImage = ::share,
                                    nowPlaying = nowPlaying,
                                    onTurn = { page, early ->
                                        if (early) earlyTurns += page
                                        if (turns.lastOrNull() != page) turns += page
                                    },
                                    screenReader = screenReader,
                                    onEnded = { ended = it },
                                    watchAgain = { again++ },
                                )
                            }
                        }
                    try {
                        Page(scene).run {
                            run(200)
                            test()
                        }
                    } finally {
                        scene.close()
                    }
                }
            }
        }
    }

    @Test
    fun aStoryWithAChapterMissingOpensAndPagesToTheEnd() =
        open(withoutAge) {
            for (chapter in withoutAge) {
                on(chapter)
                tapForward()
            }
            on(RecapChapter.SUMMARY)
        }

    @Test
    fun theListeningAgeCanComeWhileTheOpeningShows() =
        open(withoutAge) {
            story = story(all)
            run(200)
            for (chapter in all) {
                on(chapter)
                tapForward()
            }
            on(RecapChapter.SUMMARY)
        }

    @Test
    fun aChapterThatComesBeforeTheOneShownKeepsItsPlace() =
        open(withoutAge) {
            goTo(RecapChapter.SUMMARY)
            story = story(all)
            run(200)
            on(RecapChapter.SUMMARY)
        }

    @Test
    fun aChapterCanGoWhileTheLastPageShows() =
        open(all) {
            goTo(RecapChapter.SUMMARY)
            story = story(withoutAge)
            run(200)
            on(RecapChapter.SUMMARY)
        }

    @Test
    fun aStoryThatShrinksBelowTheShownPageGoesToItsEnd() =
        open(all) {
            goTo(RecapChapter.LISTENING_AGE)
            story = story(listOf(RecapChapter.COVER, RecapChapter.TIME, RecapChapter.SUMMARY))
            run(200)
            on(RecapChapter.SUMMARY)
            story = story(all)
            run(200)
            on(RecapChapter.SUMMARY)
        }

    @Test
    fun aShortTimeWithNoWholeMinuteADayDraws() =
        open(listOf(RecapChapter.TIME, RecapChapter.SUMMARY)) {
            assertEquals(0L, story.minutesADay)
            on(RecapChapter.TIME)
        }

    @Test
    fun theStoryCanChangeWhileThePagesMove() =
        open(withoutAge) {
            goTo(RecapChapter.ALBUMS)
            run(11_900)
            story = story(all)
            run(FRAME_MS)
            story = story(withoutAge)
            run(FRAME_MS)
            story = story(all)
            run(1_000)
            assertEquals(all.size, pager.pageCount)
        }

    @Test
    fun everyPageIsSharedAsAStoryPicture() =
        open(all) {
            shared.clear()
            for (chapter in all) {
                goTo(chapter)
                // T148: the last page's header has Watch again, so its own button shares it.
                if (chapter == all.last()) tapSharePill() else tapShare()
                on(chapter)
                val image = shared.single()
                assertEquals(1080 to 1920, image.width to image.height)
                val pixels = image.toPixelMap()
                val colors = (0 until 1920 step 12).flatMap { y -> (0 until 1080 step 12).map { x -> pixels[x, y] } }.toSet()
                assertTrue(colors.size > 20, "$chapter: the picture has only ${colors.size} colors")
                shared.clear()
            }
        }

    /** T148: in the place where the other pages have Share. */
    @Test
    fun watchAgainGoesBackToTheFirstPage() =
        open(all) {
            shared.clear()
            again = 0
            goTo(RecapChapter.TIME)
            tapShare()
            assertEquals(0, again)
            assertEquals(1, shared.size)
            goTo(RecapChapter.SUMMARY)
            assertTrue(reads("Watch again"))
            turns.clear()
            tapShare()
            assertEquals(1, again)
            assertEquals(0, turns.first(), "the music hears of it at once")
            on(RecapChapter.COVER)
            assertFalse(reads("Watch again"))
            assertEquals(1, shared.size)
            // The story runs again from there.
            if (animated) {
                run(8_500)
                on(all[1])
            }
        }

    @Test
    fun theLastPagesOwnButtonSharesTheSamePicture() =
        open(all) {
            shared.clear()
            goTo(RecapChapter.SUMMARY)
            tapSharePill()
            val image = shared.single()
            assertEquals(1080 to 1920, image.width to image.height)
        }

    @Test
    fun aTapOnTheLineOpensTheMenuAndTurnsNoPage() =
        open(all) {
            var opened = 0
            goTo(RecapChapter.TRACKS)
            nowPlaying = RecapNowPlaying(playing) { opened++ }
            run(400)
            tapLine()
            assertEquals(1, opened)
            on(RecapChapter.TRACKS)
            // Just beside it, at its corner, and under it.
            for (at in listOf(Offset(387f, 780f), Offset(384f, 808f), Offset(350f, 816f), Offset(350f, 749f))) {
                tap(at)
                assertEquals(1, opened)
                on(RecapChapter.TRACKS)
            }
            nowPlaying = null
            run(400)
            tapLine()
            assertEquals(1, opened)
            on(all[all.indexOf(RecapChapter.TRACKS) + 1])
        }

    @Test
    fun thePagesWaitWhileTheSongsMenuIsOpen() =
        open(all) {
            goTo(RecapChapter.TRACKS)
            nowPlaying = RecapNowPlaying(playing) {}
            covered = true
            run(13_000)
            on(RecapChapter.TRACKS)
            covered = false
            nowPlaying = null
        }

    @Test
    fun aPictureToShareHasNoLine() =
        open(all) {
            shared.clear()
            goTo(RecapChapter.TRACKS)
            tapShare()
            nowPlaying = RecapNowPlaying(playing) {}
            run(400)
            tapShare()
            nowPlaying = null
            val (without, with) = shared.map { it.toPixelMap() }
            for (y in 0 until 1920 step 6) for (x in 0 until 1080 step 6) assertEquals(without[x, y], with[x, y], "at $x, $y")
        }

    @Test
    fun thePagesWaitWhileOneIsShared() =
        open(all) {
            shared.clear()
            sheet = CompletableDeferred()
            goTo(RecapChapter.TRACKS)
            tapShare()
            run(13_000)
            on(RecapChapter.TRACKS)
            assertEquals(1, shared.size)
            sheet?.complete(true)
            sheet = null
        }

    // ---- T148 ----

    @Test
    fun aPageStaysAsLongAsItsContentNeeds() =
        open(listOf(RecapChapter.TIME, RecapChapter.TRACKS, RecapChapter.SUMMARY)) {
            if (!animated) return@open
            run(7_000)
            on(RecapChapter.TIME)
            run(2_200)
            on(RecapChapter.TRACKS)
            run(10_000)
            on(RecapChapter.TRACKS)
            run(2_600)
            on(RecapChapter.SUMMARY)
            assertEquals(false, ended)
            run(12_500)
            assertTrue(ended)
        }

    /** The next song starts with the turn and not after it. */
    @Test
    fun aTapSaysAtOnceWhereItGoes() =
        open(all) {
            if (!animated) return@open
            finger(PointerEventType.Press, 380f)
            finger(PointerEventType.Release, 380f)
            run(2 * FRAME_MS)
            assertEquals(0, pager.settledPage)
            assertEquals(1, turns.last())
            run(800)
            assertEquals(1, pager.settledPage)
            assertEquals(1, turns.last())
        }

    @Test
    fun aSwipeSaysWhereItGoesOnceTheFingerIsGone() =
        open(all) {
            goTo(RecapChapter.TIME)
            turns.clear()
            // Less than half a page: the pager counts the next page as settled at once after more.
            finger(PointerEventType.Press, 360f)
            for (x in 340 downTo 200 step 20) finger(PointerEventType.Move, x.toFloat())
            assertEquals(emptyList(), turns, "a finger that is still down has decided nothing")
            finger(PointerEventType.Release, 200f)
            run(2 * FRAME_MS)
            assertEquals(listOf(2), turns)
            if (animated) assertEquals(1, pager.settledPage)
            run(800)
            on(RecapChapter.HOURS)
            assertEquals(listOf(2), turns)
        }

    @Test
    fun aSwipeThatIsGivenUpSaysNothingNew() =
        open(all) {
            goTo(RecapChapter.TIME)
            turns.clear()
            finger(PointerEventType.Press, 360f)
            for (x in 340 downTo 60 step 20) finger(PointerEventType.Move, x.toFloat())
            for (x in 80..340 step 20) finger(PointerEventType.Move, x.toFloat())
            run(300)
            finger(PointerEventType.Release, 340f)
            run(800)
            on(RecapChapter.TIME)
            assertTrue(turns.all { it == 1 }, "$turns")
        }

    @Test
    fun withAScreenReaderOnlyTheUserTurnsThePages() =
        open(all) {
            screenReader = true
            run(9_000)
            on(RecapChapter.COVER)
            assertTrue(reads("Page 1 of 15"))

            suspend fun act(name: String) {
                val action = nodes().flatMap { it.config.getOrNull(SemanticsActions.CustomActions).orEmpty() }.first { it.label == name }
                assertTrue(action.action())
                run(800)
            }
            act("Next page")
            on(RecapChapter.TIME)
            assertTrue(reads("Page 2 of 15"))
            act("Previous page")
            on(RecapChapter.COVER)
            assertTrue(
                nodes().flatMap { it.config.getOrNull(SemanticsActions.CustomActions).orEmpty() }.none { it.label == "Previous page" },
            )
            screenReader = false
        }

    /** Without a timer the page's bar would stay empty. */
    @Test
    fun withoutATimerTheBarOfThePageIsFull() =
        open(all) {
            if (animated) return@open
            goTo(RecapChapter.TIME)
            val pixels = picture()
            // The middle of the second and third of fifteen bars.
            val (second, third) = listOf(1.5f, 2.5f).map { pixels[(20 + 352 / 15f * it).toInt(), 47] }
            assertTrue(second.red < 0.2f, "$second")
            assertTrue(third.red > 0.4f, "$third")
        }

    /** How much of the bar at [index], of three, is filled. */
    private fun Page.barFill(index: Int): Float {
        val pixels = picture()
        val width = (352 - 2 * 4) / 3f
        val from = (20 + index * (width + 4)).toInt() + 2
        val across = from..(from + width.toInt() - 4)
        return across.count { pixels[it, 47].red < 0.3f } / across.count().toFloat()
    }

    /** The bar at [index] from now on, while its page slides in and for about a second after that. */
    private suspend fun Page.barWhileItsPageComes(index: Int): List<Float> =
        List(BAR_FRAMES) {
            run(FRAME_MS)
            barFill(index)
        }

    /** Never more than the time that has gone since the page began to come. */
    private fun assertFillsFromEmpty(
        chapter: RecapChapter,
        fills: List<Float>,
    ) {
        assertEquals(0f, fills.first())
        assertTrue(fills.zipWithNext().all { (before, after) -> after >= before }, "$fills")
        assertTrue(fills.last() in 0.02f..BAR_FRAMES * FRAME_MS / recapPageMs(chapter).toFloat(), "$fills")
    }

    @Test
    fun aPageThatComesByItselfStartsWithAnEmptyBar() =
        openTimed {
            until { pager.isScrollInProgress }
            assertTrue(barFill(0) > 0.95f)
            assertFillsFromEmpty(RecapChapter.TRACKS, barWhileItsPageComes(1))
            on(RecapChapter.TRACKS)
            assertTrue(barFill(0) > 0.95f)
        }

    @Test
    fun aPageThatIsTappedToStartsWithAnEmptyBar() =
        openTimed {
            run(4_000)
            assertTrue(barFill(0) in 0.4f..0.65f)
            finger(PointerEventType.Press, 380f)
            finger(PointerEventType.Release, 380f)
            assertFillsFromEmpty(RecapChapter.TRACKS, barWhileItsPageComes(1))
            on(RecapChapter.TRACKS)
        }

    /** A page behind has a full bar until it is the current one again. */
    @Test
    fun aPageThatIsTappedBackToStartsWithAnEmptyBar() =
        openTimed {
            goTo(RecapChapter.TRACKS)
            run(6_000)
            finger(PointerEventType.Press, 20f)
            finger(PointerEventType.Release, 20f)
            assertFillsFromEmpty(RecapChapter.TIME, barWhileItsPageComes(0).dropWhile { it > 0.95f })
            on(RecapChapter.TIME)
        }

    // ---- the next song comes in a little before a page turns by itself ----

    private val threePages = listOf(RecapChapter.TIME, RecapChapter.TRACKS, RecapChapter.SUMMARY)

    /** With animations, on a clock of its own. */
    private fun openTimed(test: suspend Page.() -> Unit) {
        ownClock = true
        open(threePages, clock = { runTest(timeout = 2.minutes) { it() } }) { if (animated) test() }
    }

    /** How long it takes until [done]. */
    private suspend fun Page.until(done: () -> Boolean): Long {
        var ms = 0L
        while (!done()) {
            check(ms < 20_000) { "It never came" }
            run(FRAME_MS)
            ms += FRAME_MS
        }
        return ms
    }

    private fun assertAbout(
        expected: Long,
        ms: Long,
    ) = assertTrue(ms in expected - 60..expected + 60, "$ms and not about $expected")

    @Test
    fun theNextSongIsToldOfBeforeThePageTurnsByItself() =
        openTimed {
            // The page has shown for 200 ms already.
            assertAbout(6_500, until { earlyTurns.isNotEmpty() })
            assertEquals(listOf(1), earlyTurns)
            assertAbout(1_300, until { pager.isScrollInProgress })
            run(800)
            on(RecapChapter.TRACKS)
            assertEquals(listOf(1), earlyTurns)
            assertEquals(1, turns.last())
            // The last page has no next one.
            goTo(RecapChapter.SUMMARY)
            run(12_500)
            assertTrue(ended)
            assertEquals(listOf(1), earlyTurns)
        }

    @Test
    fun aPageThatIsHeldHoldsTheNextSongToo() =
        openTimed {
            run(3_000)
            finger(PointerEventType.Press, 200f)
            run(9_000)
            assertEquals(emptyList(), earlyTurns)
            finger(PointerEventType.Release, 200f)
            assertAbout(3_500, until { earlyTurns.isNotEmpty() })
            assertAbout(1_300, until { pager.isScrollInProgress })
        }

    /** The song that has begun to come in stays, and the page follows it when the finger is gone. */
    @Test
    fun aHoldInTheEarlySecondChangesTheSongOnlyOnce() =
        openTimed {
            until { earlyTurns.isNotEmpty() }
            val told = turns.toList()
            run(400)
            finger(PointerEventType.Press, 200f)
            run(6_000)
            on(RecapChapter.TIME)
            finger(PointerEventType.Release, 200f)
            assertAbout(900, until { pager.isScrollInProgress })
            run(800)
            on(RecapChapter.TRACKS)
            assertEquals(told, turns)
            assertEquals(listOf(1), earlyTurns)
        }

    @Test
    fun aSwipeGivenUpInTheEarlySecondChangesNoSongBack() =
        openTimed {
            until { earlyTurns.isNotEmpty() }
            val told = turns.toList()
            finger(PointerEventType.Press, 300f)
            for (x in 280 downTo 220 step 20) finger(PointerEventType.Move, x.toFloat())
            for (x in 240..300 step 20) finger(PointerEventType.Move, x.toFloat())
            run(300)
            finger(PointerEventType.Release, 300f)
            run(300)
            on(RecapChapter.TIME)
            assertEquals(told, turns)
            run(2_500)
            on(RecapChapter.TRACKS)
            assertEquals(told, turns)
        }

    /** The finger lets go towards the page before, then takes the page back: the next song goes on coming in. */
    @Test
    fun aSwipeBackThatIsCaughtInTheEarlySecondLeavesTheNextSong() =
        openTimed {
            goTo(RecapChapter.TRACKS)
            until { earlyTurns.isNotEmpty() }
            finger(PointerEventType.Press, 100f)
            for (x in 120..240 step 20) finger(PointerEventType.Move, x.toFloat())
            finger(PointerEventType.Release, 240f)
            run(32)
            assertEquals(0, turns.last())
            finger(PointerEventType.Press, 300f)
            for (x in 280 downTo 100 step 20) finger(PointerEventType.Move, x.toFloat())
            run(300)
            finger(PointerEventType.Release, 100f)
            run(300)
            on(RecapChapter.TRACKS)
            assertEquals(2, turns.last())
        }

    @Test
    fun aTapBackInTheEarlySecondGoesBack() =
        openTimed {
            goTo(RecapChapter.TRACKS)
            until { earlyTurns.isNotEmpty() }
            assertEquals(listOf(2), earlyTurns)
            finger(PointerEventType.Press, 20f)
            finger(PointerEventType.Release, 20f)
            until { pager.isScrollInProgress }
            until { !pager.isScrollInProgress }
            on(RecapChapter.TIME)
            assertEquals(0, turns.last())
            // The page has its whole time again, and the next song its place in it.
            assertAbout(6_700, until { earlyTurns.size == 2 })
            assertEquals(listOf(2, 1), earlyTurns)
        }

    /** Now only the user turns pages, so the page's own song comes back. */
    @Test
    fun aScreenReaderInTheEarlySecondBringsThePagesSongBack() =
        openTimed {
            until { earlyTurns.isNotEmpty() }
            screenReader = true
            run(200)
            assertEquals(0, turns.last())
            run(3_000)
            on(RecapChapter.TIME)
            screenReader = false
        }

    /** On a clock of its own, which the drawn frames move, so that a slow computer changes nothing. */
    @Test
    fun aShareThatFailedSaysSoOnlyForAWhile() {
        ownClock = true
        open(all, clock = { runTest(timeout = 2.minutes) { it() } }) {
            if (!animated) return@open
            sheet = CompletableDeferred(false)
            goTo(RecapChapter.TIME)
            tapShare()
            // The page's cover is looked for in its own time.
            while (!reads("Try again")) {
                Thread.sleep(5)
                run(FRAME_MS)
            }
            run(2_500)
            assertTrue(reads("Try again"))
            run(2_000)
            assertFalse(reads("Try again"))
            sheet = null
        }
    }
}
