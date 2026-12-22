/*
 * MetroLoop (Metrolist fork), GPL-3.0.
 * T92: Android release builds never send crash reports, playback statistics or logs to Metrolist's Sentry project,
 * and never show Metrolist's support prompt. Source checks keep weekly upstream merges from bringing these back.
 */

package com.metrolist.shared.ui.metroloop

import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class MetroLoopTelemetryGuardTest {
    private val android = File("../androidApp")
    private val sourceRoot = File(android, "src")
    private val dsn = Regex("""https?://[0-9a-fA-F]{16,}@[^/\s]+/\d+""")
    private val sentryIdentifiers =
        listOf(
            "sentry.io",
            "ingest.de.sentry",
            "fe4474514a54a507252b26c60e229016",
            "o4511744603193344",
        )

    private fun productionAndroidFiles(): List<File> {
        // T128: Metrolist's flavors moved the release sources to standardRelease, and the crash reporters to sentry.
        val roots = listOf("main", "standardRelease", "sentry", "foss", "benchmark").map { File(sourceRoot, it) }
        roots.forEach { assertTrue(it.isDirectory, "missing source set ${it.path}") }
        val files =
            roots.flatMap { root ->
                root
                    .walkTopDown()
                    .filter(File::isFile)
                    .filter { it.extension in setOf("kt", "xml", "java") }
                    .toList()
            }
        return files + File(android, "build.gradle.kts")
    }

    @Test
    fun androidProductionSourcesContainNoSentryAddress() {
        val offenders =
            productionAndroidFiles().flatMap { file ->
                val text = file.readText()
                val hits =
                    sentryIdentifiers.filter { text.contains(it, ignoreCase = true) } +
                        dsn.findAll(text).map { it.value }.toList()
                hits.map { "${file.relativeTo(android).invariantSeparatorsPath}: $it" }
            }
        assertEquals(emptyList(), offenders, "Android production sources must not contain a Sentry address")

        val kotlinRefs =
            productionAndroidFiles()
                .filter { it.extension == "kt" }
                .filter { file ->
                    val text = file.readText()
                    "io.sentry" in text ||
                        "SentryAndroid" in text ||
                        "Sentry.capture" in text ||
                        "Sentry.init" in text
                }.map { it.relativeTo(android).invariantSeparatorsPath }
        assertEquals(emptyList(), kotlinRefs, "Android production Kotlin must not link or start Sentry")

        // T128: the release-only code now lives in the standardRelease, sentry and foss source sets.
        val releaseRefs =
            listOf("standardRelease", "sentry", "foss")
                .map { File(sourceRoot, "$it/kotlin") }
                .flatMap { it.walkTopDown() }
                .filter { it.isFile && it.extension == "kt" }
                .filter { file ->
                    val text = file.readText()
                    listOf(
                        "SentryPlaybackErrorReporter",
                        "sendPlaybackClientStats",
                        "sanitizeSentryEvent",
                        "androidSentryRelease",
                    ).any { it in text }
                }.map { it.relativeTo(android).invariantSeparatorsPath }
                .toList()
        assertEquals(emptyList(), releaseRefs, "Android release code must not call Sentry reporting helpers")
    }

    @Test
    fun androidBuildScriptHasNoSentryPluginOrUploadSettings() {
        val script = File(android, "build.gradle.kts").readText()
        val forbidden =
            listOf(
                "libs.plugins.sentry.android",
                "io.sentry.android.gradle",
                "SENTRY_AUTH_TOKEN",
                "sentry {",
                "libs.sentry.android.ndk",
                "includeProguardMapping",
                "autoUploadSourceContext",
                "uploadNativeSymbols",
                "autoUploadNativeSymbols",
            )
        assertEquals(
            emptyList(),
            forbidden.filter { it in script },
            "androidApp/build.gradle.kts must not configure the Sentry plugin, uploads or NDK",
        )
    }

    @Test
    fun releaseAndBenchmarkManifestsDoNotEnableSentry() {
        for (name in listOf("standardRelease", "benchmark")) {
            val manifest = File(android, "src/$name/AndroidManifest.xml").readText()
            assertFalse("io.sentry.auto-init" in manifest, "$name manifest must not configure Sentry auto-init")
            assertFalse("io.sentry.tombstone" in manifest, "$name manifest must not enable Sentry tombstones")
            assertFalse("io.sentry.dsn" in manifest, "$name manifest must not configure a Sentry DSN")
            assertTrue(
                "SentryInitProvider" in manifest && "tools:node=\"remove\"" in manifest,
                "$name manifest must strip Sentry's auto-init content provider",
            )
        }
    }

    @Test
    fun androidDisablesCrashReportingInSharedCode() {
        val actual = File("../shared/src/androidMain/kotlin/com/metrolist/shared/utils/CrashReporting.android.kt")
        assertTrue(actual.isFile, "expected the Android crash reporting actual")
        assertTrue(
            Regex("""platformCrashReportingAvailable\s*:\s*Boolean\s*=\s*false""").containsMatchIn(actual.readText()),
            "Android must keep crash reporting unavailable so onboarding and Privacy hide it",
        )
    }

    @Test
    fun androidNeverCallsSupportPromptOrCountsItsLaunches() {
        val offenders =
            productionAndroidFiles()
                .filter { it.extension == "kt" }
                .filter { file ->
                    val text = file.readText()
                    Regex("""\bSupportPrompt\s*\(""").containsMatchIn(text) ||
                        "com.metrolist.shared.ui.screens.SupportPrompt" in text ||
                        "SupportPromptSchedule" in text
                }.map { it.relativeTo(android).invariantSeparatorsPath }
        assertEquals(emptyList(), offenders, "Android must not show Metrolist's support prompt or count its launches")
    }
}
