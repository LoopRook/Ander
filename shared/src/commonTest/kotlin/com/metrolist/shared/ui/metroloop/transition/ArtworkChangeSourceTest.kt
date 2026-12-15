// MetroLoop (Metrolist fork), GPL-3.0.
// Effect design after Obsidian Music v3.5.1 by Varun (github.com/Varun7009): song-change driver selection.
package com.metrolist.shared.ui.metroloop.transition

import com.metrolist.shared.ui.metroloop.anderfx.SongChangeEffect
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class ArtworkChangeSourceTest {
    @Test
    fun directionFollowsTheIndexDelta() {
        assertEquals(1, artworkChangeDirection(previousIndex = 3, newIndex = 4, queueSize = 10))
        assertEquals(-1, artworkChangeDirection(previousIndex = 4, newIndex = 3, queueSize = 10))
        assertEquals(1, artworkChangeDirection(previousIndex = 2, newIndex = 7, queueSize = 10))
        assertEquals(-1, artworkChangeDirection(previousIndex = 7, newIndex = 2, queueSize = 10))
    }

    @Test
    fun queueWrapKeepsTheDirectionOfTravel() {
        // Next from the last entry wraps to the first.
        assertEquals(1, artworkChangeDirection(previousIndex = 9, newIndex = 0, queueSize = 10))
        // Previous from the first entry wraps to the last.
        assertEquals(-1, artworkChangeDirection(previousIndex = 0, newIndex = 9, queueSize = 10))
        assertEquals(1, artworkChangeDirection(previousIndex = 2, newIndex = 0, queueSize = 3))
        assertEquals(-1, artworkChangeDirection(previousIndex = 0, newIndex = 2, queueSize = 3))
    }

    @Test
    fun twoEntryQueueUsesTheDeltaBecauseWrapIsAmbiguous() {
        assertEquals(1, artworkChangeDirection(previousIndex = 0, newIndex = 1, queueSize = 2))
        assertEquals(-1, artworkChangeDirection(previousIndex = 1, newIndex = 0, queueSize = 2))
    }

    @Test
    fun unchangedIndexCountsAsNext() {
        assertEquals(1, artworkChangeDirection(previousIndex = 4, newIndex = 4, queueSize = 10))
        assertEquals(1, artworkChangeDirection(previousIndex = -1, newIndex = 0, queueSize = 1))
    }

    @Test
    fun aSwipePlaysTheManualSkipDriverLikeAButtonSkip() {
        assertEquals(ArtworkDriver.MANUAL_SKIP, selectArtworkDriver(ArtworkChangeSource.SWIPE, mixActive = false))
        assertEquals(
            selectArtworkDriver(ArtworkChangeSource.MANUAL, mixActive = false),
            selectArtworkDriver(ArtworkChangeSource.SWIPE, mixActive = false),
        )
        assertEquals(
            planDriverSteps(ArtworkDriver.MANUAL_SKIP, SongChangeEffect.SOFT_COLOURS),
            planDriverSteps(selectArtworkDriver(ArtworkChangeSource.SWIPE, mixActive = false), SongChangeEffect.SOFT_COLOURS),
        )
    }

    @Test
    fun aSwipeInsideACrossfadeGetsExactlyTheDriverOfAButtonSkip() {
        // A button skip during a crossfade follows the mix, so a swipe does too.
        assertEquals(ArtworkDriver.MIX, selectArtworkDriver(ArtworkChangeSource.MANUAL, mixActive = true))
        assertEquals(ArtworkDriver.MIX, selectArtworkDriver(ArtworkChangeSource.SWIPE, mixActive = true))
        for (mix in listOf(false, true)) {
            assertEquals(
                selectArtworkDriver(ArtworkChangeSource.MANUAL, mix),
                selectArtworkDriver(ArtworkChangeSource.SWIPE, mix),
            )
        }
    }

    @Test
    fun noSourceSelectsTheNoTransitionDriver() {
        for (source in ArtworkChangeSource.entries) {
            for (mix in listOf(false, true)) {
                assertTrue(selectArtworkDriver(source, mix) != ArtworkDriver.NONE, "$source mix=$mix")
            }
        }
        assertTrue(planDriverSteps(ArtworkDriver.NONE, SongChangeEffect.SOFT_COLOURS).isEmpty())
    }

    @Test
    fun swipeMarkWinsOverNearEnd() {
        assertEquals(ArtworkChangeSource.SWIPE, classifyArtworkChange(swipeMarked = true, manualMarked = true, nearTrackEnd = true))
        assertEquals(ArtworkChangeSource.AUTO, classifyArtworkChange(swipeMarked = false, manualMarked = false, nearTrackEnd = true))
        assertEquals(ArtworkChangeSource.MANUAL, classifyArtworkChange(swipeMarked = false, manualMarked = false, nearTrackEnd = false))
    }

    @Test
    fun aMarkedSkipIsManualEvenAtTheEndOfATrack() {
        assertEquals(ArtworkChangeSource.MANUAL, classifyArtworkChange(swipeMarked = false, manualMarked = true, nearTrackEnd = true))
    }

    @Test
    fun trackerClassifiesAndClearsItsMarks() {
        ManualSkipSignal.clear()
        val tracker = ArtworkChangeTracker()
        assertEquals(ArtworkChangeSource.MANUAL, tracker.consume())
        tracker.markSwipe()
        assertEquals(ArtworkChangeSource.SWIPE, tracker.consume())
        // The mark is spent: the next change is manual again.
        assertEquals(ArtworkChangeSource.MANUAL, tracker.consume())
        tracker.onPosition(positionMs = 200_000, durationMs = 201_000)
        assertEquals(ArtworkChangeSource.AUTO, tracker.consume())
        assertEquals(ArtworkChangeSource.MANUAL, tracker.consume())
        // Far from the end, or an unknown duration, is not an automatic advance.
        tracker.onPosition(positionMs = 30_000, durationMs = 201_000)
        tracker.onPosition(positionMs = 5_000, durationMs = 0)
        assertEquals(ArtworkChangeSource.MANUAL, tracker.consume())
    }

    @Test
    fun twoTransitionsWatchingOneChangeGetTheSameAnswer() {
        // Immersive mode composes the card's transition and the expanded art's transition together.
        ManualSkipSignal.clear()
        val tracker = ArtworkChangeTracker()
        tracker.markSwipe(direction = -1)
        val first = tracker.consumeChangeFor("a#1")
        val second = tracker.consumeChangeFor("a#1")
        assertEquals(ArtworkChangeSource.SWIPE, first.source)
        assertEquals(-1, first.swipeDirection)
        assertEquals(first, second)
        // The next track change is its own change: the swipe mark was spent by the first one.
        val next = tracker.consumeChangeFor("b#2")
        assertEquals(ArtworkChangeSource.MANUAL, next.source)
        assertEquals(null, next.swipeDirection)
        assertEquals(next, tracker.consumeChangeFor("b#2"))
    }

    @Test
    fun aChangeWithoutAKeyIsNeverShared() {
        ManualSkipSignal.clear()
        val tracker = ArtworkChangeTracker()
        tracker.markSwipe()
        assertEquals(ArtworkChangeSource.SWIPE, tracker.consumeChangeFor(null).source)
        assertEquals(ArtworkChangeSource.MANUAL, tracker.consumeChangeFor(null).source)
    }
}

class ArtworkDriverSelectionTest {
    @Test
    fun manualSkipAndAutomaticAdvanceUseTheSameEffectPlan() {
        assertEquals(ArtworkDriver.MANUAL_SKIP, selectArtworkDriver(ArtworkChangeSource.MANUAL, mixActive = false))
        assertEquals(ArtworkDriver.NATURAL, selectArtworkDriver(ArtworkChangeSource.AUTO, mixActive = false))
        assertEquals(
            listOf(DriverStep.WaitForArt(SONG_CHANGE_ART_WAIT_MAX_MS), DriverStep.Tween(1f, SongChangeEffect.SOFT_COLOURS.durationMs)),
            planDriverSteps(ArtworkDriver.MANUAL_SKIP, SongChangeEffect.SOFT_COLOURS),
        )
        assertEquals(
            planDriverSteps(ArtworkDriver.MANUAL_SKIP, SongChangeEffect.SOFT_COLOURS),
            planDriverSteps(ArtworkDriver.NATURAL, SongChangeEffect.SOFT_COLOURS),
        )
    }

    @Test
    fun crossfadeFollowsTheMixForManualAndAutomaticChanges() {
        assertEquals(ArtworkDriver.MIX, selectArtworkDriver(ArtworkChangeSource.MANUAL, mixActive = true))
        assertEquals(ArtworkDriver.MIX, selectArtworkDriver(ArtworkChangeSource.AUTO, mixActive = true))
        assertTrue(planDriverSteps(ArtworkDriver.MIX, SongChangeEffect.SOFT_COLOURS).isEmpty())
        assertTrue(planDriverSteps(ArtworkDriver.NONE, SongChangeEffect.SOFT_COLOURS).isEmpty())
    }

    @Test
    fun eachEffectRunsItsOwnDurationFromChangeJs() {
        assertEquals(
            mapOf(
                SongChangeEffect.WET_INK to 900,
                SongChangeEffect.PRINT_DOTS to 820,
                SongChangeEffect.THICK_GLASS to 624,
                SongChangeEffect.SOFT_COLOURS to 950,
            ),
            SongChangeEffect.entries.associateWith { it.durationMs },
        )
        for (effect in SongChangeEffect.entries) {
            val steps = planDriverSteps(ArtworkDriver.MANUAL_SKIP, effect)
            assertEquals(SONG_CHANGE_ART_WAIT_MAX_MS, (steps.first() as DriverStep.WaitForArt).maxMs, "$effect")
            assertEquals(effect.durationMs, (steps.last() as DriverStep.Tween).durationMs, "$effect")
        }
    }

    @Test
    fun plansResumeFromAMidSessionPosition() {
        val effect = SongChangeEffect.WET_INK
        assertEquals(
            listOf(DriverStep.Tween(1f, (effect.durationMs * 0.5f).toInt())),
            planDriverSteps(ArtworkDriver.MANUAL_SKIP, effect, fromProgress = 0.5f, waitForArt = false),
        )
    }
}

class ManualSkipSignalTest {
    @Test
    fun theMarkIsSpentByTheChangeItBelongsTo() {
        ManualSkipSignal.clear()
        assertFalse(ManualSkipSignal.consume())
        ManualSkipSignal.mark()
        assertTrue(ManualSkipSignal.consume())
        assertFalse(ManualSkipSignal.consume())
    }

    @Test
    fun skipInTheLastSecondsOfATrackStaysManual() {
        ManualSkipSignal.clear()
        val tracker = ArtworkChangeTracker()
        tracker.onPosition(positionMs = 200_500, durationMs = 201_000)
        ManualSkipSignal.mark()
        assertEquals(ArtworkChangeSource.MANUAL, tracker.consume())
    }

    @Test
    fun anUnmarkedChangeAfterTheTrackEndIsAutomatic() {
        ManualSkipSignal.clear()
        val tracker = ArtworkChangeTracker()
        tracker.onPosition(positionMs = 200_500, durationMs = 201_000)
        assertEquals(ArtworkChangeSource.AUTO, tracker.consume())
    }

    @Test
    fun aSwipeStillWinsWhenThePlayerAlsoMarkedASkip() {
        ManualSkipSignal.clear()
        val tracker = ArtworkChangeTracker()
        tracker.markSwipe()
        ManualSkipSignal.mark()
        assertEquals(ArtworkChangeSource.SWIPE, tracker.consume())
        // Both marks were spent.
        assertEquals(ArtworkChangeSource.MANUAL, tracker.consume())
    }
}

class MixChangeGateTest {
    @Test
    fun aChangeDuringTheCrossfadeBelongsToTheMix() {
        val gate = MixChangeGate()
        gate.onMixStart()
        assertTrue(gate.routesToMix(mixInProgress = true, nowMs = 100))
    }

    @Test
    fun noMixMeansNoMixRouting() {
        assertFalse(MixChangeGate().routesToMix(mixInProgress = false, nowMs = 100))
    }

    @Test
    fun aSkipSoonAfterACrossfadeGetsItsOwnTransition() {
        val gate = MixChangeGate()
        gate.onMixStart()
        // The crossfade's own track change arrived while it ran.
        assertTrue(gate.routesToMix(mixInProgress = true, nowMs = 500))
        gate.onMixEnd(nowMs = 4_000)
        // The user taps Next one second later: normal transition, not MIX.
        assertFalse(gate.routesToMix(mixInProgress = false, nowMs = 5_000))
        assertFalse(gate.routesToMix(mixInProgress = false, nowMs = 5_100))
    }

    @Test
    fun aLateTrackChangeOfTheMixIsClaimedOnceAndOnlyInsideTheWindow() {
        val gate = MixChangeGate()
        gate.onMixStart()
        gate.onMixEnd(nowMs = 4_000)
        assertTrue(gate.routesToMix(mixInProgress = false, nowMs = 4_800))
        // Claimed: the next change is normal.
        assertFalse(gate.routesToMix(mixInProgress = false, nowMs = 4_900))

        val late = MixChangeGate()
        late.onMixStart()
        late.onMixEnd(nowMs = 4_000)
        assertFalse(late.routesToMix(mixInProgress = false, nowMs = 6_000))
    }

    @Test
    fun aNewCrossfadeArmsTheGateAgain() {
        val gate = MixChangeGate()
        gate.onMixStart()
        assertTrue(gate.routesToMix(mixInProgress = true, nowMs = 100))
        gate.onMixEnd(nowMs = 200)
        gate.onMixStart()
        gate.onMixEnd(nowMs = 9_000)
        assertTrue(gate.routesToMix(mixInProgress = false, nowMs = 9_500))
    }
}

class MixWallClockTest {
    @Test
    fun progressNeverRunsBackwardsWithinOneCrossfade() {
        var progress = 0f
        var mix = 0f
        // A dipping progress sample (below the restart drop) must not move progress back.
        for (next in listOf(0.1f, 0.3f, 0.29f, 0.5f, 0.49f, 0.76f, 0.75f, 0.95f, 1f)) {
            val updated = nextMixProgress(progress, mix, next)
            assertTrue(updated >= progress, "progress went back at $next: $progress -> $updated")
            progress = updated
            mix = next
        }
        assertEquals(1f, progress)
    }

    @Test
    fun aReversedProgressReadingCannotPlayTheTimelineBackwards() {
        // The engine's own progress is used, so a flip never turns 0.6 into 0.4. If it did, progress holds.
        assertEquals(0.6f, nextMixProgress(0.6f, 0.6f, 0.4f))
    }

    @Test
    fun aNewCrossfadeStartsOver() {
        assertEquals(0f, nextMixProgress(0.98f, 0.99f, 0f))
    }
}
