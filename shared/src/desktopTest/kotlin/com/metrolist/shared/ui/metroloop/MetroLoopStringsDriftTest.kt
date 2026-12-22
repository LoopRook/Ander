/*
 * MetroLoop (Metrolist fork), GPL-3.0.
 * MetroLoop: T132. Every strings.xml in the values folders is Metrolist's file run through
 * scripts/metroloop/rebrand_strings.py. This fails when one was edited by hand or a sync skipped the script. It is
 * skipped, with the reason, where it cannot run: no Python, no git, or a shallow clone without Metrolist's commit.
 */

package com.metrolist.shared.ui.metroloop

import org.junit.Assume.assumeTrue
import java.io.File
import java.io.IOException
import kotlin.test.Test
import kotlin.test.assertEquals

class MetroLoopStringsDriftTest {
    private fun isPython3(command: String): Boolean =
        try {
            ProcessBuilder(command, "-c", "import sys; sys.exit(sys.version_info[0] != 3)")
                .redirectOutput(ProcessBuilder.Redirect.DISCARD)
                .redirectError(ProcessBuilder.Redirect.DISCARD)
                .start()
                .waitFor() == 0
        } catch (_: IOException) {
            false
        }

    private fun skipUnless(
        condition: Boolean,
        reason: String,
    ) {
        if (!condition) println("MetroLoopStringsDriftTest skipped: $reason")
        assumeTrue(reason, condition)
    }

    @Test
    fun stringsAreUpstreamPlusTheScript() {
        val python = listOf("python3", "python").firstOrNull(::isPython3)
        skipUnless(python != null, "no Python 3 on the PATH")
        val process =
            ProcessBuilder(python!!, "-I", "scripts/metroloop/rebrand_strings.py", "--check")
                .directory(File(".."))
                .redirectErrorStream(true)
                .start()
        val output = process.inputStream.bufferedReader().readText()
        val exit = process.waitFor()
        skipUnless(exit != 3, output.trim())
        assertEquals(0, exit, "See docs/metroloop/rebranding.md.\n$output")
    }
}
