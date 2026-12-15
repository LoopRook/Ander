/*
 * MetroLoop (Metrolist fork), GPL-3.0.
 * T85: the service's clip decisions as plain functions.
 */

package com.metrolist.shared.ui.metroloop.home.sound

import kotlin.test.Test
import kotlin.test.assertEquals

class ClipDecisionsTest {
    @Test
    fun theSavedPlayValueSaysPlayingWhileAClipKeepsTheMusicOn() {
        assertEquals(true, savedPlayWhenReady(null, false, true))
        assertEquals(true, savedPlayWhenReady(null, true, false))
        assertEquals(true, savedPlayWhenReady(true, false, false))
        assertEquals(false, savedPlayWhenReady(false, false, true)) // a stop that was already decided wins
    }

    @Test
    fun withNoClipTheSavedPlayValueIsWhatItWasBefore() {
        assertEquals(null, savedPlayWhenReady(null, false, false))
        assertEquals(true, savedPlayWhenReady(null, true, false))
        assertEquals(false, savedPlayWhenReady(false, true, false))
    }

    @Test
    fun theHandoverIsExactlyIsPlayingWhenNoClipIsInvolved() {
        assertEquals(false, handoverPlaying(isPlaying = false, clipKeepsMusicOn = false))
        assertEquals(true, handoverPlaying(isPlaying = true, clipKeepsMusicOn = false))
    }

    @Test
    fun theHandoverCountsHeldOrGivenBackMusic() {
        assertEquals(true, handoverPlaying(isPlaying = false, clipKeepsMusicOn = true))
        assertEquals(true, handoverPlaying(isPlaying = true, clipKeepsMusicOn = true))
    }

    @Test
    fun songChangeCountsMusicTheClipKeepsOn() {
        assertEquals(false, playbackRequestedCountingClip(wantsPlayback = false, clipKeepsMusicOn = false))
        assertEquals(true, playbackRequestedCountingClip(wantsPlayback = false, clipKeepsMusicOn = true))
        assertEquals(true, playbackRequestedCountingClip(wantsPlayback = true, clipKeepsMusicOn = false))
    }

    @Test
    fun theValueIsReadBeforeTheMoveIsReported() {
        val order = ArrayList<String>()
        var held = true
        val value =
            readThenReportMove(
                read = {
                    order += "read"
                    held
                },
                report = {
                    order += "report"
                    held = false // the move ends the clip and the hold
                },
            )
        assertEquals(listOf("read", "report"), order)
        assertEquals(true, value) // keep-paused-on-song-change sees playing music and keeps it playing
        assertEquals(false, held)
    }
}
