// MetroLoop (Metrolist fork), GPL-3.0. Own effect, ported from ander-fx
package com.metrolist.shared.ui.metroloop.anderfx

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import com.metrolist.shared.settings.LiveBackgroundLook

// Desktop and iOS: no AGSL shader pass. Song change uses a plain crossfade, Bloom draws nothing, the background
// draws the gradient fallback.
internal actual fun songChangeShadersSupported(): Boolean = false

@Composable
internal actual fun rememberSongChangeShader(effect: SongChangeEffect): SongChangeShader? = null

@Composable
internal actual fun rememberAnderFxBackgroundShader(look: LiveBackgroundLook): AnderFxBackgroundShader? = null

@Composable
internal actual fun rememberMistShader(): MistShader? = null

@Composable
actual fun Modifier.metroLoopBloomOverlay(
    progress: () -> Float,
    origin: () -> Offset,
    primary: Color,
    accent: Color,
    enabled: Boolean,
): Modifier = this
