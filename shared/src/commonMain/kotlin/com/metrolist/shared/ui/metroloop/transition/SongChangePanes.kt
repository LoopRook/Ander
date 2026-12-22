// MetroLoop (Metrolist fork), GPL-3.0. Own effect, ported from ander-fx
package com.metrolist.shared.ui.metroloop.transition

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.GraphicsLayerScope
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.zIndex
import com.metrolist.shared.ui.components.LocalArtworkBackdropShown
import com.metrolist.shared.ui.components.LocalPlayerArtworkPrefetchUrls
import com.metrolist.shared.ui.metroloop.anderfx.SongChangeFrame
import com.metrolist.shared.ui.player.PlayerArtworkCrossfade
import com.metrolist.shared.ui.player.PlayerBackgroundArtwork
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.distinctUntilChanged

/**
 * During a change the background is drawn at one part in this many of its width and height, then stretched. It is all soft
 * colour, so nothing is lost, and its two panes together cost half of what the one pane costs at rest.
 */
private const val CHANGE_DOWNSCALE = 2

/** The covers a skip can lead to are read this long after the last change, and no more of them than this. */
private const val NEIGHBOUR_LOAD_DELAY_MS = 1_500L
private const val NEIGHBOUR_LOADS = 3

/** Frames a led background waits before it changes on its own. */
private const val ANNOUNCE_FRAMES = 2

/**
 * MetroLoop: T129. The background of the player as the song change sees it: one pane at rest, and the old and the new song's
 * pane while [stage] plays a change. [content] fills its pane and is laid out at full size always.
 */
@Composable
internal fun SongChangePanes(
    stage: SongChangeStage,
    modifier: Modifier = Modifier,
    content: @Composable (pane: Int) -> Unit,
) {
    DisposableEffect(stage) { onDispose { stage.fieldCoordinates = null } }
    // Classic's new pane starts beside the player.
    val slides = stage.change?.look == SongChangeLook.Slide
    Box(modifier.fillMaxSize().then(if (slides) Modifier.clipToBounds() else Modifier).onPlaced { stage.fieldCoordinates = it }) {
        for (pane in 0..1) {
            key(pane) {
                val outgoing = pane == stage.visiblePane
                if (outgoing || stage.change != null) {
                    val fullSize = remember { FullSize() }
                    Box(Modifier.zIndex(if (outgoing) 0f else 1f).changeLayer(stage, pane, fullSize)) { content(pane) }
                }
            }
        }
    }
}

/** Handed from the outer layout to the one inside it, which is always measured after it. */
private class FullSize {
    var value = IntSize.Zero
}

/** The pane's layer. It is small while a change runs, and the effect with it; the content inside never notices. */
private fun Modifier.changeLayer(
    stage: SongChangeStage,
    pane: Int,
    fullSize: FullSize,
): Modifier =
    layout { measurable, constraints ->
        val full = IntSize(constraints.maxWidth, constraints.maxHeight)
        fullSize.value = full
        val small = if (stage.change == null) full else changeLayerSize(full)
        val placeable = measurable.measure(Constraints.fixed(small.width, small.height))
        layout(full.width, full.height) {
            placeable.placeWithLayer(0, 0) {
                transformOrigin = TransformOrigin(0f, 0f)
                scaleX = full.width / small.width.coerceAtLeast(1).toFloat()
                scaleY = full.height / small.height.coerceAtLeast(1).toFloat()
                applyChange(stage.change, incoming = pane != stage.visiblePane, small, full)
            }
        }
    }.layout { measurable, constraints ->
        val full = fullSize.value
        val placeable = measurable.measure(Constraints.fixed(full.width, full.height))
        layout(constraints.maxWidth, constraints.maxHeight) {
            placeable.placeWithLayer(0, 0) {
                transformOrigin = TransformOrigin(0f, 0f)
                scaleX = constraints.maxWidth / full.width.coerceAtLeast(1).toFloat()
                scaleY = constraints.maxHeight / full.height.coerceAtLeast(1).toFloat()
            }
        }
    }

internal fun changeLayerSize(full: IntSize): IntSize =
    IntSize(
        (full.width + CHANGE_DOWNSCALE - 1) / CHANGE_DOWNSCALE,
        (full.height + CHANGE_DOWNSCALE - 1) / CHANGE_DOWNSCALE,
    )

private fun GraphicsLayerScope.applyChange(
    change: StagedChange?,
    incoming: Boolean,
    small: IntSize,
    full: IntSize,
) {
    alpha = 1f
    translationX = 0f
    renderEffect = null
    compositingStrategy = if (change == null) CompositingStrategy.Auto else CompositingStrategy.Offscreen
    if (change == null) return
    val progress = change.progress
    when (val look = change.look) {
        is SongChangeLook.Shader -> {
            renderEffect =
                look.shader.renderEffect(
                    SongChangeFrame(
                        progress = progress,
                        direction = change.direction,
                        role = if (incoming) SONG_CHANGE_NEW_ROLE else SONG_CHANGE_OLD_ROLE,
                        widthPx = small.width.toFloat(),
                        heightPx = small.height.toFloat(),
                        stacked = true,
                        // White text can be anywhere over the background.
                        calmTopPx = 0f,
                    ),
                )
        }

        SongChangeLook.Crossfade -> {
            if (incoming) alpha = progress
        }

        // The old colours stay whole underneath, so the slide never opens a gap onto the bare page.
        SongChangeLook.Slide -> {
            if (incoming) {
                alpha = progress
                translationX = change.direction * (1f - progress) * full.width
            }
        }
    }
}

/** One of the background's two panes, for [FollowSongChange]. */
internal interface FollowingPane<L : Any> {
    /** Nothing but [look] is on this pane, and no fade is under way. */
    fun shows(look: L): Boolean

    suspend fun snapTo(look: L)

    suspend fun fadeTo(look: L)

    suspend fun copyFrom(other: FollowingPane<L>)
}

private class PaneLoad {
    var goal by mutableStateOf<PaneGoal?>(null)
}

/**
 * Keeps the background's two panes on the covers [stage] asks for. The new song's look goes up at once while its pane is
 * still out of sight, and the artwork waits for that before it moves. A look that comes too late, or that changes at rest,
 * fades in. A cover that fails to load ([load] gives null) keeps the colours on screen.
 */
@Composable
internal fun <L : Any> FollowSongChange(
    stage: SongChangeStage,
    panes: List<FollowingPane<L>>,
    fadesOn: Boolean,
    restUrl: () -> String?,
    load: suspend (url: String?) -> L?,
) {
    val currentFadesOn by rememberUpdatedState(fadesOn)
    val currentRestUrl by rememberUpdatedState(restUrl)
    val currentLoad by rememberUpdatedState(load)
    val loads = remember(stage, panes) { List(panes.size) { PaneLoad() } }
    panes.forEachIndexed { index, pane ->
        LaunchedEffect(stage, panes, index) {
            snapshotFlow { stage.goalOf(index) { currentRestUrl() } }
                .distinctUntilChanged()
                .collectLatest { goal ->
                    loads[index].goal = null
                    if (goal == null) return@collectLatest
                    // A new cover can reach the background a moment before its change is announced; that change then takes over.
                    if (stage.led && stage.change == null) repeat(ANNOUNCE_FRAMES) { withFrameNanos { } }
                    // Whatever this pane showed long ago must not come back if the new cover never loads.
                    if (stage.stillHidden(index)) pane.copyFrom(panes[1 - index])
                    val look = currentLoad(goal.url)
                    val hidden = stage.stillHidden(index)
                    if (look != null && !pane.shows(look) && (hidden || !currentFadesOn)) pane.snapTo(look)
                    loads[index].goal = goal
                    if (look != null && !pane.shows(look)) pane.fadeTo(look)
                }
        }
    }
    // The neighbours' colours are worked out while nothing moves, so a skip neither waits for them nor computes during its motion.
    val neighbours = LocalPlayerArtworkPrefetchUrls.current
    val resting = stage.change == null
    LaunchedEffect(neighbours, resting) {
        if (!resting) return@LaunchedEffect
        delay(NEIGHBOUR_LOAD_DELAY_MS)
        neighbours.distinct().take(NEIGHBOUR_LOADS).forEach { currentLoad(it) }
    }
    DisposableEffect(stage, loads) {
        val ready: (String?) -> Boolean = { url -> loads[1 - stage.visiblePane].goal == PaneGoal(url) }
        stage.follow(ready = ready)
        onDispose { stage.unfollow(ready) }
    }
}

/**
 * MetroLoop: T129. Metrolist's blurred artwork background, changing with the artwork. Each pane is Metrolist's own background
 * for one cover; at rest, or with nobody leading the change, that is exactly what is drawn, cross-fade included.
 */
@Composable
internal fun SongChangeBackgroundArtwork(
    stage: SongChangeStage,
    thumbnailUrl: String,
    crossfade: PlayerArtworkCrossfade,
    content: @Composable (String) -> Unit,
) {
    // One step behind a leader, so the old song's pane never shows the new cover in the frame before the change is announced.
    var announcedUrl by remember { mutableStateOf(thumbnailUrl) }
    LaunchedEffect(thumbnailUrl) { announcedUrl = thumbnailUrl }
    val restUrl = if (stage.led) announcedUrl else thumbnailUrl
    // The cover each pane has on screen. The artwork waits for the new one's, or the wave would uncover an empty page.
    val shownUrls = remember { mutableStateListOf<String?>(null, null) }
    DisposableEffect(stage, shownUrls) {
        val ready: (String?) -> Boolean = { url -> url == null || shownUrls[1 - stage.visiblePane] == url }
        stage.follow(ready = ready)
        onDispose { stage.unfollow(ready) }
    }
    SongChangePanes(stage) { pane ->
        DisposableEffect(shownUrls) { onDispose { shownUrls[pane] = null } }
        val onShown = remember(shownUrls) { { shown: String? -> shownUrls[pane] = shown } }
        val change = stage.change
        val url = stage.goalOf(pane) { restUrl }?.url ?: restUrl
        CompositionLocalProvider(LocalArtworkBackdropShown provides onShown) {
            PlayerBackgroundArtwork(
                thumbnailUrl = url,
                artworkCrossfade = if (change == null) crossfade else PlayerArtworkCrossfade(),
                snapTransition = change != null,
                content = content,
            )
        }
    }
}
