// MetroLoop (Metrolist fork), GPL-3.0. Own effect, ported from ander-fx
package com.metrolist.shared.ui.metroloop.anderfx

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RenderEffect
import androidx.compose.ui.graphics.drawscope.DrawScope
import com.metrolist.shared.settings.LiveBackgroundLook
import com.metrolist.shared.ui.metroloop.background.MistCover

/** A compiled song-change shader. One RuntimeShader per effect for the process; each draw layer passes its own role. */
internal interface SongChangeShader {
    fun renderEffect(
        progress: Float,
        direction: Int,
        role: Int,
        widthPx: Float,
        heightPx: Float,
        stacked: Boolean,
    ): RenderEffect
}

/** Returns the compiled shader for [effect], or null when this platform or device has none (caller uses crossfade). */
@Composable
internal expect fun rememberSongChangeShader(effect: SongChangeEffect): SongChangeShader?

/** A compiled Live Background shader that fills a draw scope. */
internal interface AnderFxBackgroundShader {
    /** Called every frame: implementations must not allocate. */
    fun draw(
        scope: DrawScope,
        timeSeconds: Float,
        colors: FloatArray,
    )
}

/** The compiled Mist shader. It reads the blurred cover, so it is not an [AnderFxBackgroundShader]. */
internal interface MistShader {
    /**
     * Called every frame: implementations must not allocate unless [cover] changed.
     *
     * @param layer 0 for the cover underneath, 1 for the one fading in over it; each keeps its own shader.
     * @param artHeightPx where the full-width art ends.
     * @param titleTopPx where the title starts, above zero: from here down the picture is fully darkened for text.
     * @param open 1 while no full-width art is shown, so the whole height is darkened for text.
     */
    fun draw(
        scope: DrawScope,
        layer: Int,
        cover: MistCover,
        alpha: Float,
        timeSeconds: Float,
        artHeightPx: Float,
        titleTopPx: Float,
        open: Float,
    )
}

/** Returns the compiled Mist shader, or null when this platform or device has none (caller draws the gradient). */
@Composable
internal expect fun rememberMistShader(): MistShader?

/**
 * Returns the compiled shader for [look], or null when this platform or device has none (caller draws the gradient). Always
 * null for Mist, which has its own ([rememberMistShader]).
 */
@Composable
internal expect fun rememberAnderFxBackgroundShader(look: LiveBackgroundLook): AnderFxBackgroundShader?

/**
 * Draws the Bloom flourish over this node while `0 < progress < 1`.
 *
 * @param progress read in the draw phase only; the sheet's expansion (0..1).
 * @param origin where the bloom starts, as a fraction of this node's size (0..1 on each axis).
 * @param enabled false (or no shader support) returns the modifier unchanged.
 * @param onShaderFrame called with the active shader on each drawn shader frame, for the debug timing log.
 */
@Composable
expect fun Modifier.metroLoopBloomOverlay(
    progress: () -> Float,
    origin: () -> Offset,
    primary: Color,
    accent: Color,
    enabled: Boolean,
): Modifier
