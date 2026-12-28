/*
 * MetroLoop (Metrolist fork), GPL-3.0.
 * T40: pure layout sizes and bottom insets for the unified home bottom bar.
 */

package com.metrolist.shared.ui.metroloop.home.bar

import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.metrolist.shared.settings.HomeBarShape
import com.metrolist.shared.settings.HomeStyle

/** Side margin of Slate's floating bar (12 dp), lining up with its sheets; Mural's is [HomeBarMuralSideMargin]. See [homeBarSide]. */
val HomeBarFloatingHorizontalMargin: Dp = 12.dp

/** T119: Mural's floating bar stands this far in from the screen's edge, a step inside its cards' 12 dp. */
val HomeBarMuralSideMargin: Dp = 20.dp

/** How far the bar, and the mini player in it, stands from the screen's sides. Slate's lines up with its sheets and cards. */
fun homeBarSide(
    style: HomeStyle,
    shape: HomeBarShape,
): Dp =
    when {
        shape == HomeBarShape.EDGE -> 0.dp
        style == HomeStyle.HOME_B -> HomeBarFloatingHorizontalMargin
        else -> HomeBarMuralSideMargin
    }

/** Gap between the floating home bar and the system bottom area, matching `.bar0.float` (14 dp). */
val HomeBarFloatingBottomMargin: Dp = 14.dp

/** Corner radius of the floating home bar, matching `.bar0.float` (30 dp). */
val HomeBarFloatingCornerRadius: Dp = 30.dp

/** Top corner radius of the edge-to-edge home bar, matching `.bar0.edge` (26 dp). */
val HomeBarEdgeTopCornerRadius: Dp = 26.dp

/** Corner radius of Slate's bar, as on all its panels. */
val HomeBarSlateCornerRadius: Dp = 2.dp

/** The corner of the bar, and of the mini player in it: Slate's are square whatever the bar's shape. */
fun homeBarCorner(
    style: HomeStyle,
    shape: HomeBarShape,
): Dp =
    when {
        style == HomeStyle.HOME_B -> HomeBarSlateCornerRadius
        shape == HomeBarShape.EDGE -> HomeBarEdgeTopCornerRadius
        else -> HomeBarFloatingCornerRadius
    }

/** Standard height of the tabs strip, matching `.bar0 .nav` (74 dp). */
val HomeBarTabsHeight: Dp = 74.dp

/** Height of the tabs strip with icons only: a 48 dp touch target and 6 dp under it. */
val HomeBarIconTabsHeight: Dp = 54.dp

/** Side of the Home button the folded bar keeps at its start, also the smallest a touch target may be. */
val HomeBarHomeButtonSize: Dp = 48.dp

/** Progress at which the player sheet's fill is complete; the bar hides its material and may stop growing after it. */
const val HOME_BAR_SHEET_FILL_END = 0.08f

/** Extra material the bar grows into above the mini player while the sheet's fill ramps in. */
val HomeBarSheetCoverHeadroom: Dp = 96.dp

/**
 * Height of the tabs strip for the current font scale: stays at [HomeBarTabsHeight] up to large text sizes and grows
 * only when scaled typography needs extra vertical room. Without [names] there is no text to make room for.
 */
fun homeBarTabsHeight(
    density: Density,
    names: Boolean = true,
): Dp =
    with(density) {
        if (!names) return HomeBarIconTabsHeight
        maxOf(HomeBarTabsHeight, 4.dp + 25.dp + 2.dp + 15.sp.toDp() + 11.dp + 4.dp)
    }

/** Heights and insets of the unified bottom bar, measured from the bottom of the screen. */
data class HomeBarLayout(
    val barHeight: Dp,
    val miniPlayerBottom: Dp,
    val contentInset: Dp,
)

/**
 * Computes the height of the bottom bar, the bottom edge of the mini player room inside it, and the bottom inset page
 * content needs so its last row clears the bar. [tabsShown] is 1 when tabs are shown and 0 when folded. [homeButton]
 * says a Home button waits in the folded bar, so an empty bar still has its 48 dp instead of nothing. [search] is the
 * room of the search row as it is drawn now; it stands on top, so the mini player stays where it is.
 */
fun homeBarLayout(
    shape: HomeBarShape,
    hasMusic: Boolean,
    miniPlayerHeight: Dp,
    tabsHeight: Dp,
    tabsShown: Float,
    systemBottom: Dp,
    homeButton: Boolean = false,
    search: Dp = 0.dp,
): HomeBarLayout {
    val safeSystem = systemBottom.coerceAtLeast(0.dp)
    val clampedTabsShown = tabsShown.coerceIn(0f, 1f)
    val visibleMini = if (hasMusic) miniPlayerHeight.coerceAtLeast(0.dp) else 0.dp
    val visibleTabs = tabsHeight.coerceAtLeast(0.dp) * clampedTabsShown
    // The Home button shares its row with the mini player, so only a bar without music grows to fit it.
    val homeRoom = if (visibleMini <= 0.dp && homeButton) HomeBarHomeButtonSize else 0.dp
    val contentHeight = visibleMini + maxOf(visibleTabs, homeRoom) + search.coerceAtLeast(0.dp)
    if (contentHeight <= 0.dp) {
        return HomeBarLayout(
            barHeight = 0.dp,
            miniPlayerBottom = safeSystem,
            contentInset = safeSystem,
        )
    }
    return when (shape) {
        HomeBarShape.FLOATING -> {
            val bottomGap = safeSystem + HomeBarFloatingBottomMargin
            HomeBarLayout(
                barHeight = contentHeight,
                miniPlayerBottom = bottomGap + visibleTabs,
                contentInset = bottomGap + contentHeight,
            )
        }

        HomeBarShape.EDGE -> {
            val barHeight = contentHeight + safeSystem
            HomeBarLayout(
                barHeight = barHeight,
                miniPlayerBottom = safeSystem + visibleTabs,
                contentInset = barHeight,
            )
        }
    }
}

/** Gap between the bottom of the bar and the bottom of the screen for [shape]. */
internal fun homeBarBottomGap(
    shape: HomeBarShape,
    systemBottom: Dp,
): Dp =
    when (shape) {
        HomeBarShape.FLOATING -> systemBottom.coerceAtLeast(0.dp) + HomeBarFloatingBottomMargin
        HomeBarShape.EDGE -> 0.dp
    }

/**
 * Height of the bar's material for an animated sheet [sheetValue]: the bar's top edge follows the sheet's top at every
 * frame while music is loaded, and never falls below the visible tabs strip. Without music the bar keeps its
 * [homeBarLayout] height. The [search] row stands above the player and is covered by it as the player opens, so the bar
 * only grows once the sheet rises past the row.
 */
fun homeBarHeightForSheet(
    shape: HomeBarShape,
    sheetValue: Dp,
    hasMusic: Boolean,
    miniPlayerHeight: Dp,
    tabsHeight: Dp,
    tabsShown: Float,
    systemBottom: Dp,
    homeButton: Boolean = false,
    search: Dp = 0.dp,
): Dp {
    val row = search.coerceAtLeast(0.dp)
    val layout =
        homeBarLayout(
            shape = shape,
            hasMusic = hasMusic,
            miniPlayerHeight = miniPlayerHeight,
            tabsHeight = tabsHeight,
            tabsShown = tabsShown,
            systemBottom = systemBottom,
            homeButton = homeButton,
        )
    val rest = layout.barHeight
    // MetroLoop: T155 a bar that is only the search row still stands clear of the system's own bar
    val under = if (rest <= 0.dp && row > 0.dp && shape == HomeBarShape.EDGE) systemBottom.coerceAtLeast(0.dp) else 0.dp
    if (!hasMusic) return rest + row + under
    val bottomGap = homeBarBottomGap(shape, systemBottom)
    val tabsRoom = (layout.miniPlayerBottom - bottomGap).coerceAtLeast(0.dp)
    val base = maxOf(tabsRoom, sheetValue - bottomGap)
    if (base <= rest) return base + row
    return maxOf(base.coerceAtMost(rest + HomeBarSheetCoverHeadroom), rest + row)
}

/**
 * How far above its own position the sheet is drawn while the tabs fold or unfold. The sheet jumps to its new resting
 * height at once, so this adds what the tabs still have to travel: [movingBound] is the resting height for the tabs as
 * they are drawn now. It fades out as the player opens or is swiped away, and is zero once the tabs are still.
 */
fun homeBarSheetOffset(
    movingBound: Dp,
    collapsedBound: Dp,
    sheetValue: Dp,
    sheetProgress: Float,
): Dp {
    if (collapsedBound <= 0.dp) return 0.dp
    val weight =
        if (sheetValue < collapsedBound) {
            (sheetValue / collapsedBound).coerceIn(0f, 1f)
        } else {
            1f - sheetProgress.coerceIn(0f, 1f)
        }
    return (movingBound - collapsedBound) * weight
}

/**
 * Alpha of the bar's material for a sheet [progress]. Fully opaque while the sheet's fill ramps in, then
 * [collapsedAlpha] of the progress after [HOME_BAR_SHEET_FILL_END], rescaled to 0..1.
 */
fun homeBarAlphaForProgress(
    progress: Float,
    collapsedAlpha: (Float) -> Float,
): Float {
    val clamped = progress.coerceIn(0f, 1f)
    if (clamped <= HOME_BAR_SHEET_FILL_END) return 1f
    val fade = (clamped - HOME_BAR_SHEET_FILL_END) / (1f - HOME_BAR_SHEET_FILL_END)
    return collapsedAlpha(fade).coerceIn(0f, 1f)
}
