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
        Regex("<(string|item)(?![\\w-])([^>]*)>(.*?)</\\1>", RegexOption.DOT_MATCHES_ALL)
    private val plurals = Regex("<(plurals|string-array)\\b[^>]*\\bname=\"([^\"]+)\"[^>]*>(.*?)</\\1>", RegexOption.DOT_MATCHES_ALL)
    private val keyAttribute = Regex("\\bname=\"([^\"]+)\"")

    // "key", "language:key" or "code: regex"; the reason follows " # " (a regex may contain a bare #).
    private fun allowListEntries(): List<String> =
        allowListFile
            .readLines()
            .map { it.substringBefore(" # ").trim() }
            .filter { it.isNotEmpty() && !it.startsWith("#") }

    private fun allowedKeys(): Set<String> = allowListEntries().filterNot { it.startsWith("code:") }.toSet()

    private fun allowedCode(): List<Regex> =
        allowListEntries().filter { it.startsWith("code:") }.map { Regex(it.removePrefix("code:").trim()) }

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
                val language =
                    file.parentFile.name
                        .removePrefix("values")
                        .removePrefix("-")
                stringsIn(file)
                    .filter { (key, text) -> key !in allowed && "$language:$key" !in allowed && name.containsMatchIn(text) }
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
        val allowed = allowedKeys().filterNot { ":" in it }.toSet()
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
    fun languageEntriesStillSayMetrolistInThatLanguage() {
        val entries = allowedKeys().filter { ":" in it }
        val stale =
            entries.filter { entry ->
                val (language, key) = entry.split(":", limit = 2)
                val file = File(resources, "values-$language/strings.xml")
                !file.isFile || stringsIn(file).none { (k, text) -> k == key && name.containsMatchIn(text) }
            }
        assertEquals(emptyList(), stale, "these language entries no longer say Metrolist; remove them")
    }

    // Possessive (*+): the plain form recurses once per character and overflows the stack on very long literals.
    private val literal = Regex("\"([^\"\\\\]*+(?:\\\\.[^\"\\\\]*+)*+)\"")

    private fun kotlinFiles(): List<File> =
        listOf(
            "../androidApp/src/main",
            "src/commonMain/kotlin",
            "src/androidMain",
            "src/jvmSharedMain",
        ).map(::File).filter(File::isDirectory).flatMap { root -> root.walkTopDown().filter { it.extension == "kt" }.toList() }

    @Test
    fun noKotlinStringLiteralSaysMetrolistOrMetroLoopExceptTheAllowList() {
        val allowed = allowedCode()
        assertTrue(allowed.size <= 40, "the code allow list must stay short, it has ${allowed.size} entries")
        val used = BooleanArray(allowed.size)
        val files = kotlinFiles()
        assertTrue(files.size > 500, "expected the Kotlin sources, found ${files.size}")
        val offenders = mutableListOf<String>()
        for (file in files) {
            file.readLines().forEachIndexed { index, line ->
                val code = line.trim()
                if (listOf("import ", "package ", "//", "*", "/*").any { code.startsWith(it) }) {
                    return@forEachIndexed
                }
                for (match in literal.findAll(line)) {
                    val text = match.groupValues[1]
                    if (!name.containsMatchIn(text)) continue
                    val hits = allowed.indices.filter { allowed[it].containsMatchIn(text) }
                    hits.forEach { used[it] = true }
                    if (hits.isEmpty()) offenders += "${file.name}:${index + 1}: \"${text.take(80)}\""
                }
            }
        }
        assertEquals(
            emptyList(),
            offenders,
            "These text literals say Metrolist or MetroLoop. Reword them, or (only for schemes, folders, protocol ids, log tags, " +
                "stored keys, package names and the credit) add a `code:` line with a reason to " +
                "scripts/metroloop/metrolist-name-allowlist.txt.",
        )
        val stale = allowed.indices.filterNot { used[it] }.map { allowed[it].pattern }
        assertEquals(emptyList(), stale, "these code allow-list entries match no literal any more; remove them")
    }
}
