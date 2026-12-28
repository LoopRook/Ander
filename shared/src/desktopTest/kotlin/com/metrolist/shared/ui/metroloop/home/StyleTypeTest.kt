/*
 * MetroLoop (Metrolist fork), GPL-3.0.
 * T153: which typeface Mural and Slate set their titles and their text in, with the app's font setting on System and not.
 */

package com.metrolist.shared.ui.metroloop.home

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontListFontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.platform.Font
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.use
import com.metrolist.shared.settings.FontOption
import com.metrolist.shared.settings.HomeStyle
import com.metrolist.shared.settings.Settings
import com.metrolist.shared.ui.LocalIsTv
import com.metrolist.shared.ui.metroloop.home.b.HomeBMissingCover
import com.metrolist.shared.ui.metroloop.layout.inStyleTitleFont
import com.russhwolf.settings.MapSettings
import org.jetbrains.skia.Bitmap
import java.io.File
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotEquals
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

    private fun playerTitle(
        style: HomeStyle,
        tv: Boolean = false,
    ): FontFamily? {
        Settings.shared.metroLoopHomeStyle = style
        var family: FontFamily? = null
        ImageComposeScene(100, 100, Density(1f)) {
            CompositionLocalProvider(LocalIsTv provides tv) {
                family = TextStyle(fontFamily = FontFamily.Monospace).inStyleTitleFont().fontFamily
            }
        }.use { scene -> repeat(5) { scene.render(it * 16_000_000L) } }
        return family
    }

    @Test
    fun theSongTitleIsATitleOnlyInSlateAndNotOnTv() {
        assertEquals(styleType(HomeStyle.HOME_B).titleWeights, weights(playerTitle(HomeStyle.HOME_B)!!))
        assertEquals(FontFamily.Monospace, playerTitle(HomeStyle.HOME_A))
        assertEquals(FontFamily.Monospace, playerTitle(HomeStyle.METROLIST))
        assertEquals(FontFamily.Monospace, playerTitle(HomeStyle.HOME_B, tv = true))
    }

    /** The missing-cover initial of a [style] Home, in the same colors for both styles, so only its typeface can differ. */
    private fun initial(
        style: HomeStyle,
        appFont: FontFamily,
    ): List<Byte> {
        val look = resolveHomeLook(HomeLookInput(HomeStyle.HOME_A))!!.copy(style = style)
        return ImageComposeScene(200, 200, Density(1f)) {
            MaterialTheme(typography = Typography(fontFamily = appFont)) {
                HomeBMissingCover("Quiet Engine Room", look, RectangleShape, 200.dp, Modifier.fillMaxSize())
            }
        }.use { scene ->
            repeat(5) { scene.render(it * 16_000_000L) }
            val bitmap = Bitmap.makeFromImage(scene.render(100_000_000L))
            bitmap.readPixels()!!.toList()
        }
    }

    @Test
    fun theMissingCoverInitialIsTextInMuralAndATitleInSlate() {
        val mural = initial(HomeStyle.HOME_A, FontFamily.Monospace)
        val slate = initial(HomeStyle.HOME_B, FontFamily.Monospace)
        assertTrue(mural.toSet().size > 4, "a letter is drawn")
        assertNotEquals(mural, slate, "Mural draws Inter, Slate Rubik")

        Settings.shared.appFont = FontOption.GOOGLE_SANS
        assertNotEquals(mural, initial(HomeStyle.HOME_A, FontFamily.Monospace), "Mural follows the picked font")
        assertEquals(slate, initial(HomeStyle.HOME_B, FontFamily.Monospace), "Slate stays Rubik")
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
