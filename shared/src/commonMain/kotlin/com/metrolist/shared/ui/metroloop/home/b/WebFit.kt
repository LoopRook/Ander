/*
 * MetroLoop (Metrolist fork), GPL-3.0.
 * T89: pure fit rules for Slate's web text. A name or title is made smaller before a word is ever cut, and the trail's
 * caption never reaches the tiles under it. Design units; text sizes are design sp, [fontScale] is the owner's setting.
 */

package com.metrolist.shared.ui.metroloop.home.b

/** A letter of the bold home font is this share of the size wide, with room for its tight spacing. */
internal const val WORD_LETTER_SHARE = 0.58f

/**
 * The share (between [minShare] and 1) of the text size at which the longest word of [text] still fits one line of [width]
 * units, when [wordWidth] says how wide a word is at the full size. 1 when it already fits; [minShare] when even that is
 * too big (the words then wrap and the rest is the caller's ellipsis).
 */
fun wordFitShare(
    text: String,
    width: Float,
    minShare: Float,
    wordWidth: (String) -> Float,
): Float {
    val longest = text.split(' ').filter { it.isNotEmpty() }.maxOfOrNull(wordWidth) ?: return 1f
    if (longest <= 0f || longest <= width) return 1f
    return (width / longest).coerceIn(minShare, 1f)
}

/** The size for a name in a box [width] wide: [baseSp] down to [minSp] so that its longest word fits. */
fun webWordFitSp(
    text: String,
    width: Float,
    baseSp: Float,
    minSp: Float,
    fontScale: Float,
): Float {
    val letter = WORD_LETTER_SHARE * fontScale.coerceAtLeast(0.1f)
    val share = wordFitShare(text, width, minSp / baseSp) { it.length * letter * baseSp }
    // The floor itself, not its share of the base: 12 / 21 * 21 is a hair over 12 in floats.
    return if (share <= minSp / baseSp) minSp else baseSp * share
}

private const val HEADING_MIN_SP = 14f

/** The heading's size: [baseSp] down to 14 so the whole heading fits one line of [width] units. */
fun webHeadingSp(
    text: String,
    width: Float,
    baseSp: Float,
    fontScale: Float,
): Float {
    val letter = WORD_LETTER_SHARE * fontScale.coerceAtLeast(0.1f)
    val full = text.length * letter * baseSp
    if (full <= width || full <= 0f) return baseSp
    return maxOf(HEADING_MIN_SP, baseSp * width / full)
}

private const val TRAIL_CAPTION_LINE = 1.4f
private const val TRAIL_CAPTION_GAP = 4f

/** Where the trail's row starts: under the one line of caption at this text size, plus 4 units. */
fun webTrailRowTop(fontScale: Float): Float =
    maxOf(WEB_TRAIL_ROW_TOP, WEB_TRAIL_CAPTION_SP * TRAIL_CAPTION_LINE * fontScale.coerceAtLeast(0.1f) + TRAIL_CAPTION_GAP)

/** The height the trail needs at [fontScale] on a screen of [scale] times the design: caption, gap and the row's tiles. */
fun webTrailNeededHeight(
    fontScale: Float,
    scale: Float,
): Float = webTrailRowTop(fontScale) + maxOf(WEB_TRAIL_TILE_HEIGHT, WEB_MIN_TARGET_DP / scale.coerceAtLeast(0.1f))
