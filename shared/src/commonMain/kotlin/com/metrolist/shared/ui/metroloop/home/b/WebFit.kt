/*
 * MetroLoop (Metrolist fork), GPL-3.0.
 * Text fit rules for Slate's web. A name is made smaller before a word is ever cut, and the trail's caption never
 * reaches the tiles under it. Design units; text sizes are design sp, [fontScale] is the owner's setting.
 */

package com.metrolist.shared.ui.metroloop.home.b

import kotlin.math.ceil

/** A letter of the bold home font is this share of the size wide, with room for its tight spacing. */
internal const val WORD_LETTER_SHARE = 0.58f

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

/** The drawn line height of a heading in design units, counting [fontScale]. */
fun webHeadingLineHeight(
    text: String,
    width: Float,
    baseSp: Float,
    lineFactor: Float,
    fontScale: Float,
): Float = webHeadingSp(text, width, baseSp, fontScale) * lineFactor * fontScale.coerceAtLeast(0.1f)

/**
 * How far everything under the web's heading moves down for [fontScale] so the bigger line box never touches the big
 * panel. At normal text it is 0: the mockup's 30-unit heading line leaves its 8-unit gap above the panel's 92.
 */
fun webHeadingShift(
    headingText: String,
    fontScale: Float,
): Float {
    val baseGap = WEB_HERO_TOP - WEB_HEADING_TOP - WEB_HEADING_GAP
    val line = webHeadingLineHeight(headingText, WEB_HEADING_WIDTH, WEB_HEADING_SP, WEB_HEADING_LINE, fontScale)
    return (line - baseGap).coerceAtLeast(0f)
}

/** The big panel's top in web-part design units, under the heading at [fontScale]. */
fun webHeroTop(
    headingText: String,
    fontScale: Float,
): Float = WEB_HERO_TOP + webHeadingShift(headingText, fontScale)

/** The web part's height in design units: 686 at normal text, taller when the heading needs more room. */
fun webPartHeight(
    headingText: String,
    fontScale: Float,
): Float = WEB_PART_HEIGHT + webHeadingShift(headingText, fontScale)

/** How wide the drawing's own font sets a text, in design units; the pure layout uses [estimatedWebMeasure] instead. */
typealias TextWidth = (String) -> Float

/** The width of [text] drawn at design size [sp], with the owner's text size setting already applied. */
typealias WebMeasure = (text: String, sp: Float) -> Float

/** The estimate every pure width in the new Slate layout uses: a letter is [WORD_LETTER_SHARE] of the size wide. */
fun estimatedWebMeasure(fontScale: Float): WebMeasure {
    val scale = fontScale.coerceAtLeast(0.1f)
    return { text, sp -> text.length * WORD_LETTER_SHARE * sp * scale }
}

/** The lines [text] needs at [width] when it breaks only between words (a word wider than the line breaks by letters). */
internal fun wrappedLineCount(
    text: String,
    width: Float,
    measure: TextWidth,
): Int {
    if (text.isEmpty()) return 0
    val room = width.coerceAtLeast(1f)
    var lines = 1
    var line = ""
    for (word in text.split(' ').filter { it.isNotEmpty() }) {
        val joined = if (line.isEmpty()) word else "$line $word"
        if (measure(joined) <= room) {
            line = joined
            continue
        }
        if (line.isNotEmpty()) lines++
        // One word wider than a whole line is broken by letters; only a single long word can cause that.
        lines += (ceil(measure(word) / room).toInt() - 1).coerceAtLeast(0)
        line = word
    }
    return lines
}

/**
 * [text] for a box [width] wide and at most [maxLines] lines. It wraps between words; if it still needs more lines, the
 * last words are dropped one at a time and an ellipsis closes it, so a line is never cut inside a word or a phrase's
 * first word. At least the first word stays.
 */
fun fitWholeWords(
    text: String,
    width: Float,
    maxLines: Int,
    measure: TextWidth,
): FittedText {
    if (text.isEmpty() || maxLines <= 0) return FittedText("", 0)
    val needed = wrappedLineCount(text, width, measure)
    if (needed <= maxLines) return FittedText(text, needed)
    val words = text.split(' ').filter { it.isNotEmpty() }
    for (keep in words.size - 1 downTo 1) {
        val shorter = words.take(keep).joinToString(" ") + "\u2026"
        val lines = wrappedLineCount(shorter, width, measure)
        if (lines <= maxLines) return FittedText(shorter, lines)
    }
    val first = words.first() + if (words.size > 1) "\u2026" else ""
    return FittedText(first, wrappedLineCount(first, width, measure).coerceIn(1, maxLines))
}

/** A text as it is drawn: [text] (maybe shortened at a whole word) and the [lines] it needs. */
data class FittedText(
    val text: String,
    val lines: Int,
)

/** One fitted text: its design size, the lines it uses and whether it ends in an ellipsis. */
data class WebTextFit(
    val sp: Float,
    val lines: Int,
    val ellipsized: Boolean,
)

/**
 * Fits [text] in a box [width] wide and [height] tall, one line being [lineFactor] times its size tall at 1x. With
 * [allowEllipsis] false the size is made smaller until every whole word fits; with it true the size stops at [minSp] and
 * the rest ends in an ellipsis. [measure] returns the drawn width in design units, already counting [fontScale].
 */
fun fitWebText(
    text: String,
    width: Float,
    height: Float,
    maxSp: Float,
    minSp: Float,
    maxLines: Int,
    lineFactor: Float,
    fontScale: Float,
    measure: WebMeasure,
    allowEllipsis: Boolean = false,
): WebTextFit {
    if (text.isEmpty() || maxLines <= 0) return WebTextFit(maxSp, 0, false)
    val scale = fontScale.coerceAtLeast(0.1f)
    val words = text.split(' ').filter { it.isNotEmpty() }
    val low = if (allowEllipsis) minSp.coerceAtMost(maxSp) else minOf(minSp, 0.25f)

    fun fittedAt(sp: Float): Pair<WebTextFit, Boolean> {
        val atSp: TextWidth = { s -> measure(s, sp) }
        val needed = wrappedLineCount(text, width, atSp)
        val lines = needed.coerceAtMost(maxLines)
        val heightOk = needed * sp * lineFactor * scale <= height + 0.001f
        val wordsOk = allowEllipsis || words.all { measure(it, sp) <= width + 0.001f }
        val fits = needed <= maxLines && heightOk && wordsOk
        return WebTextFit(sp = sp, lines = lines, ellipsized = !fits && allowEllipsis) to fits
    }

    var sp = maxSp
    while (sp >= low) {
        val (result, fits) = fittedAt(sp)
        if (fits) return WebTextFit(sp, result.lines, false)
        sp -= 0.5f
    }
    if (!allowEllipsis) {
        // Never cut a name: keep shrinking below the usual floor until it fits.
        var tiny = low
        while (tiny > 0.25f) {
            val atSp: TextWidth = { s -> measure(s, tiny) }
            val needed = wrappedLineCount(text, width, atSp)
            val heightOk = needed * tiny * lineFactor * scale <= height + 0.001f
            if (needed <= maxLines && heightOk) return WebTextFit(tiny, needed, false)
            tiny -= 0.25f
        }
        val atSp: TextWidth = { s -> measure(s, 0.25f) }
        return WebTextFit(0.25f, wrappedLineCount(text, width, atSp).coerceAtMost(maxLines), false)
    }
    val atLow: TextWidth = { s -> measure(s, low) }
    val needed = wrappedLineCount(text, width, atLow)
    return WebTextFit(low, needed.coerceAtMost(maxLines), needed > maxLines)
}

/** The fact line under the big panel: "Similar to ..." fits one line between its top and the suggestions. */
data class WebFactLayout(
    val sp: Float,
    val box: WebBox,
    val lines: Int,
)

fun webFactLayout(
    factText: String,
    fontScale: Float,
    measure: WebMeasure,
    topOffset: Float = 0f,
): WebFactLayout {
    val top = WEB_FACT_TOP + topOffset
    val height = (WEB_SUGGESTION_TOP - WEB_FACT_TOP - 2f).coerceAtLeast(1f)
    val fit =
        fitWebText(
            text = factText,
            width = WEB_WIDTH,
            height = height,
            maxSp = WEB_FACT_SP,
            minSp = 6f,
            maxLines = 1,
            lineFactor = WEB_FACT_LINE,
            fontScale = fontScale,
            measure = measure,
        )
    val lineHeight = fit.sp * WEB_FACT_LINE * fontScale.coerceAtLeast(0.1f)
    return WebFactLayout(fit.sp, WebBox(WEB_SIDE, top, WEB_WIDTH, lineHeight), fit.lines.coerceAtLeast(1))
}

/** One suggestion panel's drawn text and cover, relative to the panel's own top left corner. */
data class WebSuggestionContent(
    val name: WebBox,
    val cover: WebBox,
    val nameSp: Float,
    val nameLines: Int,
)

/**
 * Fits a suggestion's name above or beside its cover. The cover stays at the panel's bottom right. The name first
 * tries the full width above the cover, shrinking as needed; it goes in the narrower column left of the cover only when
 * that gives it a larger size (as the mockup's two top panels do for long names).
 */
fun webSuggestionContent(
    panelWidth: Float,
    panelHeight: Float,
    coverSize: Float,
    name: String,
    fontScale: Float,
    measure: WebMeasure,
): WebSuggestionContent {
    val scale = fontScale.coerceAtLeast(0.1f)
    val pad = WEB_SUGGESTION_NAME_PAD
    val top = WEB_SUGGESTION_NAME_TOP
    val fullWidth = (panelWidth - pad * 2f).coerceAtLeast(1f)
    val availableHeight = (panelHeight - top - 4f).coerceAtLeast(1f)
    val cover = WebBox(panelWidth - coverSize, panelHeight - coverSize - 1f, coverSize, coverSize)
    val aboveCover = (cover.top - top).coerceAtLeast(1f)

    fun fitFor(
        width: Float,
        height: Float,
    ): Pair<WebTextFit, WebBox> {
        val fit = fitWebText(name, width, height, WEB_SUGGESTION_NAME_MAX_SP, 4f, 2, WEB_SUGGESTION_NAME_LINE, scale, measure)
        val boxHeight = fit.lines * fit.sp * WEB_SUGGESTION_NAME_LINE * scale
        return fit to WebBox(pad, top, width, boxHeight)
    }

    val full = fitFor(fullWidth, aboveCover)
    val narrowWidth = (cover.left - 6f - pad).coerceAtLeast(1f)
    val narrow = fitFor(narrowWidth, availableHeight)
    val chosen =
        if (narrow.first.sp > full.first.sp + 0.001f) {
            narrow
        } else {
            full
        }
    return WebSuggestionContent(
        name = chosen.second,
        cover = cover,
        nameSp = chosen.first.sp,
        nameLines = chosen.first.lines.coerceAtLeast(1),
    )
}

/** The width left for the Full song label inside a button [buttonWidth] wide; paused and playing also show a sign beside it. */
fun webFullSongLabelWidth(
    buttonWidth: Float,
    hasSign: Boolean,
): Float = (buttonWidth - WEB_BUTTON_PAD * 2f - if (hasSign) WEB_BUTTON_ICON + WEB_BUTTON_ICON_GAP else 0f).coerceAtLeast(1f)

/** Fits the Full song label inside its button, shrinking it before it wraps or is cut. */
fun fitWebButtonLabel(
    label: String,
    width: Float,
    height: Float,
    fontScale: Float,
    measure: WebMeasure,
): WebTextFit =
    fitWebText(
        text = label,
        width = width,
        height = height,
        maxSp = WEB_BUTTON_SP,
        minSp = WEB_BUTTON_SP * 0.7f,
        maxLines = 2,
        lineFactor = WEB_BUTTON_LINE,
        fontScale = fontScale,
        measure = measure,
    )

private const val TRAIL_CAPTION_LINE = 1.4f
private const val TRAIL_CAPTION_GAP = 4f

/** The height of one trail tile at [scale]: its design height, never under the minimum touch size. */
fun webTrailTileHeight(scale: Float): Float = maxOf(WEB_TRAIL_TILE_HEIGHT, WEB_MIN_TARGET_DP / scale.coerceAtLeast(0.1f))

/** Where the trail's row starts: under the caption, but never so low that the tiles leave the trail's band. */
fun webTrailRowTop(
    fontScale: Float,
    scale: Float,
): Float {
    val line = WEB_TRAIL_CAPTION_SP * TRAIL_CAPTION_LINE * fontScale.coerceAtLeast(0.1f)
    val wanted = maxOf(WEB_TRAIL_ROW_TOP, line + TRAIL_CAPTION_GAP)
    val most = (WEB_TRAIL_HEIGHT - webTrailTileHeight(scale)).coerceAtLeast(0f)
    return minOf(wanted, most)
}

/** The share of the caption's size kept when the trail is too short for its full text at a large setting. */
fun webTrailCaptionShare(
    fontScale: Float,
    scale: Float,
): Float {
    val line = WEB_TRAIL_CAPTION_SP * TRAIL_CAPTION_LINE * fontScale.coerceAtLeast(0.1f)
    if (line <= 0f) return 1f
    val room = (webTrailRowTop(fontScale, scale) - TRAIL_CAPTION_GAP).coerceAtLeast(0f)
    return (room / line).coerceIn(0.25f, 1f)
}
