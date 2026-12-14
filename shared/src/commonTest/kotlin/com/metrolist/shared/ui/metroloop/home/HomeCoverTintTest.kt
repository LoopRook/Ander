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
    ) = CoverTintInput(theme, play, songId, songColor, mixColor)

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
        assertEquals(COVER_TINT_SONG_SETTLE_MS, s.wakeInMs(10_000))
        s = s.step(10_000 + COVER_TINT_SONG_SETTLE_MS - 1, input(songId = "s2", songColor = song2))
        assertEquals(song, s.adopted)
        s = s.step(10_000 + COVER_TINT_SONG_SETTLE_MS, input(songId = "s2", songColor = song2))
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
        s = s.step(10_000 + COVER_TINT_MIX_SETTLE_MS, input(play = CoverPlayState.PAUSED))
        assertEquals(mix, s.adopted)
        s = s.step(20_000, input(play = CoverPlayState.PLAYING))
        s = s.step(20_000 + COVER_TINT_MIX_SETTLE_MS, input(play = CoverPlayState.PLAYING))
        assertEquals(song, s.adopted)
    }

    @Test
    fun noColourAtAllClearsAtOnceAndTheFirstColourIsTakenAtOnce() {
        val empty = input(songColor = null, mixColor = null)
        assertNull(CoverTintState().step(0, input()).step(1, empty).adopted)
        assertEquals(mix, CoverTintState().step(0, input(play = CoverPlayState.PAUSED)).adopted)
    }

    @Test
    fun theDarkTintShareReachesTheLook() {
        val cover = Color(0xFFCC3333)

        fun top(share: Float) =
            resolveHomeLook(
                HomeLookInput(style = HomeStyle.HOME_A, themeA = HomeThemeChoice.DARK, cover = cover, darkTintShareA = share),
            ).backgroundTop
        assertEquals(darkTopA(null, 0.15f), darkTopA(null, 0f))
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
        }
    }
}
