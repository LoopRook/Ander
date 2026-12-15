/*
 * MetroLoop (Metrolist fork), GPL-3.0.
 * T90: the home styles and their settings are in release builds. A build-type check slipped back into them would hide
 * them from every release user and from nobody who tests, so this fails on it. Only the picks test page may ask.
 */

package com.metrolist.shared.settings

import com.metrolist.shared.ui.settings.SettingsPlatform
import com.metrolist.shared.ui.settings.homeSettingsShown
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class MetroLoopReleaseGuardTest {
    private val commonMain = File("src/commonMain/kotlin/com/metrolist/shared")
    private val androidMain = File("../androidApp/src/main/kotlin/com/metrolist/android")

    @Test
    fun noHomeStyleCodeAsksWhichBuildItIsIn() {
        val home = File(commonMain, "ui/metroloop")
        val settingsRows =
            listOf("MetroLoopHomeSettingsRegistration.kt", "MetroLoopSettingsRegistration.kt")
                .map { File(commonMain, "ui/settings/$it") }
        assertTrue(home.isDirectory && settingsRows.all { it.isFile }, "run from the shared module: ${File(".").absolutePath}")
        val files = home.walkTopDown().filter { it.isFile && it.extension == "kt" }.toList() + settingsRows
        // a debug log line hides nothing from a user, so exactly that form may ask (T86's timing line); so may the import it needs
        val logLine = Regex("""^if \(BuildConfig\.DEBUG\) YtLogger\.d\(.*\)$""")
        val asking =
            files
                .filter { file ->
                    file.readLines().map(String::trim).any { line ->
                        "BuildConfig" in line && !line.startsWith("import ") && !logLine.matches(line)
                    }
                }.map { it.name }
        // the test page of today's picks is the one thing that stays in test builds
        assertEquals(listOf("HomePicksTestPage.kt"), asking)
    }

    @Test
    fun homeSettingsAreShownOnAndroidAndNowhereElse() {
        // the rows are registered for this platform whatever the build, so a row added later (a clip length, say) shows in release too
        assertTrue(homeSettingsShown(SettingsPlatform.ANDROID))
        assertFalse(homeSettingsShown(SettingsPlatform.DESKTOP))
        assertFalse(homeSettingsShown(SettingsPlatform.IOS))
    }

    @Test
    fun theAndroidSideOfTheHomeStylesDoesNotAskWhichBuildItIsIn() {
        val files =
            listOf("viewmodels/PlaybackViewModel.kt", "ui/MetrolistApp.kt", "ui/metroloop/HomeARoute.kt", "ui/metroloop/HomeBRoute.kt")
                .map { File(androidMain, it) }
        assertTrue(files.all { it.isFile }, "run from the shared module: ${File(".").absolutePath}")
        val asking = files.filter { Regex("""BuildConfig\.DEBUG""").containsMatchIn(it.readText()) }.map { it.name }
        assertEquals(emptyList(), asking)
    }

    @Test
    fun theListenTogetherLogUploadIsForTestBuildsOnly() {
        val screen = File(androidMain, "ui/screens/settings/ListenTogetherScreen.kt")
        assertTrue(screen.isFile, "run from the shared module: ${File(".").absolutePath}")
        // the report holds device details and connection logs and goes to a paste site: the action is null unless a test build
        val gated = Regex("""onDebugUpload\s*=\s*(//[^\n]*\s*)*manager\?\.takeIf \{ BuildConfig\.DEBUG \}""")
        assertTrue(gated.containsMatchIn(screen.readText()))
    }
}
