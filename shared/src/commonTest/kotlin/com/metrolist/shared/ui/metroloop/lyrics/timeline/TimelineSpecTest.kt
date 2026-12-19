// MetroLoop (Metrolist fork), GPL-3.0.
// Design by MetroLoop (T100): Timeline view values still in use.
package com.metrolist.shared.ui.metroloop.lyrics.timeline

import com.metrolist.shared.ui.metroloop.lyrics.core.LyricsMotionTokens
import kotlin.test.Test
import kotlin.test.assertEquals

/** Surviving Timeline view constants that the views and their tests rely on. T100 removed the pins of removed functions. */
class TimelineSpecTest {
    private val eps = 1e-6f

    @Test
    fun cameraAndStage() {
        assertEquals(0.35f, TimelineViewSpec.ANCHOR_CLEARANCE_SHARE, eps) // R:401
        assertEquals(8.2, TimelineCameraFollower.FOLLOW_RATE) // F:377
        assertEquals(34.0, TimelineCameraFollower.BROWSE_RATE) // F:375
        assertEquals(22.0, TimelineCameraFollower.RAIL_RATE) // F:404
        assertEquals(3.2, TimelineCameraFollower.CUT_STEPS) // F:358
        assertEquals(2.4, TimelineCameraFollower.CUT_WIDTHS) // F:358
        assertEquals(0.016, TimelineCameraFollower.FIRST_DT_SECONDS) // F:353
        assertEquals(0.001, TimelineCameraFollower.MIN_DT_SECONDS) // F:353
        assertEquals(0.05, TimelineCameraFollower.MAX_DT_SECONDS) // F:353
        // R:2640 is the Resume Sync button's glide back, not a timed return: the original's Timeline has none (its only
        // other resume is a word tap, R:2512). Our timed return after a browse reuses the 680 ms glide.
        assertEquals(680.0, TimelineCameraFollower.RESUME_SYNC_RETURN_MS) // R:2640, Resume Sync button
        assertEquals(460.0, TimelineCameraFollower.RETURN_AFTER_TAP_MS) // R:2512, tap on a word
        assertEquals(4500, LyricsMotionTokens.KINETIC_RESUME_MS) // chosen: the Kinetic style's timed return (no Timeline source)
    }

    @Test
    fun phraseScaleAndAlpha() {
        assertEquals(0.88f, TimelineViewSpec.FOCUS_SCALE_NEAR, eps) // R:2162
        assertEquals(0.8f, TimelineViewSpec.FOCUS_SCALE_FAR, eps) // R:2162
        assertEquals(0.94f, TimelineViewSpec.BROWSE_SCALE, eps) // R:2157
        assertEquals(0.56f, TimelineViewSpec.CONNECTOR_ALPHA, eps) // R:2173, R:2176
    }

    @Test
    fun words() {
        assertEquals(0.13f, TimelineViewSpec.ACTIVE_GROWTH, eps) // R:2206, R:2482
        assertEquals(1.6f, TimelineViewSpec.ACTIVE_LIFT_DP, eps) // R:2208, R:2483
        assertEquals(0.92f, TimelineViewSpec.ENTRY_SCALE, eps) // R:2203, R:2499
        assertEquals(11f, TimelineViewSpec.ENTRY_DROP_DP, eps) // R:2202, R:2498
        assertEquals(0.36f, TimelineViewSpec.WORD_TINT, eps) // R:726 (white toward the word accent)
        assertEquals(0.72f, TimelineViewSpec.GLOW_TEXT_ALPHA, eps) // R:2223
        assertEquals(0.92f, TimelineViewSpec.GLOW_SHADOW_ALPHA, eps) // R:2223
        assertEquals(0.45f, TimelineViewSpec.GLOW_SHADOW_TINT, eps) // R:2223
        assertEquals(10f, TimelineViewSpec.GLOW_SHADOW_BLUR_PX, eps) // R:2223 (pixels)
    }

    @Test
    fun dots() {
        assertEquals(1.28f, TimelineViewSpec.LAST_DOT_SCALE, eps) // R:2018
        assertEquals(0.32f, TimelineViewSpec.LEAD_IN_GLOW_BASE, eps) // F:630
        assertEquals(0.24f, TimelineViewSpec.LEAD_IN_GLOW_SPAN, eps) // F:630
    }

    @Test
    fun glowHandOff() {
        assertEquals(0.94f, TimelineViewSpec.HANDOFF_SHARE, eps) // F:530
        assertEquals(0.9f, TimelineViewSpec.HANDOFF_SHARE_INSTRUMENTAL, eps) // F:530
        assertEquals(1.15f, TimelineViewSpec.HANDOFF_RADII, eps) // F:537
        assertEquals(1.36f, TimelineViewSpec.LAST_DOT_HANDOFF_SCALE, eps) // F:487, F:543
        assertEquals(0.55f, TimelineViewSpec.SUNG_RADII, eps) // F:508, F:512
        assertEquals(0.12f, TimelineViewSpec.OWN_DOT_UNTIL, eps) // F:520
        assertEquals(18f, TimelineViewSpec.DOT_GLOW_RISE, eps) // F:397
        assertEquals(4.8f, TimelineViewSpec.DOT_GLOW_FALL, eps) // F:399
        assertEquals(4.8f, TimelineViewSpec.SUNG_RISE, eps) // F:399
        assertEquals(18f, TimelineViewSpec.SUNG_FALL, eps) // F:397
        assertEquals(16f, TimelineViewSpec.WORD_GLOW_RISE, eps) // F:400
        assertEquals(5.6f, TimelineViewSpec.WORD_GLOW_FALL, eps) // F:402
    }

    @Test
    fun backdrop() {
        assertEquals(38f, TimelineBackdropSpec.BLUR_PX, eps) // A:108 (BlurEffect in pixels, not dp)
        assertEquals(0.72f, TimelineBackdropSpec.BLURRED_ALPHA, eps) // A:107
        assertEquals(1.12f, TimelineBackdropSpec.BLURRED_SCALE, eps) // A:105-106
        assertEquals(0.44f, TimelineBackdropSpec.PLAIN_ALPHA, eps) // A:117
        assertEquals(1.08f, TimelineBackdropSpec.PLAIN_SCALE, eps) // A:115-116
        assertEquals(0.62f, TimelineBackdropSpec.WASH_TOP_ALPHA, eps) // V:6997
        assertEquals(0xFF07090F, TimelineBackdropSpec.WASH_MIDDLE) // V:6997
        // TimelineArtworkBackdrop's bytecode (its Java body is not decompiled, V:6981): Box(background 0xFF06070A) holding
        // AnimatedContent (the artwork) and then Box(fillMaxSize.drawBehind { wash, halo }), so the wash and halo are on top.
        assertEquals(0xFF06070A, TimelineBackdropSpec.BASE)
        assertEquals(0.48f, TimelineBackdropSpec.WASH_MIDDLE_STOP, eps) // V:6997
        assertEquals(0.42f, TimelineBackdropSpec.WASH_MIDDLE_ALPHA, eps) // V:6997
        assertEquals(0.74f, TimelineBackdropSpec.WASH_BOTTOM_ALPHA, eps) // V:6997
        assertEquals(0.16f, TimelineBackdropSpec.HALO_ALPHA, eps) // V:6999
        assertEquals(0.07f, TimelineBackdropSpec.HALO_ACCENT_ALPHA, eps) // V:6999
        assertEquals(0.5f, TimelineBackdropSpec.HALO_X, eps) // V:7000
        assertEquals(0.48f, TimelineBackdropSpec.HALO_Y, eps) // V:7001
        assertEquals(0.72f, TimelineBackdropSpec.HALO_RADIUS, eps) // V:7001
        assertEquals(680, TimelineBackdropSpec.ART_FADE_IN_MS) // V:6987
        assertEquals(520, TimelineBackdropSpec.ART_FADE_OUT_MS) // V:6987
    }

    @Test
    fun layout() {
        // T28's layout numbers the look depends on: 12 dp of padding at each end of a phrase, words left-aligned from the entry.
        assertEquals(12.0, TimelineWorldLayout.PHRASE_PADDING_DP)
    }
}
