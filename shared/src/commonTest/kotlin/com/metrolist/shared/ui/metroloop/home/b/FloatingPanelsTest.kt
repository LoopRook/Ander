/*
 * MetroLoop (Metrolist fork), GPL-3.0.
 * T72: the pure numbers behind style B's Floating panels web: the six places, the depth projection, the text sizes on a
 * narrower phone, and the rule that a name or fact is never under its own cover or a panel drawn in front. Scene
 * coordinates are the mockup's 392 x 540 box.
 */

package com.metrolist.shared.ui.metroloop.home.b

import com.metrolist.shared.model.ArtistItem
import com.metrolist.shared.ui.metroloop.home.picks.WebStop
import kotlin.math.PI
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class FloatingPanelsTest {
    private val widths = listOf(320f, 360f, 392f, 412f)
    private val fontScales = listOf(1f, 1.3f)

    private fun artist(
        id: String,
        title: String = id.replaceFirstChar { it.uppercase() },
    ) = ArtistItem(id = id, title = title, thumbnail = null)

    private fun web(around: Int = 5) =
        WebStop(
            centre = artist("lead", "Lead Artist"),
            around = List(around) { index -> artist("a$index", "Artist $index") },
        )

    /** The facts the app really produces: the mockup's "played most" line and "similar to" or "like" the centre. */
    private fun facts(centreName: String = "Lead Artist"): (FloatingPlace, Boolean, ArtistItem) -> String? =
        { place, centre, _ ->
            when {
                centre -> "You play them most"
                place.width < 130f -> "Like $centreName"
                else -> "Similar to $centreName"
            }
        }

    private fun names(stop: WebStop): Map<String, String> = (listOf(stop.centre) + stop.around).associate { it.id to it.title }

    private fun panelBoxes(
        panel: FloatingPanel,
        names: Map<String, String>,
        fontScale: Float = 1f,
    ): FloatingPanelBoxes =
        floatingPanelBoxes(
            panel.place,
            names.getValue(panel.artistId),
            panel.factText,
            fontScale,
            panel.centre,
        )

    @Test
    fun sixPanelsTakeTheMockupsPlaces() {
        val stop = web()
        val names = names(stop)
        val panels = floatingPanels(stop, factFor = facts())
        assertEquals(listOf("lead", "a0", "a1", "a2", "a3", "a4"), panels.map { it.artistId })
        assertEquals(listOf(true, false, false, false, false, false), panels.map { it.centre })
        assertEquals(listOf(false, false, true, false, true, false), panels.map { it.dark })
        val boxes = panels.map { panelBoxes(it, names) }
        // The mockup's HERO (kept) and T89's five places, projected by the 900 perspective about (196, 226.8). The
        // places moved from the mockup's so the right panels keep their room to the screen edge and no empty place is left.
        assertEquals(11.909f, boxes[0].box.left, 0.01f)
        assertEquals(31.664f, boxes[0].box.top, 0.01f)
        assertEquals(241.364f, boxes[0].box.width, 0.01f)
        assertEquals(310.909f, boxes[0].box.height, 0.01f)
        assertEquals(265.375f, boxes[1].box.left, 0.01f)
        assertEquals(31.988f, boxes[1].box.top, 0.01f)
        assertEquals(106.875f, boxes[1].box.width, 0.01f)
        assertEquals(145.312f, boxes[1].box.height, 0.01f)
        assertEquals(266.345f, boxes[2].box.left, 0.01f)
        assertEquals(188.731f, boxes[2].box.top, 0.01f)
        assertEquals(187.429f, boxes[3].box.left, 0.01f)
        assertEquals(354.514f, boxes[3].box.top, 0.01f)
        assertEquals(11.765f, boxes[4].box.left, 0.01f)
        assertEquals(354.071f, boxes[4].box.top, 0.01f)
        assertEquals(107.011f, boxes[5].box.left, 0.01f)
        assertEquals(492.957f, boxes[5].box.top, 0.01f)
        assertEquals(190.112f, boxes[5].box.width, 0.01f)
    }

    @Test
    fun textScalesWithThePhoneWidth() {
        val at392 = floatingScreenText(21f, centre = false, widthScale = 1f)
        val at320 = floatingScreenText(21f, centre = false, widthScale = 320f / 392f)
        assertEquals(21f, at392.nameSp, 0.001f)
        assertEquals(12.5f, at392.factSp, 0.001f)
        assertEquals(21f * 320f / 392f, at320.nameSp, 0.001f)
        assertEquals(12.5f * 320f / 392f, at320.factSp, 0.001f)
        assertEquals(21f * FLOATING_NAME_LINE * 320f / 392f, at320.nameLineSp, 0.001f)
    }

    @Test
    fun everyPanelAndItsTextFitOnEveryPhoneWidth() {
        val stop = web()
        val names = names(stop)
        val panels = floatingPanels(stop, factFor = facts())
        for (width in widths) {
            val scale = width / (FLOATING_ORIGIN_X * 2f)
            for (fontScale in fontScales) {
                for (panel in panels) {
                    val boxes = panelBoxes(panel, names, fontScale)
                    val box = boxes.box
                    assertTrue(box.left * scale >= 0f, "${panel.artistId} leaves the left edge at $width")
                    assertTrue(box.right * scale <= width, "${panel.artistId} leaves the right edge at $width")
                    assertTrue(box.top * scale >= 0f, "${panel.artistId} leaves the top at $width")
                    assertTrue(box.bottom * scale <= FLOATING_DRAW_HEIGHT * scale, "${panel.artistId} leaves the scene")
                    assertTrue(
                        (box.top + FLOATING_SCENE_TOP) * scale <= FLOATING_PART_HEIGHT * scale,
                        "${panel.artistId} leaves the block at $width",
                    )
                    for (text in listOfNotNull(boxes.name, boxes.fact)) {
                        assertTrue(text.left * scale >= box.left * scale - 0.01f)
                        assertTrue(text.right * scale <= box.right * scale + 0.01f)
                        assertTrue(text.top * scale >= box.top * scale - 0.01f)
                        assertTrue(text.bottom * scale <= box.bottom * scale + 0.01f)
                    }
                    assertTrue(boxes.cover.left * scale >= box.left * scale - 0.01f)
                    assertTrue(boxes.cover.right * scale <= box.right * scale + 0.01f)
                    assertTrue(boxes.cover.bottom * scale <= box.bottom * scale + 0.01f)

                    // The lines the name really wraps to (word by word, not the layout's letter count) must fit the
                    // lines the layout reserved, and those lines must fit the box at this width and font.
                    val depth = floatingDepthScale(panel.place.depth)
                    val text = floatingScreenText(boxes.nameSp, panel.centre, scale)
                    val expectedName =
                        expectedLines(names.getValue(panel.artistId), boxes.name.width / depth, boxes.nameSp, fontScale)
                    val drawnName = minOf(expectedName, 2)
                    assertTrue(
                        drawnName <= boxes.nameLines,
                        "${panel.artistId}'s name needs $drawnName lines but only ${boxes.nameLines} are reserved",
                    )
                    val nameHeight = drawnName * text.nameLineSp * fontScale * depth
                    assertTrue(
                        nameHeight <= boxes.name.height * scale + 0.01f,
                        "${panel.artistId}'s name does not fit at $width and $fontScale",
                    )
                    val factText = panel.factText
                    val factBox = boxes.fact
                    if (factText != null && factBox != null) {
                        val expectedFact =
                            expectedLines(
                                boxes.factText.orEmpty(),
                                factBox.width / depth,
                                factSize(panel.centre),
                                fontScale,
                            )
                        val drawnFact = minOf(expectedFact, 2)
                        assertTrue(
                            drawnFact <= boxes.factLines,
                            "${panel.artistId}'s fact needs $drawnFact lines but only ${boxes.factLines} are reserved",
                        )
                        val factHeight = drawnFact * text.factLineSp * fontScale * depth
                        assertTrue(
                            factHeight <= factBox.height * scale + 0.01f,
                            "${panel.artistId}'s fact does not fit at $width and $fontScale",
                        )
                    }
                }
            }
        }
    }

    private fun factSize(centre: Boolean): Float = if (centre) FLOATING_HERO_FACT_SP else FLOATING_SMALL_FACT_SP

    /** The lines [text] wraps to, word by word, at 0.54 of the size per letter; independent of the layout's count. */
    private fun expectedLines(
        text: String,
        width: Float,
        sp: Float,
        fontScale: Float,
    ): Int {
        if (text.isEmpty()) return 0
        val letter = 0.54f * sp * fontScale.coerceAtLeast(0.1f)
        var lines = 1
        var used = 0f
        for (word in text.split(' ')) {
            val wordWidth = word.length * letter
            when {
                used > 0f && used + letter + wordWidth <= width -> {
                    used += letter + wordWidth
                }

                wordWidth <= width -> {
                    if (used > 0f) lines++
                    used = wordWidth
                }

                else -> {
                    if (used > 0f) lines++
                    val wordLines = ceil(wordWidth / width).toInt().coerceAtLeast(1)
                    lines += wordLines - 1
                    used = wordWidth - (wordLines - 1) * width
                }
            }
        }
        return lines
    }

    @Test
    fun textIsNeverUnderItsCoverOrAPanelInFrontOnEveryPhoneWidth() {
        val stop = webWithLongNames()
        val names = names(stop)
        val panels = floatingPanels(stop, factFor = facts("The Extremely Long Artist Name Here"))
        for (width in widths) {
            for (fontScale in fontScales) {
                val boxes = panels.associateWith { panelBoxes(it, names, fontScale) }
                for (panel in panels) {
                    val mine = boxes.getValue(panel)
                    for (text in listOfNotNull(mine.name, mine.fact)) {
                        assertFalse(
                            text.overlaps(mine.cover),
                            "${panel.artistId}'s text is under its cover at $width and $fontScale",
                        )
                        for (front in panels.filter { it.place.depth > panel.place.depth }) {
                            assertFalse(
                                text.overlaps(boxes.getValue(front).box),
                                "${panel.artistId}'s text is under ${front.artistId}'s panel at $width and $fontScale",
                            )
                        }
                    }
                }
            }
        }
    }

    @Test
    fun everyPanelKeepsAVisibleGapAtRestAndAtTheTiltExtremes() {
        val stop = web()
        val names = names(stop)
        val panels = floatingPanels(stop, factFor = facts())
        for (width in widths) {
            val scale = width / (FLOATING_ORIGIN_X * 2f)
            val boxes = panels.map { panelBoxes(it, names) }
            for (i in panels.indices) {
                for (j in i + 1 until panels.size) {
                    val rest = polygonGap(corners(boxes[i].box, 0f), corners(boxes[j].box, 0f)) * scale
                    assertTrue(
                        rest >= 8f,
                        "${panels[i].artistId} and ${panels[j].artistId} are ${rest}dp apart at $width",
                    )
                    for (tilt in listOf(-9f, 9f)) {
                        val tilted =
                            polygonGap(corners(boxes[i].box, tilt), corners(boxes[j].box, tilt)) * scale
                        assertTrue(
                            tilted >= 8f,
                            "${panels[i].artistId} and ${panels[j].artistId} are ${tilted}dp apart at $tilt degrees and $width",
                        )
                    }
                }
            }
        }
    }

    private data class Pt(
        val x: Float,
        val y: Float,
    )

    /**
     * A box's four corners after the scene's 9 degree rotation about (196, 270) and the 900 perspective. The depth is
     * already in the box, so this is the real projection, not a factor on the rest gap.
     */
    private fun corners(
        box: FloatingRect,
        degrees: Float,
    ): List<Pt> {
        val radians = degrees * PI / 180.0
        val c = cos(radians).toFloat()
        val s = sin(radians).toFloat()

        fun project(
            x: Float,
            y: Float,
        ): Pt {
            val dx = x - FLOATING_ORIGIN_X
            val dy = y - FLOATING_SCENE_HEIGHT / 2f
            val factor = FLOATING_PERSPECTIVE / (FLOATING_PERSPECTIVE - dy * s)
            return Pt(FLOATING_ORIGIN_X + dx * factor, FLOATING_SCENE_HEIGHT / 2f + dy * c * factor)
        }

        return listOf(
            project(box.left, box.top),
            project(box.right, box.top),
            project(box.right, box.bottom),
            project(box.left, box.bottom),
        )
    }

    /** The nearest distance between two convex quadrilaterals, in design units. */
    private fun polygonGap(
        a: List<Pt>,
        b: List<Pt>,
    ): Float {
        if (a.any { contains(b, it) } || b.any { contains(a, it) }) return 0f
        var nearest = Float.MAX_VALUE
        for (i in a.indices) {
            for (j in b.indices) {
                nearest = minOf(nearest, segmentDistance(a[i], a[(i + 1) % a.size], b[j], b[(j + 1) % b.size]))
            }
        }
        return nearest
    }

    private fun contains(
        polygon: List<Pt>,
        point: Pt,
    ): Boolean {
        var inside = false
        var j = polygon.lastIndex
        for (i in polygon.indices) {
            val pi = polygon[i]
            val pj = polygon[j]
            if ((pi.y > point.y) != (pj.y > point.y) &&
                point.x < (pj.x - pi.x) * (point.y - pi.y) / (pj.y - pi.y) + pi.x
            ) {
                inside = !inside
            }
            j = i
        }
        return inside
    }

    private fun segmentDistance(
        p1: Pt,
        p2: Pt,
        q1: Pt,
        q2: Pt,
    ): Float {
        if (segmentsIntersect(p1, p2, q1, q2)) return 0f
        return minOf(
            pointSegmentDistance(p1, q1, q2),
            pointSegmentDistance(p2, q1, q2),
            pointSegmentDistance(q1, p1, p2),
            pointSegmentDistance(q2, p1, p2),
        )
    }

    private fun pointSegmentDistance(
        point: Pt,
        start: Pt,
        end: Pt,
    ): Float {
        val abx = end.x - start.x
        val aby = end.y - start.y
        val length = abx * abx + aby * aby
        val t =
            if (length == 0f) {
                0f
            } else {
                ((point.x - start.x) * abx + (point.y - start.y) * aby) / length
            }.coerceIn(0f, 1f)
        val x = start.x + abx * t
        val y = start.y + aby * t
        val dx = point.x - x
        val dy = point.y - y
        return sqrt(dx * dx + dy * dy)
    }

    private fun segmentsIntersect(
        a: Pt,
        b: Pt,
        c: Pt,
        d: Pt,
    ): Boolean {
        val o1 = orient(a, b, c)
        val o2 = orient(a, b, d)
        val o3 = orient(c, d, a)
        val o4 = orient(c, d, b)
        if (((o1 > 0f) != (o2 > 0f)) && ((o3 > 0f) != (o4 > 0f))) return true
        return (o1 == 0f && onSegment(a, b, c)) ||
            (o2 == 0f && onSegment(a, b, d)) ||
            (o3 == 0f && onSegment(c, d, a)) ||
            (o4 == 0f && onSegment(c, d, b))
    }

    private fun orient(
        a: Pt,
        b: Pt,
        c: Pt,
    ): Float = (b.x - a.x) * (c.y - a.y) - (b.y - a.y) * (c.x - a.x)

    private fun onSegment(
        a: Pt,
        b: Pt,
        p: Pt,
    ): Boolean = p.x in minOf(a.x, b.x)..maxOf(a.x, b.x) && p.y in minOf(a.y, b.y)..maxOf(a.y, b.y)

    @Test
    fun everyPanelIsAtLeast48dpsWideAndTallOnEveryPhoneWidth() {
        for (width in widths) {
            val scale = width / (FLOATING_ORIGIN_X * 2f)
            for (around in 1..5) {
                val stop = web(around)
                val names = names(stop)
                for (panel in floatingPanels(stop, factFor = facts())) {
                    val box = panelBoxes(panel, names).box
                    assertTrue(box.width * scale >= 48f, "${panel.artistId} is too narrow at $width")
                    assertTrue(box.height * scale >= 48f, "${panel.artistId} is too short at $width")
                }
            }
        }
    }

    @Test
    fun fewerPanelsLeaveNoEmptyPlace() {
        val two = floatingPanels(web(2), factFor = facts())
        assertEquals(listOf("lead", "a0", "a1"), two.map { it.artistId })
        assertEquals(FLOATING_HERO, two[0].place)
        assertEquals(FLOATING_AROUND[0], two[1].place)
        assertEquals(FLOATING_AROUND[1], two[2].place)
        val one = floatingPanels(web(1), factFor = facts())
        assertEquals(listOf("lead", "a0"), one.map { it.artistId })
        assertEquals(one[1].place, two[1].place)
    }

    @Test
    fun aLongRealFactShrinksTheSmallCoverRatherThanCoveringIt() {
        val stop = web()
        val names = names(stop)
        val panels = floatingPanels(stop, factFor = facts("The Extremely Long Artist Name Here"))
        val boxes = panels.associateWith { panelBoxes(it, names, 1.3f) }
        val narrow = boxes.getValue(panels.first { it.artistId == "a0" })
        assertTrue(narrow.cover.width < 64f, "the narrow panel's cover did not shrink")
        for (panel in panels) {
            val mine = boxes.getValue(panel)
            for (text in listOfNotNull(mine.name, mine.fact)) {
                assertFalse(text.overlaps(mine.cover), "${panel.artistId}'s text is under its cover")
            }
        }
    }

    @Test
    fun theBigNameFitsItsPanelAndKeepsAFloor() {
        assertEquals(42f, floatingHeroNameSp("Alpha"), 0.01f)
        // M4: the floor is 16 (was 28), so a long single word shrinks to fit instead of being cut inside the word.
        assertEquals(16f, floatingHeroNameSp("AReallyVeryLongArtistNameThatKeepsGoing"), 0.01f)
        assertEquals(204f / (11 * WORD_LETTER_SHARE), floatingHeroNameSp("Wolfeschlegel"), 0.5f)
        assertTrue(floatingHeroNameSp("The Extremely Long Artist Name Here", 1.3f) < 42f)
    }

    @Test
    fun aSmallPanelsLongestWordFitsItsNameAtEveryTextSize() {
        val stop =
            WebStop(
                centre = artist("lead", "Lead"),
                around = List(5) { artist("a$it", "Wolfeschlegelstein Band $it") },
            )
        val panels = floatingPanels(stop, factFor = facts())
        for (fontScale in listOf(1f, 1.3f, 2f)) {
            for (panel in panels.drop(1)) {
                val content = floatingContent(panel.place, "Wolfeschlegelstein Band", null, fontScale, false)
                val width = panel.place.width - 24f
                val word = "Wolfeschlegelstein".length * WORD_LETTER_SHARE * fontScale * content.nameSp
                assertTrue(content.nameSp <= 21f && (content.nameSp == 12f || word <= width + 0.01f), "the word is cut at $fontScale")
            }
        }
    }

    @Test
    fun aPanelWithoutAFactHasOneTextBox() {
        val stop = web(1)
        val names = names(stop)
        val panels = floatingPanels(stop) { _, _, _ -> null }
        assertTrue(panels.all { it.factText == null })
        val boxes = panels.map { panelBoxes(it, names) }
        assertTrue(boxes.all { it.fact == null })
        val withFact = floatingPanels(stop, factFor = facts())
        val withBoxes = withFact.map { panelBoxes(it, names) }
        assertTrue(withBoxes[1].fact != null)
        assertEquals("Like Lead Artist", withFact[1].factText)
    }

    // ---- T89: the fit ----

    @Test
    fun rightHandPanelsKeepSixteenDpFromTheScreenEdgeAt360And392And412() {
        val stop = web()
        val names = names(stop)
        val panels = floatingPanels(stop, factFor = facts())
        for (width in listOf(360f, 392f, 412f)) {
            val scale = width / (FLOATING_ORIGIN_X * 2f)
            for (fontScale in listOf(1f, 1.3f, 2f)) {
                val right = panels.map { it to panelBoxes(it, names, fontScale).box }.filter { (_, box) -> box.right > 196f }
                assertTrue(right.size >= 4, "the right-hand panels were not found")
                for ((panel, box) in right) {
                    val room = width - box.right * scale
                    assertTrue(room >= 16f, "${panel.artistId} is only ${room}dp from the right edge at $width")
                    // The panel's own text and cover sit inside it, so they keep the same room.
                }
            }
        }
    }

    @Test
    fun noPanelOnTheLeftIsCloserToTheEdgeThanTheBigOne() {
        val stop = web()
        val names = names(stop)
        val panels = floatingPanels(stop, factFor = facts())
        val boxes = panels.map { panelBoxes(it, names).box }
        for (box in boxes) assertTrue(box.left >= boxes[0].left - 0.2f, "a panel is nearer the left edge than the big one")
    }

    @Test
    fun theSceneStartsJustUnderTheHeadingAndTheHintsGapIsClosed() {
        val stop = web()
        val names = names(stop)
        val panels = floatingPanels(stop, factFor = facts())
        val top = panels.minOf { panelBoxes(it, names).box.top } + FLOATING_SCENE_TOP
        val room = top - FLOATING_HEADING_BOTTOM
        assertTrue(room in 12f..24f, "the first panel starts $room units under the heading")
        // The big panel starts below that, and nothing sits in the old hint line (the heading's bottom to 104).
        assertEquals(72f, FLOATING_SCENE_TOP, 0.001f)
        // Leaning the scene 9 degrees either way must not carry a panel up into the heading.
        for (tilt in listOf(-9f, 9f)) {
            val tilted = panels.minOf { corners(panelBoxes(it, names).box, tilt).minOf { p -> p.y } } + FLOATING_SCENE_TOP
            assertTrue(tilted - FLOATING_HEADING_BOTTOM >= 8f, "a panel reaches the heading at $tilt degrees")
        }
    }

    @Test
    fun noEmptyBandIsLeftUnderThePanelsOrBesideTheLastOne() {
        val stop = web()
        val names = names(stop)
        val panels = floatingPanels(stop, factFor = facts())
        val boxes = panels.map { panelBoxes(it, names).box }
        val lowest = boxes.maxOf { it.bottom }
        assertTrue(FLOATING_DRAW_HEIGHT - lowest in 0f..20f, "the scene ends ${FLOATING_DRAW_HEIGHT - lowest} under the last panel")
        assertEquals(FLOATING_SCENE_TOP + FLOATING_DRAW_HEIGHT + 8f, FLOATING_PART_HEIGHT, 0.001f)
        // Panels stacked in one column are never more than 20 units apart: the big panel, the two beside it and the lower
        // rows leave no empty band between them.
        for (panel in boxes) {
            for (share in listOf(0.2f, 0.5f, 0.8f)) {
                val x = panel.left + panel.width * share
                val column = boxes.filter { x >= it.left && x <= it.right }.sortedBy { it.top }
                for (i in 1 until column.size) {
                    val gap = column[i].top - column[i - 1].bottom
                    assertTrue(gap <= 20f, "$gap units are empty under a panel at x=$x")
                }
            }
        }
        // The last panel sits between the two above it: the empty corners beside it are narrower than 110 units.
        val last = boxes.last()
        assertTrue(last.left - boxes.minOf { it.left } < 110f, "the empty corner left of the last panel is too wide")
        assertTrue(boxes.maxOf { it.right } - last.right < 110f, "the empty corner right of the last panel is too wide")
    }

    @Test
    fun factsBreakOnlyBetweenWholeWordsAndNeverRunOnPastTheirLines() {
        val estimate = estimatedTextWidth(12.5f, 1f)
        val facts =
            listOf(
                "Like Dysmn",
                "Similar to The Extremely Long Artist Name Here",
                "9 songs you know",
                "Similar to Northbound Choir And The Long Name",
                "You play them most",
            )
        for (width in listOf(60f, 76f, 88f, 148f, 330f)) {
            for (maxLines in 1..2) {
                for (fact in facts) {
                    val fit = fitWholeWords(fact, width, maxLines, estimate)
                    val words = fact.split(' ')
                    val shown = fit.text.removeSuffix("\u2026").split(' ')
                    assertEquals(words.take(shown.size), shown, "'$fact' was cut inside a word at $width")
                    assertTrue(shown.isNotEmpty() && shown.first().isNotEmpty())
                    if (fit.text != fact) assertTrue(fit.text.endsWith("\u2026"), "a shortened fact must end with an ellipsis")
                    val firstWordFits = estimate(words.first()) <= width
                    if (firstWordFits) {
                        assertTrue(fit.lines <= maxLines, "'$fact' needs ${fit.lines} lines of $maxLines at $width")
                        assertEquals(wrappedLineCount(fit.text, width, estimate), fit.lines)
                    }
                }
            }
        }
        // A short fact is left alone, and a long one loses whole words from the end.
        assertEquals(FittedText("Like Dysmn", 1), fitWholeWords("Like Dysmn", 88f, 2, estimate))
        val long = fitWholeWords("Similar to The Extremely Long Artist Name Here", 88f, 2, estimate)
        assertTrue(long.text.startsWith("Similar to") && long.text.endsWith("\u2026"), long.text)
    }

    @Test
    fun everyFactOnEveryPanelIsWholeWordsAtEveryWidthAndTextSize() {
        val stop = webWithLongNames()
        val names = names(stop)
        val centreName = "The Extremely Long Artist Name Here"
        val panels = floatingPanels(stop, factFor = facts(centreName))
        for (fontScale in listOf(1f, 1.3f, 2f)) {
            for (panel in panels) {
                val fact = panel.factText ?: continue
                val boxes = panelBoxes(panel, names, fontScale)
                val shown = boxes.factText ?: continue
                val words = fact.split(' ')
                val kept = shown.removeSuffix("\u2026").split(' ')
                assertEquals(words.take(kept.size), kept, "${panel.artistId}'s fact is cut inside a word at $fontScale")
                assertTrue(boxes.factLines in 1..2)
            }
        }
    }

    private fun webWithLongNames() =
        WebStop(
            centre = artist("lead", "The Extremely Long Artist Name Here"),
            around =
                listOf(
                    artist("a0", "The Extremely Long Artist Name Here"),
                    artist("a1", "A Second Very Long Artist Name Here"),
                    artist("a2", "New"),
                    artist("a3", "Another Extremely Long Artist Name Here"),
                    artist("a4", "Northbound Choir And The Long Name"),
                ),
        )
}
