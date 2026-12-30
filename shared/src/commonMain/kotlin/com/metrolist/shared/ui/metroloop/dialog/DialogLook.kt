/*
 * MetroLoop (Metrolist fork), GPL-3.0.
 * T163: small questions (delete this? edit this) as Mural and Slate draw them: the style's panel, its title, and the
 * answers as equal buttons side by side. Cancel is quiet, the answer stands out, and nothing is red. Metrolist's dialog
 * wrappers ask [dialogLook] and hand their slots over; where it is null (another look, a tablet, sideways, TV, desktop,
 * the player) Metrolist's own dialog stands.
 */

@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)

package com.metrolist.shared.ui.metroloop.dialog

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.ProvideTextStyle
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.error
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.DialogProperties
import com.metrolist.shared.settings.HomeStyle
import com.metrolist.shared.ui.components.BasicAlertDialog
import com.metrolist.shared.ui.components.images.AsyncImage
import com.metrolist.shared.ui.metroloop.home.HomeLook
import com.metrolist.shared.ui.metroloop.home.InkA
import com.metrolist.shared.ui.metroloop.home.InkALight
import com.metrolist.shared.ui.metroloop.home.LocalHomeLook
import com.metrolist.shared.ui.metroloop.home.TEXT_CONTRAST
import com.metrolist.shared.ui.metroloop.home.b.homeBPanel
import com.metrolist.shared.ui.metroloop.home.homeTitleFamily
import com.metrolist.shared.ui.metroloop.home.homeTitleSpacing
import com.metrolist.shared.ui.metroloop.home.mixSrgb
import com.metrolist.shared.ui.metroloop.home.readableInk
import com.metrolist.shared.ui.metroloop.home.softInk
import com.metrolist.shared.ui.metroloop.home.toColorScheme
import com.metrolist.shared.ui.metroloop.library.onSheet
import com.metrolist.shared.ui.metroloop.page.openedPageLook
import com.metrolist.shared.ui.settings.LocalSettingsLook
import com.metrolist.shared.ui.settings.SettingsLookSwitch
import com.metrolist.shared.ui.theme.contrastRatio

/** How far a quiet button and a field step from the panel towards the ink where the page's own color is not used. */
private const val QUIET_SHARE = 0.09f
private const val DISABLED_ALPHA = 0.5f
private val DialogSide = 24.dp
private val ButtonGap = 8.dp
private val ButtonHeight = 52.dp

/** Every color a dialog draws with. */
@Immutable
class DialogLook(
    /** The page's look: Slate's panel and its shadow. */
    val page: HomeLook,
    /** The look as read on the dialog's own panel. */
    val inside: HomeLook,
    /** Cancel, the fields and the rows that are not chosen. */
    val quiet: Color,
    /** The answer. */
    val action: Color,
    val onAction: Color,
) {
    val slate: Boolean = page.style == HomeStyle.HOME_B
    val shape: Shape = RoundedCornerShape(if (slate) 2.dp else 32.dp)

    /** Buttons and fields. */
    val pieceCorner: Dp = if (slate) 2.dp else 26.dp
}

/** The look of the dialog being drawn; null in Metrolist's own dialogs and outside one. */
val LocalDialogLook = compositionLocalOf<DialogLook?> { null }

/** What a dialog opened from here is drawn in, or null where Metrolist's dialog stays. */
@Composable
fun dialogLook(): DialogLook? {
    val look = openedPageLook() ?: return null
    return remember(look) { dialogLookFor(look) }
}

internal fun dialogLookFor(look: HomeLook): DialogLook =
    if (look.style == HomeStyle.HOME_B) {
        // Asked from something on Slate's sheet, the look is the sheet's, whose panel is the dark one.
        val onSheet = look.background == look.deep && look.background == look.wallLight
        val page =
            if (onSheet) {
                val panels = listOf(look.background, look.panel).sortedBy { it.luminance() }
                look.copy(panel = panels.last(), panelDark = panels.first())
            } else {
                look
            }
        val inside = page.onSheet()
        DialogLook(
            page = page,
            inside = inside,
            quiet = mixSrgb(inside.ink, page.panel, QUIET_SHARE),
            action = page.panelDark,
            onAction = readableInk(page.panelDark, InkA, InkALight),
        )
    } else {
        val inside =
            look.copy(
                background = look.panel,
                backgroundTop = look.panel,
                wallLight = look.panel,
                floor = look.panel,
                deep = look.panel,
                inkSoft = softInk(look.ink, look.panel),
                accent = look.ink,
                onAccent = readableInk(look.ink, InkA, InkALight),
            )
        val pageColorWorks = !look.isDark && contrastRatio(look.ink, look.background) >= TEXT_CONTRAST
        DialogLook(
            page = look,
            inside = inside,
            quiet = if (pageColorWorks) look.background else mixSrgb(look.ink, look.panel, QUIET_SHARE),
            action = look.ink,
            onAction = readableInk(look.ink, InkA, InkALight),
        )
    }

/** The dialog's window and panel. [content] is drawn in the panel's colors. */
@Composable
fun DialogLookPanel(
    look: DialogLook,
    onDismissRequest: () -> Unit,
    modifier: Modifier = Modifier,
    properties: DialogProperties = DialogProperties(),
    padding: Dp = 24.dp,
    content: @Composable ColumnScope.() -> Unit,
) {
    // A caller that sizes its own dialog also keeps its own distance from the sides.
    val side = if (properties.usePlatformDefaultWidth) DialogSide else 0.dp
    BasicAlertDialog(
        onDismissRequest = onDismissRequest,
        properties =
            DialogProperties(
                dismissOnBackPress = properties.dismissOnBackPress,
                dismissOnClickOutside = properties.dismissOnClickOutside,
                usePlatformDefaultWidth = false,
            ),
    ) {
        Column(
            Modifier
                .padding(horizontal = side, vertical = DialogSide)
                .then(modifier)
                .fillMaxWidth()
                .then(
                    if (look.slate) Modifier.homeBPanel(look.page) else Modifier.clip(look.shape).background(look.inside.background),
                ).padding(padding),
        ) {
            val column = this
            DialogInside(look) { column.content() }
        }
    }
}

/** The panel's colors, corners and switch for everything a dialog holds. */
@Composable
private fun DialogInside(
    look: DialogLook,
    content: @Composable () -> Unit,
) {
    val base = MaterialTheme.colorScheme
    val scheme = remember(look, base) { look.inside.toColorScheme(base) }
    val shapes = MaterialTheme.shapes
    val fields = remember(look, shapes) { shapes.copy(extraSmall = RoundedCornerShape(look.pieceCorner)) }
    MaterialTheme(colorScheme = scheme, motionScheme = MaterialTheme.motionScheme, shapes = fields, typography = MaterialTheme.typography) {
        CompositionLocalProvider(
            LocalDialogLook provides look,
            LocalHomeLook provides look.inside,
            LocalSettingsLook provides look.inside,
            LocalContentColor provides look.inside.ink,
            content = content,
        )
    }
}

/** Metrolist's dialog slots in the style's own layout. */
@Composable
fun DialogLookContent(
    look: DialogLook,
    onDismissRequest: () -> Unit,
    confirmButton: @Composable () -> Unit,
    dismissButton: @Composable (() -> Unit)?,
    title: @Composable (() -> Unit)?,
    text: @Composable (() -> Unit)?,
    modifier: Modifier,
    properties: DialogProperties,
) {
    DialogLookPanel(look, onDismissRequest, modifier, properties) {
        title?.let {
            Box(Modifier.fillMaxWidth().semantics { heading() }) { ProvideTextStyle(dialogTitleStyle(look), it) }
        }
        text?.let {
            Box(Modifier.weight(1f, fill = false).fillMaxWidth().padding(top = if (title != null) 10.dp else 0.dp)) {
                ProvideTextStyle(dialogTextStyle(look), it)
            }
        }
        DialogLookButtons(look, dismissButton ?: {}, confirmButton)
    }
}

@Composable
fun dialogTitleStyle(look: DialogLook): TextStyle =
    MaterialTheme.typography.headlineSmall.copy(
        color = look.inside.ink,
        fontFamily = homeTitleFamily(look.page.style),
        fontWeight = if (look.slate) FontWeight.Bold else FontWeight.ExtraBold,
        fontSize = if (look.slate) 26.sp else 24.sp,
        lineHeight = 1.2.em,
        letterSpacing = homeTitleSpacing(look.page.style, if (look.slate) -0.03f else -0.02f).em,
    )

@Composable
private fun dialogTextStyle(look: DialogLook): TextStyle =
    MaterialTheme.typography.bodyMedium.copy(color = look.inside.ink, fontSize = 15.sp, lineHeight = 1.4.em, letterSpacing = 0.sp)

private class ButtonFill(
    val rect: Rect,
    val color: Color,
)

/**
 * The answers: two share the width, one takes all of it, and three, or words too long for half the width, stand below
 * each other with the answer first. The slots keep Metrolist's plain text buttons; the fill is drawn behind them.
 */
@Composable
fun DialogLookButtons(
    look: DialogLook,
    dismiss: @Composable () -> Unit,
    confirm: @Composable () -> Unit,
    top: Dp = 20.dp,
) {
    var fills by remember { mutableStateOf(emptyList<ButtonFill>()) }
    Layout(
        contents =
            listOf(
                { ButtonInks(look.inside.ink, look.quiet, dismiss) },
                { ButtonInks(look.onAction, look.action, confirm) },
            ),
        modifier =
            Modifier.fillMaxWidth().drawBehind {
                val corner = CornerRadius(look.pieceCorner.toPx())
                fills.forEach { drawRoundRect(it.color, it.rect.topLeft, it.rect.size, corner) }
            },
    ) { (dismissing, confirming), constraints ->
        val count = dismissing.size + confirming.size
        if (count == 0) {
            fills = emptyList()
            return@Layout layout(constraints.maxWidth, 0) {}
        }
        val gap = ButtonGap.roundToPx()
        val above = top.roundToPx()
        val width = constraints.maxWidth
        val half = (width - gap) / 2
        val sideBySide = count == 2 && (dismissing + confirming).all { it.maxIntrinsicWidth(Constraints.Infinity) <= half }
        // Side by side Cancel comes first, below each other the answer does.
        val ordered =
            if (sideBySide) {
                dismissing.map { it to look.quiet } + confirming.map { it to look.action }
            } else {
                confirming.map { it to look.action } + dismissing.map { it to look.quiet }
            }
        val each = if (sideBySide) half else width
        val minHeight = ButtonHeight.roundToPx()
        val placeables =
            ordered.map { (measurable, _) ->
                val tall = maxOf(minHeight, measurable.minIntrinsicHeight(each))
                measurable.measure(Constraints(each, each, tall, Constraints.Infinity))
            }
        val rowHeight = placeables.maxOf { it.height }
        val spots =
            placeables.runningFold(0) { y, it -> y + it.height + gap }.mapIndexed { index, y ->
                if (sideBySide) Offset((index * (each + gap)).toFloat(), above.toFloat()) else Offset(0f, (above + y).toFloat())
            }
        fills =
            placeables.mapIndexed { index, it ->
                val height = if (sideBySide) rowHeight else it.height
                ButtonFill(Rect(spots[index], Size(each.toFloat(), height.toFloat())), ordered[index].second)
            }
        val height = if (sideBySide) rowHeight else placeables.sumOf { it.height } + gap * (count - 1)
        layout(width, above + height) {
            placeables.forEachIndexed { index, it ->
                val y = spots[index].y.toInt() + if (sideBySide) (rowHeight - it.height) / 2 else 0
                it.placeRelative(spots[index].x.toInt(), y)
            }
        }
    }
}

/** A text button's words, spinner and even its warning red all take the ink of the [fill] they stand on. */
@Composable
private fun ButtonInks(
    ink: Color,
    fill: Color,
    content: @Composable () -> Unit,
) {
    val base = MaterialTheme.colorScheme
    val scheme: ColorScheme =
        remember(base, ink, fill) {
            base.copy(
                primary = ink,
                onPrimary = fill,
                onSurface = ink,
                onSurfaceVariant = ink,
                error = ink,
                outline = fill,
                outlineVariant = fill,
                primaryContainer = fill,
                onPrimaryContainer = ink,
            )
        }
    val typography = MaterialTheme.typography
    val label =
        remember(typography) {
            typography.copy(
                labelLarge =
                    typography.labelLarge.copy(
                        fontSize = 15.sp,
                        lineHeight = 1.25.em,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 0.sp,
                        textAlign = TextAlign.Center,
                    ),
            )
        }
    MaterialTheme(colorScheme = scheme, motionScheme = MaterialTheme.motionScheme, shapes = MaterialTheme.shapes, typography = label) {
        CompositionLocalProvider(LocalContentColor provides ink, content = content)
    }
}

/** A dialog's answer where Metrolist draws a filled button: in Mural and Slate the dialog draws the fill itself. */
@Composable
fun DialogActionButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    color: Color = MaterialTheme.colorScheme.primary,
    content: @Composable () -> Unit,
) {
    if (LocalDialogLook.current != null) {
        TextButton(onClick = onClick, modifier = modifier, enabled = enabled, shapes = ButtonDefaults.shapes()) { content() }
    } else {
        Button(
            onClick = onClick,
            modifier = modifier,
            enabled = enabled,
            shapes = ButtonDefaults.shapes(),
            colors = ButtonDefaults.buttonColors(containerColor = color),
        ) { content() }
    }
}

/** Several answers in one slot: each gets a place of its own in Mural and Slate, else they stand in [classic]. */
@Composable
fun DialogButtonGroup(
    classic: @Composable (@Composable () -> Unit) -> Unit = { Row { it() } },
    content: @Composable () -> Unit,
) {
    if (LocalDialogLook.current != null) content() else classic(content)
}

/** Lets a dialog's own fields scroll when the keyboard leaves them too little room. */
@Composable
fun Modifier.dialogFieldsScroll(): Modifier = if (LocalDialogLook.current != null) verticalScroll(rememberScrollState()) else this

/** A field with its name above it; Metrolist's outlined field where no style is on. */
@Composable
fun DialogTextField(
    state: TextFieldState,
    label: String,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    isError: Boolean = false,
    supportingText: String? = null,
    lineLimits: TextFieldLineLimits = TextFieldLineLimits.Default,
) {
    val look = LocalDialogLook.current
    if (look == null) {
        OutlinedTextField(
            state = state,
            label = { Text(label) },
            modifier = modifier,
            enabled = enabled,
            isError = isError,
            supportingText = supportingText?.let { { Text(it) } },
            lineLimits = lineLimits,
        )
        return
    }
    val ink = look.inside.ink
    Column(modifier.fillMaxWidth().alpha(if (enabled) 1f else DISABLED_ALPHA)) {
        val small = dialogTextStyle(look).copy(fontSize = 13.sp, lineHeight = 1.3.em, color = look.inside.inkSoft)
        Text(label, style = small, modifier = Modifier.padding(top = 4.dp, bottom = 5.dp))
        BasicTextField(
            state = state,
            enabled = enabled,
            textStyle = dialogTextStyle(look).copy(fontSize = 16.sp, lineHeight = 1.3.em),
            cursorBrush = SolidColor(ink),
            lineLimits = lineLimits,
            modifier =
                Modifier.fillMaxWidth().semantics {
                    contentDescription = label
                    if (isError) error(supportingText.orEmpty())
                },
            decorator = { field ->
                Box(
                    Modifier
                        .fillMaxWidth()
                        .heightIn(min = ButtonHeight)
                        .background(look.quiet, RoundedCornerShape(look.pieceCorner))
                        .padding(horizontal = 18.dp, vertical = 14.dp),
                    contentAlignment = Alignment.CenterStart,
                ) { field() }
            },
        )
        supportingText?.let {
            Text(
                it,
                style = small.copy(color = if (isError) MaterialTheme.colorScheme.error else small.color),
                modifier = Modifier.padding(top = 5.dp),
            )
        }
    }
}

/** A choice that goes with the answer: its words and the Settings switch. Draws nothing and says false without a style. */
@Composable
fun DialogSwitchRow(
    text: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
): Boolean {
    val look = LocalDialogLook.current ?: return false
    Row(
        Modifier
            .fillMaxWidth()
            .toggleable(value = checked, role = Role.Switch, onValueChange = onCheckedChange)
            .heightIn(min = 56.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text,
            style = dialogTextStyle(look).copy(fontSize = 16.sp, fontWeight = FontWeight.Bold, lineHeight = 1.3.em),
            modifier = Modifier.weight(1f).padding(end = 12.dp),
        )
        SettingsLookSwitch(look.inside, checked, onCheckedChange = null)
    }
    return true
}

/** One of several to pick from, with its picture: the chosen one takes the answer's colors. */
@Composable
fun DialogPickRow(
    look: DialogLook,
    title: String,
    lines: List<String>,
    picture: String?,
    selected: Boolean,
    onClick: () -> Unit,
) {
    val corner = RoundedCornerShape(if (look.slate) 2.dp else 32.dp)
    val ink = if (selected) look.onAction else look.inside.ink
    val soft =
        if (selected) {
            softInk(
                look.onAction,
                look.action,
            )
        } else {
            softInk(look.inside.ink, if (look.slate) look.quiet else look.inside.background)
        }
    val ground =
        when {
            selected && look.slate -> Modifier.homeBPanel(look.page, fill = look.action)
            selected -> Modifier.background(look.action, corner)
            look.slate -> Modifier.background(look.quiet, corner)
            else -> Modifier
        }
    Row(
        Modifier
            .fillMaxWidth()
            .then(ground)
            .clip(corner)
            .selectable(selected = selected, role = Role.RadioButton, onClick = onClick)
            .heightIn(min = 64.dp)
            .padding(horizontal = 14.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        val frame = if (look.slate) RectangleShape else CircleShape
        if (picture != null) {
            AsyncImage(url = picture, modifier = Modifier.size(44.dp).clip(frame), shape = frame)
        } else {
            Spacer(Modifier.size(44.dp))
        }
        Column(Modifier.weight(1f).padding(start = 14.dp)) {
            val style = dialogTextStyle(look)
            Text(
                title,
                style = style.copy(fontSize = 16.sp, fontWeight = FontWeight.Bold, lineHeight = 1.3.em, color = ink),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            lines.forEach {
                Text(
                    it,
                    style = style.copy(fontSize = 13.sp, lineHeight = 1.35.em, color = soft),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}
