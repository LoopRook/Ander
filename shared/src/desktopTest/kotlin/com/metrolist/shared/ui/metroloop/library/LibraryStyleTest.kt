/*
 * MetroLoop (Metrolist fork), GPL-3.0.
 * T108: the Library's own rules: where Slate's sheet runs, its ink, the cover shapes, the filters and the list buttons.
 */

package com.metrolist.shared.ui.metroloop.library

import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.metrolist.shared.settings.HomeStyle
import com.metrolist.shared.settings.HomeThemeChoice
import com.metrolist.shared.settings.LibraryGridPinch
import com.metrolist.shared.ui.icons.MetrolistIcons
import com.metrolist.shared.ui.metroloop.home.HomeLookInput
import com.metrolist.shared.ui.metroloop.home.b.ellipseGlow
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
        assertEquals(13, columns(1200, chosen = 5), "a wide page's covers never get narrower than 80 dp")
        assertEquals(13, columns(1200, chosen = 6), "the same limit, not 16 covers")
        assertEquals(4, columns(1200, chosen = 1), "nor wider than 240 dp")
    }

    /** T133: a pinch on a wide page starts at the covers on screen, moves one at a time and never touches the upright choice. */
    @Test
    fun aPinchOnAWidePageMovesOneCoverAtATime() {
        val gap = 12.dp
        val tablet = 1144.dp
        assertTrue(isWideLibraryGrid(tablet, gap))
        assertFalse(isWideLibraryGrid(440.dp, gap))
        val shown = libraryColumnCount(tablet, gap, LIBRARY_COLUMNS)
        assertEquals(8, shown)

        fun after(zoom: Float): Int {
            val columns = LibraryGridPinch(shown, libraryWideColumns(tablet, gap)).zoomBy(zoom)
            return libraryColumnCount(tablet, gap, LIBRARY_COLUMNS, libraryCoverWidth(tablet, gap, columns))
        }
        assertEquals(9, after(0.8f), "pinched in once")
        assertEquals(7, after(1.25f), "pinched out once")
        assertEquals(libraryWideColumns(tablet, gap).last, after(0.01f), "pinched in all the way")
        assertEquals(libraryWideColumns(tablet, gap).first, after(100f), "pinched out all the way")

        val nine = libraryCoverWidth(tablet, gap, 9)
        for (chosen in 2..5) assertEquals(chosen, libraryColumnCount(371.dp, gap, chosen, nine), "upright phone, $chosen chosen")
        assertEquals(5, libraryColumnCount(664.dp, gap, LIBRARY_COLUMNS, nine), "the same tablet upright")
    }

    @Test
    fun aSavedCoverWidthGivesBackItsColumns() {
        for (width in 516..2000) {
            for (columns in libraryWideColumns(width.dp, 12.dp)) {
                val saved = libraryCoverWidth(width.dp, 12.dp, columns)
                assertEquals(columns, libraryColumnCount(width.dp, 12.dp, LIBRARY_COLUMNS, saved), "$width dp, $columns columns")
            }
        }
    }

    /** T133: beside a long title the filters keep 200 dp, or in the narrowest windows two thirds of the line. */
    @Test
    fun theFiltersKeepRoomBesideTheTitle() {
        assertEquals(220.dp, lowTitleMaxWidth(700.dp))
        assertEquals(172.dp, lowTitleMaxWidth(372.dp), "600 dp window with the rail and two buttons")
        for (line in 200..700) {
            val filters = line.dp - lowTitleMaxWidth(line.dp)
            assertTrue(filters >= minOf(200.dp, line.dp * 0.64f), "$line dp leaves $filters")
        }
    }

    /** T133: Back closes the search on the page even before a word is typed; podcasts and the classic look are left alone. */
    @Test
    fun backEndsAnOpenSearchBeforeItLeavesTheFilter() {
        assertTrue(libraryBackEndsSearch(styled = true, podcasts = false, open = true, query = ""))
        assertTrue(libraryBackEndsSearch(styled = true, podcasts = false, open = false, query = "a"))
        assertFalse(libraryBackEndsSearch(styled = true, podcasts = false, open = false, query = ""))
        assertFalse(libraryBackEndsSearch(styled = true, podcasts = true, open = true, query = "a"))
        assertFalse(libraryBackEndsSearch(styled = false, podcasts = false, open = true, query = "a"))
    }

    /** T133: the background's heights follow the shorter side and stop growing at 600 dp; an upright phone's are as before. */
    @Test
    fun theBackgroundDoesNotGrowWithAWideWindow() {
        assertEquals(1080 / 392f, libraryBackgroundScale(1080, 2340, 2.625f))
        assertEquals(1080 / 392f, libraryBackgroundScale(2340, 1080, 2.625f), "the same phone sideways")
        assertEquals(1200 / 392f, libraryBackgroundScale(2560, 1600, 2f), "tablet")
        assertEquals(1200 / 392f, libraryBackgroundScale(1600, 2560, 2f), "upright tablet")
        assertEquals(0f, libraryBackgroundScale(0, 1080, 2f), "no width yet")
        assertEquals(0f, libraryBackgroundScale(1080, 0, 2f), "no height yet")
    }

    /** T133: in a window with no size yet a glow has no radius; it must draw nothing instead of dividing by zero. */
    @Test
    fun aGlowWithoutASizeDrawsNothing() {
        val image = ImageBitmap(4, 4)
        CanvasDrawScope().draw(Density(1f), LayoutDirection.Ltr, Canvas(image), Size(4f, 4f)) {
            ellipseGlow(Color.Red, 2f, 2f, rx = 0f, ry = 0f, stop = 0.5f)
            ellipseGlow(Color.Red, 2f, 2f, rx = 2f, ry = 0f, stop = 0.5f)
        }
        assertEquals(Color.Transparent, image.toPixelMap()[2, 2])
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
