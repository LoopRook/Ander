/*
 * MetroLoop (Metrolist fork), GPL-3.0.
 * T85: the small decisions the playback service makes about a clip, kept here as plain functions so they can be tested.
 */

package com.metrolist.shared.ui.metroloop.home.sound

/**
 * The play value the saved playback state records. [clipKeepsMusicOn] is true while a clip holds the music paused or is
 * giving it back and it is not playing yet. With no clip involved it is exactly what Metrolist did before.
 */
fun savedPlayWhenReady(
    playingAtStop: Boolean?,
    pendingContinuePlayback: Boolean,
    clipKeepsMusicOn: Boolean,
): Boolean? = playingAtStop ?: if (pendingContinuePlayback || clipKeepsMusicOn) true else null

/** The playing state a cast hand-off reads. With no clip involved it is exactly the player's own "is playing". */
fun handoverPlaying(
    isPlaying: Boolean,
    clipKeepsMusicOn: Boolean,
): Boolean = isPlaying || clipKeepsMusicOn

/** Whether the music counts as wanting to play for "keep paused on song change": music a clip keeps on counts as playing. */
fun playbackRequestedCountingClip(
    wantsPlayback: Boolean,
    clipKeepsMusicOn: Boolean,
): Boolean = wantsPlayback || clipKeepsMusicOn

/**
 * Reads a value that depends on whether a clip holds the music, and only then reports the owner's move, because the move ends
 * the clip and the hold with it. The order is the whole point: the other way round the read sees the music as paused.
 */
inline fun <T> readThenReportMove(
    read: () -> T,
    report: () -> Unit,
): T {
    val value = read()
    report()
    return value
}
