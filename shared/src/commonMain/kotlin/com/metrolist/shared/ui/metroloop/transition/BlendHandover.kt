// MetroLoop (Metrolist fork), GPL-3.0.
package com.metrolist.shared.ui.metroloop.transition

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshots.Snapshot
import com.metrolist.shared.ui.player.PlayerArtworkCrossfade
import kotlinx.coroutines.delay

/** The longest a finished blend waits for the player to show its new song, whose cover may never load. */
internal const val BLEND_HOLD_MAX_MS = 2_500L

/** The still cover is whole under a leaving moving cover after this part of the blend, so the background never shines through. */
private const val POSTER_RISE = 0.1f

/**
 * MetroLoop: T158. The engine ends a blend the moment the new song takes over, but the player shows the old song for a few frames
 * more, until the new cover is ready. In between everything that followed the blend (cover, background colors) fell back to the
 * old song and then changed a second time. So the blend's end is held until the new song is on screen.
 *
 * [nextUrl] is the next song's cover while a blend runs or is [held]; [landed] is true once the song on screen came in by a blend.
 */
internal data class BlendHandover(
    val displayedId: String? = null,
    val nextUrl: String? = null,
    val isMix: Boolean = false,
    val held: Boolean = false,
    val landed: Boolean = false,
)

/** [nextUrl] is what the engine reports now and [blendedIn] whether its progress is past the point where the new cover stays. */
internal fun nextBlendHandover(
    previous: BlendHandover,
    displayedId: String?,
    nextUrl: String?,
    isMix: Boolean,
    blendedIn: Boolean,
): BlendHandover =
    when {
        displayedId != previous.displayedId -> {
            BlendHandover(displayedId, nextUrl, isMix, landed = previous.nextUrl != null && blendedIn)
        }

        nextUrl != null -> {
            BlendHandover(displayedId, nextUrl, isMix, landed = previous.landed)
        }

        // A cancelled blend reports no progress and is let go at once.
        previous.nextUrl != null && blendedIn -> {
            previous.copy(held = true)
        }

        else -> {
            BlendHandover(displayedId, landed = previous.landed)
        }
    }

/** The still cover under a moving one that leaves; [resting] is what it would be without a blend. */
internal fun posterAlphaInBlend(
    resting: Float,
    leaving: Float,
): Float = maxOf(resting, (leaving / POSTER_RISE).coerceIn(0f, 1f))

/** What the player draws a blend from. */
@Stable
internal class PlayerBlend(
    /** The engine's crossfade, with its end held (see [BlendHandover]). */
    val crossfade: PlayerArtworkCrossfade,
    /** The next song's cover is on its way in, or in and waiting for the player to show its song. */
    val running: Boolean,
    /** The song on screen when it came in by a blend, else null. */
    val landedSongId: String?,
    /** How far a moving cover of the old song has made room, 0 to 1. Read it in draw and layer blocks only. */
    val leaving: () -> Float,
)

private class BlendHandoverHolder {
    var value = BlendHandover()
}

/** [crossfade] is the engine's, for the song on screen, [displayedId] with the cover [displayedUrl]. */
@Composable
internal fun rememberPlayerBlend(
    displayedId: String?,
    displayedUrl: String?,
    crossfade: PlayerArtworkCrossfade,
): PlayerBlend {
    val previous = remember { BlendHandoverHolder() }
    var expired by remember { mutableStateOf(false) }
    // Unobserved: the progress moves every frame and must not recompose the player.
    val (blendedIn, incoming) =
        Snapshot.withoutReadObservation {
            (crossfade.mixProgressProvider() > MIX_COMPLETED_PROGRESS) to crossfade.currentIsIncoming()
        }
    val state =
        nextBlendHandover(
            previous = previous.value,
            displayedId = displayedId,
            nextUrl = crossfade.nextArtworkUrl.takeUnless { incoming },
            isMix = crossfade.isMix,
            blendedIn = blendedIn && !expired,
        )
    SideEffect { previous.value = state }
    LaunchedEffect(state.held, state.displayedId) {
        expired = false
        if (state.held) {
            delay(BLEND_HOLD_MAX_MS)
            expired = true
        }
    }
    return remember(crossfade, state, displayedUrl) {
        val shown =
            if (state.held) {
                crossfade.copy(
                    nextArtworkUrl = state.nextUrl,
                    isMix = state.isMix,
                    progressProvider = { 1f },
                    mixProgressProvider = { 1f },
                )
            } else {
                crossfade
            }
        // Two songs of one album share the cover, and often the moving one, which then simply plays on.
        val leaves = state.nextUrl != null && state.nextUrl != displayedUrl
        PlayerBlend(
            crossfade = shown,
            running = state.nextUrl != null,
            landedSongId = state.displayedId.takeIf { state.landed },
            leaving = if (leaves) shown.mixProgressProvider else ({ 0f }),
        )
    }
}
