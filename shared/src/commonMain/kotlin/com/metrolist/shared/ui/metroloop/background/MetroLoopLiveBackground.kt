// MetroLoop (Metrolist fork), GPL-3.0. Own effect, ported from ander-fx
package com.metrolist.shared.ui.metroloop.background

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableFloatState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.MotionDurationScale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import coil3.compose.LocalPlatformContext
import com.metrolist.shared.settings.LiveBackgroundLook
import com.metrolist.shared.ui.metroloop.anderfx.AnderFxBackgroundShader
import com.metrolist.shared.ui.metroloop.anderfx.AnderFxRunLog
import com.metrolist.shared.ui.metroloop.anderfx.debugName
import com.metrolist.shared.ui.metroloop.anderfx.rememberAnderFxBackgroundShader
import com.metrolist.shared.ui.metroloop.anderfx.rememberMistShader
import com.metrolist.shared.ui.metroloop.anderfx.stillSeconds
import com.metrolist.shared.ui.metroloop.motionEnabled
import com.metrolist.shared.ui.metroloop.transition.FollowSongChange
import com.metrolist.shared.ui.metroloop.transition.FollowingPane
import com.metrolist.shared.ui.metroloop.transition.SongChangePanes
import com.metrolist.shared.ui.metroloop.transition.SongChangeStage
import com.metrolist.shared.ui.theme.rememberReducedMotion
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.distinctUntilChanged

/** Colour retarget easing. */
internal val LiveBackgroundColorEasing = CubicBezierEasing(0.35f, 0f, 0.25f, 1f)

/**
 * The Live Background: a full-size, opaque background in one of the Ander looks. Flow, Cream and Twin whirl take four
 * colours from the artwork; Mist is the artwork itself, blurred ([MistBackground]). With [moving] off a look holds one moment.
 * With no shader (Android below 13, desktop, iOS) it draws a still
 * gradient made fresh from the same four colours.
 *
 * MetroLoop: T129. While the artwork plays a song change the old and the new song's background trade places through the same
 * effect, led by [stage]; otherwise new colours blend in over [MESH_COLOR_TWEEN_MS].
 *
 * Nothing here recomposes per frame. The clock and colour blend are read in the draw lambda only, and the draw lambda
 * reuses preallocated arrays. The colours come from [extractMeshPalette], off the main thread and cached per URL.
 */
@Composable
internal fun MetroLoopLiveBackground(
    stage: SongChangeStage,
    artworkUrl: String?,
    nextArtworkUrl: String?,
    crossfadeProgress: () -> Float,
    playing: Boolean,
    visible: Boolean,
    occluded: Boolean,
    sheetProgress: () -> Float,
    look: LiveBackgroundLook,
    moving: Boolean,
    artHeightPx: () -> Float,
    artShown: () -> Float,
    modifier: Modifier = Modifier,
) {
    val scaleFactor = rememberCoroutineScope().coroutineContext[MotionDurationScale]?.scaleFactor ?: 1f
    val fadesOn = motionEnabled(scaleFactor, rememberReducedMotion())
    val motionOn = moving && fadesOn
    val mist = if (look == LiveBackgroundLook.MIST) rememberMistShader() else null
    if (mist != null) {
        MistBackground(
            stage = stage,
            shader = mist,
            artworkUrl = artworkUrl,
            nextArtworkUrl = nextArtworkUrl,
            crossfadeProgress = crossfadeProgress,
            playing = playing,
            visible = visible,
            occluded = occluded,
            sheetProgress = sheetProgress,
            moving = motionOn,
            fadesOn = fadesOn,
            artHeightPx = artHeightPx,
            artShown = artShown,
            modifier = modifier,
        )
        return
    }
    val shader = rememberAnderFxBackgroundShader(look)
    val time = remember(look) { mutableFloatStateOf(look.stillSeconds) }
    val panes = remember(look) { List(2) { LiveBackgroundState(MeshPaletteCache[artworkUrl] ?: MonoMeshPalette) } }
    val runLog = remember(look) { AnderFxRunLog(look.debugName) }
    val context = LocalPlatformContext.current
    FollowSongChange(
        stage = stage,
        panes = panes,
        fadesOn = fadesOn,
        restUrl = { resolveMeshArtworkUrl(artworkUrl, nextArtworkUrl, crossfadeProgress()) },
        load = { url ->
            if (url == null) {
                MonoMeshPalette
            } else {
                MeshPaletteCache[url] ?: extractMeshPalette(context, url)?.also { MeshPaletteCache[url] = it }
            }
        },
    )

    LiveBackgroundClock(
        time = time,
        runLog = runLog,
        moving = motionOn,
        playing = playing,
        visible = visible,
        occluded = occluded,
        sheetProgress = sheetProgress,
    )

    SongChangePanes(stage, modifier) { pane ->
        val state = panes[pane]
        Canvas(Modifier.fillMaxSize()) {
            val colors = state.blendNow()
            val t = if (motionOn) time.floatValue else look.stillSeconds
            if (shader != null) {
                shader.draw(this, t, colors)
            } else {
                state.drawGradient(this)
            }
            if (pane == stage.visiblePane) runLog.recordFrame()
        }
    }
}

/** Runs [time] while the background can be seen and the music plays; see [shouldAnimateMeshBackground]. */
@Composable
internal fun LiveBackgroundClock(
    time: MutableFloatState,
    runLog: AnderFxRunLog,
    moving: Boolean,
    playing: Boolean,
    visible: Boolean,
    occluded: Boolean,
    sheetProgress: () -> Float,
) {
    val currentMoving by rememberUpdatedState(moving)
    val currentVisible by rememberUpdatedState(visible)
    val currentOccluded by rememberUpdatedState(occluded)
    val currentPlaying by rememberUpdatedState(playing)
    val currentSheetProgress by rememberUpdatedState(sheetProgress)
    LaunchedEffect(time, runLog) {
        snapshotFlow {
            shouldAnimateMeshBackground(
                live = true,
                reducedMotion = !currentMoving,
                playerVisible = currentVisible,
                occluded = currentOccluded,
                playing = currentPlaying,
                sheetProgress = currentSheetProgress(),
            )
        }.distinctUntilChanged()
            .collectLatest { running ->
                if (!running) {
                    runLog.finish()
                    return@collectLatest
                }
                runLog.start()
                try {
                    var last = 0L
                    while (true) {
                        withFrameNanos { now ->
                            if (last != 0L) time.floatValue += meshTimeStepSeconds(now - last)
                            last = now
                        }
                    }
                } finally {
                    runLog.finish()
                }
            }
    }
    DisposableEffect(runLog) { onDispose { runLog.finish() } }
}

/** Everything one pane's draw lambda touches, allocated once per composition. */
private class LiveBackgroundState(
    initial: MeshPalette,
) : FollowingPane<MeshPalette> {
    val from = FloatArray(MESH_SLOT_COUNT * 3)
    val to = FloatArray(MESH_SLOT_COUNT * 3)
    val current = FloatArray(MESH_SLOT_COUNT * 3)
    val blend = Animatable(1f)
    private var target: MeshPalette = initial
    private var settled = true

    // The colours are plain arrays; a draw reads this to see them replaced.
    private val version = mutableIntStateOf(0)

    private val gradientKey = FloatArray(MESH_SLOT_COUNT * 3)
    private val gradientColors = Array(MESH_SLOT_COUNT) { Color.Black }
    private var gradientBrush: Brush? = null
    private var gradientWidth = -1f
    private var gradientHeight = -1f

    init {
        initial.writeTo(from)
        initial.writeTo(to)
        initial.writeTo(current)
    }

    override fun shows(look: MeshPalette): Boolean = settled && target == look

    override suspend fun snapTo(look: MeshPalette) {
        look.writeTo(from)
        look.writeTo(to)
        settle(look, done = true)
    }

    /** Starts the next blend from the colours on screen right now. */
    override suspend fun fadeTo(look: MeshPalette) {
        blendMeshComponents(from, to, blend.value, current)
        current.copyInto(from)
        look.writeTo(to)
        target = look
        settled = false
        blend.snapTo(0f)
        blend.animateTo(1f, tween(MESH_COLOR_TWEEN_MS, easing = LiveBackgroundColorEasing))
        settled = true
    }

    override suspend fun copyFrom(other: FollowingPane<MeshPalette>) {
        val source = other as LiveBackgroundState
        blendMeshComponents(source.from, source.to, source.blend.value, to)
        to.copyInto(from)
        settle(source.target, source.settled)
    }

    private suspend fun settle(
        look: MeshPalette,
        done: Boolean,
    ) {
        target = look
        settled = done
        blend.snapTo(1f)
        version.intValue++
    }

    /** The colours to draw now, in [current]. */
    fun blendNow(): FloatArray {
        version.intValue
        blendMeshComponents(from, to, blend.value, current)
        return current
    }

    /** No-shader fallback: a still diagonal gradient of the four palette colours, squashed through readable(). */
    fun drawGradient(scope: DrawScope) {
        if (!current.contentEquals(gradientKey)) {
            for (slot in 0 until MESH_SLOT_COUNT) {
                gradientColors[slot] =
                    readableBackgroundColor(
                        Color(current[slot * 3], current[slot * 3 + 1], current[slot * 3 + 2]),
                    )
            }
            current.copyInto(gradientKey)
            gradientBrush = null
        }
        if (gradientBrush == null || scope.size.width != gradientWidth || scope.size.height != gradientHeight) {
            gradientWidth = scope.size.width
            gradientHeight = scope.size.height
            gradientBrush =
                Brush.linearGradient(
                    colors = gradientColors.toList(),
                    start = Offset.Zero,
                    end = Offset(gradientWidth, gradientHeight),
                )
        }
        gradientBrush?.let { scope.drawRect(it) }
    }
}
