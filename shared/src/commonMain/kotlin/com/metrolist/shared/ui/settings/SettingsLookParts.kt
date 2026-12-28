/*
 * MetroLoop (Metrolist fork), GPL-3.0.
 * T124: the pieces Settings draws with in Mural and Slate. Every piece here is only used when [LocalSettingsLook] holds
 * a look; without one each caller keeps its classic drawing.
 */

@file:OptIn(ExperimentalMaterial3Api::class)

package com.metrolist.shared.ui.settings

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.indication
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonColors
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderColors
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.SliderState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.layout
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import com.metrolist.shared.settings.HomeStyle
import com.metrolist.shared.ui.components.Scrollbar
import com.metrolist.shared.ui.components.focusOutline
import com.metrolist.shared.ui.haptics.HapticEvent
import com.metrolist.shared.ui.haptics.rememberMetrolistHaptics
import com.metrolist.shared.ui.metroloop.home.HomeLook
import com.metrolist.shared.ui.metroloop.home.LocalHomeLook
import com.metrolist.shared.ui.metroloop.home.b.homeBPanel
import com.metrolist.shared.ui.metroloop.home.b.homeBShadow
import com.metrolist.shared.ui.metroloop.home.homeTitleFamily
import com.metrolist.shared.ui.metroloop.home.homeTitleSpacing
import com.metrolist.shared.ui.metroloop.home.readableInk
import com.metrolist.shared.ui.metroloop.home.toColorScheme
import com.metrolist.shared.ui.metroloop.library.libraryFill
import com.metrolist.shared.ui.metroloop.library.onSheet
import com.metrolist.shared.ui.tv.RequestTvFocus
import com.metrolist.shared.ui.tv.tvFocusHighlight
import com.metrolist.shared.ui.utils.verticalScrollWithDrag

/** The sizes of the look Settings is drawn in now. */
@Composable
fun settingsLookMetrics(): SettingsLookMetrics = settingsLookMetrics(settingsLookStyle(LocalSettingsLook.current))

/** Gives Settings the style's look, or the classic one where the app wears none ([LocalHomeLook] is null). */
@Composable
fun ProvideSettingsLook(content: @Composable () -> Unit) {
    val look = settingsLookFor(LocalHomeLook.current)
    // Material's own cards, dialogs, menus and fields inside Settings take the style's corners too. The tree stays the
    // same with or without a style, so changing style on the Home page keeps the page where it is.
    val base = MaterialTheme.shapes
    val shapes =
        remember(look?.style, base) {
            if (look == null) {
                base
            } else if (look.slate) {
                val square = RoundedCornerShape(2.dp)
                base.copy(extraSmall = square, small = square, medium = square, large = square, extraLarge = square)
            } else {
                base.copy(large = RoundedCornerShape(32.dp), extraLarge = RoundedCornerShape(32.dp))
            }
        }
    MaterialTheme(
        colorScheme = MaterialTheme.colorScheme,
        motionScheme = MaterialTheme.motionScheme,
        shapes = shapes,
        typography = MaterialTheme.typography,
    ) {
        CompositionLocalProvider(LocalSettingsLook provides look, content = content)
    }
}

private val HomeLook.slate: Boolean get() = style == HomeStyle.HOME_B

/**
 * The colours content on a Settings panel reads in: Slate's sheet colours (the panel is light in every Slate theme), else
 * the page's own. For colours read before entering a [SettingsSheetTheme], such as a drawing's.
 */
@Composable
fun settingsPanelScheme(): ColorScheme {
    val look = LocalSettingsLook.current
    val base = MaterialTheme.colorScheme
    if (look == null || !look.slate) return base
    return remember(look, base) { look.onSheet().toColorScheme(base) }
}

/** Slate's rows stand on the white sheet: inside, the colours are the sheet's, as on Library's sheet. Mural passes through. */
@Composable
fun SettingsSheetTheme(
    look: HomeLook?,
    content: @Composable () -> Unit,
) {
    if (look == null || !look.slate) {
        content()
        return
    }
    val base = MaterialTheme.colorScheme
    val scheme = remember(look, base) { look.onSheet().toColorScheme(base) }
    MaterialTheme(
        colorScheme = scheme,
        motionScheme = MaterialTheme.motionScheme,
        shapes = MaterialTheme.shapes,
        typography = MaterialTheme.typography,
    ) {
        CompositionLocalProvider(LocalContentColor provides scheme.onSurface, content = content)
    }
}

/** A group heading: Mural ExtraBold 22, Slate Bold 24 on the wall, both in the ink. */
@Composable
fun SettingsLookHeading(
    title: String,
    modifier: Modifier = Modifier,
    description: String? = null,
    /** How far the column the heading stands in is already inset from the screen's edge. */
    containerSide: Dp = 0.dp,
) {
    val metrics = settingsLookMetrics()
    val side = (metrics.headingSide - containerSide).coerceAtLeast(0.dp)
    Column(
        modifier = modifier.padding(start = side, end = side, bottom = 12.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Text(
            text = title,
            style =
                MaterialTheme.typography.titleLarge.copy(
                    fontSize = metrics.headingSize,
                    fontWeight = metrics.headingWeight,
                    letterSpacing = metrics.headingLetterSpacing,
                    lineHeight = 1.3.em,
                ),
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.semantics { heading() },
        )
        description?.let {
            Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

private const val SEPARATOR_ALPHA = 0x22 / 255f
private const val PRESSED_ALPHA = 0.06f
private val SliceShadowDepth = 10.dp

/**
 * Slate's sheet behind one row of a group: the panel colour, corners 2 at the group's two ends, the light edge along
 * the top of the first row, a 1 line between rows and the sheet's soft shadow under the last row.
 */
fun Modifier.settingsSheetSlice(
    look: HomeLook,
    first: Boolean,
    last: Boolean,
    /** T133: false where the row has a fill of its own, which no line may cross. */
    line: Boolean = true,
): Modifier {
    val shape = settingsLookRowShape(look, first, last)
    val shadow = homeBShadow(look)
    val separator = look.onSheet().ink.copy(alpha = SEPARATOR_ALPHA)
    return this
        .drawBehind {
            if (last) {
                val depth = SliceShadowDepth.toPx()
                drawRect(
                    Brush.verticalGradient(listOf(shadow, Color.Transparent), startY = size.height, endY = size.height + depth),
                    topLeft = Offset(0f, size.height),
                    size = Size(size.width, depth),
                )
            }
        }.background(look.panel, shape)
        .drawWithContent {
            drawContent()
            if (!line) return@drawWithContent
            if (first) {
                drawLine(Color(0x80FFFFFF), Offset(0f, 0.5f), Offset(size.width, 0.5f), strokeWidth = 1f)
            } else {
                drawLine(separator, Offset(0f, 0f), Offset(size.width, 0f), strokeWidth = 1.dp.toPx())
            }
        }
}

/** The shape a row is clipped to: Mural's pressed pill (32) or the Slate sheet's slice. */
fun settingsLookRowShape(
    look: HomeLook,
    first: Boolean,
    last: Boolean,
): Shape =
    if (look.slate) {
        RoundedCornerShape(
            topStart = if (first) 2.dp else 0.dp,
            topEnd = if (first) 2.dp else 0.dp,
            bottomStart = if (last) 2.dp else 0.dp,
            bottomEnd = if (last) 2.dp else 0.dp,
        )
    } else {
        RoundedCornerShape(32.dp)
    }

/**
 * A row's container. Mural: nothing on the page until pressed, then a pill in the panel colour. Slate: the sheet's
 * slice, a little darker while pressed. A row found by search takes the highlight colour in both.
 */
@Composable
fun Modifier.settingsLookRow(
    look: HomeLook,
    first: Boolean,
    last: Boolean,
    pressed: Boolean,
    highlighted: Boolean = false,
    /** T133: the open page's row in the left pane, filled with [settingsChosenFill]. */
    chosen: Boolean = false,
): Modifier {
    val shape = settingsLookRowShape(look, first, last)
    val fill by animateColorAsState(
        when {
            highlighted -> MaterialTheme.colorScheme.primaryContainer
            chosen -> settingsChosenFill(look, pressed)
            pressed && look.slate -> look.onSheet().ink.copy(alpha = PRESSED_ALPHA)
            pressed -> look.panel
            else -> Color.Transparent
        },
        label = "settingsLookRow",
    )
    val base = if (look.slate) settingsSheetSlice(look, first, last, line = !chosen) else this
    return base.clip(shape).background(fill)
}

/** A page's icon in a row: in a round panel-coloured circle in Mural, bare in Slate. */
@Composable
fun SettingsLookIcon(
    look: HomeLook,
    icon: ImageVector?,
    tint: Color,
    custom: (@Composable (Color) -> Unit)? = null,
    /** A caller's own icon size; null keeps the style's (22 in Mural's circle, 24 bare in Slate). */
    iconSize: Dp? = null,
) {
    val metrics = settingsLookMetrics()
    val circle = metrics.iconCircle
    Box(
        modifier =
            if (circle > 0.dp) {
                Modifier.size(circle).clip(CircleShape).background(look.panel)
            } else {
                Modifier.size(32.dp)
            },
        contentAlignment = Alignment.Center,
    ) {
        when {
            custom != null -> custom(tint)
            icon != null -> Icon(icon, null, tint = tint, modifier = Modifier.size(iconSize ?: if (circle > 0.dp) 22.dp else 24.dp))
        }
    }
}

/** A row's title and line under it in the style's sizes. */
@Composable
fun settingsLookTitleStyle(): TextStyle {
    val metrics = settingsLookMetrics()
    return MaterialTheme.typography.bodyLarge.copy(fontSize = metrics.rowTitleSize, fontWeight = metrics.rowTitleWeight, lineHeight = 21.sp)
}

@Composable
fun settingsLookTextStyle(): TextStyle =
    MaterialTheme.typography.bodyMedium.copy(fontSize = settingsLookMetrics().rowTextSize, lineHeight = 18.sp)

/** A self-drawn row's title style: the style's with Mural or Slate on, else [classic]. */
@Composable
fun settingsRowTitleStyle(classic: TextStyle): TextStyle = if (LocalSettingsLook.current != null) settingsLookTitleStyle() else classic

/** MetroLoop: T127 a collapsed title bar keeps the page's [page] color with Mural or Slate on, else [classic], so no band shows. */
@Composable
fun settingsScrolledBarColor(
    page: Color,
    classic: Color,
): Color = if (LocalSettingsLook.current != null) page else classic

/** A self-drawn row's line under the title: the style's with Mural or Slate on, else [classic]. */
@Composable
fun settingsRowTextStyle(classic: TextStyle): TextStyle = if (LocalSettingsLook.current != null) settingsLookTextStyle() else classic

/** The solid fill under a self-drawn row (one being dragged, say): Slate's sheet, Mural's page, else [classic]. */
@Composable
fun settingsRowFill(classic: Color): Color {
    val look = LocalSettingsLook.current ?: return classic
    return if (look.slate) look.panel else look.background
}

private val SwitchInset = 4.dp

/** True inside a row that is already drawn dimmed as a whole, so a slider in it does not dim a second time. */
val LocalSettingsRowDimmed = staticCompositionLocalOf { false }

/**
 * The style's switch. Mural: a round track, black when on, with a white round thumb. Slate: a square track, dark when
 * on (never red: red means play), with a square thumb. [onCheckedChange] null draws it for a row that toggles itself.
 */
@Composable
fun SettingsLookSwitch(
    look: HomeLook,
    checked: Boolean,
    onCheckedChange: ((Boolean) -> Unit)?,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    val metrics = settingsLookMetrics()
    val scheme = MaterialTheme.colorScheme
    val slate = look.slate
    val thumbWidth = if (slate) 22.dp else 24.dp
    val thumbHeight = if (slate) 20.dp else 24.dp
    val trackShape = metrics.switchCorner?.let { RoundedCornerShape(it) } ?: CircleShape
    val thumbShape = if (slate) RoundedCornerShape(1.dp) else CircleShape
    val track by animateColorAsState(
        when {
            checked && slate -> scheme.inverseSurface
            checked -> scheme.primary
            else -> scheme.surfaceContainerHighest
        },
        label = "settingsSwitchTrack",
    )
    val thumb by animateColorAsState(
        when {
            checked && slate -> scheme.inverseOnSurface
            checked -> scheme.onPrimary
            slate || look.isDark -> scheme.onSurfaceVariant
            else -> Color.White
        },
        label = "settingsSwitchThumb",
    )
    val offset by animateDpAsState(
        settingsSwitchThumbOffset(checked, metrics.switchWidth, thumbWidth, SwitchInset),
        label = "settingsSwitchThumbOffset",
    )
    val haptics = rememberMetrolistHaptics()
    val interaction = remember { MutableInteractionSource() }
    val focused by interaction.collectIsFocusedAsState()
    // When the switch toggles itself it is at least 48 by 48 to touch, as Material's, with a ripple and the focus ring on
    // the track. When its row toggles it, the row carries all of that.
    Box(
        modifier =
            modifier.then(
                if (onCheckedChange != null) {
                    Modifier
                        .minimumInteractiveComponentSize()
                        .toggleable(
                            value = checked,
                            interactionSource = interaction,
                            indication = null,
                            enabled = enabled,
                            role = Role.Switch,
                        ) {
                            haptics.toggle(it)
                            onCheckedChange(it)
                        }
                } else {
                    Modifier
                },
            ),
        contentAlignment = Alignment.Center,
    ) {
        Box(
            Modifier
                .size(metrics.switchWidth, metrics.switchHeight)
                .alpha(if (enabled) 1f else DISABLED_ALPHA)
                .focusOutline(trackShape, focused = focused && onCheckedChange != null)
                .clip(trackShape)
                .background(track)
                .indication(interaction, ripple()),
            contentAlignment = Alignment.CenterStart,
        ) {
            Box(
                Modifier
                    .offset(x = offset)
                    .size(thumbWidth, thumbHeight)
                    .clip(thumbShape)
                    .background(thumb)
                    .then(
                        // Mural's white thumb on a light track: a thin outline keeps it apart when off.
                        if (!checked && !slate && !look.isDark) Modifier.border(1.dp, scheme.outline, thumbShape) else Modifier,
                    ),
            )
        }
    }
}

private const val DISABLED_ALPHA = 0.38f

/** The slider's knob: a round one in Mural, a small square one in Slate. */
@Composable
fun SettingsLookSliderThumb(
    look: HomeLook,
    enabled: Boolean,
) {
    val scheme = MaterialTheme.colorScheme
    val modifier =
        if (look.slate) {
            Modifier.size(14.dp, 20.dp).clip(RoundedCornerShape(1.dp)).background(scheme.inverseSurface)
        } else {
            Modifier.size(20.dp).clip(CircleShape).background(scheme.primary)
        }
    val alpha = if (enabled || LocalSettingsRowDimmed.current) 1f else DISABLED_ALPHA
    Box(Modifier.size(28.dp).alpha(alpha), contentAlignment = Alignment.Center) { Box(modifier) }
}

/** Where the filled part of a slider's line starts: at the left, or in a right-to-left language where it ends at the right. */
internal fun sliderActiveStart(
    width: Float,
    fraction: Float,
    rtl: Boolean,
): Float = if (rtl) width * (1f - fraction) else 0f

/** The slider's line: thin, in the ink up to the knob. Round ends in Mural, square in Slate. */
@Composable
fun SettingsLookSliderTrack(
    look: HomeLook,
    fraction: Float,
    enabled: Boolean,
) {
    val scheme = MaterialTheme.colorScheme
    val slate = look.slate
    val active = if (slate) scheme.onSurface else scheme.primary
    // The ink at a fifth (Slate) or a quarter (Mural) reads on the page and on the panel in light and dark alike.
    val inactive = scheme.onSurface.copy(alpha = if (slate) 0.2f else 0.24f)
    Box(
        Modifier.fillMaxWidth().height(4.dp).alpha(if (enabled || LocalSettingsRowDimmed.current) 1f else DISABLED_ALPHA).drawBehind {
            val inactiveHeight = if (slate) 2.dp.toPx() else size.height
            val radius = CornerRadius(if (slate) 0f else size.height / 2f)
            val inactiveTop = (size.height - inactiveHeight) / 2f
            drawRoundRect(inactive, Offset(0f, inactiveTop), Size(size.width, inactiveHeight), radius)
            val activeStart = sliderActiveStart(size.width, fraction, rtl = layoutDirection == LayoutDirection.Rtl)
            drawRoundRect(active, Offset(activeStart, 0f), Size(size.width * fraction, size.height), radius)
        },
    )
}

/**
 * A choice row's menu. Mural: a white card (32 corners) whose chosen line is a black pill. Slate: square panels, the
 * chosen one dark and a little forward, as Library's filters.
 */
@Composable
fun <T> BoxScope.SettingsLookChoiceMenu(
    look: HomeLook,
    expanded: Boolean,
    onDismissRequest: () -> Unit,
    anchorOffset: IntOffset,
    options: List<T>,
    selectedOption: T?,
    optionLabel: @Composable (T) -> String,
    onOptionSelected: (T) -> Unit,
    optionIcon: (@Composable (T) -> Unit)? = null,
) {
    val haptics = rememberMetrolistHaptics()
    val slate = look.slate
    Box(
        Modifier.matchParentSize().layout { measurable, constraints ->
            val placeable = measurable.measure(Constraints())
            layout(constraints.maxWidth, constraints.maxHeight) { placeable.place(anchorOffset.x, anchorOffset.y) }
        },
    ) {
        DropdownMenu(
            expanded = expanded,
            onDismissRequest = onDismissRequest,
            shape = RoundedCornerShape(settingsLookMetrics().popupCorner),
            containerColor = if (slate) Color.Transparent else look.panel,
            tonalElevation = 0.dp,
            shadowElevation = if (slate) 0.dp else 8.dp,
        ) {
            SettingsSheetTheme(look) {
                val scrollState = rememberScrollState()
                Box {
                    // At most 480 high and scrolling, as Metrolist's menu. Slate's rows cast a 14 shadow and the chosen one
                    // stands 3 forward, so the list keeps room around them inside the part that scrolls.
                    Column(
                        Modifier
                            .heightIn(max = 480.dp)
                            .verticalScrollWithDrag(scrollState)
                            .padding(horizontal = if (slate) 16.dp else 10.dp, vertical = if (slate) 16.dp else 0.dp),
                        verticalArrangement = Arrangement.spacedBy(if (slate) 8.dp else 4.dp),
                    ) {
                        options.forEachIndexed { index, option ->
                            SettingsLookChoiceRow(
                                look = look,
                                option = option,
                                selected = option == selectedOption,
                                initiallyFocused = if (selectedOption == null) index == 0 else option == selectedOption,
                                optionLabel = optionLabel,
                                optionIcon = optionIcon,
                                onClick = {
                                    haptics.perform(HapticEvent.PRESS)
                                    onOptionSelected(option)
                                    onDismissRequest()
                                },
                            )
                        }
                    }
                    if (scrollState.maxValue in 1 until Int.MAX_VALUE) {
                        Box(Modifier.matchParentSize()) {
                            Scrollbar(state = scrollState, modifier = Modifier.align(Alignment.CenterEnd).padding(vertical = 8.dp))
                        }
                    }
                }
            }
        }
    }
}

/** One choice: a radio button for TalkBack, focused first on a TV when it is the chosen one. */
@Composable
private fun <T> SettingsLookChoiceRow(
    look: HomeLook,
    option: T,
    selected: Boolean,
    initiallyFocused: Boolean,
    optionLabel: @Composable (T) -> String,
    optionIcon: (@Composable (T) -> Unit)?,
    onClick: () -> Unit,
) {
    val slate = look.slate
    val scheme = MaterialTheme.colorScheme
    val shape = if (slate) RoundedCornerShape(2.dp) else CircleShape
    val focusRequester = remember { FocusRequester() }
    if (initiallyFocused) RequestTvFocus(focusRequester)
    val rowModifier =
        if (slate) {
            Modifier.offset(y = if (selected) (-3).dp else 0.dp).homeBPanel(look, dark = selected)
        } else {
            Modifier.clip(CircleShape).background(if (selected) scheme.primary else Color.Transparent)
        }
    val textColor =
        when {
            selected && slate -> look.panel
            selected -> scheme.onPrimary
            else -> scheme.onSurface
        }
    Row(
        modifier =
            rowModifier
                .focusRequester(focusRequester)
                .tvFocusHighlight(shape = shape, scale = 1f)
                .widthIn(min = 196.dp)
                .heightIn(min = 52.dp)
                .selectable(selected = selected, role = Role.RadioButton, onClick = onClick)
                .padding(horizontal = if (slate) 16.dp else 20.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        optionIcon?.let {
            CompositionLocalProvider(LocalContentColor provides textColor) { it(option) }
            Spacer(Modifier.width(12.dp))
        }
        Text(
            optionLabel(option),
            color = textColor,
            style = MaterialTheme.typography.bodyLarge.copy(fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium),
        )
    }
}

/** The back button's colours: a round panel-coloured button in Mural; plain in Slate (no boxes around top buttons). */
@Composable
fun settingsBackButtonColors(): IconButtonColors {
    val look = LocalSettingsLook.current
    return if (look != null && !look.slate) {
        IconButtonDefaults.iconButtonColors(containerColor = look.panel, contentColor = MaterialTheme.colorScheme.onSurface)
    } else {
        IconButtonDefaults.iconButtonColors()
    }
}

/**
 * The big page title's largest style and its distance from the edge, in the style's title typeface like Library's; null
 * keeps the classic title.
 */
@Composable
fun settingsPageTitleStyle(): Pair<TextStyle, Dp>? {
    val look = LocalSettingsLook.current ?: return null
    val metrics = settingsLookMetrics()
    return MaterialTheme.typography.displaySmall.copy(
        fontFamily = homeTitleFamily(look.style),
        fontSize = metrics.titleSize,
        fontWeight = metrics.titleWeight,
        letterSpacing = homeTitleSpacing(look.style, metrics.titleLetterSpacing.value).em,
        lineHeight = 1.15.em,
    ) to metrics.titleSide
}

/** T133: the open page's title above the right pane: the style's weight and spacing, small enough for the bar it stands in. */
@Composable
fun settingsPaneTitleStyle(): TextStyle? {
    val look = LocalSettingsLook.current ?: return null
    val metrics = settingsLookMetrics()
    return MaterialTheme.typography.headlineMedium.copy(
        fontFamily = homeTitleFamily(look.style),
        fontSize = 32.sp,
        fontWeight = metrics.titleWeight,
        letterSpacing = homeTitleSpacing(look.style, metrics.titleLetterSpacing.value).em,
        lineHeight = 1.15.em,
    )
}

/** The search box's distance from its page's edge: Mural's lines up with its text (20), Slate's with its sheets (12). */
@Composable
fun settingsSearchSide(classic: Dp): Dp {
    val metrics = settingsLookMetrics()
    return when (settingsLookStyle(LocalSettingsLook.current)) {
        SettingsLookStyle.CLASSIC -> classic
        SettingsLookStyle.MURAL -> metrics.headingSide
        SettingsLookStyle.SLATE -> metrics.groupSide
    }
}

private const val CHOSEN_PRESSED_SHARE = 0.12f

/** T133: the fill behind the open page's row in the left pane, the same one a chosen Library filter has; nearer its ink while [pressed]. */
fun settingsChosenFill(
    look: HomeLook,
    pressed: Boolean = false,
): Color {
    val fill = if (look.slate) look.panelDark else look.ink
    return if (pressed) lerp(fill, readableInk(fill, Color.Black, Color.White), CHOSEN_PRESSED_SHARE) else fill
}

/** The search box's look: fully round in the page's panel colour in Mural, a square paper panel in Slate. */
@Composable
fun Modifier.settingsLookSearchBox(look: HomeLook): Modifier =
    if (look.slate) {
        homeBPanel(look)
    } else {
        clip(CircleShape).background(libraryFill(look))
    }

/** A dialog's shape: the style's corners (32 in Mural, 2 in Slate), else [classic]. */
@Composable
fun settingsDialogShape(classic: Shape): Shape =
    if (LocalSettingsLook.current != null) RoundedCornerShape(settingsLookMetrics().popupCorner) else classic

/** A self-drawn card's or row's shape: the style's corners (32 in Mural, 2 in Slate), else [classic]. */
@Composable
fun settingsShape(classic: Shape): Shape =
    if (LocalSettingsLook.current != null) RoundedCornerShape(settingsLookMetrics().corner) else classic

/** T156: a cover drawn in Settings: 20 round in Mural, square in Slate. */
@Composable
fun settingsCoverShape(): Shape = RoundedCornerShape(if (LocalSettingsLook.current?.slate == true) 0.dp else 20.dp)

/** A self-drawn card's fill: the style's panel, else [classic]. */
@Composable
fun settingsCardColor(classic: Color): Color = LocalSettingsLook.current?.panel ?: classic

/** A dialog's colour: the style's panel, else [classic]. */
@Composable
fun settingsDialogColor(classic: Color): Color = LocalSettingsLook.current?.panel ?: classic

/**
 * A self-drawn row's container: the style's row ([settingsLookRow]) with Mural or Slate on, else [classicShape] filled
 * with [classicColor] as before.
 */
@Composable
fun Modifier.settingsTile(
    first: Boolean,
    last: Boolean,
    pressed: Boolean,
    classicShape: Shape,
    classicColor: Color,
): Modifier {
    val look = LocalSettingsLook.current ?: return clip(classicShape).background(classicColor, classicShape)
    return settingsLookRow(look, first, last, pressed)
}

/**
 * A box that holds a group of a page's own content. Mural: nothing, the content stands on the page. Slate: one white
 * sheet with the sheet's colours inside. Without a style: [classicShape] filled with [classicColor] as before.
 */
@Composable
fun SettingsGroupBox(
    modifier: Modifier = Modifier,
    classicShape: Shape,
    classicColor: Color,
    content: @Composable () -> Unit,
) {
    val look = LocalSettingsLook.current
    when {
        look == null -> Surface(modifier, shape = classicShape, color = classicColor) { content() }
        look.slate -> Box(modifier.homeBPanel(look).clip(RoundedCornerShape(2.dp))) { SettingsSheetTheme(look, content) }
        else -> Box(modifier) { content() }
    }
}

/** A slider in the style's pieces with Mural or Slate on, else Material's own as before. */
@Composable
fun SettingsSlider(
    state: SliderState,
    onValueChange: (Float) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    onValueChangeFinished: (() -> Unit)? = null,
    colors: SliderColors = SliderDefaults.colors(),
) {
    val look = LocalSettingsLook.current
    if (look == null) {
        Slider(
            state = state,
            onValueChange = onValueChange,
            modifier = modifier,
            enabled = enabled,
            onValueChangeFinished = onValueChangeFinished,
            colors = colors,
        )
        return
    }
    Slider(
        state = state,
        onValueChange = onValueChange,
        modifier = modifier,
        enabled = enabled,
        onValueChangeFinished = onValueChangeFinished,
        colors = colors,
        thumb = { SettingsLookSliderThumb(look, enabled) },
        track = { SettingsLookSliderTrack(look, settingsSliderFraction(it.value, it.trackRange), enabled) },
    )
}
