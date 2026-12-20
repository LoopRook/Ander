/*
 * MetroLoop (Metrolist fork), GPL-3.0.
 * T60: the cover shapes stay inside their box.
 */

package com.metrolist.shared.ui.metroloop.home.a

import kotlin.math.abs
import kotlin.math.hypot
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class MixShapesTest {
    @Test
    fun everyShapeHasEnoughPointsInsideTheUnitBox() {
        for (kind in MixShapeKind.entries) {
            val points = coverShapePoints(kind)
            assertEquals(if (kind == MixShapeKind.CAP) 180 else 120, points.size)
            points.forEach { (x, y) ->
                assertTrue(x in 0f..1f && y in 0f..1f, "$kind point $x,$y outside the box")
            }
        }
    }

    @Test
    fun theCircleIsRoundAndTouchesTheEdges() {
        coverShapePoints(MixShapeKind.CIRCLE).forEach { (x, y) ->
            assertTrue(abs(hypot(x - 0.5f, y - 0.5f) - 0.5f) < 0.001f)
        }
    }

    @Test
    fun theFlowerDipsByItsDepth() {
        val radii = coverShapePoints(MixShapeKind.FLOWER).map { (x, y) -> hypot(x - 0.5f, y - 0.5f) }
        assertTrue(abs(radii.max() - 0.5f) < 0.001f)
        assertTrue(abs(radii.min() - (0.5f - 2 * 0.045f)) < 0.005f)
    }

    @Test
    fun theBottleCapHasEighteenSmallWaves() {
        val radii = coverShapePoints(MixShapeKind.CAP).map { (x, y) -> hypot(x - 0.5f, y - 0.5f) }
        assertTrue(abs(radii.max() - 0.5f) < 0.001f)
        assertTrue(abs(radii.min() - (0.5f - 2 * 0.011f)) < 0.001f)
        val tops = radii.indices.count { radii[it] > radii[(it + 1) % radii.size] && radii[it] > radii[(it + radii.size - 1) % radii.size] }
        assertEquals(18, tops)
    }

    @Test
    fun theCookieDipsByItsDepth() {
        val radii = coverShapePoints(MixShapeKind.COOKIE).map { (x, y) -> hypot(x - 0.5f, y - 0.5f) }
        assertTrue(abs(radii.max() - 0.5f) < 0.001f)
        assertTrue(abs(radii.min() - (0.5f - 2 * 0.018f)) < 0.005f)
    }
}
