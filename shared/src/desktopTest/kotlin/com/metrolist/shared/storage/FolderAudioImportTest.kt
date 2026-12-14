package com.metrolist.shared.storage

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class FolderAudioImportTest {
    private val songA = FolderSong(id = "a", title = "First Song", artist = "Artist One", durationSeconds = 200)
    private val songB = FolderSong(id = "b", title = "Second Song", artist = "Artist Two", durationSeconds = 180)
    private val songC = FolderSong(id = "c", title = "Third Song", artist = "Artist One", durationSeconds = 240)

    private fun file(
        name: String,
        title: String? = null,
        artist: String? = null,
        album: String? = null,
        durationMs: Long? = null,
        uri: String = "content://tree/document/$name",
    ) = FolderAudioFile(
        documentUri = uri,
        displayName = name,
        title = title,
        artist = artist,
        album = album,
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
    fun `a lone title tag must agree with the file name`() {
        val agreed =
            matchFolderAudioFiles(
                listOf(file("Artist One - First Song.opus", title = "First Song")),
                listOf(songA),
            )
        val contradicted =
            matchFolderAudioFiles(
                listOf(file("Artist One - First Song.opus", title = "Different Song")),
                listOf(songA),
            )

        assertEquals(listOf("a"), agreed.matches.map { it.songId })
        assertEquals(emptyList(), contradicted.matches.map { it.songId })
        assertEquals(1, contradicted.unmatchedFileCount)
    }

    @Test
    fun `a lone artist tag must agree with the file name`() {
        val agreed =
            matchFolderAudioFiles(
                listOf(file("Artist One - First Song.opus", artist = "Artist One")),
                listOf(songA),
            )
        val contradicted =
            matchFolderAudioFiles(
                listOf(file("Artist One - First Song.opus", artist = "Cover Band")),
                listOf(songA),
            )

        assertEquals(listOf("a"), agreed.matches.map { it.songId })
        assertEquals(emptyList(), contradicted.matches.map { it.songId })
        assertEquals(1, contradicted.unmatchedFileCount)
    }

    @Test
    fun `a lone tag without an artist separator skips the file`() {
        val result =
            matchFolderAudioFiles(
                listOf(file("First Song.opus", title = "First Song")),
                listOf(songA),
            )

        assertEquals(emptyList(), result.matches.map { it.songId })
        assertEquals(1, result.unmatchedFileCount)
    }

    @Test
    fun `album breaks a tie between identical titles and artists`() {
        val standard = songA.copy(id = "standard", album = "Standard Album")
        val deluxe = songA.copy(id = "deluxe", album = "Deluxe Album")
        val result =
            matchFolderAudioFiles(
                listOf(file("x.opus", title = "First Song", artist = "Artist One", album = "Deluxe Album", durationMs = 200_000)),
                listOf(standard, deluxe),
            )

        assertEquals(listOf("deluxe"), result.matches.map { it.songId })
    }

    @Test
    fun `an album that matches no candidate leaves the file unmatched`() {
        val standard = songA.copy(id = "standard", album = "Standard Album")
        val deluxe = songA.copy(id = "deluxe", album = "Deluxe Album")
        val result =
            matchFolderAudioFiles(
                listOf(file("x.opus", title = "First Song", artist = "Artist One", album = "Other Album", durationMs = 200_000)),
                listOf(standard, deluxe),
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
    fun `symbol-only tags never collide`() {
        val songs =
            listOf(
                FolderSong(id = "question", title = "???", artist = "Artist One"),
                FolderSong(id = "bang", title = "!!!", artist = "Artist One"),
            )
        val result =
            matchFolderAudioFiles(
                listOf(
                    file("one.opus", title = "???", artist = "Artist One", uri = "content://tree/document/1"),
                    file("two.opus", title = "!!!", artist = "Artist One", uri = "content://tree/document/2"),
                ),
                songs,
            )

        assertEquals(emptyList(), result.matches.map { it.songId })
        assertEquals(2, result.unmatchedFileCount)
    }

    @Test
    fun `progress updates are throttled but a forced update always passes`() {
        val gate = FolderImportProgressGate(100)

        assertTrue(gate.shouldEmit(0, force = false))
        assertFalse(gate.shouldEmit(50, force = false))
        assertTrue(gate.shouldEmit(100, force = false))
        assertFalse(gate.shouldEmit(120, force = false))
        assertTrue(gate.shouldEmit(130, force = true))
        assertFalse(gate.shouldEmit(180, force = false))
    }

    @Test
    fun `a reset allows the first update of a new scan`() {
        val gate = FolderImportProgressGate(100)

        assertTrue(gate.shouldEmit(1_000, force = false))
        gate.reset()

        assertTrue(gate.shouldEmit(1_001, force = false))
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
