/*
 * MetroLoop (Metrolist fork), GPL-3.0.
 * T60: the three cover shapes of style A's Your Mix (research/style-a-measurements.md section 3): a "cookie" with 11 lobes
 * (depth .018 of the box), a "flower" with 6 petals (depth .045) and a plain circle. Each is a closed curve around the
 * centre of the box with radius r = .5 - d + d * cos(n * angle), drawn in at least 120 steps; the circle has no depth.
 * T115: a "bottle cap" with 18 small waves (depth .011), in more steps so its waves stay round.
 * T71: the web's Petals covers use the same curve with their own lobe counts and depths (see PetalsLayout.kt).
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
    CAP(18, 0.011f),
}

/** The fewest steps around the curve. */
const val MIX_SHAPE_STEPS = 120

/** Steps around a curve with [lobes] petals: ten for each, so many small waves do not turn into corners. */
fun mixShapeSteps(lobes: Int): Int = maxOf(MIX_SHAPE_STEPS, lobes * 10)

/** The curve with [lobes] petals dipping [depth] of the box, as points in a unit box, [steps] of them. */
fun lobedCoverPoints(
    lobes: Int,
    depth: Float,
    steps: Int = mixShapeSteps(lobes),
): List<Pair<Float, Float>> =
    List(steps) { step ->
        val angle = 2.0 * PI * step / steps
        val radius = 0.5 - depth + depth * cos(lobes * angle)
        (0.5 + radius * cos(angle)).toFloat() to (0.5 + radius * sin(angle)).toFloat()
    }

/** The curve as points in a unit box (0 to 1 each way), so tests can check it without a canvas. */
fun coverShapePoints(kind: MixShapeKind): List<Pair<Float, Float>> = lobedCoverPoints(kind.lobes, kind.depth)

/** A lobed curve's outline for a square box of [size] pixels. */
fun lobedCoverPath(
    lobes: Int,
    depth: Float,
    size: Float,
): Path =
    Path().apply {
        lobedCoverPoints(lobes, depth).forEachIndexed { index, (x, y) ->
            if (index == 0) moveTo(x * size, y * size) else lineTo(x * size, y * size)
        }
        close()
    }

/** The shape's outline for a square box of [size] pixels. */
fun coverShape(
    kind: MixShapeKind,
    size: Float,
): Path = lobedCoverPath(kind.lobes, kind.depth, size)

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
