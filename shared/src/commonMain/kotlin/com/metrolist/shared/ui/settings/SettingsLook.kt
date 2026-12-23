/*
 * MetroLoop (Metrolist fork), GPL-3.0.
 * T124: Settings drawn with Mural's and Slate's own pieces (owner, round 1: Mural rows on the page, Slate one sheet per
 * group). T133: tablets and sideways phones too, in one pane or two. The classic look, desk mode, TV and desktop have no look
 * here and keep every value they had.
 */

package com.metrolist.shared.ui.settings

import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import com.metrolist.shared.settings.HomeStyle
import com.metrolist.shared.ui.metroloop.home.HomeLook

/** Which look Settings is drawn in. */
enum class SettingsLookStyle { CLASSIC, MURAL, SLATE }

/** The look of the style on screen, or null when Settings keeps the classic look. Only Settings provides it. */
val LocalSettingsLook = compositionLocalOf<HomeLook?> { null }

/** // MetroLoop: T124 Mural or Slate wherever the app wears their look, in one pane and (T133) in two. */
fun settingsLookFor(look: HomeLook?): HomeLook? = look?.takeIf { settingsLookStyle(it) != SettingsLookStyle.CLASSIC }

fun settingsLookStyle(look: HomeLook?): SettingsLookStyle =
    when (look?.style) {
        HomeStyle.HOME_A -> SettingsLookStyle.MURAL
        HomeStyle.HOME_B -> SettingsLookStyle.SLATE
        else -> SettingsLookStyle.CLASSIC
    }

/** Every size Settings draws with. The classic values are the ones Settings had before T124. */
data class SettingsLookMetrics(
    /** A group's distance from the screen's edge. */
    val groupSide: Dp,
    /** A row's content distance from its group's edge. */
    val rowSide: Dp,
    val rowVertical: Dp,
    val rowMinHeight: Dp,
    /** Room between two rows of one group. */
    val rowGap: Dp,
    /** Room above every group heading but the first. */
    val groupGap: Dp,
    /** A row's corners (Mural: the pressed pill; Slate: the sheet's). */
    val corner: Dp,
    /** The line between two rows on Slate's sheet; zero for none. */
    val separator: Dp,
    /** The circle behind a page's icon in Mural; zero for none. */
    val iconCircle: Dp,
    val headingSize: TextUnit,
    val headingWeight: FontWeight,
    val headingLetterSpacing: TextUnit,
    val headingSide: Dp,
    /** The big page title: largest size, weight and spacing; it shrinks to fit one line. Unspecified keeps the classic title. */
    val titleSize: TextUnit,
    val titleWeight: FontWeight,
    val titleLetterSpacing: TextUnit,
    val titleSide: Dp,
    val rowTitleSize: TextUnit,
    val rowTitleWeight: FontWeight,
    val rowTextSize: TextUnit,
    val searchHeight: Dp,
    /** Null is fully round. */
    val searchCorner: Dp?,
    /** Choice menus and dialogs. */
    val popupCorner: Dp,
    val switchWidth: Dp,
    val switchHeight: Dp,
    /** Null is fully round. */
    val switchCorner: Dp?,
)

private val Classic =
    SettingsLookMetrics(
        groupSide = 16.dp,
        rowSide = 16.dp,
        rowVertical = 16.dp,
        rowMinHeight = 72.dp,
        rowGap = 4.dp,
        groupGap = 24.dp,
        corner = 20.dp,
        separator = 0.dp,
        iconCircle = 0.dp,
        headingSize = TextUnit.Unspecified,
        headingWeight = FontWeight.Medium,
        headingLetterSpacing = TextUnit.Unspecified,
        headingSide = 16.dp,
        titleSize = TextUnit.Unspecified,
        titleWeight = FontWeight.Normal,
        titleLetterSpacing = TextUnit.Unspecified,
        titleSide = 16.dp,
        rowTitleSize = TextUnit.Unspecified,
        rowTitleWeight = FontWeight.Normal,
        rowTextSize = TextUnit.Unspecified,
        searchHeight = 56.dp,
        searchCorner = null,
        popupCorner = 28.dp,
        switchWidth = 52.dp,
        switchHeight = 32.dp,
        switchCorner = null,
    )

// Mural: rows straight on the page, text 20 from the edge (8 to the pressed pill, 12 inside it), song rows' 66 height,
// headings ExtraBold 22, Library's Black 60 title, cards' 32 corners.
private val Mural =
    Classic.copy(
        groupSide = 8.dp,
        rowSide = 12.dp,
        rowVertical = 10.dp,
        rowMinHeight = 66.dp,
        rowGap = 0.dp,
        groupGap = 30.dp,
        corner = 32.dp,
        iconCircle = 44.dp,
        headingSize = 22.sp,
        headingWeight = FontWeight.ExtraBold,
        headingLetterSpacing = (-0.02).em,
        headingSide = 20.dp,
        titleSize = 60.sp,
        titleWeight = FontWeight.Black,
        titleLetterSpacing = (-0.06).em,
        titleSide = 20.dp,
        rowTitleSize = 16.sp,
        rowTitleWeight = FontWeight.Bold,
        rowTextSize = 13.sp,
        searchHeight = 52.dp,
        popupCorner = 32.dp,
    )

// Slate: one white sheet per group, 12 from the edge with rows 16 inside (Library's sheet), a 1 line between rows
// (It's been a while), corners 2, headings Bold 24 on the wall, Library's Bold 54 title, square switches.
private val Slate =
    Classic.copy(
        groupSide = 12.dp,
        rowSide = 16.dp,
        rowVertical = 14.dp,
        rowMinHeight = 72.dp,
        rowGap = 0.dp,
        groupGap = 30.dp,
        corner = 2.dp,
        separator = 1.dp,
        headingSize = 24.sp,
        headingWeight = FontWeight.Bold,
        headingLetterSpacing = (-0.02).em,
        headingSide = 24.dp,
        titleSize = 54.sp,
        titleWeight = FontWeight.Bold,
        titleLetterSpacing = (-0.05).em,
        titleSide = 28.dp,
        rowTitleSize = 16.sp,
        rowTitleWeight = FontWeight.Bold,
        rowTextSize = 13.sp,
        searchHeight = 52.dp,
        searchCorner = 2.dp,
        popupCorner = 2.dp,
        switchHeight = 28.dp,
        switchCorner = 2.dp,
    )

fun settingsLookMetrics(style: SettingsLookStyle): SettingsLookMetrics =
    when (style) {
        SettingsLookStyle.CLASSIC -> Classic
        SettingsLookStyle.MURAL -> Mural
        SettingsLookStyle.SLATE -> Slate
    }

/** Where a switch's thumb sits, from the track's start: [inset] from the side it rests on. */
fun settingsSwitchThumbOffset(
    checked: Boolean,
    trackWidth: Dp,
    thumbWidth: Dp,
    inset: Dp,
): Dp = if (checked) trackWidth - thumbWidth - inset else inset

/** How far along its track a slider's value sits, from 0 to 1. */
fun settingsSliderFraction(
    value: Float,
    range: ClosedFloatingPointRange<Float>,
): Float {
    val span = range.endInclusive - range.start
    if (span <= 0f) return 0f
    return ((value - range.start) / span).coerceIn(0f, 1f)
}
