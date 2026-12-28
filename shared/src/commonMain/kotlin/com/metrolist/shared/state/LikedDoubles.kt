/*
 * MetroLoop (Metrolist fork), GPL-3.0.
 * T156: songs liked twice, once as the album version and once as its music video.
 */

package com.metrolist.shared.state

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.snapshots.Snapshot
import com.metrolist.shared.api.musicvideo.MusicVideoCounterpart
import com.metrolist.shared.api.musicvideo.MusicVideoMatcher
import com.metrolist.shared.model.MusicVideoType
import com.metrolist.shared.model.SongItem
import com.metrolist.shared.model.isVideoSong
import com.metrolist.shared.model.isVideoType
import com.metrolist.shared.model.parseMusicVideoType
import com.metrolist.shared.settings.Settings
import com.metrolist.shared.youtube.logging.YtLogger
import kotlinx.atomicfu.locks.SynchronizedObject
import kotlinx.atomicfu.locks.synchronized
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineExceptionHandler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.launch
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/** What YouTube said about liked songs: [songOfVideo] is its own link from a music video to the song, [asked] the ids it was asked about. */
@Serializable
internal data class VideoLinks(
    val songOfVideo: Map<String, String> = emptyMap(),
    val asked: Set<String> = emptySet(),
)

/** Copies of what is, or may be, one song. [linked]: YouTube itself links them, the song first; otherwise only their names agree. */
data class LikedDouble(
    val copies: List<SongItem>,
    val linked: Boolean,
)

object LikedDoubles {
    private const val TAG = "LikedDoubles"
    private const val PAUSE_BETWEEN_QUESTIONS_MS = 1_500L
    private const val FAILURES_BEFORE_STOPPING = 3

    private val scope =
        CoroutineScope(
            Dispatchers.Default + SupervisorJob() +
                CoroutineExceptionHandler { _, error -> YtLogger.e(TAG, "Checking liked doubles failed", error) },
        )
    private val lock = SynchronizedObject()
    private var check: Job? = null
    private var loadedFrom: Settings? = null
    private var links by mutableStateOf(VideoLinks())

    /** True while YouTube is being asked which liked videos belong to which liked songs. */
    var isChecking by mutableStateOf(false)
        private set

    internal fun currentLinks(): VideoLinks {
        val settings = Settings.shared
        synchronized(lock) {
            if (loadedFrom !== settings) {
                loadedFrom = settings
                val saved = settings.metroLoopVideoLinksJson
                val loaded = runCatching { Json.decodeFromString<VideoLinks>(saved) }.getOrDefault(VideoLinks())
                Snapshot.withMutableSnapshot { links = loaded }
            }
        }
        return links
    }

    /** The links now and after every change. They are loaded before the watching starts: a snapshot flow may only read. */
    internal fun linksFlow(): Flow<VideoLinks> =
        flow {
            val _ = currentLinks()
            emitAll(snapshotFlow { links })
        }

    private fun save(change: (VideoLinks) -> VideoLinks) {
        val _ = currentLinks()
        synchronized(lock) {
            val after = change(links)
            if (after == links) return
            Snapshot.withMutableSnapshot { links = after }
            Settings.shared.metroLoopVideoLinksJson = Json.encodeToString(after)
        }
    }

    /** The Liked list as Ander shows it: without the music videos whose song is in [songs] too. Nothing is unliked. */
    fun withoutLinkedVideos(songs: List<SongItem>): List<SongItem> = songs.withoutLinkedVideos(currentLinks().songOfVideo)

    /** [songs] as [withoutLinkedVideos] shows them, again whenever a link is found. */
    fun shown(songs: Flow<List<SongItem>>): Flow<List<SongItem>> =
        combine(songs, linksFlow()) { list, known -> list.withoutLinkedVideos(known.songOfVideo) }

    /** Everything that is, or may be, liked twice: YouTube's own pairs first, then the ones that only share a name. */
    fun find(songs: List<SongItem>): List<LikedDouble> = findLikedDoubles(songs, currentLinks().songOfVideo)

    /** Pairs YouTube sent along with something else (the next songs of a queue): kept when both are liked, so they need no question. */
    internal fun learn(counterparts: List<MusicVideoCounterpart>) {
        if (counterparts.isEmpty()) return
        val liked = SongLikeState.likedSongIds.value
        val both = counterparts.filter { it.sourceVideoId in liked && it.targetVideoId in liked }
        if (both.isEmpty()) return
        val byId =
            SongLikeState.likedSongs.value
                .filter { song -> both.any { it.sourceVideoId == song.id } }
                .associateBy(SongItem::id)
        val found = certainVideoLinks(both) { byId[it]?.musicVideoType }
        if (found.isNotEmpty()) save { it.copy(songOfVideo = it.songOfVideo + found) }
    }

    /**
     * Asks YouTube, slowly and once per song, which liked songs with the same name are linked. It only reads: it never likes or
     * unlikes anything. Call it when the Liked list or the Tidy doubles page opens.
     */
    fun checkInBackground() {
        synchronized(lock) {
            if (check?.isActive == true) return
            check = scope.launch { check { GlobalYouTubeRepository.instance.musicVideoLinks(it) } }
        }
    }

    internal suspend fun check(
        pauseMs: Long = PAUSE_BETWEEN_QUESTIONS_MS,
        ask: suspend (String) -> List<MusicVideoCounterpart>,
    ) {
        val songs = SongLikeState.likedSongs.value.filterNot { it.isLocal || it.isUploaded }
        val groups = find(songs).filterNot(LikedDouble::linked)
        val typeOf = groups.flatMap(LikedDouble::copies).associate { it.id to it.musicVideoType }
        var failures = 0
        Snapshot.withMutableSnapshot { isChecking = true }
        try {
            // Videos first: YouTube's answer for a video names its song, so the song itself needs no question.
            for (song in groups.flatMap { group -> group.copies.sortedByDescending(SongItem::isVideoSong) }) {
                val known = currentLinks()
                if (song.id in known.asked || song.id in known.songOfVideo || song.id in known.songOfVideo.values) continue
                try {
                    val aboutIt = ask(song.id).filter { it.sourceVideoId == song.id || it.targetVideoId == song.id }
                    val found = certainVideoLinks(aboutIt, typeOf::get)
                    failures = 0
                    save { VideoLinks(it.songOfVideo + found, it.asked + song.id) }
                } catch (e: CancellationException) {
                    throw e
                } catch (_: Exception) {
                    // Offline or refused: the rest is asked the next time the list opens.
                    if (++failures >= FAILURES_BEFORE_STOPPING) return
                }
                delay(pauseMs)
            }
        } finally {
            Snapshot.withMutableSnapshot { isChecking = false }
        }
    }
}

/**
 * Video id to song id, only where it is certain which of the two is the music video: YouTube's answer names both, or
 * [knownType] fills in the one it leaves out.
 */
internal fun certainVideoLinks(
    counterparts: List<MusicVideoCounterpart>,
    knownType: (String) -> String?,
): Map<String, String> {
    val types = mutableMapOf<String, String>()
    counterparts.forEach { link ->
        (link.targetMusicVideoType ?: link.targetSong?.musicVideoType)?.takeIf(String::isNotBlank)?.let { types[link.targetVideoId] = it }
    }

    fun typeOf(id: String) = types[id] ?: knownType(id)
    return buildMap {
        counterparts.forEach { link ->
            val ids = listOf(link.sourceVideoId, link.targetVideoId)
            val video = ids.singleOrNull { isVideoType(typeOf(it)) } ?: return@forEach
            val song = ids.single { it != video }
            if (parseMusicVideoType(typeOf(song)) == MusicVideoType.ATV) put(video, song)
        }
    }
}

internal fun List<SongItem>.withoutLinkedVideos(songOfVideo: Map<String, String>): List<SongItem> {
    if (songOfVideo.isEmpty()) return this
    val ids = mapTo(hashSetOf(), SongItem::id)
    val hidden = songOfVideo.filter { (video, song) -> video in ids && song in ids }.keys
    return if (hidden.isEmpty()) this else filterNot { it.id in hidden }
}

/** [reordered] with the songs of [all] it lacks put back beside their neighbors, so hiding a video never loses its like. */
fun withHiddenLikes(
    reordered: List<SongItem>,
    all: List<SongItem>,
): List<SongItem> {
    val shown = reordered.mapTo(hashSetOf(), SongItem::id)
    val hidden = all.filterNot { it.id in shown }
    if (hidden.isEmpty()) return reordered
    val order = placeByNeighbors(reordered.map(SongItem::id), hidden.map(SongItem::id), all.map(SongItem::id))
    return (reordered + hidden).inOrderOf(order)
}

internal fun findLikedDoubles(
    songs: List<SongItem>,
    songOfVideo: Map<String, String>,
): List<LikedDouble> {
    val byId = songs.associateBy(SongItem::id)
    // One song can have more than one linked video: they form one group, the song first.
    val linked =
        songOfVideo.entries
            .filter { (video, song) -> video in byId && song in byId }
            .groupBy({ it.value }, { it.key })
            .map { (song, videos) -> LikedDouble((listOf(song) + videos).mapNotNull(byId::get), linked = true) }
    val place = songs.withIndex().associate { (index, song) -> song.id to index }
    val inLinked = linked.flatMap(LikedDouble::copies).mapTo(hashSetOf(), SongItem::id)
    val sameName =
        songs
            .filterNot { it.id in inLinked && it.id in songOfVideo } // a linked video already stands beside its song
            .map(::SongName)
            .filter { it.title.isNotBlank() }
            .groupBy(SongName::title)
            .values
            .filter { it.size > 1 }
            .flatMap(::groupByArtist)
            .map { group -> LikedDouble(group.map(SongName::song), linked = false) }

    fun List<LikedDouble>.inListOrder() = sortedBy { double -> double.copies.minOf { place.getValue(it.id) } }
    return linked.inListOrder() + sameName.inListOrder()
}

private class SongName(
    val song: SongItem,
) {
    val artists: Set<String>
    val title: String

    init {
        val credited = song.artists.map { artistKey(it.name) }.filterTo(mutableSetOf(), String::isNotBlank)
        val rest = MusicVideoMatcher.stripArtistPrefix(song.title, credited)
        // A video from a label's or fan's channel names the artist in its title: "Artist - Title".
        val parts = rest.split(ARTIST_TITLE_SEPARATOR, limit = 2).takeIf { it.size == 2 && song.isVideoSong && rest == song.title }
        artists = credited + listOfNotNull(parts?.first()?.let(::artistKey)?.takeIf(String::isNotBlank))
        title = MusicVideoMatcher.cleanCoreTitle(parts?.last() ?: rest)
    }
}

private val ARTIST_TITLE_SEPARATOR = Regex("""\s+[-–—]\s+""")

private fun artistKey(name: String): String =
    MusicVideoMatcher
        .normalizeName(name)
        .removeSuffix(" topic")
        .removeSuffix("vevo")
        .replace(" ", "")

/** Songs of one name, split into groups that share an artist (A with A and B, B with A and B: one group). */
private fun groupByArtist(songs: List<SongName>): List<List<SongName>> {
    val groups = mutableListOf<Pair<MutableSet<String>, MutableList<SongName>>>()
    songs.forEach { song ->
        val same = groups.filter { (artists, _) -> artists.any(song.artists::contains) }
        val artists = same.flatMapTo(song.artists.toMutableSet()) { it.first }
        val members = same.flatMapTo(mutableListOf()) { it.second }
        members += song
        groups.removeAll(same)
        groups += artists to members
    }
    return groups.map { it.second }.filter { it.size > 1 }
}
