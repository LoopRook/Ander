package com.metrolist.shared.storage

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class DownloadStorageLocationTest {
    private val tree = "content://com.android.externalstorage.documents/tree/primary%3AMusic"
    private val document =
        "content://com.android.externalstorage.documents/tree/primary%3AMusic/document/primary%3AMusic%2Ftrack.opus"

    @Test
    fun `a chosen folder is used when its tree is known`() {
        val destination = downloadDestination(DOWNLOAD_LOCATION_CUSTOM, tree)

        assertEquals(DownloadDestination.CUSTOM_FOLDER, destination)
        assertEquals("DOWNLOAD_CUSTOM", downloadCacheLocation(destination))
    }

    @Test
    fun `custom without a folder falls back to private storage and is recorded as internal`() {
        // A restored backup keeps the CUSTOM setting but drops the folder URI.
        for (missing in listOf(null, "", "   ")) {
            val destination = downloadDestination(DOWNLOAD_LOCATION_CUSTOM, missing)

            assertEquals(DownloadDestination.PRIVATE_STORAGE, destination)
            assertEquals("DOWNLOAD_INTERNAL", downloadCacheLocation(destination))
        }
    }

    @Test
    fun `internal and shared media keep their own locations`() {
        assertEquals(
            "DOWNLOAD_INTERNAL",
            downloadCacheLocation(downloadDestination(DOWNLOAD_LOCATION_INTERNAL, tree)),
        )
        assertEquals(
            "DOWNLOAD_SHARED_MEDIA",
            downloadCacheLocation(downloadDestination(DOWNLOAD_LOCATION_SHARED_MEDIA, tree)),
        )
    }

    @Test
    fun `a stored path identifies where the file really is`() {
        assertEquals(
            DownloadDestination.CUSTOM_FOLDER,
            downloadDestinationForPath(document, tree, "/storage/emulated/0/Music/Metrolist/Downloads"),
        )
        assertEquals(
            DownloadDestination.SHARED_MEDIA,
            downloadDestinationForPath(
                "content://media/external/audio/media/42",
                tree,
                "/storage/emulated/0/Music/Metrolist/Downloads",
            ),
        )
        assertEquals(
            DownloadDestination.SHARED_MEDIA,
            downloadDestinationForPath(
                "/storage/emulated/0/Music/Metrolist/Downloads/track.opus",
                tree,
                "/storage/emulated/0/Music/Metrolist/Downloads",
            ),
        )
        assertEquals(
            DownloadDestination.PRIVATE_STORAGE,
            downloadDestinationForPath("/data/user/0/app/files/downloads/id.webm", tree, "/storage/emulated/0/Music"),
        )
    }

    @Test
    fun `a folder write failure falls back to private storage only`() {
        assertEquals(
            DownloadDestination.PRIVATE_STORAGE,
            resolvedDownloadDestination(DownloadDestination.CUSTOM_FOLDER, folderWriteSucceeded = false),
        )
        assertEquals(
            DownloadDestination.CUSTOM_FOLDER,
            resolvedDownloadDestination(DownloadDestination.CUSTOM_FOLDER, folderWriteSucceeded = true),
        )
        assertEquals(
            DownloadDestination.SHARED_MEDIA,
            resolvedDownloadDestination(DownloadDestination.SHARED_MEDIA, folderWriteSucceeded = false),
        )
    }

    @Test
    fun `a document in another folder is still a custom folder file`() {
        val otherTree =
            "content://com.android.externalstorage.documents/tree/primary%3AMusic%2FOld/document/primary%3AMusic%2FOld%2Ftrack.opus"

        assertEquals(
            DownloadDestination.CUSTOM_FOLDER,
            downloadDestinationForPath(otherTree, tree, null),
        )
    }

    @Test
    fun `a broken custom folder is announced once per episode`() {
        val first = DownloadFolderFallbackState().onFallback()

        assertTrue(first.notify)
        assertTrue(first.state.notified)

        val second = first.state.onFallback()
        assertFalse(second.notify)
        assertTrue(second.state.notified)
    }

    @Test
    fun `a persisted notice survives a restart and a new folder re-arms it`() {
        // The saved latch means a revoked permission is not announced again on the next launch.
        assertFalse(DownloadFolderFallbackState(notified = true).onFallback().notify)

        val afterRepick = DownloadFolderFallbackState(notified = true).onFolderUsable()
        assertFalse(afterRepick.notified)
        assertTrue(afterRepick.onFallback().notify)
    }

    @Test
    fun `audit leaves every file alone when CUSTOM has no folder`() {
        val paths =
            listOf(
                document,
                "content://media/external/audio/media/42",
                "/data/user/0/app/files/downloads/id.webm",
            )
        for (path in paths) {
            assertEquals(DownloadAuditAction.KEEP, decision(path).action, path)
        }
        assertEquals("DOWNLOAD_CUSTOM", decision(document).actualLocation)
        assertEquals("DOWNLOAD_SHARED_MEDIA", decision("content://media/external/audio/media/42").actualLocation)
        assertEquals("DOWNLOAD_INTERNAL", decision("/data/user/0/app/files/downloads/id.webm").actualLocation)
    }

    @Test
    fun `audit keeps files when the custom tree is known but its grant is missing`() {
        // belongsToCustomTree parses the URI; a revoked grant must not turn into a move request.
        val decision = decision(document, treeUri = tree, belongsToCustomTree = true)

        assertEquals(DownloadAuditAction.KEEP, decision.action)
        assertEquals("DOWNLOAD_CUSTOM", decision.actualLocation)
    }

    @Test
    fun `audit moves files only when another destination is actually chosen`() {
        val otherTree =
            "content://com.android.externalstorage.documents/tree/primary%3AMusic%2FOld/document/primary%3AMusic%2FOld%2Ftrack.opus"
        assertEquals(DownloadAuditAction.MOVE_TO_DESTINATION, decision(otherTree, treeUri = tree).action)
        assertEquals(
            DownloadAuditAction.MOVE_TO_DESTINATION,
            decision(document, location = DOWNLOAD_LOCATION_SHARED_MEDIA).action,
        )
        assertEquals(
            DownloadAuditAction.KEEP,
            decision("content://media/external/audio/media/42", location = DOWNLOAD_LOCATION_SHARED_MEDIA).action,
        )
        assertEquals(
            DownloadAuditAction.KEEP,
            decision("/data/user/0/app/files/downloads/id.webm", location = DOWNLOAD_LOCATION_INTERNAL).action,
        )
    }

    private fun decision(
        path: String,
        location: String = DOWNLOAD_LOCATION_CUSTOM,
        treeUri: String? = "",
        belongsToCustomTree: Boolean = false,
    ): DownloadAuditDecision =
        downloadAuditDecision(
            filePath = path,
            configuredLocation = location,
            customTreeUri = treeUri,
            sharedMediaDirectory = SHARED_DIR,
            belongsToCustomTree = belongsToCustomTree,
        )

    private companion object {
        const val SHARED_DIR = "/storage/emulated/0/Music/Metrolist/Downloads"
    }
}
