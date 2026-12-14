/*
 * MetroLoop (Metrolist fork), GPL-3.0.
 * T83: which cover colour tints Mural (style A), and how calmly it changes. The decision is pure (a small state machine
 * stepped with a clock); [rememberHomeACoverTint] drives it and fades the result.
 */

package com.metrolist.shared.ui.metroloop.home

import androidx.compose.animation.animateColorAsState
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

/** Every adopted change fades over this long. */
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
    val wantsSong = input.theme == HomeThemeChoice.FROM_COVER && input.playState == CoverPlayState.PLAYING
    return if (wantsSong) song ?: mix else mix ?: song
}

/**
 * The calm part. [adopted] is the colour on show; a different choice only replaces it once it has stayed the choice for
 * its settle time ([COVER_TINT_SONG_SETTLE_MS] between two songs, [COVER_TINT_MIX_SETTLE_MS] for anything else).
 */
data class CoverTintState(
    val adoptedKey: CoverTintKey? = null,
    val adopted: Color? = null,
    val pendingKey: CoverTintKey? = null,
    val pendingSinceMs: Long = 0L,
) {
    fun step(
        nowMs: Long,
        input: CoverTintInput,
    ): CoverTintState {
        val want = chooseCoverTint(input) ?: return CoverTintState()
        val current = adoptedKey
        if (current == null || want.key == current) return CoverTintState(want.key, want.color)
        val since = if (pendingKey == want.key) pendingSinceMs else nowMs
        return if (nowMs - since >= settleMs(current, want.key)) {
            CoverTintState(want.key, want.color)
        } else {
            copy(pendingKey = want.key, pendingSinceMs = since)
        }
    }

    /** How long until [step] should be called again with the same input, or null when nothing is waiting. */
    fun wakeInMs(nowMs: Long): Long? {
        val pending = pendingKey ?: return null
        val adoptedNow = adoptedKey ?: return null
        return (pendingSinceMs + settleMs(adoptedNow, pending) - nowMs).coerceAtLeast(0L)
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

/** Style A's cover colour for the look: settled by [CoverTintState] and faded over [COVER_TINT_FADE_MS]. Null means no cover. */
@Composable
fun rememberHomeACoverTint(input: CoverTintInput): Color? {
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
    val target = state.adopted
    return if (target == null) null else animateColorAsState(target, tween(COVER_TINT_FADE_MS), label = "homeACoverTint").value
}
