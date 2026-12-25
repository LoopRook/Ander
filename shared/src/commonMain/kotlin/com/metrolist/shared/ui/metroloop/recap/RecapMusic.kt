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
import com.metrolist.shared.model.SongItem
import com.metrolist.shared.ui.playback.PlaybackController
import com.metrolist.shared.ui.wrapped.SoundtrackBlend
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
    private val controller: PlaybackController,
    blend: SoundtrackBlend = RecapBlend(),
    private val phoneBusy: () -> Boolean = ::isPhoneBusy,
) : RecapMenuStory {
    /** A failure is told only to someone who asked for the music. */
    private var asked by mutableStateOf(false)

    /** A picture was handed to the share sheet; what follows is a short trip and not the end of the story. */
    private var sharing = false
    private var goOn: Trip? = null

    /** T143: the playing song's menu is open; the music holds its place until it closes. */
    var menuOpen by mutableStateOf(false)
        private set

    /** The user left the story from the menu. It may show for a moment more, and stands still then. */
    private var left by mutableStateOf(false)

    /** The menu opened the phone's share sheet, and whether the menu was closed meanwhile. */
    private var menuShares = false
    private var menuClosedAway = false

    /** The commands the user's own player had been given when the story was left. */
    private class Trip(
        val commands: Long,
    )

    init {
        soundtrack.anySongFirst = true
        // T139: every page can have a song of its own.
        soundtrack.songLimit = RecapChapter.entries.size
        soundtrack.queueMayGrow = true
        soundtrack.keepsPlaces = true
        soundtrack.blend = blend
        soundtrack.onLeave = ::leave
    }

    val playing: Boolean get() = soundtrack.enabled && !soundtrack.paused
    val loading: Boolean get() = playing && soundtrack.loading
    val ready: Boolean get() = soundtrack.enabled || soundtrack.available

    /** T143: the song that is heard, or that its open menu holds; null while the music is off. */
    val song: SongItem? get() = soundtrack.playingSong.takeIf { playing || menuOpen }

    /** The pages wait under the menu, and while the user goes somewhere from it. */
    val storyWaits: Boolean get() = menuOpen || left
    val failed: Boolean get() = asked && soundtrack.gaveUp && !soundtrack.enabled

    /** Starts the music without a tap, as soon as it can play and the story is [inFront]. */
    suspend fun startByItself(inFront: () -> Boolean) {
        val commands = controller.playbackCommandGeneration
        withTimeoutOrNull(START_WITHIN_MS) { snapshotFlow { soundtrack.available && inFront() }.first { it } } ?: return
        // A tap was quicker, or the user played something of their own meanwhile.
        if (soundtrack.enabled || controller.playbackCommandGeneration != commands) return
        soundtrack.toggle(mayStart = { !phoneBusy() })
    }

    /** Runs [share], which opens the share sheet. The app chosen there covers the story, which stops the music otherwise. */
    suspend fun whileSharing(share: suspend () -> Boolean): Boolean {
        sharing = true
        var opened = false
        try {
            opened = share()
        } finally {
            sharing = opened
        }
        return opened
    }

    /** T143: the playing song's menu opens. */
    fun openMenu() {
        if (!playing) return
        soundtrack.pause()
        menuOpen = true
    }

    override fun menuClosed(goOn: Boolean) {
        when {
            !menuOpen -> {
                Unit
            }

            !goOn -> {
                menuOpen = false
                left = true
                // As whenever the story is left: the user's own music goes on, unless they just chose something else.
                soundtrack.stop()
            }

            // Under the share sheet everything waits until the user is back.
            menuShares -> {
                menuClosedAway = true
            }

            else -> {
                goOnAfterMenu()
            }
        }
    }

    private fun goOnAfterMenu() {
        menuOpen = false
        if (!phoneBusy() && soundtrack.undisturbed()) soundtrack.resume()
    }

    override fun addToQueue(add: () -> Unit) = soundtrack.addToQueue(add)

    override fun shareSheetOpened() {
        menuShares = menuOpen
    }

    /** The story is not on the screen any more. On the way to share, the music holds its place and its songs. */
    private fun leave() {
        if (menuShares) return
        val wasOn = sharing && playing
        if (sharing) soundtrack.pause() else soundtrack.stop()
        goOn = if (wasOn) Trip(controller.playbackCommandGeneration) else null
    }

    /** The story is in front again. The music goes on when it played before, unless the user played something meanwhile. */
    fun back() {
        val trip = goOn
        goOn = null
        sharing = false
        left = false
        menuShares = false
        if (menuClosedAway) {
            menuClosedAway = false
            goOnAfterMenu()
        }
        if (trip == null || phoneBusy() || controller.playbackCommandGeneration != trip.commands) return
        // Another app may have ended the music, for example with a video of its own.
        if (soundtrack.enabled) soundtrack.resume() else soundtrack.toggle(mayStart = { !phoneBusy() })
    }

    /** The button: pause, go on, or start. */
    fun tap() {
        when {
            playing -> {
                soundtrack.pause()
            }

            // During a call the music waits, however it is asked.
            phoneBusy() -> {
                Unit
            }

            soundtrack.enabled -> {
                soundtrack.resume()
            }

            else -> {
                asked = true
                soundtrack.toggle(mayStart = { !phoneBusy() })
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
