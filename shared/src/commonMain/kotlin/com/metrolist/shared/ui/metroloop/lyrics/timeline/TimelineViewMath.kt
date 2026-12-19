/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 *
 * MetroLoop (Metrolist fork), GPL-3.0. Design by MetroLoop (T100): the pure rules of the Timeline view (focus scale,
 * reveals, glows, the frame clock, hit testing, browsing).
 */

package com.metrolist.shared.ui.metroloop.lyrics.timeline

import com.metrolist.shared.ui.metroloop.lyrics.core.LyricsMotionTokens
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

/**
 * The constants of the Timeline view, as the original draws it (the spec test pins each one to where it was read). The ribbon
 * geometry itself is in [TimelineMetrics] and [TimelineWorldLayout]. Values marked "chosen" are ours: the original does not
 * show them.
 */
internal object TimelineViewSpec {
    /** The camera point sits at `h / 2 + 0.35 * (top clearance - bottom clearance)` of the stage. */
    const val ANCHOR_CLEARANCE_SHARE = 0.35f

    /** Word scale by distance from the focus phrase: the focus, one away, the rest; any non-focus phrase while browsing. */
    const val FOCUS_SCALE_NEAR = 0.88f
    const val FOCUS_SCALE_FAR = 0.8f
    const val BROWSE_SCALE = 0.94f

    /** On a connector the phrase being left fades to this alpha and the phrase being entered comes up from it. */
    const val CONNECTOR_ALPHA = 0.56f

    /** The sung word grows by this share and lifts this far (dp), with its glow. */
    const val ACTIVE_GROWTH = 0.13f
    const val ACTIVE_LIFT_DP = 1.6f

    /** A newly revealed word comes in from this scale and this far below (dp). */
    const val ENTRY_SCALE = 0.92f
    const val ENTRY_DROP_DP = 11f

    /** T100: the last word's dot is a little larger; it is also the dot the hit test's touch band allows for. */
    const val LAST_DOT_SCALE = 1.28f

    /** T100: paused in the lead-in, the first dot's glow breathes with the pulse around this base and span. */
    const val LEAD_IN_GLOW_BASE = 0.32f
    const val LEAD_IN_GLOW_SPAN = 0.24f

    /** The glow of a dot hands to the next word at this share of the word (0.9 for an instrumental), or this many radii away. */
    const val HANDOFF_SHARE = 0.94f
    const val HANDOFF_SHARE_INSTRUMENTAL = 0.9f
    const val HANDOFF_RADII = 1.15f
    const val LAST_DOT_HANDOFF_SCALE = 1.36f

    /** A dot counts as sung once the trail's head is within this many radii of its centre. */
    const val SUNG_RADII = 0.55f

    /** On a connector the glow is on the next phrase's first dot from this fraction; the phrase's own dots hold it to 0.12. */
    const val NEXT_DOT_FROM = 0.9f
    const val OWN_DOT_UNTIL = 0.12f

    /** Rates (per second) of the dot glow, the sung fill and the word glow. */
    const val DOT_GLOW_RISE = 18f
    const val DOT_GLOW_FALL = 4.8f
    const val SUNG_RISE = 4.8f
    const val SUNG_FALL = 18f
    const val WORD_GLOW_RISE = 16f
    const val WORD_GLOW_FALL = 5.6f

    /** The word glow pass: text at 72% of the glow in white mixed 36% toward the accent, a 10 px shadow at 92%, mixed 45%. */
    const val WORD_TINT = 0.36f
    const val GLOW_TEXT_ALPHA = 0.72f
    const val GLOW_SHADOW_ALPHA = 0.92f
    const val GLOW_SHADOW_TINT = 0.45f
    const val GLOW_SHADOW_BLUR_PX = 10f

    /** T100: word and dot reveals: later words and dots start after earlier ones, within this share of the reveal. */
    const val WORD_REVEAL_STAGGER = 0.34f
    const val DOT_REVEAL_STAGGER = 0.24f

    /** T100: a phrase's reveal draws its connector over this share first, its track from here, and fades colour in here. */
    const val CONNECTOR_REVEAL_SHARE = 0.5f
    const val TRACK_REVEAL_START_SHARE = 0.3f
    const val ALPHA_REVEAL_SHARE = 0.3f

    /** T100: the comet fades out completely by the reveal value where the connector finishes drawing. */
    const val COMET_FADE_END = CONNECTOR_REVEAL_SHARE

    /** T100: reveal times in seconds for phrases up to the active one, the next phrase, and hiding. */
    const val REVEAL_IN_S = 0.22f
    const val REVEAL_UPCOMING_S = 0.55f
    const val REVEAL_OUT_S = 0.32f

    /** T100: instrumental and lead-in pulse: one calm sine with this period in seconds and phase step per dot. */
    const val PULSE_PERIOD_S = 1.25f
    const val PULSE_PHASE_STEP_RAD = 0.8f

    /** T100: the stage's horizontal edge fade: a share of the stage padding, clamped to this small range. */
    const val EDGE_FADE_SIDE_SHARE = 0.6f
    const val EDGE_FADE_SIDE_MIN = 0.012f
    const val EDGE_FADE_SIDE_MAX = 0.042f

    /**
     * T100: the vertical edge fade. Clear until status inset + 16 dp, solid from top clearance + 56 dp, solid until
     * bottom clearance + 56 dp above the bottom, and clear from navigation inset + 16 dp above it.
     */
    const val EDGE_FADE_TOP_CLEAR_DP = 16f
    const val EDGE_FADE_TOP_SOLID_DP = 56f
    const val EDGE_FADE_BOTTOM_SOLID_DP = 56f
    const val EDGE_FADE_BOTTOM_CLEAR_DP = 16f

    /**
     * New text layouts made per frame (chosen): while a new song's ribbon is laid out (one Normal layout per word), and
     * for the ExtraBold layouts of the phrases coming within reach (always finishing the phrase begun).
     */
    const val MEASURE_LAYOUTS_PER_FRAME = 48

    /** The frame clock re-anchors on a position jump larger than this (a seek), and otherwise pulls in this share per frame (chosen). */
    const val CLOCK_JUMP_MS = 150.0
    const val CLOCK_PULL = 0.15

    /** While paused the frame loop keeps running this long after the last change, then sleeps (chosen). */
    const val IDLE_SLEEP_MS = 1200L

    /** Lowest and highest text size factor taken from Metrolist's text size setting (value / 36) (chosen, as Fluid). */
    const val TEXT_SCALE_MIN = 0.75f
    const val TEXT_SCALE_MAX = 1.35f

    /** A browse may run this share of the stage width past the first and the last phrase (chosen). */
    const val BROWSE_OVERRUN_SHARE = 0.3
}

/**
 * The five stops of the stage's edge fade: [0] is the horizontal fade width as a share of the stage width, then
 * four vertical fractions in strict ascending order (top clear end, top solid start, bottom solid end, bottom clear
 * from). Huge insets or tiny stages compress safely rather than inverting a gradient.
 */
internal fun timelineEdgeFadeStops(
    widthPx: Float,
    heightPx: Float,
    density: Float,
    edgePaddingDp: Float,
    statusTopDp: Float,
    topClearanceDp: Float,
    bottomClearanceDp: Float,
    navBottomDp: Float,
): FloatArray {
    val safeDensity = if (density.isFinite() && density > 0f) density else 1f
    val safePadding = finiteOr(edgePaddingDp, 0f)
    val width = if (widthPx.isFinite() && widthPx > 0f) widthPx else 1f
    val heightDp = if (heightPx.isFinite() && heightPx > 0f) heightPx / safeDensity else 1f
    val horizontal =
        (safePadding * safeDensity * TimelineViewSpec.EDGE_FADE_SIDE_SHARE / width)
            .coerceIn(TimelineViewSpec.EDGE_FADE_SIDE_MIN, TimelineViewSpec.EDGE_FADE_SIDE_MAX)
    val topClear = finiteOr(statusTopDp, 0f).coerceAtLeast(0f) + TimelineViewSpec.EDGE_FADE_TOP_CLEAR_DP
    val topFull = maxOf(topClear, finiteOr(topClearanceDp, 0f).coerceAtLeast(0f) + TimelineViewSpec.EDGE_FADE_TOP_SOLID_DP)
    val bottomClear = finiteOr(navBottomDp, 0f).coerceAtLeast(0f) + TimelineViewSpec.EDGE_FADE_BOTTOM_CLEAR_DP
    val bottomSolid =
        maxOf(bottomClear, finiteOr(bottomClearanceDp, 0f).coerceAtLeast(0f) + TimelineViewSpec.EDGE_FADE_BOTTOM_SOLID_DP)
    val vertical = compressedEdgeStops(heightDp, topClear, topFull, bottomSolid, bottomClear)
    return floatArrayOf(horizontal, vertical[0], vertical[1], vertical[2], vertical[3])
}

private fun finiteOr(
    value: Float,
    fallback: Float,
): Float = if (value.isFinite()) value else fallback

/** Keeps a fifth of the height as an unfaded readable band; fades compress smoothly into the rest. */
private const val MIN_READABLE_BAND_SHARE = 0.2f

/** Four vertical stops as fractions, scaled down smoothly when the top and bottom fades would crowd the stage. */
private fun compressedEdgeStops(
    heightDp: Float,
    topStart: Float,
    topFull: Float,
    bottomSolid: Float,
    bottomClear: Float,
): FloatArray {
    val minBand = heightDp * MIN_READABLE_BAND_SHARE
    val maxEdge = (heightDp - minBand).coerceAtLeast(0f)
    val solidSum = topFull + bottomSolid
    val scale = if (solidSum > maxEdge && solidSum > 0f) maxEdge / solidSum else 1f
    val r0 = topStart * scale / heightDp
    val r1 = topFull * scale / heightDp
    val r2 = 1f - bottomSolid * scale / heightDp
    val r3 = 1f - bottomClear * scale / heightDp
    val margin = 0.002f
    val gap = 0.001f
    var s0 = r0
    var s1 = r1
    var s2 = r2
    var s3 = r3
    if (s0 < margin) {
        val shift = margin - s0
        s0 += shift
        s1 += shift
    }
    if (s3 > 1f - margin) {
        val shift = s3 - (1f - margin)
        s3 -= shift
        s2 -= shift
    }
    if (s1 < s0 + gap) s1 = s0 + gap
    if (s3 < s2 + gap) s2 = s3 - gap
    if (s1 > s2 - gap) {
        s0 = minOf(s0, s1 - gap).coerceAtLeast(margin)
        s2 = maxOf(s2, s1 + gap).coerceAtMost(1f - margin)
        s3 = maxOf(s3, s2 + gap).coerceAtMost(1f - margin)
        s1 = minOf(maxOf(s1, s0 + gap), s2 - gap)
    }
    return floatArrayOf(s0, s1, s2, s3)
}

/** The camera point's distance from the top of a stage [heightDp] high with the given clearances (the original's formula). */
internal fun timelineAnchorYDp(
    heightDp: Float,
    topClearanceDp: Float,
    bottomClearanceDp: Float,
): Float = heightDp * 0.5f + TimelineViewSpec.ANCHOR_CLEARANCE_SHARE * (topClearanceDp - bottomClearanceDp)

/**
 * The scale of phrase [index]'s words. Following the song the focus is the active phrase: 1.0 there, 0.88 one away, 0.8
 * further; on a connector the phrase being left goes 1.0 to 0.88 and the one being entered 0.88 to 1.0 with the eased
 * connector [connectorEased]. While browsing the focus is the phrase nearest the camera ([focusIndex]): 1.0 there, 0.94
 * elsewhere.
 */
internal fun timelinePhraseScale(
    index: Int,
    focusIndex: Int,
    activeIndex: Int,
    connectorEased: Float,
    browsing: Boolean,
): Float {
    val d = abs(index - focusIndex)
    if (browsing) return if (d == 0) 1f else TimelineViewSpec.BROWSE_SCALE
    if (connectorEased > 0f) {
        if (index == activeIndex) return lerpF(1f, TimelineViewSpec.FOCUS_SCALE_NEAR, connectorEased)
        if (index == activeIndex + 1) return lerpF(TimelineViewSpec.FOCUS_SCALE_NEAR, 1f, connectorEased)
    }
    return when (d) {
        0 -> 1f
        1 -> TimelineViewSpec.FOCUS_SCALE_NEAR
        else -> TimelineViewSpec.FOCUS_SCALE_FAR
    }
}

/**
 * The alpha of phrase [index]'s words apart from their reveal: 1, except on a connector (not browsing), where the phrase being
 * left goes 1 to 0.56 and the one being entered 0.56 to 1. As the original, the entered phrase is at 1 until the connector
 * starts.
 */
internal fun timelinePhraseAlpha(
    index: Int,
    activeIndex: Int,
    connectorEased: Float,
    onConnector: Boolean,
    browsing: Boolean,
): Float {
    if (browsing || !onConnector) return 1f
    return when (index) {
        activeIndex -> lerpF(1f, TimelineViewSpec.CONNECTOR_ALPHA, connectorEased)
        activeIndex + 1 -> lerpF(TimelineViewSpec.CONNECTOR_ALPHA, 1f, connectorEased)
        else -> 1f
    }
}

/** A staggered reveal for word [k] of [count]: 0 at reveal 0, 1 at reveal 1, later words start a little later. */
internal fun timelineWordReveal(
    reveal: Float,
    k: Int,
    count: Int,
): Float = staggeredReveal(reveal, k, count, TimelineViewSpec.WORD_REVEAL_STAGGER)

/** The same kind of stagger for dot [k] of [count], slightly tighter than the words. */
internal fun timelineDotReveal(
    reveal: Float,
    k: Int,
    count: Int,
): Float = staggeredReveal(reveal, k, count, TimelineViewSpec.DOT_REVEAL_STAGGER)

private fun staggeredReveal(
    reveal: Float,
    k: Int,
    count: Int,
    stagger: Float,
): Float {
    val r = clamp01(reveal)
    if (count <= 0) return r
    val index = k.coerceIn(0, count - 1)
    val start = stagger * index / count.toFloat()
    if (r <= start || start >= 1f) return 0f
    return clamp01((r - start) / (1f - start))
}

/** How much of the incoming connector is drawn as its phrase is revealed: 0 hidden, 1 fully drawn. */
internal fun timelineConnectorReveal(reveal: Float): Float {
    val r = clamp01(reveal)
    return smoothCurve((r / TimelineViewSpec.CONNECTOR_REVEAL_SHARE).coerceAtMost(1f))
}

/** How much of the phrase's track is drawn as it is revealed: 0 hidden, 1 fully drawn. */
internal fun timelineTrackReveal(reveal: Float): Float {
    val r = clamp01(reveal)
    val from = TimelineViewSpec.TRACK_REVEAL_START_SHARE
    return smoothCurve(((r - from) / (1f - from)).coerceIn(0f, 1f))
}

/** The colour fade of a revealing phrase: 0 hidden, 1 fully opaque. */
internal fun timelineRevealAlpha(reveal: Float): Float {
    val r = clamp01(reveal)
    return smoothCurve((r / TimelineViewSpec.ALPHA_REVEAL_SHARE).coerceAtMost(1f))
}

/** The comet at the head of a revealing connector: rises from nothing, then fades to nothing by [COMET_FADE_END]. */
internal fun timelineCometStrength(reveal: Float): Float {
    val r = clamp01(reveal)
    val end = TimelineViewSpec.COMET_FADE_END
    if (r <= 0f || r >= end) return 0f
    val t = r / end
    return (4f * t * (1f - t)).coerceIn(0f, 1f)
}

/** The calm pulse used for instrumental dots and the paused lead-in glow: a sine in 0..1, 0 for bad time. */
internal fun timelinePulse(
    seconds: Double,
    k: Int,
): Float {
    if (!seconds.isFinite()) return 0f
    val phase = (seconds / TimelineViewSpec.PULSE_PERIOD_S) * (2.0 * PI) - k * TimelineViewSpec.PULSE_PHASE_STEP_RAD
    return ((sin(phase) + 1.0) * 0.5).toFloat().coerceIn(0f, 1f)
}

/** The instrumental dot pulse, still (0) while paused or with reduced motion. */
internal fun timelineInstrumentalPulse(
    seconds: Double,
    k: Int,
    motion: Boolean,
    playing: Boolean,
): Float = if (motion && playing) timelinePulse(seconds, k) else 0f

/** The line-only marker waits for the song to start and stays with the ring across connectors. */
internal fun timelineLineOnlyMarkerVisible(
    activeIsEstimated: Boolean,
    leadIn: Boolean,
): Boolean = activeIsEstimated && !leadIn

/** One frame of a value moving toward [target] at [rate] per second: `value + (target - value) * (1 - exp(-rate dt))`. */
internal fun timelineApproach(
    value: Float,
    target: Float,
    rate: Float,
    dtSeconds: Double,
): Float {
    val share = TimelineCameraFollower.followShare(rate.toDouble(), dtSeconds).toFloat()
    val v = value + (target - value) * share
    return when {
        v < 0.002f -> 0f
        v > 0.998f -> 1f
        else -> v
    }
}

/**
 * Advances a phrase's linear reveal toward its target by the frame time: phrases up to the active one and its next
 * neighbour come in, phrases further ahead hide, and browsing shows everything. The move is linear in seconds, so it
 * does not depend on the frame rate.
 */
internal fun timelineRevealStep(
    linear: Float,
    index: Int,
    activeIndex: Int,
    browsing: Boolean,
    dtSeconds: Double,
): Float {
    val current = clamp01(linear)
    val dt = if (dtSeconds.isFinite() && dtSeconds > 0.0) dtSeconds else 0.0
    if (dt == 0.0) return current
    val target = if (browsing || index <= activeIndex + 1) 1f else 0f
    if (current == target) return current
    val seconds =
        when {
            target > current -> if (browsing || index <= activeIndex) TimelineViewSpec.REVEAL_IN_S else TimelineViewSpec.REVEAL_UPCOMING_S
            else -> TimelineViewSpec.REVEAL_OUT_S
        }
    val move = (dt / seconds).toFloat()
    return if (target > current) (current + move).coerceAtMost(target) else (current - move).coerceAtLeast(target)
}

/** The common reveal curve used for drawing: smooth at both ends, exact 0 and 1. */
internal fun timelineRevealEased(linear: Float): Float = smoothCurve(clamp01(linear))

private fun clamp01(v: Float): Float = if (v.isNaN()) 0f else v.coerceIn(0f, 1f)

private fun smoothCurve(t: Float): Float = t * t * (3f - 2f * t)

/**
 * The ring's x inside a phrase whose words are estimated (a line-only lyric): it runs straight from one word centre to the
 * next over the time between their starts, with no dwell and no glide easing, so it never claims to know when a word is
 * sung. It rests on the last word, which is where the connector of [TimelineCamera.ringPose] starts, so the hand-over is
 * continuous. Only for samples off the connector.
 */
internal fun timelineEstimatedRingX(
    node: TimelineNode,
    sample: TimelinePlaybackSample,
): Double {
    val last = node.slots.lastIndex
    if (last < 0) return node.entryX
    val word = sample.activeWordIndex.coerceIn(0, last)
    if (sample.isLeadInBeforeStart || word >= last) return node.slots[word].centerX
    val t = sample.wordGlideFraction.toDouble().coerceIn(0.0, 1.0)
    val from = node.slots[word].centerX
    return from + (node.slots[word + 1].centerX - from) * t
}

/**
 * Turns the lyric position (which Metrolist's clock updates on a timer, not on the display's frames) into a position for
 * each drawn frame. While playing it advances by the frame time and pulls a share of the difference in per frame, so the
 * ring moves the same distance every frame; a difference larger than [TimelineViewSpec.CLOCK_JUMP_MS] (a seek) is taken at
 * once, and it never runs backwards otherwise. Paused, it is the source position. Deterministic: depends only on its inputs.
 */
internal class TimelineFrameClock {
    var positionMs: Double = 0.0
        private set
    private var lastFrameNanos = 0L
    private var initialised = false
    private var wasPlaying = false

    fun advance(
        frameNanos: Long,
        sourceMs: Long,
        playing: Boolean,
        speed: Float,
    ): Double {
        val source = sourceMs.toDouble()
        if (!initialised || !playing || !wasPlaying) {
            // First frame, paused, or the first frame after a pause: the source as it is, and the frame time from here.
            initialised = true
            wasPlaying = playing
            lastFrameNanos = frameNanos
            positionMs = source
            return positionMs
        }
        val dtMs = ((frameNanos - lastFrameNanos) / 1_000_000.0).coerceIn(0.0, 100.0)
        lastFrameNanos = frameNanos
        val rate = if (speed.isFinite() && speed > 0f) speed.toDouble() else 1.0
        val predicted = positionMs + dtMs * rate
        val error = source - predicted
        positionMs =
            if (abs(error) > TimelineViewSpec.CLOCK_JUMP_MS) {
                source
            } else {
                max(positionMs, predicted + error * TimelineViewSpec.CLOCK_PULL)
            }
        return positionMs
    }

    fun reset() {
        initialised = false
        wasPlaying = false
    }
}

/**
 * The phrase whose x range is nearest to [x], looking only within three phrases of [hint] (a mixed left-to-right and
 * right-to-left song doubles back, so far phrases can share an x). Ties go to the phrase nearest the hint.
 */
internal fun timelineNearestPhrase(
    world: TimelineWorld,
    x: Double,
    hint: Int,
): Int {
    if (world.size == 0) return 0
    val h = hint.coerceIn(0, world.size - 1)
    var best = h
    var bestDistance = Double.MAX_VALUE
    for (i in max(0, h - 3)..min(world.size - 1, h + 3)) {
        val node = world.nodes[i]
        val d =
            when {
                x < node.minX -> node.minX - x
                x > node.maxX -> x - node.maxX
                else -> 0.0
            }
        if (d < bestDistance - 1e-9 || (abs(d - bestDistance) <= 1e-9 && abs(i - h) < abs(best - h))) {
            best = i
            bestDistance = d
        }
    }
    return best
}

/**
 * How far along the ribbon (dp of camera x, in the phrase's reading direction) a finger move of ([dxDp], [dyDp]) browses.
 * Moving the finger against the reading direction goes forward, as a list scrolls; moving it down goes forward too, since
 * the phrases still to come sit above. One phrase step of vertical travel moves about one phrase along.
 */
internal fun timelineBrowseForwardDp(
    dxDp: Double,
    dyDp: Double,
    node: TimelineNode,
    metrics: TimelineMetrics,
): Double {
    val perStep = ((node.widthDp + metrics.connectorSpanDp) / max(metrics.stepDropDp.toDouble(), 1.0)).coerceIn(1.5, 6.0)
    return -dxDp * node.direction + dyDp * perStep
}

/** The camera x while browsing, after moving [forwardDp] along the phrase's direction from [startX], kept near the ribbon. */
internal fun timelineBrowseX(
    world: TimelineWorld,
    startX: Double,
    forwardDp: Double,
    direction: Int,
    stageWidthDp: Double,
): Double {
    if (world.size == 0) return startX
    var lo = Double.MAX_VALUE
    var hi = -Double.MAX_VALUE
    for (node in world.nodes) {
        lo = min(lo, node.minX)
        hi = max(hi, node.maxX)
    }
    val overrun = stageWidthDp * TimelineViewSpec.BROWSE_OVERRUN_SHARE
    return (startX + forwardDp * direction).coerceIn(lo - overrun, hi + overrun)
}

/**
 * The word of a placed phrase under world x [x]: the nearest drawn word, if [x] lies within [slack] of the first word's
 * outer edge and the last's (so the gaps are shared between their neighbours), else -1.
 */
internal fun timelineDrawnWordAt(
    placed: TimelineWordPlacer,
    x: Double,
    slack: Double,
): Int {
    var best = -1
    var bestDistance = Double.MAX_VALUE
    var lo = Double.MAX_VALUE
    var hi = -Double.MAX_VALUE
    for (k in 0 until placed.count) {
        val left = placed.centerX[k] - placed.halfWidth[k]
        val right = placed.centerX[k] + placed.halfWidth[k]
        lo = min(lo, left)
        hi = max(hi, right)
        val d =
            if (x < left) {
                left - x
            } else if (x > right) {
                x - right
            } else {
                0.0
            }
        if (d < bestDistance) {
            bestDistance = d
            best = k
        }
    }
    return if (x < lo - slack || x > hi + slack) -1 else best
}

/** No word is under the finger. */
internal const val TIMELINE_NO_HIT = -1L

/** Packs a phrase and a word index (word -1 means the phrase, not one word). */
internal fun timelineHit(
    phrase: Int,
    word: Int,
): Long = (phrase.toLong() shl 32) or (word.toLong() and 0xFFFFFFFFL)

internal fun timelineHitPhrase(hit: Long): Int = (hit shr 32).toInt()

internal fun timelineHitWord(hit: Long): Int = hit.toInt()

/**
 * What a touch at world point ([x], [y]) is on, searching phrases [first]..[last]. The words hang below their track (the
 * original puts their top [railOffsetDp] under it), so a phrase's touch band runs from [aboveDp] above its track down to
 * [railOffsetDp] + [textHeightDp] below it. Inside the band, a word slot (widened by half the word spacing) gives that word;
 * with [drawn] (the phrase as placed this frame, or null for its slots) the nearest drawn word does instead, so a word pushed
 * aside by the sung word is tapped where it is seen (T33 review L3);
 * elsewhere on the phrase (padding, an instrumental phrase's dots) gives the phrase with word -1. [TIMELINE_NO_HIT] when
 * nothing is there. Where two bands overlap the phrase whose words are nearer wins.
 */
internal fun timelineHitTest(
    world: TimelineWorld,
    x: Double,
    y: Double,
    first: Int,
    last: Int,
    textHeightDp: Double,
    railOffsetDp: Double,
    aboveDp: Double,
    drawn: ((phrase: Int) -> TimelineWordPlacer?)? = null,
): Long {
    if (world.size == 0) return TIMELINE_NO_HIT
    val slack = world.metrics.wordSpacingDp / 2.0
    var best = TIMELINE_NO_HIT
    var bestDistance = Double.MAX_VALUE
    for (i in max(0, first)..min(world.size - 1, last)) {
        val node = world.nodes[i]
        if (y < node.y - aboveDp || y > node.y + railOffsetDp + textHeightDp) continue
        val placed = if (node.isInstrumental) null else drawn?.invoke(i)?.takeIf { it.count > 0 }
        var minX = node.minX
        var maxX = node.maxX
        if (placed != null) {
            for (k in 0 until placed.count) {
                minX = min(minX, placed.centerX[k] - placed.halfWidth[k])
                maxX = max(maxX, placed.centerX[k] + placed.halfWidth[k])
            }
        }
        if (x < minX - slack || x > maxX + slack) continue
        val distance = abs(y - (node.y + railOffsetDp + textHeightDp / 2.0))
        if (distance >= bestDistance) continue
        bestDistance = distance
        var word = -1
        if (placed != null) {
            word = timelineDrawnWordAt(placed, x, slack)
        } else if (!node.isInstrumental) {
            for (k in node.slots.indices) {
                val slot = node.slots[k]
                if (x >= slot.leftX - slack && x <= slot.leftX + slot.widthDp + slack) {
                    word = k
                    break
                }
            }
        }
        best = timelineHit(i, word)
    }
    return best
}

/**
 * Where a tap on [phrase] (and [wordIndex], or -1 for the phrase) seeks: the word's start when the provider timed the words,
 * otherwise the phrase start (an estimated word time is a guess, and an instrumental is entered at its start).
 */
internal fun timelineSeekTargetMs(
    phrase: TimelinePhrase,
    wordIndex: Int,
): Long {
    val word = phrase.words.getOrNull(wordIndex)
    return if (word != null && phrase.hasGenuineWordSync && !word.estimated) word.startMs else phrase.startMs
}

/** The text a long press shares: the whole source line (a long line may be cut into several phrases), else the phrase text. */
internal fun timelineShareText(
    phrase: TimelinePhrase,
    sourceText: String?,
): String? {
    if (phrase.isInstrumental) return null
    val source = sourceText?.trim()
    if (!source.isNullOrEmpty()) return source
    return phrase.text.trim().ifEmpty { null }
}

/** The fork's cascade easing applied to a connector fraction, so the focus moves with the ring. */
internal fun timelineEasedConnector(fraction: Float): Float = LyricsMotionTokens.TimelineFluidEasing.transform(fraction.coerceIn(0f, 1f))

private fun lerpF(
    a: Float,
    b: Float,
    t: Float,
): Float = a + (b - a) * t.coerceIn(0f, 1f)
