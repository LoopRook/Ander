// MetroLoop (Metrolist fork), GPL-3.0. Own effect, ported from ander-fx
package com.metrolist.shared.ui.metroloop.transition

import com.metrolist.shared.ui.metroloop.SongTransitionKind
import com.metrolist.shared.ui.metroloop.anderfx.SongChangeEffect

/** Lowest Android API level with `RuntimeShader` (AGSL). */
internal const val ANDER_FX_SHADER_MIN_SDK = 33

/** Which renderer draws a song-change effect: the AGSL shader, a plain crossfade, or the instant swap. */
internal enum class SongChangeRenderer { SHADER, CROSSFADE, NONE }

internal fun selectSongChangeRenderer(
    sdkInt: Int,
    shaderCompiled: Boolean,
    motionEnabled: Boolean,
    softwareRendering: Boolean,
): SongChangeRenderer =
    when {
        !motionEnabled -> SongChangeRenderer.NONE
        sdkInt >= ANDER_FX_SHADER_MIN_SDK && shaderCompiled && !softwareRendering -> SongChangeRenderer.SHADER
        else -> SongChangeRenderer.CROSSFADE
    }

/** The effect a resolved transition kind draws, or null for Metrolist, Classic and motion off. */
internal fun SongTransitionKind.songChangeEffect(): SongChangeEffect? =
    when (this) {
        SongTransitionKind.WET_INK -> SongChangeEffect.WET_INK
        SongTransitionKind.PRINT_DOTS -> SongChangeEffect.PRINT_DOTS
        SongTransitionKind.THICK_GLASS -> SongChangeEffect.THICK_GLASS
        SongTransitionKind.SOFT_COLOURS -> SongChangeEffect.SOFT_COLOURS
        SongTransitionKind.METROLIST, SongTransitionKind.CLASSIC, SongTransitionKind.NONE -> null
    }
