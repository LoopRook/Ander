/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.metrolist.shared.ui.player

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.dp
import com.metrolist.shared.generated.resources.Res
import com.metrolist.shared.generated.resources.cd_playback_position
import com.metrolist.shared.generated.resources.live
import com.metrolist.shared.generated.resources.playback_position_time
import com.metrolist.shared.playback.PendingSeekPosition
import com.metrolist.shared.playback.automix.NoPlannedMixWindow // MetroLoop: H10
import com.metrolist.shared.playback.interpolatePlaybackPosition
import com.metrolist.shared.settings.ProgressBarStyle // MetroLoop: H10 MetroLoop progress style
import com.metrolist.shared.ui.components.LiveBadge
import com.metrolist.shared.ui.components.sliders.MetroProgressTransitionState
import com.metrolist.shared.ui.components.sliders.PlaybackProgressSlider
import com.metrolist.shared.ui.components.sliders.collectPlaybackDisplayState
import com.metrolist.shared.ui.components.sliders.progressAtPixel
import com.metrolist.shared.ui.components.sliders.progressStepDelayMs
import com.metrolist.shared.ui.components.sliders.rememberPendingSeekPosition
import com.metrolist.shared.ui.haptics.HapticEvent
import com.metrolist.shared.ui.haptics.rememberMetrolistHaptics
import com.metrolist.shared.ui.metroloop.rememberResolvedStyle // MetroLoop: H10
import com.metrolist.shared.ui.metroloop.slider.metroLoopMixWindowFractions // MetroLoop: H10
import com.metrolist.shared.utils.Logger
import com.metrolist.shared.utils.formatDuration
import com.metrolist.shared.viewmodels.PlayerViewModel
import kotlin.math.abs
import kotlin.time.TimeSource
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withTimeoutOrNull
import org.jetbrains.compose.resources.stringResource

@Composable
internal fun PlayerProgressSlider(
    viewModel: PlayerViewModel,
    duration: Long,
    isPlaying: Boolean,
    textBackgroundColor: Color,
    canSeek: Boolean,
    isCasting: Boolean,
    songId: String? = null,
    showTimers: Boolean = true,
    timerTextStyle: TextStyle = MaterialTheme.typography.labelMedium,
    isLive: Boolean = false,
    progressColor: Color? = null, // MetroLoop: H8 the portrait MetroLoop player's light seek bar
    betweenTimes: (@Composable () -> Unit)? = null, // MetroLoop: T134 gets the room the two times leave
) {
    val active = LocalPlayerContentActive.current
    val positionActive = LocalPlayerPositionActive.current
    var trackWidthPx by remember { mutableIntStateOf(0) }
    val progressWidthPx = trackWidthPx
    val sampledPositionState = key(songId) { viewModel.currentPosition.collectWhilePlayerActive(positionActive) }
    val playbackSpeed by viewModel.playbackSpeed.collectWhilePlayerActive(positionActive)
    val interpolationSpeed = if (isCasting) 1f else playbackSpeed
    val isPlaybackLoading by viewModel.isPlaybackLoading.collectWhilePlayerActive(positionActive)
    val isProgressAnimating = active && isPlaying && !isPlaybackLoading && !isLive
    val latestSpeed by rememberUpdatedState(interpolationSpeed)
    val latestDuration by rememberUpdatedState(duration)
    val stepDelayMs = progressStepDelayMs(duration, progressWidthPx, interpolationSpeed)
    val displayedPositionState =
        produceState(
            viewModel.currentPosition.value,
            songId,
            positionActive,
            duration,
            interpolationSpeed,
            isProgressAnimating,
            stepDelayMs,
        ) {
            value = viewModel.currentPosition.value
            if (!positionActive) return@produceState
            if (isProgressAnimating) {
                var sampledPosition = viewModel.currentPosition.value
                var sampleMark = TimeSource.Monotonic.markNow()
                while (true) {
                    val newSample = viewModel.currentPosition.value
                    if (newSample != sampledPosition) {
                        sampledPosition = newSample
                        sampleMark = TimeSource.Monotonic.markNow()
                    }
                    value =
                        interpolatePlaybackPosition(
                            sampledPositionMs = sampledPosition,
                            elapsedRealtimeMs = sampleMark.elapsedNow().inWholeMilliseconds,
                            playbackSpeed = latestSpeed,
                            durationMs = latestDuration,
                        )
                    if (stepDelayMs <= 50L) {
                        delay(stepDelayMs)
                    } else {
                        withTimeoutOrNull(stepDelayMs) {
                            viewModel.currentPosition.first { it != sampledPosition && abs(it - value) >= 1_000L }
                        }
                    }
                }
            } else {
                viewModel.currentPosition.collect { value = it }
            }
        }
    // Read the rendered clock when the slider requests it, including the frame that acknowledges a seek.
    val progress = {
        if (isLive) {
            1f
        } else if (duration > 0L) {
            progressAtPixel(displayedPositionState.value.toFloat() / duration, progressWidthPx)
        } else {
            0f
        }
    }
    val currentSecondState =
        key(songId) {
            viewModel.currentPosition.collectPlaybackDisplayState(positionActive) { it.coerceAtLeast(0L) / 1_000L }
        }
    val bufferedProgressState =
        viewModel.bufferedProgress.collectPlaybackDisplayState(positionActive) {
            progressAtPixel(it, progressWidthPx)
        }
    val sliderValueState = remember(songId, duration, isLive) { mutableFloatStateOf(0f) }
    val isDraggingSliderState = remember(songId, duration, isLive) { mutableStateOf(false) }
    var pendingSeek by rememberPendingSeekPosition(
        songId = songId,
        durationMs = duration,
        enabled = canSeek && !isLive && duration > 0L,
        position = { sampledPositionState.value },
        renderedPosition = { displayedPositionState.value },
    )
    val hapticManager = rememberMetrolistHaptics()
    val durationText = remember(duration) { formatDuration(duration) }
    val positionLabel = stringResource(Res.string.cd_playback_position)
    val liveLabel = stringResource(Res.string.live)
    val timeTemplate =
        stringResource(Res.string.playback_position_time, ELAPSED_TIME_TOKEN, END_TIME_TOKEN)

    val metroTransitionState = remember { MetroProgressTransitionState() }
    val occurrenceId by viewModel.currentTrackOccurrenceId.collectWhilePlayerActive(positionActive)
    key(songId, isLive) {
        // MetroLoop: H10 forward the opt-in MetroLoop bar; Metrolist styles and the stock path stay unchanged.
        // SQUIGGLY draws the squiggly bar, LINEAR the glowing bar, both with the mix marker (T20), anything else stays Metrolist's.
        val metroLoopProgress = rememberResolvedStyle().progress
        val metroLoopSquiggly = metroLoopProgress == ProgressBarStyle.SQUIGGLY
        val metroLoopLinear = metroLoopProgress == ProgressBarStyle.LINEAR_GLOW
        val mixWindow = if (metroLoopLinear || metroLoopSquiggly) rememberMetroLoopMixWindow(songId, duration) else null
        PlaybackProgressSlider(
            songId = occurrenceId,
            metroTransitionState = metroTransitionState,
            modifier =
                Modifier
                    .onSizeChanged { trackWidthPx = it.width }
                    .semantics {
                        contentDescription = positionLabel
                        val displayedSecond =
                            when {
                                isDraggingSliderState.value -> (sliderValueState.floatValue.toDouble() * duration).toLong() / 1_000L
                                pendingSeek != null -> pendingSeek!!.targetMs / 1_000L
                                else -> currentSecondState.value
                            }
                        val elapsed = formatDuration(displayedSecond * 1_000L)
                        stateDescription =
                            timeTemplate
                                .replace(ELAPSED_TIME_TOKEN, elapsed)
                                .replace(END_TIME_TOKEN, if (isLive) liveLabel else durationText)
                    },
            // Only seed in composition; subsequent samples update SliderState through the provider.
            value = if (isLive) 1f else remember { progress() },
            valueProvider = {
                if (isLive) {
                    1f
                } else if (isDraggingSliderState.value) {
                    sliderValueState.floatValue
                } else {
                    pendingSeek?.let { it.targetMs.toFloat() / duration } ?: progress()
                }
            },
            onValueChange = { newValue ->
                if (canSeek && !isLive && duration > 0L) {
                    pendingSeek = null
                    isDraggingSliderState.value = true
                    sliderValueState.floatValue = newValue
                }
            },
            onValueChangeFinished = {
                if (isDraggingSliderState.value && canSeek && !isLive && duration > 0L) {
                    val value = sliderValueState.floatValue
                    Logger.d("Haptics", "Trigger PlayerScreen slider release value=$value")
                    hapticManager.perform(HapticEvent.CONFIRM)
                    val seek =
                        PendingSeekPosition(
                            targetMs = (value.coerceIn(0f, 1f).toDouble() * duration).toLong(),
                            previousPositionMs = viewModel.currentPosition.value,
                        )
                    if (viewModel.seekTo(value, duration, songId)) pendingSeek = seek
                }
                isDraggingSliderState.value = false
            },
            enabled = canSeek && !isLive && duration > 0L,
            showThumb = true,
            isPlaying = isPlaying && !isPlaybackLoading,
            bufferedFractionProvider = { if (isLive) 1f else bufferedProgressState.value },
            animate = active,
            metroLoopSquiggly = metroLoopSquiggly, // MetroLoop: H10
            metroLoopLinear = metroLoopLinear, // MetroLoop: H10
            mixWindow = mixWindow, // MetroLoop: H10
            colors =
                if (isLive) {
                    val activeColor = progressColor ?: MaterialTheme.colorScheme.primary // MetroLoop: H8
                    val inactiveColor = activeColor.copy(alpha = 0.24f)
                    SliderDefaults.colors(
                        thumbColor = activeColor,
                        activeTrackColor = activeColor,
                        inactiveTrackColor = inactiveColor,
                        disabledThumbColor = activeColor,
                        disabledActiveTrackColor = activeColor,
                        disabledInactiveTrackColor = inactiveColor,
                    )
                } else {
                    val activeColor = progressColor ?: MaterialTheme.colorScheme.primary // MetroLoop: H8
                    val inactive = activeColor.copy(alpha = activeColor.alpha * (77f / 255f))
                    SliderDefaults.colors(
                        thumbColor = activeColor,
                        activeTrackColor = activeColor,
                        inactiveTrackColor = inactive,
                        disabledThumbColor = activeColor,
                        disabledActiveTrackColor = activeColor,
                        disabledInactiveTrackColor = inactive,
                    )
                },
        )
    }

    if (showTimers) {
        PlayerProgressTimers(
            isLive = isLive,
            duration = duration,
            durationText = durationText,
            isDragging = { isDraggingSliderState.value },
            sliderValue = { sliderValueState.floatValue },
            pendingSeek = { pendingSeek },
            currentSecond = { currentSecondState.value },
            timerTextStyle = timerTextStyle,
            textBackgroundColor = textBackgroundColor,
            betweenTimes = betweenTimes, // MetroLoop: T134
        )
    }
}

private const val ELAPSED_TIME_TOKEN = "\u0001ELAPSED\u0001"
private const val END_TIME_TOKEN = "\u0001END\u0001"

@Composable
private fun PlayerProgressTimers(
    isLive: Boolean,
    duration: Long,
    durationText: String,
    isDragging: () -> Boolean,
    sliderValue: () -> Float,
    pendingSeek: () -> PendingSeekPosition?,
    currentSecond: () -> Long,
    timerTextStyle: TextStyle,
    textBackgroundColor: Color,
    betweenTimes: (@Composable () -> Unit)?, // MetroLoop: T134
) {
    val displayedSecond =
        when {
            isDragging() -> (sliderValue().toDouble() * duration).toLong() / 1_000L
            pendingSeek() != null -> pendingSeek()!!.targetMs / 1_000L
            else -> currentSecond()
        }
    val elapsedText = remember(displayedSecond) { formatDuration(displayedSecond * 1_000L) }
    Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp),
        horizontalArrangement = Arrangement.Absolute.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (isLive) {
            LiveBadge()
            betweenTimes?.let { Box(Modifier.weight(1f).padding(horizontal = 8.dp)) { it() } } // MetroLoop: T134
            Text(
                text = elapsedText,
                style = timerTextStyle,
                color = textBackgroundColor.copy(alpha = 0.75f),
            )
        } else {
            Text(
                text = elapsedText,
                style = timerTextStyle,
                color = textBackgroundColor.copy(alpha = 0.75f),
            )
            betweenTimes?.let { Box(Modifier.weight(1f).padding(horizontal = 8.dp)) { it() } } // MetroLoop: T134
            Text(
                text = durationText,
                style = timerTextStyle,
                color = textBackgroundColor.copy(alpha = 0.75f),
            )
        }
    }
}

// MetroLoop: H10 the planned mix window as 0..1 fractions of the current song; stale windows of another song give null.
@Composable
private fun rememberMetroLoopMixWindow(
    songId: String?,
    duration: Long,
): ClosedFloatingPointRange<Float>? {
    // No platform in this composition means no marker, not a crash.
    val source = LocalPlayerPlatformOrNull.current?.plannedMixWindow ?: NoPlannedMixWindow
    val window by source.collectWhilePlayerActive()
    return remember(window, songId, duration) { metroLoopMixWindowFractions(window, songId, duration) }
}
