package com.metrolist.shared.storage

import kotlin.test.Test
import kotlin.test.assertEquals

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
}
