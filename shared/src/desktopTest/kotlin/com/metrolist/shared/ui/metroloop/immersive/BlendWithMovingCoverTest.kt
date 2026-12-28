// MetroLoop (Metrolist fork), GPL-3.0.
package com.metrolist.shared.ui.metroloop.immersive

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.unit.Density
import androidx.compose.ui.use
import com.metrolist.shared.api.artwork.CanvasContentSource
import com.metrolist.shared.settings.Settings
import com.metrolist.shared.settings.SongTransitionStyle
import com.metrolist.shared.ui.metroloop.rememberResolvedStyle
import com.metrolist.shared.ui.metroloop.transition.ArtworkChangeTracker
import com.metrolist.shared.ui.metroloop.transition.SongChangeStage
import com.metrolist.shared.ui.metroloop.transition.posterAlphaInBlend
import com.metrolist.shared.ui.metroloop.transition.rememberPlayerBlend
import com.metrolist.shared.ui.player.CanvasLayer
import com.metrolist.shared.ui.player.CanvasLayers
import com.metrolist.shared.ui.player.LocalPlayerTrackArtwork
import com.metrolist.shared.ui.player.PlayerArtworkCrossfade
import com.metrolist.shared.ui.player.PlayerTrackArtwork
import com.metrolist.shared.viewmodels.PlayerViewModel
import com.russhwolf.settings.MapSettings
import kotlinx.coroutines.flow.MutableStateFlow
import org.jetbrains.skia.Bitmap
import kotlin.math.abs
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** T158: a blend into or out of a song with a moving cover changes the picture once, and never back. */
class BlendWithMovingCoverTest {
    @BeforeTest
    fun setUp() =
        Settings.replaceSharedForTest(
            Settings(MapSettings()).apply { metroLoopSongTransition = SongTransitionStyle.SOFT_COLOURS },
        )

    @AfterTest
    fun tearDown() = Settings.replaceSharedForTest(null)

    private var playing by mutableStateOf("old")
    private var displayed by mutableStateOf("old")
    private var prepared by mutableStateOf("old")
    private var mixProgress by mutableFloatStateOf(0f)

    /** What the player draws its background colors from, once per composition. */
    private val nextUrls = mutableListOf<String?>()

    // The old song is all red, the new one all blue. Lazy: a picture can only be made once a scene is up.
    private val covers by lazy { mapOf("old" to cover("old", Color.Red), "new" to cover("new", Color.Blue)) }

    private fun cover(
        url: String,
        color: Color,
    ): PlayerTrackArtwork {
        val image = ImageBitmap(64, 64)
        Canvas(image).drawRect(0f, 0f, 64f, 64f, Paint().apply { this.color = color })
        return PlayerTrackArtwork(url, bitmap = image)
    }

    private fun queue(song: String) =
        PlayerViewModel.PlayerUiState(
            queueItems = listOf("old", "new").map { PlayerViewModel.QueueItemUiModel(it, it, it, it, 1_000L) },
            currentQueueIndex = if (song == "old") 0 else 1,
        )

    /** The Immersive art, put together as `PlayerScreen` and `MetroLoopScene` do. The [moving] song has a moving cover. */
    @Composable
    private fun Artwork(moving: String?) {
        // As the Android player reports it: a finished blend has no next cover any more, but keeps its progress.
        val running = mixProgress > 0f && mixProgress < 1f && displayed == "old"
        val crossfade =
            remember(running, displayed) {
                PlayerArtworkCrossfade(
                    nextArtworkUrl = if (running) "new" else null,
                    progressProvider = { mixProgress },
                    currentIsIncoming = { displayed == "new" },
                )
            }
        val blend = rememberPlayerBlend(displayed, displayed, crossfade)
        nextUrls += if (displayed == "new") "new" else blend.crossfade.nextArtworkUrl
        val involves = rememberVideoCoverChange(playing, playing == moving, playing == displayed)
        val stillOnly = playing != moving && displayed != moving && !involves
        val slot = rememberSlotThroughBlend(stillOnly, slotOpenForStill = true, blendRunning = blend.running)
        val stage = remember { SongChangeStage() }
        val tracker = remember { ArtworkChangeTracker() }
        val position = remember { MutableStateFlow(0L) }
        CompositionLocalProvider(LocalPlayerTrackArtwork provides covers.getValue(prepared)) {
            MetroLoopImmersiveArtworkLayer(
                immersive = remember { MetroLoopImmersive(1f) },
                source = FullBleedTransitionSource(stage, tracker, true, queue(playing), playing == displayed, position),
                thumbnailUrl = displayed,
                crossfade = blend.crossfade,
                artHeightPx = 200f,
                transitionOn = fullBleedTransitionRuns(rememberResolvedStyle().transition, slot, enabled = true),
                posterAlpha = { posterAlphaInBlend(if (displayed == "old" && moving == "old") 0f else 1f, blend.leaving()) },
                meltsIntoCover = false,
                // The moving cover of the old song. The new song's is still loading while this test looks.
                video = if (displayed == "old" && moving == "old") ({ Box(Modifier.fillMaxSize().background(Color.Red)) }) else null,
                videoAlpha = { 1f - blend.leaving() },
            )
        }
    }

    /** How much red is in the picture, frame by frame. */
    private fun oldSongInThePicture(moving: String?): List<Int> =
        ImageComposeScene(100, 200, Density(1f)) { Artwork(moving) }.use { scene ->
            List(100) { frame ->
                when (frame) {
                    // The next cover has loaded: its pane takes it and keeps it.
                    6 -> {
                        prepared = "new"
                    }

                    8 -> {
                        prepared = "old"
                    }

                    // The song changes, but the player shows the old one until it has the new cover.
                    33 -> {
                        playing = "new"
                    }

                    39 -> {
                        displayed = "new"
                        prepared = "new"
                    }
                }
                if (frame in 4..31) mixProgress = ((frame - 3) / 28f).coerceAtMost(1f)
                Bitmap.makeFromImage(scene.render(frame * 16_000_000L)).getColor(50, 40) shr 16 and 0xFF
            }
        }

    private fun assertChangesOnce(frames: List<Int>) {
        assertTrue(frames[2] > 200, "the old song is there first: $frames")
        assertTrue(frames.drop(32).max() < 20, "the old song comes back or stays too long: $frames")
        assertTrue(frames.zipWithNext { a, b -> b - a }.max() < 20, "it only goes: $frames")
        assertTrue(frames.zipWithNext { a, b -> abs(b - a) }.max() < 80, "no hard cut: $frames")
        val afterTheSwitch = nextUrls.dropWhile { it == null }
        assertEquals(listOf<String?>("new"), afterTheSwitch.distinct(), "the colors never go back to the old song")
    }

    @Test
    fun fromAStillCoverToAMovingOne() = assertChangesOnce(oldSongInThePicture(moving = "new"))

    @Test
    fun fromAMovingCoverToAStillOne() = assertChangesOnce(oldSongInThePicture(moving = "old"))

    @Test
    fun betweenTwoStillCovers() = assertChangesOnce(oldSongInThePicture(moving = null))

    private fun layer(song: String) = CanvasLayer(song, "url-$song", null, null, CanvasContentSource.APPLE_MUSIC)

    @Test
    fun aCanvasThatLeftInTheBlendDoesNotShowAgain() {
        val layers = CanvasLayers()
        layers.ready = setOf(layer("old").key)
        layers.updateCurrent(layer("old"))
        assertTrue(layers.isVisible)
        layers.landedSongId = "new"
        layers.updateCurrent(layer("new"))
        assertFalse(layers.isVisible, "the old canvas waits for the new one")
    }

    @Test
    fun withoutABlendTheOldCanvasStaysUntilTheNewOneIsReady() {
        val layers = CanvasLayers()
        layers.ready = setOf(layer("old").key)
        layers.updateCurrent(layer("old"))
        layers.updateCurrent(layer("new"))
        assertTrue(layers.isVisible)
    }
}
