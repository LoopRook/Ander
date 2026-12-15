/*
 * MetroLoop (Metrolist fork), GPL-3.0.
 * T85: every seek source name in the app is classified as the owner's or the app's. A clip ends on the owner's seeks and not on
 * the app's own, so an upstream merge that adds a new name must fail here until the name is put in one of the two sets.
 */

package com.metrolist.shared.ui.metroloop.home.sound

import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class SeekSourceNamesTest {
    private val roots = listOf(File("src"), File("../androidApp/src"))

    private fun sources(): List<File> =
        roots
            .flatMap { root -> root.walkTopDown().filter { it.isFile && it.extension == "kt" }.toList() }
            .filter { file ->
                val path = file.path.replace('\\', '/')
                listOf("/commonTest/", "/desktopTest/", "/androidTest/", "/test/").none { it in path }
            }

    /** The text of the first argument of a `PlaybackSeekSource(` call starting at [open] (just after the parenthesis). */
    private fun firstArgument(
        text: String,
        open: Int,
    ): String {
        var depth = 0
        var i = open
        while (i < text.length) {
            val c = text[i]
            if (c == '(') depth++
            if (c == ')') {
                if (depth == 0) break
                depth--
            }
            if (c == ',' && depth == 0) break
            i++
        }
        return text.substring(open, i)
    }

    private val callStart = Regex("""(?<!class )PlaybackSeekSource\(""")
    private val literal = Regex(""""([^"]*)"""")

    private fun namesFound(): Map<String, MutableList<String>> {
        val found = LinkedHashMap<String, MutableList<String>>()
        for (file in sources()) {
            val text = file.readText()
            for (match in callStart.findAll(text)) {
                val argument = firstArgument(text, match.range.last + 1)
                val names = literal.findAll(argument).map { it.groupValues[1] }.toList()
                val where = "${file.name}:${text.substring(0, match.range.first).count { it == '\n' } + 1}"
                if (names.isEmpty()) {
                    found.getOrPut("<not a string in the source: ${argument.trim()}>") { ArrayList() } += where
                }
                names.forEach { found.getOrPut(it) { ArrayList() } += where }
            }
        }
        return found
    }

    @Test
    fun theScanFindsTheSourcesItShould() {
        val names = namesFound().keys
        // If the files moved or the scan went blind it would pass with nothing to check.
        for (known in listOf("seek_bar", "player_skip", "lyrics_tap", "media_session", "device_connect", "recovery", "queue_restore")) {
            assertTrue(known in names, "the scan did not find $known; found $names")
        }
    }

    @Test
    fun everySeekSourceNameIsClassified() {
        val unknown = namesFound().filterKeys { it !in OWNER_SEEK_SOURCES && it !in APP_SEEK_SOURCES }
        assertEquals(
            emptyMap(),
            unknown,
            "Seek source names that are in neither OWNER_SEEK_SOURCES nor APP_SEEK_SOURCES (WebSound.kt). Decide whether " +
                "the owner or the app made the move and add the name to one set.",
        )
    }

    @Test
    fun noNameIsInBothSets() {
        assertEquals(emptySet(), OWNER_SEEK_SOURCES.intersect(APP_SEEK_SOURCES))
    }

    @Test
    fun theAppsOwnNamesAreNeverTheOwners() {
        for (name in listOf("seek_bar", "player_skip", "lyrics_tap", "other", "media_session", "device_connect")) {
            assertTrue(isOwnerSeekSource(name), name)
        }
        for (name in APP_SEEK_SOURCES + "never-seen") assertFalse(isOwnerSeekSource(name), name)
    }

    @Test
    fun theScanSeesANameOnTheNextLine() {
        val text = "PlaybackSeekSource(\n    \"lyrics_tap\",\n    mapOf()\n)"
        val open = text.indexOf('(') + 1
        assertEquals("lyrics_tap", literal.find(firstArgument(text, open))!!.groupValues[1])
    }
}
