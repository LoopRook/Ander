/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 *
 * MetroLoop (Metrolist fork), GPL-3.0. Design by MetroLoop (T100): ring pose along the ribbon path and camera maths for
 * the Timeline style. The camera target follow rule and the exponential follower are the view's existing camera logic.
 */

package com.metrolist.shared.ui.metroloop.lyrics.timeline

import com.metrolist.shared.ui.metroloop.lyrics.core.LyricsMotionTokens
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.hypot
import kotlin.math.max

/** A cubic Bezier in world space. */
class CubicCurve(
    val p0: WorldPoint,
    val p1: WorldPoint,
    val p2: WorldPoint,
    val p3: WorldPoint,
) {
    fun pointAt(t: Double): WorldPoint {
        val u = 1.0 - t
        val a = u * u * u
        val b = 3.0 * u * u * t
        val c = 3.0 * u * t * t
        val d = t * t * t
        return WorldPoint(
            a * p0.x + b * p1.x + c * p2.x + d * p3.x,
            a * p0.y + b * p1.y + c * p2.y + d * p3.y,
        )
    }

    /** The part of the curve from 0 to [t] as its own cubic (de Casteljau). The view strokes it to reveal the connector. */
    fun subCurve(t: Double): CubicCurve {
        val s = t.coerceIn(0.0, 1.0)
        val a = lerp(p0, p1, s)
        val b = lerp(p1, p2, s)
        val c = lerp(p2, p3, s)
        val ab = lerp(a, b, s)
        val bc = lerp(b, c, s)
        return CubicCurve(p0, a, ab, lerp(ab, bc, s))
    }

    private val table: DoubleArray by lazy {
        val out = DoubleArray(ARC_STEPS + 1)
        var previous = pointAt(0.0)
        for (i in 1..ARC_STEPS) {
            val point = pointAt(i.toDouble() / ARC_STEPS)
            out[i] = out[i - 1] + hypot(point.x - previous.x, point.y - previous.y)
            previous = point
        }
        out
    }

    /** The length of the curve (a 32-step polyline, which is exact enough to move a ring along). */
    val length: Double get() = table[ARC_STEPS]

    /** The parameter `t` at which the curve has covered [distance] of its [length]. */
    fun parameterAtDistance(distance: Double): Double {
        val total = length
        if (total <= 0.0) return 0.0
        if (distance <= 0.0) return 0.0
        if (distance >= total) return 1.0
        var lo = 0
        var hi = ARC_STEPS
        while (hi - lo > 1) {
            val mid = (lo + hi) ushr 1
            if (table[mid] <= distance) lo = mid else hi = mid
        }
        val span = table[hi] - table[lo]
        val inner = if (span <= 0.0) 0.0 else (distance - table[lo]) / span
        return (lo + inner) / ARC_STEPS
    }

    companion object {
        private const val ARC_STEPS = 32

        /** The S-shaped connector: leaves [from] and arrives at [to] horizontally, with its control points at the middle x. */
        fun sConnector(
            from: WorldPoint,
            to: WorldPoint,
        ): CubicCurve {
            val midX = (from.x + to.x) / 2.0
            return CubicCurve(from, WorldPoint(midX, from.y), WorldPoint(midX, to.y), to)
        }
    }
}

internal fun lerp(
    a: WorldPoint,
    b: WorldPoint,
    t: Double,
): WorldPoint = WorldPoint(a.x + (b.x - a.x) * t, a.y + (b.y - a.y) * t)

/**
 * Where the ring is. [curveT] is how much of the connector cubic it has covered (0 until it reaches the curve, 1 once it
 * has passed it), so the view can reveal exactly the part of the connector the ring has travelled.
 */
data class TimelineRingPose(
    val point: WorldPoint,
    val curveT: Double,
)

object TimelineCamera {
    /** The camera leads the ring by this share of the stage width, in the direction the phrase runs. */
    const val LEAD_SHARE = 0.04

    /** A phrase narrower than this share of the stage is centred more than followed. */
    const val PHRASE_SHARE = 0.62
    const val FOLLOW_MIN = 0.45
    const val FOLLOW_MAX = 0.88

    private fun ease(t: Double): Double = LyricsMotionTokens.TimelineFluidEasing.transform(t.coerceIn(0.0, 1.0).toFloat()).toDouble()

    /**
     * Where the ring is for [sample]: on a word slot inside the active phrase, or along the whole transition path
     * (leaving word, track to exit, connector curve, entry to the next phrase's entry word) while crossing to the
     * next phrase. The path is measured by real length, so the ring moves at one steady pace along it.
     */
    fun ringPose(
        world: TimelineWorld,
        sample: TimelinePlaybackSample,
    ): TimelineRingPose {
        if (world.size == 0) return TimelineRingPose(WorldPoint(0.0, 0.0), 0.0)
        val index = sample.activePhraseIndex.coerceIn(0, world.size - 1)
        val node = world.nodes[index]
        val next = world.nodes.getOrNull(index + 1)
        val fraction = clamp01(sample.connectorFraction.toDouble())
        if (next != null && fraction > 0.0 && !sample.isLeadInBeforeStart) {
            val entry = sample.entryWordIndex.coerceIn(0, max(next.slots.lastIndex, 0))
            val slots = node.slots
            if (slots.isEmpty() || sample.activeWordIndex >= slots.lastIndex) {
                return connectorPose(world, node, next, fraction, entry)
            }
            val active = sample.activeWordIndex.coerceIn(0, slots.lastIndex)
            val target = sample.nextWordIndex.coerceIn(active, slots.lastIndex)
            val glide = clamp01(sample.wordGlideFraction.toDouble())
            val startX = slots[active].centerX + (slots[target].centerX - slots[active].centerX) * glide
            return pathPose(world, node, next, startX, entry, fraction)
        }
        if (node.slots.isEmpty()) return TimelineRingPose(WorldPoint(node.entryX, node.y), 0.0)
        val last = node.slots.lastIndex
        if (sample.isLeadInBeforeStart) {
            val entry = sample.activeWordIndex.coerceIn(0, last)
            return TimelineRingPose(WorldPoint(node.slots[entry].centerX, node.y), 0.0)
        }
        val active = sample.activeWordIndex.coerceIn(0, last)
        if (active >= last) return TimelineRingPose(WorldPoint(node.slots[last].centerX, node.y), 0.0)
        val target = sample.nextWordIndex.coerceIn(active + 1, last)
        val glide = clamp01(sample.wordGlideFraction.toDouble())
        val from = node.slots[active].centerX
        val to = node.slots[target].centerX
        return TimelineRingPose(WorldPoint(from + (to - from) * glide, node.y), 0.0)
    }

    // T100: kept for the common case where the ring leaves from the phrase's last word.
    private fun connectorPose(
        world: TimelineWorld,
        node: TimelineNode,
        next: TimelineNode,
        fraction: Double,
        entryWord: Int,
    ): TimelineRingPose {
        val startX = node.slots.lastOrNull()?.centerX ?: node.exitX
        return pathPose(world, node, next, startX, entryWord, fraction)
    }

    /**
     * The pose [fraction] of the way along the path: from ([startX], node.y) to the phrase exit, across the cached
     * connector cubic, then along the next phrase's track to its entry word. [TimelineRingPose.curveT] is the cubic
     * parameter reached, so it only moves forward while [fraction] moves forward.
     */
    private fun pathPose(
        world: TimelineWorld,
        node: TimelineNode,
        next: TimelineNode,
        startX: Double,
        entryWord: Int,
        fraction: Double,
    ): TimelineRingPose {
        val f = clamp01(fraction)
        val exitX = node.exitX
        val exitY = node.y
        val entryX = next.entryX
        val entryY = next.y
        val wordX =
            if (next.slots.isEmpty()) {
                entryX
            } else {
                next.slots[entryWord.coerceIn(0, next.slots.lastIndex)].centerX
            }
        val trackLength = abs(exitX - startX)
        val entryLength = abs(wordX - entryX)
        val curve = world.connectorOf(node.phraseIndex) ?: return TimelineRingPose(WorldPoint(startX, exitY), 0.0)
        val curveLength = curve.length
        val total = trackLength + curveLength + entryLength
        if (total <= 0.0) return TimelineRingPose(WorldPoint(entryX, entryY), if (f > 0.0) 1.0 else 0.0)
        if (f <= 0.0) return TimelineRingPose(WorldPoint(startX, exitY), 0.0)
        if (f >= 1.0) return TimelineRingPose(WorldPoint(wordX, entryY), 1.0)
        var distance = f * total
        if (distance <= trackLength && trackLength > 0.0) {
            val t = distance / trackLength
            return TimelineRingPose(WorldPoint(startX + (exitX - startX) * t, exitY), 0.0)
        }
        distance -= trackLength
        if (distance <= curveLength && curveLength > 0.0) {
            val t = curve.parameterAtDistance(distance)
            val u = 1.0 - t
            val a = u * u * u
            val b = 3.0 * u * u * t
            val c = 3.0 * u * t * t
            val d = t * t * t
            val x = a * curve.p0.x + b * curve.p1.x + c * curve.p2.x + d * curve.p3.x
            val y = a * curve.p0.y + b * curve.p1.y + c * curve.p2.y + d * curve.p3.y
            return TimelineRingPose(WorldPoint(x, y), t)
        }
        distance -= curveLength
        val t = if (entryLength <= 0.0) 1.0 else clamp01(distance / entryLength)
        return TimelineRingPose(WorldPoint(entryX + (wordX - entryX) * t, entryY), 1.0)
    }

    private fun clamp01(v: Double): Double = if (v.isNaN()) 0.0 else v.coerceIn(0.0, 1.0)

    /**
     * The point the camera wants to look at while the ring is at [ring]. In a phrase the camera sits between the
     * phrase's middle and the ring (the narrower the phrase, the nearer its middle), a little ahead of the ring. On a
     * connector it blends the two phrases' choices with the fluid easing. The y is always the ring's.
     */
    fun cameraTarget(
        world: TimelineWorld,
        sample: TimelinePlaybackSample,
        ring: WorldPoint,
        viewportWidthDp: Double,
    ): WorldPoint {
        if (world.size == 0) return ring
        val index = sample.activePhraseIndex.coerceIn(0, world.size - 1)
        val node = world.nodes[index]
        val x = followX(node, ring.x, viewportWidthDp)
        val next = world.nodes.getOrNull(index + 1)
        if (sample.connectorFraction <= 0f || next == null || sample.isLeadInBeforeStart) return WorldPoint(x, ring.y)
        val blend = ease(sample.connectorFraction.toDouble())
        return WorldPoint(x + (followX(next, ring.x, viewportWidthDp) - x) * blend, ring.y)
    }

    private fun followX(
        node: TimelineNode,
        ringX: Double,
        viewportWidthDp: Double,
    ): Double {
        val width = max(viewportWidthDp, 1.0)
        val follow = (node.widthDp / (PHRASE_SHARE * width)).coerceIn(FOLLOW_MIN, FOLLOW_MAX)
        val ahead = ringX + node.direction * width * LEAD_SHARE
        return node.midX + (ahead - node.midX) * follow
    }

    /**
     * While the user browses, the camera follows the finger along x and sits at the ribbon's height there.
     *
     * [browseX] is the **camera's** world x, not the finger's: start from the camera x when the drag begins and move it
     * opposite to the finger ([browseCameraX]), or the content runs at twice the finger's speed. [hintPhrase] (the phrase
     * the camera was on) keeps a mixed left-to-right and right-to-left song from jumping to another row where two
     * phrases overlap in x.
     */
    fun browseTarget(
        world: TimelineWorld,
        browseX: Double,
        hintPhrase: Int? = null,
    ): WorldPoint = WorldPoint(browseX, world.staircaseY(browseX, hintPhrase))

    /** The camera x after dragging a finger by [dragDp] (positive = rightwards) from a drag that began with the camera at [startX]. */
    fun browseCameraX(
        startX: Double,
        dragDp: Double,
    ): Double = startX - dragDp
}

/** What the last [TimelineCameraFollower.step] did. */
enum class TimelineCameraStep {
    /** The camera eased toward its target (the original's exponential follow). */
    TRACKING,

    /** The camera is running the timed return to its target after browsing or a tap ([TimelineCameraFollower.beginReturn]). */
    RETURNING,

    /** The camera was placed on the target at once: the first frame, a [TimelineCameraFollower.cut], or a target too far to follow. */
    CUT,
}

/**
 * The original's camera: every frame it moves a share `1 - exp(-k * dt)` of the way to its target, with k = [FOLLOW_RATE]
 * (8.2 per second) while it follows the song and [BROWSE_RATE] (34 per second) while a finger drags it; dt is the frame time
 * in seconds, kept to 1..50 ms (16 ms on the first frame). A target more than [CUT_STEPS] staircase steps away in y or more
 * than [CUT_WIDTHS] stage widths away in x (a far seek) is not followed but cut to at once, and so is the first frame and the
 * frame after [cut] (a new song). After browsing or a tap the camera does not follow but returns on a timed curve
 * ([beginReturn]: the fluid easing over the given time, from where it was), and is never cut on the way.
 *
 * One follower per song, as before: a new song makes a new one (or calls [cut]).
 *
 * Deterministic: the result depends only on what is passed in.
 */
class TimelineCameraFollower {
    private var initialised = false
    private var pendingCut = false
    private var lastNowMs = 0.0
    private var x = 0.0
    private var y = 0.0

    private var returning = false
    private var returnStartMs = 0.0
    private var returnMs = 0.0
    private var returnFromX = 0.0
    private var returnFromY = 0.0

    /** What the last [step] did. */
    var lastStep: TimelineCameraStep = TimelineCameraStep.CUT
        private set

    val isReturning: Boolean get() = returning

    /** The frame time of the last [step], in seconds, as used for the follow (1..50 ms; 16 ms on the first frame). */
    var lastDtSeconds: Double = FIRST_DT_SECONDS
        private set

    /**
     * One frame. [nowMs] is the frame time (any monotonic clock), [target] the camera target, [browsing] whether a finger is
     * dragging the camera, [stageWidthDp] and [stepDropDp] the sizes that make a target "far", and [motion] false for reduced
     * motion (the camera is then always on its target).
     */
    fun step(
        nowMs: Double,
        target: WorldPoint,
        browsing: Boolean,
        stageWidthDp: Double,
        stepDropDp: Double,
        motion: Boolean = true,
    ): WorldPoint {
        val dt = if (!initialised) FIRST_DT_SECONDS else ((nowMs - lastNowMs) / 1000.0).coerceIn(MIN_DT_SECONDS, MAX_DT_SECONDS)
        lastDtSeconds = dt
        lastNowMs = nowMs
        val far =
            abs(target.y - y) > CUT_STEPS * max(stepDropDp, 1.0) ||
                abs(target.x - x) > CUT_WIDTHS * max(stageWidthDp, 1.0)
        when {
            !initialised || pendingCut || !motion || (!returning && !browsing && far) -> {
                lastStep = if (!motion && initialised && !pendingCut && !far) TimelineCameraStep.TRACKING else TimelineCameraStep.CUT
                initialised = true
                pendingCut = false
                returning = false
                x = target.x
                y = target.y
            }

            returning && !browsing -> {
                if (returnStartMs.isNaN()) {
                    returnStartMs = nowMs
                    returnFromX = x
                    returnFromY = y
                }
                val t = if (returnMs <= 0.0) 1.0 else ((nowMs - returnStartMs) / returnMs).coerceIn(0.0, 1.0)
                val e = ease(t)
                x = returnFromX + (target.x - returnFromX) * e
                y = returnFromY + (target.y - returnFromY) * e
                lastStep = TimelineCameraStep.RETURNING
                if (t >= 1.0) returning = false
            }

            else -> {
                returning = false
                val share = followShare(if (browsing) BROWSE_RATE else FOLLOW_RATE, dt)
                x += (target.x - x) * share
                y += (target.y - y) * share
                lastStep = TimelineCameraStep.TRACKING
            }
        }
        return WorldPoint(x, y)
    }

    /** A song change: the next [step] places the camera on its target at once ([TimelineCameraStep.CUT]). */
    fun cut() {
        pendingCut = true
    }

    /**
     * The camera returns to its target over [durationMs] with the fluid easing, starting from where it is at the next [step]
     * (the original: 680 ms after browsing, 460 ms after a tap).
     */
    fun beginReturn(durationMs: Double) {
        if (!initialised) return
        returning = true
        returnStartMs = Double.NaN
        returnMs = durationMs
    }

    /** Forget everything: the next [step] places the camera exactly on its target, as the first one does. */
    fun reset() {
        initialised = false
        pendingCut = false
        returning = false
    }

    companion object {
        const val FOLLOW_RATE = 8.2
        const val BROWSE_RATE = 34.0

        /** The rate at which the sung trail's head follows the ring across a connector. */
        const val RAIL_RATE = 22.0
        const val CUT_STEPS = 3.2
        const val CUT_WIDTHS = 2.4
        const val FIRST_DT_SECONDS = 0.016
        const val MIN_DT_SECONDS = 0.001
        const val MAX_DT_SECONDS = 0.05

        /**
         * The original's Resume Sync button glides back in this long. That view has no timed return of its own; ours (Kinetic's
         * rule, see TimelineLyricsView) reuses this glide.
         */
        const val RESUME_SYNC_RETURN_MS = 680.0

        /** The glide back after a tap on a word seeks there. */
        const val RETURN_AFTER_TAP_MS = 460.0

        /** The share of the remaining way a value moves in [dtSeconds] at [rate] per second: `1 - exp(-rate * dt)`. */
        fun followShare(
            rate: Double,
            dtSeconds: Double,
        ): Double = (1.0 - exp(-rate * dtSeconds)).coerceIn(0.0, 1.0)

        private fun ease(t: Double): Double = LyricsMotionTokens.TimelineFluidEasing.transform(t.coerceIn(0.0, 1.0).toFloat()).toDouble()
    }
}
