/*
 * MetroLoop (Metrolist fork), GPL-3.0.
 * T80: "Done with it". Swiping a part-played item away marks its episode as played. The page hides the episode at once
 * (this state) while the phone's own progress row is changed (the app's existing storage: the episode's saved position),
 * and Undo puts the old position back. Nothing here is stored: after [UNDO_MS] the hiding ends and the phone's progress is
 * the only truth.
 */

package com.metrolist.shared.ui.metroloop.home.podcasts

import kotlin.math.abs

/** How long the Undo bar stays. */
const val UNDO_MS = 5_000L

/**
 * What one swipe changed, so Undo can be offered. [playedPositionMs] is what was written (the episode's full length, which
 * the phone reads as finished). The position to give back is NOT kept here: the writer reads it from the store at the
 * moment of the mark, so it is never a stale copy of what the page last showed.
 */
data class PlayedOffer(
    val episode: Episode,
    val playedPositionMs: Long,
    val expiresAt: Long,
)

/**
 * The episode's position that means "played": its length. Null when the length is unknown, because the phone decides
 * "finished" from position and length, so such an episode cannot be marked here.
 */
fun playedPositionMs(episode: Episode): Long? = episode.lengthMs?.takeIf { it > 0L }

/** True when swiping [episode] can mark it played. */
fun canMarkPlayed(episode: Episode): Boolean = playedPositionMs(episode) != null

/**
 * The hidden episodes (id to the time their hiding ends) and the one offer Undo can still take back. Every function
 * returns a new state.
 */
data class PlayedSwipeState(
    val hidden: Map<String, Long> = emptyMap(),
    val offer: PlayedOffer? = null,
) {
    /**
     * [episode] was swiped away at [now]. It is hidden and offered for Undo. A newer swipe replaces the offer (only the
     * last one can be undone); the older episode stays hidden until its own time is up. An episode that cannot be marked
     * changes nothing.
     */
    fun markPlayed(
        episode: Episode,
        now: Long,
    ): PlayedSwipeState {
        val played = playedPositionMs(episode) ?: return this
        val until = now + UNDO_MS
        return PlayedSwipeState(
            hidden = hidden + (episode.song.id to until),
            offer = PlayedOffer(episode, played, until),
        )
    }

    /** The offer Undo may still use at [now], or null once its time is up. */
    fun undoable(now: Long): PlayedOffer? = offer?.takeIf { now < it.expiresAt }

    /** Undo at [now]: the episode shows again and the offer is gone. A late Undo changes nothing. */
    fun undo(now: Long): PlayedSwipeState {
        val taken = undoable(now) ?: return expire(now)
        return PlayedSwipeState(hidden = hidden - taken.episode.song.id, offer = null).expire(now)
    }

    /** Drops what is out of time at [now]. */
    fun expire(now: Long): PlayedSwipeState =
        PlayedSwipeState(
            hidden = hidden.filterValues { now < it },
            offer = offer?.takeIf { now < it.expiresAt },
        )

    /** The time of the next thing that ends, or null when nothing is waiting; the page sleeps until then. */
    fun nextExpiry(): Long? = (hidden.values + listOfNotNull(offer?.expiresAt)).minOrNull()

    /** True when [id] is hidden at [now]. */
    fun isHidden(
        id: String,
        now: Long,
    ): Boolean = (hidden[id] ?: return false) > now
}

/** [this] without the episodes in [hidden]: they leave Carry on, the new episodes and the saved list alike. */
fun PodcastHomeState.without(hidden: Set<String>): PodcastHomeState {
    if (hidden.isEmpty()) return this
    return copy(
        carryOn = carryOn.filterNot { it.song.id in hidden },
        newEpisodes =
            newEpisodes.mapNotNull { group ->
                val episodes = group.episodes.filterNot { it.song.id in hidden }
                if (episodes.isEmpty()) null else group.copy(episodes = episodes)
            },
        newsPool =
            newsPool?.mapNotNull { group ->
                val episodes = group.episodes.filterNot { it.song.id in hidden }
                if (episodes.isEmpty()) null else group.copy(episodes = episodes)
            },
        saved = saved.filterNot { it.song.id in hidden },
        suggestedEpisodes = suggestedEpisodes.filterNot { it.song.id in hidden },
    )
}

/** True when a drag of [offsetPx] is far enough to count as a swipe away; [thresholdPx] is the least distance. */
fun swipeDismisses(
    offsetPx: Float,
    thresholdPx: Float,
): Boolean = abs(offsetPx) >= thresholdPx

/** The distance a swipe must reach: 90 design units, but never under 48 dp, which a finger can make on any phone. */
fun swipeThresholdDp(scale: Float): Float = maxOf(90f * scale, SHOWS_MIN_TAP_DP)
