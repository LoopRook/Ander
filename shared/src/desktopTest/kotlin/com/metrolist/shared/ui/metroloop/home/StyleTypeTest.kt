/*
 * MetroLoop (Metrolist fork), GPL-3.0.
 * T153: which typeface Mural and Slate set their titles and their text in, with the app's font setting on System and not.
 */

package com.metrolist.shared.ui.metroloop.home

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontListFontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.platform.Font
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.sp
import androidx.compose.ui.use
import com.metrolist.shared.settings.FontOption
import com.metrolist.shared.settings.HomeStyle
import com.metrolist.shared.settings.Settings
import com.russhwolf.settings.MapSettings
import java.io.File
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

private const val SAMPLE = "Dune Telegraph 1234"

class StyleTypeTest {
    private var previousSettings: Settings? = null

    @BeforeTest
    fun freshSettings() {
        previousSettings = Settings.sharedOverrideForTest()
        Settings.replaceSharedForTest(Settings(MapSettings()))
    }

    @AfterTest
    fun restoreSettings() = Settings.replaceSharedForTest(previousSettings)

    private fun file(
        name: String,
        weight: FontWeight,
    ) = FontFamily(Font("style-type-$name", File("src/commonMain/composeResources/font/$name.ttf").readBytes(), weight))

    /** What the app is told to use, and how wide [SAMPLE] is in it and in the font file it should come from. */
    private class Seen(
        val family: FontFamily,
        val width: Int,
        val expected: Int,
    )

    private fun seen(
        style: HomeStyle?,
        weight: FontWeight,
        file: String,
        appFont: FontFamily = FontFamily.Monospace,
    ): Seen {
        lateinit var seen: Seen
        ImageComposeScene(100, 100, Density(1f)) {
            MaterialTheme(typography = Typography(fontFamily = appFont)) {
                val measurer = rememberTextMeasurer()

                fun width(family: FontFamily): Int {
                    val style = TextStyle(fontFamily = family, fontWeight = weight, fontSize = 100.sp)
                    return measurer.measure(SAMPLE, style, softWrap = false).size.width
                }
                val family = if (style == null) homeFontFamily() else homeTitleFamily(style)
                seen = Seen(family, width(family), width(file(file, weight)))
            }
        }.use { scene -> repeat(5) { scene.render(it * 16_000_000L) } }
        return seen
    }

    private fun weights(family: FontFamily) = (family as FontListFontFamily).fonts.map { it.weight }

    @Test
    fun titlesUseTheStylesOwnTypefaceWhateverTheFontSetting() {
        for (font in listOf(FontOption.SYSTEM, FontOption.GOOGLE_SANS)) {
            Settings.shared.appFont = font
            val heading = seen(HomeStyle.HOME_A, FontWeight.ExtraBold, "geologica_extrabold")
            val page = seen(HomeStyle.HOME_A, FontWeight.Black, "geologica_black")
            val slate = seen(HomeStyle.HOME_B, FontWeight.Bold, "rubik_bold")
            val names = seen(HomeStyle.HOME_B, FontWeight.Medium, "rubik_medium")
            for (title in listOf(heading, page, slate, names)) assertEquals(title.expected, title.width, "$font")
            assertEquals(styleType(HomeStyle.HOME_A).titleWeights, weights(heading.family))
            assertEquals(styleType(HomeStyle.HOME_B).titleWeights, weights(slate.family))
        }
    }

    @Test
    fun textIsInterUntilAFontIsPicked() {
        val inter = seen(null, FontWeight.Medium, "inter_medium")
        assertEquals(inter.expected, inter.width)
        // The classic Home has no title typeface of its own.
        val classic = seen(HomeStyle.METROLIST, FontWeight.Black, "inter_black")
        assertEquals(classic.expected, classic.width)

        Settings.shared.appFont = FontOption.GOOGLE_SANS
        assertEquals(FontFamily.Monospace, seen(null, FontWeight.Medium, "inter_medium").family)
    }

    @Test
    fun aTitleIsLargeAndInMuralAlsoHeavy() {
        val mural = styleType(HomeStyle.HOME_A)
        assertTrue(mural.isTitle(22f, FontWeight.ExtraBold))
        assertFalse(mural.isTitle(20f, FontWeight.ExtraBold))
        assertFalse(mural.isTitle(104f, FontWeight.Normal), "the giant light words stay Inter")
        assertFalse(mural.isTitle(28f, FontWeight.Medium), "the poster's artist stays Inter")
        val slate = styleType(HomeStyle.HOME_B)
        assertTrue(slate.isTitle(24f, FontWeight.Medium))
        assertFalse(slate.isTitle(20f, FontWeight.Bold))
        assertFalse(styleType(HomeStyle.METROLIST).isTitle(66f, FontWeight.Black))
        assertEquals(-0.05f, homeTitleSpacing(HomeStyle.HOME_A, -0.06f), 0.0001f)
        assertEquals(-0.05f, homeTitleSpacing(HomeStyle.HOME_B, -0.05f), 0.0001f)
    }
}
