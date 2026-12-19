// MetroLoop (Metrolist fork), GPL-3.0. Own effect, ported from ander-fx
package com.metrolist.shared.ui.metroloop.background

import androidx.compose.ui.graphics.Color
import kotlin.math.pow

private fun clamp01(value: Float): Float = value.coerceIn(0f, 1f)

private fun smoothstep(
    edge0: Float,
    edge1: Float,
    value: Float,
): Float {
    val t = clamp01((value - edge0) / (edge1 - edge0))
    return t * t * (3f - 2f * t)
}

/**
 * CPU version of ander-fx `readable()`: the soft luminance ceiling that keeps white text on the Live Background at
 * 4.5:1 or better. The gradient fallback uses it so the fallback and the shader share the same contrast contract.
 */
internal fun readableBackgroundColor(color: Color): Color {
    var r = clamp01(color.red)
    var g = clamp01(color.green)
    var b = clamp01(color.blue)
    val grey = r * 0.30f + g * 0.59f + b * 0.11f
    val saturation = 1f + 0.45f * smoothstep(0.25f, 0.85f, grey)
    r = (grey + (r - grey) * saturation).coerceAtLeast(0f)
    g = (grey + (g - grey) * saturation).coerceAtLeast(0f)
    b = (grey + (b - grey) * saturation).coerceAtLeast(0f)
    val luminance =
        r.toDouble().pow(2.2) * 0.2126 +
            g.toDouble().pow(2.2) * 0.7152 +
            b.toDouble().pow(2.2) * 0.0722
    val x = luminance / 0.160
    val scale = (1.0 + x * x).pow(-0.5 / 2.2).toFloat()
    return Color(clamp01(r * scale), clamp01(g * scale), clamp01(b * scale))
}

/** WCAG contrast ratio of white text over [color] (sRGB). */
internal fun whiteTextContrast(color: Color): Double {
    fun linear(channel: Float): Double {
        val c = channel.toDouble().coerceIn(0.0, 1.0)
        return if (c <= 0.04045) c / 12.92 else ((c + 0.055) / 1.055).pow(2.4)
    }
    val luminance = 0.2126 * linear(color.red) + 0.7152 * linear(color.green) + 0.0722 * linear(color.blue)
    return 1.05 / (luminance + 0.05)
}
