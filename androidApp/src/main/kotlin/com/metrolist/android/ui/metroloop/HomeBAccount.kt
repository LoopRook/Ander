/*
 * MetroLoop (Metrolist fork), GPL-3.0.
 * T49: the account menu's extra rows while style B is on: Listen Together (when enabled), Devtools (when unlocked) and
 * Recognition, each doing what its Metrolist top bar button does. History is the menu's own row.
 * T155: on an upright phone the menu is a bottom sheet with the same places in it.
 */

package com.metrolist.android.ui.metroloop

import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.SheetValue
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import com.metrolist.android.ui.menu.MediaMenuBottomSheet
import com.metrolist.shared.BuildConfig
import com.metrolist.shared.auth.AuthManager
import com.metrolist.shared.generated.resources.Res
import com.metrolist.shared.generated.resources.devtools_title
import com.metrolist.shared.generated.resources.listen_together
import com.metrolist.shared.generated.resources.recognition
import com.metrolist.shared.settings.Settings
import com.metrolist.shared.ui.components.PlayerMenuAction
import com.metrolist.shared.ui.components.rememberModalSheetState
import com.metrolist.shared.ui.icons.MetrolistIcons
import com.metrolist.shared.ui.metroloop.home.HomeLook
import com.metrolist.shared.ui.metroloop.home.b.HomeBMenuRow
import com.metrolist.shared.ui.metroloop.home.b.homeBAccountMenuExtras
import com.metrolist.shared.ui.metroloop.page.AccountSheetActions
import com.metrolist.shared.ui.metroloop.page.AccountSheetContent
import com.metrolist.shared.ui.metroloop.page.AccountSheetState
import com.metrolist.shared.ui.navigation.Navigator
import com.metrolist.shared.ui.navigation.Screen
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.stringResource

@Composable
internal fun rememberHomeBAccountExtras(navigator: Navigator): (@Composable ColumnScope.((() -> Unit) -> Unit) -> Unit)? {
    val listenTogether = stringResource(Res.string.listen_together)
    val devtools = stringResource(Res.string.devtools_title)
    val recognition = stringResource(Res.string.recognition)
    val rows = ArrayList<HomeBMenuRow>(3)
    if (Settings.shared.listenTogetherEnabled) {
        rows += HomeBMenuRow(listenTogether, MetrolistIcons.Outlined.Group) { navigator.navigate(Screen.ListenTogether) }
    }
    if (Settings.shared.devtoolsUnlocked) {
        rows += HomeBMenuRow(devtools, MetrolistIcons.Outlined.Settings) { navigator.navigate(Screen.Devtools) }
    }
    rows += HomeBMenuRow(recognition, MetrolistIcons.Rounded.Mic) { navigator.navigate(Screen.Recognition) }
    return homeBAccountMenuExtras(rows)
}

/** T155: the account menu of Mural and Slate on an upright phone. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun AccountSheet(
    look: HomeLook,
    navigator: Navigator,
    onDismiss: () -> Unit,
    onLogOut: () -> Unit,
) {
    val auth = remember { AuthManager() }
    val sheet = rememberModalSheetState(enabledValues = setOf(SheetValue.Hidden, SheetValue.Expanded))
    val scope = rememberCoroutineScope()

    fun place(screen: Screen): () -> Unit = { navigator.navigate(screen) }
    val recognition =
        PlayerMenuAction(MetrolistIcons.Rounded.Mic, stringResource(Res.string.recognition), onClick = place(Screen.Recognition))
    val together =
        PlayerMenuAction(MetrolistIcons.Outlined.Group, stringResource(Res.string.listen_together), onClick = place(Screen.ListenTogether))
    val devtools =
        PlayerMenuAction(MetrolistIcons.Outlined.Settings, stringResource(Res.string.devtools_title), onClick = place(Screen.Devtools))
    MediaMenuBottomSheet(onDismissRequest = onDismiss, sheetState = sheet) {
        AccountSheetContent(
            look = look,
            state =
                AccountSheetState(
                    isSignedIn = auth.isLoggedIn,
                    name = auth.accountName.takeIf(String::isNotBlank),
                    line = auth.accountChannelHandle.ifBlank { auth.accountEmail }.takeIf(String::isNotBlank),
                    picture = auth.accountThumbnail.takeIf(String::isNotBlank),
                    version = BuildConfig.APP_VERSION,
                ),
            actions =
                AccountSheetActions(
                    signIn = place(Screen.Login),
                    switchChannel = place(Screen.SwitchChannel),
                    history = place(Screen.History),
                    statistics = place(Screen.Statistics),
                    integrations = place(Screen.Integrations),
                    settings = place(Screen.Settings),
                    tokenLogin = place(Screen.TokenLogin),
                    logOut = onLogOut,
                    places = listOfNotNull(recognition, together.takeIf { Settings.shared.listenTogetherEnabled }),
                    more = listOfNotNull(devtools.takeIf { Settings.shared.devtoolsUnlocked }),
                ),
            leaveFor = { action ->
                scope.launch {
                    sheet.hide()
                    onDismiss()
                    action()
                }
            },
        )
    }
}
