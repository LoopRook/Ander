/*
 * MetroLoop (Metrolist fork), GPL-3.0.
 * T83: which cover colour tints Mural (style A), and how calmly it changes. The decision is pure (a small state machine
 * stepped with a clock); [HomeACoverTintDriver] drives it and the page fades the result.
 */

package com.metrolist.shared.ui.metroloop.home

import androidx.compose.animation.core.AnimationSpec
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import com.metrolist.shared.settings.HomeThemeChoice
import kotlinx.coroutines.delay
import kotlin.time.TimeSource

/** The same song must stay current this long before its colour is adopted, so skipping through songs never moves the tint. */
const val COVER_TINT_SONG_SETTLE_MS = 5_000L

/** A Your Mix cover (or a playing/paused switch that changes the source) must stay this long before it is adopted. */
const val COVER_TINT_MIX_SETTLE_MS = 1_000L

/** Every adopted change fades over this long (the page draws the fade, see rememberTintSpec). */
const val COVER_TINT_FADE_MS = 2_000

enum class CoverPlayState { PLAYING, PAUSED, NONE }

enum class CoverTintSource { SONG, MIX }

/** What the tint is currently following. Two choices with the same key are the same cover for settling purposes. */
data class CoverTintKey(
    val source: CoverTintSource,
    val id: String,
)

/** Everything the choice reads. */
data class CoverTintInput(
    val theme: HomeThemeChoice,
    val playState: CoverPlayState,
    val songId: String?,
    val songColor: Color?,
    val mixColor: Color?,
    /** True while the current song's colour is still being taken from its cover (not yet known, not known to be absent). */
    val songPending: Boolean = false,
)

data class CoverTintChoice(
    val key: CoverTintKey,
    val color: Color,
)

/**
 * The source for each case. Only the From cover theme follows the song, and only while it plays; otherwise the Your Mix
 * cover in front. A source without a colour hands over to the other one; with neither there is no tint.
 */
fun chooseCoverTint(input: CoverTintInput): CoverTintChoice? {
    val song =
        if (input.songColor != null && input.songId != null) {
            CoverTintChoice(CoverTintKey(CoverTintSource.SONG, input.songId), input.songColor)
        } else {
            null
        }
    val mix = input.mixColor?.let { CoverTintChoice(CoverTintKey(CoverTintSource.MIX, "mix:${it.toArgb()}"), it) }
    return if (wantsSong(input)) song ?: mix else mix ?: song
}

private fun wantsSong(input: CoverTintInput): Boolean =
    input.theme == HomeThemeChoice.FROM_COVER && input.playState == CoverPlayState.PLAYING

/** The most a song's colour is waited for when it never reports back (taking it from the cover normally takes well under a second). */
const val COVER_TINT_PENDING_MAX_MS = 10_000L

/**
 * The calm part. [adopted] is the colour on show; a different choice only replaces it once it has stayed the choice for
 * its settle time ([COVER_TINT_SONG_SETTLE_MS] between two songs, [COVER_TINT_MIX_SETTLE_MS] for anything else).
 */
data class CoverTintState(
    val adoptedKey: CoverTintKey? = null,
    val adopted: Color? = null,
    val pendingKey: CoverTintKey? = null,
    val pendingSinceMs: Long = 0L,
    /** Since when the song's colour has been awaited while the adopted colour is held; null when not waiting. */
    val awaitingSinceMs: Long? = null,
) {
    fun step(
        nowMs: Long,
        input: CoverTintInput,
    ): CoverTintState {
        val current = adoptedKey
        // The song's colour is on its way: keep what is on show rather than dip to the mix and back (but not for ever).
        val awaiting = input.songPending && wantsSong(input) && current != null
        val awaitingSince = if (awaiting) awaitingSinceMs ?: nowMs else null
        if (awaitingSince != null && nowMs - awaitingSince < COVER_TINT_PENDING_MAX_MS) {
            return copy(pendingKey = null, awaitingSinceMs = awaitingSince)
        }
        // Nothing to show: keep what is on show, so a colour that comes back still settles and fades.
        val want = chooseCoverTint(input) ?: return copy(pendingKey = null, awaitingSinceMs = awaitingSince)
        if (current == null || want.key == current) return CoverTintState(want.key, want.color)
        val since = if (pendingKey == want.key) pendingSinceMs else nowMs
        return if (nowMs - since >= settleMs(current, want.key)) {
            CoverTintState(want.key, want.color)
        } else {
            copy(pendingKey = want.key, pendingSinceMs = since, awaitingSinceMs = awaitingSince)
        }
    }

    /** How long until [step] should be called again with the same input, or null when nothing is waiting. */
    fun wakeInMs(nowMs: Long): Long? {
        val adoptedNow = adoptedKey
        val settle = if (pendingKey != null && adoptedNow != null) pendingSinceMs + settleMs(adoptedNow, pendingKey) - nowMs else null
        val await = awaitingSinceMs?.let { it + COVER_TINT_PENDING_MAX_MS - nowMs }?.takeIf { it > 0 }
        return listOfNotNull(settle, await).minOrNull()?.coerceAtLeast(0L)
    }
}

internal fun settleMs(
    from: CoverTintKey,
    to: CoverTintKey,
): Long =
    if (from.source == CoverTintSource.SONG && to.source == CoverTintSource.SONG) {
        COVER_TINT_SONG_SETTLE_MS
    } else {
        COVER_TINT_MIX_SETTLE_MS
    }

/** Play intent, not the player's isPlaying: a buffer stall or a hiccup while the owner wants playback must not flip the tint. */
fun coverPlayState(
    hasSong: Boolean,
    wantsPlayback: Boolean,
    isPlaying: Boolean,
): CoverPlayState =
    when {
        !hasSong -> CoverPlayState.NONE
        wantsPlayback || isPlaying -> CoverPlayState.PLAYING
        else -> CoverPlayState.PAUSED
    }

/** The settled cover colour for style A's look; written by [HomeACoverTintDriver] only while Mural's route is composed. */
object HomeACoverTint {
    var color: Color? by mutableStateOf(null)

    /** The last extracted song cover colour with the cover it came from, handed over by the app for Mural's route to read. */
    var songCover: SongCover? by mutableStateOf(null)

    /** Counts the times the driver (re)started; the page takes the tint change that follows at once, with no fade. */
    var arrivals: Int by mutableStateOf(0)
}

/** What taking a colour from the cover at [key] (its thumbnail address) gave: [color] is null when it finished with nothing. */
data class SongCover(
    val key: String,
    val color: Color?,
)

/** The colour for the current song, or null while the colour held still belongs to another song's cover (or there is none). */
fun songTintColor(
    thumbnail: String?,
    cover: SongCover?,
): Color? = cover?.takeIf { thumbnail != null && it.key == thumbnail }?.color

/** True while the current song has a cover but nothing has been reported for it yet; a song without a cover is never pending. */
fun songTintPending(
    thumbnail: String?,
    cover: SongCover?,
): Boolean = thumbnail != null && cover?.key != thumbnail

/**
 * Runs the settle state machine while Mural's route is composed and the app is in front (the caller composes it only
 * then; Style B, Metrolist, other tabs and a backgrounded app run no timer) and publishes the settled colour in [HomeACoverTint]. It does not animate: the page fades the tint where it is
 * drawn. Leaving keeps the last colour (nothing runs while away); coming back adopts the current choice at once, and
 * [rememberTintSpec] keeps that first move from fading.
 */
@Composable
fun HomeACoverTintDriver(input: CoverTintInput) {
    val origin = remember { TimeSource.Monotonic.markNow() }
    var state by remember { mutableStateOf(CoverTintState().step(0L, input)) }
    LaunchedEffect(input) {
        state = state.step(origin.elapsedNow().inWholeMilliseconds, input)
        while (true) {
            val wait = state.wakeInMs(origin.elapsedNow().inWholeMilliseconds) ?: break
            delay(wait)
            state = state.step(origin.elapsedNow().inWholeMilliseconds, input)
        }
    }
    // A fresh start (Home appearing, or the app coming back to the front) is an arrival: the page takes the first move at once.
    LaunchedEffect(Unit) { HomeACoverTint.arrivals += 1 }
    LaunchedEffect(state.adopted) { state.adopted?.let { HomeACoverTint.color = it } }
}

/** How the page moves its top tint: [COVER_TINT_FADE_MS] while it stays on screen, but no fade just after an arrival. */
@Composable
fun rememberTintSpec(animationsOn: Boolean): AnimationSpec<Color> {
    val arrival = HomeACoverTint.arrivals
    var settledFor by remember { mutableStateOf(-1) }
    LaunchedEffect(arrival) {
        delay(COVER_TINT_ARRIVAL_MS)
        settledFor = arrival
    }
    return if (animationsOn && settledFor == arrival) tween(COVER_TINT_FADE_MS) else snap()
}

/** After Home appears, a tint change within this long is the current choice catching up, not a change, so it is taken at once. */
internal const val COVER_TINT_ARRIVAL_MS = 600L
