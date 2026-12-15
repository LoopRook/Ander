/*
 * MetroLoop (Metrolist fork), GPL-3.0.
 * T87: the Android side of Full song. Keeps the owner's queue aside (in memory and in storage), watches the one-song queue
 * for changes, and hands the queue back. The decisions are made in shared (`FullSong.kt`); this only does what it is told.
 */

package com.metrolist.android.playback.sample

import com.metrolist.android.models.PersistPlayerState
import com.metrolist.android.models.playbackPersistenceJson
import com.metrolist.shared.model.SongItem
import com.metrolist.shared.settings.Settings
import com.metrolist.shared.ui.metroloop.home.sound.FullSongHost
import com.metrolist.shared.ui.metroloop.home.sound.fullSongQueueChanged
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.launch
import kotlinx.serialization.Serializable

/** The owner's queue as it was when a Full song began. [wasPlaying] is also in [state] (`playWhenReady`). */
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

/**
 * Reads the kept queue left by a killed app and clears it from storage, whatever it holds: it is used once or not at all.
 * Call off the main thread. A corrupt blob is cleared and ignored.
 */
internal fun takeKeptQueue(): KeptQueueRecord? {
    val raw = Settings.shared.metroloopKeptQueueJson
    if (raw.isBlank()) return null
    Settings.shared.metroloopKeptQueueJson = ""
    return decodeKeptQueue(raw)
}

/** Writes in the order asked, off the main thread. A null record clears the stored queue. */
internal class KeptQueueStorage(
    io: CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.IO),
    private val write: (String) -> Unit = { Settings.shared.metroloopKeptQueueJson = it },
) {
    private val writes = Channel<KeptQueueRecord?>(Channel.UNLIMITED)

    init {
        io.launch {
            for (record in writes) {
                runCatching { write(record?.let(::encodeKeptQueue).orEmpty()) }
            }
        }
    }

    fun write(record: KeptQueueRecord) {
        writes.trySend(record)
    }

    fun clear() {
        writes.trySend(null)
    }

    /** Pending writes still finish. */
    fun close() {
        writes.close()
    }
}

internal class AndroidFullSongHost(
    private val storage: KeptQueueStorage,
    /** The owner's queue as saved state, whatever the "Remember queue" setting says; null when there is none. */
    private val snapshot: () -> PersistPlayerState?,
    private val queueKeys: () -> List<Long>,
    /** Replaces the queue with the one song, repeat off, no autoplay. */
    private val playOne: (SongItem) -> Unit,
    private val playNormal: (SongItem) -> Unit,
    /** Puts the kept queue back in the player at its index and position; plays only when asked. */
    private val restore: (PersistPlayerState, Boolean) -> Unit,
    /** The one-song queue changed under us. */
    private val queueEdited: () -> Unit,
    private val persistQueue: () -> Boolean = { Settings.shared.persistentQueue },
) : FullSongHost {
    private var kept: KeptQueueRecord? = null

    // The keys of the one-song queue this host made. Null while we are changing the queue ourselves, and when no Full song is on.
    private var expected: List<Long>? = null

    override val hasQueue: Boolean get() = queueKeys().isNotEmpty()

    override fun keepQueue(wasPlaying: Boolean) {
        val state = snapshot() ?: return
        val record =
            KeptQueueRecord(
                wasPlaying = wasPlaying,
                state = state.copy(playWhenReady = wasPlaying, playbackState = if (wasPlaying) 3 else 1),
            )
        kept = record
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

    override fun returnKept(play: Boolean) {
        expected = null
        val record = kept
        kept = null
        storage.clear()
        if (record != null) restore(record.state, play)
    }

    override fun dropKept() {
        expected = null
        kept = null
        storage.clear()
    }

    override fun shutdown() {
        expected = null
        storage.close()
    }

    /** Every change of the queue's entries comes here; any change we did not make drops the kept queue. */
    fun onQueueKeys(keys: List<Long>) {
        val watching = expected ?: return
        if (!fullSongQueueChanged(watching, keys)) return
        expected = null
        queueEdited()
    }
}
