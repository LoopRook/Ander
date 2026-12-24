// MetroLoop (Metrolist fork), GPL-3.0.
package com.metrolist.shared.ui.metroloop.recap

import com.metrolist.shared.db.MusicDatabase
import com.metrolist.shared.db.getDesktopDatabaseBuilder
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.runBlocking
import java.nio.file.Files

/** Runs [block] with an empty database that is gone afterwards. */
internal fun withTemporaryDatabase(block: suspend CoroutineScope.(MusicDatabase) -> Unit) =
    runBlocking<Unit> {
        val directory = Files.createTempDirectory("recap")
        val database = getDesktopDatabaseBuilder(directory.resolve("music.db").toFile()).build()
        try {
            block(database)
        } finally {
            database.close()
            directory.toFile().deleteRecursively()
        }
    }
