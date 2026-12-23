// MetroLoop (Metrolist fork), GPL-3.0. Own effect, ported from ander-fx round 4
package com.metrolist.shared.ui.metroloop.background

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import coil3.compose.LocalPlatformContext
import com.metrolist.shared.settings.LiveBackgroundLook
import com.metrolist.shared.ui.metroloop.anderfx.AnderFxRunLog
import com.metrolist.shared.ui.metroloop.anderfx.MistShader
import com.metrolist.shared.ui.metroloop.anderfx.debugName
import com.metrolist.shared.ui.metroloop.anderfx.stillSeconds
import com.metrolist.shared.ui.metroloop.immersive.IMMERSIVE_ART_OVERLAP_DP
import com.metrolist.shared.ui.metroloop.transition.FollowSongChange
import com.metrolist.shared.ui.metroloop.transition.FollowingPane
import com.metrolist.shared.ui.metroloop.transition.SongChangePanes
import com.metrolist.shared.ui.metroloop.transition.SongChangeStage

/** Height over width of the art while none is laid out (Immersive off), from the design page. */
private const val MIST_ART_RATIO = 1.28f

/**
 * The Mist look: the cover itself, blurred widely, drifting below the full-width art that dissolves into it. A new song's cover
 * trades places with the old one through the artwork's own effect when [stage] leads one (MetroLoop: T129), and fades in over it
 * otherwise. A change that arrives during a fade waits for it to end, so nothing ever jumps.
 */
@Composable
internal fun MistBackground(
    stage: SongChangeStage,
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
    val time = remember { mutableFloatStateOf(LiveBackgroundLook.MIST.stillSeconds) }
    val panes = remember { List(2) { MistState(MistCoverCache[artworkUrl] ?: MistCoverCache.plain) } }
    val runLog = remember { AnderFxRunLog(LiveBackgroundLook.MIST.debugName) }
    FollowSongChange(
        stage = stage,
        panes = panes,
        fadesOn = fadesOn,
        restUrl = { resolveMeshArtworkUrl(artworkUrl, nextArtworkUrl, crossfadeProgress()) },
        load = { url ->
            if (url == null) {
                MistCoverCache.plain
            } else {
                MistCoverCache[url] ?: loadMistCover(context, url)?.also { MistCoverCache[url] = it }
            }
        },
    )
    LiveBackgroundClock(
        time = time,
        runLog = runLog,
        moving = moving,
        playing = playing,
        visible = visible,
        occluded = occluded,
        sheetProgress = sheetProgress,
    )
    SongChangePanes(stage, modifier) { pane ->
        val state = panes[pane]
        Canvas(Modifier.fillMaxSize()) {
            if (size.width <= 0f || size.height <= 0f) return@Canvas
            val seconds = if (moving) time.floatValue else LiveBackgroundLook.MIST.stillSeconds
            val measured = artHeightPx()
            val artHeight = (if (measured > 0f) measured else size.width * MIST_ART_RATIO).coerceAtMost(size.height)
            val titleTop = (artHeight - IMMERSIVE_ART_OVERLAP_DP.dp.toPx()).coerceAtLeast(artHeight * 0.5f)
            val open = 1f - artShown().coerceIn(0f, 1f)
            // Two shaders per pane: covers on screen together each need their own.
            shader.draw(this, pane * 2, state.cover, 1f, seconds, artHeight, titleTop, open)
            val incoming = state.incoming
            if (incoming != null && state.blend.value > 0f) {
                shader.draw(this, pane * 2 + 1, incoming, state.blend.value, seconds, artHeight, titleTop, open)
            }
            if (pane == stage.visiblePane) runLog.recordFrame()
        }
    }
}

private class MistState(
    initial: MistCover,
) : FollowingPane<MistCover> {
    val blend = Animatable(0f)
    var cover by mutableStateOf(initial)
        private set
    var incoming by mutableStateOf<MistCover?>(null)
        private set

    override fun shows(look: MistCover): Boolean = cover === look && incoming == null

    override suspend fun snapTo(look: MistCover) {
        cover = look
        incoming = null
        blend.snapTo(0f)
    }

    override suspend fun fadeTo(look: MistCover) {
        // A fade that has begun runs to its end, so the picture never jumps.
        incoming?.let { finishFade(it) }
        if (cover === look) return
        incoming = look
        finishFade(look)
    }

    private suspend fun finishFade(look: MistCover) {
        val left = (MESH_COLOR_TWEEN_MS * (1f - blend.value)).toInt()
        blend.animateTo(1f, tween(left, easing = LiveBackgroundColorEasing))
        snapTo(look)
    }

    override suspend fun copyFrom(other: FollowingPane<MistCover>) {
        val source = other as MistState
        cover = source.cover
        incoming = source.incoming
        blend.snapTo(source.blend.value)
    }
}
