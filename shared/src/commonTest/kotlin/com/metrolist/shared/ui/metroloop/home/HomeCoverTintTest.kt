/*
 * MetroLoop (Metrolist fork), GPL-3.0.
 * T83/T84: the cover colour choice per rule and style, its settle times, and the fixed Dark tint reaching the look.
 */

package com.metrolist.shared.ui.metroloop.home

import androidx.compose.ui.graphics.Color
import com.metrolist.shared.settings.HomeStyle
import com.metrolist.shared.settings.HomeThemeChoice
import com.metrolist.shared.ui.metroloop.home.b.toRoom
import com.metrolist.shared.ui.theme.contrastRatio
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class HomeCoverTintTest {
    private val song = Color(0xFFCC3333)
    private val song2 = Color(0xFF33CC33)
    private val mix = Color(0xFF3333CC)
    private val mix2 = Color(0xFFCCCC33)

    /** T133: sideways and on tablets no Home route moves the settled color, so the playing song's color is used instead. */
    @Test
    fun aSettledColorOnlyCountsWhereItsHomeCanBeDrawn() {
        assertEquals(mix, pageTintColor(settled = mix, drivenByHome = homeDrivesTint(homeUpright = true), song = song))
        assertEquals(song, pageTintColor(settled = null, drivenByHome = homeDrivesTint(homeUpright = true), song = song))
        assertEquals(song, pageTintColor(settled = mix, drivenByHome = homeDrivesTint(homeUpright = false), song = song))
        assertNull(pageTintColor(settled = mix, drivenByHome = homeDrivesTint(homeUpright = false), song = null))
    }

    private fun input(
        rule: CoverTintRule = CoverTintRule.SONG_WHILE_PLAYING,
        play: CoverPlayState = CoverPlayState.PLAYING,
        songId: String? = "s1",
        songColor: Color? = song,
        mixColor: Color? = mix,
        pending: Boolean = false,
        mixTap: Long = 0L,
    ) = CoverTintInput(rule, play, songId, songColor, mixColor, pending, mixTap)

    @Test
    fun switchOnFollowsTheSongForLightDarkAndSystemSwitchOffAlwaysUsesTheMix() {
        for (theme in listOf(HomeThemeChoice.LIGHT, HomeThemeChoice.DARK, HomeThemeChoice.SYSTEM)) {
            val on = muralTintRule(theme, followsPlaying = true)
            val off = muralTintRule(theme, followsPlaying = false)
            assertEquals(CoverTintRule.SONG_WHILE_PLAYING, on, "$theme")
            assertEquals(CoverTintRule.ALWAYS_MIX, off, "$theme")
            assertEquals(song, chooseCoverTint(input(rule = on, play = CoverPlayState.PLAYING))?.color, "$theme playing")
            assertEquals(mix, chooseCoverTint(input(rule = on, play = CoverPlayState.PAUSED))?.color, "$theme paused")
            assertEquals(mix, chooseCoverTint(input(rule = on, play = CoverPlayState.NONE, songId = null, songColor = null))?.color)
            assertEquals(mix, chooseCoverTint(input(rule = off, play = CoverPlayState.PLAYING))?.color, "$theme off, playing")
            assertEquals(mix, chooseCoverTint(input(rule = off, play = CoverPlayState.PAUSED))?.color, "$theme off, paused")
        }
    }

    @Test
    fun customIgnoresTheSwitch() {
        assertEquals(CoverTintRule.ALWAYS_MIX, muralTintRule(HomeThemeChoice.CUSTOM, followsPlaying = true))
        assertEquals(CoverTintRule.ALWAYS_MIX, muralTintRule(HomeThemeChoice.CUSTOM, followsPlaying = false))
    }

    @Test
    fun slateOnlyFollowsTheSongInItsFromCoverTheme() {
        assertEquals(CoverTintRule.SONG_ONLY, slateTintRule(HomeThemeChoice.FROM_COVER))
        for (theme in listOf(HomeThemeChoice.LIGHT, HomeThemeChoice.DARK, HomeThemeChoice.SYSTEM, HomeThemeChoice.CUSTOM)) {
            assertNull(slateTintRule(theme), "$theme starts no driver, so no timers")
        }
    }

    @Test
    fun slateKeepsThePausedSongsColourAndNeverUsesTheMix() {
        val slate = CoverTintRule.SONG_ONLY
        assertEquals(song, chooseCoverTint(input(rule = slate, play = CoverPlayState.PLAYING, mixColor = null))?.color)
        assertEquals(song, chooseCoverTint(input(rule = slate, play = CoverPlayState.PAUSED, mixColor = null))?.color)
        assertNull(chooseCoverTint(input(rule = slate, play = CoverPlayState.NONE, songId = null, songColor = null, mixColor = null)))
        var s = CoverTintState().step(0, input(rule = slate, mixColor = null))
        s = s.step(10_000, input(rule = slate, play = CoverPlayState.PAUSED, mixColor = null))
        assertEquals(song, s.adopted)
        assertNull(s.wakeInMs(10_000))
    }

    @Test
    fun slateSettlesFiveSecondsBetweenSongsAndTakesTheFirstAtOnce() {
        val slate = CoverTintRule.SONG_ONLY
        var s = CoverTintState().step(0, input(rule = slate, mixColor = null))
        assertEquals(song, s.adopted)
        s = s.step(10_000, input(rule = slate, songId = "s2", songColor = song2, mixColor = null))
        assertEquals(song, s.adopted)
        assertEquals(5_000L, s.wakeInMs(10_000))
        s = s.step(14_999, input(rule = slate, songId = "s2", songColor = song2, mixColor = null))
        assertEquals(song, s.adopted)
        s = s.step(15_000, input(rule = slate, songId = "s2", songColor = song2, mixColor = null))
        assertEquals(song2, s.adopted)
    }

    @Test
    fun slateHoldsTheColourWhileTheNextOnesIsPendingThenGivesUpAfterTenSeconds() {
        val slate = CoverTintRule.SONG_ONLY
        var s = CoverTintState().step(0, input(rule = slate, mixColor = null))
        for (t in listOf(20_000L, 25_000L, 29_999L)) {
            s = s.step(t, input(rule = slate, songId = "s2", songColor = null, pending = true, mixColor = null))
            assertEquals(song, s.adopted, "at $t")
        }
        assertEquals(1L, s.wakeInMs(29_999))
        // never reports back: no colour for this song, so Slate goes neutral (null), not the previous song's colour for ever
        s = s.step(30_000, input(rule = slate, songId = "s2", songColor = null, pending = true, mixColor = null))
        assertNull(s.adopted)
        assertNull(s.wakeInMs(30_000))
        // a song whose extraction finished with nothing is neutral too
        var t = CoverTintState().step(0, input(rule = slate, mixColor = null))
        t = t.step(5_000, input(rule = slate, songId = "s3", songColor = null, pending = false, mixColor = null))
        assertNull(t.adopted)
        // it lands late: the first colour after neutral is taken at once
        s = s.step(31_000, input(rule = slate, songId = "s2", songColor = song2, mixColor = null))
        assertEquals(song2, s.adopted)
    }

    @Test
    fun slateWithNothingLoadedStartsAfreshSoTheNextSongIsTakenAtOnce() {
        val slate = CoverTintRule.SONG_ONLY
        var s = CoverTintState().step(0, input(rule = slate, mixColor = null))
        s = s.step(10_000, input(rule = slate, play = CoverPlayState.NONE, songId = null, songColor = null, mixColor = null))
        assertNull(s.adopted)
        assertNull(s.wakeInMs(10_000))
        s = s.step(20_000, input(rule = slate, songId = "s9", songColor = song2, mixColor = null))
        assertEquals(song2, s.adopted)
    }

    @Test
    fun slateStaysCalmWhenPlayIntentHoldsThroughABufferStall() {
        val slate = CoverTintRule.SONG_ONLY
        var s = CoverTintState().step(0, input(rule = slate, mixColor = null))
        s = s.step(5_000, input(rule = slate, play = coverPlayState(true, wantsPlayback = true, isPlaying = false), mixColor = null))
        assertEquals(song, s.adopted)
        assertNull(s.wakeInMs(5_000))
    }

    @Test
    fun theFollowRuleUsesTheSongWhilePlayingAndTheMixOtherwise() {
        assertEquals(song, chooseCoverTint(input(play = CoverPlayState.PLAYING))?.color)
        assertEquals(mix, chooseCoverTint(input(play = CoverPlayState.PAUSED))?.color)
        assertEquals(mix, chooseCoverTint(input(play = CoverPlayState.NONE, songId = null, songColor = null))?.color)
    }

    @Test
    fun missingColoursFallBackToTheOtherSourceThenToNothing() {
        assertEquals(mix, chooseCoverTint(input(songColor = null))?.color)
        assertEquals(song, chooseCoverTint(input(play = CoverPlayState.PAUSED, mixColor = null))?.color)
        assertEquals(song, chooseCoverTint(input(rule = CoverTintRule.ALWAYS_MIX, mixColor = null))?.color)
        assertNull(chooseCoverTint(input(songColor = null, mixColor = null)))
    }

    @Test
    fun skippingThroughFiveSongsWithinFiveSecondsAdoptsNone() {
        var s = CoverTintState().step(0, input())
        assertEquals(song, s.adopted)
        var t = 10_000L
        for (n in 2..6) {
            s = s.step(t, input(songId = "s$n", songColor = song2))
            assertEquals(song, s.adopted)
            t += 900
        }
        // the last one has been current 0.9 s, still not adopted
        s = s.step(t, input(songId = "s6", songColor = song2))
        assertEquals(song, s.adopted)
    }

    @Test
    fun aSongThatStaysFiveSecondsIsAdopted() {
        var s = CoverTintState().step(0, input())
        s = s.step(10_000, input(songId = "s2", songColor = song2))
        assertEquals(song, s.adopted)
        assertEquals(5_000L, s.wakeInMs(10_000))
        s = s.step(14_999, input(songId = "s2", songColor = song2))
        assertEquals(song, s.adopted)
        s = s.step(15_000, input(songId = "s2", songColor = song2))
        assertEquals(song2, s.adopted)
    }

    @Test
    fun aMixCoverIsAdoptedAfterOneSecond() {
        var s = CoverTintState().step(0, input(rule = CoverTintRule.ALWAYS_MIX))
        s = s.step(5_000, input(rule = CoverTintRule.ALWAYS_MIX, mixColor = mix2))
        assertEquals(mix, s.adopted)
        s = s.step(5_999, input(rule = CoverTintRule.ALWAYS_MIX, mixColor = mix2))
        assertEquals(mix, s.adopted)
        s = s.step(6_000, input(rule = CoverTintRule.ALWAYS_MIX, mixColor = mix2))
        assertEquals(mix2, s.adopted)
        assertEquals(COVER_TINT_FADE_MS, s.adoptedFadeMs)
    }

    @Test
    fun aTappedMixCoverSettlesIn250msAndFadesIn900ms() {
        assertEquals(250L, COVER_TINT_MIX_TAP_SETTLE_MS)
        assertEquals(900, COVER_TINT_MIX_TAP_FADE_MS)
        var s = CoverTintState().step(0, input(rule = CoverTintRule.ALWAYS_MIX))
        s = s.step(5_000, input(rule = CoverTintRule.ALWAYS_MIX, mixColor = mix2, mixTap = 1))
        assertEquals(mix, s.adopted)
        assertEquals(250L, s.wakeInMs(5_000))
        s = s.step(5_249, input(rule = CoverTintRule.ALWAYS_MIX, mixColor = mix2, mixTap = 1))
        assertEquals(mix, s.adopted)
        s = s.step(5_250, input(rule = CoverTintRule.ALWAYS_MIX, mixColor = mix2, mixTap = 1))
        assertEquals(mix2, s.adopted)
        assertEquals(900, s.adoptedFadeMs)
    }

    @Test
    fun oneTapSpeedsUpOnlyThatMixChangeNotALaterPauseOrAutomaticChange() {
        // Mural follows the playing song. A tap on a Your Mix cover while the song plays changes no tint and is used up.
        var s = CoverTintState().step(0, input(play = CoverPlayState.PLAYING, songColor = song))
        assertEquals(song, s.adopted)
        s = s.step(5_000, input(play = CoverPlayState.PLAYING, songColor = song, mixColor = mix2, mixTap = 1))
        assertEquals(song, s.adopted)
        // Pausing hands the tint to the mix after today's second, not the tapped 250 ms.
        s = s.step(10_000, input(play = CoverPlayState.PAUSED, mixColor = mix2, mixTap = 1))
        assertEquals(song, s.adopted)
        assertEquals(1_000L, s.wakeInMs(10_000))
        s = s.step(11_000, input(play = CoverPlayState.PAUSED, mixColor = mix2, mixTap = 1))
        assertEquals(mix2, s.adopted)
        assertEquals(COVER_TINT_FADE_MS, s.adoptedFadeMs)
        // A later automatic mix change (no new tap) keeps the normal second and two seconds.
        s = s.step(20_000, input(play = CoverPlayState.PAUSED, mixColor = mix, mixTap = 1))
        assertEquals(mix2, s.adopted)
        assertEquals(1_000L, s.wakeInMs(20_000))
        s = s.step(21_000, input(play = CoverPlayState.PAUSED, mixColor = mix, mixTap = 1))
        assertEquals(mix, s.adopted)
        assertEquals(COVER_TINT_FADE_MS, s.adoptedFadeMs)
    }

    @Test
    fun tappingQuicklyThroughSeveralMixCoversAdoptsOnlyTheLastOne() {
        var s = CoverTintState().step(0, input(rule = CoverTintRule.ALWAYS_MIX))
        val cover3 = Color(0xFF9933CC)
        val cover4 = Color(0xFF3399CC)
        // Three quick taps: each new tapped cover starts its own 250 ms wait; none of the earlier ones is adopted.
        s = s.step(5_000, input(rule = CoverTintRule.ALWAYS_MIX, mixColor = mix2, mixTap = 1))
        s = s.step(5_120, input(rule = CoverTintRule.ALWAYS_MIX, mixColor = cover3, mixTap = 2))
        s = s.step(5_240, input(rule = CoverTintRule.ALWAYS_MIX, mixColor = cover4, mixTap = 3))
        assertEquals(mix, s.adopted)
        assertEquals(250L, s.wakeInMs(5_240))
        s = s.step(5_489, input(rule = CoverTintRule.ALWAYS_MIX, mixColor = cover4, mixTap = 3))
        assertEquals(mix, s.adopted)
        s = s.step(5_490, input(rule = CoverTintRule.ALWAYS_MIX, mixColor = cover4, mixTap = 3))
        assertEquals(cover4, s.adopted)
        assertEquals(COVER_TINT_MIX_TAP_FADE_MS, s.adoptedFadeMs)
    }

    @Test
    fun songsAndUntappedMixChangesKeepTheirTimesForSlateAndMural() {
        // Slate's From cover follows the song: a tapped mix input does not change its settle time.
        val slate = CoverTintRule.SONG_ONLY
        var s = CoverTintState().step(0, input(rule = slate, mixColor = null))
        assertEquals(song, s.adopted)
        s = s.step(10_000, input(rule = slate, songId = "s2", songColor = song2, mixColor = null, mixTap = 1))
        assertEquals(song, s.adopted)
        assertEquals(5_000L, s.wakeInMs(10_000))
        s = s.step(15_000, input(rule = slate, songId = "s2", songColor = song2, mixColor = null, mixTap = 1))
        assertEquals(song2, s.adopted)
        assertEquals(COVER_TINT_FADE_MS, s.adoptedFadeMs)
    }

    @Test
    fun aMixCoverThatLeavesBeforeASecondIsNotAdopted() {
        var s = CoverTintState().step(0, input(rule = CoverTintRule.ALWAYS_MIX))
        s = s.step(5_000, input(rule = CoverTintRule.ALWAYS_MIX, mixColor = mix2))
        s = s.step(5_500, input(rule = CoverTintRule.ALWAYS_MIX, mixColor = mix))
        assertEquals(mix, s.adopted)
        assertNull(s.wakeInMs(5_500))
    }

    @Test
    fun pauseHandsTheTintToTheMixAndPlayHandsItBackAfterOneSecond() {
        var s = CoverTintState().step(0, input())
        assertEquals(song, s.adopted)
        s = s.step(10_000, input(play = CoverPlayState.PAUSED))
        assertEquals(song, s.adopted)
        s = s.step(10_999, input(play = CoverPlayState.PAUSED))
        assertEquals(song, s.adopted)
        s = s.step(11_000, input(play = CoverPlayState.PAUSED))
        assertEquals(mix, s.adopted)
        s = s.step(20_000, input(play = CoverPlayState.PLAYING))
        s = s.step(21_000, input(play = CoverPlayState.PLAYING))
        assertEquals(song, s.adopted)
    }

    @Test
    fun theNamedTimesAreFiveOneAndTwoSeconds() {
        assertEquals(5_000L, COVER_TINT_SONG_SETTLE_MS)
        assertEquals(1_000L, COVER_TINT_MIX_SETTLE_MS)
        assertEquals(2_000, COVER_TINT_FADE_MS)
    }

    @Test
    fun bufferingWhileTheOwnerWantsPlaybackStaysPlaying() {
        assertEquals(CoverPlayState.PLAYING, coverPlayState(hasSong = true, wantsPlayback = true, isPlaying = false))
        assertEquals(CoverPlayState.PLAYING, coverPlayState(hasSong = true, wantsPlayback = false, isPlaying = true))
        assertEquals(CoverPlayState.PAUSED, coverPlayState(hasSong = true, wantsPlayback = false, isPlaying = false))
        assertEquals(CoverPlayState.NONE, coverPlayState(hasSong = false, wantsPlayback = true, isPlaying = true))
        // a stall does not move the tint
        var s = CoverTintState().step(0, input())
        s = s.step(10_000, input(play = coverPlayState(true, wantsPlayback = true, isPlaying = false)))
        assertEquals(song, s.adopted)
        assertNull(s.wakeInMs(10_000))
    }

    @Test
    fun theFirstColourIsTakenAtOnce() {
        assertEquals(mix, CoverTintState().step(0, input(play = CoverPlayState.PAUSED)).adopted)
        assertNull(CoverTintState().step(0, input(songColor = null, mixColor = null)).adopted)
    }

    @Test
    fun colourGoingMissingKeepsTheOneOnShowAndTheReturnSettlesAndFades() {
        var s = CoverTintState().step(0, input())
        s = s.step(10_000, input(songColor = null, mixColor = null))
        assertEquals(song, s.adopted)
        // a different colour comes back: it settles first, so the tint never snaps
        s = s.step(20_000, input(songId = "s2", songColor = song2))
        assertEquals(song, s.adopted)
        assertEquals(5_000L, s.wakeInMs(20_000))
        s = s.step(25_000, input(songId = "s2", songColor = song2))
        assertEquals(song2, s.adopted)
    }

    @Test
    fun aColourThatBelongsToAnotherSongsCoverCountsAsMissing() {
        val cover = SongCover("thumb1", song)
        assertEquals(song, songTintColor("thumb1", cover))
        assertNull(songTintColor("thumb2", cover))
        assertNull(songTintColor(null, cover))
        assertNull(songTintColor("thumb1", null))
    }

    @Test
    fun aSongChangeNeverAdoptsTheOldColourUnderTheNewIdAndStillWaitsFiveSeconds() {
        var s = CoverTintState().step(0, input(songColor = songTintColor("thumb1", SongCover("thumb1", song))))
        assertEquals(song, s.adopted)
        // song 2 starts; the colour held is still song 1's, so it counts as missing and cannot be adopted for song 2
        val stale = songTintColor("thumb2", SongCover("thumb1", song))
        s = s.step(20_000, input(songId = "s2", songColor = stale, pending = true))
        s = s.step(20_500, input(songId = "s2", songColor = stale, pending = true))
        assertEquals(song, s.adopted)
        // song 2's own colour lands at 20.8 s; the five seconds count from then, not from the change of song id
        val own = songTintColor("thumb2", SongCover("thumb2", song2))
        s = s.step(20_800, input(songId = "s2", songColor = own))
        s = s.step(25_799, input(songId = "s2", songColor = own))
        assertEquals(song, s.adopted)
        s = s.step(25_800, input(songId = "s2", songColor = own))
        assertEquals(song2, s.adopted)
    }

    @Test
    fun slowArtworkNeverDipsToTheMixBetweenTwoSongs() {
        var s = CoverTintState().step(0, input())
        // song 2 starts, its colour takes 3 s to arrive: the first song's colour stays, no mix in between
        for (t in listOf(20_000L, 21_000L, 22_000L, 22_999L)) {
            s = s.step(t, input(songId = "s2", songColor = null, pending = true))
            assertEquals(song, s.adopted, "at $t")
        }
        s = s.step(23_000, input(songId = "s2", songColor = song2))
        assertEquals(song, s.adopted)
        s = s.step(27_999, input(songId = "s2", songColor = song2))
        assertEquals(song, s.adopted)
        s = s.step(28_000, input(songId = "s2", songColor = song2))
        assertEquals(song2, s.adopted)
    }

    @Test
    fun aSongWithNoColourFallsBackToTheMixAfterOneSecond() {
        var s = CoverTintState().step(0, input())
        s = s.step(20_000, input(songId = "s2", songColor = null, pending = false))
        assertEquals(song, s.adopted)
        s = s.step(21_000, input(songId = "s2", songColor = null, pending = false))
        assertEquals(mix, s.adopted)
    }

    @Test
    fun aColourThatNeverArrivesIsWaitedForTenSecondsThenTheMixTakesOver() {
        var s = CoverTintState().step(0, input())
        s = s.step(20_000, input(songId = "s2", songColor = null, pending = true))
        assertEquals(10_000L, s.wakeInMs(20_000))
        s = s.step(29_999, input(songId = "s2", songColor = null, pending = true))
        assertEquals(song, s.adopted)
        s = s.step(30_000, input(songId = "s2", songColor = null, pending = true))
        assertEquals(song, s.adopted)
        assertEquals(1_000L, s.wakeInMs(30_000))
        s = s.step(31_000, input(songId = "s2", songColor = null, pending = true))
        assertEquals(mix, s.adopted)
    }

    @Test
    fun pendingMeansACoverWithNothingReportedYet() {
        assertTrue(songTintPending("t2", SongCover("t1", song)))
        assertTrue(songTintPending("t2", null))
        assertEquals(false, songTintPending("t2", SongCover("t2", null)))
        assertEquals(false, songTintPending("t2", SongCover("t2", song)))
        assertEquals(false, songTintPending(null, null))
        assertNull(songTintColor("t2", SongCover("t2", null)))
    }

    @Test
    fun darkTakesAFixedQuarterOfTheCover() {
        val cover = Color(0xFFCC3333)
        assertEquals(0.25f, COVER_SHARE_TOP_A_DARK)
        val dark = resolveHomeLook(HomeLookInput(HomeStyle.HOME_A, themeA = HomeThemeChoice.DARK, cover = cover))
        assertEquals(darkTopA(cover, 0.25f), dark.backgroundTop)
        assertNotEquals(darkTopA(cover, 0.15f), dark.backgroundTop)
        // a stored Mural From cover reads as Dark, look and all
        val old = resolveHomeLook(HomeLookInput(HomeStyle.HOME_A, themeA = HomeThemeChoice.FROM_COVER, cover = cover))
        assertEquals(dark, old)
    }

    @Test
    fun darkTextStaysReadableAtAQuarter() {
        val covers = listOf(Color.White, Color(0xFFFFE066), Color(0xFFCC3333), Color(0xFF33CCCC), Color.Black)
        for (cover in covers) {
            val look = resolveHomeLook(HomeLookInput(style = HomeStyle.HOME_A, themeA = HomeThemeChoice.DARK, cover = cover))
            assertTrue(contrastRatio(look.ink, look.backgroundTop) >= TEXT_CONTRAST, "ink on top for $cover")
            assertTrue(contrastRatio(look.inkSoft, look.background) >= TEXT_CONTRAST)
            assertTrue(contrastRatio(look.inkSoft, look.backgroundTop) >= 3.0, "soft ink on top for $cover")
        }
    }

    @Test
    fun lightKeepsItsFortyPercentShare() {
        val cover = Color(0xFFCC3333)
        val light = resolveHomeLook(HomeLookInput(HomeStyle.HOME_A, themeA = HomeThemeChoice.LIGHT, cover = cover))
        assertEquals(mixSrgb(cover, Color(0xFFF6F6F8), 0.40f), light.backgroundTop)
    }

    @Test
    fun slateRoomFadesOnlyThroughTheStatesTheTestsHaveCovered() {
        // the room read by the page is exactly the look's four colours
        val look = resolveHomeLook(HomeLookInput(HomeStyle.HOME_B, themeB = HomeThemeChoice.FROM_COVER, cover = song))
        val room = look.toRoom()
        assertEquals(look.background, room.background)
        assertEquals(look.wallLight, room.wallLight)
        assertEquals(look.floor, room.floor)
        assertEquals(look.deep, room.deep)
    }
}
