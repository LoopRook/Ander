/*
 * MetroLoop (Metrolist fork), GPL-3.0.
 * T80: the screen side of "Done with it": the holder that owns the swipe state and writes the phone's progress, the swipe
 * modifier, the TalkBack action and long-press menu that do the same without a swipe, and the Undo bar. The rules and the
 * 5 second window are in PlayedSwipes.kt.
 */

package com.metrolist.shared.ui.metroloop.home.podcasts

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.metrolist.shared.generated.resources.Res
import com.metrolist.shared.generated.resources.metroloop_played_mark
import com.metrolist.shared.generated.resources.metroloop_played_marked
import com.metrolist.shared.generated.resources.metroloop_played_note
import com.metrolist.shared.generated.resources.metroloop_played_undo
import com.metrolist.shared.state.PlayedProgressWriter
import com.metrolist.shared.ui.metroloop.home.HomeLook
import com.metrolist.shared.ui.metroloop.home.homeFontFamily
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.stringResource
import kotlin.math.abs
import kotlin.time.Clock

/**
 * Owns the swipe state of one page. [progress] is the one queue that writes the phone's progress row and tells the player:
 * marking writes the full length (the phone reads that as finished); Undo gives back the position the episode had when it
 * was marked, read at that moment. Nothing else is stored.
 */
@Stable
class PlayedSwipeHolder(
    private val progress: PlayedProgressWriter?,
) {
    var state by mutableStateOf(PlayedSwipeState())
        private set

    private fun now(): Long = Clock.System.now().toEpochMilliseconds()

    /** The episode was swiped, or chosen from a menu: hide it and mark it played. */
    fun markPlayed(episode: Episode) {
        val length = episode.lengthMs ?: return
        if (!canMarkPlayed(episode)) return
        state = state.expire(now()).markPlayed(episode, now())
        progress?.markPlayed(episode.song, length)
    }

    /** Undo: the old position goes back, the episode shows again. */
    fun undo() {
        val offer = state.undoable(now())
        state = state.undo(now())
        if (offer != null) progress?.undo(offer.episode.song, offer.episode.lengthMs ?: offer.playedPositionMs)
    }

    fun expire() {
        state = state.expire(now())
    }

    /** The ids hidden right now. */
    fun hiddenIds(): Set<String> = state.hidden.keys

    /** [source] without what is hidden. */
    fun apply(source: PodcastHomeState): PodcastHomeState = source.without(hiddenIds())
}

/** The holder for a page, and the sleep that ends each hiding and the Undo offer when their 5 seconds are up. */
@Composable
fun rememberPlayedSwipes(progress: PlayedProgressWriter?): PlayedSwipeHolder {
    val holder = remember(progress) { PlayedSwipeHolder(progress) }
    LaunchedEffect(holder.state) {
        val next = holder.state.nextExpiry() ?: return@LaunchedEffect
        delay((next - Clock.System.now().toEpochMilliseconds()).coerceAtLeast(0L) + 1L)
        holder.expire()
    }
    return holder
}

/**
 * A swipe left or right on this item marks [onPlayed]. The item follows the finger and fades, then flies off when the
 * drag passes [thresholdDp]; a short drag springs back. [resetKey] puts it back at rest when another episode takes its
 * place (the Carry on card). Does nothing when [enabled] is false.
 */
@Composable
fun Modifier.swipeAwayToPlayed(
    enabled: Boolean,
    resetKey: Any?,
    thresholdDp: Float,
    animationsOn: Boolean,
    onPlayed: () -> Unit,
): Modifier {
    if (!enabled) return this
    val offset = remember { Animatable(0f) }
    val scope = rememberCoroutineScope()
    var width by remember { mutableIntStateOf(1) }
    val threshold = with(LocalDensity.current) { thresholdDp.dp.toPx() }
    val latest = rememberUpdatedState(onPlayed)
    LaunchedEffect(resetKey) { offset.snapTo(0f) }
    return this
        .onSizeChanged { width = it.width.coerceAtLeast(1) }
        .graphicsLayer {
            translationX = offset.value
            alpha = 1f - minOf(0.65f, abs(offset.value) / (width * 0.8f))
        }.pointerInput(threshold, animationsOn) {
            detectHorizontalDragGestures(
                onDragEnd = {
                    scope.launch {
                        if (swipeDismisses(offset.value, threshold)) {
                            val away = if (offset.value > 0f) width * 1.2f else -width * 1.2f
                            if (animationsOn) offset.animateTo(away, tween(180)) else offset.snapTo(away)
                            latest.value()
                        } else {
                            if (animationsOn) offset.animateTo(0f, tween(180)) else offset.snapTo(0f)
                        }
                    }
                },
                onDragCancel = { scope.launch { offset.animateTo(0f, if (animationsOn) tween(180) else snap()) } },
                onHorizontalDrag = { change, delta ->
                    change.consume()
                    scope.launch { offset.snapTo(offset.value + delta) }
                },
            )
        }
}

/** TalkBack and switch access get "Mark as played" as an action, because a swipe is hard for them. */
@Composable
fun Modifier.markPlayedAction(
    enabled: Boolean,
    onPlayed: () -> Unit,
): Modifier {
    if (!enabled) return this
    val label = stringResource(Res.string.metroloop_played_mark)
    return semantics {
        customActions =
            listOf(
                CustomAccessibilityAction(label) {
                    onPlayed()
                    true
                },
            )
    }
}

/** The small menu a long press opens on an item that scrolls sideways, so a swipe never fights the scroll. */
@Composable
fun MarkPlayedMenu(
    expanded: Boolean,
    onDismiss: () -> Unit,
    onPlayed: () -> Unit,
) {
    DropdownMenu(expanded = expanded, onDismissRequest = onDismiss) {
        DropdownMenuItem(
            text = { Text(stringResource(Res.string.metroloop_played_mark)) },
            onClick = {
                onDismiss()
                onPlayed()
            },
        )
    }
}

/** How the Undo bar looks in one style. */
class UndoBarLook(
    val container: Color,
    val content: Color,
    val buttonContainer: Color,
    val buttonContent: Color,
    val radius: Dp,
)

/**
 * The Undo bar in the page's own colours: the page's ink as the bar and its background as the lettering, turned the other
 * way round for the button. Both pairs are the page's own text on its own page, so they stay readable in every theme.
 */
fun undoBarLookFor(
    look: HomeLook,
    radius: Dp,
): UndoBarLook = UndoBarLook(look.ink, look.background, look.background, look.ink, radius)

/**
 * The Undo bar: one line, a note under it and the Undo button, for the 5 seconds the offer lasts. The page puts it in
 * the bottom of its box and keeps it [bottomInset] (the mini player and bottom bar) plus 10 dp up, so it never overlaps
 * them. Nothing is drawn when there is no offer.
 */
@Composable
fun PlayedUndoBar(
    holder: PlayedSwipeHolder,
    look: UndoBarLook,
    bottomInset: Dp,
    modifier: Modifier = Modifier,
) {
    if (holder.state.offer == null) return
    Box(
        modifier
            .fillMaxWidth()
            .padding(start = 14.dp, end = 14.dp, bottom = bottomInset + UNDO_GAP)
            .semantics { liveRegion = LiveRegionMode.Polite },
        contentAlignment = Alignment.BottomCenter,
    ) {
        Row(
            Modifier
                .widthIn(max = 480.dp)
                .fillMaxWidth()
                .clip(RoundedCornerShape(look.radius))
                .background(look.container)
                .padding(start = 18.dp, top = 8.dp, bottom = 8.dp, end = 8.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f)) {
                Text(
                    text = stringResource(Res.string.metroloop_played_marked),
                    color = look.content,
                    fontFamily = homeFontFamily(),
                    fontWeight = FontWeight.Bold,
                    fontSize = 14.sp,
                )
                Text(
                    text = stringResource(Res.string.metroloop_played_note),
                    color = look.content.copy(alpha = 0.78f),
                    fontFamily = homeFontFamily(),
                    fontSize = 12.sp,
                )
            }
            Box(
                Modifier
                    .heightIn(min = 48.dp)
                    .clip(RoundedCornerShape(look.radius))
                    .background(look.buttonContainer)
                    .clickable(role = Role.Button, onClick = holder::undo)
                    .padding(horizontal = 18.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = stringResource(Res.string.metroloop_played_undo),
                    color = look.buttonContent,
                    fontFamily = homeFontFamily(),
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = 14.sp,
                )
            }
        }
    }
}

/** The clear space between the Undo bar and the mini player or bottom bar under it. */
private val UNDO_GAP = 10.dp
