/*
 * MetroLoop (Metrolist fork), GPL-3.0.
 * T138: what stands around Mural's and Slate's sideways pages: the side rail with the Podcasts/Music button on it, and the
 * bottom row, with the mini player's card at its end and the search field left of it on the Search page.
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
import com.metrolist.shared.ui.metroloop.home.sidewaysCardWidth
import com.metrolist.shared.ui.navigation.AdaptiveNavigationItem
import com.metrolist.shared.ui.theme.contrastRatio

/** The gap between the search field and the mini player's card. */
private const val SEARCH_GAP = 16f

/** The field is at least this wide while no card stands beside it. */
private const val SEARCH_ALONE_WIDTH = 320f

/** A narrower field has no room for the microphone beside its words; the field above the keyboard has one. */
private const val SEARCH_MICROPHONE_FROM = 200f

/** Below this much of the search field it is not there for taps. */
private const val SEARCH_TAPS_FROM = 0.5f

/** The least a selected tab's fill stands out from the wall. */
private const val PILL_CONTRAST = 1.5

/**
 * How wide the search field is in a window [rowDp] wide without its cutouts, beside a rail that takes [startDp]: from the rail to a
 * gap before the mini player's card ([sidewaysCardWidth]), which keeps its place at the row's end. Beside the rail that is as wide as
 * the page's left part (T146). Without music a small phone's
 * field grows into the card's empty place.
 */
fun sidewaysSearchWidth(
    rowDp: Float,
    startDp: Float,
    hasMusic: Boolean,
): Float {
    val room = (rowDp - startDp - SIDEWAYS_BAR_SIDE * 2).coerceAtLeast(0f)
    val beside = (room - sidewaysCardWidth(rowDp) - SEARCH_GAP).coerceAtLeast(0f)
    return if (hasMusic) beside else maxOf(beside, minOf(SEARCH_ALONE_WIDTH, room))
}

/** Puts the mini player, and the panel under it, at the row's end as the card of [sidewaysCardWidth], with its gap on both sides. */
fun Modifier.sidewaysCardPlace(): Modifier =
    layout { measurable, constraints ->
        val row = constraints.maxWidth
        val width = (sidewaysCardWidth(row.toDp().value) + SIDEWAYS_BAR_SIDE * 2).dp.roundToPx().coerceAtMost(row)
        val child = measurable.measure(constraints.copy(minWidth = width, maxWidth = width))
        layout(row, child.height) { child.placeRelative(row - child.width, 0) }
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
 * The bottom row beside the rail: the mini player's panel in the bar's own material at its end, and [search] left of it while the
 * page has one. The player itself is the app's sheet, placed by the same [sidewaysCardPlace]. [start] is the rail's width.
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
                .sidewaysCardPlace()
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
    BoxWithConstraints(
        modifier
            .align(Alignment.BottomCenter)
            .fillMaxWidth()
            .padding(bottom = systemBottom + SIDEWAYS_BAR_BOTTOM.dp)
            .layout { measurable, constraints ->
                val startPx = start().roundToPx()
                val fieldPx = startPx + SIDEWAYS_BAR_SIDE.dp.roundToPx()
                val width = sidewaysSearchWidth(constraints.maxWidth.toDp().value, start().value, hasMusic).dp.roundToPx()
                val child = measurable.measure(constraints.copy(minWidth = width, maxWidth = width))
                layout(constraints.maxWidth, child.height) { child.placeRelative(fieldPx, 0) }
            }.graphicsLayer { alpha = searchShown().coerceIn(0f, 1f) * homeBarAlphaForProgress(sheetProgress()) { 1f - it } }
            .heightIn(min = miniPlayerHeight),
        contentAlignment = Alignment.Center,
    ) {
        SidewaysSearchRow(row, look, enabled = search != null && taps, microphone = maxWidth.value >= SEARCH_MICROPHONE_FROM)
    }
}

private val RailInkDark = Color(0xFF141416)
private val RailInkLight = Color(0xFFF5F5F3)
