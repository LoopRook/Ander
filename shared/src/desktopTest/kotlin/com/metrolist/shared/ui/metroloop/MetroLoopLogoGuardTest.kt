/*
 * MetroLoop (Metrolist fork), GPL-3.0.
 * T95: Ander's logo replaced every Metrolist icon. Metrolist's updates bring its icons back; these tests fail when that
 * happens (see docs/metroloop/logo.md), when an icon choice is missing a part, and when an old launcher entry could vanish
 * and leave a phone without a way to open the app. scripts/metroloop/check_logo.py runs the same rules without Gradle.
 */

package com.metrolist.shared.ui.metroloop

import com.metrolist.shared.settings.AppIconChoices
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class MetroLoopLogoGuardTest {
    private val repo = File("..")
    private val res = File(repo, "androidApp/src/main/res")
    private val manifest = File(repo, "androidApp/src/main/AndroidManifest.xml")
    private val iconUtils = File(repo, "androidApp/src/main/kotlin/com/metrolist/android/utils/IconUtils.kt")
    private val config: JsonObject = Json.parseToJsonElement(File(repo, "branding/logo/logo.json").readText()).jsonObject

    private class Choice(
        val id: String,
        val slug: String,
        val alias: String,
    )

    private val choices =
        config.getValue("choices").jsonArray.map {
            val o = it.jsonObject
            Choice(
                o.getValue("id").jsonPrimitive.content,
                o.getValue("slug").jsonPrimitive.content,
                o.getValue("alias").jsonPrimitive.content,
            )
        }
    private val defaultId = config.getValue("defaultChoice").jsonPrimitive.content
    private val legacyAliases = (config.getValue("legacyAliases") as JsonArray).map { it.jsonPrimitive.content }

    /** Names of icons Metrolist shipped (and any `app_icon_*` name). None may appear except as a legacy alias name. */
    private val removed =
        Regex(
            "aurum|arctic_haze|haze_dark|haze_light|leap_dark|leap_light|lavender_leap|metromallow|pride_aurora|pride_special|" +
                "pride_spectrum|kaye_static|zenith|train_black|train_white|gradient_dark|gradient_light|ic_launcher_gradient|" +
                "(?<![A-Za-z0-9_])app_icon_|appearance_app_icon_credit|ic_launcher_foreground|ic_launcher_monochrome",
            RegexOption.IGNORE_CASE,
        )

    private fun isBuildOutput(file: File) = file.invariantSeparatorsPath.split('/').contains("build")

    private fun scannedFiles(): List<File> {
        val roots =
            listOf("main", "debug", "standardRelease", "sentry", "foss", "benchmark").map { File(repo, "androidApp/src/$it") } +
                listOf(
                    File(repo, "shared/src/androidMain"),
                    File(repo, "shared/src/commonMain/kotlin"),
                    File(repo, "shared/src/iosMain"),
                    File(repo, "shared/src/commonMain/composeResources/values"),
                    File(repo, "shared/src/commonMain/composeResources/drawable"),
                    File(repo, "iosApp"),
                )
        return roots
            .filter(File::isDirectory)
            .flatMap { it.walkTopDown().filter(File::isFile).toList() }
            .filterNot(::isBuildOutput)
            .filter { it.extension in setOf("kt", "xml", "swift", "pbxproj", "json", "plist") }
    }

    private fun drawableExists(
        kind: String,
        name: String,
    ): Boolean =
        res.listFiles { f -> f.isDirectory && f.name.startsWith(kind) }.orEmpty().any { dir ->
            listOf("xml", "png", "webp").any { File(dir, "$name.$it").isFile }
        }

    @Test
    fun noFileNamesAMetrolistIcon() {
        val offenders =
            scannedFiles().flatMap { file ->
                // The launcher entries of replaced icons keep their old names on purpose (MainActivityAurumDark etc.).
                // T128: BitChord backups name the app that wrote them, and Zenith is one of those apps, not an icon.
                val text =
                    file
                        .readText()
                        .replace(Regex("MainActivity[A-Za-z]+"), "")
                        .replace("\"tunetable\", \"zenith\" -> version == 1", "")
                removed.findAll(text).map { "${file.path}: ${it.value}" }.toList()
            }
        assertTrue(offenders.isEmpty(), "Metrolist icon names are back:\n" + offenders.distinct().joinToString("\n"))
        val names =
            File(repo, "androidApp/src")
                .walkTopDown()
                .filter(File::isFile)
                .filterNot(::isBuildOutput)
                .map { it.name }
                .toList()
        val back = names.filter { removed.containsMatchIn(it) }
        assertTrue(back.isEmpty(), "a Metrolist icon file is back: $back")
    }

    @Test
    fun everyColourLiteralInTheResourcesIsReadable() {
        // A colour with ten digits, say, makes aapt2 stop the whole build. Only 3, 4, 6 or 8 hex digits are valid.
        val literal = Regex("(?<=[\"'>])#([0-9A-Za-z]*)(?=[\"'<])")
        val bad =
            File(repo, "androidApp/src")
                .listFiles { f -> f.isDirectory }
                .orEmpty()
                .flatMap { set ->
                    File(set, "res").walkTopDown().filter { it.isFile && it.extension == "xml" }.toList()
                }.flatMap { file ->
                    literal
                        .findAll(file.readText())
                        .filter {
                            val digits = it.groupValues[1]
                            digits.length !in setOf(3, 4, 6, 8) || !digits.all { c -> c.isDigit() || c.lowercaseChar() in 'a'..'f' }
                        }.map { "${file.path}: ${it.value}" }
                        .toList()
                }
        assertTrue(bad.isEmpty(), "unreadable colour literals:\n" + bad.joinToString("\n"))
    }

    @Test
    fun everyLauncherFileFindsItsParts() {
        val default = choices.first { it.id == defaultId }
        for (dir in listOf("mipmap-anydpi-v26", "mipmap-anydpi")) {
            val file = File(res, "$dir/ic_launcher.xml")
            assertTrue(file.isFile, "$dir/ic_launcher.xml is missing")
            assertTrue(file.readText().contains("logo_${default.slug}_"), "$dir/ic_launcher.xml does not use the default choice")
        }
        assertTrue(File(repo, "metroloop.properties").readText().contains("iconResource=mipmap/ic_launcher"))
        val launcherDirs = res.listFiles { f -> f.isDirectory && f.name.startsWith("mipmap-anydpi") }.orEmpty()
        val launcherFiles = launcherDirs.flatMap { it.listFiles().orEmpty().toList() }
        for (file in launcherFiles) {
            for (m in Regex("@(drawable|mipmap)/(\\w+)").findAll(file.readText())) {
                assertTrue(drawableExists(m.groupValues[1], m.groupValues[2]), "${file.name} points at ${m.value}, which does not exist")
            }
        }
    }

    @Test
    fun everyChoiceHasItsAliasForegroundBackgroundAndMonochrome() {
        assertEquals(8, choices.size)
        val manifestText = manifest.readText()
        for (choice in choices) {
            val alias = Regex("<activity-alias([^>]*android:name=\"\\.${choice.alias}\"[^>]*)>").find(manifestText)
            assertTrue(alias != null, "${choice.id} has no activity-alias .${choice.alias}")
            val attrs = alias!!.groupValues[1]
            val isDefault = choice.id == defaultId
            assertTrue(attrs.contains("android:enabled=\"$isDefault\""), "${choice.id}: only the default alias starts enabled")
            val expectedIcon = if (isDefault) "\${appIcon}" else "@mipmap/ic_launcher_${choice.slug}"
            assertTrue(attrs.contains("android:icon=\"$expectedIcon\""), "${choice.id}: android:icon should be $expectedIcon")
            val v26 = File(res, "mipmap-anydpi-v26/ic_launcher_${choice.slug}.xml")
            val legacy = File(res, "mipmap-anydpi/ic_launcher_${choice.slug}.xml")
            assertTrue(v26.isFile && legacy.isFile, "${choice.id} lacks its mipmap files")
            for (layer in listOf("background", "foreground", "monochrome")) {
                val ref = Regex("<$layer android:drawable=\"@drawable/(\\w+)\"").find(v26.readText())?.groupValues?.get(1)
                assertTrue(ref != null && drawableExists("drawable", ref), "${choice.id} has no $layer drawable")
            }
        }
        assertEquals(defaultId, AppIconChoices.DEFAULT)
        assertEquals(choices.map { it.id }, AppIconChoices.ids)
    }

    @Test
    fun theOneColourIconsHaveRealHoles() {
        for (name in listOf("logo_monochrome", "logo_mark_monochrome", "ic_notification")) {
            val text = File(res, "drawable/$name.xml").readText()
            val data = Regex("android:pathData=\"([^\"]+)\"").find(text)?.groupValues?.get(1)
            assertTrue(data != null, "$name has no path")
            val subpaths = flattenedSubpaths(data!!)
            assertTrue(subpaths.size >= 2, "$name: one subpath only, so nothing is cut out")
            val evenOdd = text.contains("android:fillType=\"evenOdd\"")
            val bodyArea = signedArea(subpaths[0])
            val body = bounds(subpaths[0])
            for (hole in subpaths.drop(1)) {
                val b = bounds(hole)
                assertTrue(b[0] >= body[0] && b[1] >= body[1] && b[2] <= body[2] && b[3] <= body[3], "$name: a hole lies outside the body")
                val open = evenOdd || signedArea(hole) * bodyArea < 0
                assertTrue(open, "$name: a hole is wound like the body and fills in under the non-zero rule")
            }
        }
    }

    /** Subpaths of generated path data (absolute M, C, L, Z only), as points; curves are sampled. */
    private fun flattenedSubpaths(data: String): List<List<DoubleArray>> {
        val tokens = Regex("[MCLZ]|-?\\d+\\.?\\d*").findAll(data).map { it.value }.toList()
        val result = mutableListOf<MutableList<DoubleArray>>()
        var i = 0
        var cmd = ""
        var cur = doubleArrayOf(0.0, 0.0)
        while (i < tokens.size) {
            if (tokens[i][0].isLetter()) {
                cmd = tokens[i++]
                if (cmd == "Z") continue
            }
            when (cmd) {
                "M" -> {
                    cur = doubleArrayOf(tokens[i++].toDouble(), tokens[i++].toDouble())
                    result += mutableListOf(cur)
                    cmd = "L"
                }

                "L" -> {
                    cur = doubleArrayOf(tokens[i++].toDouble(), tokens[i++].toDouble())
                    result.last() += cur
                }

                "C" -> {
                    val v = DoubleArray(6) { tokens[i++].toDouble() }
                    for (k in 1..8) {
                        val t = k / 8.0
                        val u = 1 - t
                        result.last() +=
                            doubleArrayOf(
                                u * u * u * cur[0] + 3 * u * u * t * v[0] + 3 * u * t * t * v[2] + t * t * t * v[4],
                                u * u * u * cur[1] + 3 * u * u * t * v[1] + 3 * u * t * t * v[3] + t * t * t * v[5],
                            )
                    }
                    cur = doubleArrayOf(v[4], v[5])
                }

                else -> {
                    error("unsupported path command $cmd")
                }
            }
        }
        return result
    }

    private fun signedArea(points: List<DoubleArray>): Double =
        points.indices.sumOf { k ->
            val a = points[k]
            val b = points[(k + 1) % points.size]
            a[0] * b[1] - b[0] * a[1]
        } / 2

    private fun bounds(points: List<DoubleArray>): DoubleArray =
        doubleArrayOf(points.minOf { it[0] }, points.minOf { it[1] }, points.maxOf { it[0] }, points.maxOf { it[1] })

    @Test
    fun theKotlinChoicesMatchTheConfig() {
        val kotlin = iconUtils.readText()
        for (choice in choices) {
            assertTrue(kotlin.contains("aliasName = \"${choice.alias}\""), "AppIcon lacks ${choice.id}")
            assertTrue(Regex("\\b${choice.id}\\(").containsMatchIn(kotlin))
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
                .findAll(manifestText)
                .map { Triple(it.groupValues[1], it.groupValues[2], it.groupValues[3]) }
                .toList()
        val expected = choices.map { it.alias } + legacyAliases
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
                "ORIGINAL",
                "AURUM_DARK",
                "AURUM_LIGHT",
                "HAZE_DARK",
                "ARCTIC_HAZE",
                "LEAP_DARK",
                "LAVENDER_LEAP",
                "METROMALLOW",
                "PRIDE_SPECIAL",
                "PRIDE_SPECTRUM",
                "STATIC",
                "ZENITH_WHITE",
                "ZENITH_BLACK",
                "GRADIENT",
                "GRADIENT_LIGHT",
                "TRAIN_BLACK",
                "TRAIN_WHITE",
            )
        for (name in oldNames) assertEquals(AppIconChoices.DEFAULT, AppIconChoices.resolve(name), name)
        assertEquals(AppIconChoices.DEFAULT, AppIconChoices.resolve(null))
        assertEquals(AppIconChoices.DEFAULT, AppIconChoices.resolve(""))
        for (id in AppIconChoices.ids) assertEquals(id, AppIconChoices.resolve(id))
    }
}
