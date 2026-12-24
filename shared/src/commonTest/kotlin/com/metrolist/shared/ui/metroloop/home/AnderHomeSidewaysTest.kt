/*
 * MetroLoop (Metrolist fork), GPL-3.0.
 * T138: where the sideways Home is drawn, how its columns split, how big things get and how the parts stack.
 */

package com.metrolist.shared.ui.metroloop.home

import androidx.compose.ui.geometry.Rect
import com.metrolist.shared.model.SongItem
import com.metrolist.shared.settings.HomeMixLook
import com.metrolist.shared.ui.metroloop.explore.exploreSidewaysLeft
import com.metrolist.shared.ui.metroloop.home.a.HomeAPart
import com.metrolist.shared.ui.metroloop.home.a.HomeAPodcastPart
import com.metrolist.shared.ui.metroloop.home.a.HomeAPodcastSection
import com.metrolist.shared.ui.metroloop.home.a.HomeASection
import com.metrolist.shared.ui.metroloop.home.a.MIX_A_WHY_LED_GAP
import com.metrolist.shared.ui.metroloop.home.a.MIX_A_WHY_LEFT
import com.metrolist.shared.ui.metroloop.home.a.MIX_A_WHY_NUMBERS_GAP
import com.metrolist.shared.ui.metroloop.home.a.MixASidewaysPose
import com.metrolist.shared.ui.metroloop.home.a.MixAUprightPose
import com.metrolist.shared.ui.metroloop.home.a.MixAWhyPlace
import com.metrolist.shared.ui.metroloop.home.a.SidewaysArea
import com.metrolist.shared.ui.metroloop.home.a.TODAY_A_SIDEWAYS_HEIGHT
import com.metrolist.shared.ui.metroloop.home.a.homeAPodcastSidewaysParts
import com.metrolist.shared.ui.metroloop.home.a.homeASidewaysParts
import com.metrolist.shared.ui.metroloop.home.a.mixAWhyPlace
import com.metrolist.shared.ui.metroloop.home.a.sidewaysSortShift
import com.metrolist.shared.ui.metroloop.home.a.todayASidewaysCard
import com.metrolist.shared.ui.metroloop.home.b.CUBE_LABEL_DROP
import com.metrolist.shared.ui.metroloop.home.b.FLOATING_LABEL_DROP
import com.metrolist.shared.ui.metroloop.home.b.HomeBPart
import com.metrolist.shared.ui.metroloop.home.b.HomeBSection
import com.metrolist.shared.ui.metroloop.home.b.MIX_B_TITLE_SP
import com.metrolist.shared.ui.metroloop.home.b.MIX_FRONT_COUNT
import com.metrolist.shared.ui.metroloop.home.b.MIX_SIDEWAYS_LABEL_LINE
import com.metrolist.shared.ui.metroloop.home.b.MIX_SIDEWAYS_LABEL_LOWER
import com.metrolist.shared.ui.metroloop.home.b.MIX_SIDEWAYS_LABEL_WIDTH
import com.metrolist.shared.ui.metroloop.home.b.MixBSideways
import com.metrolist.shared.ui.metroloop.home.b.PodcastPart
import com.metrolist.shared.ui.metroloop.home.b.PodcastSection
import com.metrolist.shared.ui.metroloop.home.b.TODAY_SIDEWAYS_HEIGHT
import com.metrolist.shared.ui.metroloop.home.b.homeBPodcastSidewaysParts
import com.metrolist.shared.ui.metroloop.home.b.homeBSidewaysParts
import com.metrolist.shared.ui.metroloop.home.b.infoGrowth
import com.metrolist.shared.ui.metroloop.home.b.mixSidewaysSlots
import com.metrolist.shared.ui.metroloop.home.b.todaySidewaysPanels
import com.metrolist.shared.ui.metroloop.home.bar.sidewaysSearchWidth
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
                // The mini player's row at the usual text size, at the biggest (text 2, 88 dp), and with a system bar under it.
                for ((status, bottom) in listOf(0f to 76f, 24f to 76f, 48f to 88f, 24f to 136f)) {
                    val columns = sidewaysColumns(width.toFloat(), height.toFloat(), status, bottomDp = bottom)
                    val where = "$width x $height, status $status, bottom $bottom"
                    val cap = sidewaysScaleCap(height.toFloat())
                    assertTrue(columns.leftScale <= cap && columns.rightScale <= cap, where)
                    assertTrue(SIDEWAYS_LEFT_WIDTH * columns.leftScale <= columns.left + 0.01f, where)
                    assertTrue(SIDEWAYS_RIGHT_WIDTH * columns.rightScale <= columns.right + 0.01f, where)
                    // Your Mix does not scroll, so it has to end above the mini player.
                    assertTrue(columns.top + SIDEWAYS_LEFT_HEIGHT * columns.leftScale <= height - bottom + 0.01f, where)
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
                scale = 1f,
            )
        near(SIDEWAYS_HEADING_TOP - 6f, parts[0].top)
        near(parts[0].end + 20f, parts[1].top)
        near(parts[1].end, parts[2].top)
        near(SIDEWAYS_BELOW_BUTTONS, sidewaysStack(listOf(SidewaysPiece("x", 5f, 9f, null)), 1f).single().top)
        assertTrue(sidewaysStack(emptyList<SidewaysPiece<String>>(), 1f).isEmpty())
    }

    @Test
    fun theCardIsAsWideAsTheRightColumn() {
        for (row in 600..1060 step 10) {
            val page = row - SIDEWAYS_RAIL_WIDTH
            val column = SIDEWAYS_RAIL_WIDTH + sidewaysColumns(page, 411f, statusBarDp = 24f, bottomDp = 76f).left
            near(column, row - SIDEWAYS_BAR_SIDE - sidewaysCardWidth(row.toFloat()), "Home's column at $row")
            near(column, SIDEWAYS_RAIL_WIDTH + exploreSidewaysLeft(page), "Search's column at $row")
        }
        near(399f, sidewaysCardWidth(891f), "the mockup's phone")
        near(269.24f, sidewaysCardWidth(640f), "a small phone")
        near(0f, sidewaysCardWidth(90f), "no room at all")
    }

    @Test
    fun theSearchFieldEndsAGapBeforeTheCard() {
        for (row in 600..1060 step 10) {
            // Beside the rail, and while the rail goes.
            for (start in listOf(SIDEWAYS_RAIL_WIDTH, 40f, 0f)) {
                val cardStarts = row - SIDEWAYS_BAR_SIDE - sidewaysCardWidth(row.toFloat())
                val fieldEnds = start + SIDEWAYS_BAR_SIDE + sidewaysSearchWidth(row.toFloat(), start, hasMusic = true)
                near(16f, cardStarts - fieldEnds, "gap at $row beside $start")
            }
        }
        near(356f, sidewaysSearchWidth(891f, 96f, hasMusic = true), "the mockup's phone")
        near(234.76f, sidewaysSearchWidth(640f, 96f, hasMusic = true), "a small phone")
    }

    @Test
    fun withoutMusicTheSearchFieldIsNeverSmall() {
        near(356f, sidewaysSearchWidth(891f, 96f, hasMusic = false), "it does not move when the music starts")
        near(320f, sidewaysSearchWidth(640f, 96f, hasMusic = false), "a small phone")
        near(276f, sidewaysSearchWidth(396f, 96f, hasMusic = false), "never past the row")
        near(0f, sidewaysSearchWidth(100f, 96f, hasMusic = true), "no room at all")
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

    /** Phones and text sizes: [check] gets the left column's scale and how much taller than drawn its text is. */
    private fun everyText(check: (scale: Float, text: Float, where: String) -> Unit) {
        for ((width, height) in listOf(544f to 360f, 600f to 360f, 700f to 393f, 795f to 411f, 950f to 480f)) {
            for (font in listOf(0.85f, 1f, 1.15f, 1.3f, 1.5f, 2f)) {
                val scale = sidewaysColumns(width, height, statusBarDp = 24f, bottomDp = 76f).leftScale
                check(scale, sidewaysTextFactor(sidewaysFontScale(font, scale), scale), "$width x $height, font $font")
            }
        }
    }

    @Test
    fun aSmallPhonesTextStillCountsAsLarge() {
        val scale = 544f / 795f
        near(1.3f, sidewaysTextFactor(sidewaysFontScale(1.3f, scale), scale))
        near(1f, sidewaysTextFactor(sidewaysFontScale(1f, scale), scale))
        assertTrue(sidewaysTextFactor(sidewaysFontScale(1f, 1.2f), 1.2f) < 1f, "a bigger column has more room for the same text")
    }

    @Test
    fun slatesTitleEndsAboveTheLineUnderItAndThatAboveTheCover() =
        everyText { _, text, where ->
            val title = MixBSideways.titleTop + sidewaysFixedSp(MIX_B_TITLE_SP, text) * text
            assertTrue(title <= MixBSideways.ledTop, "$where: the title ends at $title")
            val led = MixBSideways.ledTop + MixBSideways.ledLine * text
            val cover = mixSidewaysSlots(HomeMixLook.CUBES, 5, leader = 0, order = List(5) { it })[0].let { it.y - it.size / 2f }
            assertTrue(led <= cover, "$where: the line ends at $led, the cover starts at $cover")
        }

    @Test
    fun slatesInfoPanelHoldsItsWords() =
        everyText { _, text, where ->
            val room = MixBSideways.infoHeight + MixBSideways.infoGrowth(text) - 2 * MixBSideways.infoPadY
            assertTrue(sidewaysFixedSp(MixBSideways.infoSp, text) * text <= MixBSideways.infoSp + 0.01f, where)
            // Two lines of "new to you" and the words of "See the songs" under them.
            val words = MixBSideways.infoNewTop + 2 * 15.6f * text + 13f * text
            assertTrue(words <= room, "$where: $words in $room")
        }

    @Test
    fun muralsTextStaysUnderTheCoverAndAboveTheMiniPlayer() {
        val pose = MixASidewaysPose
        val cover = pose.slot(0f, 0).let { it.y + it.size }
        val gaps = MIX_A_WHY_LED_GAP + MIX_A_WHY_NUMBERS_GAP
        // Inter's lines are 1.21 high; the other two are a taller font and the lines' full 1.4.
        for (line in listOf(1.21f, 1.3f, 1.4f)) {
            everyText { _, text, where ->
                val drawn = (pose.ledSp + pose.bodySp) * line * text
                val place = mixAWhyPlace(pose, drawn, gaps)
                val top = place.bottom - drawn * place.text - gaps
                assertTrue(top >= cover - 0.01f, "$where, line $line: the text starts at $top, the cover ends at $cover")
                assertTrue(place.bottom <= SIDEWAYS_LEFT_HEIGHT, where)
                assertTrue(place.text >= 0.75f, "$where, line $line: text at ${place.text}")
            }
        }
        val drawn = mixAWhyPlace(pose, (pose.ledSp + pose.bodySp) * 1.21f, gaps)
        near(pose.whyBottom, drawn.bottom, "the usual text size is as drawn")
        near(1f, drawn.text)
        assertEquals(
            MixAWhyPlace(MixAUprightPose.whyBottom, MixAUprightPose.whyMaxHeight, 1f),
            mixAWhyPlace(MixAUprightPose, 500f, gaps),
            "upright nothing gives way",
        )
    }

    @Test
    fun muralsCoversStayInTheirColumnClearOfTheButton() {
        val pose = MixASidewaysPose
        val covers = List(pose.covers) { pose.slot(0f, it) }
        covers.forEach {
            assertTrue(it.x >= 0f && it.x + it.size <= SIDEWAYS_LEFT_WIDTH, "$it")
            assertTrue(it.y >= 0f && (it.y + it.size <= pose.playTop || it.x + it.size <= pose.playLeft), "$it")
        }
        // The title's letters end at 86 (measured in a picture).
        assertTrue(covers.first().y >= 92f, "the leader has a little room under the title")
        assertTrue(MIX_A_WHY_LEFT + pose.whyWidth <= pose.playLeft, "the text ends before the button")
        assertTrue(pose.playLeft + pose.playSize <= SIDEWAYS_LEFT_WIDTH && pose.playTop + pose.playSize <= SIDEWAYS_LEFT_HEIGHT)
    }

    @Test
    fun noCoverOrOtherNameStandsOnAFrontCoversName() =
        everyText { _, text, where ->
            for ((look, drop) in listOf(HomeMixLook.FLOATING to FLOATING_LABEL_DROP, HomeMixLook.CUBES to CUBE_LABEL_DROP)) {
                frontNamesAreClear(look, drop + MIX_SIDEWAYS_LABEL_LOWER, text, where)
            }
        }

    private fun frontNamesAreClear(
        look: HomeMixLook,
        drop: Float,
        text: Float,
        where: String,
    ) {
        val panel = MixBSideways.infoTop - MixBSideways.infoGrowth(text)
        val slots = mixSidewaysSlots(look, 5, leader = 0, order = List(5) { it })
        val fronts = slots.subList(1, 1 + MIX_FRONT_COUNT)
        val names =
            fronts.map {
                val top = it.y + it.size / 2f + drop
                val left = it.x - MIX_SIDEWAYS_LABEL_WIDTH / 2f
                Rect(left, top, left + MIX_SIDEWAYS_LABEL_WIDTH, top + MIX_SIDEWAYS_LABEL_LINE * text)
            }
        val covers =
            (fronts + slots[0]).map {
                val half = it.size / 2f
                Rect(it.x - half, it.y - half, it.x + half, it.y + half)
            }
        names.forEachIndexed { index, name ->
            assertTrue(covers.none { it.overlaps(name) }, "$where, $look: name $index under a cover")
            assertTrue((names - name).none { it.overlaps(name) }, "$where, $look: name $index on another")
            assertTrue(name.right <= SIDEWAYS_LEFT_WIDTH, "$where, $look: name $index leaves its column")
            assertTrue(name.bottom <= panel - 4f, "$where, $look: name $index ends at ${name.bottom}, the panel starts at $panel")
        }
    }

    @Test
    fun theRoundButtonsStayBigEnoughAndEndAboveTheParts() {
        near(116f, sidewaysButtonsWidth(1f), "as drawn")
        near(26f, sidewaysButtonsTopDp(1f), "as drawn")
        near(SIDEWAYS_BELOW_BUTTONS, sidewaysBelowButtons(1f), "as drawn")
        for (scale in listOf(0.5f, 0.55f, 0.574f, 0.6f, 0.68f, 0.8f, 1f, 1.1f)) {
            assertTrue(sidewaysButtonDp(scale) >= 48f)
            val first = sidewaysStack(listOf(SidewaysPiece("x", 5f, 0f, heading = null)), scale).single()
            assertTrue(sidewaysButtonsTopDp(scale) + sidewaysButtonDp(scale) <= first.top * scale + 0.01f, "$scale")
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
                panels.forEach {
                    assertTrue(it.x >= 0f && it.x + it.w <= column, "$count in $column: $it")
                    assertTrue(it.y >= 0f && it.y + it.h <= TODAY_SIDEWAYS_HEIGHT, "$count in $column: $it")
                }
            }
        }
    }

    @Test
    fun muralsCardFitsItsColumnAndLargeTextTakesALineLess() {
        for (column in listOf(320f, 411f, 560f)) {
            val card = todayASidewaysCard(column, textFactor = 1f)
            assertTrue(card.side >= 0f && card.width in 1f..column, "$column: ${card.width}")
            assertEquals(TODAY_A_SIDEWAYS_HEIGHT, card.top + card.height)
        }
        assertEquals(2, todayASidewaysCard(411f, textFactor = 1f).reasonLines)
        assertEquals(1, todayASidewaysCard(411f, textFactor = 1.3f).reasonLines)
    }

    @Test
    fun theSortIconMovesInOnlyBesideTheRoundButtons() {
        near(0f, sidewaysSortShift(null, 372f), "upright")
        near(0f, sidewaysSortShift(SidewaysArea(411f), 372f), "further down the page")
        near(372f - (411f - 116f - 14f), sidewaysSortShift(SidewaysArea(411f, 116f), 372f))
        near(0f, sidewaysSortShift(SidewaysArea(600f, 116f), 372f), "a wide column has room")
    }

    private fun <T> inOrder(
        parts: List<SidewaysPart<T>>,
        expected: List<T>,
    ) {
        assertEquals(expected, parts.map { it.part })
        parts.zipWithNext { a, b -> assertTrue(b.top >= a.end, "$b over $a") }
    }

    @Test
    fun theRightColumnHoldsEveryPartButTheLeftOne() {
        for (scale in listOf(0.55f, 1f)) {
            val mural = homeASidewaysParts(HomeAPart.entries.map { HomeASection(it, 0f, 100f) }, scale)
            inOrder(mural, HomeAPart.entries - HomeAPart.MIX)
            val slate = homeBSidewaysParts(HomeBPart.entries.map { HomeBSection(it, 0f, 100f) }, scale)
            inOrder(slate, HomeBPart.entries - HomeBPart.MIX)
            inOrder(
                homeAPodcastSidewaysParts(HomeAPodcastPart.entries.map { HomeAPodcastSection(it, 0f, 100f) }, scale),
                listOf(HomeAPodcastPart.SHOWS, HomeAPodcastPart.NEW_ACCOUNT, HomeAPodcastPart.ALSO, HomeAPodcastPart.HOW_LONG),
            )
            inOrder(
                homeBPodcastSidewaysParts(PodcastPart.entries.map { PodcastSection(it, 0f, 100f) }, scale),
                listOf(PodcastPart.SHOWS, PodcastPart.NEW_ACCOUNT, PodcastPart.TIME, PodcastPart.POPULAR),
            )
            // A first part with no heading line of its own goes below the buttons.
            val web = homeASidewaysParts(listOf(HomeASection(HomeAPart.WEB, 0f, 100f)), scale).single()
            near(sidewaysBelowButtons(scale), web.top)
        }
        near(SIDEWAYS_HEADING_TOP, homeASidewaysParts(listOf(HomeASection(HomeAPart.TODAY, 0f, 1f)), 1f).single().top)
        assertTrue(homeASidewaysParts(emptyList(), 1f).isEmpty())
    }
}
