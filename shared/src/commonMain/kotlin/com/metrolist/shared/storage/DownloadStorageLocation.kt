package com.metrolist.shared.storage

/** Where a finished download is actually written. */
enum class DownloadDestination {
    CUSTOM_FOLDER,
    SHARED_MEDIA,
    PRIVATE_STORAGE,
}

const val DOWNLOAD_LOCATION_INTERNAL = "INTERNAL"
const val DOWNLOAD_LOCATION_SHARED_MEDIA = "SHARED_MEDIA"
const val DOWNLOAD_LOCATION_CUSTOM = "CUSTOM"

/**
 * The destination a download can actually use. A restored or reset setting may say CUSTOM while the
 * folder grant is gone, so the choice must fall back to private storage instead of pretending.
 */
fun downloadDestination(
    location: String,
    customTreeUri: String?,
): DownloadDestination =
    when {
        location == DOWNLOAD_LOCATION_CUSTOM && !customTreeUri.isNullOrBlank() -> DownloadDestination.CUSTOM_FOLDER
        location == DOWNLOAD_LOCATION_SHARED_MEDIA -> DownloadDestination.SHARED_MEDIA
        else -> DownloadDestination.PRIVATE_STORAGE
    }

/** The cacheLocation value that must be stored next to a download, matching the destination used. */
fun downloadCacheLocation(destination: DownloadDestination): String =
    when (destination) {
        DownloadDestination.CUSTOM_FOLDER -> "DOWNLOAD_$DOWNLOAD_LOCATION_CUSTOM"
        DownloadDestination.SHARED_MEDIA -> "DOWNLOAD_$DOWNLOAD_LOCATION_SHARED_MEDIA"
        DownloadDestination.PRIVATE_STORAGE -> "DOWNLOAD_$DOWNLOAD_LOCATION_INTERNAL"
    }

/** A custom folder that could not be written falls back to private storage; other destinations stay as requested. */
fun resolvedDownloadDestination(
    requested: DownloadDestination,
    folderWriteSucceeded: Boolean,
): DownloadDestination =
    if (requested == DownloadDestination.CUSTOM_FOLDER && !folderWriteSucceeded) {
        DownloadDestination.PRIVATE_STORAGE
    } else {
        requested
    }

/** The destination a stored download path belongs to, used to correct rows whose cacheLocation drifted. */
fun downloadDestinationForPath(
    path: String,
    customTreeUri: String?,
    sharedMediaDirectory: String?,
): DownloadDestination =
    when {
        path.startsWith("content://") -> {
            val treeId = contentTreeId(path)
            when {
                treeId != null && treeId == contentTreeId(customTreeUri.orEmpty()) -> DownloadDestination.CUSTOM_FOLDER

                contentAuthority(path) == "media" -> DownloadDestination.SHARED_MEDIA

                // Any other document URI came from a folder picked through the Storage Access Framework.
                else -> DownloadDestination.CUSTOM_FOLDER
            }
        }

        !sharedMediaDirectory.isNullOrBlank() && path.substringBeforeLast('/') == sharedMediaDirectory -> {
            DownloadDestination.SHARED_MEDIA
        }

        else -> {
            DownloadDestination.PRIVATE_STORAGE
        }
    }

private fun contentAuthority(uri: String): String = uri.removePrefix("content://").substringBefore('/')

// A tree URI is content://<authority>/tree/<tree document id>; a document URI inside it adds /document/<id>.
private fun contentTreeId(uri: String): String? {
    val marker = "/tree/"
    val start = uri.indexOf(marker)
    if (start < 0) return null
    return uri.substring(start + marker.length).substringBefore('/').takeIf(String::isNotEmpty)
}
