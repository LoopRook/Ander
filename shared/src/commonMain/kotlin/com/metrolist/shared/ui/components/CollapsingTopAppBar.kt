/*
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.metrolist.shared.ui.components

import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.LargeFlexibleTopAppBar
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarColors
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.TopAppBarScrollBehavior
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.isTraversalGroup
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.font.lerp
import androidx.compose.ui.text.lerp
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.lerp
import androidx.compose.ui.unit.sp
import com.metrolist.shared.ui.metroloop.home.collapsingPageTitle // MetroLoop: T153
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun CollapsingTopAppBar(
    title: String?,
    modifier: Modifier = Modifier,
    navigationIcon: @Composable () -> Unit = {},
    actions: @Composable RowScope.() -> Unit = {},
    colors: TopAppBarColors = TopAppBarDefaults.topAppBarColors(),
    scrollBehavior: TopAppBarScrollBehavior?,
    // MetroLoop: T124 a style's own big title (Mural, Slate): its largest size, shrinking to fit one line, and its margin.
    // T153: a page that names none takes the look's own; null is the classic title.
    expandedTitleStyle: TextStyle? = collapsingPageTitle()?.first,
    titleInset: Dp = collapsingPageTitle()?.second ?: 16.dp,
) {
    val typography = MaterialTheme.typography
    val collapsedHeight =
        maxOf(TopAppBarDefaults.LargeAppBarCollapsedHeight, with(LocalDensity.current) { typography.titleLarge.lineHeight.toDp() } + 16.dp)
    val expandedTitleLine = expandedTitleStyle?.lineHeightSp() ?: typography.displaySmall.lineHeight
    val expandedHeight =
        maxOf(
            TopAppBarDefaults.LargeFlexibleAppBarWithoutSubtitleExpandedHeight,
            collapsedHeight + with(LocalDensity.current) { expandedTitleLine.toDp() } + 16.dp,
        )
    val fractionProvider = { scrollBehavior?.state?.collapsedFraction?.coerceIn(0f, 1f) ?: 0f }

    val dragModifier =
        if (scrollBehavior != null && !scrollBehavior.isPinned) {
            Modifier.draggable(
                orientation = Orientation.Vertical,
                state = rememberDraggableState { scrollBehavior.state.heightOffset += it },
                onDragStopped = { velocity ->
                    scrollBehavior.nestedScrollConnection.onPostFling(Velocity.Zero, Velocity(0f, velocity))
                },
            )
        } else {
            Modifier
        }

    Box(modifier.then(dragModifier).semantics { isTraversalGroup = true }) {
        // Keep Material's sizing, drag/fling handling and background, with one title above it.
        LargeFlexibleTopAppBar(
            title = {},
            collapsedHeight = collapsedHeight,
            expandedHeight = expandedHeight,
            colors = colors,
            scrollBehavior = scrollBehavior,
        )
        Layout(
            modifier =
                Modifier
                    .matchParentSize()
                    .windowInsetsPadding(TopAppBarDefaults.windowInsets)
                    .clipToBounds(),
            content = {
                CompositionLocalProvider(LocalContentColor provides colors.navigationIconContentColor) {
                    Box(Modifier.padding(start = 4.dp)) { navigationIcon() }
                }
                Box {
                    if (title != null) {
                        CollapsingTopAppBarTitle(
                            title = title,
                            expandedStyle = expandedTitleStyle,
                            color = colors.titleContentColor,
                            collapsedFraction = fractionProvider,
                        )
                    }
                }
                CompositionLocalProvider(LocalContentColor provides colors.actionIconContentColor) {
                    Row(
                        modifier = Modifier.padding(end = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        content = actions,
                    )
                }
            },
        ) { measurables, constraints ->
            val fraction = fractionProvider()
            val toolbarHeight = collapsedHeight.roundToPx().coerceAtMost(constraints.maxHeight)
            val controlsConstraints = constraints.copy(minWidth = 0, minHeight = 0, maxHeight = toolbarHeight)
            val navigation = measurables[0].measure(controlsConstraints)
            val actionsPlaceable = measurables[2].measure(controlsConstraints)
            val inset = titleInset.roundToPx()
            val titleHeight =
                measurables[1]
                    .minIntrinsicHeight((constraints.maxWidth - 2 * inset).coerceAtLeast(0))
                    .coerceAtMost(constraints.maxHeight)
            val expandedY = (expandedHeight.roundToPx() - titleHeight - 16.dp.roundToPx()).coerceAtLeast(0)
            val collapsedY = (toolbarHeight - titleHeight) / 2
            val titleY =
                (expandedY + (collapsedY - expandedY) * fraction)
                    .roundToInt()
                    .coerceIn(0, (constraints.maxHeight - titleHeight).coerceAtLeast(0))

            fun titleInset(
                controlWidth: Int,
                controlHeight: Int,
            ): Int {
                val controlBottom = (toolbarHeight + controlHeight) / 2
                val distanceToControls = expandedY - controlBottom
                // Finish the horizontal move before the title reaches the controls vertically.
                val progress =
                    if (distanceToControls > 0) {
                        ((expandedY - titleY).toFloat() / distanceToControls).coerceIn(0f, 1f)
                    } else {
                        1f
                    }
                return (inset + (maxOf(inset, controlWidth) - inset) * progress).roundToInt()
            }

            val titleStart = titleInset(navigation.width, navigation.height)
            val titleEnd = titleInset(actionsPlaceable.width, actionsPlaceable.height)
            val titlePlaceable =
                measurables[1].measure(
                    constraints.copy(
                        minWidth = 0,
                        minHeight = 0,
                        maxWidth = (constraints.maxWidth - titleStart - titleEnd).coerceAtLeast(0),
                    ),
                )
            layout(constraints.maxWidth, constraints.maxHeight) {
                navigation.placeRelative(0, (toolbarHeight - navigation.height) / 2)
                titlePlaceable.placeRelative(titleStart, titleY)
                actionsPlaceable.placeRelative(constraints.maxWidth - actionsPlaceable.width, (toolbarHeight - actionsPlaceable.height) / 2)
            }
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun CollapsingTopAppBarTitle(
    title: String,
    expandedStyle: TextStyle?,
    color: Color,
    collapsedFraction: () -> Float,
) {
    val fraction = collapsedFraction()
    // MetroLoop: T124 a style's big title; its size, weight and spacing follow the scroll.
    if (expandedStyle != null) {
        val size = lerp(expandedStyle.fontSize, MaterialTheme.typography.titleLarge.fontSize, fraction)
        // As Library's title: the smallest size does not grow with the phone's text size.
        val smallest = (TITLE_SMALLEST_SP / LocalDensity.current.fontScale.coerceAtLeast(1f)).coerceAtMost(size.value).sp
        Text(
            text = title,
            color = color,
            style = expandedStyle.collapsing(size, fraction),
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Ellipsis,
            autoSize = TextAutoSize.StepBased(minFontSize = smallest, maxFontSize = size, stepSize = 1.sp),
            modifier = Modifier.semantics { heading() },
        )
        return
    }
    Text(
        text = title,
        color = color,
        style = lerp(MaterialTheme.typography.displaySmall, MaterialTheme.typography.titleLarge, fraction),
        fontWeight = MaterialTheme.typography.titleLargeEmphasized.fontWeight,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        modifier = Modifier.semantics { heading() },
    )
}

private const val TITLE_SMALLEST_SP = 24f

/** The line height of a title style in sp, also when it is given in em. */
private fun TextStyle.lineHeightSp(): TextUnit = if (lineHeight.isEm) (fontSize.value * lineHeight.value).sp else lineHeight

/**
 * MetroLoop: T124 a style's big title on its way to the small bar: the size, the weight (towards the small title's) and
 * the tight letter spacing (towards none) all follow the scroll. Each value only moves within its own unit.
 */
@Composable
private fun TextStyle.collapsing(
    size: TextUnit,
    fraction: Float,
): TextStyle {
    val collapsedWeight = MaterialTheme.typography.titleLargeEmphasized.fontWeight ?: FontWeight.Bold
    val spacing = letterSpacing
    return copy(
        fontSize = size,
        fontWeight = fontWeight?.let { lerp(it, collapsedWeight, fraction) },
        letterSpacing = if (spacing.isEm) lerp(spacing, 0.em, fraction) else spacing,
    )
}
