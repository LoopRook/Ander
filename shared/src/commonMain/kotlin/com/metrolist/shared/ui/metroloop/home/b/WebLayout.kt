/*
 * MetroLoop (Metrolist fork), GPL-3.0.
 * T52: where the web's covers sit. Pure: one centre cover and up to five around it, in the mockup's places.
 * Coordinates are inside the web's own 392 x 404 area, which starts 142 design units into the part.
 * Slate's web is drawn from the big-panel layout below; Mural still uses the shared webNodes places above.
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

// ---- Slate's web, option 1 "All in the big panel": one big panel, two over three suggestions, then the trail. ----

/** A box in the web's design units. */
data class WebBox(
    val left: Float,
    val top: Float,
    val width: Float,
    val height: Float,
) {
    val right: Float get() = left + width
    val bottom: Float get() = top + height

    /** True when the two boxes share more than an edge. */
    fun overlaps(other: WebBox): Boolean = left < other.right && other.left < right && top < other.bottom && other.top < bottom

    /** True when ([x], [y]) lies inside or on the edge of this box. */
    fun contains(
        x: Float,
        y: Float,
    ): Boolean = x >= left && x <= right && y >= top && y <= bottom
}

/** The phone width the Slate mockup was drawn for. */
const val WEB_DESIGN_WIDTH = 392f

/** The whole web part, heading included: the mockup's 686. */
const val WEB_PART_HEIGHT = 686f

/** Side padding of the web's content: 16 units each side, 360 wide. */
const val WEB_SIDE = 16f
const val WEB_WIDTH = 360f

/** The big panel: full content width, 236 tall, starting at 92 under the heading. */
const val WEB_HERO_TOP = 92f
const val WEB_HERO_LEFT = WEB_SIDE
const val WEB_HERO_WIDTH = WEB_WIDTH
const val WEB_HERO_HEIGHT = 236f

/** The fact line under the big panel. */
const val WEB_FACT_TOP = 339f
const val WEB_FACT_SP = 13f
const val WEB_FACT_LINE = 1.3f

/** The two suggestion rows: two over three, each row filling the content width with 10 unit gaps. */
const val WEB_SUGGESTION_TOP = 364f
const val WEB_SUGGESTION_GAP = 10f
const val WEB_SUGGESTION_TOP_HEIGHT = 96f
const val WEB_SUGGESTION_BOTTOM_HEIGHT = 112f
const val WEB_SUGGESTION_TOP_COVER = 64f
const val WEB_SUGGESTION_BOTTOM_COVER = 56f
const val WEB_SUGGESTION_NAME_TOP = 11f
const val WEB_SUGGESTION_NAME_PAD = 12f
const val WEB_SUGGESTION_NAME_MAX_SP = 21f
const val WEB_SUGGESTION_NAME_LINE = 1.04f

/** The heading: 24 sp at line height 30, over the 344 content width, with 8 below it before the big panel. */
const val WEB_HEADING_LEFT = 24f
const val WEB_HEADING_TOP = 54f
const val WEB_HEADING_SP = 24f
const val WEB_HEADING_WIDTH = 344f
const val WEB_HEADING_LINE = 1.25f
const val WEB_HEADING_GAP = 8f

/** The trail follows the suggestions: its top is the mockup's 594 and its band is 84 tall. */
const val WEB_TRAIL_TOP = 594f
const val WEB_TRAIL_HEIGHT = 84f

/** Every tap target is at least this many dp on each side, at any phone width. */
const val WEB_MIN_TARGET_DP = 48f

/** The design size of [units] on a screen of [scale] times the 392 design, but never under [WEB_MIN_TARGET_DP] dp. */
fun webTargetDp(
    units: Float,
    scale: Float,
): Float = maxOf(units * scale, WEB_MIN_TARGET_DP)

// ---- The big panel's pieces, in the panel's own 360 x 236 design units. ----
const val WEB_HERO_NAME_LEFT = 16f
const val WEB_HERO_NAME_TOP = 15f
const val WEB_HERO_NAME_WIDTH = 328f
const val WEB_HERO_NAME_MAX_SP = 42f
const val WEB_HERO_NAME_LINE = 1.04f
const val WEB_SONG_LEFT = 16f
const val WEB_SONG_TOP = 74f
const val WEB_SONG_WIDTH = 160f
const val WEB_SONG_SP = 20f
const val WEB_SONG_MIN_SP = 12f
const val WEB_SONG_LINE = 1.1f
const val WEB_SONG_MAX_LINES = 3
const val WEB_HERO_COVER_LEFT = 188f
const val WEB_HERO_COVER_TOP = 64f
const val WEB_HERO_COVER_SIZE = 172f
const val WEB_HEART_CENTRE_X = 32f
const val WEB_HEART_CENTRE_Y = 200f
const val WEB_HEART_BOX = 48f
const val WEB_FULL_LEFT = 60f
const val WEB_FULL_BOTTOM = 224f
const val WEB_FULL_WIDTH = 116f
const val WEB_FULL_HEIGHT = 48f
const val WEB_BUTTON_SP = 13f
const val WEB_BUTTON_LINE = 1f
const val WEB_BUTTON_PAD = 8f
const val WEB_BUTTON_ICON = 16f
const val WEB_BUTTON_ICON_GAP = 4f

/** The big panel's laid-out boxes, relative to the panel top left corner. */
data class WebHeroLayout(
    val name: WebBox,
    val nameSp: Float,
    val song: WebBox,
    val songSp: Float,
    val songMaxLines: Int,
    val songEllipsized: Boolean,
    val cover: WebBox,
    val artistTouch: WebBox,
    val likeTouch: WebBox,
    val fullSongTouch: WebBox,
)

/**
 * Lays out the big panel's name, song, cover and three touch areas at [fontScale] on a screen of [scale] times the
 * design. The name shrinks until it fits one line above the cover; the song starts at 20 sp and shrinks or wraps until
 * it fits its room, only a very long song title ending in an ellipsis. The no-song message is never cut and has the
 * whole panel under the song, since Like and Full song are hidden. Like and Full song keep their own 48 dp touch areas
 * inside the panel, apart from each other and from the cover.
 */
fun webHeroLayout(
    artistName: String,
    songText: String?,
    fontScale: Float,
    scale: Float,
    measureName: WebMeasure,
    measureSong: WebMeasure,
    noSample: Boolean = false,
): WebHeroLayout {
    val fs = fontScale.coerceAtLeast(0.1f)
    val cover = WebBox(WEB_HERO_COVER_LEFT, WEB_HERO_COVER_TOP, WEB_HERO_COVER_SIZE, WEB_HERO_COVER_SIZE)
    val minTouch = WEB_MIN_TARGET_DP / scale.coerceAtLeast(0.1f)

    val likeSize = maxOf(WEB_HEART_BOX, minTouch)
    val like =
        WebBox(
            WEB_HEART_CENTRE_X - likeSize / 2f,
            WEB_HEART_CENTRE_Y - likeSize / 2f,
            likeSize,
            likeSize,
        )
    val fullHeight = maxOf(WEB_FULL_HEIGHT, minTouch)
    val fullLeft = maxOf(WEB_FULL_LEFT, like.right + 2f)
    val fullWidth = maxOf(WEB_FULL_WIDTH, minTouch)
    val full = WebBox(fullLeft, WEB_FULL_BOTTOM - fullHeight, fullWidth, fullHeight)

    val nameHeight = (cover.top - WEB_HERO_NAME_TOP).coerceAtLeast(1f)
    val nameFit =
        fitWebText(
            text = artistName,
            width = WEB_HERO_NAME_WIDTH,
            height = nameHeight,
            maxSp = WEB_HERO_NAME_MAX_SP,
            minSp = 6f,
            maxLines = 1,
            lineFactor = WEB_HERO_NAME_LINE,
            fontScale = fs,
            measure = measureName,
        )
    val nameLine = nameFit.sp * WEB_HERO_NAME_LINE * fs
    val name = WebBox(WEB_HERO_NAME_LEFT, WEB_HERO_NAME_TOP, WEB_HERO_NAME_WIDTH, nameLine)
    val nameWidth = if (artistName.isEmpty()) 0f else measureName(artistName, nameFit.sp).coerceAtMost(WEB_HERO_NAME_WIDTH)
    val artistHeight = maxOf(nameLine, minTouch).coerceAtMost(cover.top)
    val artistTop = minOf(WEB_HERO_NAME_TOP, (cover.top - artistHeight).coerceAtLeast(0f))
    val artistWidth = minOf(maxOf(nameWidth, minTouch), WEB_HERO_NAME_WIDTH)
    val artistTouch = WebBox(WEB_HERO_NAME_LEFT, artistTop, artistWidth, artistHeight)

    val songLimit = if (noSample) WEB_HERO_HEIGHT - 16f else minOf(like.top, full.top) - 4f
    val songRoom = (songLimit - WEB_SONG_TOP).coerceAtLeast(0f)
    val songFit =
        if (songText.isNullOrEmpty() || songRoom <= 0f) {
            null
        } else {
            fitWebText(
                text = songText,
                width = WEB_SONG_WIDTH,
                height = songRoom,
                maxSp = WEB_SONG_SP,
                minSp = WEB_SONG_MIN_SP,
                maxLines = WEB_SONG_MAX_LINES,
                lineFactor = WEB_SONG_LINE,
                fontScale = fs,
                measure = measureSong,
                allowEllipsis = !noSample,
            )
        }
    val songSp = songFit?.sp ?: WEB_SONG_SP
    val songLine = songSp * WEB_SONG_LINE * fs
    val maxLines =
        if (songText.isNullOrEmpty() || songRoom < songLine) {
            0
        } else {
            (songRoom / songLine).toInt().coerceIn(1, WEB_SONG_MAX_LINES)
        }
    val needed =
        if (songText.isNullOrEmpty() || maxLines == 0) {
            0
        } else {
            wrappedLineCount(songText, WEB_SONG_WIDTH) { s -> measureSong(s, songSp) }
        }
    val songBox = WebBox(WEB_SONG_LEFT, WEB_SONG_TOP, WEB_SONG_WIDTH, maxLines * songLine)
    return WebHeroLayout(
        name = name,
        nameSp = nameFit.sp,
        song = songBox,
        songSp = songSp,
        songMaxLines = maxLines,
        songEllipsized = needed > maxLines,
        cover = cover,
        artistTouch = artistTouch,
        likeTouch = like,
        fullSongTouch = full,
    )
}

/** The big panel's page box, in web-part design units. */
val WebHeroBox: WebBox = WebBox(WEB_HERO_LEFT, WEB_HERO_TOP, WEB_HERO_WIDTH, WEB_HERO_HEIGHT)

/** One suggestion panel's place in the web part, in design units. */
data class WebSuggestionSpot(
    val artistId: String,
    val index: Int,
    val left: Float,
    val top: Float,
    val width: Float,
    val height: Float,
    val coverSize: Float,
    val dark: Boolean,
) {
    val box: WebBox get() = WebBox(left, top, width, height)
}

/**
 * Where the suggestion panels go, in reading order. Five are two over three as the mockup draws them; four are two over
 * two; three, two and one fill one row each. Every row spans the full content width with equal columns and 10 unit gaps,
 * so a missing suggestion leaves no hole.
 */
fun webSuggestionSpots(
    artistIds: List<String>,
    topOffset: Float = 0f,
): List<WebSuggestionSpot> {
    val ids = artistIds.take(5)
    if (ids.isEmpty()) return emptyList()
    val rows = if (ids.size <= 3) listOf(ids.size) else listOf(2, ids.size - 2)
    val out = ArrayList<WebSuggestionSpot>(ids.size)
    var y = WEB_SUGGESTION_TOP + topOffset
    var index = 0
    rows.forEachIndexed { rowIndex, count ->
        val topStyle = (rows.size == 1 && count <= 2) || (rows.size > 1 && rowIndex == 0)
        val height = if (topStyle) WEB_SUGGESTION_TOP_HEIGHT else WEB_SUGGESTION_BOTTOM_HEIGHT
        val cover = if (topStyle) WEB_SUGGESTION_TOP_COVER else WEB_SUGGESTION_BOTTOM_COVER
        val colWidth = (WEB_WIDTH - WEB_SUGGESTION_GAP * (count - 1)) / count
        val patternRow = if (rows.size == 1 && count == 3) 1 else rowIndex
        for (col in 0 until count) {
            val id = ids[index]
            out +=
                WebSuggestionSpot(
                    artistId = id,
                    index = index,
                    left = WEB_SIDE + col * (colWidth + WEB_SUGGESTION_GAP),
                    top = y,
                    width = colWidth,
                    height = height,
                    coverSize = cover,
                    dark = (patternRow + col) % 2 == 0,
                )
            index++
        }
        y += height + WEB_SUGGESTION_GAP
    }
    return out
}

/** The trail's tiles, from the mockup: a row of tiles 48 x 52 with a 42 picture, 2 apart. */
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
