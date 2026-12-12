/*
 * MetroLoop (Metrolist fork), GPL-3.0.
 * T60: the three cover shapes of style A's Your Mix (research/style-a-measurements.md section 3): a "cookie" with 11 lobes
 * (depth .018 of the box), a "flower" with 6 petals (depth .045) and a plain circle. Each is a closed curve around the
 * centre of the box with radius r = .5 - d + d * cos(n * angle), drawn in 120 steps; the circle has no depth.
 */

package com.metrolist.shared.ui.metroloop.home.a

import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

enum class MixShapeKind(
    val lobes: Int,
    val depth: Float,
) {
    COOKIE(11, 0.018f),
    FLOWER(6, 0.045f),
    CIRCLE(1, 0f),
}

/** Steps around the curve. */
const val MIX_SHAPE_STEPS = 120

/** The curve as points in a unit box (0 to 1 each way), [MIX_SHAPE_STEPS] of them, so tests can check it without a canvas. */
fun coverShapePoints(kind: MixShapeKind): List<Pair<Float, Float>> =
    List(MIX_SHAPE_STEPS) { step ->
        val angle = 2.0 * PI * step / MIX_SHAPE_STEPS
        val radius = 0.5 - kind.depth + kind.depth * cos(kind.lobes * angle)
        (0.5 + radius * cos(angle)).toFloat() to (0.5 + radius * sin(angle)).toFloat()
    }

/** The shape's outline for a square box of [size] pixels. */
fun coverShape(
    kind: MixShapeKind,
    size: Float,
): Path =
    Path().apply {
        coverShapePoints(kind).forEachIndexed { index, (x, y) ->
            if (index == 0) moveTo(x * size, y * size) else lineTo(x * size, y * size)
        }
        close()
    }

/** [coverShape] as a Compose shape, so a layer can clip to it. */
class MixCoverShape(
    private val kind: MixShapeKind,
) : Shape {
    override fun createOutline(
        size: Size,
        layoutDirection: LayoutDirection,
        density: Density,
    ): Outline = Outline.Generic(coverShape(kind, size.width))
}
