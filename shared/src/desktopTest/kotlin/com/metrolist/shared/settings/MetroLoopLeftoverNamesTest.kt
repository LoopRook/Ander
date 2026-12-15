/*
 * MetroLoop (Metrolist fork), GPL-3.0.
 * T101 guard: the borrowed effect ports and their names are gone; only the stored-value migration may mention the old
 * sketch option, and only the backup import may mention the other app's backup format.
 */

package com.metrolist.shared.settings

import java.io.File
import kotlin.test.Test
import kotlin.test.assertTrue

class MetroLoopLeftoverNamesTest {
    private val sketchCamel = "Sketch" + "Wave"
    private val sketchUpper = "SKETCH" + "_WAVE"
    private val prismName = "Pr" + "ism"

    private fun repositoryRoot(): File {
        val shared = File("src/commonMain")
        return if (shared.isDirectory) File("..") else File(".")
    }

    private fun sourceFiles(): List<File> {
        val root = repositoryRoot()
        return listOf(
            File(root, "shared/src"),
            File(root, "androidApp/src"),
            File(root, "desktopApp/src"),
        ).filter(File::isDirectory)
            .flatMap { it.walkTopDown().filter { f -> f.isFile && (f.extension == "kt" || f.extension == "xml") }.toList() }
            .filterNot { it.path.replace('\\', '/').contains("/build/") }
    }

    @Test
    fun noBorrowedEffectNamesSurviveOutsideMigrationAndBackupImport() {
        val offenders = mutableListOf<String>()
        for (file in sourceFiles()) {
            val path = file.path.replace('\\', '/')
            val isMigration =
                path.endsWith("shared/src/commonMain/kotlin/com/metrolist/shared/settings/MetroLoopStyle.kt") ||
                    path.endsWith("shared/src/commonMain/kotlin/com/metrolist/shared/settings/Settings.kt")
            val isBackupImport = path.contains("/shared/src/") && path.contains("/backup/")
            file.useLines { lines ->
                lines.forEachIndexed { index, line ->
                    if (!isMigration && (line.contains(sketchCamel) || line.contains(sketchUpper))) {
                        offenders += "$path:${index + 1}: old sketch name"
                    }
                    val isBackupImportString = file.extension == "xml" && line.contains("foreign_import_desc")
                    if (!isBackupImport && !isBackupImportString && line.contains(prismName)) {
                        offenders += "$path:${index + 1}: borrowed prism name"
                    }
                }
            }
        }
        assertTrue(offenders.isEmpty(), offenders.joinToString("\n"))
    }
}
