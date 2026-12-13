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

/** The scene starts this far into the web part (the mockup's `#sc{top:104px}`). */
const val FLOATING_SCENE_TOP = 104f

/** The scene's height (the mockup's 540), and the depth's perspective and origin. */
const val FLOATING_SCENE_HEIGHT = 540f
const val FLOATING_PERSPECTIVE = 900f
const val FLOATING_ORIGIN_X = 196f
const val FLOATING_ORIGIN_Y = FLOATING_SCENE_HEIGHT * 0.42f

/** The web part ends here: the scene's bottom, plus the 8 units before the mockup's trail (part 6). */
const val FLOATING_PART_HEIGHT = FLOATING_SCENE_TOP + FLOATING_SCENE_HEIGHT + 8f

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
 * Where the owner is: the big panel at depth 20 (the mockup's HERO). It starts 23 units higher and is 34 units shorter
 * than the mockup's 304 so the top small panel clears it by the owner's minimum gap; its own cover still fits.
 */
val FLOATING_HERO = FloatingPlace(16f, 13f, 236f, 270f, 20f)

/**
 * The five next stops, in the order the picks list them (the mockup's SL). A few places are a little apart from the
 * mockup's own so every pair, including the big panel, keeps the owner's 8 dp gap at 320: the first is 8 to the right,
 * the second 5 lower, and the last 10 lower. The mockup's 3, 4.6 and 6 unit gaps were too tight.
 */
val FLOATING_AROUND =
    listOf(
        FloatingPlace(270f, 0f, 114f, 142f, -60f),
        FloatingPlace(268f, 161f, 108f, 122f, 30f),
        FloatingPlace(188f, 292f, 176f, 118f, 60f),
        FloatingPlace(16f, 352f, 160f, 136f, 50f),
        FloatingPlace(188f, 434f, 188f, 96f, 10f),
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
private const val HERO_COVER = 150f

/** A cover is never drawn below this, so it stays a picture; the name beside it ellipsizes instead. */
private const val SMALL_MIN_COVER = 40f
private const val HERO_MIN_COVER = 96f
private const val COVER_GAP = 4f

private const val SMALL_NAME_SP = 21f
private const val HERO_NAME_MAX_SP = 42f
private const val HERO_NAME_MIN_SP = 28f
private const val HERO_NAME_WIDTH = 204f

private const val SMALL_FACT_GAP = 5f
private const val HERO_FACT_GAP = 8f
private const val HERO_FACT_WIDTH = 130f
private const val SMALL_NAME_LINES = 2
private const val HERO_NAME_LINES = 2
private const val SMALL_FACT_LINES = 1
private const val HERO_FACT_LINES = 2

/**
 * The big panel's name size: the mockup's 42, shrunk so the longest word fits [HERO_NAME_WIDTH] at 0.54 of the size per
 * letter, and never below 28. [fontScale] keeps the drawn line the same width when the owner's text setting is larger.
 */
fun floatingHeroNameSp(
    name: String,
    fontScale: Float = 1f,
): Float {
    val longest = name.split(' ').maxOfOrNull { it.length }?.coerceAtLeast(1) ?: 1
    val perLetter = 0.54f * fontScale.coerceAtLeast(0.1f)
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
): FloatingContent {
    val pad = if (centre) HERO_PAD else SMALL_PAD
    val nameSp = if (centre) floatingHeroNameSp(name, fontScale) else SMALL_NAME_SP
    val factSp = if (centre) FLOATING_HERO_FACT_SP else FLOATING_SMALL_FACT_SP
    val maxNameLines = if (centre) HERO_NAME_LINES else SMALL_NAME_LINES
    val maxFactLines = if (centre) HERO_FACT_LINES else SMALL_FACT_LINES
    val nameLine = nameSp * FLOATING_NAME_LINE * fontScale.coerceAtLeast(0.1f)
    val factLine = factSp * FLOATING_FACT_LINE * fontScale.coerceAtLeast(0.1f)
    val factGap = if (centre) HERO_FACT_GAP else SMALL_FACT_GAP
    val baseCover = if (centre) HERO_COVER else SMALL_COVER
    val minCover = if (centre) HERO_MIN_COVER else SMALL_MIN_COVER

    fun textHeight(width: Float): Float {
        val lines = floatingLineCount(name, width, nameSp, fontScale, maxNameLines)
        val factWidth = if (centre) minOf(width, HERO_FACT_WIDTH) else width
        val factLines = if (fact == null) 0 else floatingLineCount(fact, factWidth, factSp, fontScale, maxFactLines)
        return lines * nameLine + if (factLines > 0) factGap + factLines * factLine else 0f
    }

    var textWidth = (place.width - pad * 2f).coerceAtLeast(1f)
    var height = textHeight(textWidth)
    var cover = minOf(baseCover, place.height - pad - height - COVER_GAP)
    if (cover < minCover) {
        // Keep the picture a picture and put the text beside it instead.
        cover = minCover
        textWidth = (place.width - pad - cover - COVER_GAP).coerceAtLeast(1f)
        height = textHeight(textWidth)
    }
    cover = cover.coerceAtMost(place.height)
    val nameLines = floatingLineCount(name, textWidth, nameSp, fontScale, maxNameLines)
    val nameHeight = nameLines * nameLine
    val factWidth = if (centre) minOf(textWidth, HERO_FACT_WIDTH) else textWidth
    val factLines = if (fact == null) 0 else floatingLineCount(fact, factWidth, factSp, fontScale, maxFactLines)
    return FloatingContent(
        cover = FloatingRect(place.width - cover, place.height - cover, cover, cover),
        name = FloatingRect(pad, pad, textWidth, nameHeight),
        fact =
            if (factLines == 0) {
                null
            } else {
                FloatingRect(pad, pad + nameHeight + factGap, factWidth, factLines * factLine)
            },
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
): FloatingPanelBoxes {
    val content = floatingContent(place, name, fact, fontScale, centre)
    val offset = FloatingRect(place.left, place.top, place.width, place.height)

    fun projected(rect: FloatingRect) = projectFloatingRect(rect.shift(place.left, place.top), place.depth)

    return FloatingPanelBoxes(
        box = projectFloatingRect(offset, place.depth),
        cover = projected(content.cover),
        name = projected(content.name),
        fact = content.fact?.let(::projected),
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
