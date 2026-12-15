/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 *
 * MetroLoop (Metrolist fork), GPL-3.0. Lyric styles after Obsidian Music v3.5.1
 * by Varun (github.com/Varun7009): the Timeline style's colours from the artwork. Re-implemented from the
 * original's numbers (score weights, 34/42/54 degree separations, lightness bands, the contrast fallback and the deep tint of
 * the washes); no Obsidian source copied.
 */

package com.metrolist.shared.ui.metroloop.lyrics.timeline

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toArgb
import com.metrolist.shared.ui.metroloop.background.hslToColor
import com.metrolist.shared.ui.metroloop.background.hueDistance
import com.metrolist.shared.ui.metroloop.background.rgbToHsl
import kotlin.math.abs

/** The colours of the Timeline stage. Fade between two palettes over [TimelinePaletteResolver.ANIMATION_MS]. */
data class TimelinePalette(
    val accentStart: Color,
    val accentEnd: Color,
    val accentTertiary: Color,
    val nodeRing: Color,
    val nodeCore: Color,
    val haloGlow: Color,
    val ambientWashTop: Color,
    val ambientWashBottom: Color,
) {
    // T100: own design goes here.
    fun phraseColor(index: Int): Color {
        TODO("T100")
    }

    // T100: own design goes here.
    fun wordAccent(index: Int): Color {
        TODO("T100")
    }
}

object TimelinePaletteResolver {
    const val ANIMATION_MS = 720

    val Default =
        TimelinePalette(
            accentStart = Color(0xFFFF3B8B),
            accentEnd = Color(0xFF47F57A),
            accentTertiary = Color(0xFF4AD2FF),
            nodeRing = Color(0xFF69FF96),
            nodeCore = Color(0xFF0A0D10),
            haloGlow = Color(0xFF39D97A),
            ambientWashTop = Color(0xFF14111E),
            ambientWashBottom = Color(0xFF07090D),
        )

    private const val FALLBACK_HUE_STEP = 84f
    private const val TERTIARY_FALLBACK_HUE_STEP = 148f
    private const val GREY_SATURATION = 0.08f
    private val NodeCore = Color(0xFF090B0F)

    private class Slot(
        val color: Color,
        val hue: Float,
        val saturation: Float,
        val lightness: Float,
    )

    private fun slotOf(color: Color): Slot {
        val hsl = rgbToHsl(color.toArgb())
        return Slot(color, hsl[0], hsl[1], hsl[2])
    }

    // T100: own design goes here.
    fun fromMeshColors(mesh: List<Color>): TimelinePalette {
        TODO("T100")
    }

    /** The backdrop's base colour, which every accent is checked against. */
    private val Backdrop = Color(TimelineBackdropSpec.BASE)

    /** The least contrast an accent keeps against [Backdrop] (chosen; the WCAG figure for graphics). */
    const val MIN_ACCENT_CONTRAST = 3.0f

    /**
     * The colours from the app's colour scheme (T33, ours): the ribbon, word-tint, ring and halo colours come from [primary],
     * [secondary] and [tertiary], while the washes stay [base]'s (the artwork's), so the backdrop stays dark. Light and dark
     * themes give the same result. Each colour is made vivid and light enough for the dark stage and kept at
     * [MIN_ACCENT_CONTRAST] against the backdrop. Colours too close to tell apart are spread: the start accent turns 84 degrees
     * from the end accent, and the tertiary takes the middle of the widest gap between the other two. An all-grey scheme gives
     * three light greys of different lightness.
     */
    fun fromThemeColors(
        primary: Color,
        secondary: Color,
        tertiary: Color,
        base: TimelinePalette,
    ): TimelinePalette {
        val p0 = slotOf(primary)
        val s0 = slotOf(secondary)
        val t0 = slotOf(tertiary)
        if (p0.saturation < GREY_SATURATION && s0.saturation < GREY_SATURATION && t0.saturation < GREY_SATURATION) {
            val grey = greyPalette(listOf(p0, s0, t0, t0))
            return grey.copy(ambientWashTop = base.ambientWashTop, ambientWashBottom = base.ambientWashBottom)
        }
        // A grey primary gives the end accent to the more colourful of the other two.
        val ordered =
            if (p0.saturation >= GREY_SATURATION) {
                listOf(p0, s0, t0)
            } else if (s0.saturation >= t0.saturation) {
                listOf(s0, t0, p0)
            } else {
                listOf(t0, s0, p0)
            }
        val p = ordered[0]
        val s = ordered[1]
        val t = ordered[2]
        val endAccent = legible(boostVibrant(p, 0.64f, 0.78f))
        val startAccent = legible(ensureGradientContrast(boostVibrant(s, 0.6f, 0.76f), endAccent))
        val endHsl = rgbToHsl(endAccent.toArgb())
        val startHue = rgbToHsl(startAccent.toArgb())[0]
        val tertiaryAccent =
            if (t.saturation >= GREY_SATURATION &&
                hueDistance(t.hue, endHsl[0]) >= TERTIARY_HUE_SEPARATION &&
                hueDistance(t.hue, startHue) >= TERTIARY_HUE_SEPARATION
            ) {
                boostVibrant(t, 0.62f, 0.78f)
            } else {
                hslToColor(widestGapMiddle(endHsl[0], startHue), endHsl[1].coerceIn(0.82f, 0.96f), endHsl[2].coerceIn(0.6f, 0.76f))
            }
        return TimelinePalette(
            accentStart = startAccent,
            accentEnd = endAccent,
            accentTertiary = legible(tertiaryAccent),
            nodeRing = hslToColor(endHsl[0], endHsl[1] * 0.94f, minOf(0.92f, endHsl[2] + 0.18f)),
            nodeCore = NodeCore,
            haloGlow = hslToColor(endHsl[0], endHsl[1] * 0.96f, 0.64f),
            ambientWashTop = base.ambientWashTop,
            ambientWashBottom = base.ambientWashBottom,
        )
    }

    /** The app scheme's colours as the rest of the app shows them (T38, ours): not spread apart and not made more vivid. */
    fun fromAppColors(
        primary: Color,
        secondary: Color,
        tertiary: Color,
        base: TimelinePalette,
    ): TimelinePalette = quiet(natural(slotOf(primary)), natural(slotOf(secondary)), natural(slotOf(tertiary)), base)

    /** One [color] in three shades (T38, ours). */
    fun fromOneColor(
        color: Color,
        base: TimelinePalette,
    ): TimelinePalette {
        val slot = slotOf(color)
        val shades = shadesOf(slot)
        return quiet(natural(slot), shades[1], shades[2], base)
    }

    private fun quiet(
        end: Color,
        start: Color,
        tertiary: Color,
        base: TimelinePalette,
    ): TimelinePalette {
        val e = rgbToHsl(end.toArgb())
        return base.copy(
            accentStart = start,
            accentEnd = end,
            accentTertiary = tertiary,
            nodeRing = hslToColor(e[0], e[1], minOf(0.92f, e[2] + 0.14f)),
            haloGlow = hslToColor(e[0], e[1], 0.64f),
        )
    }

    /** [slot] at its own hue and saturation, light enough for the dark stage. */
    private fun natural(slot: Slot): Color = legible(hslToColor(slot.hue, slot.saturation, slot.lightness.coerceIn(0.6f, 0.82f)))

    /** [slot]'s readable colour, a lighter shade and a deeper one. */
    private fun shadesOf(slot: Slot): List<Color> {
        val l = slot.lightness.coerceIn(0.6f, 0.82f)
        return listOf(
            natural(slot),
            legible(hslToColor(slot.hue, slot.saturation * 0.7f, minOf(0.88f, l + 0.16f))),
            legible(hslToColor(slot.hue, slot.saturation * 0.85f, l - 0.14f)),
        )
    }

    /** The contrast ratio of [color] against the backdrop's base colour. */
    fun backdropContrast(color: Color): Float = (color.luminance() + 0.05f) / (Backdrop.luminance() + 0.05f)

    /** [color] lightened, keeping its hue and saturation, until it reaches [MIN_ACCENT_CONTRAST] against the backdrop. */
    private fun legible(color: Color): Color {
        if (backdropContrast(color) >= MIN_ACCENT_CONTRAST) return color
        val hsl = rgbToHsl(color.toArgb())
        var l = hsl[2]
        var c = color
        while (backdropContrast(c) < MIN_ACCENT_CONTRAST && l < 0.95f) {
            l = minOf(0.95f, l + 0.02f)
            c = hslToColor(hsl[0], hsl[1], l)
        }
        return c
    }

    /** The hue in the middle of the wider of the two arcs between hues [a] and [b] (at least 90 degrees from both). */
    private fun widestGapMiddle(
        a: Float,
        b: Float,
    ): Float {
        val from = ((a % 360f) + 360f) % 360f
        val arc = ((((b - a) % 360f) + 360f) % 360f)
        // The arc from a to b going up is `arc`; the other way round is 360 - arc. Take the middle of the larger.
        return if (arc >= 180f) (from + arc / 2f) % 360f else (from + arc + (360f - arc) / 2f) % 360f
    }

    // T100: own design goes here.
    private fun greyPalette(slots: List<Slot>): TimelinePalette {
        TODO("T100")
    }

    private fun isYellow(hue: Float) = hue in YELLOW_FROM..YELLOW_TO

    // T100: own design goes here.
    private fun score(
        slot: Slot,
        anchorHue: Float,
    ): Float {
        TODO("T100")
    }

    // T100: own design goes here.
    private fun boostVibrant(
        slot: Slot,
        lightnessMin: Float,
        lightnessMax: Float,
    ): Color {
        TODO("T100")
    }

    // T100: own design goes here.
    private fun ensureGradientContrast(
        start: Color,
        end: Color,
    ): Color {
        TODO("T100")
    }

    // T100: own design goes here.
    private fun deepTint(
        raw: Slot,
        fallback: Slot,
        minLightness: Float,
        maxLightness: Float,
    ): Color {
        TODO("T100")
    }
}
