/*
 * MetroLoop (Metrolist fork), GPL-3.0.
 * T88: the web's session. The decisions of "Go somewhere new" with sound, pure and shared by Mural and Slate: what a tap
 * does, when a sample that arrives may play, what the middle does, when a clip ends, the trail, and what the card and the
 * line round the middle show. The two home styles only draw [WebSession.state] and [WebSession.view] and send taps.
 *
 * Everything here runs on the main thread. Nothing here logs, and nothing reads the clock: waiting is a coroutine delay.
 */

package com.metrolist.shared.ui.metroloop.home.sound

import com.metrolist.shared.model.ArtistItem
import com.metrolist.shared.model.SongItem
import com.metrolist.shared.ui.metroloop.home.picks.Sample
import com.metrolist.shared.ui.metroloop.home.picks.resampled
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/** A clip ends when less than this share of the web is in view. */
const val WEB_CLIP_VIEW_FRACTION = 0.25f

/** What the session needs from the app. The routes set it while Home is shown. */
interface WebSessionHost {
    /** The clip player, or null while there is none. */
    val sound: WebSound?

    /** The middle was tapped during a Full song: pause the song, or play it again if it is paused. */
    fun toggleFullSongPause()

    /** 0..1 of the Full song played, read while drawing; 0 when none plays. */
    fun fullSongProgress(): Float

    /** Whether the owner's player plays now (a Full song that is paused reads false). */
    val playing: StateFlow<Boolean>
}

/** What the last outer tap is waiting for: that artist's sample. A later tap replaces it. */
data class PendingTap(
    val artistId: String,
    val seq: Long,
)

/** The session's memory. [pending] is null when no tap is waiting for a sample. */
data class WebSessionState(
    val trail: WebTrail = WebTrail(),
    val pending: PendingTap? = null,
    /** The artist in the middle and its sample, as the picks last said. */
    val centre: ArtistItem? = null,
    val sample: Sample? = null,
    /** The ids of the owner's liked songs, as last told. */
    val likedIds: Set<String> = emptySet(),
)

/** What the middle cover is doing, for the line round it and for TalkBack. */
enum class MiddleState { QUIET, LOADING, CLIP, FULL_PLAYING, FULL_PAUSED }

/** What the line round the middle cover draws: nothing, a faint start while loading, the clip's progress, or the song's. */
enum class LineKind { NONE, FAINT, CLIP, FULL }

/** What the card, the middle and the line show now. Built by [webCardView]. */
data class WebCardView(
    /** False while a tap waits for its web: the card is calm and empty, with no title and no Full song. */
    val hasCard: Boolean,
    val artistId: String?,
    val artistName: String?,
    val songTitle: String?,
    val liked: Boolean,
    val middle: MiddleState,
    val line: LineKind,
    /** A Full song plays for the artist in the middle: the button says so and the state is shown. */
    val fullSongOn: Boolean,
    /** That Full song is paused (headset, notification, the middle): the card's words and labels say paused. */
    val fullSongPaused: Boolean,
    /**
     * The artist in the middle has no song to play: the card keeps the artist and says so, with no heart, no Full song and
     * no clip. Both styles draw this one state.
     */
    val noSample: Boolean,
    /** A clip plays or loads for the artist in the middle. */
    val clipOn: Boolean,
    val clipsAllowed: Boolean,
)

/**
 * What the card and the line show for [centre] and its [sample], [sound] as the player says, a tap [pending] and whether
 * the song is [liked]. [fullSongPlaying] is whether the owner's player plays (it is the Full song while one is on).
 */
fun webCardView(
    centre: ArtistItem?,
    sample: Sample?,
    sound: WebSoundState,
    pending: PendingTap?,
    liked: Boolean,
    fullSongPlaying: Boolean,
): WebCardView {
    val waiting = pending != null && pending.artistId != centre?.id
    val mine = centre != null && sound.artistId == centre.id && !waiting
    val fullOn = mine && sound.phase == ClipPhase.FULL_SONG
    val clipLoading = mine && sound.phase == ClipPhase.LOADING
    val clipPlaying = mine && sound.phase == ClipPhase.PLAYING
    val middle =
        when {
            fullOn -> if (fullSongPlaying) MiddleState.FULL_PLAYING else MiddleState.FULL_PAUSED
            clipPlaying -> MiddleState.CLIP
            clipLoading -> MiddleState.LOADING
            else -> MiddleState.QUIET
        }
    val line =
        when {
            fullOn -> LineKind.FULL
            clipPlaying -> LineKind.CLIP
            clipLoading -> LineKind.FAINT
            else -> LineKind.NONE
        }
    return WebCardView(
        hasCard = centre != null && !waiting,
        artistId = centre?.id,
        artistName = centre?.title,
        songTitle = sample?.song?.title?.takeIf { !waiting },
        liked = liked && !waiting,
        middle = middle,
        line = line,
        fullSongOn = fullOn,
        fullSongPaused = fullOn && !fullSongPlaying,
        noSample = centre != null && sample == null && !waiting,
        clipOn = clipLoading || clipPlaying,
        clipsAllowed = sound.clipsAllowed,
    )
}

class WebSession(
    private val scope: CoroutineScope,
    private val host: () -> WebSessionHost?,
    /** The Clip length setting in seconds, read at each tap so a change needs no new request. */
    private val sampleSeconds: () -> Int = { CLIP_SECONDS_DEFAULT },
    /** The same heart as the player's: true when the song is now liked. */
    private val toggleLike: (SongItem) -> Boolean,
    /** How long a tap waits for its artist's sample. */
    private val waitMs: Long = CLIP_LOAD_TIMEOUT_MS,
) {
    private val _state = MutableStateFlow(WebSessionState())
    val state: StateFlow<WebSessionState> = _state.asStateFlow()

    private val _resync = MutableStateFlow(0)

    /**
     * Counts the times Home came back (player closed, screen unlocked, app in front). A style that sees it change sends the
     * web's real fraction in view again with [onViewFraction], even if its own last value did not change.
     */
    val resync: StateFlow<Int> = _resync.asStateFlow()

    private var seq = 0L
    private var timer: Job? = null
    private var inView = false
    private var warmedThisView = false

    /** Which song each trail artist was last shown with, so a like can put a ring on the right artist. */
    private val songOf = HashMap<String, String>()

    private val sound: WebSound? get() = host()?.sound

    /** What to draw now; [sound] and [fullSongPlaying] come from the player. */
    fun view(
        sound: WebSoundState,
        fullSongPlaying: Boolean,
    ): WebCardView {
        val s = _state.value
        val liked =
            s.sample
                ?.song
                ?.id
                ?.let { it in s.likedIds } == true
        return webCardView(s.centre, s.sample, sound, s.pending, liked, fullSongPlaying)
    }

    /** The picks say which artist is in the middle and which sample it has. Call at every change of either. */
    fun onWeb(
        centre: ArtistItem?,
        sample: Sample?,
    ) {
        val before = _state.value
        ClipMiddle.middleArtistId = centre?.id
        if (centre == null) {
            _state.value = before.copy(centre = null, sample = null)
            if (before.pending == null) stopClipOfAnotherArtist()
            return
        }
        if (sample != null) songOf[centre.id] = sample.song.id
        val liked = sample?.song?.id?.let { it in before.likedIds } == true
        var trail = before.trail.visit(TrailArtist(centre.id, centre.title, centre.thumbnail, liked))
        if (sample != null) trail = trail.withLiked(centre.id, liked)
        _state.value = before.copy(trail = trail, centre = centre, sample = sample)
        val pending = before.pending
        var replaced = false
        if (pending != null && pending.artistId == centre.id) {
            // The tapped artist's web has arrived, with its sample or without one (picks answers both at once): the wait ends.
            finishPending()
            val s = sound
            if (sample != null && inView && s != null && s.state.value.clipsAllowed) {
                // That tap, and only that tap, plays it. Out of view nothing starts.
                s.play(centre.id, resampled(sample, sampleSeconds()))
                replaced = true
            }
        }
        // A clip for another artist ends unless the one just started replaced it, or a later tap is still waiting and will.
        if (!replaced && _state.value.pending == null) stopClipOfAnotherArtist()
        warmUpIfNeeded()
    }

    /** An outer cover, or an artist on the trail, was tapped. The caller moves the web. */
    fun onOuterTap(artist: ArtistItem) {
        AnderClipLog.webMove("tapped")
        val s = sound
        if (s == null || !s.state.value.clipsAllowed || !inView) {
            finishPending()
            return
        }
        seq++
        val mine = seq
        val pending = PendingTap(artist.id, mine)
        timer?.cancel()
        timer =
            scope.launch {
                delay(waitMs)
                onPendingTimeout(mine)
            }
        _state.value = _state.value.copy(pending = pending)
    }

    /** The web's move for [artistId] has finished. A move that did not happen stops its tap waiting. */
    fun onMoveFinished(
        artistId: String,
        moved: Boolean,
    ) {
        if (moved) return
        if (_state.value.pending?.artistId != artistId) return
        finishPending()
        stopClipOfAnotherArtist()
    }

    /**
     * The middle was tapped: pauses or replays the clip, or pauses or resumes the Full song. A pause is quiet: it never
     * starts the music the clip held. During a move the screen already
     * shows another artist in the middle, so the tap only cancels the waiting tap and stops any clip: it never acts on the
     * artist the session still holds.
     */
    fun onMiddleTap() {
        val s = sound ?: return
        val now = s.state.value
        val centre = _state.value.centre ?: return
        val sample = _state.value.sample
        when {
            _state.value.pending != null -> {
                finishPending()
                s.pause()
            }

            now.phase == ClipPhase.FULL_SONG && now.artistId == centre.id -> {
                host()?.toggleFullSongPause()
            }

            !now.clipsAllowed -> {}

            (now.phase == ClipPhase.LOADING || now.phase == ClipPhase.PLAYING) && now.artistId == centre.id -> {
                s.pause()
            }

            // A replay starts only while the web is in view, like every clip.
            sample != null && inView -> {
                s.play(centre.id, resampled(sample, sampleSeconds()))
            }
        }
    }

    /** The Full song button. It does nothing while that song already plays: the middle pauses it. */
    fun onFullSongTap() {
        val s = sound ?: return
        val centre = _state.value.centre ?: return
        val sample = _state.value.sample ?: return
        if (waiting()) return
        val now = s.state.value
        if (now.phase == ClipPhase.FULL_SONG && now.artistId == centre.id) return
        finishPending()
        s.fullSong(centre.id, sample.song)
    }

    /** The heart: likes or unlikes the middle artist's song, exactly like the player's heart. */
    fun onHeartTap() {
        val before = _state.value
        val centre = before.centre ?: return
        val song = before.sample?.song ?: return
        if (waiting()) return
        val liked = toggleLike(song)
        val ids = if (liked) before.likedIds + song.id else before.likedIds - song.id
        _state.value = before.copy(likedIds = ids, trail = before.trail.withLiked(centre.id, liked))
    }

    /** The owner's liked songs changed: the trail's rings follow. */
    fun onLikedIds(ids: Set<String>) {
        val before = _state.value
        var trail = before.trail
        for (artist in before.trail.artists) {
            val song = songOf[artist.id] ?: continue
            trail = trail.withLiked(artist.id, song in ids)
        }
        _state.value = before.copy(likedIds = ids, trail = trail)
    }

    /**
     * How much of the web is in view, 0..1. Under a quarter ends a clip and the music comes back; coming into view warms the
     * clip player up once. A Full song goes on.
     */
    fun onViewFraction(fraction: Float) {
        if (fraction < WEB_CLIP_VIEW_FRACTION) {
            inView = false
            endClip()
            return
        }
        if (inView) return
        inView = true
        warmedThisView = false
        warmUpIfNeeded()
    }

    /** Home was left (tab, opened page, player, podcast side), the screen locked, or the app went to the background. */
    fun onLeaveHome() {
        inView = false
        warmedThisView = false
        endClip()
    }

    /** Home is in front again: the styles must tell the true view (see [resync]). */
    fun onHomeBack() {
        _resync.value = _resync.value + 1
    }

    /** True while the screen already shows another artist than the session holds: its card is calm and empty. */
    private fun waiting(): Boolean {
        val pending = _state.value.pending ?: return false
        return pending.artistId != _state.value.centre?.id
    }

    private fun endClip() {
        finishPending()
        sound?.stop()
    }

    private fun warmUpIfNeeded() {
        if (!inView || warmedThisView) return
        val song = _state.value.sample?.song ?: return
        val s = sound ?: return
        warmedThisView = true
        s.warmUp(song)
    }

    private fun onPendingTimeout(mine: Long) {
        if (_state.value.pending?.seq != mine) return
        AnderClipLog.webMove("cancelled")
        finishPending()
        stopClipOfAnotherArtist()
    }

    private fun finishPending() {
        timer?.cancel()
        timer = null
        if (_state.value.pending != null) _state.value = _state.value.copy(pending = null)
    }

    /** A clip that still plays for an artist who is no longer in the middle ends: nothing else will end it. */
    private fun stopClipOfAnotherArtist() {
        val s = sound ?: return
        val now = s.state.value
        val playing = now.phase == ClipPhase.LOADING || now.phase == ClipPhase.PLAYING
        if (playing && now.artistId != _state.value.centre?.id) s.stop()
    }
}
