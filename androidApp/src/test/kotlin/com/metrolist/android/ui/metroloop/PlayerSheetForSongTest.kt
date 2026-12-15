/*
 * MetroLoop (Metrolist fork), GPL-3.0.
 * T99: the player sheet and the song.
 */

package com.metrolist.android.ui.metroloop

import com.metrolist.shared.ui.components.COLLAPSED_ANCHOR
import com.metrolist.shared.ui.components.DISMISSED_ANCHOR
import com.metrolist.shared.ui.components.EXPANDED_ANCHOR
import kotlin.test.Test
import kotlin.test.assertEquals

class PlayerSheetForSongTest {
    @Test
    fun withNoSongTheSheetGoesAway() = assertEquals(SheetMove.DISMISS, sheetMoveForSong(false, true, EXPANDED_ANCHOR))

    @Test
    fun aSongThatReturnsBeforeTheClosingPlayerHasMovedOpensItAgain() =
        assertEquals(SheetMove.EXPAND, sheetMoveForSong(true, true, DISMISSED_ANCHOR))

    @Test
    fun aSongThatReturnsToAHalfClosedSheetShowsTheMiniPlayer() =
        assertEquals(SheetMove.COLLAPSE, sheetMoveForSong(true, false, DISMISSED_ANCHOR))

    @Test
    fun theFirstSongShowsTheMiniPlayer() = assertEquals(SheetMove.COLLAPSE, sheetMoveForSong(true, false, COLLAPSED_ANCHOR))

    @Test
    fun anOpenOrOpeningPlayerStaysWhenTheSongChanges() {
        assertEquals(SheetMove.STAY, sheetMoveForSong(true, true, EXPANDED_ANCHOR))
        assertEquals(SheetMove.STAY, sheetMoveForSong(true, false, EXPANDED_ANCHOR))
    }
}
