/*
 * MetroLoop (Metrolist fork), GPL-3.0.
 * T91: a user sees "Ander" everywhere, in every language. "Metrolist" stays only in the credits and licence notices and
 * as the name of the style options; "MetroLoop" never shows. Metrolist's weekly updates bring its name back into the
 * translations: run scripts/metroloop/rebrand_translations.py, and reword new English text by hand.
 */

package com.metrolist.shared.ui.metroloop

import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class MetroLoopBrandNameTest {
    private val resources = File("src/commonMain/composeResources")
    private val androidResources = File("../androidApp/src/main/res")
    private val allowListFile = File("../scripts/metroloop/metrolist-name-allowlist.txt")
    private val name = Regex("metrolist|metroloop", RegexOption.IGNORE_CASE)
    private val comment = Regex("<!--.*?-->", RegexOption.DOT_MATCHES_ALL)
    private val element =
        Regex("<(string|item)\\b([^>]*)>(.*?)</\\1>", RegexOption.DOT_MATCHES_ALL)
    private val plurals = Regex("<(plurals|string-array)\\b[^>]*\\bname=\"([^\"]+)\"[^>]*>(.*?)</\\1>", RegexOption.DOT_MATCHES_ALL)
    private val keyAttribute = Regex("\\bname=\"([^\"]+)\"")

    private fun allowedKeys(): Set<String> =
        allowListFile
            .readLines()
            .map { it.substringBefore('#').trim() }
            .filter(String::isNotEmpty)
            .toSet()

    /** Every string with its key and text, comments left out. Items of plurals and arrays use the parent's key. */
    private fun stringsIn(file: File): List<Pair<String, String>> {
        val xml = file.readText().replace(comment, "")
        val result = mutableListOf<Pair<String, String>>()
        val nested = plurals.findAll(xml).toList()
        for (group in nested) {
            element.findAll(group.groupValues[3]).forEach { result += group.groupValues[2] to it.groupValues[3] }
        }
        val withoutGroups = plurals.replace(xml, "")
        for (match in element.findAll(withoutGroups)) {
            if (match.groupValues[1] != "string") continue
            val key = keyAttribute.find(match.groupValues[2])?.groupValues?.get(1) ?: continue
            result += key to match.groupValues[3]
        }
        return result
    }

    private fun allStringFiles(): List<File> =
        listOf(resources, androidResources)
            .filter(File::isDirectory)
            .flatMap { root -> root.listFiles { f -> f.isDirectory && f.name.startsWith("values") }.orEmpty().toList() }
            .flatMap { dir -> dir.listFiles { f -> f.extension == "xml" }.orEmpty().toList() }
            .sortedBy(File::getPath)

    @Test
    fun noStringInAnyLanguageSaysMetrolistOrMetroLoopExceptTheAllowList() {
        val allowed = allowedKeys()
        val files = allStringFiles()
        assertTrue(files.size > 50, "expected the string files of every language, found ${files.size}")
        val offenders =
            files.flatMap { file ->
                stringsIn(file)
                    .filter { (key, text) -> key !in allowed && name.containsMatchIn(text) }
                    .map { (key, text) -> "${file.parentFile.name}/${file.name}: $key = ${text.trim().take(80)}" }
            }
        assertEquals(
            emptyList(),
            offenders,
            "These strings say Metrolist or MetroLoop. Run python -I scripts/metroloop/rebrand_translations.py, " +
                "reword English text by hand, or (only for credits, licence notices and style names) add the key to " +
                "scripts/metroloop/metrolist-name-allowlist.txt with a reason.",
        )
    }

    @Test
    fun theAllowListStaysShortAndEveryEntryStillSaysMetrolistInEnglish() {
        val allowed = allowedKeys()
        assertTrue(allowed.size <= 20, "the allow list must stay short, it has ${allowed.size} keys")
        val english =
            File(resources, "values")
                .listFiles { f -> f.extension == "xml" }
                .orEmpty()
                .flatMap { stringsIn(it) }
                .toMap()
        val stale = allowed.filter { key -> english[key]?.let(name::containsMatchIn) != true }
        assertEquals(emptyList(), stale, "these allow-listed keys no longer say Metrolist in English; remove them")
    }

    @Test
    fun theTranslationScriptAgreesWithTheAllowList() {
        // The script and this test read the same file, so a key cannot be exempt in one and flagged in the other.
        val script = File("../scripts/metroloop/rebrand_translations.py").readText()
        assertTrue("metrolist-name-allowlist.txt" in script)
    }
}
