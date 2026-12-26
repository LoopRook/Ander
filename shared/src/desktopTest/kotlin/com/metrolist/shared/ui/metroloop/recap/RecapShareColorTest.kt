// MetroLoop (Metrolist fork), GPL-3.0.
package com.metrolist.shared.ui.metroloop.recap

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.unit.Density
import com.metrolist.shared.settings.HomeStyle
import com.metrolist.shared.settings.Settings
import com.metrolist.shared.ui.metroloop.home.HomeLookInput
import com.metrolist.shared.ui.metroloop.home.resolveHomeLook
import com.russhwolf.settings.MapSettings
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlinx.datetime.LocalDate
import java.awt.image.BufferedImage
import java.io.File
import javax.imageio.ImageIO
import kotlin.random.Random
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.minutes

private const val COVER_SIZE = 3_000

/** T148: a picture is not made before its covers' colors are known. */
@OptIn(ExperimentalComposeUiApi::class, ExperimentalCoroutinesApi::class)
class RecapShareColorTest {
    @BeforeTest
    fun setUp() {
        Settings.replaceSharedForTest(Settings(MapSettings()))
        // Covers are asked for on the main thread, and a test has none of its own.
        Dispatchers.setMain(Dispatchers.Unconfined)
    }

    @AfterTest
    fun tearDown() {
        Dispatchers.resetMain()
        Settings.replaceSharedForTest(null)
    }

    /**
     * Runs [content] until [done]. The covers are read in their own time, however slow the computer is, while the story's clock
     * stands still, so the longest wait for a color is never over.
     */
    private fun show(
        done: () -> Boolean,
        content: @Composable () -> Unit,
    ) = runTest(timeout = 3.minutes) {
        val scene = ImageComposeScene(392, 800, Density(1f), coroutineContext = coroutineContext) { MaterialTheme { content() } }
        try {
            var frame = 0L
            while (!done()) {
                scene.render(frame++ * 16_000_000L).close()
                runCurrent()
                Thread.sleep(5)
                ensureActive()
            }
        } finally {
            scene.close()
        }
    }

    /** What a page is colored with is waited for, and nothing else. */
    @Test
    fun onlyTheCoversThatColorThePageAreWaitedFor() {
        val story = RecapStory(fullRecapYear(), recapRange(LocalDate(2026, 12, 22)), null, null)
        val mural = resolveHomeLook(HomeLookInput(style = HomeStyle.HOME_A))
        val slate = resolveHomeLook(HomeLookInput(style = HomeStyle.HOME_B))
        for (chapter in RecapChapter.entries) assertEquals(emptyList(), story.tintCovers(chapter, slate), "$chapter")
        // Many faces, and only the page's own cover colors it.
        for (chapter in listOf(RecapChapter.COVER, RecapChapter.MIX)) {
            assertEquals(listOfNotNull(story.cover(chapter)), story.tintCovers(chapter, mural), "$chapter")
            assertEquals(emptyList(), story.tintCovers(chapter, mural.copy(isCustom = true)), "$chapter")
        }
        // Every row has the color of its own cover, and the chart that of the page's, whatever the background.
        for (look in listOf(mural, mural.copy(isCustom = true))) {
            for (chapter in listOf(RecapChapter.TRACKS, RecapChapter.MONTHS, RecapChapter.HOURS, RecapChapter.DAY)) {
                assertEquals(story.pictures(chapter).toSet(), story.tintCovers(chapter, look).toSet(), "$chapter")
            }
        }
    }

    /** The colors of a cover are not known the first time it is shared, and are the second time. */
    @Test
    fun theFirstSharedPictureHasTheCoversColorsToo() {
        val file = File.createTempFile("cover", ".png")
        try {
            // Red, large and grainy: like a real cover, it takes a moment to read.
            val cover = BufferedImage(COVER_SIZE, COVER_SIZE, BufferedImage.TYPE_INT_RGB)
            val grain = Random(1)
            val pixels =
                IntArray(COVER_SIZE * COVER_SIZE) {
                    (180 + grain.nextInt(60) shl 16) or (grain.nextInt(60) shl 8) or
                        grain.nextInt(60)
                }
            cover.setRGB(0, 0, COVER_SIZE, COVER_SIZE, pixels, 0, COVER_SIZE)
            ImageIO.write(cover, "png", file)
            val year = recapYear()
            val snapshot = year.copy(songs = year.songs.map { it.copy(thumbnailUrl = file.absolutePath) })
            val story = RecapStory(fullRecapYear(snapshot), recapRange(LocalDate(2026, 12, 22)), null, null)

            fun picture(): ImageBitmap {
                var made by mutableStateOf<ImageBitmap?>(null)
                show({ made != null }) {
                    RecapShareCapture(RecapChapter.TRACKS, story, resolveHomeLook(HomeLookInput(style = HomeStyle.HOME_A))) {
                        made = it
                    }
                }
                return made!!
            }
            val first = picture().toPixelMap()
            val second = picture().toPixelMap()
            for (y in listOf(4, 60, 200)) assertEquals(second[4, y], first[4, y], "at $y")
            val top = first[4, 4]
            assertTrue(top.red > top.blue + 0.02f, "not tinted with the cover: $top")
        } finally {
            file.delete()
        }
    }
}
