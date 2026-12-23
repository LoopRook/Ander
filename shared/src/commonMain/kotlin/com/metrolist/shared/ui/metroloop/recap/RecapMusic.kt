/*
 * MetroLoop (Metrolist fork), GPL-3.0.
 * T136: when the recap's music plays. The sound itself is Metrolist's WrappedSoundtrack.
 */

package com.metrolist.shared.ui.metroloop.recap

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import com.metrolist.shared.generated.resources.Res
import com.metrolist.shared.generated.resources.metroloop_recap_music_failed
import com.metrolist.shared.generated.resources.metroloop_recap_pause_music
import com.metrolist.shared.generated.resources.metroloop_recap_play_music
import com.metrolist.shared.generated.resources.metroloop_recap_play_with_music
import com.metrolist.shared.ui.playback.PlaybackController
import com.metrolist.shared.ui.wrapped.WrappedSoundtrack
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withTimeoutOrNull
import org.jetbrains.compose.resources.stringResource

/** Music that cannot start this soon after the story opened does not start by itself any more: it would come as a surprise. */
private const val START_WITHIN_MS = 10_000L

/** True during a call, and while the phone rings. */
internal expect fun isPhoneBusy(): Boolean

@Stable
internal class RecapMusic(
    private val soundtrack: WrappedSoundtrack,
    private val phoneBusy: () -> Boolean = ::isPhoneBusy,
) {
    /** A failure is told only to someone who asked for the music. */
    private var asked by mutableStateOf(false)

    val playing: Boolean get() = soundtrack.enabled && !soundtrack.paused
    val loading: Boolean get() = playing && soundtrack.loading
    val ready: Boolean get() = soundtrack.enabled || soundtrack.available
    val failed: Boolean get() = asked && soundtrack.failed && !soundtrack.enabled

    /** Starts the music without a tap, as soon as it can play and the story is [inFront]. */
    suspend fun startByItself(
        controller: PlaybackController,
        inFront: () -> Boolean,
    ) {
        val commands = controller.playbackCommandGeneration
        withTimeoutOrNull(START_WITHIN_MS) { snapshotFlow { soundtrack.available && inFront() }.first { it } } ?: return
        // A tap was quicker, or the user played something of their own meanwhile.
        if (soundtrack.enabled || controller.playbackCommandGeneration != commands) return
        soundtrack.toggle(mayStart = { !phoneBusy() })
    }

    /** The button: pause, go on, or start. */
    fun tap() {
        when {
            playing -> {
                soundtrack.pause()
            }

            soundtrack.enabled -> {
                soundtrack.resume()
            }

            else -> {
                asked = true
                soundtrack.toggle()
            }
        }
    }

    /** What the button says now; [opening] is the larger one on the first page. */
    @Composable
    fun label(opening: Boolean): String =
        stringResource(
            when {
                failed -> Res.string.metroloop_recap_music_failed
                playing -> Res.string.metroloop_recap_pause_music
                opening && !soundtrack.enabled -> Res.string.metroloop_recap_play_with_music
                else -> Res.string.metroloop_recap_play_music
            },
        )
}
