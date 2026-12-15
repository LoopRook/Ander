/*
 * MetroLoop (Metrolist fork), GPL-3.0.
 * T87: the Full song reducer. Invented songs only.
 */

package com.metrolist.shared.ui.metroloop.home.sound

import com.metrolist.shared.model.ArtistTiny
import com.metrolist.shared.model.SongItem
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class FullSongTest {
    private fun song(id: String) = SongItem(id, "Song $id", null, listOf(ArtistTiny("UCA", "A")), null, duration = 200)

    private fun start(
        id: String = "a",
        artist: String = "UC1",
        allowed: Boolean = true,
        playing: Boolean = true,
        hasQueue: Boolean = true,
    ) = FullSongEvent.Start(artist, song(id), allowed, playing, hasQueue)

    private fun run(
        model: FullSongModel,
        vararg events: FullSongEvent,
    ): Pair<FullSongModel, List<FullSongEffect>> {
        var current = model
        val effects = ArrayList<FullSongEffect>()
        for (event in events) {
            val step = reduceFullSong(current, event)
            current = step.model
            effects += step.effects
        }
        return current to effects
    }

    @Test
    fun startKeepsTheQueueThenPlaysTheOneSong() {
        val (model, effects) = run(FullSongModel(), start(playing = true))
        assertEquals(listOf(FullSongEffect.KeepQueue(wasPlaying = true), FullSongEffect.PlayFull(song("a"))), effects)
        assertTrue(model.active)
        assertTrue(model.kept)
        assertEquals("UC1", model.artistId)
        assertEquals(song("a"), model.song)
    }

    @Test
    fun startRemembersThatTheMusicWasPaused() {
        val (model, effects) = run(FullSongModel(), start(playing = false))
        assertEquals(FullSongEffect.KeepQueue(wasPlaying = false), effects.first())
        assertFalse(model.keptWasPlaying)
    }

    @Test
    fun startWithNoQueueKeepsNothingAndHasNothingToReturnTo() {
        val (model, effects) = run(FullSongModel(), start(hasQueue = false))
        assertEquals(listOf<FullSongEffect>(FullSongEffect.PlayFull(song("a"))), effects)
        assertTrue(model.active)
        assertFalse(model.kept)
        val (after, ending) = run(model, FullSongEvent.SongEnded(stopAfterSong = false))
        assertFalse(after.active)
        assertTrue(ending.isEmpty())
    }

    @Test
    fun theEndReturnsTheQueueOnce() {
        val (model, effects) = run(FullSongModel(), start(playing = true), FullSongEvent.SongEnded(false), FullSongEvent.SongEnded(false))
        assertEquals(
            listOf(
                FullSongEffect.KeepQueue(true),
                FullSongEffect.PlayFull(song("a")),
                FullSongEffect.ReturnKept(play = true),
            ),
            effects,
        )
        assertEquals(FullSongModel(), model)
    }

    @Test
    fun theOwnersNextReturnsTheQueueOnce() {
        val (model, effects) =
            run(FullSongModel(), start(), FullSongEvent.OwnerNext, FullSongEvent.OwnerNext, FullSongEvent.SongEnded(false))
        assertEquals(1, effects.count { it is FullSongEffect.ReturnKept })
        assertEquals(FullSongModel(), model)
    }

    @Test
    fun aQueueThatWasPausedComesBackPaused() {
        val (_, effects) = run(FullSongModel(), start(playing = false), FullSongEvent.SongEnded(false))
        assertEquals(FullSongEffect.ReturnKept(play = false), effects.last())
        val (_, next) = run(FullSongModel(), start(playing = false), FullSongEvent.OwnerNext)
        assertEquals(FullSongEffect.ReturnKept(play = false), next.last())
    }

    @Test
    fun theSleepTimerAtTheEndOfTheSongReturnsTheQueuePaused() {
        val (_, effects) = run(FullSongModel(), start(playing = true), FullSongEvent.SongEnded(stopAfterSong = true))
        assertEquals(FullSongEffect.ReturnKept(play = false), effects.last())
    }

    @Test
    fun aReplacedOrEditedQueueDropsTheKeptQueueAndTheOwnersChoiceWins() {
        val (model, effects) =
            run(FullSongModel(), start(), FullSongEvent.QueueChanged, FullSongEvent.SongEnded(false), FullSongEvent.OwnerNext)
        assertEquals(
            listOf(FullSongEffect.KeepQueue(true), FullSongEffect.PlayFull(song("a")), FullSongEffect.DropKept),
            effects,
        )
        assertEquals(FullSongModel(), model)
    }

    @Test
    fun aQueueChangeWithNoFullSongDoesNothing() {
        val (model, effects) = run(FullSongModel(), FullSongEvent.QueueChanged)
        assertEquals(FullSongModel(), model)
        assertTrue(effects.isEmpty())
    }

    @Test
    fun aSecondFullSongReplacesTheSongAndStillReturnsToTheOriginalQueue() {
        val (model, effects) =
            run(FullSongModel(), start("a", "UC1", playing = true), start("b", "UC2", playing = false), FullSongEvent.SongEnded(false))
        assertEquals(1, effects.count { it is FullSongEffect.KeepQueue })
        assertEquals(
            listOf(FullSongEffect.PlayFull(song("a")), FullSongEffect.PlayFull(song("b"))),
            effects.filterIsInstance<FullSongEffect.PlayFull>(),
        )
        assertEquals(FullSongEffect.ReturnKept(play = true), effects.last())
        assertEquals(FullSongModel(), model)
    }

    @Test
    fun theSecondFullSongIsTheOneShownUntilTheReturn() {
        val (model, _) = run(FullSongModel(), start("a", "UC1"), start("b", "UC2", playing = false))
        assertEquals("UC2", model.artistId)
        assertEquals(song("b"), model.song)
        assertTrue(model.keptWasPlaying)
    }

    @Test
    fun whileCastingOrInAListenTogetherRoomTheButtonPlaysTheSongTheNormalWayAndKeepsNothing() {
        val (model, effects) = run(FullSongModel(), start(allowed = false))
        assertEquals(listOf<FullSongEffect>(FullSongEffect.PlayNormally(song("a"))), effects)
        assertEquals(FullSongModel(), model)
    }

    @Test
    fun castingOrAListenTogetherRoomStartingMergesTheKeptQueueIntoTheLiveOneAndNeverDropsIt() {
        val (model, effects) = run(FullSongModel(), start(), FullSongEvent.ClipsAllowed(false), FullSongEvent.SongEnded(false))
        assertEquals(FullSongEffect.MergeKept, effects.last())
        assertEquals(0, effects.count { it is FullSongEffect.ReturnKept })
        assertEquals(0, effects.count { it == FullSongEffect.DropKept })
        assertEquals(FullSongModel(), model)
    }

    @Test
    fun castingStartingWithNothingKeptJustEndsTheFullSongState() {
        val (model, effects) = run(FullSongModel(), start(hasQueue = false), FullSongEvent.ClipsAllowed(false))
        assertEquals(listOf<FullSongEffect>(FullSongEffect.PlayFull(song("a"))), effects)
        assertEquals(FullSongModel(), model)
    }

    @Test
    fun aFullSongThatCannotPlayReturnsTheKeptQueuePausedAndClearsTheState() {
        val (model, effects) = run(FullSongModel(), start(playing = true), FullSongEvent.Failed, FullSongEvent.Failed)
        assertEquals(FullSongEffect.ReturnKept(play = false, afterFailure = true), effects.last())
        assertEquals(1, effects.count { it is FullSongEffect.ReturnKept })
        assertEquals(FullSongModel(), model)
    }

    @Test
    fun aFailureWithNoQueueBeforeLeavesTheOneSongQueueMarkedAsNotTheOwners() {
        val (model, effects) = run(FullSongModel(), start(hasQueue = false), FullSongEvent.Failed)
        assertEquals(1, effects.size)
        assertFalse(model.active)
        assertTrue(model.leftover)
    }

    @Test
    fun withNoQueueBeforeTheEndLeavesTheOneSongQueueMarkedUntilTheOwnerChangesTheQueue() {
        val (ended, _) = run(FullSongModel(), start(hasQueue = false), FullSongEvent.SongEnded(false))
        assertFalse(ended.active)
        assertTrue(ended.leftover)
        val (after, effects) = run(ended, FullSongEvent.QueueChanged)
        assertEquals(FullSongModel(), after)
        assertTrue(effects.isEmpty())
        val (next, _) = run(FullSongModel(), start(hasQueue = false), FullSongEvent.OwnerNext)
        assertTrue(next.leftover)
    }

    @Test
    fun aFullSongAfterALeftoverQueueStartsFresh() {
        val leftover = FullSongModel(leftover = true)
        val (model, effects) = run(leftover, start(hasQueue = false))
        assertTrue(model.active)
        assertFalse(model.leftover)
        assertEquals(listOf<FullSongEffect>(FullSongEffect.PlayFull(song("a"))), effects)
    }

    @Test
    fun aKeptQueueOlderThanTheNormalSavedQueueIsIgnored() {
        assertTrue(keptQueueIsFresh(keptSavedAtMs = 2_000, normalSavedAtMs = 1_000))
        assertFalse("a tie goes to the normal queue", keptQueueIsFresh(keptSavedAtMs = 1_000, normalSavedAtMs = 1_000))
        assertFalse(keptQueueIsFresh(keptSavedAtMs = 999, normalSavedAtMs = 1_000))
        assertTrue(keptQueueIsFresh(keptSavedAtMs = 5, normalSavedAtMs = 0))
        assertFalse(keptQueueIsFresh(keptSavedAtMs = 0, normalSavedAtMs = 1))
    }

    @Test
    fun clipsComingBackOrStayingAllowedChangesNothing() {
        val (model, effects) = run(FullSongModel(), start(), FullSongEvent.ClipsAllowed(true))
        assertTrue(model.active && model.kept)
        assertEquals(2, effects.size)
    }

    @Test
    fun aNormalPlayAfterAStaleModelReturnsTheKeptQueueFirstSoNothingIsLost() {
        val stale = FullSongModel(active = true, artistId = "UC1", song = song("a"), kept = true, keptWasPlaying = true)
        val (model, effects) = run(stale, start("b", allowed = false))
        assertEquals(listOf(FullSongEffect.ReturnKept(play = false), FullSongEffect.PlayNormally(song("b"))), effects)
        assertEquals(FullSongModel(), model)
    }

    // The edit watch: what counts as the owner changing the one-song queue.

    @Test
    fun theSameQueueIsNotAnEdit() {
        assertFalse(fullSongQueueChanged(listOf(7L), listOf(7L)))
    }

    @Test
    fun everyKindOfEditIsAChange() {
        assertTrue(fullSongQueueChanged(listOf(7L), listOf(7L, 8L)), "add")
        assertTrue(fullSongQueueChanged(listOf(7L), listOf(8L, 7L)), "play next")
        assertTrue(fullSongQueueChanged(listOf(7L), emptyList()), "remove")
        assertTrue(fullSongQueueChanged(listOf(7L, 8L), listOf(8L, 7L)), "reorder")
        assertTrue(fullSongQueueChanged(listOf(7L), listOf(9L)), "replaced")
    }
}
