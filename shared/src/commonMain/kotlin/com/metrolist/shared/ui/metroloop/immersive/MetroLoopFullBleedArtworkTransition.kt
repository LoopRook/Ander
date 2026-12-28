/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 *
 * MetroLoop (Metrolist fork), GPL-3.0. Effect design after Obsidian Music v3.5.1
 * by Varun (github.com/Varun7009): the song-change transition runs on the expanded artwork exactly as on the
 * card (same session, same driver). Re-implemented from recorded parameters; no Obsidian source copied.
 */

package com.metrolist.shared.ui.metroloop.immersive

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.unit.IntSize
import com.metrolist.shared.ui.metroloop.rememberResolvedStyle
import com.metrolist.shared.ui.metroloop.transition.ArtworkChangeTracker
import com.metrolist.shared.ui.metroloop.transition.MetroLoopArtworkTransition
import com.metrolist.shared.ui.metroloop.transition.SongChangeStage
import com.metrolist.shared.ui.metroloop.transition.changesWholeScreen
import com.metrolist.shared.ui.metroloop.transition.playsOnSwipe
import com.metrolist.shared.ui.player.CANVAS_CROSSFADE_DURATION_MS
import com.metrolist.shared.ui.player.FullscreenArtworkBleed
import com.metrolist.shared.ui.player.PlayerArtworkCrossfade
import com.metrolist.shared.ui.player.drawFullscreenScrim
import com.metrolist.shared.ui.player.fullscreenTextTop
import com.metrolist.shared.ui.player.rememberFullscreenArtworkBitmap
import com.metrolist.shared.viewmodels.PlayerViewModel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlin.time.TimeSource

/** What the player hands the full-bleed layer so the song-change transition can run on it. */
internal class FullBleedTransitionSource(
    val stage: SongChangeStage,
    val tracker: ArtworkChangeTracker,
    val enabled: Boolean,
    val uiState: PlayerViewModel.PlayerUiState,
    val artworkReady: Boolean,
    val positionFlow: StateFlow<Long>,
)

/**
 * The cover for [url] at [size], kept once loaded. The player's prepared artwork switches to the next track at the start
 * of a change, which would make the outgoing pane reload its cover and blink; a pane holds what it has until its URL or
 * the size it is drawn at changes. The held bitmap is state, written from an effect. [rememberFullscreenArtworkBitmap]
 * itself keeps the previous bitmap for the same URL until a request at the new size lands, so a size change can still
 * show the old resolution for a moment.
 */
@Composable
internal fun rememberHeldArtworkBitmap(
    url: String,
    size: IntSize,
): ImageBitmap? {
    var held by remember(url, size) { mutableStateOf<ImageBitmap?>(null) }
    val loaded = rememberFullscreenArtworkBitmap(url, size)
    LaunchedEffect(loaded) { if (loaded != null) held = loaded }
    return loaded ?: held
}

/**
 * Runs Classic and the Ander effects on the portrait full-bleed cover. Each pane draws one cover through the same
 * [FullscreenArtworkBleed] the static layer uses (cover, blurred bleed below it, toned top band), and all of it changes
 * through the effect (MetroLoop: T129). The scrim behind the text is drawn above that, once, and only its tone moves from one
 * song to the other, so it is whole at every moment. METROLIST and NONE draw [metrolist], Metrolist's own cross-fade, untouched.
 *
 * Since Metrolist's #6336 the title and controls stay white over a scrim drawn by the bleed itself, so the panes no
 * longer report contrast and the title colours need no gate.
 */
@Composable
internal fun FullBleedArtworkTransitionHost(
    source: FullBleedTransitionSource,
    thumbnailUrl: String,
    crossfade: PlayerArtworkCrossfade,
    artworkSize: IntSize,
    viewport: IntSize,
    topInset: Int,
    textBounds: Rect?,
    metrolist: @Composable () -> Unit,
) {
    val transition = rememberResolvedStyle().transition
    if (!transition.playsOnSwipe()) {
        metrolist()
        return
    }
    // Without shaders each pane keeps its own scrim and nothing waits for the bleed, as before T129.
    val wholeScreen = changesWholeScreen(transition)
    val stage = source.stage
    val tones = remember { mutableStateMapOf<String, Color>() }
    // The wave waits for the new cover's bleed as it does for the cover; without it the page below the cover would be bare.
    DisposableEffect(stage, tones, wholeScreen) {
        val ready: (String?) -> Boolean = { url -> url == null || url in tones }
        if (wholeScreen) stage.follow(drawnByCover = true, ready = ready)
        onDispose { stage.unfollow(ready) }
    }
    MetroLoopArtworkTransition(
        stage = stage,
        tracker = source.tracker,
        enabled = source.enabled,
        uiState = source.uiState,
        artworkUrl = thumbnailUrl,
        artworkReady = source.artworkReady,
        crossfade = crossfade,
        positionFlow = source.positionFlow,
        cover = { url, coverModifier ->
            Box(coverModifier) {
                if (url != null) {
                    FullscreenArtworkBleed(
                        url = url,
                        artwork = rememberHeldArtworkBitmap(url, artworkSize),
                        viewport = viewport,
                        topInset = topInset,
                        textBounds = textBounds,
                        onScrimTone = if (wholeScreen) ({ tones[url] = it }) else null,
                    )
                }
            }
        },
        metrolist = metrolist,
        opaquePanes = true,
        calmTopPx = { fullscreenTextTop(textBounds, viewport.height.toFloat()) },
        calmHeadPx = topInset.toFloat(),
    )
    if (!wholeScreen) return
    // At rest only the song on screen is kept; a cover that comes back reports its tone again.
    val resting = stage.change == null
    LaunchedEffect(resting, thumbnailUrl, thumbnailUrl in tones) {
        if (resting && thumbnailUrl in tones) (tones.keys - thumbnailUrl).forEach(tones::remove)
    }
    val shown by animateFloatAsState(if (tones.isEmpty()) 0f else 1f, tween(CANVAS_CROSSFADE_DURATION_MS))
    Canvas(Modifier.fillMaxSize()) {
        val change = stage.change
        val tone =
            if (change == null) {
                tones[thumbnailUrl] ?: tones.values.lastOrNull()
            } else {
                scrimTone(change.outgoingUrl?.let(tones::get), change.incomingUrl?.let(tones::get), change.progress)
            }
        if (tone != null) drawFullscreenScrim(tone, shown, topInset.coerceIn(0, viewport.height / 4), textBounds)
    }
}

/** The scrim's tone on its way from the old song's to the new one's; a tone that is not known yet is the other one. */
internal fun scrimTone(
    outgoing: Color?,
    incoming: Color?,
    progress: Float,
): Color? =
    when {
        outgoing == null -> incoming
        incoming == null -> outgoing
        else -> lerp(outgoing, incoming, progress.coerceIn(0f, 1f))
    }

private class VideoCoverChangeHolder {
    var value = VideoCoverChange()
}

/**
 * Whether the song change in progress involves a video cover on either side, from the playing song ([songKey],
 * [hasVideo]) and the one before it, and not from the song on screen. See [VideoCoverChange]. [displayedIsPlaying] is
 * true once the player shows the playing song, which starts the hold that lets Metrolist's own cover cross-fade finish.
 */
@Composable
internal fun rememberVideoCoverChange(
    songKey: String?,
    hasVideo: Boolean,
    displayedIsPlaying: Boolean,
): Boolean {
    val previous = remember { VideoCoverChangeHolder() }
    var elapsedGeneration by remember { mutableIntStateOf(-1) }
    val displayed by rememberUpdatedState(displayedIsPlaying)
    // Pure in the previous result, which only advances after a composition has been applied.
    val state = nextVideoCoverChange(previous.value, songKey, hasVideo, holdElapsed = elapsedGeneration == previous.value.generation)
    SideEffect { previous.value = state }
    LaunchedEffect(state.generation, state.involvesVideo, hasVideo) {
        if (state.involvesVideo && !hasVideo) {
            val changedAt = TimeSource.Monotonic.markNow()
            // Restarts when the player starts or stops showing the playing song; a cover that never loads still releases.
            snapshotFlow { displayed }.collectLatest { shown ->
                delay(videoCoverHoldDelayMs(shown, changedAt.elapsedNow().inWholeMilliseconds))
                elapsedGeneration = state.generation
            }
        }
    }
    return state.involvesVideo
}

private class SlotHolder {
    var open = false
}

/**
 * MetroLoop: T158. The slot for the full-bleed transition, kept through a blend that began on a still cover. Closing it when a
 * song with a moving cover takes over would mount Metrolist's cover fade on the old cover, which the player still displays, so
 * the old picture came back. [slotOpen] is the slot as the moving covers decide it, [slotOpenForStill] the same without them.
 */
@Composable
internal fun rememberSlotThroughBlend(
    slotOpen: Boolean,
    slotOpenForStill: Boolean,
    blendRunning: Boolean,
): Boolean {
    val previous = remember { SlotHolder() }
    val open = slotOpen || (previous.open && blendRunning && slotOpenForStill)
    SideEffect { previous.open = open }
    return open
}
