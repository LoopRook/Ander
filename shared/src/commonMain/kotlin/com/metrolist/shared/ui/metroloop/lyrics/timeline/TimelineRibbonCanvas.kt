/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 *
 * MetroLoop (Metrolist fork), GPL-3.0. Lyric styles after Obsidian Music v3.5.1
 * by Varun (github.com/Varun7009): drawing the Timeline ribbon (the revealed tracks and connectors in full phrase colour,
 * the pale sung trail, a dot on every word with its glow, the comet on a revealing connector). Re-implemented from the
 * original's numbers; no Obsidian source copied.
 */

package com.metrolist.shared.ui.metroloop.lyrics.timeline

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.lerp
import kotlin.math.max
import kotlin.math.min

/**
 * What the ribbon reuses from frame to frame: the strokes, two paths rebuilt in place every frame (rewinding a path does not
 * allocate), and the glow brushes. A glow brush is made once per phrase colour at a fixed radius around the origin and drawn
 * moved and scaled to each dot, so a frame makes no brush; a brush is rebuilt only when its colour changes (a new song's
 * palette fading in).
 */
internal class TimelineDrawCache {
    private var world: TimelineWorld? = null
    private var density = 0f
    val segment = Path()
    val trail = Path()

    var trackStroke = Stroke(1f)
        private set
    var dotStroke = Stroke(1f)
        private set

    private val haloColors = arrayOfNulls<Color>(SLOTS)
    private val halos = arrayOfNulls<Brush>(SLOTS)
    private val cometColors = arrayOfNulls<Color>(SLOTS)
    private val comets = arrayOfNulls<Brush>(SLOTS)

    /** Rebuilds what depends on the layout or the density; does nothing (and allocates nothing) while both are the same. */
    fun bind(
        world: TimelineWorld,
        density: Float,
    ) {
        if (world === this.world && density == this.density) return
        this.world = world
        this.density = density
        val m = world.metrics
        trackStroke = Stroke(width = m.lineStrokeDp * density, cap = StrokeCap.Round, join = StrokeJoin.Round)
        dotStroke = Stroke(width = m.drawnRingStrokeDp * density)
    }

    /** The dot halo for phrase colour [color] (slot [slot]): the original's six stops, white at the centre to the colour. */
    fun halo(
        slot: Int,
        color: Color,
    ): Brush {
        val cached = halos[slot]
        if (cached != null && haloColors[slot] == color) return cached
        val white = Color.White
        return Brush
            .radialGradient(
                0f to white.copy(alpha = 0.98f),
                0.16f to white.copy(alpha = 0.84f),
                0.3f to lerp(white, color, 0.42f).copy(alpha = 0.56f),
                0.46f to lerp(white, color, 0.65f).copy(alpha = 0.3f),
                0.64f to color.copy(alpha = 0.13f),
                0.82f to color.copy(alpha = 0.04f),
                1f to Color.Transparent,
                center = Offset.Zero,
                radius = UNIT_RADIUS,
            ).also {
                halos[slot] = it
                haloColors[slot] = color
            }
    }

    /** The comet at the head of a revealing connector into a phrase of colour [color]: white, the colour at 0.38, clear. */
    fun comet(
        slot: Int,
        color: Color,
    ): Brush {
        val cached = comets[slot]
        if (cached != null && cometColors[slot] == color) return cached
        return Brush
            .radialGradient(
                0f to Color.White.copy(alpha = 0.85f),
                0.38f to color.copy(alpha = 0.42f),
                1f to Color.Transparent,
                center = Offset.Zero,
                radius = UNIT_RADIUS,
            ).also {
                comets[slot] = it
                cometColors[slot] = color
            }
    }

    companion object {
        /** One brush per phrase colour (three) plus one for the line-only marker. */
        const val SLOTS = 4
        const val MARKER_SLOT = 3

        /** The radius the glow brushes are made at; each glow is drawn scaled from it. */
        const val UNIT_RADIUS = 64f
    }
}

/** Draws [brush] (made at [TimelineDrawCache.UNIT_RADIUS] around the origin) as a glow of [radius] at [center], added on. */
private fun DrawScope.drawGlow(
    brush: Brush,
    center: Offset,
    radius: Float,
    alpha: Float,
) {
    if (radius <= 0f || alpha <= 0f) return
    val k = radius / TimelineDrawCache.UNIT_RADIUS
    withTransform({
        translate(center.x, center.y)
        scale(k, k, Offset.Zero)
    }) {
        drawCircle(brush, TimelineDrawCache.UNIT_RADIUS, Offset.Zero, alpha = alpha.coerceIn(0f, 1f), blendMode = BlendMode.Plus)
    }
}

/** The x of a phrase's last dot (where its track ends until the next phrase is revealed). */
private fun endDotX(node: TimelineNode): Double = if (node.slots.isEmpty()) node.exitX else node.slots[node.slots.size - 1].centerX

/**
 * Adds the first [t] of the cubic (x0, y0) .. (x3, y3) to [path] (which must already be at (x0, y0)), by de Casteljau, and
 * returns the end point packed in an [Offset].
 */
private fun appendSubCubic(
    path: Path,
    x0: Float,
    y0: Float,
    x1: Float,
    y1: Float,
    x2: Float,
    y2: Float,
    x3: Float,
    y3: Float,
    t: Float,
): Offset {
    val ax = x0 + (x1 - x0) * t
    val ay = y0 + (y1 - y0) * t
    val bx = x1 + (x2 - x1) * t
    val by = y1 + (y2 - y1) * t
    val cx = x2 + (x3 - x2) * t
    val cy = y2 + (y3 - y2) * t
    val abx = ax + (bx - ax) * t
    val aby = ay + (by - ay) * t
    val bcx = bx + (cx - bx) * t
    val bcy = by + (cy - by) * t
    val ex = abx + (bcx - abx) * t
    val ey = aby + (bcy - aby) * t
    path.cubicTo(ax, ay, abx, aby, ex, ey)
    return Offset(ex, ey)
}

// T100: own design goes here.
internal fun DrawScope.drawTimelineRibbon(
    stage: TimelineStage,
    cache: TimelineDrawCache,
    palette: TimelinePaletteBlend,
) {
    TODO("T100")
}
