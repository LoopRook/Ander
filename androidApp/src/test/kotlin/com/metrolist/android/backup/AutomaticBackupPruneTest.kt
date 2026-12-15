package com.metrolist.android.backup

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.nio.file.Files

// T91: the automatic backup keeps the ten newest .zip files whatever they are called, so backups named
// metrolist-backup-* by an older build are kept and cleaned up together with the new ander-backup-* ones.
class AutomaticBackupPruneTest {
    private fun backup(
        directory: File,
        name: String,
        age: Int,
    ) = File(directory, name).apply {
        writeText("zip")
        setLastModified(1_700_000_000_000L - age * 1_000L)
    }

    @Test
    fun oldAndNewBackupNamesAreKeptAndPrunedTogether() {
        val directory = Files.createTempDirectory("automatic-backups").toFile()
        try {
            // five older files from the old name, then seven newer ones from the new name: twelve in all
            val old = (0 until 5).map { backup(directory, "metrolist-backup-2026010$it-000000.zip", age = 100 + it) }
            val new = (0 until 7).map { backup(directory, "ander-backup-2026020$it-000000.zip", age = it) }
            val partial = File(directory, "ander-backup-20260301-000000.zip.tmp").apply { writeText("x") }

            AutomaticBackupWorker.pruneBackups(directory)

            assertEquals(10, directory.listFiles { file -> file.extension == "zip" }.orEmpty().size)
            assertTrue(new.all(File::exists))
            // the three newest of the five old ones stay, the two oldest go
            assertTrue(old.take(3).all(File::exists))
            assertFalse(old[3].exists())
            assertFalse(old[4].exists())
            assertFalse(partial.exists())
        } finally {
            directory.deleteRecursively()
        }
    }
}
