/*
 * MetroLoop (Metrolist fork), GPL-3.0.
 * T108: the Library's own rules: where Slate's sheet runs, its ink, the cover shapes, the filters and the list buttons.
 */

package com.metrolist.shared.ui.metroloop.library

import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.unit.dp
import com.metrolist.shared.settings.HomeStyle
import com.metrolist.shared.settings.HomeThemeChoice
import com.metrolist.shared.ui.icons.MetrolistIcons
import com.metrolist.shared.ui.metroloop.home.HomeLookInput
import com.metrolist.shared.ui.metroloop.home.resolveHomeLook
import com.metrolist.shared.ui.screens.LibraryAutoPlaylist
import com.metrolist.shared.ui.screens.LibraryFilter
import com.metrolist.shared.ui.theme.contrastRatio
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class LibraryStyleTest {
    private val mural = resolveHomeLook(HomeLookInput(HomeStyle.HOME_A))
    private val slate = resolveHomeLook(HomeLookInput(HomeStyle.HOME_B))

    private fun span(
        visible: List<SheetItem>,
        total: Int,
    ) = sheetSpan(visible, firstIndex = 2, total = total, height = 1000f, overshoot = 60f)

    /** T133: an upright phone keeps the chosen number; a wider page gets more covers of about that size, not bigger ones. */
    @Test
    fun widePagesGetMoreColumns() {
        fun columns(
            width: Int,
            chosen: Int = LIBRARY_COLUMNS,
        ) = libraryColumnCount(width.dp, 12.dp, chosen)
        for (phone in listOf(320, 371, 440)) {
            for (chosen in 2..6) assertEquals(chosen, columns(phone, chosen), "$phone dp, $chosen chosen")
        }
        assertEquals(5, columns(771), "sideways phone")
        assertEquals(5, columns(664), "upright tablet")
        assertEquals(8, columns(1144), "sideways tablet")
        assertEquals(4, columns(771, chosen = 2), "sideways phone, two chosen upright")
        assertEquals(LIBRARY_COLUMNS, columns(0), "not measured yet")
    }

    /** T133: the background's heights follow the shorter side and stop growing at 600 dp; an upright phone's are as before. */
    @Test
    fun theBackgroundDoesNotGrowWithAWideWindow() {
        assertEquals(1080 / 392f, libraryBackgroundScale(1080, 2340, 2.625f))
        assertEquals(1080 / 392f, libraryBackgroundScale(2340, 1080, 2.625f), "the same phone sideways")
        assertEquals(1200 / 392f, libraryBackgroundScale(2560, 1600, 2f), "tablet")
        assertEquals(1200 / 392f, libraryBackgroundScale(1600, 2560, 2f), "upright tablet")
    }

    @Test
    fun sheetIsNotDrawnBeforeItsFirstItemIsReached() {
        assertNull(span(emptyList(), 10))
        assertNull(span(listOf(SheetItem(0, 0f, 400f), SheetItem(1, 400f, 400f)), 10))
    }

    @Test
    fun sheetStartsAtItsFirstItemAndRunsOffTheScreenWhileMoreFollows() {
        val visible = listOf(SheetItem(0, 0f, 400f), SheetItem(2, 420f, 468f), SheetItem(3, 480f, 700f))
        assertEquals(SheetSpan(420f, 1060f), span(visible, 10))
    }

    @Test
    fun sheetScrolledPastItsTopStartsAboveTheScreen() {
        assertEquals(SheetSpan(-60f, 1060f), span(listOf(SheetItem(5, -20f, 200f), SheetItem(6, -20f, 200f)), 10))
    }

    @Test
    fun sheetEndsUnderTheLowestCoverOfTheLastLine() {
        val visible = listOf(SheetItem(2, 100f, 148f), SheetItem(3, 160f, 380f), SheetItem(4, 160f, 340f))
        assertEquals(SheetSpan(100f, 380f), span(visible, 5))
    }

    @Test
    fun textOnTheSheetReadsInEveryTheme() {
        for (theme in HomeThemeChoice.entries) {
            val sheet = resolveHomeLook(HomeLookInput(HomeStyle.HOME_B, themeB = theme)).onSheet()
            assertTrue(contrastRatio(sheet.ink, sheet.background) >= 4.5, "ink, $theme")
            assertTrue(contrastRatio(sheet.inkSoft, sheet.background) >= 4.5, "soft ink, $theme")
            assertFalse(sheet.isDark, "the sheet is light, $theme")
        }
    }

    @Test
    fun filtersStaySeenOnAPageOfTheirOwnColour() {
        assertEquals(mural.panel, libraryFill(mural))
        val white = mural.copy(background = mural.panel, backgroundTop = mural.panel)
        assertTrue(contrastRatio(libraryFill(white), white.background) >= 1.1)
    }

    @Test
    fun onlyMuralRoundsArtists() {
        assertEquals(CircleShape, libraryCoverShape(mural, isArtist = true, radius = 16.dp))
        assertEquals(RoundedCornerShape(16.dp), libraryCoverShape(mural, isArtist = false, radius = 16.dp))
        assertEquals(RectangleShape, libraryCoverShape(slate, isArtist = true, radius = 16.dp))
        assertEquals(RectangleShape, libraryCoverShape(slate, isArtist = false, radius = 16.dp))
    }

    @Test
    fun spacingIsMetrolistsOwnWithoutAStyle() {
        assertNull(libraryColumnGap(null))
        assertNull(libraryRowGap(null, isGridView = true))
        assertEquals(20.dp, librarySide(mural))
        assertEquals(28.dp, librarySide(slate))
    }

    @Test
    fun everyFilterIsOfferedAndPodcastsCanBeHidden() {
        assertEquals(LibraryFilter.entries.toSet(), libraryFilters(false).filterNotNull().toSet())
        assertNull(libraryFilters(false).first())
        assertFalse(LibraryFilter.PODCASTS in libraryFilters(true))
        assertEquals(LibraryFilter.entries.size, libraryFilters(true).size)
    }

    @Test
    fun automaticListsOpenOnATapAndShowTheirMenuOnALongPress() {
        val uploaded = LibraryAutoPlaylist("uploaded", "Uploaded", "", MetrolistIcons.Default.Add, badge = "New")
        val calls = mutableListOf<String>()
        val choice = autoListChoices(listOf(uploaded), { calls += "open $it" }, { calls += "menu ${it.type}" }).single()
        choice.onClick()
        assertNotNull(choice.onLongClick).invoke()
        assertEquals(listOf("open uploaded", "menu uploaded"), calls)
        assertEquals("New", choice.badge)
        assertTrue(choice.opens)
        assertNull(autoListChoices(listOf(uploaded), {}, null).single().onLongClick)
    }
}
