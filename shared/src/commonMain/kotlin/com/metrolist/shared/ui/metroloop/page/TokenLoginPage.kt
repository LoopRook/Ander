/*
 * MetroLoop (Metrolist fork), GPL-3.0.
 * T163: the login token in Mural and Slate: a card that says why to keep it private, the token behind its switch, and how
 * to move it from one phone to another. Reading and saving the token stays in TokenLoginScreen.
 */

package com.metrolist.shared.ui.metroloop.page

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.error
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.metrolist.shared.generated.resources.Res
import com.metrolist.shared.generated.resources.metroloop_token_got_it
import com.metrolist.shared.generated.resources.metroloop_token_hidden
import com.metrolist.shared.generated.resources.metroloop_token_how
import com.metrolist.shared.generated.resources.metroloop_token_private
import com.metrolist.shared.generated.resources.metroloop_token_private_line
import com.metrolist.shared.generated.resources.metroloop_token_step_copy
import com.metrolist.shared.generated.resources.metroloop_token_step_paste
import com.metrolist.shared.generated.resources.save_changes
import com.metrolist.shared.generated.resources.token_login_saving
import com.metrolist.shared.generated.resources.token_login_show_token
import com.metrolist.shared.generated.resources.token_login_title
import com.metrolist.shared.ui.metroloop.home.HomeLook
import com.metrolist.shared.ui.settings.LocalSettingsLook
import com.metrolist.shared.ui.settings.SettingsLookSwitch
import com.metrolist.shared.ui.settings.SettingsSheetTheme
import org.jetbrains.compose.resources.stringResource

/** What the last save said. */
class TokenResult(
    val message: String,
    val isError: Boolean,
)

@Composable
fun TokenLoginPage(
    look: HomeLook,
    token: TextFieldState,
    shown: Boolean,
    onShownChange: (Boolean) -> Unit,
    saving: Boolean,
    result: TokenResult?,
    warned: Boolean,
    onWarned: () -> Unit,
    onSave: () -> Unit,
    onBack: () -> Unit,
    bottom: Dp,
) {
    val kit = rememberPageKit(look)
    PageBackground(kit) {
        PageList(kit, rememberLazyListState(), bottom, Modifier.imePadding()) {
            item(key = "back") { PageTopRow(kit, { if (!saving) onBack() }) }
            item(key = "title") { PageTitle(kit, stringResource(Res.string.token_login_title)) }
            item(key = "private") {
                if (warned) {
                    PageFact(kit, stringResource(Res.string.metroloop_token_private_line))
                } else {
                    NowCard(
                        kit = kit,
                        name = stringResource(Res.string.metroloop_token_private),
                        button = stringResource(Res.string.metroloop_token_got_it),
                        onClick = onWarned,
                        modifier = Modifier.padding(start = 12.dp, end = 12.dp, top = 10.dp),
                        below = stringResource(Res.string.metroloop_token_private_line),
                    )
                }
            }
            item(key = "token") {
                PageSheetBox(kit, Modifier.padding(top = 16.dp)) {
                    ShowToken(kit, shown, onShownChange)
                    TokenField(kit, token, shown, enabled = !saving, problem = result?.takeIf { it.isError }?.message)
                }
            }
            item(key = "save") {
                Column(Modifier.padding(start = kit.headSide, end = kit.headSide, top = if (kit.slate) 14.dp else 28.dp)) {
                    PageButton(
                        kit,
                        stringResource(if (saving) Res.string.token_login_saving else Res.string.save_changes),
                        onSave,
                        enabled = !saving,
                    )
                    result?.let {
                        Text(
                            it.message,
                            style = kit.text(15f, kit.look.ink, FontWeight.Bold, 1.4f),
                            modifier = Modifier.padding(top = 12.dp).semantics { liveRegion = LiveRegionMode.Polite },
                        )
                    }
                }
            }
            item(key = "how") { PageHeading(kit, stringResource(Res.string.metroloop_token_how)) }
            item(key = "steps") {
                PageSheetBox(kit) {
                    val show = stringResource(Res.string.token_login_show_token)
                    PagePoints(
                        kit,
                        listOf(
                            AnnotatedString(stringResource(Res.string.metroloop_token_step_copy, show)),
                            AnnotatedString(stringResource(Res.string.metroloop_token_step_paste, show)),
                        ),
                        marks = listOf("1.", "2."),
                    )
                }
            }
        }
    }
}

@Composable
private fun ColumnScope.ShowToken(
    kit: PageKit,
    shown: Boolean,
    onShownChange: (Boolean) -> Unit,
) {
    Row(
        Modifier
            .fillMaxWidth()
            .toggleable(value = shown, role = Role.Switch, onValueChange = onShownChange)
            .heightIn(min = 56.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            stringResource(Res.string.token_login_show_token),
            style = kit.text(16f, kit.sheet.ink, FontWeight.Bold),
            modifier = Modifier.weight(1f).padding(end = 12.dp),
        )
        CompositionLocalProvider(LocalSettingsLook provides kit.look) {
            SettingsSheetTheme(kit.look) { SettingsLookSwitch(kit.look, shown, onCheckedChange = null) }
        }
    }
}

@Composable
private fun TokenField(
    kit: PageKit,
    token: TextFieldState,
    shown: Boolean,
    enabled: Boolean,
    problem: String?,
) {
    val ink = kit.sheet.ink
    val place =
        Modifier
            .fillMaxWidth()
            .background(
                if (kit.slate) ink.copy(alpha = 0.09f) else kit.look.panel,
                RoundedCornerShape(if (kit.slate) 2.dp else 26.dp),
            ).padding(horizontal = 18.dp, vertical = 14.dp)
    if (!shown) {
        Box(place.heightIn(min = 24.dp), contentAlignment = Alignment.CenterStart) {
            Text(stringResource(Res.string.metroloop_token_hidden), style = kit.text(16f, ink))
        }
        return
    }
    val label = stringResource(Res.string.token_login_title)
    BasicTextField(
        state = token,
        enabled = enabled,
        textStyle = kit.text(15f, ink, line = 1.4f).copy(fontFamily = FontFamily.Monospace),
        cursorBrush = SolidColor(ink),
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password, autoCorrectEnabled = false),
        lineLimits = TextFieldLineLimits.MultiLine(minHeightInLines = 6, maxHeightInLines = 12),
        modifier =
            Modifier.fillMaxWidth().semantics {
                contentDescription = label
                problem?.let { error(it) }
            },
        decorator = { field -> Box(place) { field() } },
    )
}
