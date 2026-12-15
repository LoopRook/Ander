/*
 * MetroLoop (Metrolist fork), GPL-3.0.
 * T72: the geometry of style B's web, round 17's "Floating panels" (research/ui-mockups/round17-web, Slate option 1).
 * Pure: one big panel for where the owner is, five panels floating around it at different depths, each with its name and
 * fact. All numbers are design units from the 392 wide mockup, in the web scene's own 392 x 540 box, which starts 104
 * units into the web part. A panel's box is projected by its depth the way the mockup's perspective of 900 draws it.
 * Text sizes are design sp; [floatingScreenText] turns them into the sp a screen of another width draws.
 */

package com.metrolist.shared.ui.metroloop.home.b

import com.metrolist.shared.model.ArtistItem
import com.metrolist.shared.ui.metroloop.home.picks.WebStop
import kotlin.math.ceil

/**
 * The scene starts this far into the web part. The mockup's `#sc{top:104px}` left room for the hint line under the
 * heading; the hint is gone (owner, 2026-12-15), so the scene moves up 32 and the first panel starts about 20 under the
 * heading's bottom ([FLOATING_HEADING_BOTTOM]).
 */
const val FLOATING_SCENE_TOP = 72f

/** Where the heading's text ends in the web part: it starts at 54 and is 24 sp, about 30 units tall. */
const val FLOATING_HEADING_BOTTOM = 84f

/** A panel on the right keeps at least this much room to the screen edge (owner's fit request: 16 dp at 360 dp wide). */
const val FLOATING_SIDE_MARGIN = 18f

/** The scene's mockup height (used for its tilt and perspective), and the area the panels now need. */
const val FLOATING_SCENE_HEIGHT = 540f
const val FLOATING_DRAW_HEIGHT = 602f
const val FLOATING_PERSPECTIVE = 900f
const val FLOATING_ORIGIN_X = 196f
const val FLOATING_ORIGIN_Y = FLOATING_SCENE_HEIGHT * 0.42f

/** The scene part ends here: the drawn scene's bottom, plus the 8 units before the song card (682). */
const val FLOATING_PART_HEIGHT = FLOATING_SCENE_TOP + FLOATING_DRAW_HEIGHT + 8f

/** Text sizes in the mockup's design units: the fact lines and the two line heights. */
const val FLOATING_HERO_FACT_SP = 13f
const val FLOATING_SMALL_FACT_SP = 12.5f
const val FLOATING_NAME_LINE = 0.94f
const val FLOATING_FACT_LINE = 1.3f

/** A panel's place in the scene, as the mockup writes it: left, top, width, height and depth. */
data class FloatingPlace(
    val left: Float,
    val top: Float,
    val width: Float,
    val height: Float,
    val depth: Float,
)

/** A box in the web scene, design units. */
data class FloatingRect(
    val left: Float,
    val top: Float,
    val width: Float,
    val height: Float,
) {
    val right: Float get() = left + width
    val bottom: Float get() = top + height

    /** True when the two boxes share more than an edge. */
    fun overlaps(other: FloatingRect): Boolean = left < other.right && other.left < right && top < other.bottom && other.top < bottom
}

/**
 * Where the owner is: the big panel at the mockup's own place and size (HERO, 236 x 304 at 36).
 */
val FLOATING_HERO = FloatingPlace(16f, 36f, 236f, 304f, 20f)

/**
 * The five next stops, in the order the picks list them (the mockup's SL). The big panel keeps the mockup's size and
 * place. T89's fit (owner's screenshot, 2026-12-14): every panel on the right ends at least 18 units from the screen edge
 * once the depth is applied (the mockup's reached 14 and 9.8), with the sizes as near the mockup's as that allows. The two
 * upper right panels line up with the big panel's top and bottom, the lower pair sit side by side right under it, and the
 * last sits below them between the two, so no big empty place is left. Every pair keeps the owner's gap.
 */
val FLOATING_AROUND =
    listOf(
        FloatingPlace(270f, 19f, 114f, 155f, -60f),
        FloatingPlace(264f, 190f, 104f, 148f, 30f),
        FloatingPlace(188f, 346f, 174f, 118f, 60f),
        FloatingPlace(22f, 347f, 154f, 118f, 50f),
        FloatingPlace(108f, 490f, 188f, 96f, 10f),
    )

/** The panel a cover at [index] takes: 0 is the big one, then the five around it. */
fun floatingPlace(index: Int): FloatingPlace = if (index <= 0) FLOATING_HERO else FLOATING_AROUND[(index - 1).coerceAtMost(4)]

/** A point at [depth] is drawn this much bigger about the scene's perspective origin. */
fun floatingDepthScale(depth: Float): Float = FLOATING_PERSPECTIVE / (FLOATING_PERSPECTIVE - depth)

/** [rect] as the mockup's perspective draws it at [depth], at rest (no tilt). */
fun projectFloatingRect(
    rect: FloatingRect,
    depth: Float,
): FloatingRect {
    val scale = floatingDepthScale(depth)
    return FloatingRect(
        left = FLOATING_ORIGIN_X + (rect.left - FLOATING_ORIGIN_X) * scale,
        top = FLOATING_ORIGIN_Y + (rect.top - FLOATING_ORIGIN_Y) * scale,
        width = rect.width * scale,
        height = rect.height * scale,
    )
}

/** The parts of a panel that are drawn, in the panel's own space: its cover and its two lines of text. */
data class FloatingContent(
    val cover: FloatingRect,
    val name: FloatingRect,
    val fact: FloatingRect?,
    /** The fact as it is drawn: whole words only, shortened with an ellipsis when it cannot wrap into [factLines]. */
    val factText: String?,
    val nameSp: Float,
    val nameLines: Int,
    val factLines: Int,
)

/** One panel of the web as the drawing needs it: who it is, where it goes and the fact under its name. */
data class FloatingPanel(
    val artistId: String,
    val centre: Boolean,
    val dark: Boolean,
    val place: FloatingPlace,
    val factText: String?,
)

/** One panel's drawn boxes, for the tests and for anyone who needs the layout at rest. Scene coordinates. */
data class FloatingPanelBoxes(
    val box: FloatingRect,
    val cover: FloatingRect,
    val name: FloatingRect,
    val fact: FloatingRect?,
    val factText: String?,
    val nameSp: Float,
    val nameLines: Int,
    val factLines: Int,
)

/** The text sizes, in sp, that draw one panel on a screen of [widthScale] times the 392 design width. */
data class FloatingScreenText(
    val nameSp: Float,
    val nameLineSp: Float,
    val factSp: Float,
    val factLineSp: Float,
)

/**
 * The sp sizes for one panel on the screen. Style B's scene numbers scale with the phone width, so the text must too:
 * a 320 wide phone draws the 392 design's 21 sp name at 17.1 sp. The owner's font setting then multiplies this in the
 * usual way, so the text keeps the same share of its panel at every width.
 */
fun floatingScreenText(
    designNameSp: Float,
    centre: Boolean,
    widthScale: Float,
): FloatingScreenText {
    val scale = widthScale.coerceAtLeast(0.1f)
    val fact = if (centre) FLOATING_HERO_FACT_SP else FLOATING_SMALL_FACT_SP
    return FloatingScreenText(
        nameSp = designNameSp * scale,
        nameLineSp = designNameSp * FLOATING_NAME_LINE * scale,
        factSp = fact * scale,
        factLineSp = fact * FLOATING_FACT_LINE * scale,
    )
}

private const val SMALL_PAD = 12f
private const val HERO_PAD = 16f
private const val SMALL_COVER = 64f
internal const val HERO_COVER = 150f

/** A cover is never drawn below this, so it stays a picture; the name beside it ellipsizes instead. */
private const val SMALL_MIN_COVER = 40f
private const val HERO_MIN_COVER = 96f
private const val COVER_GAP = 4f

private const val SMALL_NAME_SP = 21f
private const val HERO_NAME_MAX_SP = 42f
private const val HERO_NAME_MIN_SP = 16f
private const val SMALL_NAME_MIN_SP = 12f
private const val HERO_NAME_WIDTH = 204f

private const val SMALL_FACT_GAP = 5f
private const val HERO_FACT_GAP = 8f
private const val HERO_FACT_WIDTH = 130f
private const val SMALL_NAME_LINES = 2
private const val HERO_NAME_LINES = 2
private const val SMALL_FACT_LINES = 2
private const val HERO_FACT_LINES = 2

/**
 * The big panel's name size: the mockup's 42, shrunk so the longest word fits [HERO_NAME_WIDTH] at 0.58 of the size per
 * letter, and never below 16. [fontScale] keeps the drawn line the same width when the owner's text setting is larger.
 */
fun floatingHeroNameSp(
    name: String,
    fontScale: Float = 1f,
): Float {
    val longest = name.split(' ').maxOfOrNull { it.length }?.coerceAtLeast(1) ?: 1
    val perLetter = WORD_LETTER_SHARE * fontScale.coerceAtLeast(0.1f)
    val fit = HERO_NAME_WIDTH / (longest * perLetter)
    return fit.coerceIn(HERO_NAME_MIN_SP, HERO_NAME_MAX_SP)
}

/** How many lines [text] needs at [width], by the mockup's 0.54 letter per size, between 1 and [maxLines]. */
internal fun floatingLineCount(
    text: String,
    width: Float,
    sp: Float,
    fontScale: Float,
    maxLines: Int,
): Int {
    if (text.isEmpty() || maxLines <= 0) return 0
    val perLetter = 0.54f * sp * fontScale.coerceAtLeast(0.1f)
    val perLine = (width / perLetter).toInt().coerceAtLeast(1)
    return ((text.length + perLine - 1) / perLine).coerceIn(1, maxLines)
}

/** A text as it is drawn: [text] (maybe shortened at a whole word) and the [lines] it needs. */
data class FittedText(
    val text: String,
    val lines: Int,
)

/** How wide the drawing's own font sets a text, in design units; the pure layout uses [estimatedTextWidth] instead. */
typealias TextWidth = (String) -> Float

/** The mockup's 0.54 of the size per letter, the estimate every pure width in this file uses. */
internal fun estimatedTextWidth(
    sp: Float,
    fontScale: Float,
): TextWidth {
    val letter = 0.54f * sp * fontScale.coerceAtLeast(0.1f)
    return { it.length * letter }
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

/**
 * The cover and text of one panel. The name sits at the top left, the fact under it, and the cover at the bottom right.
 * The cover shrinks so the text never sits under it; when it is already at its smallest, the text narrows to the left of
 * it instead. Both text boxes stay inside the panel, and a long name or fact is ellipsized by the caller.
 */
fun floatingContent(
    place: FloatingPlace,
    name: String,
    fact: String?,
    fontScale: Float = 1f,
    centre: Boolean = false,
    measureFact: TextWidth? = null,
): FloatingContent {
    val pad = if (centre) HERO_PAD else SMALL_PAD

    // A name is made smaller before a word is cut (M4): the longest word must fit the panel's text width.
    fun nameSpFor(width: Float): Float =
        if (centre) {
            floatingHeroNameSp(name, fontScale)
        } else {
            webWordFitSp(name, width, SMALL_NAME_SP, SMALL_NAME_MIN_SP, fontScale)
        }
    var nameSp = nameSpFor(place.width - pad * 2f)
    val factSp = if (centre) FLOATING_HERO_FACT_SP else FLOATING_SMALL_FACT_SP
    val maxNameLines = if (centre) HERO_NAME_LINES else SMALL_NAME_LINES
    val maxFactLines = if (centre) HERO_FACT_LINES else SMALL_FACT_LINES
    var nameLine = nameSp * FLOATING_NAME_LINE * fontScale.coerceAtLeast(0.1f)
    val factLine = factSp * FLOATING_FACT_LINE * fontScale.coerceAtLeast(0.1f)
    val factGap = if (centre) HERO_FACT_GAP else SMALL_FACT_GAP
    val baseCover = if (centre) HERO_COVER else SMALL_COVER
    val minCover = if (centre) HERO_MIN_COVER else SMALL_MIN_COVER
    val measure = measureFact ?: estimatedTextWidth(factSp, fontScale)

    fun factFor(width: Float): FittedText? =
        fact?.let { fitWholeWords(it, if (centre) minOf(width, HERO_FACT_WIDTH) else width, maxFactLines, measure) }

    fun textHeight(width: Float): Float {
        val lines = floatingLineCount(name, width, nameSp, fontScale, maxNameLines)
        val factLines = factFor(width)?.lines ?: 0
        return lines * nameLine + if (factLines > 0) factGap + factLines * factLine else 0f
    }

    var textWidth = (place.width - pad * 2f).coerceAtLeast(1f)
    var height = textHeight(textWidth)
    var cover = minOf(baseCover, place.height - pad - height - COVER_GAP)
    if (cover < minCover) {
        // Keep the picture a picture and put the text beside it instead.
        cover = minCover
        textWidth = (place.width - pad - cover - COVER_GAP).coerceAtLeast(1f)
        // The text is narrower now: the name shrinks again so its longest word still fits.
        nameSp = nameSpFor(textWidth)
        nameLine = nameSp * FLOATING_NAME_LINE * fontScale.coerceAtLeast(0.1f)
        height = textHeight(textWidth)
    }
    cover = cover.coerceAtMost(place.height)
    val nameLines = floatingLineCount(name, textWidth, nameSp, fontScale, maxNameLines)
    val nameHeight = nameLines * nameLine
    val fitted = factFor(textWidth)
    val factLines = fitted?.lines ?: 0
    val factWidth = if (centre) minOf(textWidth, HERO_FACT_WIDTH) else textWidth
    return FloatingContent(
        cover = FloatingRect(place.width - cover, place.height - cover, cover, cover),
        name = FloatingRect(pad, pad, textWidth, nameHeight),
        fact =
            if (factLines == 0) {
                null
            } else {
                FloatingRect(pad, pad + nameHeight + factGap, factWidth, factLines * factLine)
            },
        factText = if (factLines == 0) null else fitted?.text,
        nameSp = nameSp,
        nameLines = nameLines,
        factLines = factLines,
    )
}

/** [this] moved by [dx] and [dy], for a box that is written inside its panel. */
private fun FloatingRect.shift(
    dx: Float,
    dy: Float,
): FloatingRect = FloatingRect(left + dx, top + dy, width, height)

/**
 * The boxes a panel draws for [name] and [fact] at [place]: its frame, its cover and its text, all projected. This is the
 * same [floatingContent] and projection the drawing uses, so a test here checks what is drawn at rest.
 */
fun floatingPanelBoxes(
    place: FloatingPlace,
    name: String,
    fact: String?,
    fontScale: Float = 1f,
    centre: Boolean = false,
    measureFact: TextWidth? = null,
): FloatingPanelBoxes {
    val content = floatingContent(place, name, fact, fontScale, centre, measureFact)
    val offset = FloatingRect(place.left, place.top, place.width, place.height)

    fun projected(rect: FloatingRect) = projectFloatingRect(rect.shift(place.left, place.top), place.depth)

    return FloatingPanelBoxes(
        box = projectFloatingRect(offset, place.depth),
        cover = projected(content.cover),
        name = projected(content.name),
        fact = content.fact?.let(::projected),
        factText = content.factText,
        nameSp = content.nameSp,
        nameLines = content.nameLines,
        factLines = content.factLines,
    )
}

/**
 * The six panels of [stop] in reading order, with the visible [factFor] text for each. A panel without a fact simply has
 * no second line.
 */
fun floatingPanels(
    stop: WebStop,
    factFor: (place: FloatingPlace, centre: Boolean, artist: ArtistItem) -> String? = { _, _, _ -> null },
): List<FloatingPanel> {
    val artists = (listOf(stop.centre) + stop.around).associateBy { it.id }
    return webNodes(stop).mapIndexed { index, node ->
        val centre = index == 0
        val place = floatingPlace(index)
        val artist = artists.getValue(node.artistId)
        FloatingPanel(
            artistId = node.artistId,
            centre = centre,
            dark = !centre && (index - 1) % 2 == 1,
            place = place,
            factText = factFor(place, centre, artist),
        )
    }
}
