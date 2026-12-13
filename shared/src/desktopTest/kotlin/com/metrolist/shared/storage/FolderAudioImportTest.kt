package com.metrolist.shared.storage

import kotlin.test.Test
import kotlin.test.assertEquals

class FolderAudioImportTest {
    private val songA = FolderSong(id = "a", title = "First Song", artist = "Artist One", durationSeconds = 200)
    private val songB = FolderSong(id = "b", title = "Second Song", artist = "Artist Two", durationSeconds = 180)
    private val songC = FolderSong(id = "c", title = "Third Song", artist = "Artist One", durationSeconds = 240)

    private fun file(
        name: String,
        title: String? = null,
        artist: String? = null,
        durationMs: Long? = null,
        uri: String = "content://tree/document/$name",
    ) = FolderAudioFile(
        documentUri = uri,
        displayName = name,
        title = title,
        artist = artist,
        durationMs = durationMs,
    )

    @Test
    fun `unique tags match one song`() {
        val result =
            matchFolderAudioFiles(
                listOf(file("anything.opus", title = "First Song", artist = "Artist One", durationMs = 200_500)),
                listOf(songA, songB, songC),
            )

        assertEquals(listOf("a"), result.matches.map { it.songId })
        assertEquals(0, result.unmatchedFileCount)
    }

    @Test
    fun `file name artist and title is the fallback when tags are missing`() {
        val result =
            matchFolderAudioFiles(
                listOf(file("Artist Two - Second Song.m4a")),
                listOf(songA, songB),
            )

        assertEquals(listOf("b"), result.matches.map { it.songId })
    }

    @Test
    fun `tags win over a misleading file name`() {
        val result =
            matchFolderAudioFiles(
                listOf(file("Artist One - First Song.opus", title = "Unknown Song", artist = "Nobody")),
                listOf(songA, songB),
            )

        assertEquals(emptyList(), result.matches.map { it.songId })
        assertEquals(1, result.unmatchedFileCount)
    }

    @Test
    fun `two songs with the same title and artist are ambiguous without a duration`() {
        val twin = songA.copy(id = "a-remaster")
        val result =
            matchFolderAudioFiles(
                listOf(file("x.opus", title = "First Song", artist = "Artist One")),
                listOf(songA, twin),
            )

        assertEquals(emptyList(), result.matches.map { it.songId })
        assertEquals(1, result.unmatchedFileCount)
    }

    @Test
    fun `duration picks one of two songs with the same title and artist`() {
        val twin = songA.copy(id = "a-remaster", durationSeconds = 260)
        val result =
            matchFolderAudioFiles(
                listOf(file("x.opus", title = "First Song", artist = "Artist One", durationMs = 201_000)),
                listOf(songA, twin),
            )

        assertEquals(listOf("a"), result.matches.map { it.songId })
    }

    @Test
    fun `a duration more than three seconds away is rejected`() {
        val result =
            matchFolderAudioFiles(
                listOf(file("x.opus", title = "First Song", artist = "Artist One", durationMs = 204_000)),
                listOf(songA),
            )

        assertEquals(emptyList(), result.matches.map { it.songId })
        assertEquals(1, result.unmatchedFileCount)
    }

    @Test
    fun `songs already downloaded are skipped without being called unmatched`() {
        val result =
            matchFolderAudioFiles(
                listOf(file("x.opus", title = "First Song", artist = "Artist One", durationMs = 200_000)),
                listOf(songA.copy(alreadyDownloaded = true), songB),
            )

        assertEquals(emptyList(), result.matches.map { it.songId })
        assertEquals(0, result.unmatchedFileCount)
        assertEquals(1, result.alreadyDownloadedFileCount)
    }

    @Test
    fun `a second file for a claimed song is a duplicate, not a second match`() {
        val result =
            matchFolderAudioFiles(
                listOf(
                    file("one.opus", title = "First Song", artist = "Artist One", uri = "content://tree/document/1"),
                    file("two.opus", title = "First Song", artist = "Artist One", uri = "content://tree/document/2"),
                ),
                listOf(songA),
            )

        assertEquals(1, result.matches.size)
        assertEquals(1, result.duplicateFileCount)
        assertEquals(0, result.unmatchedFileCount)
    }

    @Test
    fun `case, punctuation and spacing do not block a match`() {
        val result =
            matchFolderAudioFiles(
                listOf(file("x.opus", title = "  FIRST   song! ", artist = "artist-one")),
                listOf(songA),
            )

        assertEquals(listOf("a"), result.matches.map { it.songId })
    }

    @Test
    fun `a file with no tags and no artist separator is unmatched`() {
        val result = matchFolderAudioFiles(listOf(file("First Song.opus")), listOf(songA))

        assertEquals(emptyList(), result.matches.map { it.songId })
        assertEquals(1, result.unmatchedFileCount)
    }
}
