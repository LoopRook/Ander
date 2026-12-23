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
import com.metrolist.shared.db.HistoryAlbumStatistic
import com.metrolist.shared.db.HistoryArtistStatistic
import com.metrolist.shared.db.HistoryBucket
import com.metrolist.shared.db.HistoryStatGroup
import com.metrolist.shared.db.HistoryStatisticsSnapshot
import com.metrolist.shared.db.HistoryTotals
import com.metrolist.shared.settings.HomeStyle
import com.metrolist.shared.settings.Settings
import com.metrolist.shared.ui.metroloop.home.HomeLookInput
import com.metrolist.shared.ui.metroloop.home.resolveHomeLook
import com.metrolist.shared.ui.wrapped.ListeningAgeData
import com.metrolist.shared.ui.wrapped.WrappedChapter
import com.russhwolf.settings.MapSettings
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import kotlinx.datetime.LocalDate
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

private const val FRAME_MS = 20L

/** The pages follow the story: it can have fewer chapters, and one can come or go while it is open. */
@OptIn(ExperimentalComposeUiApi::class)
class RecapPagesTest {
    private val all = WrappedChapter.entries.toList()
    private val withoutAge = all - WrappedChapter.LISTENING_AGE
    private lateinit var pager: PagerState
    private var story by mutableStateOf(story(all))
    private var yearShared = 0
    private val shared = mutableListOf<ImageBitmap>()
    private var sheet: CompletableDeferred<Boolean>? = null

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
    }

    @AfterTest
    fun tearDown() {
        Thread.setDefaultUncaughtExceptionHandler(handlerBefore)
        Settings.replaceSharedForTest(null)
    }

    private fun story(chapters: List<WrappedChapter>): RecapStory {
        val songs =
            (1..6).map {
                HistoryStatGroup("s$it", "Song $it", "Artist $it", null, null, null, null, true, 9 - it, 200_000L, 0, 0, 200)
            }
        val snapshot =
            HistoryStatisticsSnapshot(
                songs,
                (1..6).map { HistoryArtistStatistic("Artist $it", 9 - it, 3_600_000L, null, "a$it") },
                (1..6).map { HistoryAlbumStatistic("Album $it", "Artist $it", null, 9 - it, 1000, "b$it") },
                HistoryTotals(40, 7_200_000L),
                listOf(HistoryBucket("2026-03-01", 18), HistoryBucket("2026-03-02", 22)),
                listOf(HistoryBucket("09", 18), HistoryBucket("20", 22)),
            )
        val age = ListeningAgeData(31, 2013, 2010).takeIf { WrappedChapter.LISTENING_AGE in chapters }
        return RecapStory(snapshot, recapRange(LocalDate(2026, 12, 22)), chapters, age)
    }

    private inner class Page(
        private val scene: ImageComposeScene,
    ) {
        private var nowMs = 0L

        suspend fun run(millis: Long) =
            repeat((millis / FRAME_MS).toInt()) {
                nowMs += FRAME_MS
                scene.render(nowMs * 1_000_000)
                delay(1)
                crash?.let { throw AssertionError("The pages crashed", it) }
            }

        suspend fun tapForward() = tap(Offset(380f, 812f))

        suspend fun tapShare() = tap(Offset(345f, 82f))

        private suspend fun tap(at: Offset) {
            scene.sendPointerEvent(PointerEventType.Press, at, timeMillis = nowMs, type = PointerType.Touch)
            run(FRAME_MS)
            scene.sendPointerEvent(PointerEventType.Release, at, timeMillis = nowMs, type = PointerType.Touch)
            run(800)
        }

        suspend fun goTo(chapter: WrappedChapter) {
            pager.requestScrollToPage(story.chapters.indexOf(chapter))
            run(200)
            on(chapter)
        }

        fun on(chapter: WrappedChapter) {
            assertEquals(story.chapters.size, pager.pageCount)
            assertEquals(chapter, story.chapters[pager.currentPage])
            assertEquals(chapter, story.chapters[pager.settledPage])
        }
    }

    /** On both looks, with and without animations. */
    private fun open(
        chapters: List<WrappedChapter>,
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
                                    covered = false,
                                    leadPlaying = false,
                                    playLead = {},
                                    save = {},
                                    saveState = RecapSave.READY,
                                    onBack = {},
                                    onShare = { yearShared++ },
                                    shareImage = ::share,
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
            on(WrappedChapter.SUMMARY)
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
            on(WrappedChapter.SUMMARY)
        }

    @Test
    fun aChapterThatComesBeforeTheOneShownKeepsItsPlace() =
        open(withoutAge) {
            goTo(WrappedChapter.SUMMARY)
            story = story(all)
            run(200)
            on(WrappedChapter.SUMMARY)
        }

    @Test
    fun aChapterCanGoWhileTheLastPageShows() =
        open(all) {
            goTo(WrappedChapter.SUMMARY)
            story = story(withoutAge)
            run(200)
            on(WrappedChapter.SUMMARY)
        }

    @Test
    fun aStoryThatShrinksBelowTheShownPageGoesToItsEnd() =
        open(all) {
            goTo(WrappedChapter.LISTENING_AGE)
            story = story(listOf(WrappedChapter.COVER, WrappedChapter.TIME, WrappedChapter.SUMMARY))
            run(200)
            on(WrappedChapter.SUMMARY)
            story = story(all)
            run(200)
            on(WrappedChapter.SUMMARY)
        }

    @Test
    fun aShortTimeWithNoWholeMinuteADayDraws() =
        open(listOf(WrappedChapter.TIME, WrappedChapter.SUMMARY)) {
            assertEquals(0L, story.minutesADay)
            on(WrappedChapter.TIME)
        }

    @Test
    fun theStoryCanChangeWhileThePagesMove() =
        open(withoutAge) {
            goTo(WrappedChapter.ALBUMS)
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
    fun everyPageButTheLastIsSharedAsAStoryPicture() =
        open(all) {
            shared.clear()
            yearShared = 0
            for (chapter in all - WrappedChapter.SUMMARY) {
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
            assertEquals(0, yearShared)
        }

    @Test
    fun theLastPageSharesTheYearsCard() =
        open(all) {
            shared.clear()
            yearShared = 0
            goTo(WrappedChapter.SUMMARY)
            tapShare()
            assertEquals(1, yearShared)
            assertEquals(0, shared.size)
        }

    @Test
    fun thePagesWaitWhileOneIsShared() =
        open(all) {
            shared.clear()
            sheet = CompletableDeferred()
            goTo(WrappedChapter.TRACKS)
            tapShare()
            run(11_000)
            on(WrappedChapter.TRACKS)
            assertEquals(1, shared.size)
            sheet?.complete(true)
            sheet = null
        }
}
