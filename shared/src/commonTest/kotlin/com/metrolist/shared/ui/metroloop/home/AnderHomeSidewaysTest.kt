/*
 * MetroLoop (Metrolist fork), GPL-3.0.
 * T138: where the sideways Home is drawn, how its columns split, how big things get and how the parts stack.
 */

package com.metrolist.shared.ui.metroloop.home

import androidx.compose.ui.geometry.Rect
import com.metrolist.shared.model.SongItem
import com.metrolist.shared.settings.HomeMixLook
import com.metrolist.shared.ui.metroloop.explore.exploreSidewaysLeft
import com.metrolist.shared.ui.metroloop.home.a.CARRY_SIDEWAYS_PLAY
import com.metrolist.shared.ui.metroloop.home.a.CARRY_SIDEWAYS_PLAY_PAD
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
import com.metrolist.shared.ui.metroloop.home.a.PETALS_HEADING_TOP
import com.metrolist.shared.ui.metroloop.home.a.TODAY_A_SIDEWAYS_HEIGHT
import com.metrolist.shared.ui.metroloop.home.a.homeAPodcastSidewaysParts
import com.metrolist.shared.ui.metroloop.home.a.homeASidewaysParts
import com.metrolist.shared.ui.metroloop.home.a.mixAWhyPlace
import com.metrolist.shared.ui.metroloop.home.a.todayASidewaysCard
import com.metrolist.shared.ui.metroloop.home.b.CUBE_LABEL_DROP
import com.metrolist.shared.ui.metroloop.home.b.FLOATING_LABEL_DROP
import com.metrolist.shared.ui.metroloop.home.b.HomeBPart
import com.metrolist.shared.ui.metroloop.home.b.HomeBSection
import com.metrolist.shared.ui.metroloop.home.b.MIX_B_TITLE_SP
import com.metrolist.shared.ui.metroloop.home.b.MIX_FRONT_COUNT
import com.metrolist.shared.ui.metroloop.home.b.MIX_SIDEWAYS_COVER_TOUCH_MOST
import com.metrolist.shared.ui.metroloop.home.b.MIX_SIDEWAYS_LABEL_LINE
import com.metrolist.shared.ui.metroloop.home.b.MIX_SIDEWAYS_LABEL_LOWER
import com.metrolist.shared.ui.metroloop.home.b.MIX_SIDEWAYS_LABEL_WIDTH
import com.metrolist.shared.ui.metroloop.home.b.MixBSideways
import com.metrolist.shared.ui.metroloop.home.b.MixBSidewaysFronts
import com.metrolist.shared.ui.metroloop.home.b.PODCAST_LIST_HEADING_TOP
import com.metrolist.shared.ui.metroloop.home.b.PODCAST_TIME_HEADING_TOP
import com.metrolist.shared.ui.metroloop.home.b.PodcastPart
import com.metrolist.shared.ui.metroloop.home.b.PodcastSection
import com.metrolist.shared.ui.metroloop.home.b.TODAY_SIDEWAYS_HEIGHT
import com.metrolist.shared.ui.metroloop.home.b.carryCover
import com.metrolist.shared.ui.metroloop.home.b.carryHeadingPlace
import com.metrolist.shared.ui.metroloop.home.b.carryPanel
import com.metrolist.shared.ui.metroloop.home.b.carryPlayBox
import com.metrolist.shared.ui.metroloop.home.b.carrySwapBox
import com.metrolist.shared.ui.metroloop.home.b.carrySwapCover
import com.metrolist.shared.ui.metroloop.home.b.carrySwapStep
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
        near(384f, columns.fixed)
        near(411f, columns.list)
        near(1f, columns.fixedScale)
        near(1f, columns.listScale)
        near(0f, columns.top)
        near(0f, columns.fixedTop)
        near(SIDEWAYS_BELOW_BUTTONS, columns.fixedUnderButtons)
        near(50f, columns.fixedTitleLine, "the buttons are 48 high from 26")
        near(384f - 116f - 18f, columns.fixedTitleEnd)
    }

    @Test
    fun theOwnersPhoneSplitsAsTheApprovedDrawing() {
        // 717.8 dp beside the rail; the drawing has the columns at 371.1 and 346.7 and Your Mix at 0.866.
        val columns = sidewaysColumns(717.8f, 392.7f, statusBarDp = 27.2f, bottomDp = 95.3f)
        assertEquals(371.1f, columns.list, 0.1f)
        assertEquals(346.7f, columns.fixed, 0.1f)
        assertEquals(0.866f, columns.fixedScale, 0.002f)
        near(0f, columns.fixedTop)
    }

    @Test
    fun aLongerPhoneGetsWiderColumnsNotBiggerThings() {
        val columns = sidewaysColumns(950f, 411f, statusBarDp = 24f, bottomDp = 74f)
        near(1f, columns.fixedScale)
        near(1f, columns.listScale)
        assertTrue(columns.listUnits > SIDEWAYS_LIST_WIDTH)
        near(950f, columns.fixed + columns.list)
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
                    assertTrue(columns.fixedScale <= cap && columns.listScale <= cap, where)
                    assertTrue(SIDEWAYS_FIXED_WIDTH * columns.fixedScale <= columns.fixed + 0.01f, where)
                    assertTrue(SIDEWAYS_LIST_WIDTH * columns.listScale <= columns.list + 0.01f, where)
                    // Your Mix does not scroll, so it has to end above the mini player and start below the round buttons.
                    val mixTop = columns.top + columns.fixedTop
                    assertTrue(mixTop + SIDEWAYS_FIXED_HEIGHT * columns.fixedScale <= height - bottom + 0.01f, where)
                    val buttonsEnd = columns.top + sidewaysButtonsTopDp(columns.listScale) + sidewaysButtonDp(columns.listScale)
                    assertTrue(mixTop + SIDEWAYS_FIXED_BODY * columns.fixedScale >= buttonsEnd - 0.01f, where)
                    assertTrue(columns.fixedUnderButtons <= SIDEWAYS_FIXED_BODY + 0.01f, where)
                    // A title ends before the buttons.
                    val titleEnd = columns.list + columns.fixedLeft + columns.fixedTitleEnd * columns.fixedScale
                    val buttons = columns.list + columns.fixed - sidewaysButtonsWidth(columns.listScale) * columns.listScale
                    assertTrue(titleEnd <= buttons - 17.9f, where)
                    // Slate's "Carry on" is 24 sp in a line of 30: at the usual text size it fits above the panel, or nearly.
                    val headingEnd = SIDEWAYS_HEADING_TOP * columns.listScale + columns.fixedHeadingRoom
                    val panel = columns.fixedTop + columns.fixedUnderButtons * columns.fixedScale
                    assertTrue(headingEnd <= panel + 0.01f && columns.fixedHeadingRoom >= 24f, "$where: ${columns.fixedHeadingRoom}")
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
        near(SIDEWAYS_HEADING_TOP, sidewaysStack(listOf(SidewaysPiece("x", 5f, 9f, null))).single().top, "nothing stands over the list")
        assertTrue(sidewaysStack(emptyList<SidewaysPiece<String>>()).isEmpty())
    }

    @Test
    fun theCardStandsInTheFixedColumnWithAGapAtBothSides() {
        for (row in 600..1060 step 10) {
            val page = row - SIDEWAYS_RAIL_WIDTH
            val column = SIDEWAYS_RAIL_WIDTH + sidewaysColumns(page, 411f, statusBarDp = 24f, bottomDp = 76f).list
            near(column + SIDEWAYS_BAR_SIDE, row - SIDEWAYS_BAR_SIDE - sidewaysCardWidth(row.toFloat()), "Home's column at $row")
            near(column, SIDEWAYS_RAIL_WIDTH + exploreSidewaysLeft(page), "Search's column at $row")
        }
        near(360f, sidewaysCardWidth(891f), "the mockup's phone")
        near(238.76f, sidewaysCardWidth(640f), "a small phone")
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
            val leftPart = SIDEWAYS_RAIL_WIDTH + exploreSidewaysLeft(row - SIDEWAYS_RAIL_WIDTH)
            val field = SIDEWAYS_RAIL_WIDTH + SIDEWAYS_BAR_SIDE + sidewaysSearchWidth(row.toFloat(), SIDEWAYS_RAIL_WIDTH, hasMusic = true)
            assertTrue(field <= leftPart, "the field stands under Search's left part at $row")
        }
        near(395f, sidewaysSearchWidth(891f, 96f, hasMusic = true), "the mockup's phone")
        near(265.24f, sidewaysSearchWidth(640f, 96f, hasMusic = true), "a small phone")
    }

    @Test
    fun withoutMusicTheSearchFieldIsNeverSmall() {
        near(395f, sidewaysSearchWidth(891f, 96f, hasMusic = false), "it does not move when the music starts")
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
                    assertTrue(it.x - half >= -6f && it.x + half <= SIDEWAYS_FIXED_WIDTH, "$look $count: $it")
                    assertTrue(it.y - half >= 0f && it.y + half <= SIDEWAYS_FIXED_HEIGHT, "$look $count: $it")
                }
            }
        }
    }

    /** Phones and text sizes: [check] gets the fixed column's scale and how much taller than drawn its text is. */
    private fun everyText(check: (scale: Float, text: Float, where: String) -> Unit) {
        for ((width, height) in listOf(544f to 360f, 600f to 360f, 700f to 393f, 795f to 411f, 950f to 480f)) {
            for (font in listOf(0.85f, 1f, 1.15f, 1.3f, 1.5f, 2f)) {
                val scale = sidewaysColumns(width, height, statusBarDp = 24f, bottomDp = 76f).fixedScale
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
                assertTrue(place.bottom <= SIDEWAYS_FIXED_HEIGHT, where)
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
            assertTrue(it.x >= 0f && it.x + it.size <= SIDEWAYS_FIXED_WIDTH, "$it")
            assertTrue(it.y >= 0f && (it.y + it.size <= pose.playTop || it.x + it.size <= pose.playLeft), "$it")
        }
        // The title's letters end at 86 (measured in a picture).
        assertTrue(covers.first().y >= 92f, "the leader has a little room under the title")
        assertTrue(MIX_A_WHY_LEFT + pose.whyWidth <= pose.playLeft, "the text ends before the button")
        assertTrue(pose.playLeft + pose.playSize <= SIDEWAYS_FIXED_WIDTH && pose.playTop + pose.playSize <= SIDEWAYS_FIXED_HEIGHT)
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
        val pose = MixBSidewaysFronts
        val panel =
            Rect(pose.infoLeft, pose.infoTop - pose.infoGrowth(text), pose.infoLeft + pose.infoWidth, pose.infoTop + pose.infoHeight)
        assertTrue(panel.left >= pose.playLeft + pose.playSize, "the panel stands beside the play button")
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
        covers.dropLast(1).forEachIndexed { index, cover ->
            assertTrue(cover.top >= SIDEWAYS_FIXED_BODY, "$where, $look: cover $index under the round buttons")
            assertFalse(cover.overlaps(panel), "$where, $look: cover $index on the panel")
        }
        names.forEachIndexed { index, name ->
            assertTrue(covers.none { it.overlaps(name) }, "$where, $look: name $index under a cover")
            assertTrue((names - name).none { it.overlaps(name) }, "$where, $look: name $index on another")
            assertTrue(name.right <= SIDEWAYS_FIXED_WIDTH, "$where, $look: name $index leaves its column")
            assertFalse(name.overlaps(panel.inflate(4f)), "$where, $look: name $index on the panel")
            assertTrue(name.bottom <= SIDEWAYS_FIXED_HEIGHT, "$where, $look: name $index ends at ${name.bottom}")
        }
    }

    @Test
    fun theRoundButtonsStayBigEnoughAndEndAboveTheParts() {
        near(116f, sidewaysButtonsWidth(1f), "as drawn")
        near(26f, sidewaysButtonsTopDp(1f), "as drawn")
        near(SIDEWAYS_BELOW_BUTTONS, sidewaysBelowButtons(1f), "as drawn")
        for (scale in listOf(0.5f, 0.55f, 0.574f, 0.6f, 0.68f, 0.8f, 1f, 1.1f)) {
            assertTrue(sidewaysButtonDp(scale) >= 48f)
            assertTrue(
                sidewaysButtonsTopDp(scale) + sidewaysButtonDp(scale) <= sidewaysBelowButtons(scale) * scale + 0.01f,
                "$scale",
            )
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

    /** The fixed column of a window [width] by [height] beside a 96 dp rail, with the mini player and a system bar under it. */
    private fun columnsOf(
        width: Float,
        height: Float,
    ) = sidewaysColumns(width - SIDEWAYS_RAIL_WIDTH, height, statusBarDp = 24f, bottomDp = 95.3f)

    /** The owner's phone and a small one: here every touch area has to be 48 dp. */
    private val phones = listOf(814f to 393f, 640f to 360f)

    private fun around(
        x: Float,
        y: Float,
        size: Float,
    ) = Rect(x - size / 2f, y - size / 2f, x + size / 2f, y + size / 2f)

    private fun touchAreas(
        boxes: List<Rect>,
        scale: Float,
        where: String,
        bottom: Float = SIDEWAYS_FIXED_HEIGHT,
    ) {
        boxes.forEachIndexed { index, box ->
            assertTrue(minOf(box.width, box.height) * scale >= 47.99f, "$where: box $index is ${box.width * scale} dp")
            assertTrue(box.left >= -6f && box.right <= SIDEWAYS_FIXED_WIDTH + 0.01f, "$where: box $index leaves the column: $box")
            assertTrue(box.bottom <= bottom + 0.01f, "$where: box $index reaches the mini player: $box")
            boxes.drop(index + 1).forEach { assertFalse(box.overlaps(it), "$where: $box and $it") }
        }
    }

    @Test
    fun slatesPlayButtonAndCoversKeepAFingersRoom() {
        for ((width, height) in phones) {
            val scale = columnsOf(width, height).fixedScale
            for (look in HomeMixLook.entries) {
                val pose = if (look == HomeMixLook.NAMES) MixBSideways else MixBSidewaysFronts
                val touch = sidewaysTouch(pose.playSize, scale, pose.playTouchMost)
                val play = around(pose.playLeft + pose.playSize / 2f, pose.playTop + pose.playSize / 2f, touch)
                // Position 0 leads and cannot be tapped.
                val covers =
                    mixSidewaysSlots(look, 5, leader = 0, order = List(5) { it })
                        .drop(1)
                        .filter { it.shown }
                        .map { around(it.x, it.y, sidewaysTouch(it.size, scale, MIX_SIDEWAYS_COVER_TOUCH_MOST)) }
                touchAreas(covers + play, scale, "$width x $height, $look")
                assertTrue(play.right <= pose.infoLeft, "$look: the play button's touch area ends before the panel")
            }
        }
    }

    @Test
    fun muralsPlayButtonAndCoversKeepAFingersRoom() {
        val pose = MixASidewaysPose
        for ((width, height) in phones) {
            val scale = columnsOf(width, height).fixedScale
            val touch = sidewaysTouch(pose.playSize, scale, pose.touchMost)
            val play = around(pose.playLeft + pose.playSize / 2f, pose.playTop + pose.playSize / 2f, touch)
            // The leader's box is much bigger than a finger and lies under the first small cover's edge, as drawn.
            val covers =
                (1 until pose.covers).map { pose.slot(0f, it) }.map {
                    around(it.x + it.size / 2f, it.y + it.size / 2f, sidewaysTouch(it.size, scale, pose.touchMost))
                }
            touchAreas(covers + play, scale, "$width x $height")
        }
    }

    @Test
    fun carryOnsPlayButtonsKeepAFingersRoom() {
        for ((width, height) in phones) {
            val columns = columnsOf(width, height)
            val scale = columns.fixedScale
            val small = List(2) { carrySwapBox(scale, columns.fixedUnderButtons, it) }
            touchAreas(small + carryPlayBox(scale), scale, "$width x $height")
            val mural = sidewaysTouch(CARRY_SIDEWAYS_PLAY, scale, CARRY_SIDEWAYS_PLAY + 2 * CARRY_SIDEWAYS_PLAY_PAD)
            assertTrue(mural * scale >= 47.99f, "$width x $height: Mural's is ${mural * scale} dp")
        }
    }

    @Test
    fun aTouchAreaIsNeverSmallerThanWhatIsDrawnAndStopsAtItsNeighbours() {
        near(66f, sidewaysTouch(66f, 1f, most = 84f), "big enough as drawn")
        near(96f, sidewaysTouch(66f, 0.5f, most = 200f))
        near(84f, sidewaysTouch(66f, 0.5f, most = 84f))
        near(103f, sidewaysTouch(103f, 0.5f, most = 0f), "upright nothing grows")
    }

    @Test
    fun theSmallCarryOnCoversStayInThePanelAndOffTheBigCover() {
        for ((width, height) in phones + listOf(500f to 360f, 480f to 320f, 891f to 411f)) {
            val columns = columnsOf(width, height)
            val scale = columns.fixedScale
            val top = columns.fixedUnderButtons
            val where = "$width x $height"
            val boxes = List(2) { carrySwapBox(scale, top, it) }
            boxes.forEachIndexed { index, box ->
                val panel = carryPanel(top).inflate(0.01f)
                assertTrue(box.left >= panel.left && box.right <= panel.right && box.top >= panel.top, "$where: $box in $panel")
                assertTrue(box.bottom <= carryCover().top + 0.01f, "$where: $box over the big cover")
                val drawn = carrySwapCover(scale, top, index)
                assertTrue(drawn.left >= box.left - 0.01f && drawn.right <= box.right + 0.01f, "$where: $drawn beside $box")
                assertTrue(drawn.top >= box.top - 0.01f && drawn.bottom <= box.bottom + 0.01f, "$where: $drawn beside $box")
            }
            assertTrue(boxes[1].right <= boxes[0].left + 0.01f, "$where: two touch areas on each other")
        }
        near(56f, carrySwapStep(0.866f, SIDEWAYS_FIXED_BODY), "as drawn on the owner's phone")
    }

    @Test
    fun slatesCarryOnHeadingEndsBeforeTheRoundButtons() {
        for ((width, height) in phones + listOf(1000f to 411f, 1100f to 411f, 891f to 411f, 500f to 360f)) {
            val columns = columnsOf(width, height)
            val place = carryHeadingPlace(columns)
            val buttons = columns.fixed - sidewaysButtonsWidth(columns.listScale) * columns.listScale
            assertTrue(place.end <= buttons - 17.9f, "$width x $height: the heading ends at ${place.end}, the buttons start at $buttons")
            // A split window is narrow: there the words get smaller.
            val words = if (width < 640f) 60f else 100f
            assertTrue(
                place.end - place.left - 20f * columns.listScale >= words,
                "$width x $height: ${place.end - place.left} dp for the words",
            )
        }
    }

    private fun <T> inOrder(
        parts: List<SidewaysPart<T>>,
        expected: List<T>,
    ) {
        assertEquals(expected, parts.map { it.part })
        parts.zipWithNext { a, b -> assertTrue(b.top >= a.end, "$b over $a") }
    }

    @Test
    fun podcastsAskHowLongYouHaveGotFirst() {
        val mural = HomeAPodcastPart.entries.map { HomeAPodcastSection(it, 0f, 100f) }
        val slate = PodcastPart.entries.map { PodcastSection(it, 0f, 100f) }
        val muralList = homeAPodcastSidewaysParts(mural)
        val slateList = homeBPodcastSidewaysParts(slate)
        inOrder(
            muralList,
            listOf(HomeAPodcastPart.HOW_LONG, HomeAPodcastPart.SHOWS, HomeAPodcastPart.NEW_ACCOUNT, HomeAPodcastPart.ALSO),
        )
        inOrder(slateList, listOf(PodcastPart.TIME, PodcastPart.SHOWS, PodcastPart.NEW_ACCOUNT, PodcastPart.POPULAR))
        near(SIDEWAYS_HEADING_TOP, muralList.first().top)
        near(SIDEWAYS_HEADING_TOP, slateList.first().top + PODCAST_TIME_HEADING_TOP)
        // With no episode to offer the part is missing, and Your shows moves up to the buttons' line.
        val muralWithout = homeAPodcastSidewaysParts(mural.filter { it.part != HomeAPodcastPart.HOW_LONG }).first()
        val slateWithout = homeBPodcastSidewaysParts(slate.filter { it.part != PodcastPart.TIME }).first()
        assertEquals(HomeAPodcastPart.SHOWS, muralWithout.part)
        assertEquals(PodcastPart.SHOWS, slateWithout.part)
        near(SIDEWAYS_HEADING_TOP, muralWithout.top)
        near(SIDEWAYS_HEADING_TOP, slateWithout.top + PODCAST_LIST_HEADING_TOP)
    }

    @Test
    fun theListHoldsEveryPartButTheFixedOne() {
        inOrder(homeASidewaysParts(HomeAPart.entries.map { HomeASection(it, 0f, 100f) }), HomeAPart.entries - HomeAPart.MIX)
        inOrder(homeBSidewaysParts(HomeBPart.entries.map { HomeBSection(it, 0f, 100f) }), HomeBPart.entries - HomeBPart.MIX)
        // A first part that brings its own room above its heading still has that heading on the buttons' line.
        val web = homeASidewaysParts(listOf(HomeASection(HomeAPart.WEB, 0f, 100f))).single()
        near(SIDEWAYS_HEADING_TOP, web.top + PETALS_HEADING_TOP)
        near(SIDEWAYS_HEADING_TOP, homeASidewaysParts(listOf(HomeASection(HomeAPart.TODAY, 0f, 1f))).single().top)
        assertTrue(homeASidewaysParts(emptyList()).isEmpty())
    }
}
