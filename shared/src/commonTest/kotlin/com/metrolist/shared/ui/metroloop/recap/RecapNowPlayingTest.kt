// MetroLoop (Metrolist fork), GPL-3.0.
package com.metrolist.shared.ui.metroloop.recap

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.metrolist.shared.settings.HomeStyle
import com.metrolist.shared.settings.HomeThemeChoice
import com.metrolist.shared.ui.metroloop.home.HomeLookInput
import com.metrolist.shared.ui.metroloop.home.resolveHomeLook
import com.metrolist.shared.ui.theme.contrastRatio
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** T143: the line that names the playing song. */
class RecapNowPlayingTest {
    @Test
    fun theLineReadsOnEveryLook() {
        val colors = listOf(Color.Black, Color.White, Color(0xFF9FA8B8), Color(0xFFE4354A), Color(0xFF1C6B45), Color(0xFFFFE34D))
        for (theme in HomeThemeChoice.entries) {
            for (dark in listOf(false, true)) {
                for (color in colors) {
                    val slate = HomeLookInput(HomeStyle.HOME_B, themeB = theme, systemDark = dark)
                    val look = resolveHomeLook(slate.copy(wallB = color, accentB = color, cover = color))
                    for (fill in listOf(look.panel, MuralLineFill)) {
                        for (ink in listOf(LineInk, LineSoft)) {
                            val contrast = contrastRatio(ink, fill)
                            assertTrue(contrast >= 4.5, "$theme, $color: $ink on $fill is $contrast")
                        }
                    }
                }
            }
        }
    }

    @Test
    fun aPageGivesWayOnlyAsFarAsItMust() {
        assertEquals(1f, recapFit(800.dp, 712.dp))
        assertEquals(0.9f, recapFit(640.8.dp, 712.dp), 0.001f)
        assertTrue(recapFit(300.dp, 712.dp) > 0.8f)
    }
}
