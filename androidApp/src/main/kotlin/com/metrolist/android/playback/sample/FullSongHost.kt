/*
 * MetroLoop (Metrolist fork), GPL-3.0.
 * T87: the Android side of Full song. Keeps the owner's queue aside (in memory and in storage), watches the one-song queue
 * for changes, and hands the queue back. The decisions are made in shared (`FullSong.kt`); this only does what it is told.
 * The rule above all: a Full song never costs the owner their queue.
 */

package com.metrolist.android.playback.sample

import com.metrolist.android.models.PersistPlayerState
import com.metrolist.android.models.playbackPersistenceJson
import com.metrolist.shared.model.SongItem
import com.metrolist.shared.settings.Settings
import com.metrolist.shared.ui.metroloop.home.sound.FullSongHost
import com.metrolist.shared.ui.metroloop.home.sound.fullSongQueueChanged
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.serialization.Serializable
import kotlin.coroutines.CoroutineContext

/** The owner's queue as it was when a Full song began. [wasPlaying] is also in [state] (`playWhenReady`). Its time is `state.savedAtMs`. */
@Serializable
internal data class KeptQueueRecord(
    val version: Int = 1,
    val wasPlaying: Boolean,
    val state: PersistPlayerState,
)

internal fun encodeKeptQueue(record: KeptQueueRecord): String = playbackPersistenceJson.encodeToString(KeptQueueRecord.serializer(), record)

/** A kept queue that cannot be read, is from another version, or holds no songs is ignored (null). */
internal fun decodeKeptQueue(raw: String): KeptQueueRecord? =
    runCatching { playbackPersistenceJson.decodeFromString(KeptQueueRecord.serializer(), raw) }
        .getOrNull()
        ?.takeIf { it.version == 1 && (it.state.queueSnapshot?.displayedItems ?: it.state.queueSongs).isNotEmpty() }

/** The kept queue from its current song onward, in the owner's (displayed) order: what joins a Full song when casting starts. */
internal fun songsFromCurrentOnward(state: PersistPlayerState): List<SongItem> {
    val songs = state.queueSnapshot?.displayedItems?.takeIf { it.isNotEmpty() } ?: state.queueSongs
    return songs.drop(state.currentMediaItemIndex.coerceIn(0, songs.size))
}

/**
 * Reads the kept queue left by a killed app and clears it from storage, whatever it holds: it is used once or not at all.
 * Waits for writes still in flight in this process first, so a queue that was dropped a moment ago cannot come back. An
 * unreadable storage is treated as empty (the normal saved queue is then used). Call off the main thread.
 */
internal suspend fun takeKeptQueue(
    storage: KeptQueueStorage = KeptQueueStorage.shared,
    read: () -> String = { Settings.shared.metroloopKeptQueueJson },
    clear: () -> Unit = { Settings.shared.metroloopKeptQueueJson = "" },
): KeptQueueRecord? {
    storage.awaitIdle()
    val raw = runCatching(read).getOrDefault("")
    if (raw.isBlank()) return null
    runCatching(clear)
    return decodeKeptQueue(raw)
}

/**
 * Writes the kept queue, latest request wins: only the newest request is written, so a clear can never wait behind an older
 * write. A failed request is tried again a few times (a newer request ends the retries) and then remembered in [failed];
 * [retryFailed] (called at the next normal save) tries it once more. One instance serves the whole process ([shared]).
 */
internal class KeptQueueStorage(
    private val io: CoroutineScope,
    private val sink: (String) -> Unit,
    private val retryDelayMs: Long = 500L,
    private val maxTries: Int = 5,
) {
    private val lock = Any()
    private var pending: String? = null // the text to write; "" clears
    private var running = false
    private var worker: Job? = null

    @Volatile
    var failed: String? = null
        private set

    fun write(record: KeptQueueRecord) {
        submit(runCatching { encodeKeptQueue(record) }.getOrNull() ?: return)
    }

    fun clear() = submit("")

    fun retryFailed() {
        failed?.let { text -> if (synchronized(lock) { pending == null }) submit(text) }
    }

    private fun submit(text: String) {
        val job =
            synchronized(lock) {
                pending = text
                if (running) {
                    null
                } else {
                    running = true
                    io.launch(start = CoroutineStart.LAZY) { drain() }.also { worker = it }
                }
            }
        job?.start()
    }

    private suspend fun drain() {
        while (true) {
            val text =
                synchronized(lock) {
                    val next = pending
                    pending = null
                    if (next == null) running = false
                    next
                } ?: return
            var tries = 0
            while (tries < maxTries) {
                if (tries > 0 && synchronized(lock) { pending != null }) break // a newer request has come
                try {
                    sink(text)
                    failed = null
                    break
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    failed = text
                    tries++
                    delay(retryDelayMs)
                }
            }
        }
    }

    /** Returns when nothing is waiting or being written. */
    suspend fun awaitIdle() {
        while (true) {
            val job = synchronized(lock) { if (running) worker else return }
            if (job == null || job.isCompleted) return
            job.join()
        }
    }

    companion object {
        val shared: KeptQueueStorage by lazy {
            KeptQueueStorage(CoroutineScope(SupervisorJob() + Dispatchers.IO), { Settings.shared.metroloopKeptQueueJson = it })
        }
    }
}

/**
 * The Android side of Full song. The owner's queue cannot change during a Full song, so it is prepared (decoded, filtered)
 * off the main thread as soon as it is kept, and the return is one synchronous step on the main thread with no gap: nothing
 * (a second Full song, a cast, a clip, a pause) can land in the middle. If the result is not ready yet it is prepared right
 * there; a rare short hitch is better than a lost queue. The kept copy is forgotten, and storage cleared, only after the
 * queue is really back.
 */
internal class AndroidFullSongHost(
    private val storage: KeptQueueStorage,
    private val scope: CoroutineScope,
    private val prepareContext: CoroutineContext = Dispatchers.Default,
    /** The owner's queue as saved state (stamped with its time), whatever the "Remember queue" setting says; null when there is none. */
    private val snapshot: () -> PersistPlayerState?,
    /** What the coordinator holds live that a saved state cannot (paging, radio continuation); kept for a return in this process. */
    private val liveSession: () -> Any?,
    private val queueKeys: () -> List<Long>,
    /** Replaces the queue with the one song, repeat off, no autoplay. */
    private val playOne: (SongItem) -> Unit,
    /** The ordinary song play, as a tap on a song does it. */
    private val playNormal: (SongItem) -> Unit,
    /** Turns the kept state into what [commit] needs (decodes and filters thousands of songs). */
    private val prepare: (PersistPlayerState) -> Any,
    /** The saved songs as they are, when [prepare] fails twice; null when there are none. */
    private val rawPrepared: (PersistPlayerState) -> Any?,
    /**
     * Main thread. Puts the kept queue back at its index and position, plays only when asked. False, with nothing touched (the
     * player is not stopped), when the prepared queue is empty or could not be put back.
     */
    private val commit: (prepared: Any, play: Boolean, live: Any?, afterFailure: Boolean) -> Boolean,
    /** Adds songs behind the live queue without interrupting what plays. */
    private val appendToLive: (List<SongItem>) -> Unit,
    /** The one-song queue changed under us. */
    private val queueEdited: () -> Unit,
    private val persistQueue: () -> Boolean = { Settings.shared.persistentQueue },
) : FullSongHost {
    private class Kept(
        val record: KeptQueueRecord,
        val live: Any?,
    ) {
        @Volatile
        var prepared: Any? = null
    }

    private var kept: Kept? = null

    // The keys of the one-song queue this host made. Replaced only when a play has really replaced the queue.
    private var expected: List<Long>? = null
    private var changing = false

    override val hasQueue: Boolean get() = queueKeys().isNotEmpty()

    override fun keepQueue(wasPlaying: Boolean) {
        val state = snapshot() ?: return
        val record =
            KeptQueueRecord(
                wasPlaying = wasPlaying,
                state = state.copy(playWhenReady = wasPlaying, playbackState = if (wasPlaying) 3 else 1),
            )
        val held = Kept(record, liveSession()).also { kept = it }
        scope.launch(prepareContext) { held.prepared = runCatching { prepare(record.state) }.getOrNull() }
        // The owner turned the saved queue off: nothing of theirs is written, so a killed app does not bring it back.
        if (persistQueue()) storage.write(record)
    }

    override fun playFullSong(song: SongItem): Boolean {
        val before = queueKeys()
        changing = true
        try {
            playOne(song)
        } finally {
            changing = false
        }
        val after = queueKeys()
        if (after.isEmpty() || after == before) return false
        expected = after
        return true
    }

    override fun playNormally(song: SongItem) {
        expected = null
        playNormal(song)
    }

    override fun returnKept(
        play: Boolean,
        afterFailure: Boolean,
    ) {
        expected = null
        val held = kept
        if (held == null) {
            storage.clear()
            return
        }
        val state = held.record.state
        // The held result, else prepared here (twice if it throws), else the saved songs as they are. The first that is a
        // non-empty queue wins; until then nothing is stopped.
        val candidates =
            sequenceOf(
                { held.prepared },
                { runCatching { prepare(state) }.getOrNull() },
                { runCatching { prepare(state) }.getOrNull() },
                { runCatching { rawPrepared(state) }.getOrNull() },
            )
        val back = candidates.mapNotNull { it() }.any { commit(it, play, held.live, afterFailure) }
        if (!back) return // the record stays, in memory and in storage
        kept = null
        storage.clear()
    }

    override fun dropKept() {
        expected = null
        kept = null
        storage.clear()
    }

    override fun mergeKept() {
        expected = null
        val held = kept
        kept = null
        if (held != null) appendToLive(songsFromCurrentOnward(held.record.state))
        storage.clear()
    }

    override fun queueChangedSinceMade(): Boolean {
        val watching = expected ?: return false
        return !changing && fullSongQueueChanged(watching, queueKeys())
    }

    /** Every change of the queue's entries comes here; any change we did not make drops the kept queue. */
    fun onQueueKeys(keys: List<Long>) {
        val watching = expected ?: return
        if (changing || !fullSongQueueChanged(watching, keys)) return
        expected = null
        queueEdited()
    }
}
