/*
 * MetroLoop (Metrolist fork), GPL-3.0.
 * T153: the big heading of Metrolist's own pages (History, Statistics, an album, an artist) in Mural's and Slate's title
 * typeface, weight and spacing. Null or unchanged where the app wears no look: the classic Home, TV and the crash screens.
 */

package com.metrolist.shared.ui.metroloop.home

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import com.metrolist.shared.ui.settings.settingsLookFor
import com.metrolist.shared.ui.settings.settingsLookMetrics
import com.metrolist.shared.ui.settings.settingsLookStyle
import com.metrolist.shared.ui.settings.settingsPageTitleStyle

/** The sides of Metrolist's own pages, so the heading lines up with the rows under it. */
private val PageSide = 16.dp

/** A page heading in the look's title type; its size and line height stay the page's own. */
@Composable
fun TextStyle.inPageTitleFont(): TextStyle {
    val look = settingsLookFor(LocalHomeLook.current) ?: return this
    val metrics = settingsLookMetrics(settingsLookStyle(look))
    return copy(
        fontFamily = homeTitleFamily(look.style),
        fontWeight = metrics.titleWeight,
        letterSpacing = homeTitleSpacing(look.style, metrics.titleLetterSpacing.value).em,
    )
}

/** A large section heading (or big number) of such a page in the look's title type, at the page's own size. */
@Composable
fun TextStyle.inSectionTitleFont(): TextStyle {
    val look = settingsLookFor(LocalHomeLook.current) ?: return this
    val metrics = settingsLookMetrics(settingsLookStyle(look))
    return copy(
        fontFamily = homeTitleFamily(look.style),
        fontWeight = metrics.headingWeight,
        letterSpacing = homeTitleSpacing(look.style, metrics.headingLetterSpacing.value).em,
    )
}

/**
 * The large heading of a collapsing bar and its distance from the edge, as big as Settings' and Library's; null keeps the
 * classic one.
 */
@Composable
fun collapsingPageTitle(): Pair<TextStyle, Dp>? {
    settingsPageTitleStyle()?.let { return it }
    val look = settingsLookFor(LocalHomeLook.current) ?: return null
    val size = settingsLookMetrics(settingsLookStyle(look)).titleSize
    return MaterialTheme.typography.displaySmall
        .inPageTitleFont()
        .copy(fontSize = size, lineHeight = 1.15.em) to PageSide
}
