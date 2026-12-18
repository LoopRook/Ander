/*
 * MetroLoop (Metrolist fork), GPL-3.0.
 * T102: the pure numbers, hit areas and states of Slate's "All in the big panel" web. Invented names only.
 */

package com.metrolist.shared.ui.metroloop.home.b

import com.metrolist.shared.model.ArtistItem
import com.metrolist.shared.ui.metroloop.home.picks.WebStop
import com.metrolist.shared.ui.metroloop.home.sound.ClipPhase
import com.metrolist.shared.ui.metroloop.home.sound.TrailArtist
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

class WebPanelsTest {
    private val widths = listOf(320f, 392f, 600f)
    private val fontScales = listOf(1f, 1.3f, 2f)

    private fun nameMeasure(fontScale: Float) = estimatedWebMeasure(fontScale)

    private fun hero(
        artistName: String = "Paper Harbour",
        song: String? = "Slow Lanterns",
        fontScale: Float = 1f,
        width: Float = 392f,
        noSample: Boolean = false,
    ): WebHeroLayout {
        val scale = width / HOME_B_DESIGN_WIDTH
        val measure = nameMeasure(fontScale)
        return webHeroLayout(artistName, song, fontScale, scale, measure, measure, noSample = noSample)
    }

    @Test
    fun theWebPartIs686HighAndTheTrailEndsAtTheBottom() {
        assertEquals(686f, WEB_PART_HEIGHT)
        assertEquals(WebBox(16f, 92f, 360f, 236f), WebHeroBox)
        assertEquals(339f, WEB_FACT_TOP)
        assertEquals(364f, WEB_SUGGESTION_TOP)
        assertEquals(594f, WEB_TRAIL_TOP)
        assertEquals(84f, WEB_TRAIL_HEIGHT)
        assertTrue(WEB_TRAIL_TOP + WEB_TRAIL_HEIGHT + 8f == WEB_PART_HEIGHT)
    }

    @Test
    fun theHeroTakesTheMockupNumbersAt392() {
        val layout = hero()
        assertEquals(WebBox(188f, 64f, 172f, 172f), layout.cover)
        assertEquals(16f, layout.name.left)
        assertEquals(15f, layout.name.top)
        assertEquals(328f, layout.name.width)
        assertEquals(42f, layout.nameSp, 0.01f)
        assertEquals(42f * 1.04f, layout.name.height, 0.01f)
        assertEquals(16f, layout.song.left)
        assertEquals(74f, layout.song.top)
        assertEquals(160f, layout.song.width)
        assertEquals(20f, layout.songSp)
        assertEquals(3, layout.songMaxLines)
        assertFalse(layout.songEllipsized)
        assertEquals(WebBox(8f, 176f, 48f, 48f), layout.likeTouch)
        assertEquals(WebBox(60f, 176f, 116f, 48f), layout.fullSongTouch)
        assertEquals(15f, layout.artistTouch.top)
        assertTrue(layout.artistTouch.left == 16f && layout.artistTouch.bottom <= layout.cover.top)
    }

    @Test
    fun heroPiecesNeverOverlapAndStayInsideAtEveryWidthAndTextSize() {
        val names = listOf("Paper Harbour", "North Window", "A Very Long Artist Name That Keeps Going", "Wolfeschlegelsteinhausen")
        val songs = listOf("Slow Lanterns", "Everything We Left on the Last Train", "One Two Three Four Five Six Seven")
        for (width in widths) {
            val scale = width / HOME_B_DESIGN_WIDTH
            for (fontScale in fontScales) {
                for (name in names) {
                    for (song in songs) {
                        val layout = hero(name, song, fontScale, width)
                        val panel = WebBox(0f, 0f, WEB_HERO_WIDTH, WEB_HERO_HEIGHT)
                        val boxes =
                            mapOf(
                                "name" to layout.name,
                                "song" to layout.song,
                                "cover" to layout.cover,
                                "artist" to layout.artistTouch,
                                "like" to layout.likeTouch,
                                "full" to layout.fullSongTouch,
                            )
                        for ((label, box) in boxes) {
                            assertTrue(
                                box.left >= panel.left - 0.01f && box.right <= panel.right + 0.01f,
                                "$label leaves the sides at $width",
                            )
                            assertTrue(
                                box.top >= panel.top - 0.01f && box.bottom <= panel.bottom + 0.01f,
                                "$label leaves the panel at $width",
                            )
                        }
                        val list = boxes.entries.filter { it.key != "artist" }
                        for (i in list.indices) {
                            for (j in i + 1 until list.size) {
                                val a = list[i]
                                val b = list[j]
                                assertFalse(
                                    a.value.overlaps(b.value),
                                    "${a.key} overlaps ${b.key} at $width, text $fontScale, $name, $song",
                                )
                            }
                        }
                        val measure = nameMeasure(fontScale)
                        val drawnNameWidth = measure(name, layout.nameSp).coerceAtMost(WEB_HERO_NAME_WIDTH)
                        assertTrue(layout.artistTouch.contains(layout.name.left, layout.name.top))
                        assertTrue(layout.artistTouch.contains(layout.name.left + drawnNameWidth, layout.name.bottom))
                        assertTrue(layout.artistTouch.bottom <= layout.cover.top + 0.01f)
                        for (key in listOf("cover", "like", "full")) {
                            assertFalse(layout.artistTouch.overlaps(boxes.getValue(key)), "artist touch overlaps $key at $width")
                        }
                        for (label in listOf("like", "full", "artist")) {
                            val box = boxes.getValue(label)
                            assertTrue(box.width * scale >= 48f - 0.01f, "$label is narrower than 48 dp at $width")
                            assertTrue(box.height * scale >= 48f - 0.01f, "$label is shorter than 48 dp at $width")
                        }
                        assertTrue(layout.songMaxLines in 1..WEB_SONG_MAX_LINES)
                        assertTrue(layout.song.height > 0f)
                        assertTrue(measure(name, layout.nameSp) <= layout.name.width + 0.01f, "$name is cut at $width, text $fontScale")
                        assertTrue(layout.name.bottom <= layout.cover.top + 0.01f)
                        assertTrue(layout.song.bottom <= minOf(layout.likeTouch.top, layout.fullSongTouch.top) - 4f + 0.01f)
                    }
                }
            }
        }
    }

    @Test
    fun theHeroSongKeepsTheSpaceAboveItsButtonsAtLargestText() {
        val narrow = hero(song = "Everything We Left on the Last Train", fontScale = 2f, width = 320f)
        assertTrue(narrow.songMaxLines in 1..WEB_SONG_MAX_LINES)
        assertTrue(narrow.songEllipsized)
        assertTrue(narrow.song.height <= narrow.fullSongTouch.top - 4f - narrow.song.top + 0.01f)
        val wide = hero(song = "Everything We Left on the Last Train", fontScale = 2f, width = 392f)
        assertTrue(wide.songMaxLines in 1..WEB_SONG_MAX_LINES)
        assertTrue(wide.song.height <= wide.fullSongTouch.top - 4f - wide.song.top + 0.01f)
        val noSong = hero(song = null, fontScale = 1f, width = 392f)
        assertEquals(0, noSong.songMaxLines)
        assertEquals(0f, noSong.song.height)
        assertFalse(noSong.songEllipsized)
    }

    @Test
    fun shortSongTitlesShrinkOrWrapInsteadOfBeingCutAtLargeText() {
        for (width in widths) {
            for (fontScale in fontScales) {
                val layout = hero(song = "Slow Lanterns", fontScale = fontScale, width = width)
                val measure = nameMeasure(fontScale)
                assertFalse(layout.songEllipsized, "Slow Lanterns is cut at $width and $fontScale")
                val needed = wrappedLineCount("Slow Lanterns", WEB_SONG_WIDTH) { measure(it, layout.songSp) }
                assertTrue(needed <= layout.songMaxLines, "Slow Lanterns needs $needed lines, has ${layout.songMaxLines}")
                assertTrue(layout.songSp <= WEB_SONG_SP + 0.01f)
                for (word in listOf("Slow", "Lanterns")) {
                    assertTrue(measure(word, layout.songSp) <= WEB_SONG_WIDTH + 0.01f, "$word does not fit at $width and $fontScale")
                }
            }
        }
    }

    @Test
    fun theNoSampleMessageIsNeverCutAndUsesTheRoomOfTheHiddenButtons() {
        val message = "Nothing to play for this artist yet"
        for (width in widths) {
            for (fontScale in fontScales) {
                val layout = hero(song = message, fontScale = fontScale, width = width, noSample = true)
                val measure = nameMeasure(fontScale)
                assertFalse(layout.songEllipsized, "the no-song message is cut at $width and $fontScale")
                assertTrue(layout.songMaxLines in 1..WEB_SONG_MAX_LINES)
                val needed = wrappedLineCount(message, WEB_SONG_WIDTH) { measure(it, layout.songSp) }
                assertTrue(needed <= layout.songMaxLines, "the message needs $needed lines, has ${layout.songMaxLines}")
                for (word in message.split(' ')) {
                    assertTrue(measure(word, layout.songSp) <= WEB_SONG_WIDTH + 0.01f, "$word does not fit at $width and $fontScale")
                }
                assertTrue(layout.song.bottom <= WEB_HERO_HEIGHT - 16f + 0.01f)
            }
        }
    }

    @Test
    fun fiveSuggestionsAreTwoOverThreeAsTheMockupDrawsThem() {
        val spots = webSuggestionSpots(listOf("s0", "s1", "s2", "s3", "s4"))
        assertEquals(5, spots.size)
        assertEquals(listOf(364f, 364f, 470f, 470f, 470f), spots.map { it.top })
        assertEquals(listOf(96f, 96f, 112f, 112f, 112f), spots.map { it.height })
        assertEquals(listOf(64f, 64f, 56f, 56f, 56f), spots.map { it.coverSize })
        assertEquals(listOf(true, false, false, true, false), spots.map { it.dark })
        assertEquals(16f, spots[0].left, 0.01f)
        assertEquals(201f, spots[1].left, 0.01f)
        assertEquals(175f, spots[0].width, 0.01f)
        assertEquals(175f, spots[1].width, 0.01f)
        assertEquals(360f - 20f, spots[2].width * 3f, 0.01f)
        assertEquals(listOf("s0", "s1", "s2", "s3", "s4"), spots.map { it.artistId })
        assertEquals(12f, WEB_TRAIL_TOP - spots.maxOf { it.top + it.height }, 0.01f)
    }

    @Test
    fun oneToFiveSuggestionsFillTheWidthWithoutHoles() {
        for (count in 1..5) {
            val ids = List(count) { "a$it" }
            val spots = webSuggestionSpots(ids)
            assertEquals(count, spots.size)
            assertEquals(ids, spots.map { it.artistId })
            for (spot in spots) {
                assertTrue(spot.left >= WEB_SIDE - 0.01f && spot.left + spot.width <= WEB_SIDE + WEB_WIDTH + 0.01f)
                assertTrue(spot.top >= WEB_SUGGESTION_TOP && spot.top + spot.height <= 582f + 0.01f)
            }
            val rows =
                spots
                    .groupBy { it.top }
                    .toSortedMap()
                    .values
                    .toList()
            for (row in rows) {
                assertTrue(row.size in 1..3)
                assertEquals(WEB_SIDE, row.first().left, 0.01f, "count $count does not start at the side")
                assertEquals(WEB_SIDE + WEB_WIDTH, row.last().let { it.left + it.width }, 0.01f, "count $count ends short")
                for (i in 1 until row.size) {
                    assertEquals(WEB_SUGGESTION_GAP, row[i].left - (row[i - 1].left + row[i - 1].width), 0.01f)
                    assertEquals(row[0].width, row[i].width, 0.01f)
                }
            }
            for (i in spots.indices) {
                for (j in i + 1 until spots.size) assertFalse(spots[i].box.overlaps(spots[j].box), "count $count has overlapping spots")
            }
        }
        assertTrue(webSuggestionSpots(emptyList()).isEmpty())
        assertTrue(webSuggestionSpots(List(8) { "x$it" }).size == 5, "only five suggestions are drawn")
    }

    @Test
    fun suggestionNamesWrapOrShrinkWithoutTouchingTheCover() {
        val names =
            listOf(
                "Mira Fennel",
                "Low Tide Radio",
                "North Window",
                "Northbound Lighthouse",
                "Velvet Anteaters",
                "Wolfeschlegelstein Band",
                "A Very Long Artist Name With Several Words To Wrap",
            )
        for (count in 1..5) {
            val spots = webSuggestionSpots(List(count) { "a$it" })
            for (width in widths) {
                val scale = width / HOME_B_DESIGN_WIDTH
                for (fontScale in fontScales) {
                    val measure = nameMeasure(fontScale)
                    for (spot in spots) {
                        for (name in names) {
                            val content =
                                webSuggestionContent(spot.width, spot.height, spot.coverSize, name, fontScale, measure)
                            val panel = WebBox(0f, 0f, spot.width, spot.height)
                            for (box in listOf(content.name, content.cover)) {
                                assertTrue(box.left >= panel.left - 0.01f && box.right <= panel.right + 0.01f)
                                assertTrue(box.top >= panel.top - 0.01f && box.bottom <= panel.bottom + 0.01f)
                            }
                            assertFalse(content.name.overlaps(content.cover), "$name touches the cover at $width")
                            assertTrue(content.nameSp <= WEB_SUGGESTION_NAME_MAX_SP + 0.01f)
                            assertTrue(content.nameLines in 1..2)
                            for (word in name.split(' ')) {
                                assertTrue(measure(word, content.nameSp) <= content.name.width + 0.01f, "$word is cut at $width")
                            }
                            val needed = wrappedLineCount(name, content.name.width) { measure(it, content.nameSp) }
                            assertTrue(needed <= content.nameLines, "$name needs $needed lines of ${content.nameLines}")
                            assertTrue(content.nameSp * content.nameLines * WEB_SUGGESTION_NAME_LINE * fontScale <= spot.height)
                            assertTrue(spot.width * scale >= 48f)
                        }
                    }
                }
            }
        }
    }

    @Test
    fun bottomSuggestionNamesShrinkAboveTheCoverInsteadOfSqueezingBesideIt() {
        assertEquals(1.04f, WEB_SUGGESTION_NAME_LINE)
        val spots = webSuggestionSpots(listOf("a0", "a1", "a2", "a3", "a4"))
        val bottom = spots.filter { it.height == WEB_SUGGESTION_BOTTOM_HEIGHT }
        assertEquals(3, bottom.size)
        val measure = nameMeasure(2f)
        for (name in listOf("North Window", "Mira Fennel", "Low Tide Radio", "Velvet Static")) {
            for (spot in bottom) {
                val content = webSuggestionContent(spot.width, spot.height, spot.coverSize, name, 2f, measure)
                val fullWidth = spot.width - WEB_SUGGESTION_NAME_PAD * 2f
                assertEquals(fullWidth, content.name.width, 0.01f)
                assertTrue(content.name.bottom <= content.cover.top + 0.01f, "$name touches the cover")
                assertTrue(content.nameSp > 7f, "$name is squeezed to ${content.nameSp} beside the cover")
            }
        }
    }

    private fun card(
        liked: Boolean = false,
        noSample: Boolean = false,
        title: String = "Slow Lanterns",
    ) = WebCardUi(
        title = title,
        artistId = "UC1",
        artistName = "Tin Parade",
        liked = liked,
        noSample = noSample,
    )

    private fun ui(
        phase: ClipPhase = ClipPhase.IDLE,
        paused: Boolean = false,
        clipsAllowed: Boolean = true,
        card: WebCardUi? = card(),
    ) = HomeBWebUi(phase = phase, fullSongPaused = paused, clipsAllowed = clipsAllowed, card = card)

    @Test
    fun everyBigPanelStateShowsTheRightWordsAndControls() {
        val quiet = webHeroPresentation(ui(), moving = false)
        assertEquals(WebMiddleAction.HEAR_AGAIN, quiet.middleAction)
        assertTrue(quiet.panelEnabled && quiet.artistEnabled && quiet.showSong && quiet.showControls)
        assertFalse(quiet.showNoSample || quiet.lineVisible || quiet.lineBar || quiet.lineLoading)
        assertEquals(WebFullSongButton.PLAY, quiet.fullButton)
        assertEquals(WebFullSongSign.NONE, quiet.fullSign)
        assertFalse(quiet.liked)

        val liked = webHeroPresentation(ui(card = card(liked = true)), moving = false)
        assertTrue(liked.liked)
        val plain = webHeroPresentation(ui(card = card(liked = false)), moving = false)
        assertFalse(plain.liked)

        val loading = webHeroPresentation(ui(phase = ClipPhase.LOADING), moving = false)
        assertEquals(WebMiddleAction.STOP_SAMPLE, loading.middleAction)
        assertTrue(loading.panelEnabled && loading.lineVisible && loading.lineLoading)
        assertFalse(loading.lineBar)

        val clip = webHeroPresentation(ui(phase = ClipPhase.PLAYING), moving = false)
        assertEquals(WebMiddleAction.STOP_SAMPLE, clip.middleAction)
        assertTrue(clip.lineVisible && !clip.lineLoading && !clip.lineBar)

        val playingFull = webHeroPresentation(ui(phase = ClipPhase.FULL_SONG, paused = false), moving = false)
        assertEquals(WebMiddleAction.PAUSE_FULL, playingFull.middleAction)
        assertEquals(WebFullSongButton.PLAYING, playingFull.fullButton)
        assertEquals(WebFullSongSign.PAUSE, playingFull.fullSign)
        assertTrue(playingFull.lineVisible && playingFull.lineBar && playingFull.panelEnabled)

        val pausedFull = webHeroPresentation(ui(phase = ClipPhase.FULL_SONG, paused = true), moving = false)
        assertEquals(WebMiddleAction.RESUME_FULL, pausedFull.middleAction)
        assertEquals(WebFullSongButton.PAUSED, pausedFull.fullButton)
        assertEquals(WebFullSongSign.PLAY, pausedFull.fullSign)
        assertTrue(pausedFull.lineVisible && pausedFull.lineBar)

        val noSong = webHeroPresentation(ui(card = card(noSample = true)), moving = false)
        assertEquals(WebMiddleAction.PLAIN, noSong.middleAction)
        assertFalse(noSong.panelEnabled)
        assertTrue(noSong.artistEnabled && noSong.showNoSample)
        assertFalse(noSong.showSong || noSong.showControls || noSong.lineVisible)
        assertEquals(WebFullSongButton.HIDDEN, noSong.fullButton)

        val offline = webHeroPresentation(ui(clipsAllowed = false), moving = false)
        assertEquals(WebMiddleAction.PLAIN, offline.middleAction)
        assertFalse(offline.panelEnabled)
        assertTrue(offline.artistEnabled && offline.showSong && offline.showControls)
        assertEquals(WebFullSongButton.PLAY, offline.fullButton)
        assertFalse(offline.lineVisible)

        val moving = webHeroPresentation(ui(card = null), moving = true)
        assertEquals(WebMiddleAction.STOP_SAMPLE, moving.middleAction)
        assertTrue(moving.panelEnabled && moving.artistEnabled)
        assertTrue(moving.lineVisible && moving.lineLoading && !moving.lineBar)
        assertFalse(moving.showSong || moving.showControls)
        assertEquals(WebFullSongButton.HIDDEN, moving.fullButton)
        assertEquals(WebFullSongSign.NONE, moving.fullSign)
    }

    @Test
    fun aCardOfAnotherArtistNeverShowsItsSongLikeOrFullSong() {
        val oldCard = card(liked = true)
        for (clipsAllowed in listOf(true, false)) {
            for (phase in listOf(ClipPhase.IDLE, ClipPhase.LOADING, ClipPhase.PLAYING, ClipPhase.FULL_SONG)) {
                val offline =
                    webHeroPresentation(
                        HomeBWebUi(phase = phase, clipsAllowed = clipsAllowed, card = oldCard),
                        moving = false,
                        heroArtistId = "UC2",
                    )
                assertFalse(offline.showSong || offline.showNoSample || offline.showControls || offline.liked)
                assertFalse(offline.lineVisible || offline.lineLoading || offline.lineBar || offline.panelEnabled)
                assertEquals(WebFullSongButton.HIDDEN, offline.fullButton)
                assertEquals(WebFullSongSign.NONE, offline.fullSign)
                assertEquals(WebMiddleAction.PLAIN, offline.middleAction)
                assertTrue(offline.artistEnabled)

                val coming =
                    webHeroPresentation(
                        HomeBWebUi(phase = phase, clipsAllowed = clipsAllowed, card = oldCard),
                        moving = true,
                        heroArtistId = "UC2",
                    )
                assertFalse(coming.showSong || coming.showNoSample || coming.showControls || coming.liked)
                assertEquals(WebFullSongButton.HIDDEN, coming.fullButton)
                assertEquals(WebFullSongSign.NONE, coming.fullSign)
                assertTrue(coming.panelEnabled && coming.lineVisible && coming.lineLoading && !coming.lineBar)
                assertEquals(WebMiddleAction.STOP_SAMPLE, coming.middleAction)
            }
        }
    }

    @Test
    fun aTrailArtistIsKnownEvenWhenNotAroundTheCurrentCentre() {
        val centre = ArtistItem(id = "centre", title = "Paper Harbour", thumbnail = null)
        val around = ArtistItem(id = "around", title = "North Window", thumbnail = null)
        val old = TrailArtist("old", "Slow Lanterns", null, liked = false)
        val known = webKnownArtists(WebStop(centre, listOf(around)), listOf(old))
        assertEquals("Slow Lanterns", known["old"]?.title)
        assertEquals("North Window", known["around"]?.title)
        assertEquals("Paper Harbour", known["centre"]?.title)
    }

    @Test
    fun headingsGrowWithTheTextAndNeverTouchTheirPanels() {
        val webHeading = "Try something new"
        val usedHeading = "It's been a while"
        assertEquals(0f, webHeadingShift(webHeading, 1f), 0.001f)
        assertEquals(WEB_HERO_TOP, webHeroTop(webHeading, 1f), 0.001f)
        assertEquals(WEB_PART_HEIGHT, webPartHeight(webHeading, 1f), 0.001f)
        assertEquals(USED_SHEET_TOP, homeBUsedSheetTop(usedHeading, 1f), 0.001f)
        for (fontScale in fontScales) {
            val webLine = webHeadingLineHeight(webHeading, WEB_HEADING_WIDTH, WEB_HEADING_SP, WEB_HEADING_LINE, fontScale)
            val heroTop = webHeroTop(webHeading, fontScale)
            val partHeight = webPartHeight(webHeading, fontScale)
            assertTrue(partHeight >= WEB_PART_HEIGHT - 0.001f)
            assertTrue(WEB_HEADING_TOP + webLine <= heroTop + 0.001f, "the web heading touches the panel at $fontScale")
            val shift = heroTop - WEB_HERO_TOP
            val spots = webSuggestionSpots(listOf("a", "b", "c"), shift)
            assertTrue(spots.last().top + spots.last().height <= partHeight - WEB_TRAIL_HEIGHT - 8f + 0.01f)
            val usedLine = homeBUsedHeadingLineHeight(usedHeading, fontScale)
            val sheetTop = homeBUsedSheetTop(usedHeading, fontScale)
            assertTrue(USED_HEADING_TOP + usedLine <= sheetTop + 0.001f, "the used heading touches the sheet at $fontScale")
        }
        assertTrue(webPartHeight(webHeading, 2f) > WEB_PART_HEIGHT)
        assertTrue(homeBUsedSheetTop(usedHeading, 2f) > USED_SHEET_TOP)
    }

    @Test
    fun theFactLineStaysBetweenTheBigPanelAndTheSuggestions() {
        val names = listOf("Paper Harbour", "The Extremely Long Artist Name Here")
        for (width in widths) {
            for (fontScale in fontScales) {
                val measure = nameMeasure(fontScale)
                for (name in names) {
                    val fact = webFactLayout("Similar to $name", fontScale, measure)
                    assertTrue(fact.sp in 0.25f..WEB_FACT_SP + 0.01f)
                    assertTrue(fact.box.top >= WEB_HERO_TOP + WEB_HERO_HEIGHT)
                    assertTrue(fact.box.bottom <= WEB_SUGGESTION_TOP)
                    assertTrue(measure("Similar to $name", fact.sp) <= WEB_WIDTH + 0.01f)
                    assertNotNull(fact)
                }
            }
        }
    }
}
