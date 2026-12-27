/*
 * MetroLoop (Metrolist fork), GPL-3.0.
 * T153: the big heading of Metrolist's own pages wears the look's title type, and stays as it was where no look is worn.
 */

package com.metrolist.shared.ui.metroloop.home

import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontListFontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import androidx.compose.ui.use
import com.metrolist.shared.settings.HomeStyle
import com.metrolist.shared.settings.Settings
import com.metrolist.shared.ui.components.CollapsingTopAppBar
import com.metrolist.shared.ui.settings.ProvideSettingsLook
import com.metrolist.shared.ui.settings.settingsPageTitleStyle
import com.russhwolf.settings.MapSettings
import org.jetbrains.skia.Bitmap
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals
import kotlin.test.assertNull

@OptIn(ExperimentalMaterial3Api::class)
class PageTitleTest {
    private var previousSettings: Settings? = null

    @BeforeTest
    fun freshSettings() {
        previousSettings = Settings.sharedOverrideForTest()
        Settings.replaceSharedForTest(Settings(MapSettings()))
    }

    @AfterTest
    fun restoreSettings() = Settings.replaceSharedForTest(previousSettings)

    private fun look(style: HomeStyle) = if (style == HomeStyle.METROLIST) null else resolveHomeLook(HomeLookInput(style))

    private fun draw(
        style: HomeStyle,
        content: @Composable () -> Unit,
    ): List<Byte> =
        ImageComposeScene(500, 260, Density(1f)) {
            MaterialTheme { HomeLookTheme(look(style), content = content) }
        }.use { scene ->
            repeat(5) { scene.render(it * 16_000_000L) }
            Bitmap.makeFromImage(scene.render(100_000_000L)).readPixels()!!.toList()
        }

    private fun <T> read(
        style: HomeStyle,
        value: @Composable () -> T,
    ): T {
        val seen = mutableListOf<T>()
        draw(style) { seen += value() }
        return seen.last()
    }

    private fun weights(style: TextStyle) = (style.fontFamily as FontListFontFamily).fonts.map { it.weight }

    @Test
    fun aPageHeadingWearsTheLooksTitleTypeAndKeepsItsSize() {
        val own = TextStyle(fontSize = 28.sp, lineHeight = 36.sp, fontWeight = FontWeight.Normal)
        val mural = read(HomeStyle.HOME_A) { own.inPageTitleFont() }
        assertEquals(styleType(HomeStyle.HOME_A).titleWeights, weights(mural))
        assertEquals(FontWeight.Black, mural.fontWeight)
        assertEquals(-0.05f, mural.letterSpacing.value, 0.0001f)
        val slate = read(HomeStyle.HOME_B) { own.inPageTitleFont() }
        assertEquals(styleType(HomeStyle.HOME_B).titleWeights, weights(slate))
        assertEquals(FontWeight.Bold, slate.fontWeight)
        for (style in listOf(mural, slate)) {
            assertEquals(28.sp, style.fontSize)
            assertEquals(36.sp, style.lineHeight)
        }
        assertEquals(own, read(HomeStyle.METROLIST) { own.inPageTitleFont() })
    }

    @Test
    fun aSectionHeadingIsLighterThanThePageHeadingInMural() {
        val own = TextStyle(fontSize = 28.sp, fontWeight = FontWeight.Normal)
        val mural = read(HomeStyle.HOME_A) { own.inSectionTitleFont() }
        assertEquals(styleType(HomeStyle.HOME_A).titleWeights, weights(mural))
        assertEquals(FontWeight.ExtraBold, mural.fontWeight)
        val slate = read(HomeStyle.HOME_B) { own.inSectionTitleFont() }
        assertEquals(styleType(HomeStyle.HOME_B).titleWeights, weights(slate))
        assertEquals(FontWeight.Bold, slate.fontWeight)
        assertEquals(28.sp, slate.fontSize)
        assertEquals(own, read(HomeStyle.METROLIST) { own.inSectionTitleFont() })
    }

    @Test
    fun aCollapsingHeadingIsAsLargeAsSettingsOwn() {
        assertNull(read(HomeStyle.METROLIST) { collapsingPageTitle() })
        for (style in listOf(HomeStyle.HOME_A, HomeStyle.HOME_B)) {
            val (title, side) = read(style) { collapsingPageTitle() }!!
            var settings: TextStyle? = null
            var inSettings: TextStyle? = null
            draw(style) {
                ProvideSettingsLook {
                    settings = settingsPageTitleStyle()?.first
                    inSettings = collapsingPageTitle()?.first
                }
            }
            assertEquals(settings, title, "$style")
            assertEquals(settings, inSettings, "$style")
            assertEquals(1.15.em, title.lineHeight)
            assertEquals(16.dp, side)
        }
    }

    @Test
    fun aPageThatNamesNoStyleGetsTheLooksHeading() {
        for (style in HomeStyle.entries) {
            val plain = draw(style) { CollapsingTopAppBar("Listening history", scrollBehavior = null) }
            val classic =
                draw(style) {
                    CollapsingTopAppBar("Listening history", scrollBehavior = null, expandedTitleStyle = null, titleInset = 16.dp)
                }
            if (style == HomeStyle.METROLIST) assertEquals(classic, plain) else assertNotEquals(classic, plain, "$style")
        }
    }
}
