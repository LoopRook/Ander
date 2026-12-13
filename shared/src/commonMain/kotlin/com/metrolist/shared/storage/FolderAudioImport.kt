package com.metrolist.shared.storage

import kotlin.math.abs

/** An audio document found in the chosen folder, with what its tags or name say about it. */
data class FolderAudioFile(
    val documentUri: String,
    val displayName: String,
    val title: String? = null,
    val artist: String? = null,
    val album: String? = null,
    val durationMs: Long? = null,
    val mimeType: String? = null,
    val sizeBytes: Long = 0L,
    val lastModifiedMs: Long = 0L,
)

/** The library side of a folder match. */
data class FolderSong(
    val id: String,
    val title: String,
    val artist: String,
    val album: String? = null,
    val durationSeconds: Int = 0,
    val alreadyDownloaded: Boolean = false,
)

data class FolderImportMatch(
    val songId: String,
    val file: FolderAudioFile,
)

data class FolderImportMatches(
    val matches: List<FolderImportMatch>,
    val unmatchedFileCount: Int,
    val alreadyDownloadedFileCount: Int,
    val duplicateFileCount: Int,
)

private const val DURATION_TOLERANCE_MS = 3_000L

/**
 * Matches folder files to library songs by normalised title and artist, narrowing by duration when the
 * song has one. Only a single confident candidate is accepted; anything ambiguous is left for a person.
 */
fun matchFolderAudioFiles(
    files: List<FolderAudioFile>,
    songs: List<FolderSong>,
): FolderImportMatches {
    val byTitleAndArtist = songs.groupBy { songKey(it.title, it.artist) }
    val claimed = mutableSetOf<String>()
    val matches = mutableListOf<FolderImportMatch>()
    var unmatched = 0
    var alreadyDownloaded = 0
    var duplicates = 0

    for (file in files.sortedBy { it.documentUri }) {
        val identity =
            file.identity() ?: run {
                unmatched++
                continue
            }
        val candidates = byTitleAndArtist[identity.key].orEmpty()
        val withinDuration =
            if (file.durationMs == null) {
                candidates
            } else {
                candidates.filter { song ->
                    song.durationSeconds <= 0 ||
                        abs(song.durationSeconds * 1_000L - file.durationMs) <= DURATION_TOLERANCE_MS
                }
            }
        val song = withinDuration.singleOrNull()
        when {
            song == null -> {
                unmatched++
            }

            song.alreadyDownloaded -> {
                alreadyDownloaded++
            }

            song.id in claimed -> {
                duplicates++
            }

            else -> {
                claimed += song.id
                matches += FolderImportMatch(song.id, file)
            }
        }
    }
    return FolderImportMatches(
        matches = matches,
        unmatchedFileCount = unmatched,
        alreadyDownloadedFileCount = alreadyDownloaded,
        duplicateFileCount = duplicates,
    )
}

/** Lowercase, replace punctuation with spaces and collapse runs of whitespace. */
internal fun normalizeFolderMatchText(value: String): String =
    buildString(value.length) {
        var pendingSpace = false
        for (character in value) {
            if (character.isLetterOrDigit()) {
                if (pendingSpace && isNotEmpty()) append(' ')
                append(character.lowercaseChar())
                pendingSpace = false
            } else {
                pendingSpace = true
            }
        }
    }

private data class FileIdentity(
    val key: String,
)

private fun FolderAudioFile.identity(): FileIdentity? {
    val taggedTitle = title?.takeIf(String::isNotBlank)
    val taggedArtist = artist?.takeIf(String::isNotBlank)
    val titleText: String
    val artistText: String
    if (taggedTitle != null && taggedArtist != null) {
        titleText = taggedTitle
        artistText = taggedArtist
    } else {
        val baseName = displayName.substringBeforeLast('.', displayName).trim()
        val separator = baseName.indexOf(" - ")
        if (separator <= 0) return null
        artistText = baseName.substring(0, separator)
        titleText = baseName.substring(separator + 3)
    }
    val title = normalizeFolderMatchText(titleText)
    val artist = normalizeFolderMatchText(artistText)
    if (title.isEmpty() || artist.isEmpty()) return null
    return FileIdentity(songKey(title, artist))
}

private fun songKey(
    title: String,
    artist: String,
): String = "${normalizeFolderMatchText(title)}\u0000${normalizeFolderMatchText(artist)}"
