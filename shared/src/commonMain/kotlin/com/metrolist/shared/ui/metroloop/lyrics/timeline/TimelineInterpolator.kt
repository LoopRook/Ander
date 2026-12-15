/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 *
 * MetroLoop (Metrolist fork), GPL-3.0. Design by MetroLoop (T100): playback position to ring state for the Timeline style.
 */

package com.metrolist.shared.ui.metroloop.lyrics.timeline

/**
 * Turns a playback position into a [TimelinePlaybackSample]: which phrase and word the ring is on, how far it
 * has glided, and how far along the connector to the next phrase it is.
 *
 * Design: the ring sits on a word's dot while the word is sung (for the last word of a phrase: until shortly before the
 * next phrase), then travels the whole remaining path at one calm speed, arriving at the next phrase's entry word
 * exactly when that phrase starts. Long gaps are rested on the last word: the journey always takes at most
 * [CONNECTOR_TRAVEL_MS] so it never creeps through a silence.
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
            TimelinePlaybackSample.LeadIn.copy(
                activePhraseIndex = 0,
                activeWordIndex = entry,
                nextWordIndex = nextWordIndex(first.words, entry),
                entryWordIndex = entry,
            )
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
        if (positionMs.isNaN()) return 0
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

    private fun gapSample(
        index: Int,
        phrase: TimelinePhrase,
        next: TimelinePhrase,
        pos: Double,
    ): TimelinePlaybackSample = transitionSample(index, phrase, next, pos)

    private fun phraseSample(
        index: Int,
        phrase: TimelinePhrase,
        next: TimelinePhrase?,
        pos: Double,
    ): TimelinePlaybackSample {
        if (next != null) {
            val travelStart = travelStartMs(phrase, next)
            if (pos >= travelStart) return transitionSample(index, phrase, next, pos)
        }
        val words = phrase.words
        if (words.isEmpty()) {
            return TimelinePlaybackSample(
                activePhraseIndex = index,
                activeWordIndex = 0,
                activeWordFraction = 0f,
                wordGlideFraction = 0f,
                phraseRailFraction = 0f,
                connectorFraction = 0f,
                isLeadInBeforeStart = false,
                nextWordIndex = 1,
                entryWordIndex = next?.let { entryWordIndex(it.words) } ?: 0,
            )
        }
        val word = activeWordIndexAt(words, pos)
        val wordFraction = activeWordFractionAt(words, word, pos)
        val glide = glideAt(words, word, pos)
        val rail = railAt(words, word, glide, wordFraction)
        return TimelinePlaybackSample(
            activePhraseIndex = index,
            activeWordIndex = word,
            activeWordFraction = wordFraction.toFloat(),
            wordGlideFraction = glide.toFloat(),
            phraseRailFraction = rail.toFloat(),
            connectorFraction = 0f,
            isLeadInBeforeStart = false,
            nextWordIndex = nextWordIndex(words, word),
            entryWordIndex = next?.let { entryWordIndex(it.words) } ?: 0,
        )
    }

    /**
     * A sample while the ring is leaving [phrase] for [next]. The word and glide fields stay at the values they had
     * when the journey began, so the ring starts from exactly the point it rested on; [connectorFraction] eases over
     * the whole journey from that point to [next]'s entry word.
     */
    private fun transitionSample(
        index: Int,
        phrase: TimelinePhrase,
        next: TimelinePhrase,
        pos: Double,
    ): TimelinePlaybackSample {
        val words = phrase.words
        val nextStart = next.startMs.toDouble()
        val travelStart = travelStartMs(phrase, next)
        val window = nextStart - travelStart
        val raw =
            when {
                window <= 0.0 -> if (pos >= nextStart) 1.0 else 0.0
                else -> clamp01((pos - travelStart) / window)
            }
        val eased = smoothstep(raw)
        val entry = entryWordIndex(next.words)
        if (words.isEmpty()) {
            return TimelinePlaybackSample(
                activePhraseIndex = index,
                activeWordIndex = 0,
                activeWordFraction = 1f,
                wordGlideFraction = 0f,
                phraseRailFraction = eased.toFloat(),
                connectorFraction = eased.toFloat(),
                isLeadInBeforeStart = false,
                nextWordIndex = 1,
                entryWordIndex = entry,
            )
        }
        val frozenWord = activeWordIndexAt(words, travelStart)
        val frozenGlide = glideAt(words, frozenWord, travelStart)
        val frozenRail = railAt(words, frozenWord, frozenGlide, activeWordFractionAt(words, frozenWord, travelStart))
        val wordNow = activeWordFractionAt(words, frozenWord, pos)
        val rail = clamp01(frozenRail + (1.0 - frozenRail) * eased)
        return TimelinePlaybackSample(
            activePhraseIndex = index,
            activeWordIndex = frozenWord,
            activeWordFraction = wordNow.toFloat(),
            wordGlideFraction = frozenGlide.toFloat(),
            phraseRailFraction = rail.toFloat(),
            connectorFraction = eased.toFloat(),
            isLeadInBeforeStart = false,
            nextWordIndex = nextWordIndex(words, frozenWord),
            entryWordIndex = entry,
        )
    }

    /**
     * When the journey to [next] begins. The ring lingers on the last word for [LAST_WORD_DWELL_SHARE] of its length,
     * and never starts later than [CONNECTOR_TRAVEL_MS] before [next] starts; if the phrases overlap so the last word
     * is still ahead, it starts the journey earlier from wherever the ring currently is.
     */
    private fun travelStartMs(
        phrase: TimelinePhrase,
        next: TimelinePhrase,
    ): Double {
        val nextStart = next.startMs.toDouble()
        if (nextStart <= phrase.startMs) return nextStart
        val last = phrase.words.lastOrNull()
        val dwellUntil =
            if (last == null) {
                phrase.startMs.toDouble()
            } else {
                last.startMs + LAST_WORD_DWELL_SHARE * last.durationMs.coerceAtLeast(0L)
            }
        val desired = nextStart - CONNECTOR_TRAVEL_MS
        val raw = maxOf(dwellUntil, desired)
        if (raw < nextStart) return raw.coerceAtLeast(phrase.startMs.toDouble())
        // No room after the last word (an overlap or a zero-length ending): glide over the lead time instead.
        return desired.coerceIn(phrase.startMs.toDouble(), nextStart)
    }

    /**
     * The word sung at [pos]: the last word that has started. Before the first word starts it is the word the phrase
     * starts on ([entryWordIndex]), so the ring does not wait on a word that is passed over the moment singing
     * begins.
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

    /** The word a phrase starts on: its first word, or the last of the words that start with it. */
    private fun entryWordIndex(words: List<TimelineWord>): Int {
        if (words.isEmpty()) return 0
        var k = 0
        while (k + 1 < words.size && words[k + 1].startMs <= words[0].startMs) k++
        return k
    }

    /**
     * The next word the ring glides to: the next word, or the last of a group that starts together (the one that
     * becomes active). For the last word this is one past the end.
     */
    private fun nextWordIndex(
        words: List<TimelineWord>,
        word: Int,
    ): Int {
        if (words.isEmpty()) return 1
        if (word >= words.lastIndex) return word + 1
        val next = word + 1
        val start = words[next].startMs
        var j = next
        while (j + 1 < words.size && words[j + 1].startMs == start) j++
        return j
    }

    private fun activeWordFractionAt(
        words: List<TimelineWord>,
        word: Int,
        pos: Double,
    ): Double {
        val w = words.getOrNull(word) ?: return 0.0
        if (pos < w.startMs) return 0.0
        val duration = w.endMs - w.startMs
        if (duration <= 0L) return 1.0
        return clamp01((pos - w.startMs) / duration.toDouble())
    }

    private fun glideAt(
        words: List<TimelineWord>,
        word: Int,
        pos: Double,
    ): Double {
        val w = words.getOrNull(word) ?: return 0.0
        val next = nextWordIndex(words, word)
        if (next >= words.size) return activeWordFractionAt(words, word, pos)
        val from = w.startMs.toDouble()
        val to = words[next].startMs.toDouble()
        if (to <= from) return if (pos >= to) 1.0 else 0.0
        return clamp01((pos - from) / (to - from))
    }

    /** How far along the phrase's track the ring is, using distinct word-start groups as stops on the track. */
    private fun railAt(
        words: List<TimelineWord>,
        word: Int,
        glide: Double,
        wordFraction: Double,
    ): Double {
        if (words.isEmpty()) return 0.0
        if (words.size == 1) return clamp01(wordFraction)
        var groups = 0
        var ordinal = -1
        var i = 0
        while (i < words.size) {
            val start = words[i].startMs
            var j = i
            while (j + 1 < words.size && words[j + 1].startMs == start) j++
            if (word in i..j) ordinal = groups
            groups++
            i = j + 1
        }
        if (groups <= 1) return clamp01(wordFraction)
        if (ordinal < 0) return 0.0
        if (ordinal >= groups - 1) return 1.0
        val from = ordinal.toDouble() / (groups - 1)
        val to = (ordinal + 1).toDouble() / (groups - 1)
        return clamp01(from + (to - from) * glide)
    }

    companion object {
        /** The share of its length the ring stays on a phrase's last word before setting off. */
        const val LAST_WORD_DWELL_SHARE = 0.65

        /** The longest the ring takes to travel from a phrase's last word to the next phrase's entry word. */
        const val CONNECTOR_TRAVEL_MS = 460.0

        private fun clamp01(v: Double): Double = if (v.isNaN()) 0.0 else v.coerceIn(0.0, 1.0)

        private fun smoothstep(t: Double): Double = t * t * (3.0 - 2.0 * t)
    }
}
