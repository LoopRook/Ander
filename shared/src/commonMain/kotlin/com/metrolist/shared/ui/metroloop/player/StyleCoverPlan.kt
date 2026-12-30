/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 *
 * MetroLoop (Metrolist fork), GPL-3.0.
 */

package com.metrolist.shared.ui.metroloop.player

import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import com.metrolist.shared.settings.HomeStyle
import com.metrolist.shared.settings.LiveBackgroundLook
import com.metrolist.shared.settings.PlayerThumbnailStyle
import com.metrolist.shared.ui.metroloop.home.mixSrgb
import com.metrolist.shared.ui.metroloop.home.walkTowards
import com.metrolist.shared.ui.metroloop.immersive.ArtworkContent
import com.metrolist.shared.ui.theme.contrastRatio
import kotlin.math.floor
import kotlin.math.min

/*
 * T166: the rules of the upright player's cover with Immersive artwork off. Mural puts cover and name on one card in the
 * cover's color, Slate lays the cover over two sheets of paper, and with the Mist background both show the whole cover over
 * its own blur. No Compose state here, so every rule is tested without a screen.
 */

/** How the cover and the song's name are laid out. */
internal enum class StyleCoverKind {
    /** Mural: one soft card in the cover's color carries both. */
    CARD,

    /** Slate: the cover in front of a paper sheet with the name, and a dark sheet further back. */
    PAPER,

    /** Mist: the cover alone, the name straight on its blur. */
    BLUR,
}

/** A phone held upright in Mural or Slate, with Immersive off and without Metrolist's fullscreen cover. */
internal fun styleCoverApplies(
    phone: Boolean,
    landscape: Boolean,
    homeStyle: HomeStyle,
    immersiveArtwork: Boolean,
    thumbnailStyle: PlayerThumbnailStyle,
): Boolean =
    phone && !landscape && homeStyle != HomeStyle.METROLIST && !immersiveArtwork &&
        thumbnailStyle != PlayerThumbnailStyle.FULLSCREEN

internal fun styleCoverKind(
    homeStyle: HomeStyle,
    liveBackground: Boolean,
    look: LiveBackgroundLook,
): StyleCoverKind =
    when {
        liveBackground && look == LiveBackgroundLook.MIST -> StyleCoverKind.BLUR
        homeStyle == HomeStyle.HOME_B -> StyleCoverKind.PAPER
        else -> StyleCoverKind.CARD
    }

/** The player wears the style's own colors: always over its page, and over Mist, whose wash is the page's color. */
internal fun styleCoverPageColors(
    liveBackground: Boolean,
    look: LiveBackgroundLook,
): Boolean = !liveBackground || look == LiveBackgroundLook.MIST

private const val VIDEO_ASPECT = 16f / 9f
private const val MIN_ASPECT = 0.56f
private const val MAX_ASPECT = 2.4f
private const val SQUARE_ENOUGH = 0.02f

/**
 * The shape (width over height) of the picture at [url]: what was measured of it without its black bars, or until then a guess,
 * so a video's frame does not open square first. Covers that are square but for a few pixels count as square.
 */
internal fun coverAspect(
    url: String?,
    content: ArtworkContent?,
): Float {
    val measured =
        content?.takeIf { it.sourceAspect > 0f }?.let {
            it.sourceAspect * (it.right - it.left) / (it.bottom - it.top).coerceAtLeast(0.01f)
        }
    val aspect = measured ?: if (url != null && isVideoPictureUrl(url)) VIDEO_ASPECT else 1f
    if (aspect in (1f - SQUARE_ENOUGH)..(1f + SQUARE_ENOUGH)) return 1f
    return aspect.coerceIn(MIN_ASPECT, MAX_ASPECT)
}

private fun isVideoPictureUrl(url: String): Boolean = "ytimg.com/vi" in url || "img.youtube.com/vi" in url

/** The largest size of [aspect] inside [maxWidth] by [maxHeight], in whole pixels. */
internal fun fitCover(
    maxWidth: Float,
    maxHeight: Float,
    aspect: Float,
): Size {
    if (maxWidth <= 0f || maxHeight <= 0f || aspect <= 0f) return Size.Zero
    val width = min(maxWidth, maxHeight * aspect)
    return Size(floor(width), floor(min(maxHeight, width / aspect)))
}

/** The sheets behind Slate's cover, in the coordinates of the name's box (its top is the cover's bottom edge). */
internal class PaperSheets(
    val back: Rect,
    val front: Rect,
)

/** The card behind Mural's cover and name: 12 dp around the cover, in the coordinates of the name's box. */
internal fun muralCard(
    cover: Size,
    name: Size,
    paddingPx: Float,
): Rect = Rect(-paddingPx, -cover.height - paddingPx, name.width + paddingPx, name.height)

/** Slate's sheets for a [cover] whose left edge is at [coverLeft]; [density] turns the drawn dp into pixels. */
internal fun slateSheets(
    cover: Size,
    coverLeft: Float,
    name: Size,
    density: Float,
    rtl: Boolean,
): PaperSheets {
    val backWidth = cover.width * (1f - BACK_FROM) + BACK_OVERHANG * density
    val backTop = -cover.height + BACK_DROP * density
    val backLeft = if (rtl) coverLeft - BACK_OVERHANG * density else coverLeft + cover.width * BACK_FROM
    return PaperSheets(
        back = Rect(backLeft, backTop, backLeft + backWidth, backTop + cover.height * BACK_HEIGHT),
        front = Rect(0f, -cover.height / 2f, name.width, name.height),
    )
}

private const val BACK_FROM = 0.45f
private const val BACK_OVERHANG = 28f
private const val BACK_DROP = 18f
private const val BACK_HEIGHT = 0.72f

/** Slate's cover is this much narrower than the room and sits this far off its middle, so both sheets show beside it. */
internal const val SLATE_COVER_INSET_DP = 4f
internal const val SLATE_COVER_SHIFT_DP = 14f

/** White text on the card is at least this readable; the softer artist line then stays above 4.5. */
internal const val CARD_TEXT_CONTRAST = 5.6

private const val CARD_COVER_SHARE = 0.78f
private const val CARD_EDGE_CONTRAST = 1.2
private val CardDepth = Color(0xFF121212)

/**
 * Mural's card: the cover's color, a little deeper, until white reads on it. On a dark [page] it is lifted again until it can be
 * told from the page, which a black cover would not be.
 */
internal fun muralCardColor(
    cover: Color,
    page: Color,
): Color {
    val start = mixSrgb(cover, CardDepth, CARD_COVER_SHARE)
    val deep = walkTowards(start, Color.Black) { contrastRatio(Color.White, it) >= CARD_TEXT_CONTRAST }
    return walkTowards(deep, Color.White) {
        contrastRatio(it, page) >= CARD_EDGE_CONTRAST || contrastRatio(Color.White, it) < CARD_TEXT_CONTRAST + 0.4
    }
}

/** How strong the page's color lies over Mist at the top bar, behind the cover and behind name and controls. */
internal class MistWash(
    val top: Float,
    val middle: Float,
    val bottom: Float,
)

internal fun mistWash(
    slate: Boolean,
    dark: Boolean,
): MistWash =
    when {
        slate && dark -> MistWash(0.753f, 0.47f, 0.784f)
        slate -> MistWash(0.66f, 0.5f, 0.816f)
        dark -> MistWash(0.66f, 0.4f, 0.706f)
        else -> MistWash(0.627f, 0.5f, 0.8f)
    }

private const val TITLE_MIN_DP = 28f
private const val TITLE_FONT_SCALE_MAX = 1.3f

/**
 * The title's height in dp: [drawnDp] as drawn, growing with the phone's text size up to 1.3 times, and smaller when the title is
 * longer than the line, down to 28 dp grown the same way; what still does not fit scrolls. [widthPerDp] is the title's width at
 * 1 dp.
 */
internal fun styleTitleDp(
    drawnDp: Float,
    fontScale: Float,
    widthPerDp: Float,
    available: Float,
): Float {
    val growth = fontScale.coerceIn(0.8f, TITLE_FONT_SCALE_MAX)
    val largest = drawnDp * growth
    if (widthPerDp <= 0f || available <= 0f) return largest
    return floor(available / widthPerDp).coerceIn(TITLE_MIN_DP * growth, largest)
}
