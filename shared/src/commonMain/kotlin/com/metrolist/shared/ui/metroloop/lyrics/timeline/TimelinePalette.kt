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
import com.metrolist.shared.ui.metroloop.background.rgbToHsl
import kotlin.math.abs
import kotlin.math.pow
import kotlin.math.sqrt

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

    private const val GREY_SATURATION = 0.08f
    private const val VIVID_MIN_SATURATION = 0.78f
    private const val VIVID_MAX_SATURATION = 0.97f
    private const val MESH_ACCENT_LIGHT_MIN = 0.62f
    private const val MESH_ACCENT_LIGHT_MAX = 0.80f
    private const val THEME_END_LIGHT_MIN = 0.64f
    private const val THEME_END_LIGHT_MAX = 0.78f
    private const val THEME_START_LIGHT_MIN = 0.60f
    private const val THEME_START_LIGHT_MAX = 0.76f
    private const val THEME_TERTIARY_LIGHT_MIN = 0.62f
    private const val THEME_TERTIARY_LIGHT_MAX = 0.78f
    private const val WASH_TOP_LIGHT_MIN = 0.09f
    private const val WASH_TOP_LIGHT_MAX = 0.14f
    private const val WASH_BOTTOM_LIGHT_MIN = 0.035f
    private const val WASH_BOTTOM_LIGHT_MAX = 0.055f

    /** The backdrop's base colour, which every accent is checked against. */
    private val Backdrop = Color(TimelineBackdropSpec.BASE)

    /** The least contrast an accent keeps against [Backdrop] (chosen; the WCAG figure for graphics). */
    const val MIN_ACCENT_CONTRAST = 3.0f

    /**
     * Phrases use three accents; each pair must be at least this far apart in CIELAB Delta E so neighbouring
     * tracks and words are easy to tell apart on the dark stage.
     */
    private const val ACCENT_SEPARATION_TARGET = 55.0

    /** The ring is a brighter relative of the end accent, at least this Delta E away from it. */
    private const val RING_SEPARATION_TARGET = 20.0

    /** The halo is a softer relative of the end accent, at least this Delta E away from it and readable. */
    private const val HALO_SEPARATION_TARGET = 8.0

    /** The halo keeps at least the accent contrast target against the backdrop. */
    private const val HALO_MIN_CONTRAST = MIN_ACCENT_CONTRAST

    /**
     * The unsung dot's core is a neutral near-black just lighter than the backdrop: this contrast ratio keeps the
     * dark disk visible without lifting it out of the stage.
     */
    private const val CORE_BACKDROP_CONTRAST = 1.12f

    private val NodeCore: Color = computedCore()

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

    private fun computedCore(): Color {
        val targetLum = ((Backdrop.luminance() + 0.05f) * CORE_BACKDROP_CONTRAST - 0.05f).coerceAtLeast(0f)
        var lo = 0
        var hi = 255
        while (lo < hi) {
            val mid = (lo + hi) ushr 1
            val lum = Color((0xFF000000L or (mid.toLong() shl 16) or (mid.toLong() shl 8) or mid.toLong())).luminance()
            if (lum >= targetLum) hi = mid else lo = mid + 1
        }
        val v = lo.toLong()
        return Color(0xFF000000L or (v shl 16) or (v shl 8) or v)
    }

    /**
     * The palette of an artwork's four mesh colours. Three accents are chosen from boosted, readable versions of the
     * colourful cover colours by maximising their distance in CIELAB, and missing or too-close accents are derived
     * from those colourful colours until every pair reaches [ACCENT_SEPARATION_TARGET]. Washes are very dark tints
     * of the strongest cover colours. A grey cover stays neutral.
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
        val boosted = colourful.take(4).map { legible(boostVibrant(it, MESH_ACCENT_LIGHT_MIN, MESH_ACCENT_LIGHT_MAX)) }
        val endAccent: Color
        val startAccent: Color
        val tertiary: Color
        if (boosted.size >= 3) {
            val picked = pickThree(boosted)
            endAccent = picked[1]
            startAccent =
                separatedAccent(
                    picked[0],
                    listOf(endAccent),
                    MESH_ACCENT_LIGHT_MIN,
                    MESH_ACCENT_LIGHT_MAX,
                )
            tertiary =
                separatedAccent(
                    picked[2],
                    listOf(startAccent, endAccent),
                    MESH_ACCENT_LIGHT_MIN,
                    MESH_ACCENT_LIGHT_MAX,
                )
        } else if (boosted.size == 2) {
            endAccent = boosted[1]
            startAccent =
                separatedAccent(
                    boosted[0],
                    listOf(endAccent),
                    MESH_ACCENT_LIGHT_MIN,
                    MESH_ACCENT_LIGHT_MAX,
                )
            tertiary =
                separatedAccent(
                    boosted[0],
                    listOf(startAccent, endAccent),
                    MESH_ACCENT_LIGHT_MIN,
                    MESH_ACCENT_LIGHT_MAX,
                )
        } else {
            endAccent = boosted[0]
            startAccent =
                separatedAccent(
                    endAccent,
                    listOf(endAccent),
                    MESH_ACCENT_LIGHT_MIN,
                    MESH_ACCENT_LIGHT_MAX,
                )
            tertiary =
                separatedAccent(
                    endAccent,
                    listOf(startAccent, endAccent),
                    MESH_ACCENT_LIGHT_MIN,
                    MESH_ACCENT_LIGHT_MAX,
                )
        }
        val strongest = colourful.sortedWith(compareByDescending<Slot> { it.saturation }.thenByDescending { it.lightness })
        val topSlot = strongest.first()
        val bottomSlot = strongest.getOrElse(1) { topSlot }
        return TimelinePalette(
            accentStart = startAccent,
            accentEnd = endAccent,
            accentTertiary = tertiary,
            nodeRing = ringOf(endAccent),
            nodeCore = NodeCore,
            haloGlow = haloOf(endAccent),
            ambientWashTop = deepTint(topSlot, slots[0], WASH_TOP_LIGHT_MIN, WASH_TOP_LIGHT_MAX),
            ambientWashBottom = deepTint(bottomSlot, topSlot, WASH_BOTTOM_LIGHT_MIN, WASH_BOTTOM_LIGHT_MAX),
        )
    }

    /**
     * The colours from the app's colour scheme: the ribbon, word-tint, ring and halo colours come from [primary],
     * [secondary] and [tertiary], while the washes stay [base]'s (the artwork's), so the backdrop stays dark. Light and
     * dark themes give the same result. Each colourful colour is made vivid and light enough for the dark stage and
     * kept at [MIN_ACCENT_CONTRAST] against the backdrop. Grey inputs never gain a hue; missing or too-close accents
     * are derived from the colourful ones until every pair reaches [ACCENT_SEPARATION_TARGET]. An all-grey scheme gives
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
        val endAccent = legible(boostVibrant(p, THEME_END_LIGHT_MIN, THEME_END_LIGHT_MAX))
        val startAccent =
            if (s.saturation >= GREY_SATURATION) {
                separatedAccent(
                    legible(boostVibrant(s, THEME_START_LIGHT_MIN, THEME_START_LIGHT_MAX)),
                    listOf(endAccent),
                    THEME_START_LIGHT_MIN,
                    THEME_START_LIGHT_MAX,
                )
            } else {
                separatedAccent(
                    endAccent,
                    listOf(endAccent),
                    THEME_START_LIGHT_MIN,
                    THEME_START_LIGHT_MAX,
                )
            }
        val tertiaryAccent =
            if (t.saturation >= GREY_SATURATION) {
                separatedAccent(
                    legible(boostVibrant(t, THEME_TERTIARY_LIGHT_MIN, THEME_TERTIARY_LIGHT_MAX)),
                    listOf(startAccent, endAccent),
                    THEME_TERTIARY_LIGHT_MIN,
                    THEME_TERTIARY_LIGHT_MAX,
                )
            } else {
                separatedAccent(
                    endAccent,
                    listOf(startAccent, endAccent),
                    THEME_TERTIARY_LIGHT_MIN,
                    THEME_TERTIARY_LIGHT_MAX,
                )
            }
        return TimelinePalette(
            accentStart = startAccent,
            accentEnd = endAccent,
            accentTertiary = legible(tertiaryAccent),
            nodeRing = ringOf(endAccent),
            nodeCore = NodeCore,
            haloGlow = haloOf(endAccent),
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

    /** A neutral ring moved toward white from [end] until it reaches the ring Delta E target and stays readable. */
    private fun ringOf(end: Color): Color = shiftedLightness(end, RING_SEPARATION_TARGET, MIN_ACCENT_CONTRAST)

    /** A softer halo along [end]'s hue, separated by the halo Delta E target and at least readable. */
    private fun haloOf(end: Color): Color = shiftedLightness(end, HALO_SEPARATION_TARGET, HALO_MIN_CONTRAST)

    private fun shiftedLightness(
        base: Color,
        targetDeltaE: Double,
        minContrast: Float,
    ): Color {
        val hsl = rgbToHsl(base.toArgb())
        val hue = hsl[0]
        val saturation = hsl[1]
        val baseLightness = hsl[2]
        for (i in 1..100) {
            val l = (baseLightness + i * 0.01f).coerceAtMost(0.99f)
            if (l <= baseLightness) break
            val candidate = legible(hslToColor(hue, saturation, l))
            if (backdropContrast(candidate) >= minContrast && perceptualDistance(candidate, base) >= targetDeltaE) {
                return candidate
            }
        }
        for (i in 1..100) {
            val l = (baseLightness - i * 0.01f).coerceAtLeast(0.02f)
            if (l >= baseLightness) break
            val candidate = hslToColor(hue, saturation, l)
            if (backdropContrast(candidate) >= minContrast && perceptualDistance(candidate, base) >= targetDeltaE) {
                return legible(candidate)
            }
        }
        return legible(Color.White)
    }

    /** Three neutral light greys of clearly different lightness, with a computed dark core, ring and neutral halo. */
    private fun greyPalette(slots: List<Slot>): TimelinePalette {
        val baseHue = slots.firstOrNull()?.hue ?: 0f
        val bright = legible(hslToColor(baseHue, 0f, 0.86f))
        val mid = legible(hslToColor(baseHue, 0f, 0.70f))
        val soft = legible(hslToColor(baseHue, 0f, 0.78f))
        return TimelinePalette(
            accentStart = bright,
            accentEnd = mid,
            accentTertiary = soft,
            nodeRing = ringOf(mid),
            nodeCore = NodeCore,
            haloGlow = haloOf(mid),
            ambientWashTop = hslToColor(baseHue, 0f, 0.09f),
            ambientWashBottom = hslToColor(baseHue, 0f, 0.04f),
        )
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
        var bestMin = -1.0
        var bestSum = -1.0
        for (a in 0 until candidates.size - 2) {
            for (b in a + 1 until candidates.size - 1) {
                for (c in b + 1 until candidates.size) {
                    val ab = perceptualDistance(candidates[a], candidates[b])
                    val ac = perceptualDistance(candidates[a], candidates[c])
                    val bc = perceptualDistance(candidates[b], candidates[c])
                    val minD = minOf(ab, ac, bc)
                    val sum = ab + ac + bc
                    if (minD > bestMin + 1e-4 || (abs(minD - bestMin) <= 1e-4 && sum > bestSum)) {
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

    internal fun perceptualDistance(
        a: Color,
        b: Color,
    ): Double {
        val la = labOf(a)
        val lb = labOf(b)
        val dl = (la[0] - lb[0]).toDouble()
        val da = (la[1] - lb[1]).toDouble()
        val db = (la[2] - lb[2]).toDouble()
        return sqrt(dl * dl + da * da + db * db)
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

    /** Makes a cover or theme colour vivid and places its lightness in the given band; a grey stays neutral. */
    private fun boostVibrant(
        slot: Slot,
        lightnessMin: Float,
        lightnessMax: Float,
    ): Color {
        val saturation = if (slot.saturation < GREY_SATURATION) 0f else slot.saturation.coerceIn(VIVID_MIN_SATURATION, VIVID_MAX_SATURATION)
        val t = ((slot.lightness - 0.25f) / 0.55f).coerceIn(0f, 1f)
        val lightness = lightnessMin + (lightnessMax - lightnessMin) * t
        return hslToColor(if (saturation == 0f) 0f else slot.hue, saturation, lightness)
    }

    /**
     * Returns [candidate] when it already sits at least [ACCENT_SEPARATION_TARGET] CIELAB Delta E from every anchor.
     * Otherwise it searches around the candidate's hue and lightness band for the smallest change that reaches the
     * target, keeping the colour vivid and readable; this replaces any fixed hue shift.
     */
    private fun separatedAccent(
        candidate: Color,
        anchors: List<Color>,
        lightnessMin: Float,
        lightnessMax: Float,
    ): Color {
        fun distance(color: Color): Double = anchors.minOf { perceptualDistance(color, it) }
        if (distance(candidate) >= ACCENT_SEPARATION_TARGET) return candidate
        val hsl = rgbToHsl(candidate.toArgb())
        val hue = ((hsl[0] % 360f) + 360f) % 360f
        val saturation = hsl[1].coerceIn(VIVID_MIN_SATURATION, VIVID_MAX_SATURATION)
        val baseL = hsl[2].coerceIn(lightnessMin, lightnessMax)
        var best = legible(hslToColor(hue, saturation, baseL))
        var bestDistance = distance(best)
        val lightnessChoices =
            floatArrayOf(
                baseL,
                (baseL + 0.04f).coerceAtMost(lightnessMax),
                (baseL - 0.04f).coerceAtLeast(lightnessMin),
                (baseL + 0.08f).coerceAtMost(lightnessMax),
                (baseL - 0.08f).coerceAtLeast(lightnessMin),
            )
        for (l in lightnessChoices) {
            val c = legible(hslToColor(hue, saturation, l))
            val d = distance(c)
            if (d > bestDistance) {
                best = c
                bestDistance = d
            }
            if (d >= ACCENT_SEPARATION_TARGET) return c
        }
        for (step in 1..180) {
            for (sign in intArrayOf(1, -1)) {
                if (step == 180 && sign == -1) continue
                val h = (hue + step * sign + 360f) % 360f
                for (l in lightnessChoices) {
                    val c = legible(hslToColor(h, saturation, l))
                    val d = distance(c)
                    if (d > bestDistance) {
                        best = c
                        bestDistance = d
                    }
                    if (d >= ACCENT_SEPARATION_TARGET) return c
                }
            }
        }
        return best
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
