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
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlin.coroutines.CoroutineContext

/** The owner's queue as it was when a Full song began. [wasPlaying] is also in [state] (`playWhenReady`). */
@Serializable
internal data class KeptQueueRecord(
    val version: Int = 1,
    val wasPlaying: Boolean,
    val state: PersistPlayerState,
    /** When it was kept (ms since 1970). Older than the normal saved queue at the next start means it is ignored. */
    val savedAtMs: Long = 0L,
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
 * write, and nothing writes after it. A failed write is tried again a few times; a newer request ends the retries. One
 * instance serves the whole process ([shared]), so a recreated service sees the same pending writes.
 */
internal class KeptQueueStorage(
    private val io: CoroutineScope,
    private val sink: (String) -> Unit,
    private val retryDelayMs: Long = 500L,
    private val maxTries: Int = 5,
) {
    private sealed interface Op {
        data class Write(
            val record: KeptQueueRecord,
        ) : Op

        data object Clear : Op
    }

    private val lock = Any()
    private var pending: Op? = null
    private var running = false
    private var worker: Job? = null

    /** True when the last request could not be written after all tries. Restore then relies on the saved times. */
    @Volatile
    var lastFailed = false
        private set

    fun write(record: KeptQueueRecord) = submit(Op.Write(record))

    fun clear() = submit(Op.Clear)

    private fun submit(op: Op) {
        val start =
            synchronized(lock) {
                pending = op
                if (running) {
                    false
                } else {
                    running = true
                    true
                }
            }
        if (start) {
            val job = io.launch { drain() }
            synchronized(lock) { if (running) worker = job }
        }
    }

    private suspend fun drain() {
        while (true) {
            val op =
                synchronized(lock) {
                    val next = pending
                    pending = null
                    if (next == null) running = false
                    next
                } ?: return
            apply(op)
        }
    }

    private suspend fun apply(op: Op) {
        val text =
            runCatching { if (op is Op.Write) encodeKeptQueue(op.record) else "" }
                .getOrElse {
                    lastFailed = true
                    return
                }
        repeat(maxTries) {
            if (synchronized(lock) { pending != null }) return // a newer request has come: this one is out of date
            try {
                sink(text)
                lastFailed = false
                return
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                lastFailed = true
                delay(retryDelayMs)
            }
        }
    }

    /** Returns when nothing is waiting or being written. */
    suspend fun awaitIdle() {
        val job = synchronized(lock) { if (running) worker else null }
        job?.join()
    }

    companion object {
        val shared: KeptQueueStorage by lazy {
            KeptQueueStorage(CoroutineScope(SupervisorJob() + Dispatchers.IO), { Settings.shared.metroloopKeptQueueJson = it })
        }
    }
}

internal class AndroidFullSongHost(
    private val storage: KeptQueueStorage,
    /** Runs the heavy preparation of a return and the main-thread commit. */
    private val scope: CoroutineScope,
    private val prepareContext: CoroutineContext = Dispatchers.Default,
    /** The owner's queue as saved state, whatever the "Remember queue" setting says; null when there is none. */
    private val snapshot: () -> PersistPlayerState?,
    /** What the coordinator holds live that a saved state cannot (paging, radio continuation); kept for a return in this process. */
    private val liveSession: () -> Any?,
    private val queueKeys: () -> List<Long>,
    /** Replaces the queue with the one song, repeat off, no autoplay. */
    private val playOne: (SongItem) -> Unit,
    /** The ordinary song play, as a tap on a song does it. */
    private val playNormal: (SongItem) -> Unit,
    /** Off the main thread: turns the kept state into what [commit] needs. */
    private val prepare: (PersistPlayerState) -> Any,
    /** On the main thread: puts the kept queue back at its index and position; plays only when asked. */
    private val commit: (prepared: Any, state: PersistPlayerState, play: Boolean, live: Any?, afterFailure: Boolean) -> Unit,
    /** Adds songs behind the live queue without interrupting what plays. */
    private val appendToLive: (List<SongItem>) -> Unit,
    /** The one-song queue changed under us. */
    private val queueEdited: () -> Unit,
    private val persistQueue: () -> Boolean = { Settings.shared.persistentQueue },
    private val clockMs: () -> Long = System::currentTimeMillis,
) : FullSongHost {
    private var kept: KeptQueueRecord? = null
    private var keptLive: Any? = null

    @Volatile
    private var returningNow = false

    // The keys of the one-song queue this host made. Null while we are changing the queue ourselves, and when no Full song is on.
    private var expected: List<Long>? = null

    override val hasQueue: Boolean get() = queueKeys().isNotEmpty()

    override val returning: Boolean get() = returningNow

    override fun keepQueue(wasPlaying: Boolean) {
        val state = snapshot() ?: return
        val record =
            KeptQueueRecord(
                wasPlaying = wasPlaying,
                state = state.copy(playWhenReady = wasPlaying, playbackState = if (wasPlaying) 3 else 1),
                savedAtMs = clockMs(),
            )
        kept = record
        keptLive = liveSession()
        // The owner turned the saved queue off: nothing of theirs is written, so a killed app does not bring it back.
        if (persistQueue()) storage.write(record)
    }

    override fun playFullSong(song: SongItem): Boolean {
        expected = null
        val before = queueKeys()
        playOne(song)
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
        val record = kept
        val live = keptLive
        kept = null
        keptLive = null
        if (record == null) {
            storage.clear()
            return
        }
        returningNow = true
        val keysAtStart = queueKeys()
        scope.launch {
            try {
                val prepared = withContext(prepareContext) { prepare(record.state) }
                // The owner changed the queue while it was prepared: their choice wins, and the kept copy is done with.
                if (queueKeys() == keysAtStart) commit(prepared, record.state, play, live, afterFailure)
                storage.clear()
            } catch (e: CancellationException) {
                throw e // the service is going away: the kept queue stays in storage and comes back at the next start
            } catch (e: Exception) {
                // Could not put it back now: it stays in storage for the next start.
            } finally {
                returningNow = false
            }
        }
    }

    override fun dropKept() {
        expected = null
        kept = null
        keptLive = null
        storage.clear()
    }

    override fun mergeKept() {
        expected = null
        val record = kept
        kept = null
        keptLive = null
        if (record != null) appendToLive(songsFromCurrentOnward(record.state))
        storage.clear()
    }

    override fun queueChangedSinceMade(): Boolean {
        val watching = expected ?: return false
        return fullSongQueueChanged(watching, queueKeys())
    }

    /** Every change of the queue's entries comes here; any change we did not make drops the kept queue. */
    fun onQueueKeys(keys: List<Long>) {
        val watching = expected ?: return
        if (!fullSongQueueChanged(watching, keys)) return
        expected = null
        queueEdited()
    }
}
