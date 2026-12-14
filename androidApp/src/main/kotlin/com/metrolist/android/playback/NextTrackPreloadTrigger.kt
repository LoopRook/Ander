package com.metrolist.android.playback

import com.metrolist.shared.model.SongItem
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged

internal data class NextTrackPreloadTrigger(
    val currentPlaybackInstanceId: Long,
    val nextVideoId: String?,
    val shouldPreload: Boolean,
    val hasValidPreload: Boolean,
    val invalidationGeneration: Long,
)

internal fun nextTrackPreloadTriggers(
    playbackPosition: Flow<Long>,
    currentMediaItemIndex: Flow<Int>,
    songQueue: Flow<List<SongItem>>,
    repeatMode: Flow<Int>,
    invalidation: Flow<Long>,
    currentPlaybackInstanceId: () -> Long,
    hasMore: () -> Boolean,
    stopAfterCurrentSong: () -> Boolean,
    isPreloadedTargetActive: (Long, String?) -> Boolean,
): Flow<NextTrackPreloadTrigger> =
    combine(
        playbackPosition,
        currentMediaItemIndex,
        songQueue,
        repeatMode,
        invalidation,
    ) { position, currentIndex, songs, mode, generation ->
        val instanceId = currentPlaybackInstanceId()
        val nextVideoId = nextQueuedIndex(songs.size, currentIndex, mode, hasMore())?.let { songs[it].id }
        NextTrackPreloadTrigger(
            currentPlaybackInstanceId = instanceId,
            nextVideoId = nextVideoId,
            shouldPreload = shouldPreloadNextTrack(position, nextVideoId, mode, stopAfterCurrentSong()),
            hasValidPreload = isPreloadedTargetActive(instanceId, nextVideoId),
            invalidationGeneration = generation,
        )
    }.distinctUntilChanged()

/** MetroLoop: T81. The track to look up ahead: [nextVideoId] of the item playing as [currentPlaybackInstanceId]. */
internal data class NextStreamWarmTarget(
    val currentPlaybackInstanceId: Long,
    val nextVideoId: String,
)

/** The network as the warm-up needs it. */
internal data class WarmNetwork(
    val connected: Boolean,
    val cellular: Boolean,
)

/**
 * MetroLoop: T81. Emits a target when the next track's stream address should be looked up now (see [shouldWarmNextStream]) and
 * null when not. The same target is not emitted twice in a row, so a track is looked up once however long it plays.
 */
internal fun nextStreamWarmTargets(
    playbackPosition: Flow<Long>,
    currentMediaItemIndex: Flow<Int>,
    songQueue: Flow<List<SongItem>>,
    repeatMode: Flow<Int>,
    network: Flow<WarmNetwork>,
    currentPlaybackInstanceId: () -> Long,
    hasMore: () -> Boolean,
    stopAfterCurrentSong: () -> Boolean,
): Flow<NextStreamWarmTarget?> =
    combine(
        playbackPosition,
        currentMediaItemIndex,
        songQueue,
        repeatMode,
        network,
    ) { position, currentIndex, songs, mode, net ->
        val nextVideoId = nextQueuedIndex(songs.size, currentIndex, mode, hasMore())?.let { songs[it].id }
        val instanceId = currentPlaybackInstanceId()
        if (nextVideoId != null && instanceId != 0L &&
            shouldWarmNextStream(position, nextVideoId, mode, stopAfterCurrentSong(), net.connected, net.cellular)
        ) {
            NextStreamWarmTarget(instanceId, nextVideoId)
        } else {
            null
        }
    }.distinctUntilChanged()

/** What the warm-up did for one track. */
internal enum class NextStreamWarmOutcome {
    /** The next track plays from a download or the audio cache: no network lookup. */
    SKIPPED_ON_DEVICE,

    /** The track the preload would play instead (the audio twin of a video) is on the device. */
    SKIPPED_COUNTERPART_ON_DEVICE,
    LOOKED_UP_FOUND,
    LOOKED_UP_NOT_FOUND,
}

/**
 * MetroLoop: T81. The warm-up for one track, with its lookups passed in so the order is testable: nothing is looked up for a track
 * that plays from the device; otherwise the track the preload would play ([select], the same choice) is looked up with [lookup].
 */
internal suspend fun warmNextStreamFor(
    sourceSong: SongItem,
    isOnDevice: suspend (SongItem) -> Boolean,
    select: suspend () -> SongItem,
    lookup: suspend (SongItem) -> Boolean,
): NextStreamWarmOutcome {
    if (isOnDevice(sourceSong)) return NextStreamWarmOutcome.SKIPPED_ON_DEVICE
    val song = select()
    if (song.id != sourceSong.id && isOnDevice(song)) return NextStreamWarmOutcome.SKIPPED_COUNTERPART_ON_DEVICE
    return if (lookup(song)) NextStreamWarmOutcome.LOOKED_UP_FOUND else NextStreamWarmOutcome.LOOKED_UP_NOT_FOUND
}
