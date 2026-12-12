/*
 * MetroLoop (Metrolist fork), GPL-3.0.
 * T61: the pure two-speed parallax of style A's "New this week" (measurements section 5). A slab is 312 wide with a
 * 26 gap; the giant words move at their own speed so the next word reaches the left edge at each step.
 */

package com.metrolist.shared.ui.metroloop.home.a

/** Slab width (312) plus gap (26) in design units. */
const val NEW_A_PITCH = 338f

private const val PICTURE_SHIFT = 20f
private const val CAPTION_SHIFT = 46f

/** Picture translation for slab [index] at horizontal [scroll]; it moves slower than the finger. */
fun newPictureShift(
    index: Int,
    scroll: Float,
): Float = noNegativeZero(-(index - scroll / NEW_A_PITCH) * PICTURE_SHIFT)

/** Caption card translation for slab [index] at horizontal [scroll]; it moves faster than the finger. */
fun newCaptionShift(
    index: Int,
    scroll: Float,
): Float = noNegativeZero((index - scroll / NEW_A_PITCH) * CAPTION_SHIFT)

/**
 * Translation of the giant words at horizontal [scroll]. [wordStarts] are the left edges of the words inside the giant
 * line; word k is exactly at the left edge at step k, and between steps the line slides at the words' own speed.
 */
fun newGiantOffset(
    scroll: Float,
    wordStarts: List<Float>,
): Float {
    if (wordStarts.size < 2) return 0f
    val last = wordStarts.lastIndex
    val t = (scroll / NEW_A_PITCH).coerceIn(0f, last.toFloat())
    val step = t.toInt().coerceIn(0, last - 1)
    val position = wordStarts[step] + (wordStarts[step + 1] - wordStarts[step]) * (t - step)
    return noNegativeZero(-position)
}

private fun noNegativeZero(value: Float): Float = if (value == 0f) 0f else value
