/*
 * MetroLoop (Metrolist fork), GPL-3.0.
 * T83/T84: which cover colour tints Mural (style A) or paints Slate (style B), and how calmly it changes. The decision is
 * pure (a small state machine stepped with a clock); [HomeCoverTintDriver] drives it and the page fades the result. Both
 * styles share all of it; only the source rule ([CoverTintRule]) differs.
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

/** T103. A mix cover the owner tapped to the front in Your Mix settles this quickly... */
const val COVER_TINT_MIX_TAP_SETTLE_MS = 250L

/** ...and its adopted colour fades over this long instead of [COVER_TINT_FADE_MS]. */
const val COVER_TINT_MIX_TAP_FADE_MS = 900

/** Every adopted change fades over this long (the page draws the fade, see rememberTintSpec). */
const val COVER_TINT_FADE_MS = 2_000

enum class CoverPlayState { PLAYING, PAUSED, NONE }

enum class CoverTintSource { SONG, MIX }

/** What the tint is currently following. Two choices with the same key are the same cover for settling purposes. */
data class CoverTintKey(
    val source: CoverTintSource,
    val id: String,
)

/**
 * Where a style takes its colour from. SONG_WHILE_PLAYING: the song while it plays, the Your Mix cover in front otherwise
 * (Mural with "Colour follows what's playing"). ALWAYS_MIX: the Your Mix cover (Mural with it off, and Custom). SONG_ONLY: the
 * song, playing or paused, and nothing when none is loaded (Slate's From cover).
 */
enum class CoverTintRule { SONG_WHILE_PLAYING, ALWAYS_MIX, SONG_ONLY }

/** Mural's rule: Custom stays untinted by the switch (it keeps the Your Mix cover for its From cover lettering). */
fun muralTintRule(
    theme: HomeThemeChoice,
    followsPlaying: Boolean,
): CoverTintRule = if (theme != HomeThemeChoice.CUSTOM && followsPlaying) CoverTintRule.SONG_WHILE_PLAYING else CoverTintRule.ALWAYS_MIX

/** Slate's rule: only its From cover theme follows the song; any other theme needs no colour, so null (no driver, no timers). */
fun slateTintRule(theme: HomeThemeChoice): CoverTintRule? = if (theme == HomeThemeChoice.FROM_COVER) CoverTintRule.SONG_ONLY else null

/** Everything the choice reads. */
data class CoverTintInput(
    val rule: CoverTintRule,
    val playState: CoverPlayState,
    val songId: String?,
    val songColor: Color?,
    val mixColor: Color?,
    /** True while the current song's colour is still being taken from its cover (not yet known, not known to be absent). */
    val songPending: Boolean = false,
    /** T103. Grows each time [mixColor] is published for a cover the owner tapped to the front in Your Mix. */
    val mixTap: Long = 0L,
)

data class CoverTintChoice(
    val key: CoverTintKey,
    val color: Color,
)

/**
 * The source for each case (see [CoverTintRule]). A source without a colour hands over to the other one; with neither
 * there is no tint.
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
    when (input.rule) {
        CoverTintRule.SONG_WHILE_PLAYING -> input.playState == CoverPlayState.PLAYING
        CoverTintRule.SONG_ONLY -> input.playState != CoverPlayState.NONE
        CoverTintRule.ALWAYS_MIX -> false
    }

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
    /** T103. True while the pending mix cover is one the owner tapped to the front. */
    val pendingTapped: Boolean = false,
    /** T103. Fade time for the colour last adopted by a real change (a tapped mix cover uses the quicker fade). */
    val adoptedFadeMs: Int = COVER_TINT_FADE_MS,
    /** T103. The last tap counter taken in, so one tap speeds up one mix change only. */
    val seenMixTap: Long = 0L,
) {
    fun step(
        nowMs: Long,
        input: CoverTintInput,
    ): CoverTintState {
        // Slate with nothing loaded has no colour at all: start afresh, so the next song is taken at once.
        if (input.rule == CoverTintRule.SONG_ONLY && input.playState == CoverPlayState.NONE) {
            return CoverTintState(seenMixTap = input.mixTap)
        }
        val current = adoptedKey
        val freshTap = input.mixTap != seenMixTap
        // The song's colour is on its way: keep what is on show rather than dip to the mix and back (but not for ever).
        val awaiting = input.songPending && wantsSong(input) && current != null
        val awaitingSince = if (awaiting) awaitingSinceMs ?: nowMs else null
        if (awaitingSince != null && nowMs - awaitingSince < COVER_TINT_PENDING_MAX_MS) {
            return copy(pendingKey = null, pendingTapped = false, awaitingSinceMs = awaitingSince, seenMixTap = input.mixTap)
        }
        // Nothing to show: keep what is on show, so a colour that comes back still settles and fades.
        val want =
            chooseCoverTint(input) ?: run {
                // Slate has no Your Mix cover to hand over to: a song with no colour (none came, or the wait ran out) means the
                // neutral look, as without this feature, rather than the previous song's colour for ever.
                if (input.rule == CoverTintRule.SONG_ONLY) return CoverTintState(seenMixTap = input.mixTap)
                return copy(pendingKey = null, pendingTapped = false, awaitingSinceMs = awaitingSince, seenMixTap = input.mixTap)
            }
        val keepTapped = pendingKey == want.key && pendingTapped && input.mixTap == seenMixTap
        val tapped = want.key.source == CoverTintSource.MIX && (freshTap || keepTapped)
        if (current == null || want.key == current) {
            return CoverTintState(
                want.key,
                want.color,
                adoptedFadeMs = if (current == null && tapped) COVER_TINT_MIX_TAP_FADE_MS else adoptedFadeMs,
                seenMixTap = input.mixTap,
            )
        }
        val samePending = pendingKey == want.key && pendingTapped == tapped
        val since = if (samePending) pendingSinceMs else nowMs
        return if (nowMs - since >= settleMs(current, want.key, tapped)) {
            CoverTintState(
                want.key,
                want.color,
                adoptedFadeMs = if (tapped) COVER_TINT_MIX_TAP_FADE_MS else COVER_TINT_FADE_MS,
                seenMixTap = input.mixTap,
            )
        } else {
            copy(
                pendingKey = want.key,
                pendingSinceMs = since,
                pendingTapped = tapped,
                awaitingSinceMs = awaitingSince,
                seenMixTap = input.mixTap,
            )
        }
    }

    /** How long until [step] should be called again with the same input, or null when nothing is waiting. */
    fun wakeInMs(nowMs: Long): Long? {
        val adoptedNow = adoptedKey
        val settle =
            if (pendingKey != null &&
                adoptedNow != null
            ) {
                pendingSinceMs + settleMs(adoptedNow, pendingKey, pendingTapped) - nowMs
            } else {
                null
            }
        val await = awaitingSinceMs?.let { it + COVER_TINT_PENDING_MAX_MS - nowMs }?.takeIf { it > 0 }
        return listOfNotNull(settle, await).minOrNull()?.coerceAtLeast(0L)
    }
}

internal fun settleMs(
    from: CoverTintKey,
    to: CoverTintKey,
    tapped: Boolean = false,
): Long =
    when {
        from.source == CoverTintSource.SONG && to.source == CoverTintSource.SONG -> COVER_TINT_SONG_SETTLE_MS
        to.source == CoverTintSource.MIX && tapped -> COVER_TINT_MIX_TAP_SETTLE_MS
        else -> COVER_TINT_MIX_SETTLE_MS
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

/** What one style's driver publishes: the settled colour, and how many times the driver (re)started. */
class CoverTintHolder {
    var color: Color? by mutableStateOf(null)

    /** T103. Fade time for the move to [color]; a tapped Your Mix cover uses the quicker fade, everything else the normal one. */
    var fadeMs: Int by mutableStateOf(COVER_TINT_FADE_MS)

    /** Counts the times the driver (re)started; the page takes the tint change that follows at once, with no fade. */
    var arrivals: Int by mutableStateOf(0)
}

/** The settled cover colours, written by [HomeCoverTintDriver] only while that style's route is composed. */
object HomeCoverTint {
    val mural = CoverTintHolder()
    val slate = CoverTintHolder()

    /** The last extracted song cover colour with the cover it came from, handed over by the app for the routes to read. */
    var songCover: SongCover? by mutableStateOf(null)
}

/**
 * MetroLoop: T133 whether this window can show the Home route that keeps [HomeCoverTint]'s settled colors up to date (it runs
 * [HomeCoverTintDriver]). An upright phone draws Mural's and Slate's Home, and since
 * T138 a phone held sideways ([anderHomeSideways]); another layout that gains one belongs here.
 */
fun homeDrivesTint(
    homeUpright: Boolean,
    homeSideways: Boolean = false,
): Boolean = homeUpright || homeSideways

/** MetroLoop: T133 the cover color the app wears: Home's [settled] one while Home can move it, otherwise the playing [song]'s. */
fun pageTintColor(
    settled: Color?,
    drivenByHome: Boolean,
    song: Color?,
): Color? = settled.takeIf { drivenByHome } ?: song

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
 * Runs the settle state machine while a style's route is composed and the app is in front (the caller composes it only
 * then; Metrolist, other tabs, a backgrounded app and Slate's other themes run no timer) and publishes the settled colour in [holder]. It does not animate: the page fades the tint where it is
 * drawn. Leaving keeps the last colour (nothing runs while away); coming back adopts the current choice at once, and
 * [rememberTintSpec] keeps that first move from fading.
 */
@Composable
fun HomeCoverTintDriver(
    holder: CoverTintHolder,
    input: CoverTintInput,
) {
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
    LaunchedEffect(Unit) { holder.arrivals += 1 }
    // Mural keeps its last colour when none is on offer; Slate with nothing loaded clears it (today's fallback).
    val clears = input.rule == CoverTintRule.SONG_ONLY
    LaunchedEffect(state.adopted, state.adoptedFadeMs, clears) {
        val adopted = state.adopted
        if (adopted != null || clears) {
            holder.fadeMs = state.adoptedFadeMs
            holder.color = adopted
        }
    }
}

/** How the page moves its top tint: [CoverTintHolder.fadeMs] while it stays on screen, but no fade just after an arrival. */
@Composable
fun rememberTintSpec(
    holder: CoverTintHolder,
    animationsOn: Boolean,
): AnimationSpec<Color> {
    val arrival = holder.arrivals
    var settledFor by remember { mutableStateOf(-1) }
    LaunchedEffect(arrival) {
        delay(COVER_TINT_ARRIVAL_MS)
        settledFor = arrival
    }
    val fadeMs = holder.fadeMs
    return if (animationsOn && settledFor == arrival) tween(fadeMs) else snap()
}

/** After Home appears, a tint change within this long is the current choice catching up, not a change, so it is taken at once. */
internal const val COVER_TINT_ARRIVAL_MS = 600L
