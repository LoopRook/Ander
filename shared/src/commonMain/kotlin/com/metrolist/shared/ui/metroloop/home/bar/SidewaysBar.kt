/*
 * MetroLoop (Metrolist fork), GPL-3.0.
 * T138: what stands around Mural's and Slate's sideways pages: the side rail with the Podcasts/Music button on it, and the
 * mini player's panel along the bottom, which gives its right half to the search field on the Search page.
 */

@file:Suppress("FunctionName")

package com.metrolist.shared.ui.metroloop.home.bar

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.layout
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.offset
import androidx.compose.ui.unit.sp
import com.metrolist.shared.settings.HomeBarMaterial
import com.metrolist.shared.settings.HomeBarShape
import com.metrolist.shared.settings.HomeStyle
import com.metrolist.shared.ui.metroloop.home.HomeLook
import com.metrolist.shared.ui.metroloop.home.SIDEWAYS_BAR_BOTTOM
import com.metrolist.shared.ui.metroloop.home.SIDEWAYS_BAR_SIDE
import com.metrolist.shared.ui.metroloop.home.SIDEWAYS_RAIL_WIDTH
import com.metrolist.shared.ui.metroloop.home.homeFontFamily
import com.metrolist.shared.ui.metroloop.home.readableInk
import com.metrolist.shared.ui.navigation.AdaptiveNavigationItem
import com.metrolist.shared.ui.theme.contrastRatio

/** The gap between the mini player and the search field beside it. */
private const val HALVES_GAP = 16f

/** Below this much of the search field it is not there for taps. */
private const val SEARCH_TAPS_FROM = 0.5f

/** The least a selected tab's fill stands out from the wall. */
private const val PILL_CONTRAST = 1.5

/** Where the search field starts in a bottom row [widthDp] wide: its right half. */
fun sidewaysSearchStart(widthDp: Float): Float = widthDp / 2f + HALVES_GAP / 2f

/** What the search field takes from the mini player's end when [shown] is 1: the player then ends a gap before the field. */
fun sidewaysPlayerEnd(
    widthDp: Float,
    shown: Float,
): Float = (widthDp - sidewaysSearchStart(widthDp) + HALVES_GAP - SIDEWAYS_BAR_SIDE).coerceAtLeast(0f) * shown.coerceIn(0f, 1f)

/** Puts the mini player, and the panel under it, beside the rail and left of the search field. Both are read in layout only. */
fun Modifier.sidewaysPlayerPlace(
    start: () -> Dp,
    searchShown: () -> Float,
): Modifier =
    layout { measurable, constraints ->
        val startPx = start().roundToPx()
        val room = (constraints.maxWidth - startPx).coerceAtLeast(0)
        val endPx = sidewaysPlayerEnd(room.toDp().value, searchShown()).dp.roundToPx()
        val child = measurable.measure(constraints.offset(horizontal = -(startPx + endPx)))
        layout(child.width + startPx + endPx, child.height) { child.placeRelative(startPx, 0) }
    }

/** The side rail. [sideButton] stands before the last tab, as in the bottom bar, and null leaves it out. */
@Composable
fun <T> SidewaysRail(
    look: HomeLook,
    items: List<AdaptiveNavigationItem<T>>,
    selectedKey: T?,
    onSelect: (T) -> Unit,
    itemModifier: @Composable (T) -> Modifier,
    sideButton: HomeBarSideButton?,
    modifier: Modifier = Modifier,
) {
    val slate = look.style == HomeStyle.HOME_B
    val pill = if (slate && contrastRatio(look.panelDark, look.background) >= PILL_CONTRAST) look.panelDark else look.ink
    val onPill = readableInk(pill, RailInkDark, RailInkLight)
    BoxWithConstraints(
        modifier
            .width(SIDEWAYS_RAIL_WIDTH.dp)
            .fillMaxHeight()
            .windowInsetsPadding(WindowInsets.systemBars.only(WindowInsetsSides.Vertical)),
    ) {
        // Centered, and scrolled where a low window or large text leaves too little room.
        Column(
            Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .heightIn(min = maxHeight)
                .selectableGroup(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterVertically),
        ) {
            items.forEachIndexed { index, item ->
                if (sideButton != null && index == items.size - 1) {
                    RailItem(
                        icon = sideButton.icon,
                        label = sideButton.label,
                        selected = false,
                        look = look,
                        pill = pill,
                        onPill = onPill,
                        modifier =
                            Modifier
                                .semantics(mergeDescendants = true) { contentDescription = sideButton.description }
                                .clickable(
                                    role = Role.Button,
                                    interactionSource = remember { MutableInteractionSource() },
                                    indication = ripple(bounded = false, color = look.ink),
                                    onClick = sideButton.onClick,
                                ),
                        // The button's description already says the name.
                        labelModifier = Modifier.clearAndSetSemantics {},
                    )
                }
                val selected = item.key == selectedKey
                RailItem(
                    icon = if (selected) item.selectedIcon else item.icon,
                    label = item.label,
                    selected = selected,
                    look = look,
                    pill = pill,
                    onPill = onPill,
                    modifier =
                        itemModifier(item.key).selectable(
                            selected = selected,
                            onClick = { onSelect(item.key) },
                            role = Role.Tab,
                            interactionSource = remember(item.key) { MutableInteractionSource() },
                            indication = ripple(bounded = false, color = look.ink),
                        ),
                )
            }
        }
    }
}

@Composable
private fun RailItem(
    icon: ImageVector,
    label: String,
    selected: Boolean,
    look: HomeLook,
    pill: Color,
    onPill: Color,
    modifier: Modifier,
    labelModifier: Modifier = Modifier,
) {
    val corner = if (look.style == HomeStyle.HOME_B) HomeBarSlateCornerRadius else 16.dp
    Column(
        modifier.fillMaxWidth().heightIn(min = 56.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Box(
            Modifier
                .size(56.dp, 32.dp)
                .then(if (selected) Modifier.background(pill, RoundedCornerShape(corner)) else Modifier),
            contentAlignment = Alignment.Center,
        ) {
            Icon(icon, contentDescription = null, tint = if (selected) onPill else look.ink, modifier = Modifier.size(24.dp))
        }
        Spacer(Modifier.height(4.dp))
        Text(
            label,
            labelModifier.padding(horizontal = 4.dp),
            color = look.ink,
            fontSize = 12.sp,
            lineHeight = 16.sp,
            fontFamily = homeFontFamily(),
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center,
        )
    }
}

/**
 * The bottom row beside the rail: the mini player's panel in the bar's own material, and [search] in its right half while the
 * page has one. The player itself is the app's sheet, placed by the same [sidewaysPlayerPlace]. [start] is the rail's width.
 */
@Composable
fun BoxScope.SidewaysBar(
    look: HomeLook,
    material: HomeBarMaterial,
    paint: HomeBarPaint,
    coverUrl: String?,
    hasMusic: Boolean,
    miniPlayerHeight: Dp,
    systemBottom: Dp,
    sheetValue: () -> Dp,
    sheetProgress: () -> Float,
    backdrop: LiveBackdrop?,
    progress: HomeBarProgress?,
    search: HomeBarSearch?,
    searchShown: () -> Float,
    start: () -> Dp,
    modifier: Modifier = Modifier,
) {
    // The bar floats a little lower here than upright; told so, it draws the same panel around the sheet.
    val lower = HomeBarFloatingBottomMargin - SIDEWAYS_BAR_BOTTOM.dp
    HomeBar<Unit>(
        look = look,
        shape = HomeBarShape.FLOATING,
        material = material,
        paint = paint,
        coverUrl = coverUrl,
        hasMusic = hasMusic,
        miniPlayerHeight = miniPlayerHeight,
        tabsHeight = 0.dp,
        tabsShown = { 0f },
        systemBottom = systemBottom,
        sheetValue = { sheetValue() + lower },
        sheetProgress = sheetProgress,
        items = emptyList(),
        selectedKey = null,
        onSelect = {},
        itemModifier = { Modifier },
        backdrop = backdrop,
        progress = progress,
        side = SIDEWAYS_BAR_SIDE.dp,
        // The page has no wall of its own to blur; down here the wall has settled into its floor.
        pageColor = look.floor,
        modifier =
            modifier
                .align(Alignment.BottomCenter)
                .sidewaysPlayerPlace(start, searchShown)
                .offset(y = lower),
    )
    val latestShown = rememberUpdatedState(searchShown)
    val visible by remember { derivedStateOf { latestShown.value() > 0f } }
    val taps by remember { derivedStateOf { latestShown.value() >= SEARCH_TAPS_FROM } }
    var last by remember { mutableStateOf(search) }
    SideEffect {
        if (search != null) {
            last = search
        } else if (!visible) {
            last = null
        }
    }
    val row = search ?: last
    if (!visible || row == null) return
    Box(
        modifier
            .align(Alignment.BottomCenter)
            .fillMaxWidth()
            .padding(bottom = systemBottom + SIDEWAYS_BAR_BOTTOM.dp)
            .layout { measurable, constraints ->
                val startPx = start().roundToPx()
                val room = (constraints.maxWidth - startPx).coerceAtLeast(0)
                val fieldPx = startPx + sidewaysSearchStart(room.toDp().value).dp.roundToPx()
                val width = (constraints.maxWidth - fieldPx - SIDEWAYS_BAR_SIDE.dp.roundToPx()).coerceAtLeast(0)
                val child = measurable.measure(constraints.copy(minWidth = width, maxWidth = width))
                layout(constraints.maxWidth, child.height) { child.placeRelative(fieldPx, 0) }
            }.graphicsLayer { alpha = searchShown().coerceIn(0f, 1f) * homeBarAlphaForProgress(sheetProgress()) { 1f - it } }
            .heightIn(min = miniPlayerHeight),
        contentAlignment = Alignment.Center,
    ) {
        SidewaysSearchRow(row, look, enabled = search != null && taps)
    }
}

private val RailInkDark = Color(0xFF141416)
private val RailInkLight = Color(0xFFF5F5F3)
