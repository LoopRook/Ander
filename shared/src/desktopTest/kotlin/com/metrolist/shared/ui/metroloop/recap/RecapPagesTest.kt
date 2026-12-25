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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.PointerType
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
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import kotlinx.datetime.LocalDate
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

private const val FRAME_MS = 20L
private val playing = SongItem("s1", "Glass Weather", null, listOf(ArtistTiny(null, "Kestrel Bloom")), null)

/** The pages follow the story: it can have fewer chapters, and one can come or go while it is open. */
@OptIn(ExperimentalComposeUiApi::class, ExperimentalCoroutinesApi::class)
class RecapPagesTest {
    private val all = RecapChapter.entries.toList()
    private val withoutAge = all - RecapChapter.LISTENING_AGE
    private lateinit var pager: PagerState
    private var story by mutableStateOf(story(all))
    private val shared = mutableListOf<ImageBitmap>()
    private var sheet: CompletableDeferred<Boolean>? = null
    private var covered by mutableStateOf(false)
    private var nowPlaying by mutableStateOf<RecapNowPlaying?>(null)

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
                delay(1)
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
        test: suspend Page.() -> Unit,
    ) {
        for (style in listOf(HomeStyle.HOME_A, HomeStyle.HOME_B)) {
            for (animationsOn in listOf(true, false)) {
                story = story(chapters)
                val look = resolveHomeLook(HomeLookInput(style = style, cover = Color(0xFF9FA8B8)))
                runBlocking {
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
            run(9_900)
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
                tapShare()
                on(chapter)
                val image = shared.single()
                assertEquals(1080 to 1920, image.width to image.height)
                val pixels = image.toPixelMap()
                val colors = (0 until 1920 step 12).flatMap { y -> (0 until 1080 step 12).map { x -> pixels[x, y] } }.toSet()
                assertTrue(colors.size > 20, "$chapter: the picture has only ${colors.size} colors")
                shared.clear()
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
            run(11_000)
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
            run(11_000)
            on(RecapChapter.TRACKS)
            assertEquals(1, shared.size)
            sheet?.complete(true)
            sheet = null
        }
}
