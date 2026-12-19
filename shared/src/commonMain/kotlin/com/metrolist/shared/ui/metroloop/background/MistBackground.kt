// MetroLoop (Metrolist fork), GPL-3.0. Own effect, ported from ander-fx round 4
package com.metrolist.shared.ui.metroloop.background

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import coil3.compose.LocalPlatformContext
import com.metrolist.shared.settings.LiveBackgroundLook
import com.metrolist.shared.ui.metroloop.anderfx.AnderFxRunLog
import com.metrolist.shared.ui.metroloop.anderfx.MistShader
import com.metrolist.shared.ui.metroloop.anderfx.debugName
import com.metrolist.shared.ui.metroloop.anderfx.stillSeconds
import com.metrolist.shared.ui.metroloop.immersive.IMMERSIVE_ART_OVERLAP_DP
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch

/** Height over width of the art while none is laid out (Immersive off), from the design page. */
private const val MIST_ART_RATIO = 1.28f

/**
 * The Mist look: the cover itself, blurred widely, drifting below the full-width art that dissolves into it. A new song's cover
 * fades in over the old one. A change that arrives during a fade waits for it to end, so nothing ever jumps.
 */
@Composable
internal fun MistBackground(
    shader: MistShader,
    artworkUrl: String?,
    nextArtworkUrl: String?,
    crossfadeProgress: () -> Float,
    playing: Boolean,
    visible: Boolean,
    occluded: Boolean,
    sheetProgress: () -> Float,
    moving: Boolean,
    fadesOn: Boolean,
    artHeightPx: () -> Float,
    artShown: () -> Float,
    modifier: Modifier = Modifier,
) {
    val context = LocalPlatformContext.current
    val state = remember { MistState(MistCoverCache[artworkUrl] ?: MistCoverCache.plain) }
    val runLog = remember { AnderFxRunLog(LiveBackgroundLook.MIST.debugName) }
    val currentFadesOn by rememberUpdatedState(fadesOn)
    val currentArtworkUrl by rememberUpdatedState(artworkUrl)
    val currentNextUrl by rememberUpdatedState(nextArtworkUrl)
    val currentCrossfade by rememberUpdatedState(crossfadeProgress)
    LaunchedEffect(Unit) {
        // Loaded covers wait here, only the newest: a skipped song's cover is dropped instead of fading in late.
        val ready = Channel<MistCover>(Channel.CONFLATED)
        launch {
            snapshotFlow { resolveMeshArtworkUrl(currentArtworkUrl, currentNextUrl, currentCrossfade()) }
                .distinctUntilChanged()
                .collectLatest { url ->
                    ready.tryReceive()
                    val cover =
                        if (url == null) {
                            MistCoverCache.plain
                        } else {
                            MistCoverCache[url] ?: loadMistCover(context, url)?.also { MistCoverCache[url] = it }
                        }
                    // A cover that fails to load keeps the one on screen.
                    if (cover != null) ready.trySend(cover)
                }
        }
        // A fade that has begun runs to its end, so the picture never jumps.
        for (cover in ready) {
            if (cover === state.cover) continue
            if (currentFadesOn) {
                state.incoming = cover
                state.blend.animateTo(1f, tween(MESH_COLOR_TWEEN_MS, easing = LiveBackgroundColorEasing))
            }
            state.cover = cover
            state.incoming = null
            state.blend.snapTo(0f)
        }
    }
    LiveBackgroundClock(
        time = state.time,
        runLog = runLog,
        moving = moving,
        playing = playing,
        visible = visible,
        occluded = occluded,
        sheetProgress = sheetProgress,
    )
    Canvas(modifier.fillMaxSize()) {
        if (size.width <= 0f || size.height <= 0f) return@Canvas
        val seconds = if (moving) state.time.floatValue else LiveBackgroundLook.MIST.stillSeconds
        val measured = artHeightPx()
        val artHeight = (if (measured > 0f) measured else size.width * MIST_ART_RATIO).coerceAtMost(size.height)
        val titleTop = (artHeight - IMMERSIVE_ART_OVERLAP_DP.dp.toPx()).coerceAtLeast(artHeight * 0.5f)
        val open = 1f - artShown().coerceIn(0f, 1f)
        shader.draw(this, 0, state.cover, 1f, seconds, artHeight, titleTop, open)
        val incoming = state.incoming
        if (incoming != null && state.blend.value > 0f) {
            shader.draw(this, 1, incoming, state.blend.value, seconds, artHeight, titleTop, open)
        }
        runLog.recordFrame()
    }
}

private class MistState(
    initial: MistCover,
) {
    val time = mutableFloatStateOf(LiveBackgroundLook.MIST.stillSeconds)
    val blend = Animatable(0f)
    var cover by mutableStateOf(initial)
    var incoming by mutableStateOf<MistCover?>(null)
}
