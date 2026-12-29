/*
 * MetroLoop (Metrolist fork), GPL-3.0.
 * T163: Connected devices as Mural and Slate draw it: the device that plays leads in a colored card, the others are the
 * song menu's rows, and the default device and pairing stand in a group of their own below.
 */

package com.metrolist.shared.ui.metroloop.menu

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.metrolist.shared.generated.resources.Res
import com.metrolist.shared.generated.resources.available_devices
import com.metrolist.shared.generated.resources.close
import com.metrolist.shared.generated.resources.connected_devices
import com.metrolist.shared.generated.resources.device_connect_default_device
import com.metrolist.shared.generated.resources.disconnect_cast
import com.metrolist.shared.generated.resources.metroloop_devices_none_line
import com.metrolist.shared.generated.resources.metroloop_devices_none_title
import com.metrolist.shared.generated.resources.metroloop_devices_pair
import com.metrolist.shared.generated.resources.metroloop_devices_pair_line
import com.metrolist.shared.generated.resources.metroloop_devices_playing_on
import com.metrolist.shared.generated.resources.no_other_devices_nearby
import com.metrolist.shared.generated.resources.none
import com.metrolist.shared.generated.resources.scrobble_connecting
import com.metrolist.shared.settings.Settings
import com.metrolist.shared.ui.components.DropdownMenu
import com.metrolist.shared.ui.components.PlayerMenuAction
import com.metrolist.shared.ui.icons.MetrolistIcons
import com.metrolist.shared.ui.metroloop.home.HomeLook
import com.metrolist.shared.ui.metroloop.page.NowCard
import com.metrolist.shared.ui.metroloop.page.PageButton
import com.metrolist.shared.ui.metroloop.page.PageIconButton
import com.metrolist.shared.ui.metroloop.page.PageKit
import com.metrolist.shared.ui.metroloop.page.PageMessage
import com.metrolist.shared.ui.metroloop.page.rememberPageKit
import com.metrolist.shared.ui.utils.verticalScrollWithDrag
import org.jetbrains.compose.resources.stringResource

/** The device that plays. */
class PlayingDevice(
    val name: String,
    val kind: String,
    val connecting: Boolean,
    val onDisconnect: () -> Unit,
)

/** A paired device the app may play on by itself. */
class DefaultDevice(
    val id: String,
    val name: String,
)

@Composable
internal fun DevicesLookContent(
    look: HomeLook,
    playing: List<PlayingDevice>,
    available: List<PlayerMenuAction>,
    paired: List<DefaultDevice>,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
    closeModifier: Modifier = Modifier,
    /** Turns Device Connect on, or asks for the permission it needs; null where there is nothing to turn on. */
    enable: Pair<String, () -> Unit>? = null,
    onOpenIntegrations: (() -> Unit)? = null,
    /** An error and what another device is doing here. */
    status: @Composable () -> Unit = {},
) {
    val kit = rememberPageKit(look)
    Column(
        modifier.fillMaxWidth().verticalScrollWithDrag(rememberScrollState()).padding(start = 12.dp, end = 12.dp, bottom = 16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        DevicesHead(kit, onClose, closeModifier)
        playing.forEach { device ->
            NowCard(
                kit = kit,
                above = stringResource(if (device.connecting) Res.string.scrobble_connecting else Res.string.metroloop_devices_playing_on),
                name = device.name,
                below = device.kind,
                button = stringResource(Res.string.disconnect_cast),
                onClick = device.onDisconnect,
            )
        }
        if (playing.isEmpty() && available.isEmpty()) {
            // The sheet is already 12 from the screen's edge.
            PageMessage(
                kit = kit,
                title = stringResource(Res.string.metroloop_devices_none_title),
                line = stringResource(Res.string.metroloop_devices_none_line),
                top = 0.dp,
                side = menuHeadingInset(),
            )
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    stringResource(Res.string.available_devices),
                    style = menuHeadingStyle(MaterialTheme.typography.titleLarge),
                    color = look.ink,
                    modifier = Modifier.padding(start = menuHeadingInset()).semantics { heading() },
                )
                if (available.isEmpty()) {
                    Text(
                        stringResource(Res.string.no_other_devices_nearby),
                        style = kit.text(14.5f, look.inkSoft),
                        modifier = Modifier.padding(horizontal = menuHeadingInset()),
                    )
                } else {
                    MenuLookActionGroup(look, available, Modifier)
                }
            }
        }
        status()
        enable?.let { (label, onEnable) -> PageButton(kit, label, onEnable, Modifier.fillMaxWidth()) }
        DevicesTail(look, paired, onOpenIntegrations)
    }
}

@Composable
private fun DevicesHead(
    kit: PageKit,
    onClose: () -> Unit,
    closeModifier: Modifier,
) {
    Row(Modifier.fillMaxWidth().padding(start = menuHeadingInset()), verticalAlignment = Alignment.CenterVertically) {
        Text(
            stringResource(Res.string.connected_devices),
            style =
                if (kit.slate) {
                    kit.title(kit.big(22f), kit.look.ink, -0.04f, line = 1.2f)
                } else {
                    kit.title(kit.big(20f), kit.look.ink, -0.02f, line = 1.2f).copy(fontFamily = kit.textFamily)
                },
            modifier = Modifier.weight(1f).semantics { heading() },
        )
        PageIconButton(kit, MetrolistIcons.Default.Close, stringResource(Res.string.close), onClose, closeModifier)
    }
}

/** Which device plays by itself, and where a new one is paired. */
@Composable
private fun DevicesTail(
    look: HomeLook,
    paired: List<DefaultDevice>,
    onOpenIntegrations: (() -> Unit)?,
) {
    var defaultId by Settings.shared::deviceConnectDefaultDeviceId
    var choosing by remember { mutableStateOf(false) }
    val none = stringResource(Res.string.none)
    val rows =
        buildList {
            if (paired.isNotEmpty()) {
                add(
                    PlayerMenuAction(
                        icon = MetrolistIcons.Outlined.Devices,
                        title = stringResource(Res.string.device_connect_default_device),
                        description = paired.firstOrNull { it.id == defaultId }?.name ?: none,
                    ) { choosing = true },
                )
            }
            if (onOpenIntegrations != null) {
                add(
                    PlayerMenuAction(
                        icon = MetrolistIcons.Outlined.Link,
                        title = stringResource(Res.string.metroloop_devices_pair),
                        description = stringResource(Res.string.metroloop_devices_pair_line),
                        onClick = onOpenIntegrations,
                    ),
                )
            }
        }
    if (rows.isEmpty()) return
    Box {
        MenuLookActionGroup(look, rows, Modifier)
        DropdownMenu(expanded = choosing, onDismissRequest = { choosing = false }) {
            (listOf(DefaultDevice("", none)) + paired).forEach { device ->
                DropdownMenuItem(
                    text = { Text(device.name) },
                    onClick = {
                        defaultId = device.id
                        choosing = false
                    },
                )
            }
        }
    }
}
