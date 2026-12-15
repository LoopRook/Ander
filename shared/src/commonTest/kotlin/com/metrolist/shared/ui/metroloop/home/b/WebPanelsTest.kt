/*
 * MetroLoop (Metrolist fork), GPL-3.0.
 * T102: the pure numbers, hit areas and states of Slate's "All in the big panel" web. Invented names only.
 */

package com.metrolist.shared.ui.metroloop.home.b

import com.metrolist.shared.ui.metroloop.home.sound.ClipPhase
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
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
    ): WebHeroLayout {
        val scale = width / HOME_B_DESIGN_WIDTH
        val measure = nameMeasure(fontScale)
        return webHeroLayout(artistName, song, fontScale, scale, measure, measure)
    }

    @Test
    fun theWebPartIs686HighAndTheTrailEndsAtTheBottom() {
        assertEquals(686f, WEB_PART_HEIGHT)
        assertEquals(686f, WEB_SECTION_HEIGHT)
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
        assertEquals(1, narrow.songMaxLines)
        assertTrue(narrow.songEllipsized)
        val wide = hero(song = "Everything We Left on the Last Train", fontScale = 2f, width = 392f)
        assertEquals(2, wide.songMaxLines)
        assertTrue(wide.song.height <= wide.fullSongTouch.top - 4f - wide.song.top + 0.01f)
        val noSong = hero(song = null, fontScale = 1f, width = 392f)
        assertEquals(0, noSong.songMaxLines)
        assertEquals(0f, noSong.song.height)
        assertFalse(noSong.songEllipsized)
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
    fun aSuggestionTapFindsThePanelUnderThePoint() {
        val ids = listOf("west", "east", "left", "middle", "right")
        val spots = webSuggestionSpots(ids)
        for (spot in spots) {
            val x = spot.left + spot.width / 2f
            val y = spot.top + spot.height / 2f
            assertEquals(spot.artistId, webSuggestionAt(spots, x, y))
        }
        assertNull(webSuggestionAt(spots, 0f, 0f))
        assertNull(webSuggestionAt(spots, 196f, 460.5f))
        assertNull(webSuggestionAt(spots, 10f, 400f))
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
        assertTrue(playingFull.lineVisible && playingFull.lineBar && playingFull.panelEnabled)

        val pausedFull = webHeroPresentation(ui(phase = ClipPhase.FULL_SONG, paused = true), moving = false)
        assertEquals(WebMiddleAction.RESUME_FULL, pausedFull.middleAction)
        assertEquals(WebFullSongButton.PAUSED, pausedFull.fullButton)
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
        assertTrue(moving.panelEnabled)
        assertFalse(moving.artistEnabled || moving.showSong || moving.showControls || moving.lineVisible)
        assertEquals(WebFullSongButton.HIDDEN, moving.fullButton)
    }

    @Test
    fun likeFullSongArtistAndPanelAreSeparateTapAreasAtEveryWidth() {
        val idle = webHeroPresentation(ui(), moving = false)
        for (width in widths) {
            val layout = hero(fontScale = 1f, width = width)
            assertFalse(layout.likeTouch.overlaps(layout.fullSongTouch), "Like and Full song overlap at $width")
            val like = layout.likeTouch
            val full = layout.fullSongTouch
            val artist = layout.artistTouch

            fun target(
                x: Float,
                y: Float,
            ) = webHeroTargetAt(layout, x, y, idle.showControls, idle.panelEnabled, idle.artistEnabled)
            assertEquals(WebHeroTarget.LIKE, target(like.left + like.width / 2f, like.top + like.height / 2f))
            assertEquals(WebHeroTarget.FULL_SONG, target(full.left + full.width / 2f, full.top + full.height / 2f))
            assertEquals(WebHeroTarget.ARTIST, target(artist.left + artist.width / 2f, artist.top + artist.height / 2f))
            assertEquals(WebHeroTarget.PANEL, target(40f, 150f), "the panel body at $width")
            assertEquals(WebHeroTarget.PANEL, target(274f, 150f), "the picture at $width")
            assertEquals(WebHeroTarget.NONE, target(-5f, 150f))
            assertEquals(WebHeroTarget.NONE, target(40f, 250f))
        }
    }

    @Test
    fun tapsFollowTheStateAtTheLargestTextToo() {
        val layout = hero(fontScale = 2f, width = 320f)
        val like = layout.likeTouch
        val full = layout.fullSongTouch
        val artist = layout.artistTouch
        val likePoint = like.left + like.width / 2f to like.top + like.height / 2f
        val fullPoint = full.left + full.width / 2f to full.top + full.height / 2f
        val artistPoint = artist.left + artist.width / 2f to artist.top + artist.height / 2f

        val noSong = webHeroPresentation(ui(card = card(noSample = true)), moving = false)
        assertEquals(
            WebHeroTarget.NONE,
            webHeroTargetAt(layout, likePoint.first, likePoint.second, noSong.showControls, noSong.panelEnabled, noSong.artistEnabled),
        )
        assertEquals(
            WebHeroTarget.NONE,
            webHeroTargetAt(layout, 40f, 150f, noSong.showControls, noSong.panelEnabled, noSong.artistEnabled),
        )
        assertEquals(
            WebHeroTarget.ARTIST,
            webHeroTargetAt(layout, artistPoint.first, artistPoint.second, noSong.showControls, noSong.panelEnabled, noSong.artistEnabled),
        )

        val offline = webHeroPresentation(ui(clipsAllowed = false), moving = false)
        assertEquals(
            WebHeroTarget.LIKE,
            webHeroTargetAt(layout, likePoint.first, likePoint.second, offline.showControls, offline.panelEnabled, offline.artistEnabled),
        )
        assertEquals(
            WebHeroTarget.FULL_SONG,
            webHeroTargetAt(layout, fullPoint.first, fullPoint.second, offline.showControls, offline.panelEnabled, offline.artistEnabled),
        )
        assertEquals(
            WebHeroTarget.NONE,
            webHeroTargetAt(layout, 40f, 150f, offline.showControls, offline.panelEnabled, offline.artistEnabled),
        )

        val moving = webHeroPresentation(ui(card = null), moving = true)
        assertEquals(
            WebHeroTarget.PANEL,
            webHeroTargetAt(layout, artistPoint.first, artistPoint.second, moving.showControls, moving.panelEnabled, moving.artistEnabled),
        )
        assertEquals(
            WebHeroTarget.PANEL,
            webHeroTargetAt(layout, likePoint.first, likePoint.second, moving.showControls, moving.panelEnabled, moving.artistEnabled),
        )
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
