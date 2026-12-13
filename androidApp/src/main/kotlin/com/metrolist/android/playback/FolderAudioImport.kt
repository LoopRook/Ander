package com.metrolist.android.playback

import android.content.Context
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.SystemClock
import android.provider.DocumentsContract
import com.metrolist.shared.db.MusicDatabase
import com.metrolist.shared.db.daos.FolderImportSongRow
import com.metrolist.shared.db.entities.KIND_DOWNLOAD
import com.metrolist.shared.storage.FolderAudioFile
import com.metrolist.shared.storage.FolderImportMatches
import com.metrolist.shared.storage.FolderImportProgressGate
import com.metrolist.shared.storage.FolderSong
import com.metrolist.shared.storage.matchFolderAudioFiles
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import timber.log.Timber
import java.util.Locale
import java.util.concurrent.atomic.AtomicLong

/**
 * Indexes audio that is already in the chosen folder as downloads. It never copies, moves or deletes a
 * file, and only records confident matches; the folder stays the source of truth.
 */
internal class FolderAudioImport(
    private val context: Context,
    private val database: MusicDatabase,
    private val audioCacheManager: AudioCacheManager,
) {
    data class Progress(
        val scannedFiles: Int,
        val totalFiles: Int,
        val savedSongs: Int,
        val totalMatches: Int,
        val saving: Boolean,
    )

    data class Result(
        val matchedSongs: Int,
        val savedSongs: Int,
        val unmatchedFiles: Int,
        val alreadyDownloadedFiles: Int,
        val duplicateFiles: Int,
    )

    private val _progress = MutableStateFlow<Progress?>(null)
    val progress: StateFlow<Progress?> = _progress.asStateFlow()
    private val importRun = AtomicLong()
    private val progressGate = FolderImportProgressGate()

    fun resetProgress() {
        importRun.incrementAndGet()
        progressGate.reset()
        _progress.value = null
    }

    suspend fun countAudioFiles(
        treeUri: String,
        limit: Int = 1,
    ): Int =
        withContext(Dispatchers.IO) {
            runCatching { collectAudioDocuments(Uri.parse(treeUri), limit).size }.getOrDefault(0)
        }

    suspend fun import(treeUri: String): Result =
        withContext(Dispatchers.IO) {
            val run = importRun.incrementAndGet()
            progressGate.reset()

            fun report(
                progress: Progress,
                force: Boolean = false,
            ) {
                if (importRun.get() != run) return
                if (!progressGate.shouldEmit(SystemClock.elapsedRealtime(), force)) return
                _progress.value = progress
            }

            report(Progress(0, 0, 0, 0, saving = false), force = true)
            val tree = Uri.parse(treeUri)
            val documents = collectAudioDocuments(tree, limit = null)
            // A document already bound to a download must never be matched to a second song.
            val indexedPaths =
                database
                    .dao()
                    .cachedAudioByLastAccessed(KIND_DOWNLOAD)
                    .mapTo(mutableSetOf()) { it.filePath }
            val pending = documents.filterNot { it.uri.toString() in indexedPaths }
            val alreadyIndexed = documents.size - pending.size
            val rows = database.dao().folderImportSongs()
            val rowsById = rows.associateBy(FolderImportSongRow::id)
            val downloadedIds = audioCacheManager.downloadedIds(rows.map { it.id })
            val songs =
                rows.map { row ->
                    FolderSong(
                        id = row.id,
                        title = row.customTitle?.takeIf(String::isNotBlank) ?: row.title,
                        artist = row.customArtist?.takeIf(String::isNotBlank) ?: row.artistNames.orEmpty(),
                        album = row.albumName,
                        durationSeconds = row.duration,
                        alreadyDownloaded = row.id in downloadedIds,
                    )
                }
            report(Progress(0, pending.size, 0, 0, saving = false), force = true)
            val files =
                pending.mapIndexed { index, document ->
                    currentCoroutineContext().ensureActive()
                    val file = readAudioFile(document)
                    report(
                        Progress(index + 1, pending.size, 0, 0, saving = false),
                        force = index == pending.lastIndex,
                    )
                    file
                }
            val matches = matchFolderAudioFiles(files, songs)
            val saved = saveMatches(matches, rowsById, pending.size) { progress -> report(progress) }
            report(
                Progress(
                    scannedFiles = pending.size,
                    totalFiles = pending.size,
                    savedSongs = saved,
                    totalMatches = matches.matches.size,
                    saving = true,
                ),
                force = true,
            )
            Result(
                matchedSongs = matches.matches.size,
                savedSongs = saved,
                unmatchedFiles = matches.unmatchedFileCount + (matches.matches.size - saved),
                alreadyDownloadedFiles = matches.alreadyDownloadedFileCount + alreadyIndexed,
                duplicateFiles = matches.duplicateFileCount,
            )
        }

    private suspend fun saveMatches(
        matches: FolderImportMatches,
        rowsById: Map<String, FolderImportSongRow>,
        totalFiles: Int,
        report: (Progress) -> Unit,
    ): Int {
        var saved = 0
        matches.matches.forEachIndexed { index, match ->
            currentCoroutineContext().ensureActive()
            val row = rowsById[match.songId]
            if (row != null) {
                val imported =
                    audioCacheManager.importFolderDownload(
                        songId = row.id,
                        title = row.customTitle?.takeIf(String::isNotBlank) ?: row.title,
                        artist = row.customArtist?.takeIf(String::isNotBlank) ?: row.artistNames.orEmpty(),
                        album = row.albumName,
                        thumbnailUrl = row.thumbnailUrl,
                        documentUri = match.file.documentUri,
                        mimeType = match.file.mimeType,
                        fileSize = match.file.sizeBytes,
                        lastModifiedMs = match.file.lastModifiedMs,
                    )
                if (imported) saved++
            }
            report(
                Progress(
                    scannedFiles = totalFiles,
                    totalFiles = totalFiles,
                    savedSongs = saved,
                    totalMatches = matches.matches.size,
                    saving = true,
                ),
            )
        }
        return saved
    }

    private fun readAudioFile(document: DocumentEntry): FolderAudioFile {
        var title: String? = null
        var artist: String? = null
        var album: String? = null
        var durationMs: Long? = null
        val retriever = MediaMetadataRetriever()
        try {
            retriever.setDataSource(context, document.uri)
            title = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_TITLE)
            artist =
                retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_ARTIST)
                    ?: retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_ALBUMARTIST)
            album = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_ALBUM)
            durationMs = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull()
        } catch (e: Exception) {
            // The name is still usable; never log document names.
            Timber.tag(TAG).d("Could not read tags from one folder file")
        } finally {
            val _ = runCatching { retriever.release() }
        }
        return FolderAudioFile(
            documentUri = document.uri.toString(),
            displayName = document.displayName,
            title = title,
            artist = artist,
            album = album,
            durationMs = durationMs,
            mimeType = document.mimeType,
            sizeBytes = document.sizeBytes,
            lastModifiedMs = document.lastModifiedMs,
        )
    }

    private suspend fun collectAudioDocuments(
        tree: Uri,
        limit: Int?,
    ): List<DocumentEntry> {
        val result = mutableListOf<DocumentEntry>()
        val visited = mutableSetOf<String>()

        suspend fun walk(
            parentDocumentId: String,
            depth: Int,
        ) {
            if (depth > MAX_DEPTH || (limit != null && result.size >= limit) || !visited.add(parentDocumentId)) return
            val children =
                DocumentsContract.buildChildDocumentsUriUsingTree(tree, parentDocumentId)
            context.contentResolver.query(children, PROJECTION, null, null, null)?.use { cursor ->
                while (cursor.moveToNext() && (limit == null || result.size < limit)) {
                    currentCoroutineContext().ensureActive()
                    val documentId = cursor.getString(COLUMN_DOCUMENT_ID) ?: continue
                    val displayName = cursor.getString(COLUMN_DISPLAY_NAME) ?: continue
                    val mimeType = cursor.getString(COLUMN_MIME_TYPE)
                    val sizeBytes = if (cursor.isNull(COLUMN_SIZE)) 0L else cursor.getLong(COLUMN_SIZE)
                    val lastModifiedMs = if (cursor.isNull(COLUMN_LAST_MODIFIED)) 0L else cursor.getLong(COLUMN_LAST_MODIFIED)
                    if (mimeType == DocumentsContract.Document.MIME_TYPE_DIR) {
                        if (!displayName.startsWith('.')) walk(documentId, depth + 1)
                    } else if (isAudioFile(displayName, mimeType)) {
                        result +=
                            DocumentEntry(
                                uri = DocumentsContract.buildDocumentUriUsingTree(tree, documentId),
                                displayName = displayName,
                                mimeType = mimeType,
                                sizeBytes = sizeBytes,
                                lastModifiedMs = lastModifiedMs,
                            )
                    }
                }
            }
        }

        walk(DocumentsContract.getTreeDocumentId(tree), 0)
        return result
    }

    private fun isAudioFile(
        displayName: String,
        mimeType: String?,
    ): Boolean =
        mimeType?.startsWith("audio/") == true ||
            mimeType == "application/ogg" ||
            displayName.substringAfterLast('.', "").lowercase(Locale.ROOT) in AUDIO_EXTENSIONS

    private data class DocumentEntry(
        val uri: Uri,
        val displayName: String,
        val mimeType: String?,
        val sizeBytes: Long,
        val lastModifiedMs: Long,
    )

    private companion object {
        const val TAG = "FolderAudioImport"
        const val MAX_DEPTH = 8
        val AUDIO_EXTENSIONS = setOf("opus", "m4a", "mp3", "flac", "ogg", "oga", "webm", "aac", "wav", "mka")
        const val COLUMN_DOCUMENT_ID = 0
        const val COLUMN_DISPLAY_NAME = 1
        const val COLUMN_MIME_TYPE = 2
        const val COLUMN_SIZE = 3
        const val COLUMN_LAST_MODIFIED = 4
        val PROJECTION =
            arrayOf(
                DocumentsContract.Document.COLUMN_DOCUMENT_ID,
                DocumentsContract.Document.COLUMN_DISPLAY_NAME,
                DocumentsContract.Document.COLUMN_MIME_TYPE,
                DocumentsContract.Document.COLUMN_SIZE,
                DocumentsContract.Document.COLUMN_LAST_MODIFIED,
            )
    }
}
