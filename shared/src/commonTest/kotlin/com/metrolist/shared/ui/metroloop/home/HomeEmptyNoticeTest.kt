/*
 * MetroLoop (Metrolist fork), GPL-3.0.
 * T90: when the music page of Mural and Slate says "You're offline" or "Nothing here yet", and that the line is readable
 * on every look it can sit on.
 */

package com.metrolist.shared.ui.metroloop.home

import androidx.compose.ui.graphics.Color
import com.metrolist.shared.settings.HomeStyle
import com.metrolist.shared.settings.HomeThemeChoice
import com.metrolist.shared.ui.theme.contrastRatio
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class HomeEmptyNoticeTest {
    @Test
    fun nothingShowsBeforeTheFirstRefreshHasReturnedOrWhileOneRuns() {
        for (online in listOf(true, false)) {
            assertNull(homeEmptyNotice(settled = false, loading = false, hasParts = false, online = online))
            assertNull(homeEmptyNotice(settled = false, loading = true, hasParts = false, online = online))
            assertNull(homeEmptyNotice(settled = true, loading = true, hasParts = false, online = online))
        }
    }

    @Test
    fun aSettledEmptyPageSaysWhichOfTheTwoThingsIsTrue() {
        assertEquals(HomeEmptyNotice.NOTHING, homeEmptyNotice(settled = true, loading = false, hasParts = false, online = true))
        assertEquals(HomeEmptyNotice.OFFLINE, homeEmptyNotice(settled = true, loading = false, hasParts = false, online = false))
    }

    @Test
    fun aFailedLoadIsAThirdLineAndOfflineStillWinsOverIt() {
        val failed = homeEmptyNotice(settled = true, loading = false, hasParts = false, online = true, failed = true)
        assertEquals(HomeEmptyNotice.FAILED, failed)
        val offline = homeEmptyNotice(settled = true, loading = false, hasParts = false, online = false, failed = true)
        assertEquals(HomeEmptyNotice.OFFLINE, offline)
        // a failure with a part on the page, or while a retry runs, shows nothing
        assertNull(homeEmptyNotice(settled = true, loading = false, hasParts = true, online = true, failed = true))
        assertNull(homeEmptyNotice(settled = true, loading = true, hasParts = false, online = true, failed = true))
    }

    @Test
    fun anyPartWithDataTakesTheLineAway() {
        for (online in listOf(true, false)) {
            assertNull(homeEmptyNotice(settled = true, loading = false, hasParts = true, online = online))
            assertNull(homeEmptyNotice(settled = true, loading = true, hasParts = true, online = online))
        }
    }

    @Test
    fun theLineIsReadableInLightDarkAndCoverColours() {
        val covers = listOf(null, Color(0xFFD7263D), Color(0xFFF6D743), Color(0xFF2E4057), Color(0xFFFFFFFF), Color(0xFF000000))
        val themes = listOf(HomeThemeChoice.LIGHT, HomeThemeChoice.DARK, HomeThemeChoice.FROM_COVER, HomeThemeChoice.CUSTOM)
        for (style in listOf(HomeStyle.HOME_A, HomeStyle.HOME_B)) {
            for (theme in themes) {
                for (cover in covers) {
                    for (systemDark in listOf(false, true)) {
                        val look =
                            resolveHomeLook(
                                HomeLookInput(style = style, themeA = theme, themeB = theme, systemDark = systemDark, cover = cover),
                            )
                        val what = "$style $theme cover=$cover systemDark=$systemDark"
                        assertTrue(contrastRatio(look.ink, look.background) >= 4.5, "background, $what")
                        assertTrue(contrastRatio(look.ink, look.backgroundTop) >= 4.5, "top, $what")
                        if (style == HomeStyle.HOME_B) assertTrue(contrastRatio(look.ink, look.wallLight) >= 4.5, "wall, $what")
                    }
                }
            }
        }
    }
}
