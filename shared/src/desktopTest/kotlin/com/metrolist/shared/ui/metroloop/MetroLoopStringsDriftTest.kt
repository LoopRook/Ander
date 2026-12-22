/*
 * MetroLoop (Metrolist fork), GPL-3.0.
 * MetroLoop: T132. Every strings.xml in the values folders is Metrolist's file run through scripts/metroloop/rebrand_strings.py. This
 * fails when one was edited by hand or a sync skipped the script. It needs Python and git (with the upstream commit).
 */

package com.metrolist.shared.ui.metroloop

import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals

class MetroLoopStringsDriftTest {
    @Test
    fun stringsAreUpstreamPlusTheScript() {
        val python = if (System.getProperty("os.name").startsWith("Windows")) "python" else "python3"
        val process =
            ProcessBuilder(python, "-I", "scripts/metroloop/rebrand_strings.py", "--check")
                .directory(File(".."))
                .redirectErrorStream(true)
                .start()
        val output = process.inputStream.bufferedReader().readText()
        assertEquals(0, process.waitFor(), "See docs/metroloop/rebranding.md.\n$output")
    }
}
