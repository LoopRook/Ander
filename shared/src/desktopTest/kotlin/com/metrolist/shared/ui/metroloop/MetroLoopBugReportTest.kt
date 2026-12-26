/*
 * MetroLoop (Metrolist fork), GPL-3.0.
 * T149: the "Report a bug" link and Ander's own issue forms. An upstream sync must not bring Metrolist's forms back.
 */

package com.metrolist.shared.ui.metroloop

import com.charleskorn.kaml.Yaml
import com.charleskorn.kaml.YamlList
import com.charleskorn.kaml.yamlMap
import com.metrolist.shared.settings.HomeStyle
import java.io.File
import java.net.URI
import java.net.URLDecoder
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class MetroLoopBugReportTest {
    private val templates = File("../.github/ISSUE_TEMPLATE")

    /** The ids of the form's fields, read as YAML so a form GitHub cannot parse fails here too. */
    private fun formIds(name: String): List<String> =
        Yaml.default
            .parseToYamlNode(File(templates, name).readText())
            .yamlMap
            .get<YamlList>("body")!!
            .items
            .mapNotNull { it.yamlMap.getScalar("id")?.content }

    private fun query(url: String): Map<String, String> =
        URI(url)
            .rawQuery
            .split("&")
            .associate { part ->
                val (key, value) = part.split("=", limit = 2)
                key to URLDecoder.decode(value, "UTF-8")
            }

    private val url =
        bugReportUrl(version = "1.0.0+debug & more", android = "16 (SDK 36)", device = "Google Pixel #8?", look = "Mural")

    @Test
    fun theLinkOpensAndersOwnNewIssuePage() {
        assertTrue(url.startsWith("https://github.com/LoopRook/Ander/issues/new?"), url)
    }

    @Test
    fun everyValueIsEncodedAndArrivesUnchanged() {
        assertEquals(
            mapOf(
                "template" to "bug.yml",
                "version" to "1.0.0+debug & more",
                "android" to "16 (SDK 36)",
                "device" to "Google Pixel #8?",
                "look" to "Mural",
            ),
            query(url),
        )
        // GitHub reads a bare "+" as a space.
        assertTrue("+" !in url && " " !in url && "#" !in url, url)
    }

    @Test
    fun aMissingValueLeavesItsFieldOut() {
        val desktop = bugReportUrl(version = "1.0.0", android = null, device = "", look = "Slate")
        assertEquals(setOf("template", "version", "look"), query(desktop).keys)
    }

    @Test
    fun theTemplateAndEveryFieldIdExistInTheForm() {
        val params = query(url)
        assertTrue(File(templates, params.getValue("template")).isFile)
        val ids = formIds("bug.yml")
        assertEquals(emptyList(), (params.keys - "template").filterNot { it in ids })
    }

    @Test
    fun theAndroidVersionIsOnlySentOnAndroid() {
        assertEquals("16 (SDK 36)", bugReportAndroid("Android", "16", "36"))
        assertNull(bugReportAndroid("Windows", "10.0", "10.0"))
        assertNull(bugReportAndroid("iOS", "18.0", "18.0"))
    }

    @Test
    fun theLookIsWhatSettingsCallsIt() {
        assertEquals("Mural", bugReportLook("Android", HomeStyle.HOME_A))
        assertEquals("Slate", bugReportLook("Android", HomeStyle.HOME_B))
        assertEquals("Classic", bugReportLook("Android", HomeStyle.METROLIST))
    }

    @Test
    fun theLookIsLeftBlankWhereThereIsNoHomeStyleToChoose() {
        assertNull(bugReportLook("Windows", HomeStyle.HOME_A))
        assertNull(bugReportLook("iOS", HomeStyle.HOME_A))
    }

    @Test
    fun theVersionSaysWhichBuild() {
        assertEquals("1.0.0 (debug)", bugReportVersion("1.0.0", isDebug = true))
        assertEquals("1.0.0 (release)", bugReportVersion("1.0.0", isDebug = false))
    }

    @Test
    fun thereAreExactlyAndersTwoFormsAndNoBlankIssues() {
        assertEquals(listOf("bug.yml", "config.yml", "idea.yml"), templates.list().orEmpty().sorted())
        assertEquals("blank_issues_enabled: false", File(templates, "config.yml").readText().trim())
    }

    @Test
    fun theFormsAskWhatTheyShould() {
        assertEquals(
            listOf("what-happened", "steps", "expected", "version", "android", "device", "look", "recording", "checklist"),
            formIds("bug.yml"),
        )
        assertEquals(listOf("idea", "why"), formIds("idea.yml"))
        assertTrue("labels: [bug]" in File(templates, "bug.yml").readText())
        assertTrue("labels: [enhancement]" in File(templates, "idea.yml").readText())
    }

    @Test
    fun theFormsPointAtNothingOfMetrolists() {
        val link = Regex("https?://[^\\s)\"']+")
        val offenders =
            templates.listFiles().orEmpty().flatMap { file ->
                val text = file.readText()
                link
                    .findAll(text)
                    .map { it.value }
                    .filterNot { it.startsWith("https://github.com/LoopRook/Ander/") }
                    .toList() +
                    text.lines().filter { line ->
                        val lower = line.lowercase()
                        ("metrolist" in lower && "built on metrolist" !in lower) ||
                            "obsidian" in lower ||
                            "llm" in lower ||
                            '\u2014' in line
                    }
            }
        assertEquals(emptyList(), offenders)
    }
}
