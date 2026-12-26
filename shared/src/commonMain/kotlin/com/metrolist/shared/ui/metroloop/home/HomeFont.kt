/*
 * MetroLoop (Metrolist fork), GPL-3.0.
 * T39, T153: the single place that names the typefaces of Mural and Slate. Titles use the style's own title typeface
 * ([homeTitleFamily]: Geologica in Mural, Rubik in Slate); all other text uses [homeFontFamily], which is Inter until the
 * user picks a font in the app's own font setting. Replacing a font means editing this file and the font files.
 */

package com.metrolist.shared.ui.metroloop.home

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import com.metrolist.shared.generated.resources.Res
import com.metrolist.shared.generated.resources.geologica_black
import com.metrolist.shared.generated.resources.geologica_extrabold
import com.metrolist.shared.generated.resources.inter_black
import com.metrolist.shared.generated.resources.inter_bold
import com.metrolist.shared.generated.resources.inter_extrabold
import com.metrolist.shared.generated.resources.inter_medium
import com.metrolist.shared.generated.resources.inter_regular
import com.metrolist.shared.generated.resources.inter_semibold
import com.metrolist.shared.generated.resources.rubik_bold
import com.metrolist.shared.generated.resources.rubik_medium
import com.metrolist.shared.generated.resources.rubik_regular
import com.metrolist.shared.settings.FontOption
import com.metrolist.shared.settings.HomeStyle
import com.metrolist.shared.settings.Settings
import org.jetbrains.compose.resources.Font

private const val SYSTEM_FONT_ID = "SYSTEM"

/** The typeface a style sets its titles in. */
enum class TitleFont { GEOLOGICA, RUBIK, TEXT }

/** How a style sets its titles: page titles, titles on pictures, section headings and, in Slate, big numbers. */
data class StyleType(
    val titleFont: TitleFont,
    /** The weights the title files provide; another weight takes the nearest of them. */
    val titleWeights: List<FontWeight>,
    /** The lightest text that counts as a title. */
    val titleFromWeight: FontWeight,
    /** Letter spacings were drawn for Inter; a title's is this share of the drawn one. */
    val titleSpacingShare: Float,
)

/** The smallest text, in design units, that counts as a title in either style. */
const val TITLE_FROM_SIZE = 21f

private val MuralType =
    StyleType(TitleFont.GEOLOGICA, listOf(FontWeight.ExtraBold, FontWeight.Black), FontWeight.Bold, titleSpacingShare = 5f / 6f)
private val SlateType =
    StyleType(TitleFont.RUBIK, listOf(FontWeight.Normal, FontWeight.Medium, FontWeight.Bold), FontWeight.Normal, titleSpacingShare = 1f)
private val ClassicType = StyleType(TitleFont.TEXT, emptyList(), FontWeight.Normal, titleSpacingShare = 1f)

fun styleType(style: HomeStyle): StyleType =
    when (style) {
        HomeStyle.HOME_A -> MuralType
        HomeStyle.HOME_B -> SlateType
        HomeStyle.METROLIST -> ClassicType
    }

/**
 * Whether text of [design] units and [weight] is a title, for parts that draw both. Text that shrinks to fit goes by the size
 * it was drawn at, so it never changes typeface on the way down.
 */
fun StyleType.isTitle(
    design: Float,
    weight: FontWeight,
): Boolean = titleFont != TitleFont.TEXT && design >= TITLE_FROM_SIZE && weight >= titleFromWeight

/** The letter spacing (em) of a title whose spacing was drawn as [drawnEm]. */
fun homeTitleSpacing(
    style: HomeStyle,
    drawnEm: Float,
): Float = drawnEm * styleType(style).titleSpacingShare

/** The typeface of [style]'s titles. The app's font setting does not change it. */
@Composable
fun homeTitleFamily(style: HomeStyle): FontFamily =
    when (styleType(style).titleFont) {
        TitleFont.GEOLOGICA -> geologicaFamily()
        TitleFont.RUBIK -> rubikFamily()
        TitleFont.TEXT -> homeFontFamily()
    }

@Composable
private fun geologicaFamily(): FontFamily {
    val extraBold = Font(Res.font.geologica_extrabold, FontWeight.ExtraBold)
    val black = Font(Res.font.geologica_black, FontWeight.Black)
    return remember(extraBold, black) { FontFamily(extraBold, black) }
}

@Composable
private fun rubikFamily(): FontFamily {
    val regular = Font(Res.font.rubik_regular, FontWeight.Normal)
    val medium = Font(Res.font.rubik_medium, FontWeight.Medium)
    val bold = Font(Res.font.rubik_bold, FontWeight.Bold)
    return remember(regular, medium, bold) { FontFamily(regular, medium, bold) }
}

/** The typeface of everything that is not a title: the font picked in the app's font setting, or Inter while that is System. */
@Composable
fun homeFontFamily(): FontFamily {
    val inter = interFamily()
    val settings = Settings.shared
    val picked = appUsesCustomFont(settings.appFont, settings.androidActiveFontId, settings.androidCustomFontFile)
    return if (picked) MaterialTheme.typography.bodyLarge.fontFamily ?: inter else inter
}

@Composable
private fun interFamily(): FontFamily {
    val regular = Font(Res.font.inter_regular, FontWeight.Normal)
    val medium = Font(Res.font.inter_medium, FontWeight.Medium)
    val semiBold = Font(Res.font.inter_semibold, FontWeight.SemiBold)
    val bold = Font(Res.font.inter_bold, FontWeight.Bold)
    val extraBold = Font(Res.font.inter_extrabold, FontWeight.ExtraBold)
    val black = Font(Res.font.inter_black, FontWeight.Black)
    return remember(regular, medium, semiBold, bold, extraBold, black) {
        FontFamily(regular, medium, semiBold, bold, extraBold, black)
    }
}

/**
 * True when the user picked a font other than System in the app's own font setting, in which case that font wins over
 * [homeFontFamily].
 */
fun appUsesCustomFont(
    appFont: FontOption,
    androidActiveFontId: String,
    androidCustomFontFile: String,
): Boolean {
    if (androidActiveFontId.isNotEmpty()) return androidActiveFontId != SYSTEM_FONT_ID
    return appFont != FontOption.SYSTEM || androidCustomFontFile.isNotBlank()
}
