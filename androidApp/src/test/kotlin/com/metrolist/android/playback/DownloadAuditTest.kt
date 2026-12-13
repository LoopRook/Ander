package com.metrolist.android.playback

import androidx.room3.Room
import androidx.sqlite.driver.AndroidSQLiteDriver
import com.metrolist.shared.db.MusicDatabase
import com.metrolist.shared.db.entities.CachedAudioEntity
import com.metrolist.shared.db.entities.KIND_DOWNLOAD
import com.metrolist.shared.settings.Settings
import com.russhwolf.settings.MapSettings
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(manifest = Config.NONE, sdk = [33])
class DownloadAuditTest {
    @Test
    fun blankCustomFolderKeepsExternalFilesAndRepairsOnlyMetadata() =
        runBlocking {
            Settings.replaceSharedForTest(Settings(MapSettings()))
            val context = RuntimeEnvironment.getApplication()
            Settings.shared.downloadLocation = AudioCacheManager.LOCATION_CUSTOM
            Settings.shared.customDownloadPath = ""
            val database =
                Room
                    .inMemoryDatabaseBuilder(context, MusicDatabase::class.java)
                    .setDriver(AndroidSQLiteDriver())
                    .build()
            val privateFile =
                File(context.filesDir, "downloads/audit-private.opus").apply {
                    parentFile?.mkdirs()
                    writeBytes(ByteArray(2048))
                }
            val externalPath =
                "content://com.android.externalstorage.documents/tree/primary%3AMusic/document/primary%3AMusic%2Ftrack.opus"
            try {
                val rows =
                    listOf(
                        Triple("external", externalPath, "DOWNLOAD_CUSTOM"),
                        Triple("private", privateFile.path, "DOWNLOAD_CUSTOM"),
                    )
                for ((id, path, location) in rows) {
                    database.dao().upsert(
                        CachedAudioEntity(
                            songId = id,
                            title = id,
                            artist = "Artist",
                            filePath = path,
                            fileSize = 2048,
                            cachedAt = 1,
                            lastAccessedAt = 1,
                            cacheLocation = location,
                            kind = KIND_DOWNLOAD,
                        ),
                    )
                }
                val manager = AudioCacheManager(context, database)

                repeat(2) { assertTrue(manager.migrateDownloadsToConfiguredLocation()) }

                val external = checkNotNull(database.dao().cachedAudio("external"))
                assertEquals(externalPath, external.filePath)
                assertEquals("DOWNLOAD_CUSTOM", external.cacheLocation)
                val private = checkNotNull(database.dao().cachedAudio("private"))
                assertEquals(privateFile.path, private.filePath)
                assertEquals("DOWNLOAD_INTERNAL", private.cacheLocation)
                assertTrue(privateFile.exists())
            } finally {
                database.close()
                privateFile.delete()
                Settings.replaceSharedForTest(null)
            }
        }
}
