/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 *
 * MetroLoop (Metrolist fork), GPL-3.0. Numbers after Obsidian Music v3.5.1
 * by Varun (github.com/Varun7009): Immersive Player Mode artwork geometry.
 * Re-implemented from recorded parameters; no Obsidian source copied.
 */

package com.metrolist.shared.ui.metroloop.immersive

import kotlin.math.max

/** The full-bleed art runs this far behind the title row so the title sits inside the fade. */
const val IMMERSIVE_ART_OVERLAP_DP = 36f

/**
 * How tall the full-bleed art is in this layout: it ends [IMMERSIVE_ART_OVERLAP_DP] below the top of the title, which
 * is measured. Before the title has been measured the recorded `H - nav - 296 dp` is used. It always starts at the very top.
 */
internal fun expandedArtHeightPx(
    titleTopPx: Float,
    overlapPx: Float,
    fallbackPx: Float,
    maxPx: Float,
): Float {
    val measured = if (titleTopPx.isNaN() || titleTopPx <= 0f) fallbackPx else titleTopPx + overlapPx
    return measured.coerceIn(0f, maxPx)
}

/**
 * The part of an image that fills a destination without stretching: centred, cropped on one axis, taken from inside the
 * image's [ArtworkContent] (the picture without its letterbox bars) so a bar can never reach the destination.
 * Reused, so drawing allocates nothing.
 */
internal class ImmersiveCrop {
    var left = 0f
        private set
    var top = 0f
        private set
    var width = 0f
        private set
    var height = 0f
        private set

    fun fill(
        imageWidth: Float,
        imageHeight: Float,
        dstWidth: Float,
        dstHeight: Float,
        content: ArtworkContent = ArtworkContent.Full,
    ) {
        if (imageWidth <= 0f || imageHeight <= 0f || dstWidth <= 0f || dstHeight <= 0f) {
            left = 0f
            top = 0f
            width = max(imageWidth, 0f)
            height = max(imageHeight, 0f)
            return
        }
        val contentLeft = imageWidth * content.left
        val contentTop = imageHeight * content.top
        val contentWidth = imageWidth * (content.right - content.left)
        val contentHeight = imageHeight * (content.bottom - content.top)
        val scale = max(dstWidth / contentWidth, dstHeight / contentHeight)
        width = dstWidth / scale
        height = dstHeight / scale
        left = contentLeft + (contentWidth - width) / 2f
        top = contentTop + (contentHeight - height) / 2f
    }
}

/**
 * The cover's gentle dissolve into the background. The sharp cover fades over its own blurred lower colours from
 * [IMMERSIVE_FADE_START] to [IMMERSIVE_FADE_END] with an eased, zero-slope ramp so no front or edge shows; the blurred
 * colours then dissolve into the moving background from [IMMERSIVE_UNDERLAY_FADE_START] to the bottom, so the moving
 * colours only join further down. Same fade for Flow, Cream and Twin whirl; the background itself is not dimmed.
 */
internal const val IMMERSIVE_FADE_START = 0.40f
internal const val IMMERSIVE_FADE_END = 0.84f
internal const val IMMERSIVE_UNDERLAY_FADE_START = 0.60f
internal const val IMMERSIVE_DISSOLVE_BLUR_DP = 28f

private fun smootherStep(
    edge0: Float,
    edge1: Float,
    value: Float,
): Float {
    val t = ((value - edge0) / (edge1 - edge0)).coerceIn(0f, 1f)
    return t * t * (3f - 2f * t)
}

/** Opacity of the sharp cover mask at [fraction] (0 = top of the art, 1 = bottom). */
internal fun immersiveFadeAlpha(fraction: Float): Float {
    val f = fraction.coerceIn(0f, 1f)
    return 1f - smootherStep(IMMERSIVE_FADE_START, IMMERSIVE_FADE_END, f)
}

/** Opacity of the blurred cover continuation behind the sharp cover; it carries the dissolve further down. */
internal fun immersiveUnderlayFadeAlpha(fraction: Float): Float {
    val f = fraction.coerceIn(0f, 1f)
    return 1f - smootherStep(IMMERSIVE_UNDERLAY_FADE_START, 1f, f)
}

/** Over Mist the sharp cover stays whole for longer and dissolves straight into its own blur, between these two heights. */
internal const val IMMERSIVE_MELT_START = 0.70f
internal const val IMMERSIVE_MELT_END = 0.964f

/** Where the sharp cover is gone over Mist: at the title's top, [overlapPx] above the art's end, and never below [IMMERSIVE_MELT_END]. */
internal fun immersiveMeltEnd(
    artHeightPx: Float,
    overlapPx: Float,
): Float {
    if (artHeightPx <= 0f) return IMMERSIVE_MELT_END
    return (1f - overlapPx / artHeightPx).coerceIn(IMMERSIVE_MELT_END - IMMERSIVE_MELT_START, IMMERSIVE_MELT_END)
}

/** Opacity of the sharp cover over Mist at [fraction] of the art's height, gone at [end], with flat ends so no edge shows. */
internal fun immersiveMeltAlpha(
    fraction: Float,
    end: Float = IMMERSIVE_MELT_END,
): Float {
    val length = IMMERSIVE_MELT_END - IMMERSIVE_MELT_START
    val t = ((fraction - end) / length + 1f).coerceIn(0f, 1f)
    return 1f - t * t * t * (t * (t * 6f - 15f) + 10f)
}

/** Stops of the masks that fade the bottom of the art into the background: vertical position, then opacity. */
internal val ImmersiveFadePositions =
    floatArrayOf(0f, 0.30f, 0.40f, 0.45f, 0.50f, 0.55f, 0.60f, 0.65f, 0.70f, 0.75f, 0.80f, 0.84f, 0.90f, 1f)
internal val ImmersiveFadeAlphas = FloatArray(ImmersiveFadePositions.size) { immersiveFadeAlpha(ImmersiveFadePositions[it]) }
internal val ImmersiveUnderlayFadeAlphas =
    FloatArray(ImmersiveFadePositions.size) { immersiveUnderlayFadeAlpha(ImmersiveFadePositions[it]) }

/** The art fades with its progress (lyrics open or close); the card of the earlier rounds is gone. */
internal fun immersiveLayerAlpha(progress: Float): Float = progress.coerceIn(0f, 1f)

/*
 * MetroLoop: T134, Immersive on a phone held sideways. The art is as tall as the window and starts at its very edge, under a camera
 * cutout too, on the cover's side. T147: it is as wide as it is tall, so a square cover is shown whole. It dissolves toward the deck
 * instead of downward.
 */

/** The deck's text starts this far past the middle. */
internal const val IMMERSIVE_SIDE_OVERLAP_DP = 24f

/** The part of the art that may reach past the start of the deck's text, where it is all but gone. */
private const val SIDE_ART_UNDER_TEXT = 0.05f

/**
 * How wide the sideways art is: as wide as the window is tall. Only a window nearly as tall as it is wide has no room for that beside
 * the deck; there it ends at the deck's text.
 */
internal fun sidewaysArtWidthPx(
    windowWidthPx: Float,
    windowHeightPx: Float,
    coverSideInsetPx: Float,
    deckSideInsetPx: Float,
    overlapPx: Float,
): Float {
    val content = (windowWidthPx - coverSideInsetPx - deckSideInsetPx).coerceAtLeast(0f)
    val deckTextStart = coverSideInsetPx + content / 2f + overlapPx
    return minOf(windowHeightPx, deckTextStart / (1f - SIDE_ART_UNDER_TEXT)).coerceIn(0f, windowWidthPx.coerceAtLeast(0f))
}

internal const val IMMERSIVE_SIDE_FADE_START = 0.75f
internal const val IMMERSIVE_SIDE_FADE_END = 0.98f
internal const val IMMERSIVE_SIDE_UNDERLAY_START = 0.82f

/** Opacity of the sharp sideways cover at [fraction] (0 = the window's edge, 1 = the deck). */
internal fun immersiveSideFadeAlpha(fraction: Float): Float =
    1f - smootherStep(IMMERSIVE_SIDE_FADE_START, IMMERSIVE_SIDE_FADE_END, fraction)

/** Opacity of its blurred continuation, which carries the dissolve to the end of the art. */
internal fun immersiveSideUnderlayAlpha(fraction: Float): Float = 1f - smootherStep(IMMERSIVE_SIDE_UNDERLAY_START, 1f, fraction)
