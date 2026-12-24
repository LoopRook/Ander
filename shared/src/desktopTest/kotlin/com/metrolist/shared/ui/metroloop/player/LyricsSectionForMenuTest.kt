// MetroLoop (Metrolist fork), GPL-3.0.
package com.metrolist.shared.ui.metroloop.player

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.use
import kotlin.test.Test
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertSame

/** T140: whether the player menu carries the lyrics options is decided when it opens. */
class LyricsSectionForMenuTest {
    private fun sectionsAcrossAChange(atOpen: Boolean): List<Any?> {
        var wanted by mutableStateOf(atOpen)
        val seen = mutableListOf<Any?>()
        ImageComposeScene(10, 10) {
            LyricsSectionForMenu(wanted, lyricsMenu = {}) {
                seen += LocalPlayerMenuLyrics.current
                // Read here, so the change below draws the menu again.
                wanted.hashCode()
            }
        }.use { scene ->
            scene.render(0)
            wanted = !atOpen
            Snapshot.sendApplyNotifications()
            scene.render(16_000_000L)
        }
        return seen
    }

    @Test
    fun aMenuOpenedOverLyricsKeepsTheSameSection() {
        val seen = sectionsAcrossAChange(atOpen = true)
        assertNotNull(seen.first())
        assertSame(seen.first(), seen.last())
    }

    @Test
    fun aMenuOpenedWithoutLyricsDoesNotGainOne() {
        val seen = sectionsAcrossAChange(atOpen = false)
        assertNull(seen.last())
    }
}
