/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 *
 * MetroLoop (Metrolist fork), GPL-3.0. Design by MetroLoop (T100) for the pop, cursor, instrumental bars, edge fade and
 * dark edges: the pure rules of the Kinetic view (T27): the anchor, the edge fade, text fitting, the word look
 * (progress, box, outline, pop), the cursor, the cascade, browse, the instrumental row and the disc. Everything here is
 * plain maths, tested on the JVM.
 */

package com.metrolist.shared.ui.metroloop.lyrics.kinetic

import com.metrolist.shared.model.LyricsEntry
import com.metrolist.shared.ui.components.lyrics.words.isSameLyricsText
import com.metrolist.shared.ui.components.lyrics.words.romanizedSyllableText
import com.metrolist.shared.ui.metroloop.lyrics.core.LyricsMotionTokens
import com.metrolist.shared.ui.metroloop.lyrics.core.ScriptProfile
import kotlin.math.PI
import kotlin.math.ceil
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * The numbers of the Kinetic view. The recorded ones carry their place in the recording in `KineticViewSpecTest`; the few the
 * recording does not give are marked "chosen" and listed in the T27 report.
 */
internal object KineticViewSpec {
    // Layout.

    /** The disc centre (and the focus line) sits in the middle of the free height, which is never taken as less than this. */
    const val ANCHOR_MIN_FREE_DP = 180f

    /** Padding of every lyric block: 8 dp at the sides, 12 dp above and below. */
    const val BLOCK_PAD_X_DP = 8f
    const val BLOCK_PAD_Y_DP = 12f

    /** Chosen: the space between two blocks (the recorded value sits in a method that was not recovered). */
    const val BLOCK_SPACING_DP = 0f

    /** The last row of a block is never fitted narrower than this, whatever the cursor reserve. */
    const val LAST_ROW_MIN_DP = 110f

    // Type.

    /** Letter spacing of Latin display words. */
    const val DISPLAY_LETTER_SPACING_SP = -1.1f

    /** Non-Latin display words: line height as a multiple of the size. */
    const val SYSTEM_LINE_HEIGHT = 1.38f

    /** Connector words: line height as a multiple of the size, letter spacing, top padding and ink alpha. */
    const val CONNECTOR_LINE_HEIGHT = 1.15f
    const val CONNECTOR_LETTER_SPACING_SP = 0.2f
    const val CONNECTOR_TOP_PAD_DP = 2f
    const val CONNECTOR_ALPHA = 0.92f

    /** An outlined word before it lights. */
    const val OUTLINE_REST_ALPHA = 0.72f

    // Word look.

    /** Word progress of every word outside the active and focus blocks. */
    const val PROGRESS_AT_REST = 0.85f

    /** Boxed words: padding for Latin words and words with combining marks, padding for the others, and the corner. */
    const val BOX_PAD_X_LATIN_DP = 10f
    const val BOX_PAD_Y_LATIN_DP = 4f
    const val BOX_PAD_X_DP = 8f
    const val BOX_PAD_Y_DP = 3f
    const val BOX_CORNER_DP = 6f

    /** The box is drawn once the eased fill passes this. */
    const val BOX_MIN_FILL = 0.01f

    /** T100 per-word pop: a gentle smooth swell over the first part of the word, never past this growth. */
    const val POP_GROWTH = 0.07f
    const val POP_PROGRESS_END = 0.55f

    /** T100 per-word pop: alpha dip and rise (8 dp, 4 dp for connectors), both times the pre-beat dip factor. */
    const val POP_DIP_ALPHA = 0.35f
    const val POP_LIFT_DP = 8f
    const val POP_LIFT_CONNECTOR_DP = 4f

    /** The pre-beat dip factor for a synced lyric: the recording sets its target to 0, so only the scale part of the pop shows. */
    const val PRE_BEAT_DIP_SYNCED = 0f

    // Cursor.

    const val CURSOR_CORNER_DP = 3f

    // Edge fade (dp beyond the status bar, the top clearance, the bottom clearance and the navigation bar).

    const val FADE_TOP_START_DP = 34f
    const val FADE_TOP_FULL_DP = 64f

    /** The bottom fade mirrors the top fade's softness and length before the player's controls. */
    const val FADE_BOTTOM_FULL_DP = FADE_TOP_FULL_DP
    const val FADE_BOTTOM_END_DP = FADE_TOP_START_DP

    // Text size setting (MetroLoop's own addition: the recording has no text size setting).

    /** Chosen: Metrolist's text-size setting divided by its default, kept in this range. */
    const val TEXT_SIZE_REFERENCE_SP = 36f
    const val MIN_SIZE_SCALE = 0.6f
    const val MAX_SIZE_SCALE = 1.6f

    // Instrumental row.

    const val INSTRUMENTAL_ROW_DP = 52f
    const val INSTRUMENTAL_SWELL_ACTIVE_MS = 380
    const val INSTRUMENTAL_SWELL_IDLE_MS = 320
    const val INSTRUMENTAL_COLLAPSED = 0.01f
    const val INSTRUMENTAL_BOX_W_DP = 88f
    const val INSTRUMENTAL_BOX_H_DP = 34f
    const val INSTRUMENTAL_BOX_PAD_X_DP = 18f
    const val INSTRUMENTAL_BOX_PAD_Y_DP = 8f
    const val INSTRUMENTAL_BOX_CORNER_DP = 14f
    const val INSTRUMENTAL_SCALE_FROM = 0.78f
    const val INSTRUMENTAL_IDLE_ALPHA = 0.55f
    const val INSTRUMENTAL_BARS = 5
    const val INSTRUMENTAL_BAR_GAP_DP = 8f
    const val INSTRUMENTAL_BAR_MIN_WIDTH_DP = 4f
    const val INSTRUMENTAL_BAR_CORNER_DP = 3f

    // T100 instrumental bars: one calm slow sine, each bar a little behind the one before; bars grow and brighten as
    // their share of the break fills.
    const val INSTRUMENTAL_BAR_PERIOD_MS = 1800L
    const val INSTRUMENTAL_BAR_PHASE_STEP = 0.6f
    const val INSTRUMENTAL_BAR_BASE = 0.26f
    const val INSTRUMENTAL_BAR_FILL_GAIN = 0.32f
    const val INSTRUMENTAL_BAR_WAVE_GAIN = 0.24f
    const val INSTRUMENTAL_BAR_ALPHA_BASE = 0.3f

    // Disc and backdrop.

    const val DISC_DEGREES_PER_SECOND = 12f
    const val DISC_MAX_STEP_S = 0.1f
    const val DISC_ART_SCALE = 1.04f
    const val DISC_BLUR_DP = 8f
    const val DISC_TINT_INNER = 0.4f
    const val DISC_TINT_MIDDLE = 0.28f
    const val DISC_SHADE_OUTER = 0.14f
    const val HALO_SIZE_FACTOR = 1.24f
    const val HALO_ACCENT_ALPHA = 0.28f
    const val HALO_GLOW_ALPHA = 0.16f
    const val WASH_TINT_ALPHA = 0.5f
    const val WASH_ACCENT_ALPHA = 0.14f
    const val WASH_RADIUS = 0.52f

    /** Track change: the old disc shrinks and fades over the first 48%, the new one grows from 34%. */
    const val MORPH_MS = 720
    const val MORPH_OUT_END = 0.48f
    const val MORPH_OUT_FADE_FROM = 0.35f
    const val MORPH_IN_FROM = 0.34f
    const val MORPH_IN_FADE = 0.28f

    /** Chosen: frames the lyrics area must stay still before the list is corrected to the moved anchor. */
    const val ANCHOR_SETTLE_FRAMES = 2

    /**
     * The dark edges behind the system bars: a top box 64 dp + the top clearance tall, a bottom box 76 dp + the bottom clearance
     * tall; black, then black at 0.86, then nothing.
     */
    const val EDGE_SHADOW_TOP_DP = 64f
    const val EDGE_SHADOW_BOTTOM_DP = 76f
    const val EDGE_SHADOW_SOFT_ALPHA = 0.86f
}

/** Text size scale from Metrolist's lyrics text size (default 36 sp gives 1). */
internal fun kineticSizeScale(lyricsTextSizeSp: Float): Float =
    (lyricsTextSizeSp / KineticViewSpec.TEXT_SIZE_REFERENCE_SP).coerceIn(KineticViewSpec.MIN_SIZE_SCALE, KineticViewSpec.MAX_SIZE_SCALE)

/**
 * Cells per row for the planner at a text size: bigger text breaks rows sooner, so rows still fit without shrinking. The planner
 * clamps the result to 10..28.
 */
internal fun kineticMaxCharsPerRow(
    presetMaxChars: Int,
    sizeScale: Float,
): Int = (presetMaxChars / sizeScale.coerceAtLeast(0.1f)).roundToInt()

/**
 * Where the disc centre and the focus line sit, in dp from the top of the window: the middle of the height left between the top
 * and bottom clearances (taken as at least [KineticViewSpec.ANCHOR_MIN_FREE_DP]).
 */
internal fun kineticAnchorYDp(
    metrics: KineticMetrics,
    windowHeightDp: Float,
): Float {
    val free = max(windowHeightDp - metrics.topClearanceDp - metrics.bottomClearanceDp, KineticViewSpec.ANCHOR_MIN_FREE_DP)
    return metrics.topClearanceDp + free / 2f
}

/**
 * The four vertical edge fade stops as fractions of the height: top clear end, top solid start, bottom solid start
 * (measured from the top), bottom clear end. The bottom inputs are distances above the bottom edge. The stops are
 * kept strictly increasing inside (0, 1) for any height or bar size.
 */
internal fun kineticEdgeFadeStops(
    heightPx: Float,
    topStartPx: Float,
    topFullPx: Float,
    bottomFullPx: Float,
    bottomEndPx: Float,
): FloatArray {
    val height = if (heightPx.isFinite() && heightPx > 0f) heightPx else 1f
    val topStart = kineticFiniteOr(topStartPx, 0f).coerceAtLeast(0f)
    val topFull = maxOf(topStart, kineticFiniteOr(topFullPx, 0f).coerceAtLeast(0f))
    val bottomClear = kineticFiniteOr(bottomEndPx, 0f).coerceAtLeast(0f)
    val bottomSolid = maxOf(bottomClear, kineticFiniteOr(bottomFullPx, 0f).coerceAtLeast(0f))
    return kineticCompressedEdgeStops(height, topStart, topFull, bottomSolid, bottomClear)
}

private fun kineticFiniteOr(
    value: Float,
    fallback: Float,
): Float = if (value.isFinite()) value else fallback

/**
 * The edge fade stops for a Kinetic pane of [heightDp]: the top keeps its hold on the header and controls, and the
 * bottom uses the same fade length before the bottom controls at every clearance and height.
 */
internal fun kineticEdgeFadeStopsForPane(
    heightDp: Float,
    statusTopDp: Float,
    topClearanceDp: Float,
    bottomClearanceDp: Float,
    navBottomDp: Float,
): FloatArray {
    val topStart = kineticFiniteOr(statusTopDp, 0f).coerceAtLeast(0f) + KineticViewSpec.FADE_TOP_START_DP
    val topFull =
        maxOf(topStart, kineticFiniteOr(topClearanceDp, 0f).coerceAtLeast(0f) + KineticViewSpec.FADE_TOP_FULL_DP)
    val topFade = (topFull - topStart).coerceAtLeast(0f)
    val desiredBottomFull =
        kineticFiniteOr(bottomClearanceDp, 0f).coerceAtLeast(0f) + KineticViewSpec.FADE_BOTTOM_FULL_DP
    val bottomClear = maxOf(0f, desiredBottomFull - topFade)
    val bottomFull = maxOf(desiredBottomFull, bottomClear + topFade)
    return kineticEdgeFadeStops(heightDp, topStart, topFull, bottomFull, bottomClear)
}

/** Keeps a fifth of the height as an unfaded readable band; fades compress smoothly into the rest. */
private const val KINETIC_MIN_READABLE_BAND = 0.2f

private fun kineticCompressedEdgeStops(
    height: Float,
    topStart: Float,
    topFull: Float,
    bottomSolid: Float,
    bottomClear: Float,
): FloatArray {
    val minBand = height * KINETIC_MIN_READABLE_BAND
    val maxEdge = (height - minBand).coerceAtLeast(0f)
    val solidSum = topFull + bottomSolid
    val scale = if (solidSum > maxEdge && solidSum > 0f) maxEdge / solidSum else 1f
    val r0 = topStart * scale / height
    val r1 = topFull * scale / height
    val r2 = 1f - bottomSolid * scale / height
    val r3 = 1f - bottomClear * scale / height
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

/**
 * The same two-step fit as [KineticRowFit.of], on measured pixels: shrink to fit, never below [KineticRowFit.MIN_SCALE]; a row that
 * is still too wide at that size wraps over [KineticRowFit.lines] lines. For whole-number inputs it equals [KineticRowFit.of].
 */
internal fun kineticRowFitPx(
    rowWidthPx: Float,
    availablePx: Float,
): KineticRowFit {
    if (availablePx <= 0f || rowWidthPx <= availablePx) return KineticRowFit(1f, 1)
    val scale = (availablePx / rowWidthPx).coerceAtLeast(KineticRowFit.MIN_SCALE)
    val lines = ceil(rowWidthPx * scale / availablePx - 1e-4f).toInt().coerceAtLeast(1)
    return KineticRowFit(scale, lines)
}

/** The width the last row of a block is fitted in: the row width less the cursor reserve, but never under 110 dp. */
internal fun kineticLastRowWidthDp(
    rowWidthDp: Float,
    cursorReserveDp: Float,
): Float = max(rowWidthDp - cursorReserveDp, KineticViewSpec.LAST_ROW_MIN_DP)

/** True for the words that get the wider box padding and the stroked outline: Latin words and words with combining marks. */
internal fun kineticIsLatinLook(token: KineticToken): Boolean = token.script == ScriptProfile.LATIN || token.hasCombiningMarks

private fun easeOutCubic(t: Float): Float = KineticProgress.easeOutCubic(t)

/*
 * The word look. "live" = the block is the active block or the focus block; "done" = neither of those and not upcoming (a block
 * above the focus). Outside the live blocks the progress is a fixed 0.85, so every word there is settled: done blocks show their
 * boxes full and their outlines lit, upcoming blocks show no box and white outlines.
 *
 * A block of guessed words (a line-only song) never claims a word was reached: every word follows the one line light, so the whole
 * line lights together (plan §9 Q4). Its boxes appear whole and fade in rather than wiping from one edge.
 */

/** Word progress, 0..1.35: the recorded per-word rule in a live block, [KineticViewSpec.PROGRESS_AT_REST] elsewhere. */
internal fun kineticWordProgress(
    block: KineticBlock,
    token: KineticToken,
    positionMs: Long,
    live: Boolean,
): Float = if (live) KineticProgress.wordProgress(block, token, positionMs) else KineticViewSpec.PROGRESS_AT_REST

/** Box fill, 0..1: the recorded per-word fill in the active block; 1 in a done block and 0 in any other. */
internal fun kineticWordFill(
    block: KineticBlock,
    token: KineticToken,
    positionMs: Long,
    active: Boolean,
    done: Boolean,
): Float =
    when {
        active -> KineticProgress.fillProgress(block, token, positionMs)
        done -> 1f
        else -> 0f
    }

/** The share of a boxed word's width the box covers, from its start edge: eased in a timed block, whole in a guessed one. */
internal fun kineticBoxWidth(
    estimated: Boolean,
    fill: Float,
): Float {
    val eased = easeOutCubic(fill)
    return if (estimated) (if (eased > KineticViewSpec.BOX_MIN_FILL) 1f else 0f) else eased
}

/**
 * The alpha of a boxed word's box: 1 in a timed block (the recorded highlight exit is 1 for synced lyrics), the eased fill in a
 * guessed one.
 */
internal fun kineticBoxAlpha(
    estimated: Boolean,
    fill: Float,
): Float {
    val eased = easeOutCubic(fill)
    if (eased <= KineticViewSpec.BOX_MIN_FILL) return 0f
    return if (estimated) eased else 1f
}

/** Horizontal box padding of a word, in dp. */
internal fun kineticBoxPadXDp(token: KineticToken): Float =
    if (kineticIsLatinLook(token)) KineticViewSpec.BOX_PAD_X_LATIN_DP else KineticViewSpec.BOX_PAD_X_DP

/** Vertical box padding of a word, in dp. */
internal fun kineticBoxPadYDp(token: KineticToken): Float =
    if (kineticIsLatinLook(token)) KineticViewSpec.BOX_PAD_Y_LATIN_DP else KineticViewSpec.BOX_PAD_Y_DP

/** A gentle pop swell: 1 at a word's start, rising smoothly to [POP_GROWTH] and back, exactly 1 at the end. */
internal fun kineticPopScale(
    progress: Float,
    live: Boolean,
): Float {
    if (!live || !progress.isFinite()) return 1f
    val t = progress / KineticViewSpec.POP_PROGRESS_END
    if (t <= 0f || t >= 1f) return 1f
    val s = sin(PI * t).toFloat()
    return (1f + KineticViewSpec.POP_GROWTH * s * s).coerceIn(0.98f, 1.2f)
}

/** The pop's intensity 0..1, scaled by the pre-beat [dip] factor (0 for a synced lyric, so only the scale pops). */
internal fun kineticPopAmount(
    progress: Float,
    live: Boolean,
    dip: Float,
): Float {
    if (!live || !progress.isFinite() || !dip.isFinite()) return 0f
    val d = dip.coerceIn(0f, 1f)
    if (d <= 0f) return 0f
    val t = progress / KineticViewSpec.POP_PROGRESS_END
    if (t <= 0f || t >= 1f) return 0f
    val s = sin(PI * t).toFloat()
    return (s * s * d).coerceIn(0f, 1f)
}

internal fun kineticPopAlpha(amount: Float): Float {
    val a = if (amount.isFinite()) amount.coerceIn(0f, 1f) else 0f
    return (1f - KineticViewSpec.POP_DIP_ALPHA * a).coerceIn(0f, 1f)
}

internal fun kineticPopRiseDp(
    amount: Float,
    connector: Boolean,
): Float {
    val a = if (amount.isFinite()) amount.coerceIn(0f, 1f) else 0f
    return a * if (connector) KineticViewSpec.POP_LIFT_CONNECTOR_DP else KineticViewSpec.POP_LIFT_DP
}

/** The cursor's growth: the active block follows [KineticProgress.cursorProgress], done blocks are full, others rest. */
internal fun kineticCursorProgress(
    block: KineticBlock,
    positionMs: Long,
    active: Boolean,
    done: Boolean,
): Float =
    when {
        done -> 1f
        active -> KineticProgress.cursorProgress(block, positionMs)
        else -> 0f
    }

/** Width of the trailing cursor in dp, from 7 dp to [maxDp] as [progress] goes 0..1. */
internal fun kineticCursorWidthDp(
    progress: Float,
    maxDp: Float,
): Float = KineticMetrics.CURSOR_MIN_WIDTH_DP + (maxDp - KineticMetrics.CURSOR_MIN_WIDTH_DP) * progress.coerceIn(0f, 1f)

/**
 * How many stagger steps block [index] trails a scroll that starts on [focusIndex]: one more than its distance ahead of the move,
 * 0..4. Blocks behind the move (and the one just behind the focus) do not trail.
 */
internal fun kineticCascadeSteps(
    index: Int,
    focusIndex: Int,
    forward: Boolean,
): Int {
    val ahead = if (forward) index - focusIndex else focusIndex - index
    return (ahead + 1).coerceIn(0, LyricsMotionTokens.KINETIC_STAGGER_STEPS)
}

/** Browse ends 4.5 s after the last touch or scroll, but only while the song plays. */
internal fun kineticBrowseShouldEnd(
    sinceInteractionMs: Long,
    playing: Boolean,
): Boolean = playing && sinceInteractionMs >= LyricsMotionTokens.KINETIC_RESUME_MS

/**
 * The browse idle clock. It starts at the end of the drag; when playback resumes while browsing it starts again, so the list
 * returns 4.5 s after the resume, not at once. Fed with the time since browsing began and whether the song plays.
 */
internal class KineticBrowseIdle(
    playing: Boolean,
) {
    private var sinceMs = 0L
    private var wasPlaying = playing

    fun shouldEnd(
        nowMs: Long,
        playing: Boolean,
    ): Boolean {
        if (playing && !wasPlaying) sinceMs = nowMs
        wasPlaying = playing
        return kineticBrowseShouldEnd(nowMs - sinceMs, playing)
    }
}

/** The instrumental row opens while the break is active, the focus, or the list is being browsed. */
internal fun kineticInstrumentalOpen(
    active: Boolean,
    focus: Boolean,
    browsing: Boolean,
): Boolean = active || focus || browsing

/** How full bar [bar] is at [progress] through the break: bars fill one after another, all full by the end. */
internal fun kineticInstrumentalBarFill(
    bar: Int,
    progress: Float,
): Float {
    if (!progress.isFinite() || bar !in 0 until KineticViewSpec.INSTRUMENTAL_BARS) return 0f
    return (progress.coerceIn(0f, 1f) * KineticViewSpec.INSTRUMENTAL_BARS - bar).coerceIn(0f, 1f)
}

/** A bar's height as a fraction of its box: calm slow wave plus growth as its share fills; still when not moving. */
internal fun kineticInstrumentalBarHeight(
    bar: Int,
    clockMs: Long,
    fill: Float,
    moving: Boolean,
): Float {
    val f = if (fill.isFinite()) fill.coerceIn(0f, 1f) else 0f
    val wave =
        if (moving) {
            val period = KineticViewSpec.INSTRUMENTAL_BAR_PERIOD_MS
            val phase = (clockMs % period).toDouble() / period.toDouble()
            val angle = 2.0 * PI * phase - bar * KineticViewSpec.INSTRUMENTAL_BAR_PHASE_STEP
            ((sin(angle) + 1.0) * 0.5).toFloat()
        } else {
            0.5f
        }
    val height =
        KineticViewSpec.INSTRUMENTAL_BAR_BASE +
            KineticViewSpec.INSTRUMENTAL_BAR_FILL_GAIN * f +
            KineticViewSpec.INSTRUMENTAL_BAR_WAVE_GAIN * wave * (0.35f + 0.65f * f)
    return height.coerceIn(0f, 1f)
}

internal fun kineticInstrumentalBarAlpha(fill: Float): Float {
    val f = if (fill.isFinite()) fill.coerceIn(0f, 1f) else 0f
    return (KineticViewSpec.INSTRUMENTAL_BAR_ALPHA_BASE + (1f - KineticViewSpec.INSTRUMENTAL_BAR_ALPHA_BASE) * f).coerceIn(0f, 1f)
}

/** The width of one bar in a box [boxWidthDp] wide: five bars with four 8 dp gaps, at least 4 dp. */
internal fun kineticInstrumentalBarWidthDp(boxWidthDp: Float): Float {
    val bars = KineticViewSpec.INSTRUMENTAL_BARS
    return max((boxWidthDp - (bars - 1) * KineticViewSpec.INSTRUMENTAL_BAR_GAP_DP) / bars, KineticViewSpec.INSTRUMENTAL_BAR_MIN_WIDTH_DP)
}

/** The disc rotation step for a frame [dtSeconds] long, clamped to 0.1 s so a stalled frame does not jump the disc. */
internal fun kineticDiscStepDegrees(dtSeconds: Float): Float =
    dtSeconds.coerceIn(0f, KineticViewSpec.DISC_MAX_STEP_S) * KineticViewSpec.DISC_DEGREES_PER_SECOND

/** Track change, outgoing disc at morph [t] (0..1): its phase over the first 48%; the caller shrinks it by ease-in of this. */
internal fun kineticMorphOutPhase(t: Float): Float = (t / KineticViewSpec.MORPH_OUT_END).coerceIn(0f, 1f)

/** The outgoing disc's alpha: it fades over the last 65% of its phase. */
internal fun kineticMorphOutAlpha(t: Float): Float {
    val from = KineticViewSpec.MORPH_OUT_FADE_FROM
    return 1f - ((kineticMorphOutPhase(t) - from) / (1f - from)).coerceIn(0f, 1f)
}

/** Track change, incoming disc at morph [t]: the share of its growth (eased by the caller) and its alpha. */
internal fun kineticMorphInProgress(t: Float): Float =
    ((t - KineticViewSpec.MORPH_IN_FROM) / (1f - KineticViewSpec.MORPH_IN_FROM)).coerceIn(0f, 1f)

internal fun kineticMorphInAlpha(t: Float): Float = (kineticMorphInProgress(t) / KineticViewSpec.MORPH_IN_FADE).coerceIn(0f, 1f)

/**
 * The anchor inside the lyrics area: the recorded window anchor moved into the area, kept at least half the recorded minimum disc
 * from its top and bottom (or in the middle of an area shorter than that disc), so a slot that starts below the window anchor never
 * pins the focus line to its edge.
 */
internal fun kineticAnchorInAreaDp(
    windowAnchorDp: Float,
    areaTopDp: Float,
    areaHeightDp: Float,
    minDiscDp: Float,
): Float {
    val height = areaHeightDp.coerceAtLeast(0f)
    val margin = min(minDiscDp, height) / 2f
    return (windowAnchorDp - areaTopDp).coerceIn(margin, height - margin)
}

/**
 * The disc diameter in dp that fits the lyrics area: never wider than it and kept inside its height where there is room, but never
 * smaller than the recorded minimum [minDiameterDp] (or the width): where the area is too short, the disc overflows it, as the
 * recorded disc, which lives on the window, does.
 */
internal fun kineticDiscFitDp(
    diameterDp: Float,
    minDiameterDp: Float,
    areaWidthDp: Float,
    areaHeightDp: Float,
    anchorDp: Float,
): Float {
    val wide = min(diameterDp, areaWidthDp)
    val room = 2f * min(anchorDp, areaHeightDp - anchorDp)
    val floor = min(min(minDiameterDp, diameterDp), areaWidthDp)
    return max(min(wide, room), floor).coerceAtLeast(0f)
}

/**
 * Waits until the anchor has not moved for [frames] frames in a row, and returns where it settled. [nextFrame] waits one frame. Used
 * to correct the list once after the lyrics area moved (the sheet opening, a rotation) instead of on every frame of the move.
 */
internal suspend fun awaitKineticAnchorSettled(
    read: () -> Float,
    nextFrame: suspend () -> Unit,
    frames: Int = KineticViewSpec.ANCHOR_SETTLE_FRAMES,
): Float {
    var last = read()
    var still = 0
    while (still < frames) {
        nextFrame()
        val now = read()
        if (now == last) still++ else still = 0
        last = now
    }
    return last
}

/**
 * The entries Kinetic plans, with Metrolist's "romanize as main" honoured as Fluid does: when romanization is on, the setting is on
 * and an entry has a romanization that differs from its text, the romanization replaces the text, and its timed words (when there
 * are any) replace the words. Otherwise the entry is unchanged. Kinetic draws no second line (plan Q6), so nothing else changes.
 */
internal fun kineticDisplayEntries(
    entries: List<LyricsEntry>,
    romanizationOn: Boolean,
    romanizeAsMain: Boolean,
): List<LyricsEntry> {
    if (!romanizationOn || !romanizeAsMain) return entries
    return entries.map { entry ->
        val romanWords = entry.romanizedWords.orEmpty()
        val roman =
            if (romanWords.isNotEmpty()) {
                romanWords.filter { !it.isBackground }.joinToString("") { romanizedSyllableText(it) }.trim()
            } else {
                entry.romanizedText?.trim()
            }
        if (roman.isNullOrBlank() || isSameLyricsText(roman, entry.text)) {
            entry
        } else {
            entry.copy(text = roman, words = romanWords.takeIf { it.isNotEmpty() })
        }
    }
}

/** MetroLoop: T131 chosen: how far each dark edge reaches into a sideways window, leaving its middle clear. */
private const val LANDSCAPE_EDGE_REACH = 0.45f
private const val EASED_FADE_STEPS = 8

/**
 * MetroLoop: T131 the smallest the disc is kept in the lyrics area: the recorded minimum upright; none sideways, where the area can
 * be shorter than it and the disc would spill onto the controls.
 */
internal fun kineticDiscFloorDp(
    metrics: KineticMetrics,
    disc: KineticDisc,
): Float = if (metrics.isLandscape) 0f else disc.minDiameterDp

/** The stops of Kinetic's dark system-bar edges (fractions of each box) and the boxes' heights in dp. */
internal data class KineticEdgeShadows(
    val topHeightDp: Float,
    val topSolidEnd: Float,
    val topSoftEnd: Float,
    val bottomHeightDp: Float,
    val bottomSoftStart: Float,
    val bottomSolidStart: Float,
    /** MetroLoop: T131 one long eased fade instead of the recorded two steps. */
    val eased: Boolean = false,
) {
    /** The top box's gradient, as fraction of the box to opacity of black, from the window's edge inwards. */
    val topStops: List<Pair<Float, Float>>
        get() =
            if (eased) {
                listOf(0f to 1f) + kineticEasedFade(topSolidEnd)
            } else {
                listOf(0f to 1f, topSolidEnd to 1f, topSoftEnd to KineticViewSpec.EDGE_SHADOW_SOFT_ALPHA, 1f to 0f)
            }

    /** The bottom box's gradient, from the stage down to the window's edge. */
    val bottomStops: List<Pair<Float, Float>>
        get() =
            if (eased) {
                kineticEasedFade(1f - bottomSolidStart).asReversed().map { (at, alpha) -> 1f - at to alpha } + (1f to 1f)
            } else {
                listOf(0f to 0f, bottomSoftStart to KineticViewSpec.EDGE_SHADOW_SOFT_ALPHA, bottomSolidStart to 1f, 1f to 1f)
            }
}

/** MetroLoop: T131 black at [from] easing to nothing at 1 (smoothstep), flat at both ends so neither shows as a line. */
private fun kineticEasedFade(from: Float): List<Pair<Float, Float>> =
    List(EASED_FADE_STEPS + 1) { i ->
        val t = i / EASED_FADE_STEPS.toFloat()
        from + (1f - from) * t to 1f - t * t * (3f - 2f * t)
    }

/**
 * The dark edges behind the system bars: boxes as tall as the bar plus a fade band, with the pure black part covering
 * the bar itself and the fade running toward the stage.
 *
 * MetroLoop: T131 sideways ([landscapeHeightDp] is the window height) the short window would show the recorded steps as a band
 * with hard edges across the wash. There each box is black over the system bar only and then eases out over
 * [LANDSCAPE_EDGE_REACH] of the height.
 */
internal fun kineticEdgeShadows(
    statusTopDp: Float,
    navBottomDp: Float,
    topClearanceDp: Float,
    bottomClearanceDp: Float,
    landscapeHeightDp: Float? = null,
): KineticEdgeShadows {
    val status = kineticFiniteOr(statusTopDp, 0f).coerceAtLeast(0f)
    val nav = kineticFiniteOr(navBottomDp, 0f).coerceAtLeast(0f)
    val topClearance = kineticFiniteOr(topClearanceDp, 0f).coerceAtLeast(0f)
    val bottomClearance = kineticFiniteOr(bottomClearanceDp, 0f).coerceAtLeast(0f)
    val topExtra = KineticViewSpec.EDGE_SHADOW_TOP_DP
    val bottomExtra = KineticViewSpec.EDGE_SHADOW_BOTTOM_DP
    if (landscapeHeightDp != null) return kineticEasedEdgeShadows(status, nav, landscapeHeightDp)
    // Opaque black covers the system bar plus the player's header and controls, then the extra band fades into the stage.
    val topCover = status + topClearance
    val bottomCover = nav + bottomClearance
    val topHeight = topCover + topExtra
    val bottomHeight = bottomCover + bottomExtra
    val topSolid = (topCover + topExtra * 0.18f) / topHeight
    val topSoft = (topCover + topExtra * 0.62f) / topHeight
    val bottomSolid = 1f - (bottomCover + bottomExtra * 0.18f) / bottomHeight
    val bottomSoft = 1f - (bottomCover + bottomExtra * 0.62f) / bottomHeight
    return KineticEdgeShadows(
        topHeightDp = topHeight,
        topSolidEnd = topSolid.coerceIn(0.002f, 0.998f),
        topSoftEnd = maxOf(topSoft, topSolid + 0.001f).coerceIn(0.003f, 0.998f),
        bottomHeightDp = bottomHeight,
        bottomSoftStart = bottomSoft.coerceIn(0.002f, 0.998f),
        bottomSolidStart = maxOf(bottomSolid, bottomSoft + 0.001f).coerceIn(0.003f, 0.999f),
    )
}

private fun kineticEasedEdgeShadows(
    status: Float,
    nav: Float,
    windowHeightDp: Float,
): KineticEdgeShadows {
    val reach = max(kineticFiniteOr(windowHeightDp, 0f) * LANDSCAPE_EDGE_REACH, 1f)
    val topSolid = (status / reach).coerceIn(0f, 1f)
    val bottomSolid = (nav / reach).coerceIn(0f, 1f)
    return KineticEdgeShadows(
        topHeightDp = reach,
        topSolidEnd = topSolid,
        topSoftEnd = topSolid + (1f - topSolid) / 2f,
        bottomHeightDp = reach,
        bottomSoftStart = (1f - bottomSolid) / 2f,
        bottomSolidStart = 1f - bottomSolid,
        eased = true,
    )
}
