/*
 * MetroLoop (Metrolist fork), GPL-3.0.
 * T71: the Petals geometry of style A's web (research/ui-mockups/round17-web, Mural option 1). Pure: the five places
 * around a big middle cover, the six shaped covers, the giant artist name, the name chip under each outer cover and the
 * order everything is drawn in. All numbers are design units from the 392 wide mockup, measured from the web part's top.
 */

package com.metrolist.shared.ui.metroloop.home.a

import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import com.metrolist.shared.ui.metroloop.home.b.webNodes
import com.metrolist.shared.ui.metroloop.home.picks.WebStop

/** The part's heading, then the artist name in giant type: its place, its widest line and its largest size. */
const val PETALS_HEADING_TOP = 54f
const val PETALS_HEADING_FONT = 22f
const val PETALS_HEADING_LINE = 22.44f
const val PETALS_HEADING_BOTTOM = 76.44f
const val PETALS_NAME_TOP = 80f
const val PETALS_NAME_WIDTH = 348f
const val PETALS_NAME_MAX_SP = 54f
const val PETALS_NAME_MIN_SP = 20f

/**
 * T105: the whole part, from the heading to the trail, fits between the status bar and the bottom bar with the mini player
 * on a 411 by 891 dp phone (the owner's option A, "Same, just tighter"). The name is at most 54 and the collage starts right
 * under it.
 */
const val PETALS_NAME_BOTTOM = 134f
const val PETALS_STAGE_TOP = 134f

/** The covers are drawn at this share of the mockup's sizes and heights; they keep their places across the width. */
const val PETALS_SHARE = 0.88f

/** The stage must hold the lowest chip, which ends 359.8 into it. */
const val PETALS_STAGE_HEIGHT = 364f

/**
 * The song card and the trail under the stage. The card holds two title lines, the artist and the status line; the trail's
 * box starts 8 under the card. The block ends 8 under the trail.
 */
const val PETALS_CARD_SIDE = 16f
const val PETALS_CARD_TOP = 501f
const val PETALS_CARD_HEIGHT = 92f
const val PETALS_TRAIL_TOP = 601f
const val PETALS_TRAIL_HEIGHT = 76f
const val PETALS_BLOCK_HEIGHT = 685f

/** The stage is the whole phone width; covers and chips live inside it. */
const val PETALS_BLOCK_WIDTH = 392f

/** The middle cover's size while a Full song plays. */
const val PETALS_FULL_SIZE = 300f * PETALS_SHARE

/** The box every cover is drawn in, the biggest one (the middle during a Full song), so a picture is loaded once at its largest size. */
const val PETALS_MAX_COVER = PETALS_FULL_SIZE

/** One cover's place: its middle and its drawn size, inside the stage. */
data class PetalsSlot(
    val x: Float,
    val y: Float,
    val size: Float,
)

/** A place from the mockup's numbers. */
private fun petalsSlot(
    x: Float,
    y: Float,
    size: Float,
) = PetalsSlot(x, y * PETALS_SHARE, size * PETALS_SHARE)

/** The five places around the middle, in the order the picks list them. */
val PETALS_AROUND_SLOTS =
    listOf(
        petalsSlot(64f, 62f, 108f),
        petalsSlot(330f, 62f, 116f),
        petalsSlot(340f, 262f, 96f),
        petalsSlot(62f, 300f, 104f),
        petalsSlot(250f, 346f, 112f),
    )

/** The big cover in the middle. */
val PETALS_CENTRE_SLOT = petalsSlot(196f, 205f, 236f)

/** A name chip: 30 tall, its bottom 6 below the cover's bottom, 12 of side padding, at most 150 wide before text scale. */
const val PETALS_CHIP_HEIGHT = 30f
const val PETALS_CHIP_GAP = 6f
const val PETALS_CHIP_PADDING = 12f
const val PETALS_CHIP_MAX_WIDTH = 150f

/**
 * The two top chips sit in rows that overlap (92 to 122 and 96 to 126), so their pills may never meet: a cap of 184
 * leaves 8 between a left pill at 8 and a right pill at 384. Lower chips have their own rows and do not need it, but one
 * cap keeps every pair apart if the places ever change.
 */
const val PETALS_CHIP_CAP = 184f

/** A chip keeps this far from the block's sides. */
const val PETALS_CHIP_MARGIN = 8f

/** The chip's text size in design units; like every size in the block it scales with the phone width. */
const val PETALS_CHIP_SP = 14f

/** The discovered curve of the mockup's six clips (f6, k11, c, f8, f5, f7) and T115's bottle cap. */
enum class PetalsShape(
    val lobes: Int,
    val depth: Float,
) {
    FLOWER_6(6, 0.045f),
    COOKIE_11(11, 0.018f),
    CIRCLE(1, 0f),
    FLOWER_8(8, 0.03f),
    FLOWER_5(5, 0.05f),
    FLOWER_7(7, 0.04f),
    CAP_18(18, 0.011f),
}

private val PetalsShapes = PetalsShape.entries

/** One artist's shape: stable for the artist, so a cover keeps it when it moves to the middle. */
fun petalsShapeFor(artistId: String): PetalsShape {
    val index = artistId.hashCode() % PetalsShapes.size
    return PetalsShapes[if (index < 0) index + PetalsShapes.size else index]
}

/** [PetalsShape] as a Compose shape, so a layer can clip to it. */
class PetalsCoverShape(
    private val shape: PetalsShape,
) : Shape {
    override fun createOutline(
        size: Size,
        layoutDirection: LayoutDirection,
        density: Density,
    ): Outline = Outline.Generic(lobedCoverPath(shape.lobes, shape.depth, size.width))
}

/**
 * The pieces of a cover's outline, [length] long, that are drawn when [reached] (0..1) of it is done. The outline starts at
 * the right and runs clockwise; the line starts at the top, three quarters along, so it wraps past the outline's own start.
 * The outline itself is never turned: its waves must stay on the cover's waves.
 */
fun petalsLineParts(
    length: Float,
    reached: Float,
): List<Pair<Float, Float>> {
    val start = length * 0.75f
    val end = start + length * reached.coerceIn(0f, 1f)
    return when {
        end <= start -> emptyList()
        end <= length -> listOf(start to end)
        else -> listOf(start to length, 0f to end - length)
    }
}

/** One cover of the web. */
data class PetalsCover(
    val artistId: String,
    val x: Float,
    val y: Float,
    val size: Float,
    val centre: Boolean,
    val shape: PetalsShape,
)

/** A rectangle in the web part, design units. */
data class PetalsRect(
    val left: Float,
    val top: Float,
    val width: Float,
    val height: Float,
) {
    val right: Float get() = left + width
    val bottom: Float get() = top + height
}

/** A name chip and the artist it belongs to. */
data class PetalsChip(
    val artistId: String,
    val name: String,
    val rect: PetalsRect,
)

/**
 * The covers drawn for [stop]: the middle one first, then the ones around it in the five places, with no artist twice
 * (the rules of [webNodes], which style B shares) and each artist's own shape.
 */
fun petalsCovers(
    stop: WebStop,
    full: Boolean = false,
): List<PetalsCover> =
    webNodes(stop).mapIndexed { index, node ->
        val slot =
            when {
                node.centre && full -> PETALS_CENTRE_SLOT.copy(size = PETALS_FULL_SIZE)
                node.centre -> PETALS_CENTRE_SLOT
                else -> PETALS_AROUND_SLOTS[index - 1]
            }
        PetalsCover(node.artistId, slot.x, slot.y, slot.size, node.centre, petalsShapeFor(node.artistId))
    }

/** What to draw the moment the cover [tappedId] is tapped: only that cover, in the middle, as style B does. */
fun optimisticPetalsCovers(
    covers: List<PetalsCover>,
    tappedId: String,
): List<PetalsCover> {
    val tapped = covers.firstOrNull { it.artistId == tappedId } ?: return covers
    return listOf(tapped.copy(x = PETALS_CENTRE_SLOT.x, y = PETALS_CENTRE_SLOT.y, size = PETALS_CENTRE_SLOT.size, centre = true))
}

/**
 * Where the heading starts: its line box ends at the mockup's 76.44 design units, so a larger text setting moves it up
 * instead of down into the giant name. At 1.0 this is the mockup's 54.
 */
fun petalsHeadingTop(fontScale: Float): Float =
    (PETALS_HEADING_BOTTOM - PETALS_HEADING_LINE * fontScale.coerceAtLeast(0.1f)).coerceAtLeast(0f)

/** The giant name's design size before the screen and text scales: [PETALS_NAME_MAX_SP], fitted to 348, and at least 20. */
fun petalsNameDesignSp(name: String): Float {
    val fit = PETALS_NAME_WIDTH / (name.length.coerceAtLeast(1) * 0.6f)
    return minOf(PETALS_NAME_MAX_SP, fit).coerceAtLeast(PETALS_NAME_MIN_SP)
}

/**
 * The giant name's size in sp for a screen of [widthScale] and a text setting of [fontScale]. Dividing by the text scale
 * keeps the drawn line at its design size when the owner asks for larger text; multiplying by the screen scale keeps it
 * fitting the same 348 design units on a narrower phone.
 */
fun petalsNameSp(
    name: String,
    fontScale: Float = 1f,
    widthScale: Float = 1f,
): Float = petalsNameDesignSp(name) * widthScale / fontScale.coerceAtLeast(0.1f)

/** The chip's text size in sp: 14 design units, scaled with the phone width like the pill around it. */
fun petalsChipSp(widthScale: Float): Float = PETALS_CHIP_SP * widthScale

/** The mockup's 7.8 per letter at 700 weight, rounded up for headroom; the padding does not grow with the text. */
private const val CHIP_LETTER_WIDTH = 8f

/**
 * The chip's width: its text plus 24, capped at the mockup's 150 scaled with the text size, at [PETALS_CHIP_CAP] so the
 * two top pills can never meet, and never past the block.
 */
fun petalsChipWidth(
    name: String,
    fontScale: Float = 1f,
    /** The name's measured text width in design units, when the caller has measured it; then it is used, not a guess. */
    textWidth: Float? = null,
): Float {
    val scale = fontScale.coerceAtLeast(0.1f)
    val wanted = (textWidth ?: (name.length * CHIP_LETTER_WIDTH * scale)) + PETALS_CHIP_PADDING * 2f
    return minOf(PETALS_CHIP_MAX_WIDTH * scale, PETALS_CHIP_CAP, wanted, PETALS_BLOCK_WIDTH - PETALS_CHIP_MARGIN * 2f)
}

/**
 * Where a chip for [name] goes for a cover whose middle is ([x], [y]) at [size]: under the cover, its bottom
 * [PETALS_CHIP_GAP] below the cover's, moved sideways only as far as needed to stay [PETALS_CHIP_MARGIN] inside the
 * block. A long name is ellipsized inside [petalsChipWidth].
 */
fun petalsChipRect(
    name: String,
    x: Float,
    y: Float,
    size: Float,
    fontScale: Float = 1f,
    textWidth: Float? = null,
): PetalsRect {
    val width = petalsChipWidth(name, fontScale, textWidth)
    val half = width / 2f
    val shift = maxOf(PETALS_CHIP_MARGIN + half - x, minOf(0f, PETALS_BLOCK_WIDTH - PETALS_CHIP_MARGIN - half - x))
    return PetalsRect(
        left = x + shift - half,
        top = y + size / 2f + PETALS_CHIP_GAP - PETALS_CHIP_HEIGHT,
        width = width,
        height = PETALS_CHIP_HEIGHT,
    )
}

/** Every chip of [stop], in the order the covers are drawn. */
fun petalsChips(
    stop: WebStop,
    fontScale: Float = 1f,
): List<PetalsChip> {
    val names = (listOf(stop.centre) + stop.around).associate { it.id to it.title }
    return petalsCovers(stop)
        .filterNot { it.centre }
        .map { cover ->
            val name = names[cover.artistId].orEmpty()
            PetalsChip(cover.artistId, name, petalsChipRect(name, cover.x, cover.y, cover.size, fontScale))
        }
}

// ---- T88: the card and the trail grow with large text instead of clipping ----

/** The card's title runs up to two lines of 20 at 1.15, the artist is 14 at 1.3 and the status line 13 at 1.2. */
private const val CARD_TITLE_LINES = 2
private const val CARD_TITLE_LINE = 20f * 1.15f
private const val CARD_ARTIST_LINE = 14f * 1.3f
private const val CARD_STATUS_LINE = 13f * 1.2f
private const val CARD_SLACK = 12f
private const val TARGET_DP = 48f

/** The trail's caption line is 14 at 1.4 plus 4 under it; its row is 52 tall and at least 48 dp. */
private const val TRAIL_CAPTION_LINE = 14f * 1.4f
private const val TRAIL_CAPTION_GAP = 4f
private const val TRAIL_ROW = 52f

/** The trail's box starts this far under the card. */
const val PETALS_TRAIL_GAP = 8f

/**
 * The song card's height in design units for a text size of [fontScale] on a screen of [widthScale] (design unit to dp):
 * 92 at normal text, taller when two title lines, the artist and the status line need it, and always room for a 48 dp target.
 */
fun petalsCardHeight(
    fontScale: Float,
    widthScale: Float,
): Float {
    val fs = fontScale.coerceAtLeast(1f)
    val needed = (CARD_TITLE_LINES * CARD_TITLE_LINE + CARD_ARTIST_LINE + CARD_STATUS_LINE) * fs + CARD_SLACK
    return maxOf(PETALS_CARD_HEIGHT, needed, TARGET_DP / widthScale.coerceAtLeast(0.1f))
}

/** The trail's height: its caption and its row, at least [PETALS_TRAIL_HEIGHT]. */
fun petalsTrailHeight(
    fontScale: Float,
    widthScale: Float,
): Float {
    val fs = fontScale.coerceAtLeast(1f)
    val row = maxOf(TRAIL_ROW, TARGET_DP / widthScale.coerceAtLeast(0.1f))
    return maxOf(PETALS_TRAIL_HEIGHT, TRAIL_CAPTION_LINE * fs + TRAIL_CAPTION_GAP + row)
}

/** Where the trail starts, from the web part's top. */
fun petalsTrailTop(
    fontScale: Float,
    widthScale: Float,
): Float = PETALS_CARD_TOP + petalsCardHeight(fontScale, widthScale) + PETALS_TRAIL_GAP

/** The web part's height: 685 at normal text, more when the card or the trail grew. */
fun petalsBlockHeight(
    fontScale: Float,
    widthScale: Float,
): Float =
    petalsTrailTop(fontScale, widthScale) + petalsTrailHeight(fontScale, widthScale) +
        (PETALS_BLOCK_HEIGHT - PETALS_TRAIL_TOP - PETALS_TRAIL_HEIGHT)

/**
 * The largest text size, in sp, from [baseSp] down to [minShare] of it, for which [fits] is true; [minShare] of it when none
 * does. Used so a name is made smaller before a word is ever cut.
 */
fun fitSp(
    baseSp: Float,
    minShare: Float = 0.6f,
    fits: (Float) -> Boolean,
): Float {
    var share = 1f
    while (share > minShare) {
        val sp = baseSp * share
        if (fits(sp)) return sp
        share -= FIT_STEP
    }
    return baseSp * minShare
}

private const val FIT_STEP = 0.04f
