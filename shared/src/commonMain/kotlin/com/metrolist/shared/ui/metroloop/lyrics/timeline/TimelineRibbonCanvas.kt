/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 *
 * MetroLoop (Metrolist fork), GPL-3.0. Design by MetroLoop (T100): drawing the Timeline ribbon (the revealed tracks and
 * connectors in full phrase colour, the pale sung trail, a dot on every word with its glow, the comet on a revealing
 * connector and the line-only marker).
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
import kotlin.math.abs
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
    var paleStroke = Stroke(1f)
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
        paleStroke =
            Stroke(
                width = m.lineStrokeDp * density * RIBBON_SUNG_WIDTH_SHARE,
                cap = StrokeCap.Round,
                join = StrokeJoin.Round,
            )
        dotStroke = Stroke(width = m.drawnRingStrokeDp * density)
    }

    /** The dot halo for phrase colour [color] (slot [slot]): six stops from white at the centre to the colour. */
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

// T100 ribbon look: a full-colour track with a pale sung core, a tall coloured ring on every dot, a soft halo on the
// current dot, a comet at the head of a revealing connector, and a white moving marker for line-only phrases.
private const val RIBBON_SUNG_TINT = 0.34f
private const val RIBBON_SUNG_WIDTH_SHARE = 0.72f
private const val RIBBON_DOT_SUNG_TINT = 0.5f
private const val RIBBON_DOT_REVEAL_SCALE = 0.6f
private const val RIBBON_CURRENT_GROWTH = 0.22f
private const val RIBBON_HALO_RADII = 3.4f
private const val RIBBON_COMET_RADII = 2.6f
private const val RIBBON_INSTRUMENTAL_PULSE = 0.07f
private const val RIBBON_MARKER_HALO_RADII = 3.2f
private const val RIBBON_MARKER_HALO_ALPHA = 0.85f
private const val RIBBON_MARKER_RADIUS = 0.55f

internal fun DrawScope.drawTimelineRibbon(
    stage: TimelineStage,
    cache: TimelineDrawCache,
    palette: TimelinePaletteBlend,
) {
    val world = stage.world ?: return
    val plan = stage.plan
    if (world.size == 0 || stage.visibleLast < stage.visibleFirst || plan.size != world.size) return
    val lastIndex = world.size - 1
    val first = stage.visibleFirst.coerceIn(0, lastIndex)
    val last = stage.visibleLast.coerceIn(first, lastIndex)
    val d = density
    cache.bind(world, d)
    val metrics = world.metrics
    val baseRadius = metrics.drawnRingRadiusDp * d
    val lineWidth = metrics.lineStrokeDp * d
    val activeIndex = stage.sample.activePhraseIndex
    val leadIn = stage.sample.isLeadInBeforeStart
    val onConnector = stage.onConnector
    val curveT = stage.curveT.coerceIn(0.0, 1.0)
    val reveal = stage.revealEased
    val wordOffset = stage.wordOffset
    val dotGlow = stage.dotGlow
    val dotSung = stage.dotSung
    val seconds = stage.frameMs / 1000.0

    for (i in first..last) {
        val r = if (i < reveal.size) reveal[i] else 0f
        if (r <= 0.004f) continue
        val node = world.nodes[i]
        val color = palette.phraseColor(i)
        val slot = ((i % 3) + 3) % 3
        val alpha = timelineRevealAlpha(r).coerceIn(0f, 1f)
        if (alpha <= 0f) continue
        val yPx = (stage.screenYDp(node.y) * d).toFloat()
        val paleColor = lerp(Color.White, color, RIBBON_SUNG_TINT)

        // Incoming connector from the phrase before, drawn in this phrase's colour as this phrase is revealed.
        if (i > 0) {
            val connector = timelineConnectorReveal(r)
            if (connector > 0f) {
                val curve = world.connectorOf(i - 1)
                if (curve != null) {
                    val x0 = (stage.screenXDp(curve.p0.x) * d).toFloat()
                    val y0 = (stage.screenYDp(curve.p0.y) * d).toFloat()
                    val x1 = (stage.screenXDp(curve.p1.x) * d).toFloat()
                    val y1 = (stage.screenYDp(curve.p1.y) * d).toFloat()
                    val x2 = (stage.screenXDp(curve.p2.x) * d).toFloat()
                    val y2 = (stage.screenYDp(curve.p2.y) * d).toFloat()
                    val x3 = (stage.screenXDp(curve.p3.x) * d).toFloat()
                    val y3 = (stage.screenYDp(curve.p3.y) * d).toFloat()
                    cache.segment.rewind()
                    cache.segment.moveTo(x0, y0)
                    val head = appendSubCubic(cache.segment, x0, y0, x1, y1, x2, y2, x3, y3, connector)
                    drawPath(cache.segment, color.copy(alpha = alpha), style = cache.trackStroke)
                    val comet = timelineCometStrength(r)
                    if (comet > 0f) {
                        drawGlow(cache.comet(slot, color), head, baseRadius * RIBBON_COMET_RADII, comet * alpha)
                    }
                    // The pale sung trail follows the ring along the active connector curve.
                    if (i - 1 == activeIndex && onConnector && !leadIn && curveT > 0.0) {
                        cache.trail.rewind()
                        cache.trail.moveTo(x0, y0)
                        appendSubCubic(cache.trail, x0, y0, x1, y1, x2, y2, x3, y3, curveT.toFloat())
                        drawPath(cache.trail, paleColor.copy(alpha = alpha), style = cache.paleStroke)
                    }
                }
            }
        }

        // The phrase's track, revealed from its entry side.
        val track = timelineTrackReveal(r)
        val entryPx = (stage.screenXDp(node.entryX) * d).toFloat()
        val trackEndX = node.entryX + (node.exitX - node.entryX) * track.toDouble()
        if (track > 0f) {
            val endPx = (stage.screenXDp(trackEndX) * d).toFloat()
            if (abs(endPx - entryPx) > 0.01f) {
                drawLine(
                    color = color.copy(alpha = alpha),
                    start = Offset(entryPx, yPx),
                    end = Offset(endPx, yPx),
                    strokeWidth = lineWidth,
                    cap = StrokeCap.Round,
                )
            }
        }

        // The pale sung trail ends exactly at the ring: along this phrase by real word positions, or along the
        // next phrase's entry track once the ring has crossed the connector curve.
        val litWorldX =
            when {
                track <= 0f -> {
                    Double.NaN
                }

                i < activeIndex -> {
                    node.exitX
                }

                i == activeIndex && !leadIn -> {
                    if (onConnector) {
                        if (curveT > 0.0) node.exitX else stage.ringX
                    } else {
                        stage.ringX
                    }
                }

                i == activeIndex + 1 && onConnector && !leadIn && curveT >= 1.0 -> {
                    stage.ringX
                }

                else -> {
                    Double.NaN
                }
            }
        if (!litWorldX.isNaN()) {
            val litLo = minOf(node.entryX, node.exitX)
            val litHi = maxOf(node.entryX, node.exitX)
            val trackLo = minOf(node.entryX, trackEndX)
            val trackHi = maxOf(node.entryX, trackEndX)
            val onPhrase = litWorldX.coerceIn(litLo, litHi)
            // The sung phrase's trail always reaches the ring, even when a very short phrase is sung before its track has opened.
            val litEndX = if (i == activeIndex) onPhrase else onPhrase.coerceIn(trackLo, trackHi)
            val litEndPx = (stage.screenXDp(litEndX) * d).toFloat()
            if (abs(litEndPx - entryPx) > 0.01f) {
                drawLine(
                    color = paleColor.copy(alpha = alpha),
                    start = Offset(entryPx, yPx),
                    end = Offset(litEndPx, yPx),
                    strokeWidth = lineWidth * RIBBON_SUNG_WIDTH_SHARE,
                    cap = StrokeCap.Round,
                )
            }
        }

        // One dot per word, with the current dot's glow.
        val offset = if (i < wordOffset.size) wordOffset[i] else 0
        val count = node.slots.size
        for (k in 0 until count) {
            val appear = timelineDotReveal(r, k, count)
            if (appear <= 0.004f) continue
            val wordSlot = node.slots[k]
            val center = Offset((stage.screenXDp(wordSlot.centerX) * d).toFloat(), yPx)
            val index = offset + k
            val glow = if (index < dotGlow.size) dotGlow[index].coerceIn(0f, 1f) else 0f
            val sung = if (index < dotSung.size) dotSung[index].coerceIn(0f, 1f) else 0f
            val lastScale = if (!node.isInstrumental && k == count - 1) TimelineViewSpec.LAST_DOT_SCALE else 1f
            val pulse =
                if (node.isInstrumental) {
                    timelineInstrumentalPulse(seconds, k, stage.motion, stage.playing)
                } else {
                    0f
                }
            val dotRadius =
                baseRadius * lastScale * (1f + RIBBON_INSTRUMENTAL_PULSE * pulse) *
                    (RIBBON_DOT_REVEAL_SCALE + (1f - RIBBON_DOT_REVEAL_SCALE) * appear)
            val dotAlpha = (alpha * appear).coerceIn(0f, 1f)
            val glowAlpha = (glow * dotAlpha).coerceIn(0f, 1f)
            val grown = dotRadius * (1f + RIBBON_CURRENT_GROWTH * glow)
            if (glowAlpha > 0.004f) {
                drawGlow(cache.halo(slot, color), center, grown * RIBBON_HALO_RADII, glowAlpha)
            }
            val fill = lerp(palette.nodeCore, lerp(Color.White, color, RIBBON_DOT_SUNG_TINT), sung)
            drawCircle(fill, radius = grown, center = center, alpha = dotAlpha)
            val ring = if (glow > 0f) lerp(color, palette.nodeRing, glow) else color
            drawCircle(ring, radius = grown, center = center, style = cache.dotStroke, alpha = dotAlpha)
        }
    }

    // Line-only phrases claim no single word: their ring point is shown by this moving white marker instead.
    if (timelineLineOnlyMarkerVisible(stage.activeIsEstimated, leadIn)) {
        val center = Offset((stage.screenXDp(stage.ringX) * d).toFloat(), (stage.screenYDp(stage.ringY) * d).toFloat())
        drawGlow(
            cache.halo(TimelineDrawCache.MARKER_SLOT, Color.White),
            center,
            baseRadius * RIBBON_MARKER_HALO_RADII,
            RIBBON_MARKER_HALO_ALPHA,
        )
        drawCircle(Color.White, radius = baseRadius * RIBBON_MARKER_RADIUS, center = center)
    }
}
