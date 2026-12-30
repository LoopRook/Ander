/*
 * MetroLoop (Metrolist fork), GPL-3.0.
 * T155: the account menu of Mural and Slate, the same bottom sheet the song menu is (owner, option A). The places you go
 * to are its tiles, the rest are rows. It is drawn with the menu look's own pieces.
 */

package com.metrolist.shared.ui.metroloop.page

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.metrolist.shared.generated.resources.Res
import com.metrolist.shared.generated.resources.account_login_with_token
import com.metrolist.shared.generated.resources.account_login_with_token_hint
import com.metrolist.shared.generated.resources.account_logout_confirm
import com.metrolist.shared.generated.resources.account_logout_message
import com.metrolist.shared.generated.resources.account_menu_title
import com.metrolist.shared.generated.resources.account_sign_in
import com.metrolist.shared.generated.resources.account_user_icon
import com.metrolist.shared.generated.resources.action_logout
import com.metrolist.shared.generated.resources.cancel
import com.metrolist.shared.generated.resources.integrations
import com.metrolist.shared.generated.resources.menu_history
import com.metrolist.shared.generated.resources.settings
import com.metrolist.shared.generated.resources.statistics
import com.metrolist.shared.generated.resources.switch_youtube_channel
import com.metrolist.shared.ui.components.AlertDialog
import com.metrolist.shared.ui.components.PlayerMenuAction
import com.metrolist.shared.ui.components.PlayerMenuActionGroup
import com.metrolist.shared.ui.components.PlayerMenuPrimaryActions
import com.metrolist.shared.ui.components.PopupVisibility
import com.metrolist.shared.ui.components.images.AsyncImage
import com.metrolist.shared.ui.icons.MetrolistIcons
import com.metrolist.shared.ui.metroloop.home.HomeLook
import com.metrolist.shared.ui.metroloop.menu.LocalMenuLook
import com.metrolist.shared.ui.metroloop.menu.menuGap
import com.metrolist.shared.ui.metroloop.menu.menuSide
import com.metrolist.shared.ui.utils.rememberCopyAppDiagnostics
import org.jetbrains.compose.resources.stringResource

class AccountSheetState(
    val isSignedIn: Boolean,
    val name: String?,
    val line: String?,
    val picture: String?,
    /** The app's version; home-style code never asks the build itself. */
    val version: String,
)

/** Everything runs after the sheet has gone. */
class AccountSheetActions(
    val signIn: () -> Unit,
    val switchChannel: () -> Unit,
    val history: () -> Unit,
    val statistics: () -> Unit,
    val integrations: () -> Unit,
    val settings: () -> Unit,
    val tokenLogin: () -> Unit,
    val logOut: () -> Unit,
    /** Recognition, and Listen Together when it is turned on: more places among the tiles. */
    val places: List<PlayerMenuAction>,
    /** Rows of their own, above signing in and out. */
    val more: List<PlayerMenuAction>,
)

/** The sheet's content. [leaveFor] closes the sheet and then does what was tapped. */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun AccountSheetContent(
    look: HomeLook,
    state: AccountSheetState,
    actions: AccountSheetActions,
    leaveFor: (() -> Unit) -> Unit,
) {
    var asksToLogOut by remember { mutableStateOf(false) }

    fun PlayerMenuAction.leaving() = copy(onClick = { leaveFor(onClick) })

    Column(Modifier.fillMaxWidth()) {
        val kit = rememberPageKit(LocalMenuLook.current ?: look)
        AccountHeader(kit, state) { leaveFor(if (state.isSignedIn) actions.switchChannel else actions.signIn) }
        val group = Modifier.padding(start = menuSide(16.dp), end = menuSide(16.dp), bottom = menuGap(12.dp))
        PlayerMenuPrimaryActions(
            listOf(
                PlayerMenuAction(MetrolistIcons.Filled.MusicHistory, stringResource(Res.string.menu_history)) { leaveFor(actions.history) },
                PlayerMenuAction(MetrolistIcons.Filled.SsidChart, stringResource(Res.string.statistics)) { leaveFor(actions.statistics) },
            ) + actions.places.map { it.leaving() },
            group,
        )
        PlayerMenuActionGroup(
            buildList {
                add(
                    PlayerMenuAction(
                        MetrolistIcons.Outlined.Api,
                        stringResource(Res.string.integrations),
                    ) { leaveFor(actions.integrations) },
                )
                add(PlayerMenuAction(MetrolistIcons.Outlined.Settings, stringResource(Res.string.settings)) { leaveFor(actions.settings) })
                addAll(actions.more.map { it.leaving() })
                val token = if (state.isSignedIn) Res.string.account_login_with_token_hint else Res.string.account_login_with_token
                add(PlayerMenuAction(MetrolistIcons.Outlined.Token, stringResource(token)) { leaveFor(actions.tokenLogin) })
                if (state.isSignedIn) {
                    add(
                        PlayerMenuAction(MetrolistIcons.AutoMirrored.Outlined.Logout, stringResource(Res.string.action_logout)) {
                            asksToLogOut = true
                        },
                    )
                }
            },
            group,
        )
        val copyDiagnostics = rememberCopyAppDiagnostics(isSignedIn = state.isSignedIn)
        Box(
            Modifier.fillMaxWidth().clickable(role = Role.Button, onClick = copyDiagnostics).heightIn(min = 48.dp),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                stringResource(Res.string.account_menu_title, state.version),
                style = kit.text(13f, kit.look.inkSoft),
                textAlign = TextAlign.Center,
            )
        }
        PopupVisibility(visible = asksToLogOut) {
            AlertDialog(
                onDismissRequest = { asksToLogOut = false },
                title = { Text(stringResource(Res.string.account_logout_confirm)) },
                text = { Text(stringResource(Res.string.account_logout_message)) },
                confirmButton = {
                    TextButton(
                        onClick = {
                            asksToLogOut = false
                            leaveFor(actions.logOut)
                        },
                        shapes = ButtonDefaults.shapes(),
                    ) { Text(stringResource(Res.string.action_logout), color = MaterialTheme.colorScheme.error) }
                },
                dismissButton = {
                    TextButton(
                        onClick = { asksToLogOut = false },
                        shapes = ButtonDefaults.shapes(),
                    ) { Text(stringResource(Res.string.cancel)) }
                },
            )
        }
    }
}

/** Your picture and name. A tap switches the channel, or signs in. */
@Composable
private fun AccountHeader(
    kit: PageKit,
    state: AccountSheetState,
    onClick: () -> Unit,
) {
    val picture = if (kit.slate) RectangleShape else CircleShape
    val label = stringResource(Res.string.account_user_icon)
    val name = state.name?.takeIf { state.isSignedIn }
    Row(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp)
            .clip(RoundedCornerShape(if (kit.slate) 2.dp else 32.dp))
            .clickable(role = Role.Button, onClick = onClick)
            .padding(start = 8.dp, end = 8.dp, top = 4.dp, bottom = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Box(
            Modifier
                .size(64.dp)
                .clip(picture)
                .background(kit.look.panelDark)
                .semantics { contentDescription = label },
            contentAlignment = Alignment.Center,
        ) {
            val ink = kit.onDarkPanel().ink
            when {
                state.isSignedIn && state.picture != null -> AsyncImage(url = state.picture, modifier = Modifier.fillMaxSize())
                name != null -> Text(name.first().uppercase(), style = kit.title(kit.big(26f), ink, 0f))
                else -> Icon(MetrolistIcons.Outlined.AccountCircle, contentDescription = null, tint = ink, modifier = Modifier.size(32.dp))
            }
        }
        Column(Modifier.weight(1f)) {
            Text(
                name ?: stringResource(if (state.isSignedIn) Res.string.account_user_icon else Res.string.account_sign_in),
                Modifier.semantics { heading() },
                // Mural's name is too small for its title typeface, as in the song menu.
                style =
                    if (kit.slate) {
                        kit.title(
                            22.sp,
                            kit.look.ink,
                            -0.04f,
                            line = 1.2f,
                        )
                    } else {
                        kit.text(20f, kit.look.ink, FontWeight.ExtraBold)
                    },
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (state.isSignedIn) {
                state.line?.let { Text(it, style = kit.text(13f, kit.look.inkSoft), maxLines = 1, overflow = TextOverflow.Ellipsis) }
                Text(stringResource(Res.string.switch_youtube_channel), style = kit.text(13f, kit.look.inkSoft))
            }
        }
    }
}
