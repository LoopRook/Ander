/*
 * MetroLoop (Metrolist fork), GPL-3.0.
 * T95: Ander's logo replaced every Metrolist icon. Metrolist's updates bring its icons back; these tests fail when that
 * happens (see docs/metroloop/logo.md), and when an icon choice is missing a part, or when an old launcher entry could
 * vanish and leave a phone without a way to open the app.
 */

package com.metrolist.shared.ui.metroloop

import com.metrolist.shared.settings.AppIconChoices
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class MetroLoopLogoGuardTest {
    private val repo = File("..")
    private val res = File(repo, "androidApp/src/main/res")
    private val manifest = File(repo, "androidApp/src/main/AndroidManifest.xml")
    private val iconUtils = File(repo, "androidApp/src/main/kotlin/com/metrolist/android/utils/IconUtils.kt")
    private val config = File(repo, "branding/logo/logo.json").readText()

    private fun strings(key: String): List<String> =
        Regex("\"$key\"\\s*:\\s*\\[(.*?)]", RegexOption.DOT_MATCHES_ALL).find(config)!!
            .groupValues[1].let { Regex("\"([^\"]+)\"").findAll(it).map { m -> m.groupValues[1] }.toList() }

    private val choices: List<Map<String, String>> =
        Regex("\\{[^{}]*\"id\"[^{}]*\\{[^{}]*}\\s*}").findAll(config).map { block ->
            Regex("\"(\\w+)\"\\s*:\\s*\"([^\"]*)\"").findAll(block.value).associate { it.groupValues[1] to it.groupValues[2] }
        }.toList()
    private val defaultId = Regex("\"defaultChoice\"\\s*:\\s*\"([^\"]+)\"").find(config)!!.groupValues[1]
    private val legacyAliases = strings("legacyAliases")

    /** Names of icons Metrolist shipped. Not one may appear in a resource or Kotlin file, except as a legacy alias. */
    private val removed =
        Regex(
            "aurum|arctic_haze|haze_dark|haze_light|leap_dark|leap_light|lavender_leap|metromallow|pride_aurora|pride_special|" +
                "pride_spectrum|kaye_static|zenith|train_black|train_white|gradient_dark|gradient_light|" +
                "ic_launcher_gradient|app_icon_original|app_icon_static|appearance_app_icon_credit",
            RegexOption.IGNORE_CASE,
        )

    private fun scannedFiles(): List<File> {
        val roots =
            listOf(
                File(repo, "androidApp/src/main"),
                File(repo, "shared/src/commonMain/kotlin"),
                File(repo, "shared/src/iosMain"),
                File(repo, "shared/src/commonMain/composeResources/values"),
                File(repo, "shared/src/commonMain/composeResources/drawable"),
                File(repo, "iosApp"),
            )
        return roots
            .filter(File::isDirectory)
            .flatMap { it.walkTopDown().filter(File::isFile).toList() }
            .filter { it.extension in setOf("kt", "xml", "swift", "pbxproj", "json", "plist") }
    }

    @Test
    fun noFileNamesAMetrolistIcon() {
        val offenders =
            scannedFiles().flatMap { file ->
                // The launcher entries of replaced icons keep their old names on purpose (MainActivityAurumDark etc.).
                val text = file.readText().replace(Regex("MainActivity[A-Za-z]+"), "")
                removed.findAll(text).map { "${file.path}: ${it.value}" }.toList() + removed.findAll(file.path).map { "${file.path} (file name)" }
            }
        assertTrue(offenders.isEmpty(), "Metrolist icon names are back:\n" + offenders.distinct().joinToString("\n"))
        val resFiles = res.walkTopDown().filter(File::isFile).map { it.name }
        assertTrue(resFiles.none { removed.containsMatchIn(it) }, "a Metrolist icon file is back under androidApp/src/main/res")
    }

    @Test
    fun everyChoiceHasItsAliasForegroundBackgroundAndMonochrome() {
        assertEquals(8, choices.size)
        val manifestText = manifest.readText()
        for (choice in choices) {
            val id = choice.getValue("id")
            val slug = choice.getValue("slug")
            val alias = choice.getValue("alias")
            val block = Regex("<activity-alias[^>]*android:name=\"\\.$alias\"[^>]*>", RegexOption.DOT_MATCHES_ALL).find(manifestText)
            assertTrue(block != null, "$id has no activity-alias .$alias")
            assertTrue(block!!.value.contains("android:enabled=\"${id == defaultId}\""), "$id: only the default alias starts enabled")
            val v26 = File(res, "mipmap-anydpi-v26/ic_launcher_$slug.xml")
            assertTrue(v26.isFile && File(res, "mipmap-anydpi/ic_launcher_$slug.xml").isFile, "$id lacks its mipmap files")
            val adaptive = v26.readText()
            for (layer in listOf("background", "foreground", "monochrome")) {
                val ref = Regex("<$layer android:drawable=\"@drawable/(\\w+)\"").find(adaptive)?.groupValues?.get(1)
                assertTrue(ref != null && File(res, "drawable/$ref.xml").isFile, "$id has no $layer drawable")
            }
            val mono = File(res, "drawable/logo_monochrome.xml").readText()
            assertTrue(Regex("M[-\\d.]+,[-\\d.]+").findAll(mono).count() >= 2, "the themed icon needs holes in its body, as separate subpaths")
        }
        assertEquals(defaultId, AppIconChoices.DEFAULT)
        assertEquals(choices.map { it.getValue("id") }, AppIconChoices.ids)
    }

    @Test
    fun theKotlinChoicesMatchTheConfig() {
        val kotlin = iconUtils.readText()
        for (choice in choices) {
            assertTrue(kotlin.contains("aliasName = \"${choice.getValue("alias")}\""), "AppIcon lacks ${choice.getValue("id")}")
            assertTrue(Regex("\\b${choice.getValue("id")}\\(").containsMatchIn(kotlin))
        }
        val listed = Regex("private val LEGACY_ALIAS_NAMES =\\s*listOf\\((.*?)\\)", RegexOption.DOT_MATCHES_ALL).find(kotlin)!!
        val names = Regex("\"(\\w+)\"").findAll(listed.groupValues[1]).map { it.groupValues[1] }.toList()
        assertEquals(legacyAliases.sorted(), names.sorted(), "IconUtils LEGACY_ALIAS_NAMES differs from logo.json legacyAliases")
    }

    @Test
    fun noLauncherEntryEverShippedCanDisappear() {
        // If an update removed the entry a phone had switched on, and the default was switched off, the app could not be opened.
        val manifestText = manifest.readText()
        val inManifest =
            Regex("<activity-alias[^>]*?android:name=\"\\.(\\w+)\"[^>]*?android:enabled=\"(true|false)\"[^>]*?android:icon=\"([^\"]+)\"")
                .findAll(manifestText).map { Triple(it.groupValues[1], it.groupValues[2], it.groupValues[3]) }.toList()
        val expected = choices.map { it.getValue("alias") } + legacyAliases
        assertEquals(expected.sorted(), inManifest.map { it.first }.sorted())
        for ((name, enabled, icon) in inManifest.filter { it.first in legacyAliases }) {
            assertEquals("false", enabled, "legacy alias $name must start disabled")
            assertEquals("\${appIcon}", icon, "legacy alias $name must show the current app icon")
        }
        assertEquals(1, inManifest.count { it.second == "true" })
        // Every alias is a launcher entry, so whichever one a phone has on can open the app.
        assertEquals(expected.size, Regex("android.intent.category.LAUNCHER").findAll(manifestText).count())
    }

    @Test
    fun storedIconNamesFromMetrolistResolveToTheDefault() {
        val oldNames =
            listOf(
                "ORIGINAL", "AURUM_DARK", "AURUM_LIGHT", "HAZE_DARK", "ARCTIC_HAZE", "LEAP_DARK", "LAVENDER_LEAP", "METROMALLOW",
                "PRIDE_SPECIAL", "PRIDE_SPECTRUM", "STATIC", "ZENITH_WHITE", "ZENITH_BLACK", "GRADIENT", "GRADIENT_LIGHT",
                "TRAIN_BLACK", "TRAIN_WHITE",
            )
        for (name in oldNames) assertEquals(AppIconChoices.DEFAULT, AppIconChoices.resolve(name), name)
        assertEquals(AppIconChoices.DEFAULT, AppIconChoices.resolve(null))
        assertEquals(AppIconChoices.DEFAULT, AppIconChoices.resolve(""))
        for (id in AppIconChoices.ids) assertEquals(id, AppIconChoices.resolve(id))
    }
}
