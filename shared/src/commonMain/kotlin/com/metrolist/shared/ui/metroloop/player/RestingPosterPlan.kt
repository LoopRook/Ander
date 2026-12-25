/*
 * MetroLoop (Metrolist fork), GPL-3.0.
 * T147: the resting poster of the sideways player. The pure rules: when it may show, where its pieces stand, how large the title
 * is and how it drifts. RestingPoster.kt draws it.
 */

package com.metrolist.shared.ui.metroloop.player

import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.metrolist.shared.model.SongItem
import com.metrolist.shared.state.SongMetadataState
import com.metrolist.shared.ui.metroloop.immersive.IMMERSIVE_SIDE_OVERLAP_DP
import com.metrolist.shared.ui.metroloop.immersive.sidewaysArtWidthPx
import com.metrolist.shared.viewmodels.PlayerViewModel
import kotlin.math.PI
import kotlin.math.sin

/** The time without a touch before the controls make way, the same as Metrolist's own overlay controls. */
internal const val RESTING_AFTER_MS = 15_000L

/** Everything that decides whether the poster may show. */
internal data class RestingInputs(
    /** The Ander player in the two columns of a phone held sideways. */
    val sidewaysDeck: Boolean,
    val switchedOn: Boolean,
    val playing: Boolean,
    /** The player is fully open and on screen. */
    val playerShown: Boolean,
    val hasCover: Boolean,
    val lyricsOpen: Boolean,
    val queueOpen: Boolean,
    /** A menu, sheet or dialog of the player is open. */
    val menuOpen: Boolean,
    /** Another window (a dialog, the notification shade) has the keyboard and touch focus. */
    val windowFocused: Boolean,
    /** A music video, or a moving or still cover that fills the whole screen. */
    val pictureFillsScreen: Boolean,
    /** A screen reader or another accessibility tool needs the controls to stay ([PlayerPlatform.needsSteadyControls]). */
    val needsSteadyControls: Boolean,
)

internal fun restingAllowed(inputs: RestingInputs): Boolean =
    with(inputs) {
        sidewaysDeck && switchedOn && playing && playerShown && hasCover && windowFocused &&
            !lyricsOpen && !queueOpen && !menuOpen && !pictureFillsScreen && !needsSteadyControls
    }

/** The controls are gone before the words come in, so two titles never stand over each other. */
internal fun restingControlsAlpha(progress: Float): Float = 1f - (progress / 0.45f).coerceIn(0f, 1f)

internal fun restingPosterAlpha(progress: Float): Float = ((progress - 0.4f) / 0.6f).coerceIn(0f, 1f)

/**
 * Slate's change from the full-bleed cover to its panel. The cover waits until the panel comes and leaves later than the panel grows,
 * so the picture never dims in between.
 */
internal fun restingFullBleedAlpha(progress: Float): Float = restingPosterAlpha(progress).let { 1f - it * it }

private const val DRIFT_X_DP = 5f
private const val DRIFT_Y_DP = 4f
private const val DRIFT_X_MINUTES = 6f
private const val DRIFT_Y_MINUTES = 9.5f

/** How often the poster moves. A step is under half a dp. */
internal const val RESTING_DRIFT_STEP_MS = 5_000L

/** The furthest the poster ever is from its place. */
internal const val RESTING_DRIFT_MAX_DP = DRIFT_X_DP

/** Where the poster stands after [restedMs] of rest, in dp from its place: too slow to see, enough to spare the screen. */
internal fun restingDrift(restedMs: Long): Pair<Float, Float> {
    val minutes = (restedMs / 60_000.0).toFloat()

    fun wave(period: Float) = sin(2f * PI.toFloat() * minutes / period)
    return DRIFT_X_DP * wave(DRIFT_X_MINUTES) to DRIFT_Y_DP * wave(DRIFT_Y_MINUTES)
}

/** The full-bleed cover drifts too. It is drawn this much larger, so its edge never comes into the window. */
internal fun restingArtScale(artSize: Float): Float = if (artSize <= 0f) 1f else 1f + 2f * RESTING_DRIFT_MAX_DP / artSize

private val PANEL_MARGIN = 24.dp
private val TEXT_GAP = 24.dp
private val TEXT_END = 32.dp

/** Where the poster's pieces stand in the whole window. */
internal data class RestingFrame(
    val panelStart: Dp,
    val panelTop: Dp,
    val panelSize: Dp,
    val textStart: Dp,
    val textWidth: Dp,
    /** The most the words may take. */
    val textHeight: Dp,
    /** 1 on a phone as tall as the drawing (392 dp) or taller; smaller windows get smaller words. */
    val scale: Float,
)

/** [coverInset] and [deckInset] are the room of a cutout or a bar on the cover's side and on the deck's side. */
internal fun restingFrame(
    width: Dp,
    height: Dp,
    coverInset: Dp,
    deckInset: Dp,
): RestingFrame {
    val art = sidewaysArtWidthPx(width.value, height.value, coverInset.value, deckInset.value, IMMERSIVE_SIDE_OVERLAP_DP).dp
    val textStart = art + TEXT_GAP
    val panelStart = maxOf(coverInset, PANEL_MARGIN)
    val panel = minOf(height - PANEL_MARGIN * 2, textStart - TEXT_GAP - panelStart).coerceAtLeast(0.dp)
    return RestingFrame(
        panelStart = panelStart,
        panelTop = (height - panel) / 2,
        panelSize = panel,
        textStart = textStart,
        textWidth = (width - deckInset - TEXT_END - textStart).coerceAtLeast(0.dp),
        textHeight = (height - PANEL_MARGIN * 2).coerceAtLeast(0.dp),
        scale = (height / 392.dp).coerceIn(0.75f, 1f),
    )
}

/** What is left of the song in whole seconds, as the deck's two times count it; null when the length is not known. */
internal fun restingSecondsLeft(
    durationMs: Long,
    positionMs: Long,
): Long? = if (durationMs <= 0L) null else (durationMs / 1000L - positionMs / 1000L).coerceAtLeast(0L)

/** A line break inside a word, which a large title must not have. Scripts written without spaces break anywhere. */
internal fun breaksAWord(
    text: String,
    lineEnd: Int,
): Boolean {
    if (lineEnd !in 1 until text.length) return false
    return text[lineEnd - 1].isSpacedLetter() && text[lineEnd].isSpacedLetter()
}

private fun Char.isSpacedLetter(): Boolean = isLetterOrDigit() && code < FIRST_EAST_ASIAN && UnspacedScripts.none { code in it }

/** Thai and Lao, Myanmar, Khmer. */
private val UnspacedScripts = listOf(0x0E00..0x0EFF, 0x1000..0x109F, 0x1780..0x17FF)

/** Chinese, Japanese and Korean start here. */
private const val FIRST_EAST_ASIAN = 0x2E80

/**
 * The song that plays after this one, for the deck's Next line, or null: nothing follows, the rest of a radio is not loaded yet,
 * this song repeats, or the host of Listen Together picks the songs. [nextIndex] is the queue's own answer.
 */
internal fun nextUp(
    state: PlayerViewModel.PlayerUiState,
    nextIndex: Int?,
    isListenTogetherGuest: Boolean,
): PlayerViewModel.QueueItemUiModel? {
    if (isListenTogetherGuest || !state.canSkipNext || state.repeatMode == REPEAT_ONE) return null
    return nextIndex?.let(state.queueItems::getOrNull)?.takeIf { it.title.isNotBlank() }
}

/**
 * After a restart Android shows the saved song before its player runs. Opening the full player starts it, and its own queue is empty
 * until it has loaded. For that short time the Next line reads the saved queue: [songs] with [index] playing.
 */
internal fun PlayerViewModel.PlayerUiState.withSavedQueue(
    songs: List<SongItem>,
    index: Int,
): PlayerViewModel.PlayerUiState {
    if (queueItems.isNotEmpty() || songs.isEmpty()) return this
    return copy(
        queueItems =
            songs.map { saved ->
                val song = SongMetadataState.apply(saved)
                PlayerViewModel.QueueItemUiModel(
                    id = song.id,
                    title = song.title,
                    artists = song.artists.joinToString(", ") { it.name },
                    thumbnail = song.thumbnail,
                    duration = null,
                )
            },
        currentQueueIndex = index,
        playbackQueueSize = songs.size,
    )
}

private const val REPEAT_ONE = 1
