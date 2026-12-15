/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 *
 * MetroLoop (Metrolist fork), GPL-3.0. Lyric styles after Obsidian Music v3.5.1
 * by Varun (github.com/Varun7009): playback position to ring state for the Timeline style.
 * Re-implemented from recorded parameters (1800 ms gap rule, 0.72 word fraction, instrumental window);
 * no Obsidian source copied.
 */

package com.metrolist.shared.ui.metroloop.lyrics.timeline

import kotlin.math.max
import kotlin.math.min

/**
 * Turns a playback position into a [TimelinePlaybackSample]: which phrase and word the ring is on, how far it
 * has glided, and how far along the connector to the next phrase it is.
 *
 * Pure and allocation-light: one binary search per call, so a song with thousands of phrases costs the same as one
 * with ten. Every output depends only on [phrases] and the position, so it is safe to call from any frame, in any
 * order (seeking back and forth gives the same answers as playing).
 */
class TimelineInterpolator(
    private val phrases: List<TimelinePhrase>,
) {
    private val starts = LongArray(phrases.size) { phrases[it].startMs }

    // Before the first phrase the ring waits on the word it will start on.
    private val leadIn =
        phrases.firstOrNull()?.let { first ->
            val entry = entryWordIndex(first.words)
            TimelinePlaybackSample.LeadIn.copy(activeWordIndex = entry, nextWordIndex = entry + 1)
        } ?: TimelinePlaybackSample.LeadIn

    fun sample(positionMs: Long): TimelinePlaybackSample = sample(positionMs.toDouble())

    fun sample(positionMs: Double): TimelinePlaybackSample {
        if (phrases.isEmpty()) return TimelinePlaybackSample.LeadIn
        val pos = if (positionMs.isNaN()) 0.0 else positionMs
        if (pos < starts[0]) return leadIn
        val index = activePhraseIndexAt(pos)
        val phrase = phrases[index]
        val next = phrases.getOrNull(index + 1)
        val phraseEnd = phrase.endMs.toDouble()
        if (next != null && pos >= phraseEnd) return gapSample(index, phrase, next, pos)
        return phraseSample(index, phrase, next, pos)
    }

    /** The last phrase that has started at [positionMs] (0 before the first one). */
    fun activePhraseIndexAt(positionMs: Double): Int {
        var lo = 0
        var hi = starts.size - 1
        var found = 0
        while (lo <= hi) {
            val mid = (lo + hi) ushr 1
            if (starts[mid] <= positionMs) {
                found = mid
                lo = mid + 1
            } else {
                hi = mid - 1
            }
        }
        return found
    }

    // T100: own design goes here.
    private fun gapSample(
        index: Int,
        phrase: TimelinePhrase,
        next: TimelinePhrase,
        pos: Double,
    ): TimelinePlaybackSample {
        TODO("T100")
    }

    // T100: own design goes here.
    private fun phraseSample(
        index: Int,
        phrase: TimelinePhrase,
        next: TimelinePhrase?,
        pos: Double,
    ): TimelinePlaybackSample {
        TODO("T100")
    }

    // T100: own design goes here.
    private fun tailConnector(
        phrase: TimelinePhrase,
        word: TimelineWord,
        next: TimelinePhrase,
        pos: Double,
        glide: Double,
    ): Double {
        TODO("T100")
    }

    /**
     * The word sung at [pos]: the last word that has started. Before the first word starts it is the word the phrase starts
     * on ([entryWordIndex]), so the ring does not wait on a word that is passed over the moment singing begins.
     */
    private fun activeWordIndexAt(
        words: List<TimelineWord>,
        pos: Double,
    ): Int {
        if (words.isEmpty()) return 0
        if (pos < words[0].startMs) return entryWordIndex(words)
        var lo = 0
        var hi = words.size - 1
        var found = 0
        while (lo <= hi) {
            val mid = (lo + hi) ushr 1
            if (words[mid].startMs <= pos) {
                found = mid
                lo = mid + 1
            } else {
                hi = mid - 1
            }
        }
        return found
    }

    /** The word a phrase starts on: its first word, or the last of the words that start with it (T34 keeps such words in order). */
    private fun entryWordIndex(words: List<TimelineWord>): Int {
        if (words.isEmpty()) return 0
        var k = 0
        while (k + 1 < words.size && words[k + 1].startMs <= words[0].startMs) k++
        return k
    }

    companion object {


        private fun clamp01(v: Double): Double = if (v.isNaN()) 0.0 else v.coerceIn(0.0, 1.0)
    }
}
