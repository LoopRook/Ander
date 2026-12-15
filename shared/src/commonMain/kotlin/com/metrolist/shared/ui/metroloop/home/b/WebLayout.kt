/*
 * MetroLoop (Metrolist fork), GPL-3.0.
 * T52: where the web's covers sit. Pure: one centre cover and up to five around it, in the mockup's places.
 * Coordinates are inside the web's own 392 x 404 area, which starts 142 design units into the part.
 */

package com.metrolist.shared.ui.metroloop.home.b

import com.metrolist.shared.ui.metroloop.home.picks.WebStop

/** One cover of the web, centred on ([x], [y]) inside the web area. */
data class WebNode(
    val artistId: String,
    val x: Float,
    val y: Float,
    val scale: Float,
    val centre: Boolean,
)

/** The web area, design units, from measurements section 7. */
const val WEB_AREA_WIDTH = 392f
const val WEB_AREA_HEIGHT = 404f

/** The cover's draw size before [WebNode.scale], design units. */
const val WEB_NODE_SIZE = 124f

/** Where the middle cover sits, in the web area. */
internal const val WEB_CENTRE_X = 196f
internal const val WEB_CENTRE_Y = 184f

/** How big the covers around the middle are. */
internal const val WEB_AROUND_SCALE = 0.6f

private const val CENTRE_SCALE = 1.22f

/** Where the covers around the middle go, in the order the picks list them: above, right, below right, below left, left. */
private val AroundPlaces =
    listOf(
        196f to 42f,
        328f to 140f,
        290f to 318f,
        102f to 318f,
        64f to 140f,
    )

/**
 * The covers drawn for [stop]: the middle one first, then the ones around it in the places above. Each artist appears
 * once: a repeat of the middle, a repeat of another cover or an artist without an id is left out, and the covers after
 * it close up so no place is left empty.
 */
fun webNodes(stop: WebStop): List<WebNode> {
    val out = ArrayList<WebNode>(AroundPlaces.size + 1)
    out += WebNode(stop.centre.id, WEB_CENTRE_X, WEB_CENTRE_Y, CENTRE_SCALE, centre = true)
    val seen = HashSet<String>(AroundPlaces.size + 1)
    seen += stop.centre.id
    for (artist in stop.around) {
        if (out.size > AroundPlaces.size) break
        if (artist.id.isBlank() || !seen.add(artist.id)) continue
        val (x, y) = AroundPlaces[out.size - 1]
        out += WebNode(artist.id, x, y, WEB_AROUND_SCALE, centre = false)
    }
    return out
}

/** A name's width under a cover, design units. */
const val WEB_LABEL_WIDTH = 120f

/** Where a name starts below the middle of a cover, in the cover's own 124 space. */
private const val WEB_LABEL_TOP = 134f

/** Where a name goes in the web area: [left] and [top] are its top left corner, [width] its width. All design units. */
data class WebLabelRect(
    val left: Float,
    val top: Float,
    val width: Float,
)

/**
 * The final place of the name under a cover whose middle is ([x], [y]) at [scale]: centred on x, [WEB_LABEL_WIDTH] wide,
 * starting where the mockup's name starts (134 in the cover's 124 space, so 72 under its middle, times the scale).
 */
fun webLabelRect(
    x: Float,
    y: Float,
    scale: Float,
): WebLabelRect = WebLabelRect(x - WEB_LABEL_WIDTH / 2f, y + (WEB_LABEL_TOP - WEB_NODE_SIZE / 2f) * scale, WEB_LABEL_WIDTH)

/**
 * What to draw the moment the cover [tappedId] is tapped, before the new web arrives: only that cover, in the middle.
 * The others are left out so they fade. An id that is not drawn changes nothing.
 */
fun optimisticWebNodes(
    nodes: List<WebNode>,
    tappedId: String,
): List<WebNode> {
    val tapped = nodes.firstOrNull { it.artistId == tappedId } ?: return nodes
    return listOf(WebNode(tapped.artistId, WEB_CENTRE_X, WEB_CENTRE_Y, CENTRE_SCALE, centre = true))
}

// ---- T89: Slate's song card, trail and progress line under the floating scene. Design units, like the scene. ----

/** The song card starts where the scene part ends (686), the 8 units after the scene included. */
const val WEB_CARD_TOP = FLOATING_PART_HEIGHT
const val WEB_CARD_SIDE = 16f
const val WEB_CARD_WIDTH = 360f
const val WEB_CARD_HEIGHT = 118f

/** The trail follows the card after 8 units; it is the mockup's 96 tall. */
const val WEB_TRAIL_TOP = WEB_CARD_TOP + WEB_CARD_HEIGHT + 8f
const val WEB_TRAIL_HEIGHT = 96f

/** The whole web part: scene, song card and trail. */
const val WEB_PART_HEIGHT = WEB_TRAIL_TOP + WEB_TRAIL_HEIGHT

/** Every tap target is at least this many dp on each side, at any phone width. */
const val WEB_MIN_TARGET_DP = 48f

/** The design size of [units] on a screen of [scale] times the 392 design, but never under [WEB_MIN_TARGET_DP] dp. */
fun webTargetDp(
    units: Float,
    scale: Float,
): Float = maxOf(units * scale, WEB_MIN_TARGET_DP)

const val WEB_CARD_TITLE_SP = 20f
const val WEB_CARD_ARTIST_SP = 14f
const val WEB_CARD_BUTTON_SP = 13f
const val WEB_CARD_TITLE_LINE = 1.1f
const val WEB_CARD_BUTTON_LINE = 1f

private const val CARD_PAD_X = 16f
private const val CARD_PAD_Y = 4f
private const val CARD_COLUMN_GAP = 12f
private const val CARD_BUTTON_WIDTH = 112f
private const val CARD_TARGET = 48f

/** A box inside the song card, in the card's own units. */
data class WebCardBox(
    val left: Float,
    val top: Float,
    val width: Float,
    val height: Float,
) {
    val right: Float get() = left + width
    val bottom: Float get() = top + height
}

/**
 * Where the card's four parts sit: the song title at the top left (two lines at most), the artist's name under it as a
 * button 48 tall, and on the right the heart above the Full song button. [fullSong] is the button's smallest box; it may
 * grow upwards to [fullSongRoom] when its label needs two lines at a large text size.
 */
data class WebCardBoxes(
    val title: WebCardBox,
    val artist: WebCardBox,
    val heart: WebCardBox,
    val fullSong: WebCardBox,
    val fullSongRoom: WebCardBox,
)

val WebCardLayout: WebCardBoxes =
    run {
        val textWidth = WEB_CARD_WIDTH - CARD_PAD_X * 2f - CARD_BUTTON_WIDTH - CARD_COLUMN_GAP
        val artistTop = WEB_CARD_HEIGHT - CARD_PAD_Y - CARD_TARGET
        val columnLeft = CARD_PAD_X + textWidth + CARD_COLUMN_GAP
        val heart = WebCardBox(columnLeft + CARD_BUTTON_WIDTH - CARD_TARGET, CARD_PAD_Y, CARD_TARGET, CARD_TARGET)
        WebCardBoxes(
            title = WebCardBox(CARD_PAD_X, CARD_PAD_Y, textWidth, artistTop - CARD_PAD_Y),
            artist = WebCardBox(CARD_PAD_X, artistTop, textWidth, CARD_TARGET),
            heart = heart,
            fullSong = WebCardBox(columnLeft, artistTop, CARD_BUTTON_WIDTH, CARD_TARGET),
            fullSongRoom = WebCardBox(columnLeft, heart.bottom, CARD_BUTTON_WIDTH, WEB_CARD_HEIGHT - CARD_PAD_Y - heart.bottom),
        )
    }

/** How many lines the song title may use in its box at [fontScale]: two when they fit, else one. */
fun webCardTitleLines(fontScale: Float): Int {
    val line = WEB_CARD_TITLE_SP * WEB_CARD_TITLE_LINE * fontScale.coerceAtLeast(0.1f)
    return (WebCardLayout.title.height / line).toInt().coerceIn(1, 2)
}

// The trail, from the mockup: a caption (14 sp, 1.4 line) and one row of tiles 48 x 52 with a 42 picture, 2 apart.
const val WEB_TRAIL_CAPTION_SP = 14f
const val WEB_TRAIL_ROW_TOP = 24f
const val WEB_TRAIL_TILE_WIDTH = 48f
const val WEB_TRAIL_TILE_HEIGHT = 52f
const val WEB_TRAIL_PICTURE = 42f
const val WEB_TRAIL_TILE_GAP = 2f

/** The ring round a trail picture: the liked one is red, where you are is the ink, both 3 units wide. */
const val WEB_TRAIL_RING = 3f

/** A picture that is neither liked nor current is drawn at this strength. */
const val WEB_TRAIL_DIM = 0.5f

/** The red line round the big panel is 5 units wide, the mockup's. */
const val WEB_LINE_STROKE = 5f

/** While a clip loads the line shows only this much of its start. */
const val WEB_LINE_LOADING = 0.02f

/**
 * Fills [out] with the line that has been drawn so far along the edge of a [width] x [height] box, going clockwise from the
 * top left corner: the top, the right side, the bottom, the left side. [inset] keeps the stroke inside the box. Each part
 * is four floats (x1, y1, x2, y2). Returns how many parts there are (0 to 4). [out] must hold 16 floats; no list is made, so
 * the drawing can call it every frame.
 */
fun fillEdgeLine(
    out: FloatArray,
    width: Float,
    height: Float,
    inset: Float,
    progress: Float,
): Int {
    val p = progress.coerceIn(0f, 1f)
    if (p <= 0f || width <= inset * 2f || height <= inset * 2f) return 0
    val w = width - inset * 2f
    val h = height - inset * 2f
    var left = p * 2f * (w + h)
    var count = 0
    for (side in 0..3) {
        val length = if (side % 2 == 0) w else h
        val used = minOf(left, length)
        if (used <= 0f) break
        val f = used / length
        val x1: Float
        val y1: Float
        val dx: Float
        val dy: Float
        when (side) {
            0 -> {
                x1 = inset
                y1 = inset
                dx = w
                dy = 0f
            }

            1 -> {
                x1 = inset + w
                y1 = inset
                dx = 0f
                dy = h
            }

            2 -> {
                x1 = inset + w
                y1 = inset + h
                dx = -w
                dy = 0f
            }

            else -> {
                x1 = inset
                y1 = inset + h
                dx = 0f
                dy = -h
            }
        }
        out[count * 4] = x1
        out[count * 4 + 1] = y1
        out[count * 4 + 2] = x1 + dx * f
        out[count * 4 + 3] = y1 + dy * f
        count++
        left -= used
    }
    return count
}

/** The bar Full song shows along the bottom of the big panel: [progress] of its width, [WEB_LINE_STROKE] tall. */
fun fullSongBarWidth(
    width: Float,
    progress: Float,
): Float = width * progress.coerceIn(0f, 1f)
