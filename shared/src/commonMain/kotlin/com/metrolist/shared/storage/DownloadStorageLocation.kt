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
            // MediaStore audio stays shared media; every other document URI came from the Storage Access Framework.
            if (contentAuthority(path) == "media") {
                DownloadDestination.SHARED_MEDIA
            } else {
                DownloadDestination.CUSTOM_FOLDER
            }
        }

        !sharedMediaDirectory.isNullOrBlank() &&
            path.substringBeforeLast('/') == sharedMediaDirectory.trimEnd('/') -> {
            DownloadDestination.SHARED_MEDIA
        }

        else -> {
            DownloadDestination.PRIVATE_STORAGE
        }
    }

private fun contentAuthority(uri: String): String = uri.removePrefix("content://").substringBefore('/')

/**
 * A broken custom folder is reported once, not once per song. The caller persists [notified] so a
 * restart does not repeat the notice; a successful folder write or a new folder choice resets it.
 */
data class DownloadFolderFallbackState(
    val notified: Boolean = false,
) {
    data class Decision(
        val state: DownloadFolderFallbackState,
        val notify: Boolean,
    )

    fun onFallback(): Decision =
        if (notified) {
            Decision(this, notify = false)
        } else {
            Decision(DownloadFolderFallbackState(notified = true), notify = true)
        }

    fun onFolderUsable(): DownloadFolderFallbackState = DownloadFolderFallbackState(notified = false)
}

enum class DownloadAuditAction {
    KEEP,
    MOVE_TO_DESTINATION,
}

data class DownloadAuditDecision(
    val action: DownloadAuditAction,
    val actualLocation: String,
)

/**
 * Decides what the storage audit may do with one stored download.
 *
 * CUSTOM without a folder URI means the folder is unknown: keep every file where it is and only repair
 * metadata. A row that is already in the configured destination is likewise kept. This is what stops the
 * startup audit from moving or deleting readable external files the user never asked to move.
 */
fun downloadAuditDecision(
    filePath: String,
    configuredLocation: String,
    customTreeUri: String?,
    sharedMediaDirectory: String?,
    belongsToCustomTree: Boolean,
): DownloadAuditDecision {
    val actualDestination = downloadDestinationForPath(filePath, customTreeUri, sharedMediaDirectory)
    val actualLocation = downloadCacheLocation(actualDestination)
    val target = downloadDestination(configuredLocation, customTreeUri)
    val customFolderUnknown = configuredLocation == DOWNLOAD_LOCATION_CUSTOM && customTreeUri.isNullOrBlank()
    val action =
        when {
            customFolderUnknown -> {
                DownloadAuditAction.KEEP
            }

            target == DownloadDestination.CUSTOM_FOLDER -> {
                if (belongsToCustomTree) DownloadAuditAction.KEEP else DownloadAuditAction.MOVE_TO_DESTINATION
            }

            actualDestination == target -> {
                DownloadAuditAction.KEEP
            }

            else -> {
                DownloadAuditAction.MOVE_TO_DESTINATION
            }
        }
    return DownloadAuditDecision(action, actualLocation)
}
