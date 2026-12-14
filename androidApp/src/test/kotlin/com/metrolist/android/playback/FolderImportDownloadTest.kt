package com.metrolist.android.playback

import android.content.ContentProvider
import android.content.ContentValues
import android.database.Cursor
import android.net.Uri
import androidx.room3.Room
import androidx.sqlite.driver.AndroidSQLiteDriver
import com.metrolist.shared.db.MusicDatabase
import com.metrolist.shared.db.entities.CachedAudioEntity
import com.metrolist.shared.db.entities.KIND_CACHE
import com.metrolist.shared.db.entities.KIND_DOWNLOAD
import com.metrolist.shared.db.entities.SongEntity
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(manifest = Config.NONE, sdk = [33])
class FolderImportDownloadTest {
    @Test
    fun replacingACacheRowDeletesOnlyTheOldCacheFile() =
        runBlocking {
            val context = RuntimeEnvironment.getApplication()
            val database =
                Room
                    .inMemoryDatabaseBuilder(context, MusicDatabase::class.java)
                    .setDriver(AndroidSQLiteDriver())
                    .build()
            val cacheFile = File(context.cacheDir, "folder-import-cache.opus").apply { writeBytes(ByteArray(2048)) }
            val folderFile =
                File(context.filesDir, "folder-import/kept.opus").apply {
                    parentFile?.mkdirs()
                    writeBytes(ByteArray(2048))
                }
            try {
                database.dao().upsert(
                    CachedAudioEntity(
                        songId = "song",
                        title = "Title",
                        artist = "Artist",
                        filePath = cacheFile.path,
                        fileSize = 2048,
                        cachedAt = 1,
                        lastAccessedAt = 1,
                        cacheLocation = "INTERNAL",
                        kind = KIND_CACHE,
                    ),
                )
                val manager = AudioCacheManager(context, database)

                val imported =
                    manager.importFolderDownload(
                        songId = "song",
                        title = "Title",
                        artist = "Artist",
                        album = null,
                        thumbnailUrl = null,
                        documentUri = folderFile.path,
                        mimeType = "audio/ogg",
                        fileSize = 2048,
                        lastModifiedMs = 10,
                    )

                assertTrue(imported)
                assertFalse(cacheFile.exists())
                assertTrue(folderFile.exists())
                val entry = checkNotNull(database.dao().cachedAudio("song"))
                assertEquals(KIND_DOWNLOAD, entry.kind)
                assertEquals(folderFile.path, entry.filePath)
                assertEquals("DOWNLOAD_CUSTOM", entry.cacheLocation)
            } finally {
                database.close()
                cacheFile.delete()
                folderFile.parentFile?.deleteRecursively()
            }
        }

    @Test
    fun aDocumentAlreadyOwnedByAnotherSongIsNotRebound() =
        runBlocking {
            val context = RuntimeEnvironment.getApplication()
            val database =
                Room
                    .inMemoryDatabaseBuilder(context, MusicDatabase::class.java)
                    .setDriver(AndroidSQLiteDriver())
                    .build()
            val folderFile =
                File(context.filesDir, "folder-import/owned.opus").apply {
                    parentFile?.mkdirs()
                    writeBytes(ByteArray(2048))
                }
            try {
                database.dao().upsert(
                    CachedAudioEntity(
                        songId = "owner",
                        title = "Owner",
                        artist = "Artist",
                        filePath = folderFile.path,
                        fileSize = 2048,
                        cachedAt = 1,
                        lastAccessedAt = 1,
                        cacheLocation = "DOWNLOAD_CUSTOM",
                        kind = KIND_DOWNLOAD,
                    ),
                )
                val manager = AudioCacheManager(context, database)

                val imported =
                    manager.importFolderDownload(
                        songId = "other",
                        title = "Other",
                        artist = "Artist",
                        album = null,
                        thumbnailUrl = null,
                        documentUri = folderFile.path,
                        mimeType = "audio/ogg",
                        fileSize = 2048,
                        lastModifiedMs = 10,
                    )

                assertFalse(imported)
                assertNull(database.dao().cachedAudio("other"))
                assertEquals("owner", checkNotNull(database.dao().cachedAudio("owner")).songId)
                assertTrue(folderFile.exists())
            } finally {
                database.close()
                folderFile.parentFile?.deleteRecursively()
            }
        }

    @Test
    fun aContentCacheRowIsNeverDeleted() =
        runBlocking {
            val context = RuntimeEnvironment.getApplication()
            val database =
                Room
                    .inMemoryDatabaseBuilder(context, MusicDatabase::class.java)
                    .setDriver(AndroidSQLiteDriver())
                    .build()
            val folderFile =
                File(context.filesDir, "folder-import/content-cache.opus").apply {
                    parentFile?.mkdirs()
                    writeBytes(ByteArray(2048))
                }
            val provider = Robolectric.buildContentProvider(DeleteRecordingProvider::class.java).create("test.audio").get()
            try {
                database.dao().upsert(
                    CachedAudioEntity(
                        songId = "song",
                        title = "Title",
                        artist = "Artist",
                        filePath = "content://test.audio/cached-song",
                        fileSize = 2048,
                        cachedAt = 1,
                        lastAccessedAt = 1,
                        cacheLocation = "INTERNAL",
                        kind = KIND_CACHE,
                    ),
                )
                val manager = AudioCacheManager(context, database)

                val imported =
                    manager.importFolderDownload(
                        songId = "song",
                        title = "Title",
                        artist = "Artist",
                        album = null,
                        thumbnailUrl = null,
                        documentUri = folderFile.path,
                        mimeType = "audio/ogg",
                        fileSize = 2048,
                        lastModifiedMs = 10,
                    )

                assertTrue(imported)
                assertEquals(0, provider.deletes)
                assertTrue(folderFile.exists())
                assertEquals(folderFile.path, checkNotNull(database.dao().cachedAudio("song")).filePath)
            } finally {
                database.close()
                folderFile.parentFile?.deleteRecursively()
            }
        }

    @Test
    fun folderImportSongsExcludesLocalFiles() =
        runBlocking {
            val context = RuntimeEnvironment.getApplication()
            val database =
                Room
                    .inMemoryDatabaseBuilder(context, MusicDatabase::class.java)
                    .setDriver(AndroidSQLiteDriver())
                    .build()
            try {
                database.dao().insert(SongEntity(id = "local", title = "Local", isLocal = true))
                database.dao().insert(SongEntity(id = "stream", title = "Stream"))

                val ids = database.dao().folderImportSongs().map { it.id }

                assertEquals(listOf("stream"), ids)
            } finally {
                database.close()
            }
        }
}

internal class DeleteRecordingProvider : ContentProvider() {
    var deletes = 0
        private set

    override fun onCreate(): Boolean = true

    override fun query(
        uri: Uri,
        projection: Array<out String>?,
        selection: String?,
        selectionArgs: Array<out String>?,
        sortOrder: String?,
    ): Cursor? = null

    override fun getType(uri: Uri): String? = null

    override fun insert(
        uri: Uri,
        values: ContentValues?,
    ): Uri? = null

    override fun delete(
        uri: Uri,
        selection: String?,
        selectionArgs: Array<out String>?,
    ): Int {
        deletes++
        return 1
    }

    override fun update(
        uri: Uri,
        values: ContentValues?,
        selection: String?,
        selectionArgs: Array<out String>?,
    ): Int = 0
}
