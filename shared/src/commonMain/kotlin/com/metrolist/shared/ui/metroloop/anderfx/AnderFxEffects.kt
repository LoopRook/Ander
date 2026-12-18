// MetroLoop (Metrolist fork), GPL-3.0. Own effect, ported from ander-fx
package com.metrolist.shared.ui.metroloop.anderfx

import com.metrolist.shared.settings.LiveBackgroundLook

/** The four song-change effects from ander-fx change.js, with their own durations in milliseconds. */
enum class SongChangeEffect(
    val debugName: String,
    val durationMs: Int,
) {
    WET_INK("Wet ink", 900),
    PRINT_DOTS("Print dots", 820),
    THICK_GLASS("Thick glass", 624),
    SOFT_COLOURS("Soft colours", 950),
}

internal val SongChangeEffect.shaderSource: String
    get() =
        when (this) {
            SongChangeEffect.WET_INK -> ANDER_FX_WET_INK_SOURCE
            SongChangeEffect.PRINT_DOTS -> ANDER_FX_PRINT_DOTS_SOURCE
            SongChangeEffect.THICK_GLASS -> ANDER_FX_THICK_GLASS_SOURCE
            SongChangeEffect.SOFT_COLOURS -> ANDER_FX_SOFT_COLOURS_SOURCE
        }

/** The palette shader of a look; null for Mist, which reads the cover itself ([ANDER_FX_MIST_SOURCE]). */
internal val LiveBackgroundLook.shaderSource: String?
    get() =
        when (this) {
            LiveBackgroundLook.FLOW -> ANDER_FX_FLOW_SOURCE
            LiveBackgroundLook.CREAM -> ANDER_FX_CREAM_SOURCE
            LiveBackgroundLook.TWIN_WHIRL -> ANDER_FX_TWIN_WHIRL_SOURCE
            LiveBackgroundLook.MIST -> null
        }

internal val LiveBackgroundLook.debugName: String
    get() =
        when (this) {
            LiveBackgroundLook.FLOW -> "Flow"
            LiveBackgroundLook.CREAM -> "Cream"
            LiveBackgroundLook.TWIN_WHIRL -> "Twin whirl"
            LiveBackgroundLook.MIST -> "Mist"
        }

/** The moment (seconds) each look starts from, and the one it holds while Moving background is off. Chosen by eye. */
internal val LiveBackgroundLook.stillSeconds: Float
    get() =
        when (this) {
            LiveBackgroundLook.FLOW -> 8f
            LiveBackgroundLook.CREAM -> 75f
            LiveBackgroundLook.TWIN_WHIRL -> 16f
            LiveBackgroundLook.MIST -> 23f
        }

internal val BloomShaderSource: String get() = ANDER_FX_BLOOM_SOURCE
