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
import com.metrolist.shared.generated.resources.metroloop_recap_share_failed
import com.metrolist.shared.generated.resources.pause
import com.metrolist.shared.generated.resources.play
import com.metrolist.shared.model.SongItem
import com.metrolist.shared.ui.playback.PlaybackController
import com.metrolist.shared.ui.wrapped.SoundtrackBlend
import com.metrolist.shared.ui.wrapped.WrappedSoundtrack
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import org.jetbrains.compose.resources.stringResource

/** Music that cannot start this soon after the story opened does not start by itself any more: it would come as a surprise. */
private const val START_WITHIN_MS = 10_000L

/** T148: the pages wait no longer than this for a song, and hardly at all for music that is not allowed to play now. */
private const val PAGES_WAIT_MS = 8_000L
private const val ALLOWED_WITHIN_MS = 1_000L

/** True during a call, and while the phone rings. */
internal expect fun isPhoneBusy(): Boolean

/** T148: whether a screen reader (TalkBack) is on; the pages then turn only by hand. */
@Composable
internal expect fun isScreenReaderOn(): Boolean

@Stable
internal class RecapMusic(
    private val soundtrack: WrappedSoundtrack,
    private val controller: PlaybackController,
    blend: SoundtrackBlend = RecapBlend(),
    private val kept: RecapSound = RecapSound(),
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

    /** T148: the music played when the menu opened; paused music stays paused after it. */
    private var menuPaused = false

    /** T148: the music is on its way, and the pages wait for it. */
    private var awaited by mutableStateOf(false)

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
        // T148
        soundtrack.places = kept.places
        soundtrack.restsAtEnd = true
        soundtrack.mayWake = { !phoneBusy() }
    }

    val playing: Boolean get() = soundtrack.enabled && !soundtrack.paused
    val loading: Boolean get() = playing && soundtrack.loading
    val ready: Boolean get() = soundtrack.enabled || soundtrack.available

    /** T143: the song that is heard, or that is paused; null while the music is off. */
    val song: SongItem? get() = soundtrack.playingSong

    /** T148: whether the line says that the song is paused; under its menu it says what it said before. */
    val showsPaused: Boolean get() = !playing && !(menuOpen && menuPaused)

    /** The pages wait under the menu, while the user goes somewhere from it, and until the music is there. */
    val storyWaits: Boolean get() = menuOpen || left || awaited
    val failed: Boolean get() = asked && soundtrack.gaveUp && !soundtrack.enabled

    /** Starts the music without a tap, as soon as it can play and the story is [inFront]. */
    suspend fun startByItself(inFront: () -> Boolean) {
        awaited = true
        try {
            coroutineScope {
                var tried by mutableStateOf(false)
                val wait =
                    launch {
                        untilHeard(inFront) { tried }
                        awaited = false
                    }
                start(inFront)
                tried = true
                if (!soundtrack.enabled) wait.cancel()
            }
        } finally {
            awaited = false
        }
    }

    /** T148: returns once a song sounds, or none will, or it takes too long. */
    private suspend fun untilHeard(
        inFront: () -> Boolean,
        tried: () -> Boolean,
    ) {
        snapshotFlow { inFront() }.first { it }
        withTimeoutOrNull(PAGES_WAIT_MS) {
            val allowed = withTimeoutOrNull(ALLOWED_WITHIN_MS) { snapshotFlow { soundtrack.available }.first { it } } != null
            if (allowed) {
                snapshotFlow {
                    soundtrack.playingSong != null || (tried() && (!soundtrack.enabled || soundtrack.paused))
                }.first { it }
            }
        }
    }

    private suspend fun start(inFront: () -> Boolean) {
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
        if (song == null) return
        menuPaused = playing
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
                goAway(menuPaused)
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
        if (menuPaused && !phoneBusy() && soundtrack.undisturbed()) soundtrack.resume()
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

    /** T148: the user is back from where they went from the story. */
    suspend fun comeBack(inFront: () -> Boolean) {
        val commands = kept.away ?: return
        // Once only: when the app is left before the music is there, that ends it as usual.
        kept.away = null
        // As after a share: not over what the user played meanwhile.
        if (!phoneBusy() && controller.playbackCommandGeneration == commands) startByItself(inFront)
    }

    /** T148: the story starts over from its first page, with its music, also when that was paused or had ended. */
    suspend fun startOver(inFront: () -> Boolean) {
        if (!phoneBusy()) asked = true
        kept.places.clear()
        when {
            // During a call it only gets the first song ready, and the story runs without music.
            soundtrack.enabled -> {
                soundtrack.startOver()
            }

            !phoneBusy() -> {
                // The page turns a moment later; the music already belongs to the first one.
                soundtrack.selectChapter(0, false)
                startByItself(inFront)
            }
        }
    }

    /** T148: the user goes somewhere from the story. */
    fun leaveFor() = goAway(playing)

    private fun goAway(wasOn: Boolean) {
        val goesOn = wasOn && soundtrack.enabled
        left = true
        // As whenever the story is left: the user's own music goes on, unless they just chose something else.
        soundtrack.stop()
        kept.away = if (goesOn) controller.playbackCommandGeneration else null
    }

    /** T148: the story is about to say which page comes next; [early] when that page comes by itself, a moment later. */
    fun turns(early: Boolean) {
        soundtrack.turnsEarly = early
    }

    /** T148: the story's music plays [lead]. */
    fun plays(lead: SongItem): Boolean = playing && isOn(lead)

    /** A song that gives way to the next page's is still on while it is the louder one. */
    private fun isOn(lead: SongItem): Boolean = soundtrack.pageSong?.id == lead.id || soundtrack.playingSong?.id == lead.id

    /** T148: [lead]'s own button pauses the story's music or lets it go on; false when that music is not playing [lead]. */
    fun tapLead(lead: SongItem): Boolean {
        if (!isOn(lead)) return false
        tap()
        return true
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

    /** T148: the same in one word, for where [label] does not fit. */
    @Composable
    fun shortLabel(): String =
        stringResource(
            when {
                failed -> Res.string.metroloop_recap_share_failed
                playing -> Res.string.pause
                else -> Res.string.play
            },
        )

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
