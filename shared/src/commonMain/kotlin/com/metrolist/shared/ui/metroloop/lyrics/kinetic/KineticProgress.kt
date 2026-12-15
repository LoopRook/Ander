/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 *
 * MetroLoop (Metrolist fork), GPL-3.0. Design by MetroLoop (T100): word progress inputs of the Kinetic view.
 */

package com.metrolist.shared.ui.metroloop.lyrics.kinetic

/**
 * The numbers the Kinetic view needs each frame, all 0..1 unless noted.
 *
 * A block with real word times ([KineticBlock.isEstimated] false) lights word by word. A block with guessed words
 * (a line-only song) never claims that a word was reached: the whole line lights together and only the trailing
 * cursor moves, at a steady speed. Estimated words are not shown as sung one by one.
 */
object KineticProgress {
    /** Word progress starts this long before the word, so the highlight is already moving when the sound arrives. */
    const val LEAD_IN_MS = 95L

    // T100 word and box timing: every word gets a short lead-in and a minimum visible span; boxes fill over a
    // bounded span and are always full by the word's end.
    private const val WORD_MIN_LIT_SPAN_MS = 120L
    private const val FILL_MIN_SPAN_MS = 150L
    private const val FILL_MAX_SPAN_MS = 420L

    /** How long a whole estimated line takes to light up when it becomes active. */
    const val LINE_LIGHT_MS = 400L

    /** The cursor of a block shorter than this still takes this long to grow. */
    const val MIN_CURSOR_MS = 300L

    /** Cursor growth for real words: this share follows the clock over the whole block, the rest follows the words. */
    private const val BLOCK_SHARE = 0.4f

    // The recorded word look: when the text on a boxed word turns to the on-accent colour, when an outline changes
    // colour, and how long the highlight takes to leave (160 ms while a word is active, 360 ms otherwise).
    const val BOXED_TEXT_MIN_PROGRESS = 0.35f
    const val BOXED_TEXT_MIN_FILL = 0.42f
    const val OUTLINE_MIN_PROGRESS = 0.2f
    const val OUTLINE_MIN_FILL = 0.15f
    const val HIGHLIGHT_EXIT_ACTIVE_MS = 160
    const val HIGHLIGHT_EXIT_IDLE_MS = 360

    /** True when the text of a boxed word should be drawn in the on-accent colour. Estimated blocks use the same rule on [lineLight]. */
    fun boxedTextOnAccent(
        progress: Float,
        fill: Float,
    ): Boolean = progress > BOXED_TEXT_MIN_PROGRESS && fill > BOXED_TEXT_MIN_FILL

    /** True when an outlined word should switch to the outline colour. */
    fun outlineLit(
        progress: Float,
        fill: Float,
    ): Boolean = progress > OUTLINE_MIN_PROGRESS && fill > OUTLINE_MIN_FILL

    /**
     * How lit [token] is at [positionMs], 0..1. A guessed block follows [lineLight] as one line; a real word starts
     * lighting [LEAD_IN_MS] before it sounds, gets at least [WORD_MIN_LIT_SPAN_MS] of ramp, and is fully lit by its
     * end.
     */
    fun wordProgress(
        block: KineticBlock,
        token: KineticToken,
        positionMs: Long,
    ): Float {
        if (block.isEstimated) return lineLight(block, positionMs)
        val start = minOf(token.startMs - LEAD_IN_MS, token.endMs - WORD_MIN_LIT_SPAN_MS)
        val span = token.endMs - start
        if (span <= 0L) return if (positionMs >= token.endMs) 1f else 0f
        if (positionMs <= start) return 0f
        if (positionMs >= token.endMs) return 1f
        return ((positionMs - start).toFloat() / span).coerceIn(0f, 1f)
    }

    /**
     * How far [token]'s box is filled at [positionMs], 0..1. A guessed block follows [lineLight]. A real word fills
     * from its start over at most [FILL_MAX_SPAN_MS], and a very short word fills over [FILL_MIN_SPAN_MS] ending at
     * its own end, so it is always full by the end at the latest and never flashes past.
     */
    fun fillProgress(
        block: KineticBlock,
        token: KineticToken,
        positionMs: Long,
    ): Float {
        if (block.isEstimated) return lineLight(block, positionMs)
        val start = token.startMs
        val end = token.endMs.coerceAtLeast(start)
        val duration = end - start
        val fillStart: Long
        val fillEnd: Long
        if (duration >= FILL_MIN_SPAN_MS) {
            fillStart = start
            fillEnd = minOf(end, start + FILL_MAX_SPAN_MS)
        } else {
            fillEnd = end
            fillStart = end - FILL_MIN_SPAN_MS
        }
        val span = fillEnd - fillStart
        if (span <= 0L) return if (positionMs >= fillEnd) 1f else 0f
        if (positionMs <= fillStart) return 0f
        if (positionMs >= fillEnd) return 1f
        return ((positionMs - fillStart).toFloat() / span).coerceIn(0f, 1f)
    }

    /** 0 before the block starts, then rises to 1 over [LINE_LIGHT_MS], so a whole estimated line fades its accents in together. */
    fun lineLight(
        block: KineticBlock,
        positionMs: Long,
    ): Float = ((positionMs - block.startMs).toFloat() / LINE_LIGHT_MS).coerceIn(0f, 1f)

    /** How far through the block, by time. */
    fun blockProgress(
        block: KineticBlock,
        positionMs: Long,
    ): Float {
        val span = maxOf(block.durationMs, MIN_CURSOR_MS)
        return ((positionMs - block.startMs).toFloat() / span).coerceIn(0f, 1f)
    }

    /**
     * How far along the words of the block the singer is, 0..1: (words finished + the part of the current word) / words.
     * Moves a little at every word, so it is smooth when words are of similar length. Flat during a silence between words.
     */
    fun wordFlow(
        block: KineticBlock,
        positionMs: Long,
    ): Float {
        val tokens = block.tokens
        val index = activeTokenIndex(block, positionMs)
        if (index < 0 || tokens.isEmpty()) return 0f
        val token = tokens[index]
        val duration = token.endMs - token.startMs
        val part = if (duration <= 0L) 1f else ((positionMs - token.startMs).toFloat() / duration).coerceIn(0f, 1f)
        return (index + part) / tokens.size
    }

    /**
     * Growth of the trailing cursor pill, 0..1, never going backwards while the position moves forwards.
     * Estimated block: the steady [blockProgress]. Real words: 40% of [blockProgress] (the clock) plus 60% of [wordFlow]
     * (the words), so it creeps through the line, follows the singer, and still reaches 1 exactly when the line ends.
     * No ease: the pill's own shape is the swell.
     */
    fun cursorProgress(
        block: KineticBlock,
        positionMs: Long,
    ): Float {
        val overall = blockProgress(block, positionMs)
        if (block.isEstimated || block.tokens.isEmpty()) return overall
        return (BLOCK_SHARE * overall + (1f - BLOCK_SHARE) * wordFlow(block, positionMs)).coerceIn(0f, 1f)
    }

    /**
     * The index in [KineticBlock.tokens] of the word being sung at [positionMs] (the last one that has started), or -1 before
     * the first word. For an estimated block this is only a position, not a "word reached" signal.
     */
    fun activeTokenIndex(
        block: KineticBlock,
        positionMs: Long,
    ): Int {
        val tokens = block.tokens
        var found = -1
        for (i in tokens.indices) {
            if (tokens[i].startMs <= positionMs) found = i else break
        }
        return found
    }

    fun easeOutCubic(t: Float): Float {
        val inverse = 1f - t.coerceIn(0f, 1f)
        return 1f - inverse * inverse * inverse
    }
}
