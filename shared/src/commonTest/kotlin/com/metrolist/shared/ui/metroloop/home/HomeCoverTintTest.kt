/*
 * MetroLoop (Metrolist fork), GPL-3.0.
 * T83: the cover colour choice and its settle times, and the Dark tint share reaching the look.
 */

package com.metrolist.shared.ui.metroloop.home

import androidx.compose.ui.graphics.Color
import com.metrolist.shared.settings.HomeStyle
import com.metrolist.shared.settings.HomeThemeChoice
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

    private fun input(
        theme: HomeThemeChoice = HomeThemeChoice.FROM_COVER,
        play: CoverPlayState = CoverPlayState.PLAYING,
        songId: String? = "s1",
        songColor: Color? = song,
        mixColor: Color? = mix,
        pending: Boolean = false,
    ) = CoverTintInput(theme, play, songId, songColor, mixColor, pending)

    @Test
    fun lightDarkAndCustomAlwaysUseTheMixCover() {
        for (theme in listOf(HomeThemeChoice.LIGHT, HomeThemeChoice.DARK, HomeThemeChoice.CUSTOM, HomeThemeChoice.SYSTEM)) {
            assertEquals(mix, chooseCoverTint(input(theme = theme))?.color)
        }
    }

    @Test
    fun fromCoverFollowsTheSongWhilePlayingAndTheMixOtherwise() {
        assertEquals(song, chooseCoverTint(input(play = CoverPlayState.PLAYING))?.color)
        assertEquals(mix, chooseCoverTint(input(play = CoverPlayState.PAUSED))?.color)
        assertEquals(mix, chooseCoverTint(input(play = CoverPlayState.NONE, songId = null, songColor = null))?.color)
    }

    @Test
    fun missingColoursFallBackToTheOtherSourceThenToNothing() {
        assertEquals(mix, chooseCoverTint(input(songColor = null))?.color)
        assertEquals(song, chooseCoverTint(input(play = CoverPlayState.PAUSED, mixColor = null))?.color)
        assertEquals(song, chooseCoverTint(input(theme = HomeThemeChoice.DARK, mixColor = null))?.color)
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
        var s = CoverTintState().step(0, input(theme = HomeThemeChoice.DARK))
        s = s.step(5_000, input(theme = HomeThemeChoice.DARK, mixColor = mix2))
        assertEquals(mix, s.adopted)
        s = s.step(5_999, input(theme = HomeThemeChoice.DARK, mixColor = mix2))
        assertEquals(mix, s.adopted)
        s = s.step(6_000, input(theme = HomeThemeChoice.DARK, mixColor = mix2))
        assertEquals(mix2, s.adopted)
    }

    @Test
    fun aMixCoverThatLeavesBeforeASecondIsNotAdopted() {
        var s = CoverTintState().step(0, input(theme = HomeThemeChoice.DARK))
        s = s.step(5_000, input(theme = HomeThemeChoice.DARK, mixColor = mix2))
        s = s.step(5_500, input(theme = HomeThemeChoice.DARK, mixColor = mix))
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
    fun theStoredDarkTintIsRoundedToTheSliderSteps() {
        assertEquals(0, normalizeDarkTintPercent(-10))
        assertEquals(15, normalizeDarkTintPercent(15))
        assertEquals(15, normalizeDarkTintPercent(16))
        assertEquals(20, normalizeDarkTintPercent(18))
        assertEquals(40, normalizeDarkTintPercent(41))
        assertEquals(40, normalizeDarkTintPercent(500))
        assertEquals(15, com.metrolist.shared.constants.MetroLoopHomeDarkTintDefaultPercent)
    }

    @Test
    fun theDarkTintShareReachesTheLook() {
        val cover = Color(0xFFCC3333)

        fun top(share: Float) =
            resolveHomeLook(
                HomeLookInput(style = HomeStyle.HOME_A, themeA = HomeThemeChoice.DARK, cover = cover, darkTintShareA = share),
            ).backgroundTop
        assertEquals(darkTopA(null, 0.15f), darkTopA(null, 0f))
        assertEquals(15f / 100f, COVER_SHARE_TOP_A_DARK)
        assertEquals(darkTopA(cover, 0f), top(0f))
        assertEquals(darkTopA(cover, 0.15f), top(0.15f))
        assertEquals(darkTopA(cover, 0.40f), top(0.40f))
        assertNotEquals(top(0f), top(0.15f))
        assertNotEquals(top(0.15f), top(0.40f))
        val defaultLook = resolveHomeLook(HomeLookInput(HomeStyle.HOME_A, themeA = HomeThemeChoice.DARK, cover = cover))
        assertEquals(top(0.15f), defaultLook.backgroundTop)
    }

    @Test
    fun darkTextStaysReadableAtTheTopOfTheSlider() {
        val covers = listOf(Color.White, Color(0xFFFFE066), Color(0xFFCC3333), Color(0xFF33CCCC), Color.Black)
        for (cover in covers) {
            val look =
                resolveHomeLook(
                    HomeLookInput(style = HomeStyle.HOME_A, themeA = HomeThemeChoice.DARK, cover = cover, darkTintShareA = 0.40f),
                )
            assertTrue(contrastRatio(look.ink, look.backgroundTop) >= TEXT_CONTRAST, "ink on top for $cover")
            assertTrue(contrastRatio(look.inkSoft, look.background) >= TEXT_CONTRAST)
            assertTrue(contrastRatio(look.inkSoft, look.backgroundTop) >= 3.0, "soft ink on top for $cover")
        }
    }
}
