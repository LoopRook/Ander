// MetroLoop (Metrolist fork), GPL-3.0. Own effect, ported from ander-fx
package com.metrolist.shared.ui.metroloop.transition

import com.metrolist.shared.ui.metroloop.SongTransitionKind
import com.metrolist.shared.ui.metroloop.anderfx.SongChangeEffect
import com.metrolist.shared.ui.metroloop.anderfx.shaderSource
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class SongChangeTimelineTest {
    @Test
    fun startShowsOnlyTheOldCoverAndEndOnlyTheNewOne() {
        assertEquals(1f, songChangeLayerAlpha(SongChangeRenderer.CROSSFADE, SONG_CHANGE_OLD_ROLE, 0f))
        assertEquals(0f, songChangeLayerAlpha(SongChangeRenderer.CROSSFADE, SONG_CHANGE_NEW_ROLE, 0f))
        assertEquals(0f, songChangeReveal(SongChangeRenderer.SHADER, 0f))
        assertEquals(0f, songChangeReveal(SongChangeRenderer.CROSSFADE, 0f))
        // Both shader panes are drawn (old below, new above) and the shader's own role decides what shows.
        assertEquals(1f, songChangeLayerAlpha(SongChangeRenderer.SHADER, SONG_CHANGE_OLD_ROLE, 0f))
        assertEquals(1f, songChangeLayerAlpha(SongChangeRenderer.SHADER, SONG_CHANGE_NEW_ROLE, 0f))
        assertEquals(1f, songChangeReveal(SongChangeRenderer.SHADER, 1f))
        assertEquals(1f, songChangeReveal(SongChangeRenderer.CROSSFADE, 1f))
        assertEquals(1f, songChangeLayerAlpha(SongChangeRenderer.CROSSFADE, SONG_CHANGE_NEW_ROLE, 1f))
    }

    @Test
    fun progressIsLinearAndEndsExactlyAtEachEffectsDuration() {
        for (effect in SongChangeEffect.entries) {
            assertEquals(0f, songChangeProgress(elapsedMs = 0, artReadyMs = 0, effect = effect), "$effect")
            assertEquals(0.5f, songChangeProgress(elapsedMs = effect.durationMs / 2, artReadyMs = 0, effect = effect), "$effect")
            assertEquals(1f, songChangeProgress(elapsedMs = effect.durationMs, artReadyMs = 0, effect = effect), "$effect")
            assertEquals(1f, songChangeProgress(elapsedMs = effect.durationMs + 5000, artReadyMs = 0, effect = effect), "$effect")
            assertTrue(songChangeProgress(elapsedMs = effect.durationMs - 1, artReadyMs = 0, effect = effect) < 1f, "$effect")
        }
    }

    @Test
    fun aLatePictureKeepsTheOldCoverWholeUntilItArrives() {
        val effect = SongChangeEffect.WET_INK
        // The picture arrives 300 ms late: still plain old cover until 300 ms.
        assertEquals(0f, songChangeProgress(elapsedMs = 299, artReadyMs = 300, effect = effect))
        assertEquals(0f, songChangeProgress(elapsedMs = 300, artReadyMs = 300, effect = effect))
        assertTrue(songChangeProgress(elapsedMs = 301, artReadyMs = 300, effect = effect) > 0f)
        // A picture later than the limit starts at the limit, same as the wait step.
        assertEquals(0f, songChangeProgress(elapsedMs = SONG_CHANGE_ART_WAIT_MAX_MS, artReadyMs = 5000, effect = effect))
        assertTrue(songChangeProgress(elapsedMs = SONG_CHANGE_ART_WAIT_MAX_MS + 1, artReadyMs = 5000, effect = effect) > 0f)
        val steps = planDriverSteps(ArtworkDriver.MANUAL_SKIP, effect)
        assertTrue(steps.first() is DriverStep.WaitForArt)
        assertEquals(SONG_CHANGE_ART_WAIT_MAX_MS, (steps.first() as DriverStep.WaitForArt).maxMs)
    }

    @Test
    fun skipStormsRetargetWhileWaitingAndRestartCleanlyOnceReady() {
        // The first several skips arrive while the incoming art is still loading at progress 0.
        assertEquals(SkipRestart.RETARGET_WAITING, skipRestartMode(progress = 0f, incomingReady = false))
        assertEquals(SkipRestart.RETARGET_WAITING, skipRestartMode(progress = 0f, incomingReady = true))
        // A skip after the old progress had timed out with no art still stays on the old cover.
        assertEquals(SkipRestart.RETARGET_WAITING, skipRestartMode(progress = 0.4f, incomingReady = false))
        // Once the incoming pane is ready and moving, restart from it (never blank, never the old flash).
        assertEquals(SkipRestart.RESTART_FROM_INCOMING, skipRestartMode(progress = 0.01f, incomingReady = true))
        assertEquals(SkipRestart.RESTART_FROM_INCOMING, skipRestartMode(progress = 0.9f, incomingReady = true))
        // A fresh plan after a restart begins at progress 0 with the old cover whole and waits for the newest art.
        val steps = planDriverSteps(ArtworkDriver.MANUAL_SKIP, SongChangeEffect.THICK_GLASS, fromProgress = 0f, waitForArt = true)
        assertEquals(
            listOf(DriverStep.WaitForArt(SONG_CHANGE_ART_WAIT_MAX_MS), DriverStep.Tween(1f, SongChangeEffect.THICK_GLASS.durationMs)),
            steps,
        )
        assertEquals(624, SongChangeEffect.THICK_GLASS.durationMs)
    }

    @Test
    fun directionIsPassedToTheShaderAsNextOrPrevious() {
        assertEquals(1, songChangeDirectionUniform(1))
        assertEquals(-1, songChangeDirectionUniform(-1))
        assertEquals(1, songChangeDirectionUniform(0))
        assertEquals(1, artworkChangeDirection(previousIndex = 3, newIndex = 4, queueSize = 10))
        assertEquals(-1, artworkChangeDirection(previousIndex = 4, newIndex = 3, queueSize = 10))
        assertEquals(1, swipeVisualDirection(settleDirection = -1))
        assertEquals(-1, swipeVisualDirection(settleDirection = 1))
    }

    @Test
    fun theIncomingPaneCountsAsShownFromTheRevealMidpointOnlyWhenReady() {
        assertFalse(incomingPaneWasShown(progress = 0f, incomingReady = true))
        assertFalse(incomingPaneWasShown(progress = 0.49f, incomingReady = true))
        assertTrue(incomingPaneWasShown(progress = 0.5f, incomingReady = true))
        assertFalse(incomingPaneWasShown(progress = 0.9f, incomingReady = false))
    }

    @Test
    fun restartOutgoingSlotNeverPicksANeverSeenPane() {
        assertEquals(0, restartOutgoingSlot(runningIncoming = null, runningOutgoing = null, shown = 0, incomingShown = true))
        assertEquals(0, restartOutgoingSlot(runningIncoming = 1, runningOutgoing = 0, shown = 0, incomingShown = false))
        assertEquals(1, restartOutgoingSlot(runningIncoming = 1, runningOutgoing = 0, shown = 0, incomingShown = true))
    }

    @Test
    fun rendererFallsBackToCrossfadeBelowApi33OrWithoutAShader() {
        assertEquals(
            SongChangeRenderer.CROSSFADE,
            selectSongChangeRenderer(32, shaderCompiled = false, motionEnabled = true, softwareRendering = false),
        )
        assertEquals(
            SongChangeRenderer.CROSSFADE,
            selectSongChangeRenderer(32, shaderCompiled = true, motionEnabled = true, softwareRendering = false),
        )
        assertEquals(
            SongChangeRenderer.SHADER,
            selectSongChangeRenderer(33, shaderCompiled = true, motionEnabled = true, softwareRendering = false),
        )
        assertEquals(
            SongChangeRenderer.CROSSFADE,
            selectSongChangeRenderer(34, shaderCompiled = false, motionEnabled = true, softwareRendering = false),
        )
        assertEquals(
            SongChangeRenderer.CROSSFADE,
            selectSongChangeRenderer(34, shaderCompiled = true, motionEnabled = true, softwareRendering = true),
        )
        assertEquals(
            SongChangeRenderer.NONE,
            selectSongChangeRenderer(34, shaderCompiled = true, motionEnabled = false, softwareRendering = false),
        )
    }

    @Test
    fun everyResolvedKindResolvesToTheRightEffectOrNone() {
        assertEquals(SongChangeEffect.WET_INK, SongTransitionKind.WET_INK.songChangeEffect())
        assertEquals(SongChangeEffect.PRINT_DOTS, SongTransitionKind.PRINT_DOTS.songChangeEffect())
        assertEquals(SongChangeEffect.THICK_GLASS, SongTransitionKind.THICK_GLASS.songChangeEffect())
        assertEquals(SongChangeEffect.SOFT_COLOURS, SongTransitionKind.SOFT_COLOURS.songChangeEffect())
        assertNull(SongTransitionKind.METROLIST.songChangeEffect())
        assertNull(SongTransitionKind.CLASSIC.songChangeEffect())
        assertNull(SongTransitionKind.NONE.songChangeEffect())
        val effects =
            SongTransitionKind.entries
                .mapNotNull { it.songChangeEffect() }
                .toSet()
        assertEquals(SongChangeEffect.entries.toSet(), effects)
        assertEquals(4, effects.size)
        assertEquals(SongChangeEffect.entries.size, effects.map { it.shaderSource }.toSet().size)
        for (effect in SongChangeEffect.entries) {
            assertNotNull(effect.shaderSource)
            assertNoUnsupportedAglsl(effect.shaderSource, effect.name)
        }
    }

    private fun assertNoUnsupportedAglsl(
        source: String,
        name: String,
    ) {
        assertTrue(source.contains("uniform float2 uSize;"), "$name uSize")
        assertTrue(source.contains("uniform float uProgress;"), "$name uProgress")
        assertTrue(source.contains("uniform float uDirection;"), "$name uDirection")
        assertTrue(source.contains("uniform float uRole;"), "$name uRole")
        assertTrue(source.contains("uniform shader uCover;"), "$name uCover")
        assertTrue(source.contains("half4 main(float2 fragCoord)"), "$name main")
        assertFalse(source.contains("#version"), "$name #version")
        assertFalse(source.contains("precision "), "$name precision")
        assertFalse(Regex("(?<![A-Za-z0-9_])vec[234]\\(").containsMatchIn(source), "$name vec types")
        assertFalse(source.contains("%"), "$name percent")
        assertFalse(source.contains("texture("), "$name texture")
    }
}
