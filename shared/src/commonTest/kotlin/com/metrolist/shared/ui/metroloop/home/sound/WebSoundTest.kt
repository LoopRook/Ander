/*
 * MetroLoop (Metrolist fork), GPL-3.0.
 * T85: the clip state machine. Invented songs only.
 */

package com.metrolist.shared.ui.metroloop.home.sound

import com.metrolist.shared.model.ArtistTiny
import com.metrolist.shared.model.SongItem
import com.metrolist.shared.ui.metroloop.home.picks.Sample
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class WebSoundTest {
    private fun sample(
        id: String,
        startMs: Long = 60_000,
        lengthMs: Long = 15_000,
    ) = Sample(SongItem(id, "Song $id", null, listOf(ArtistTiny("UCA", "A")), null, duration = 200), startMs, lengthMs)

    private fun run(
        model: ClipModel,
        vararg events: ClipEvent,
    ): Pair<ClipModel, List<ClipEffect>> {
        var current = model
        val all = ArrayList<ClipEffect>()
        for (event in events) {
            val step = reduceClip(current, event)
            current = step.model
            all += step.effects
        }
        return current to all
    }

    private fun pauses(effects: List<ClipEffect>) = effects.count { it == ClipEffect.PauseMusic }

    private fun resumes(effects: List<ClipEffect>) = effects.count { it == ClipEffect.ResumeMusic }

    private fun starts(effects: List<ClipEffect>) = effects.filterIsInstance<ClipEffect.StartClip>()

    @Test
    fun aTapPausesTheMusicThenStartsTheClip() {
        val (model, effects) = run(ClipModel(), ClipEvent.Play("UC1", sample("a"), musicPlaying = true))
        assertEquals(ClipPhase.LOADING, model.state.phase)
        assertEquals("UC1", model.state.artistId)
        assertEquals(60_000, model.state.startMs)
        assertEquals(15_000, model.state.lengthMs)
        assertEquals(ClipEffect.PauseMusic, effects[0])
        assertTrue(effects[1] is ClipEffect.StartClip)
        assertEquals(2, effects.size)
    }

    @Test
    fun readyMovesToPlayingAndTheEndGivesTheMusicBackOnce() {
        val start = reduceClip(ClipModel(), ClipEvent.Play("UC1", sample("a"), musicPlaying = true))
        val token = starts(start.effects).single().token
        val (model, effects) = run(start.model, ClipEvent.Ready(token), ClipEvent.Ended(token), ClipEvent.Ended(token))
        assertEquals(ClipPhase.IDLE, model.state.phase)
        assertEquals(null, model.state.artistId)
        assertEquals(1, resumes(effects))
    }

    @Test
    fun threeRapidTapsPauseOnceAndReturnOnceAndOnlyTheLastClipCounts() {
        val a = reduceClip(ClipModel(), ClipEvent.Play("UC1", sample("a"), musicPlaying = true))
        val tokenA = starts(a.effects).single().token
        // The music is already paused by the first tap, so the later taps see it as not playing.
        val b = reduceClip(a.model, ClipEvent.Play("UC2", sample("b"), musicPlaying = false))
        val tokenB = starts(b.effects).single().token
        val c = reduceClip(b.model, ClipEvent.Play("UC3", sample("c"), musicPlaying = false))
        val tokenC = starts(c.effects).single().token
        assertEquals(0, pauses(b.effects))
        assertEquals(0, pauses(c.effects))
        assertTrue(tokenA != tokenB && tokenB != tokenC)
        assertEquals("UC3", c.model.state.artistId)

        // Answers for the first two clips arrive late: no sound, no state change, no music back.
        val (late, lateEffects) = run(c.model, ClipEvent.Ready(tokenA), ClipEvent.Ended(tokenB), ClipEvent.Failed(tokenA))
        assertEquals(c.model, late)
        assertTrue(lateEffects.isEmpty())

        val (end, endEffects) = run(late, ClipEvent.Ready(tokenC), ClipEvent.Ended(tokenC))
        assertEquals(ClipPhase.IDLE, end.state.phase)
        assertEquals(1, resumes(endEffects))
    }

    @Test
    fun musicThatWasPausedStaysPaused() {
        val a = reduceClip(ClipModel(), ClipEvent.Play("UC1", sample("a"), musicPlaying = false))
        assertEquals(0, pauses(a.effects))
        val token = starts(a.effects).single().token
        val (model, effects) = run(a.model, ClipEvent.Ready(token), ClipEvent.Ended(token))
        assertEquals(0, resumes(effects))
        assertEquals(ClipPhase.IDLE, model.state.phase)
    }

    @Test
    fun theOwnerStartingTheMusicEndsTheClipAndNothingPausesItAgain() {
        val a = reduceClip(ClipModel(), ClipEvent.Play("UC1", sample("a"), musicPlaying = true))
        val token = starts(a.effects).single().token
        val (model, effects) = run(a.model, ClipEvent.Ready(token), ClipEvent.MusicStarted, ClipEvent.Ended(token), ClipEvent.Stop)
        assertEquals(ClipPhase.IDLE, model.state.phase)
        assertEquals(listOf<ClipEffect>(ClipEffect.StopClip), effects)
        assertEquals(0, resumes(effects))
        assertEquals(0, pauses(effects))
    }

    @Test
    fun theOwnerStartingPausedMusicDuringAClipEndsTheClipToo() {
        val a = reduceClip(ClipModel(), ClipEvent.Play("UC1", sample("a"), musicPlaying = false))
        val (model, effects) = run(a.model, ClipEvent.MusicStarted)
        assertEquals(ClipPhase.IDLE, model.state.phase)
        assertEquals(listOf<ClipEffect>(ClipEffect.StopClip), effects)
    }

    @Test
    fun theMusicStartingWhileNoClipPlaysChangesNothing() {
        val (model, effects) = run(ClipModel(), ClipEvent.MusicStarted)
        assertEquals(ClipModel(), model)
        assertTrue(effects.isEmpty())
    }

    @Test
    fun aLoadTimeoutEndsTheClipAndGivesTheMusicBack() {
        val a = reduceClip(ClipModel(), ClipEvent.Play("UC1", sample("a"), musicPlaying = true))
        val token = starts(a.effects).single().token
        val (model, effects) = run(a.model, ClipEvent.LoadTimedOut(token))
        assertEquals(ClipPhase.IDLE, model.state.phase)
        assertEquals(1, resumes(effects))
        assertTrue(ClipEffect.StopClip in effects)
    }

    @Test
    fun aTimeoutThatArrivesAfterTheClipStartedIsIgnored() {
        val a = reduceClip(ClipModel(), ClipEvent.Play("UC1", sample("a"), musicPlaying = true))
        val token = starts(a.effects).single().token
        val (model, effects) = run(a.model, ClipEvent.Ready(token), ClipEvent.LoadTimedOut(token))
        assertEquals(ClipPhase.PLAYING, model.state.phase)
        assertTrue(effects.isEmpty())
    }

    @Test
    fun losingTheAudioFocusEndsTheClipAndDoesNotGiveTheMusicBack() {
        val a = reduceClip(ClipModel(), ClipEvent.Play("UC1", sample("a"), musicPlaying = true))
        val token = starts(a.effects).single().token
        val (model, effects) = run(a.model, ClipEvent.Ready(token), ClipEvent.FocusLost(token), ClipEvent.Stop, ClipEvent.Ended(token))
        assertEquals(ClipPhase.IDLE, model.state.phase)
        assertEquals(0, resumes(effects))
        assertEquals(listOf<ClipEffect>(ClipEffect.StopClip), effects)
    }

    @Test
    fun aFailedClipGivesTheMusicBack() {
        val a = reduceClip(ClipModel(), ClipEvent.Play("UC1", sample("a"), musicPlaying = true))
        val token = starts(a.effects).single().token
        val (_, effects) = run(a.model, ClipEvent.Failed(token))
        assertEquals(1, resumes(effects))
    }

    @Test
    fun stoppingTwiceResumesOnce() {
        val a = reduceClip(ClipModel(), ClipEvent.Play("UC1", sample("a"), musicPlaying = true))
        val (model, effects) = run(a.model, ClipEvent.Stop, ClipEvent.Stop)
        assertEquals(ClipPhase.IDLE, model.state.phase)
        assertEquals(1, resumes(effects))
        assertEquals(1, effects.count { it == ClipEffect.StopClip })
    }

    @Test
    fun aClipThatEndedBeforeItsAnswerArrivesNeverMakesASound() {
        val a = reduceClip(ClipModel(), ClipEvent.Play("UC1", sample("a"), musicPlaying = true))
        val token = starts(a.effects).single().token
        val (model, effects) = run(a.model, ClipEvent.Stop, ClipEvent.Ready(token))
        assertEquals(ClipPhase.IDLE, model.state.phase)
        assertEquals(0, starts(effects).size)
    }

    @Test
    fun aSecondRoundOfTapsPausesAgain() {
        val a = reduceClip(ClipModel(), ClipEvent.Play("UC1", sample("a"), musicPlaying = true))
        val ended = reduceClip(a.model, ClipEvent.Stop)
        val again = reduceClip(ended.model, ClipEvent.Play("UC2", sample("b"), musicPlaying = true))
        assertEquals(1, pauses(again.effects))
        val tokenOne = starts(a.effects).single().token
        val tokenTwo = starts(again.effects).single().token
        assertTrue(tokenOne != tokenTwo)
    }

    @Test
    fun castingOrListenTogetherGivesNoClip() {
        val off = reduceClip(ClipModel(), ClipEvent.ClipsAllowed(false))
        assertEquals(false, off.model.state.clipsAllowed)
        val tap = reduceClip(off.model, ClipEvent.Play("UC1", sample("a"), musicPlaying = true))
        assertEquals(off.model, tap.model)
        assertTrue(tap.effects.isEmpty())
        val on = reduceClip(tap.model, ClipEvent.ClipsAllowed(true))
        assertEquals(true, on.model.state.clipsAllowed)
        assertEquals(1, starts(reduceClip(on.model, ClipEvent.Play("UC1", sample("a"), musicPlaying = false)).effects).size)
    }

    @Test
    fun castingOrListenTogetherStartingMidClipEndsTheClipAndGivesTheMusicBackAsItWas() {
        val a = reduceClip(ClipModel(), ClipEvent.Play("UC1", sample("a"), musicPlaying = true))
        val (model, effects) = run(a.model, ClipEvent.ClipsAllowed(false))
        assertEquals(ClipPhase.IDLE, model.state.phase)
        assertEquals(false, model.state.clipsAllowed)
        assertEquals(listOf(ClipEffect.StopClip, ClipEffect.ResumeMusic), effects)
    }

    @Test
    fun castingStartingMidClipWhenTheMusicWasPausedLeavesItPaused() {
        val a = reduceClip(ClipModel(), ClipEvent.Play("UC1", sample("a"), musicPlaying = false))
        val (model, effects) = run(a.model, ClipEvent.ClipsAllowed(false))
        assertEquals(ClipPhase.IDLE, model.state.phase)
        assertEquals(listOf<ClipEffect>(ClipEffect.StopClip), effects)
    }

    @Test
    fun anExplicitPauseByTheOwnerEndsTheClipAndTheMusicStaysPaused() {
        // A headset pause key, the sleep timer, pause on mute: all arrive as the owner pausing a music that is already paused.
        val a = reduceClip(ClipModel(), ClipEvent.Play("UC1", sample("a"), musicPlaying = true))
        val token = starts(a.effects).single().token
        val (model, effects) = run(a.model, ClipEvent.Ready(token), ClipEvent.OwnerPaused, ClipEvent.Ended(token), ClipEvent.Stop)
        assertEquals(ClipPhase.IDLE, model.state.phase)
        assertEquals(listOf<ClipEffect>(ClipEffect.StopClip), effects)
        assertEquals(false, model.holdingMusic)
    }

    @Test
    fun anOwnerPauseWhileNoClipPlaysChangesNothing() {
        val (model, effects) = run(ClipModel(), ClipEvent.OwnerPaused, ClipEvent.OwnerMoved)
        assertEquals(ClipModel(), model)
        assertTrue(effects.isEmpty())
    }

    @Test
    fun theOwnerMovingTheMusicEndsTheClipAndTheMusicCarriesOnIfItWasPlaying() {
        // Next, previous, seek, or another queue: the music was playing before the clip, so it plays from the new place.
        val a = reduceClip(ClipModel(), ClipEvent.Play("UC1", sample("a"), musicPlaying = true))
        val (model, effects) = run(a.model, ClipEvent.OwnerMoved, ClipEvent.OwnerMoved)
        assertEquals(ClipPhase.IDLE, model.state.phase)
        assertEquals(listOf(ClipEffect.StopClip, ClipEffect.ResumeAfterMove), effects)
    }

    @Test
    fun theOwnerMovingPausedMusicLeavesItPaused() {
        val a = reduceClip(ClipModel(), ClipEvent.Play("UC1", sample("a"), musicPlaying = false))
        val (_, effects) = run(a.model, ClipEvent.OwnerMoved)
        assertEquals(listOf<ClipEffect>(ClipEffect.StopClip), effects)
    }

    @Test
    fun theClipHoldsTheMusicOnlyWhileItPausedPlayingMusic() {
        assertEquals(false, ClipModel().holdingMusic)
        val playing = reduceClip(ClipModel(), ClipEvent.Play("UC1", sample("a"), musicPlaying = true))
        assertEquals(true, playing.model.holdingMusic)
        val second = reduceClip(playing.model, ClipEvent.Play("UC2", sample("b"), musicPlaying = false))
        assertEquals(true, second.model.holdingMusic)
        val paused = reduceClip(ClipModel(), ClipEvent.Play("UC1", sample("a"), musicPlaying = false))
        assertEquals(false, paused.model.holdingMusic)
        val ended = reduceClip(playing.model, ClipEvent.Stop)
        assertEquals(false, ended.model.holdingMusic)
    }

    @Test
    fun shuttingDownEndsTheClipWithoutGivingTheMusicBack() {
        val a = reduceClip(ClipModel(), ClipEvent.Play("UC1", sample("a"), musicPlaying = true))
        val (model, effects) = run(a.model, ClipEvent.Shutdown, ClipEvent.Shutdown)
        assertEquals(ClipPhase.IDLE, model.state.phase)
        assertEquals(listOf<ClipEffect>(ClipEffect.StopClip), effects)
        assertEquals(false, model.holdingMusic)
    }

    @Test
    fun aSampleWithNoLengthIsIgnored() {
        val step = reduceClip(ClipModel(), ClipEvent.Play("UC1", sample("a", lengthMs = 0), musicPlaying = true))
        assertEquals(ClipModel(), step.model)
        assertTrue(step.effects.isEmpty())
    }

    @Test
    fun theClipReducerNeverMakesFullSongAPhaseOfItsOwn() {
        // T87: a clip may play over a Full song, so the clip reducer does not refuse it. FULL_SONG is the controller's.
        val (after, effects) = run(ClipModel(), ClipEvent.Play("UC2", sample("b"), musicPlaying = true))
        assertEquals(ClipPhase.LOADING, after.state.phase)
        assertTrue(effects.any { it is ClipEffect.StartClip })
        val (ended, _) = run(after, ClipEvent.MusicReplaced)
        assertEquals(ClipPhase.IDLE, ended.state.phase)
    }

    @Test
    fun clipLengthIsOneOfTheFourChoices() {
        assertEquals(listOf(10, 15, 20, 30), CLIP_SECONDS_CHOICES)
        assertEquals(15, clipSecondsOf(15))
        assertEquals(30, clipSecondsOf(30))
        assertEquals(15, clipSecondsOf(0))
        assertEquals(15, clipSecondsOf(-5))
        assertEquals(15, clipSecondsOf(17))
    }

    @Test
    fun progressIsTheShareOfTheClipPlayed() {
        assertEquals(0f, clipProgress(positionMs = 50_000, startMs = 60_000, lengthMs = 15_000))
        assertEquals(0.5f, clipProgress(positionMs = 67_500, startMs = 60_000, lengthMs = 15_000))
        assertEquals(1f, clipProgress(positionMs = 90_000, startMs = 60_000, lengthMs = 15_000))
        assertEquals(0f, clipProgress(positionMs = 10, startMs = 0, lengthMs = 0))
    }

    @Test
    fun onlyTheOwnersOwnSeeksCountAsMoves() {
        assertTrue(isOwnerSeekSource("other"))
        assertTrue(isOwnerSeekSource("media_session"))
        assertTrue(isOwnerSeekSource("device_connect"))
        assertTrue(isOwnerSeekSource("seek_bar")) // dragging the seek bar
        assertTrue(isOwnerSeekSource("player_skip")) // the skip-back / skip-forward buttons
        assertTrue(isOwnerSeekSource("lyrics_tap")) // tapping a lyrics line
        for (internal in listOf("queue_restore", "recovery", "sponsorblock", "replacement", "silence_skip", "listen_together", "")) {
            assertEquals(false, isOwnerSeekSource(internal), internal)
        }
    }

    @Test
    fun theClipFadesInOver150MsAndOutOver300Ms() {
        assertEquals(0f, clipFade(0, 15_000))
        assertEquals(0.5f, clipFade(75, 15_000))
        assertEquals(1f, clipFade(150, 15_000))
        assertEquals(1f, clipFade(7_000, 15_000))
        assertEquals(1f, clipFade(14_700, 15_000))
        assertEquals(0.5f, clipFade(14_850, 15_000))
        assertEquals(0f, clipFade(15_000, 15_000))
        // A clip shorter than both fades never reaches full volume and never goes below zero.
        assertEquals(0f, clipFade(-10, 15_000))
        assertEquals(0f, clipFade(20_000, 15_000))
    }
}
