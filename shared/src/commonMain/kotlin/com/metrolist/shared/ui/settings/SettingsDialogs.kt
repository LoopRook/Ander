/*
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

@file:OptIn(
    ExperimentalMaterial3Api::class,
    ExperimentalMaterial3ExpressiveApi::class,
)
@file:Suppress("FunctionName", "ktlint:standard:no-wildcard-imports")

package com.metrolist.shared.ui.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.TextObfuscationMode
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedSecureTextField
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberSliderState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.metrolist.shared.generated.resources.*
import com.metrolist.shared.ui.components.BasicAlertDialog
import com.metrolist.shared.ui.icons.MetrolistIcons
import com.metrolist.shared.ui.metroloop.dialog.DialogActionButton
import com.metrolist.shared.ui.metroloop.dialog.DialogLookButtons
import com.metrolist.shared.ui.metroloop.dialog.DialogLookPanel
import com.metrolist.shared.ui.metroloop.dialog.LocalDialogLook
import com.metrolist.shared.ui.metroloop.dialog.dialogLook
import com.metrolist.shared.ui.metroloop.dialog.dialogTitleStyle
import com.metrolist.shared.ui.playback.retainPlaybackKeyFocus
import kotlinx.coroutines.cancel
import org.jetbrains.compose.resources.stringResource
import kotlin.math.roundToInt

@Composable
internal fun SettingsDialogSurface(
    onDismiss: () -> Unit,
    content: @Composable () -> Unit,
) {
    // MetroLoop: T124 Mural: a white card with corners 32; Slate: a square sheet with the sheet's colours.
    val look = LocalSettingsLook.current
    dialogLook()?.let { DialogLookPanel(it, onDismiss, content = { content() }) } ?: BasicAlertDialog(onDismissRequest = onDismiss) {
        SettingsSheetTheme(look) {
            Surface(
                modifier = Modifier.widthIn(min = 280.dp, max = 560.dp),
                shape = if (look != null) RoundedCornerShape(settingsLookMetrics().popupCorner) else MaterialTheme.shapes.extraLarge,
                color = look?.panel ?: MaterialTheme.colorScheme.surfaceContainerHigh,
            ) {
                content()
            }
        }
    }
}

@Composable
internal fun SettingsSliderDialog(
    item: SettingsItemRegistration,
    onDismiss: () -> Unit,
    onSettingValueChanged: () -> Unit,
) {
    val initial = item.sliderValue ?: return
    val range = item.sliderRange ?: return
    var value by remember(item.id, initial) { mutableStateOf(initial) }
    SettingsDialogSurface(onDismiss) {
        Column(
            modifier = Modifier.settingsDialogPadding(), // MetroLoop: T163
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            SettingsDialogTitle(item.title) // MetroLoop: T163
            Text(
                item.sliderValueFormatter?.invoke(value) ?: value.roundToInt().toString(),
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.primary,
            )
            val sliderState = rememberSliderState(value = value, steps = item.sliderSteps, trackRange = range)
            sliderState.value = value
            item.sliderPreview?.invoke(value)
            // MetroLoop: T124 the style's slider in Mural and Slate.
            if (LocalSettingsLook.current != null) {
                SettingsSlider(sliderState, { value = it }, Modifier.retainPlaybackKeyFocus().fillMaxWidth())
            } else {
                Slider(
                    state = sliderState,
                    onValueChange = { value = it },
                    modifier = Modifier.retainPlaybackKeyFocus().fillMaxWidth(),
                    track = { state ->
                        SliderDefaults.Track(
                            sliderState = state,
                            drawTick = { _, _ -> },
                            drawStopIndicator = null,
                        )
                    },
                )
            }
            SettingsDialogButtons(onDismiss) {
                // MetroLoop: T163
                TextButton(
                    onClick = {
                        item.onSliderChanged?.invoke(value)
                        onSettingValueChanged()
                        onDismiss()
                    },
                    shapes = ButtonDefaults.shapes(),
                ) { Text(stringResource(Res.string.done)) }
            }
        }
    }
}

@Composable
internal fun SettingsTextDialog(
    item: SettingsItemRegistration,
    onDismiss: () -> Unit,
    onSettingValueChanged: () -> Unit,
) {
    val textFieldState = remember(item.id, item.textValue) { TextFieldState(item.textValue.orEmpty()) }
    val error = item.textError?.invoke(textFieldState.text.toString())
    var secretVisible by remember(item.id) { mutableStateOf(false) }
    SettingsDialogSurface(onDismiss) {
        Column(
            modifier = Modifier.settingsDialogPadding(), // MetroLoop: T163
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            SettingsDialogTitle(item.title) // MetroLoop: T163
            if (item.secret) {
                OutlinedSecureTextField(
                    state = textFieldState,
                    modifier = Modifier.fillMaxWidth(),
                    placeholder = item.textPlaceholder?.let { placeholder -> ({ Text(placeholder) }) },
                    textObfuscationMode = if (secretVisible) TextObfuscationMode.Visible else TextObfuscationMode.Hidden,
                    trailingIcon = {
                        IconButton(onClick = { secretVisible = !secretVisible }, shapes = IconButtonDefaults.shapes()) {
                            Icon(
                                imageVector = if (secretVisible) MetrolistIcons.Filled.VisibilityOff else MetrolistIcons.Filled.Visibility,
                                contentDescription =
                                    stringResource(
                                        if (secretVisible) Res.string.settings_hide_secret else Res.string.settings_show_secret,
                                    ),
                            )
                        }
                    },
                )
            } else {
                OutlinedTextField(
                    state = textFieldState,
                    modifier = Modifier.fillMaxWidth(),
                    isError = error != null,
                    supportingText = error?.let { message -> ({ Text(message) }) },
                    placeholder = item.textPlaceholder?.let { placeholder -> ({ Text(placeholder) }) },
                    lineLimits =
                        if (item.multiline) {
                            TextFieldLineLimits.MultiLine(
                                minHeightInLines = 4,
                                maxHeightInLines = 12,
                            )
                        } else {
                            TextFieldLineLimits.SingleLine
                        },
                )
            }
            SettingsDialogButtons(onDismiss) {
                // MetroLoop: T163
                TextButton(
                    enabled = error == null,
                    onClick = {
                        item.onTextChanged?.invoke(textFieldState.text.toString())
                        onSettingValueChanged()
                        onDismiss()
                    },
                    shapes = ButtonDefaults.shapes(),
                ) { Text(stringResource(Res.string.done)) }
            }
        }
    }
}

@Composable
internal fun SettingsConfirmationDialog(
    item: SettingsItemRegistration,
    onDismiss: () -> Unit,
    onSettingValueChanged: () -> Unit,
) {
    SettingsConfirmDialog(
        title = item.title,
        message = item.confirmationMessage,
        confirmLabel = item.valueLabel ?: stringResource(Res.string.clear),
        onConfirm = {
            item.onClick?.invoke()
            onSettingValueChanged()
        },
        onDismiss = onDismiss,
    )
}

@Composable
internal fun SettingsConfirmDialog(
    title: String,
    message: String?,
    confirmLabel: String,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    SettingsDialogSurface(onDismiss) {
        Column(
            modifier = Modifier.settingsDialogPadding(), // MetroLoop: T163
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            SettingsDialogTitle(title, MaterialTheme.typography.headlineSmallEmphasized) // MetroLoop: T163
            message?.takeIf { it.isNotBlank() }?.let {
                Text(it, style = MaterialTheme.typography.bodyLarge)
            }
            SettingsDialogButtons(onDismiss, 8.dp) {
                // MetroLoop: T163
                DialogActionButton(
                    onClick = {
                        onConfirm()
                        onDismiss()
                    },
                ) {
                    Text(confirmLabel)
                }
            }
        }
    }
}

/** MetroLoop: T163 the drawn dialog brings its own room around the content. */
@Composable
private fun Modifier.settingsDialogPadding(): Modifier = if (LocalDialogLook.current != null) this else padding(24.dp)

/** MetroLoop: T163 the style's dialog title in Mural and Slate. */
@Composable
private fun SettingsDialogTitle(
    title: String,
    classic: TextStyle = MaterialTheme.typography.headlineSmall,
) {
    Text(title, style = LocalDialogLook.current?.let { dialogTitleStyle(it) } ?: classic)
}

/** MetroLoop: T163 Cancel and [confirm]: equal buttons in Mural and Slate, else at the end of the row. */
@Composable
private fun SettingsDialogButtons(
    onDismiss: () -> Unit,
    classicGap: Dp = 0.dp,
    confirm: @Composable () -> Unit,
) {
    val cancel = @Composable {
        TextButton(onClick = onDismiss, shapes = ButtonDefaults.shapes()) { Text(stringResource(Res.string.cancel)) }
    }
    val look = LocalDialogLook.current
    if (look != null) {
        DialogLookButtons(look, cancel, confirm, top = 4.dp)
    } else {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(classicGap, Alignment.End),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            cancel()
            confirm()
        }
    }
}
