/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 *
 * MetroLoop (Metrolist fork), GPL-3.0. Design by MetroLoop (T100): the Timeline style's colours from the artwork and
 * from the app theme.
 */

package com.metrolist.shared.ui.metroloop.lyrics.timeline

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toArgb
import com.metrolist.shared.ui.metroloop.background.hslToColor
import com.metrolist.shared.ui.metroloop.background.hueDistance
import com.metrolist.shared.ui.metroloop.background.rgbToHsl
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.pow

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
    /** The track colour of phrase [index]: the three accents take turns, so neighbours stay easy to tell apart. */
    fun phraseColor(index: Int): Color {
        val slot = ((index % 3) + 3) % 3
        return when (slot) {
            0 -> accentStart
            1 -> accentEnd
            else -> accentTertiary
        }
    }

    /** The accent a phrase's words are tinted with: the same colour as that phrase's track. */
    fun wordAccent(index: Int): Color = phraseColor(index)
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
    private const val TERTIARY_HUE_SEPARATION = 70f
    private const val GREY_SATURATION = 0.08f
    private const val MIN_ACCENT_HUE_GAP = 34f
    private const val VIVID_MIN_SATURATION = 0.78f
    private const val VIVID_MAX_SATURATION = 0.97f
    private const val MESH_ACCENT_LIGHT_MIN = 0.62f
    private const val MESH_ACCENT_LIGHT_MAX = 0.80f
    private const val WASH_TOP_LIGHT_MIN = 0.09f
    private const val WASH_TOP_LIGHT_MAX = 0.14f
    private const val WASH_BOTTOM_LIGHT_MIN = 0.035f
    private const val WASH_BOTTOM_LIGHT_MAX = 0.055f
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

    /**
     * The palette of an artwork's four mesh colours. Three accents are chosen from boosted, readable versions of the
     * cover colours by maximising their distance in a perceptual space (CIELAB), then spread apart if the cover only
     * has close hues. Washes are very dark tints of the strongest cover colours. A grey cover stays neutral.
     */
    fun fromMeshColors(mesh: List<Color>): TimelinePalette {
        if (mesh.isEmpty()) return Default
        val slots = mesh.map(::slotOf)
        val colourful = slots.filter { it.saturation >= GREY_SATURATION }
        if (colourful.isEmpty()) {
            val grey = greyPalette(slots)
            val first = slots.first()
            val second = slots.getOrElse(1) { first }
            return grey.copy(
                ambientWashTop = deepTint(first, first, WASH_TOP_LIGHT_MIN, WASH_TOP_LIGHT_MAX),
                ambientWashBottom = deepTint(second, first, WASH_BOTTOM_LIGHT_MIN, WASH_BOTTOM_LIGHT_MAX),
            )
        }
        val source = if (slots.size >= 3) slots.take(4) else List(3) { slots[it % slots.size] }
        val candidates = source.map { legible(boostVibrant(it, MESH_ACCENT_LIGHT_MIN, MESH_ACCENT_LIGHT_MAX)) }
        val picked = pickThree(candidates)
        var endAccent = picked[1]
        var startAccent = legible(ensureGradientContrast(picked[0], endAccent))
        var tertiary = picked[2]
        if (!distinct(startAccent, endAccent)) {
            endAccent = legible(ensureGradientContrast(endAccent, startAccent))
        }
        if (!distinct(tertiary, endAccent) || !distinct(tertiary, startAccent)) {
            val tertiaryHsl = rgbToHsl(tertiary.toArgb())
            val endHue = rgbToHsl(endAccent.toArgb())[0]
            val startHue = rgbToHsl(startAccent.toArgb())[0]
            tertiary =
                legible(
                    hslToColor(
                        widestGapMiddle(endHue, startHue),
                        tertiaryHsl[1].coerceIn(0.82f, 0.96f),
                        tertiaryHsl[2].coerceIn(0.6f, 0.78f),
                    ),
                )
        }
        if (!distinct(tertiary, startAccent) || !distinct(tertiary, endAccent)) {
            val endHue = rgbToHsl(endAccent.toArgb())[0]
            val startHue = rgbToHsl(startAccent.toArgb())[0]
            tertiary = legible(hslToColor(widestGapMiddle(endHue, startHue), 0.9f, 0.7f))
        }
        val endHsl = rgbToHsl(endAccent.toArgb())
        val ring = legible(hslToColor(endHsl[0], endHsl[1] * 0.94f, minOf(0.92f, endHsl[2] + 0.18f)))
        val halo = legible(hslToColor(endHsl[0], endHsl[1] * 0.96f, 0.64f))
        val strongest = colourful.sortedWith(compareByDescending<Slot> { it.saturation }.thenByDescending { it.lightness })
        val topSlot = strongest.first()
        val bottomSlot = strongest.getOrElse(1) { topSlot }
        return TimelinePalette(
            accentStart = startAccent,
            accentEnd = endAccent,
            accentTertiary = tertiary,
            nodeRing = ring,
            nodeCore = NodeCore,
            haloGlow = halo,
            ambientWashTop = deepTint(topSlot, slots[0], WASH_TOP_LIGHT_MIN, WASH_TOP_LIGHT_MAX),
            ambientWashBottom = deepTint(bottomSlot, topSlot, WASH_BOTTOM_LIGHT_MIN, WASH_BOTTOM_LIGHT_MAX),
        )
    }

    /** The backdrop's base colour, which every accent is checked against. */
    private val Backdrop = Color(TimelineBackdropSpec.BASE)

    /** The least contrast an accent keeps against [Backdrop] (chosen; the WCAG figure for graphics). */
    const val MIN_ACCENT_CONTRAST = 3.0f

    /**
     * The colours from the app's colour scheme: the ribbon, word-tint, ring and halo colours come from [primary],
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

    /** Three neutral light greys of clearly different lightness, with a dark core and neutral halo. */
    private fun greyPalette(slots: List<Slot>): TimelinePalette {
        val baseHue = slots.firstOrNull()?.hue ?: 0f
        val bright = legible(hslToColor(baseHue, 0f, 0.86f))
        val mid = legible(hslToColor(baseHue, 0f, 0.70f))
        val soft = legible(hslToColor(baseHue, 0f, 0.78f))
        return TimelinePalette(
            accentStart = bright,
            accentEnd = mid,
            accentTertiary = soft,
            nodeRing = legible(hslToColor(baseHue, 0f, 0.92f)),
            nodeCore = NodeCore,
            haloGlow = legible(hslToColor(baseHue, 0f, 0.66f)),
            ambientWashTop = hslToColor(baseHue, 0f, 0.09f),
            ambientWashBottom = hslToColor(baseHue, 0f, 0.04f),
        )
    }

    /** Whether two accents can be told apart by hue (for colours) or by lightness. */
    private fun distinct(
        a: Color,
        b: Color,
    ): Boolean {
        val ah = rgbToHsl(a.toArgb())
        val bh = rgbToHsl(b.toArgb())
        val coloured = ah[1] >= GREY_SATURATION && bh[1] >= GREY_SATURATION
        return (coloured && hueDistance(ah[0], bh[0]) >= MIN_ACCENT_HUE_GAP) || abs(a.luminance() - b.luminance()) >= 0.1f
    }

    /** Picks three of [candidates] (three or four) whose closest pair is as far apart as possible in CIELAB. */
    private fun pickThree(candidates: List<Color>): List<Color> {
        if (candidates.size <= 3) {
            val out = candidates.toMutableList()
            while (out.size < 3) out += candidates[out.size % candidates.size]
            return out
        }
        var bestA = 0
        var bestB = 1
        var bestC = 2
        var bestMin = -1f
        var bestSum = -1f
        for (a in 0 until candidates.size - 2) {
            for (b in a + 1 until candidates.size - 1) {
                for (c in b + 1 until candidates.size) {
                    val ab = perceptualDistance(candidates[a], candidates[b])
                    val ac = perceptualDistance(candidates[a], candidates[c])
                    val bc = perceptualDistance(candidates[b], candidates[c])
                    val minD = minOf(ab, ac, bc)
                    val sum = ab + ac + bc
                    if (minD > bestMin + 1e-4f || (abs(minD - bestMin) <= 1e-4f && sum > bestSum)) {
                        bestA = a
                        bestB = b
                        bestC = c
                        bestMin = minD
                        bestSum = sum
                    }
                }
            }
        }
        return listOf(candidates[bestA], candidates[bestB], candidates[bestC])
    }

    private fun perceptualDistance(
        a: Color,
        b: Color,
    ): Float {
        val la = labOf(a)
        val lb = labOf(b)
        val dl = la[0] - lb[0]
        val da = la[1] - lb[1]
        val db = la[2] - lb[2]
        return dl * dl + da * da + db * db
    }

    private fun labOf(color: Color): FloatArray {
        val argb = color.toArgb()
        val r = linearChannel((argb shr 16) and 0xFF)
        val g = linearChannel((argb shr 8) and 0xFF)
        val b = linearChannel(argb and 0xFF)
        val x = (0.4124f * r + 0.3576f * g + 0.1805f * b) / 0.95047f
        val y = 0.2126f * r + 0.7152f * g + 0.0722f * b
        val z = (0.0193f * r + 0.1192f * g + 0.9505f * b) / 1.08883f
        val fx = labCurve(x)
        val fy = labCurve(y)
        val fz = labCurve(z)
        return floatArrayOf(116f * fy - 16f, 500f * (fx - fy), 200f * (fy - fz))
    }

    private fun linearChannel(value: Int): Float {
        val c = value / 255f
        return if (c <= 0.04045f) c / 12.92f else ((c + 0.055f) / 1.055f).pow(2.4f)
    }

    private fun labCurve(t: Float): Float = if (t > 0.008856f) t.pow(1f / 3f) else 7.787f * t + 16f / 116f

    /** Makes a cover or theme colour vivid and places its lightness in the given band. */
    private fun boostVibrant(
        slot: Slot,
        lightnessMin: Float,
        lightnessMax: Float,
    ): Color {
        val saturation = slot.saturation.coerceIn(VIVID_MIN_SATURATION, VIVID_MAX_SATURATION)
        val t = ((slot.lightness - 0.25f) / 0.55f).coerceIn(0f, 1f)
        val lightness = lightnessMin + (lightnessMax - lightnessMin) * t
        return hslToColor(slot.hue, saturation, lightness)
    }

    /** Turns [start] away from [end] when their hues are too close to tell apart. */
    private fun ensureGradientContrast(
        start: Color,
        end: Color,
    ): Color {
        val s = rgbToHsl(start.toArgb())
        val e = rgbToHsl(end.toArgb())
        if (hueDistance(s[0], e[0]) >= MIN_ACCENT_HUE_GAP) return start
        return hslToColor(
            (e[0] + FALLBACK_HUE_STEP) % 360f,
            max(s[1], VIVID_MIN_SATURATION).coerceAtMost(0.96f),
            s[2].coerceIn(0.6f, 0.78f),
        )
    }

    /** A very dark tint of [raw] (or [fallback] when [raw] is grey) with lightness inside the given band. */
    private fun deepTint(
        raw: Slot,
        fallback: Slot,
        minLightness: Float,
        maxLightness: Float,
    ): Color {
        val source = if (raw.saturation >= GREY_SATURATION) raw else fallback
        val mid = (minLightness + maxLightness) * 0.5f
        if (source.saturation < GREY_SATURATION) return hslToColor(source.hue, 0f, mid)
        val saturation = (source.saturation * 0.45f).coerceIn(0.2f, 0.45f)
        val lightness = (mid + (source.lightness - 0.5f) * 0.04f).coerceIn(minLightness, maxLightness)
        return hslToColor(source.hue, saturation, lightness)
    }
}
