/*
 * MetroLoop (Metrolist fork), GPL-3.0.
 * T138: where the sideways Home is drawn, how its columns split, how big things get and how the parts stack.
 */

package com.metrolist.shared.ui.metroloop.home

import androidx.compose.ui.geometry.Rect
import com.metrolist.shared.model.SongItem
import com.metrolist.shared.settings.HomeMixLook
import com.metrolist.shared.ui.metroloop.home.b.CUBE_LABEL_DROP
import com.metrolist.shared.ui.metroloop.home.b.FLOATING_LABEL_DROP
import com.metrolist.shared.ui.metroloop.home.b.MIX_FRONT_COUNT
import com.metrolist.shared.ui.metroloop.home.b.MIX_SIDEWAYS_LABEL_WIDTH
import com.metrolist.shared.ui.metroloop.home.b.mixSidewaysSlots
import com.metrolist.shared.ui.metroloop.home.b.todaySidewaysPanels
import com.metrolist.shared.ui.metroloop.home.bar.sidewaysPlayerEnd
import com.metrolist.shared.ui.metroloop.home.bar.sidewaysSearchStart
import com.metrolist.shared.ui.metroloop.home.picks.PickKind
import com.metrolist.shared.ui.metroloop.home.picks.PickReason
import com.metrolist.shared.ui.metroloop.home.picks.TodayPick
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class AnderHomeSidewaysTest {
    private fun drawn(
        width: Int,
        height: Int,
        rail: Boolean = width >= 600,
        touch: Boolean = true,
        desktop: Boolean = false,
    ) = anderHomeSideways(
        navigationRail = rail,
        touch = touch,
        desktopUi = desktop,
        desktopLayout = desktop,
        landscape = isSidewaysWindow(width, height),
        smallestScreenWidthDp = minOf(width, height),
    )

    @Test
    fun onlyAPhoneHeldSidewaysWithTheRailGetsTheTwoColumns() {
        assertTrue(drawn(891, 411), "sideways phone")
        assertTrue(drawn(640, 360), "small sideways phone")
        assertFalse(drawn(411, 891), "upright phone")
        assertFalse(drawn(1280, 800), "sideways tablet")
        assertFalse(drawn(840, 700), "opened foldable")
        assertFalse(drawn(891, 411, rail = false), "bottom bar kept by the user, or a tabletop fold")
        assertFalse(drawn(891, 411, touch = false), "TV or car")
        assertFalse(drawn(891, 411, desktop = true), "desk mode")
    }

    @Test
    fun neverTogetherWithTheUprightPage() {
        for (width in 320..1300 step 20) {
            for (height in 320..1300 step 20) {
                for (rail in listOf(true, false)) {
                    val upright =
                        anderHomeUpright(!rail, true, false, false, isSidewaysWindow(width, height), minOf(width, height))
                    assertFalse(upright && drawn(width, height, rail), "$width x $height, rail $rail")
                }
            }
        }
    }

    @Test
    fun theSidewaysHomeMovesTheCoverColorToo() {
        assertTrue(homeDrivesTint(homeUpright = false, homeSideways = true))
        assertFalse(homeDrivesTint(homeUpright = false, homeSideways = false), "tablets and the classic Home")
    }

    private fun near(
        expected: Float,
        actual: Float,
        what: String = "",
    ) = assertEquals(expected, actual, 0.01f, what)

    @Test
    fun theMockupPhoneSplitsAsDrawn() {
        val columns = sidewaysColumns(795f, 411f, statusBarDp = 24f, bottomDp = 74f)
        near(384f, columns.left)
        near(411f, columns.right)
        near(1f, columns.leftScale)
        near(1f, columns.rightScale)
        near(0f, columns.top)
    }

    @Test
    fun aLongerPhoneGetsWiderColumnsNotBiggerThings() {
        val columns = sidewaysColumns(950f, 411f, statusBarDp = 24f, bottomDp = 74f)
        near(1f, columns.leftScale)
        near(1f, columns.rightScale)
        assertTrue(columns.rightUnits > SIDEWAYS_RIGHT_WIDTH)
        near(950f, columns.left + columns.right)
    }

    @Test
    fun nothingGetsBiggerThanUprightAndNothingLeavesItsColumn() {
        for (width in 480..1100 step 10) {
            for (height in 320..480 step 10) {
                for (status in listOf(0f, 24f, 48f)) {
                    val columns = sidewaysColumns(width.toFloat(), height.toFloat(), status, bottomDp = 98f)
                    val where = "$width x $height, status $status"
                    val cap = sidewaysScaleCap(height.toFloat())
                    assertTrue(columns.leftScale <= cap && columns.rightScale <= cap, where)
                    assertTrue(SIDEWAYS_LEFT_WIDTH * columns.leftScale <= columns.left + 0.01f, where)
                    assertTrue(SIDEWAYS_RIGHT_WIDTH * columns.rightScale <= columns.right + 0.01f, where)
                    // Your Mix does not scroll, so it has to end above the mini player.
                    assertTrue(columns.top + SIDEWAYS_LEFT_HEIGHT * columns.leftScale <= height - 98f + 0.01f, where)
                }
            }
        }
    }

    @Test
    fun aTallerStatusBarMovesThePageDown() = near(16f, sidewaysColumns(795f, 411f, statusBarDp = 40f, bottomDp = 74f).top)

    @Test
    fun textShrinksWithASmallColumnAndFollowsTheSettingUpToAPoint() {
        near(1f, sidewaysFontScale(1f, 1f))
        near(1f, sidewaysFontScale(1f, 1.2f), "a bigger column does not grow it")
        near(0.9f, sidewaysFontScale(1f, 0.9f))
        near(1.3f, sidewaysFontScale(2f, 1f), "capped")
    }

    @Test
    fun theFirstHeadingStandsOnTheButtonsLineAndTheRestKeepTheirGaps() {
        val parts =
            sidewaysStack(
                listOf(
                    SidewaysPiece("a", 100f, 10f, heading = 6f),
                    SidewaysPiece("b", 50f, 20f, heading = 6f),
                    SidewaysPiece("c", 5f, 0f, null),
                ),
            )
        near(SIDEWAYS_HEADING_TOP - 6f, parts[0].top)
        near(parts[0].end + 20f, parts[1].top)
        near(parts[1].end, parts[2].top)
        near(SIDEWAYS_BELOW_BUTTONS, sidewaysStack(listOf(SidewaysPiece("x", 5f, 9f, null))).single().top)
        assertTrue(sidewaysStack(emptyList<SidewaysPiece<String>>()).isEmpty())
    }

    @Test
    fun theSearchFieldTakesTheRightHalfBesideThePlayer() {
        near(0f, sidewaysPlayerEnd(795f, 0f), "no search, the player has the whole row")
        for (width in listOf(520f, 795f, 950f)) {
            val playerEnds = width - sidewaysPlayerEnd(width, 1f) - SIDEWAYS_BAR_SIDE
            near(16f, sidewaysSearchStart(width) - playerEnds, "gap at $width")
            // Both are as wide as each other.
            near(playerEnds - SIDEWAYS_BAR_SIDE, width - SIDEWAYS_BAR_SIDE - sidewaysSearchStart(width), "halves at $width")
        }
        near(sidewaysPlayerEnd(795f, 1f), sidewaysPlayerEnd(795f, 3f), "an overshooting animation")
    }

    @Test
    fun yourMixStaysInsideItsColumnInEveryLook() {
        for (look in HomeMixLook.entries) {
            for (count in 0..9) {
                val slots = mixSidewaysSlots(look, count, leader = 0, order = List(count) { it })
                assertEquals(count, slots.size)
                // A slot's x and y are its middle.
                slots.filter { it.shown }.forEach {
                    val half = it.size / 2f
                    // As drawn in the mockup, the cover behind the leader's reaches a little over the rail's edge.
                    assertTrue(it.x - half >= -6f && it.x + half <= SIDEWAYS_LEFT_WIDTH, "$look $count: $it")
                    assertTrue(it.y - half >= 0f && it.y + half <= SIDEWAYS_LEFT_HEIGHT, "$look $count: $it")
                }
            }
        }
    }

    @Test
    fun noCoverOrOtherNameStandsOnAFrontCoversName() {
        for ((look, drop) in listOf(HomeMixLook.FLOATING to FLOATING_LABEL_DROP, HomeMixLook.CUBES to CUBE_LABEL_DROP)) {
            val slots = mixSidewaysSlots(look, 5, leader = 0, order = List(5) { it })
            val fronts = slots.subList(1, 1 + MIX_FRONT_COUNT)
            val names =
                fronts.map {
                    val top = it.y + it.size / 2f + drop
                    val left = it.x - MIX_SIDEWAYS_LABEL_WIDTH / 2f
                    Rect(left, top, left + MIX_SIDEWAYS_LABEL_WIDTH, top + 21f)
                }
            val covers =
                (fronts + slots[0]).map {
                    val half = it.size / 2f
                    Rect(it.x - half, it.y - half, it.x + half, it.y + half)
                }
            names.forEachIndexed { index, name ->
                assertTrue(covers.none { it.overlaps(name) }, "$look: name $index under a cover")
                assertTrue(names.filterIndexed { other, _ -> other != index }.none { it.overlaps(name) }, "$look: name $index on another")
                assertTrue(name.right <= SIDEWAYS_LEFT_WIDTH && name.bottom <= 237f, "$look: name $index leaves its room")
            }
        }
    }

    @Test
    fun theRoundButtonsStayBigEnoughAndEndAboveTheParts() {
        near(116f, sidewaysButtonsWidth(1f), "as drawn")
        near(26f, sidewaysButtonsTopDp(1f), "as drawn")
        for (scale in listOf(0.6f, 0.68f, 0.8f, 1f, 1.1f)) {
            assertTrue(sidewaysButtonDp(scale) >= 48f)
            assertTrue(sidewaysButtonsTopDp(scale) + sidewaysButtonDp(scale) <= SIDEWAYS_BELOW_BUTTONS * scale + 0.01f, "$scale")
            assertTrue(sidewaysButtonsWidth(scale) * scale >= 96f, "$scale")
        }
    }

    private val song = SongItem(id = "s", title = "Song", thumbnail = null, artists = emptyList(), album = null)

    @Test
    fun slatesThreeStayInsideTheirColumn() {
        for (count in 1..3) {
            for (column in listOf(380f, 411f, 560f)) {
                val picks = PickKind.entries.take(count).map { TodayPick(it, song, PickReason.FewSongs("Artist", 2)) }
                val panels = todaySidewaysPanels(picks, column)
                assertEquals(count, panels.size)
                panels.forEach { assertTrue(it.x >= 0f && it.x + it.w <= column, "$count in $column: $it") }
            }
        }
    }
}
