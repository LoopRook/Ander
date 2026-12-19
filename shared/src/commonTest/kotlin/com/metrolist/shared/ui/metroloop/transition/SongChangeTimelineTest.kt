// MetroLoop (Metrolist fork), GPL-3.0. Own effect, ported from ander-fx
package com.metrolist.shared.ui.metroloop.transition

import com.metrolist.shared.ui.metroloop.SongTransitionKind
import com.metrolist.shared.ui.metroloop.anderfx.SongChangeEffect
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class SongChangeTimelineTest {
    @Test
    fun everyWallClockDriverWaitsForTheArtBeforeTheReveal() {
        for (driver in listOf(ArtworkDriver.MANUAL_SKIP, ArtworkDriver.NATURAL)) {
            for (effect in SongChangeEffect.entries) {
                val steps = planDriverSteps(driver, effect)
                assertTrue(steps.first() is DriverStep.WaitForArt, "$driver $effect")
                assertTrue(steps.last() is DriverStep.Tween, "$driver $effect")
                assertEquals(SONG_CHANGE_ART_WAIT_MAX_MS, (steps.first() as DriverStep.WaitForArt).maxMs)
                assertEquals(effect.durationMs, (steps.last() as DriverStep.Tween).durationMs)
                assertEquals(1f, (steps.last() as DriverStep.Tween).toProgress)
                assertTrue(steps.indexOfFirst { it is DriverStep.WaitForArt } < steps.indexOfLast { it is DriverStep.Tween })
            }
        }
    }

    @Test
    fun eachEffectRunsItsOwnDurationFromChangeJs() {
        assertEquals(900, SongChangeEffect.WET_INK.durationMs)
        assertEquals(820, SongChangeEffect.PRINT_DOTS.durationMs)
        assertEquals(624, SongChangeEffect.THICK_GLASS.durationMs)
        assertEquals(950, SongChangeEffect.SOFT_COLOURS.durationMs)
    }

    @Test
    fun crossfadeAndNoDriverHaveNoWallClockSteps() {
        assertTrue(planDriverSteps(ArtworkDriver.MIX, SongChangeEffect.SOFT_COLOURS).isEmpty())
        assertTrue(planDriverSteps(ArtworkDriver.NONE, SongChangeEffect.SOFT_COLOURS).isEmpty())
    }

    @Test
    fun crossfadePanesSumToTheOldAndNewWeights() {
        assertEquals(1f, songChangeLayerAlpha(SongChangeRenderer.CROSSFADE, SONG_CHANGE_OLD_ROLE, 0f))
        assertEquals(0f, songChangeLayerAlpha(SongChangeRenderer.CROSSFADE, SONG_CHANGE_NEW_ROLE, 0f))
        assertEquals(0.25f, songChangeLayerAlpha(SongChangeRenderer.CROSSFADE, SONG_CHANGE_NEW_ROLE, 0.25f))
        assertEquals(0.25f, songChangeLayerAlpha(SongChangeRenderer.CROSSFADE, SONG_CHANGE_OLD_ROLE, 0.75f))
        assertEquals(0f, songChangeLayerAlpha(SongChangeRenderer.CROSSFADE, SONG_CHANGE_OLD_ROLE, 1f))
        assertEquals(1f, songChangeLayerAlpha(SongChangeRenderer.CROSSFADE, SONG_CHANGE_NEW_ROLE, 1f))
        // Full-bleed panes stack over their own opaque bleed, so the old pane stays whole while the new one fades in.
        assertEquals(1f, songChangeLayerAlpha(SongChangeRenderer.CROSSFADE, SONG_CHANGE_OLD_ROLE, 0.25f, summed = false))
        assertEquals(0.25f, songChangeLayerAlpha(SongChangeRenderer.CROSSFADE, SONG_CHANGE_NEW_ROLE, 0.25f, summed = false))
        // Shader panes each output their own coverage already, so the layer weight stays 1.
        assertEquals(1f, songChangeLayerAlpha(SongChangeRenderer.SHADER, SONG_CHANGE_OLD_ROLE, 0.5f))
        assertEquals(1f, songChangeLayerAlpha(SongChangeRenderer.SHADER, SONG_CHANGE_NEW_ROLE, 0.5f))
    }

    @Test
    fun skipBeforeHalfwayKeepsTheOldCoverAndAfterHalfwayStartsFromTheIncomingOne() {
        // Running session: old outgoing slot 0, incoming slot 1.
        assertEquals(
            0,
            skipOutgoingSlot(runningIncoming = 1, runningOutgoing = 0, shown = 0, progress = 0.25f, incomingReady = true),
        )
        assertEquals(
            0,
            skipOutgoingSlot(runningIncoming = 1, runningOutgoing = 0, shown = 0, progress = 0f, incomingReady = true),
        )
        assertEquals(
            1,
            skipOutgoingSlot(runningIncoming = 1, runningOutgoing = 0, shown = 0, progress = 0.5f, incomingReady = true),
        )
        assertEquals(
            1,
            skipOutgoingSlot(runningIncoming = 1, runningOutgoing = 0, shown = 0, progress = 0.75f, incomingReady = true),
        )
        // Past halfway but the incoming art is still missing: keep the old cover.
        assertEquals(
            0,
            skipOutgoingSlot(runningIncoming = 1, runningOutgoing = 0, shown = 0, progress = 0.75f, incomingReady = false),
        )
        // Swapped slots follow the same rule.
        assertEquals(
            1,
            skipOutgoingSlot(runningIncoming = 0, runningOutgoing = 1, shown = 1, progress = 0.25f, incomingReady = true),
        )
        assertEquals(
            0,
            skipOutgoingSlot(runningIncoming = 0, runningOutgoing = 1, shown = 1, progress = 0.5f, incomingReady = true),
        )
        assertEquals(
            0,
            skipOutgoingSlot(runningIncoming = null, runningOutgoing = null, shown = 0, progress = 0.75f, incomingReady = true),
        )
    }

    @Test
    fun rendererFallsBackToCrossfadeBelowApi33OrWithoutAShader() {
        assertEquals(SongChangeRenderer.CROSSFADE, selectSongChangeRenderer(32, shaderCompiled = false))
        assertEquals(SongChangeRenderer.CROSSFADE, selectSongChangeRenderer(32, shaderCompiled = true))
        assertEquals(SongChangeRenderer.SHADER, selectSongChangeRenderer(33, shaderCompiled = true))
        assertEquals(SongChangeRenderer.CROSSFADE, selectSongChangeRenderer(34, shaderCompiled = false))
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
        assertTrue(SongTransitionKind.WET_INK.playsOnSwipe())
        assertFalse(SongTransitionKind.METROLIST.playsOnSwipe())
    }
}
