/*
 * MetroLoop (Metrolist fork), GPL-3.0.
 * T163: what Mural and Slate show while Home, Search and Library are all turned off: why the app is empty, and the button
 * to Settings. The account circle stays where the other pages have it. The page comes and goes with the tabs.
 */

package com.metrolist.android.ui.metroloop

import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.navigation3.runtime.NavKey
import com.metrolist.android.LocalAppAccountButton
import com.metrolist.android.ui.resolveAndPersistStartupScreen
import com.metrolist.shared.generated.resources.Res
import com.metrolist.shared.generated.resources.metroloop_tabs_hidden
import com.metrolist.shared.generated.resources.metroloop_tabs_hidden_line
import com.metrolist.shared.generated.resources.metroloop_tabs_open_settings
import com.metrolist.shared.settings.Settings
import com.metrolist.shared.ui.metroloop.home.HomeLook
import com.metrolist.shared.ui.metroloop.page.PageBackground
import com.metrolist.shared.ui.metroloop.page.PageList
import com.metrolist.shared.ui.metroloop.page.PageMessage
import com.metrolist.shared.ui.metroloop.page.rememberPageKit
import com.metrolist.shared.ui.navigation.Navigator
import com.metrolist.shared.ui.navigation.Screen
import org.jetbrains.compose.resources.stringResource

internal fun everyTabHidden(): Boolean = Settings.shared.run { !showBottomNavHome && !showBottomNavSearch && !showBottomNavLibrary }

@Composable
internal fun HiddenTabsPage(
    look: HomeLook,
    onOpenSettings: () -> Unit,
) {
    val kit = rememberPageKit(look)
    val accountButton = LocalAppAccountButton.current
    val bottom = openedPageBottom(searches = false)
    PageBackground(kit) {
        PageList(kit, rememberLazyListState(), bottom) {
            item(key = "top") {
                Row(
                    Modifier.fillMaxWidth().heightIn(min = 56.dp).padding(end = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Spacer(Modifier.weight(1f))
                    accountButton(Modifier)
                }
            }
            item(key = "hidden") {
                PageMessage(
                    kit = kit,
                    title = stringResource(Res.string.metroloop_tabs_hidden),
                    line = stringResource(Res.string.metroloop_tabs_hidden_line),
                    button = stringResource(Res.string.metroloop_tabs_open_settings),
                    onClick = onOpenSettings,
                )
            }
        }
    }
}

/** Leaving Settings with every tab off lands on [HiddenTabsPage]; with a tab turned back on, on the start page. */
@Composable
internal fun FollowHiddenTabs(
    navigator: Navigator,
    current: NavKey?,
) {
    val tabsHidden = everyTabHidden()
    var previous by remember { mutableStateOf(current) }
    LaunchedEffect(current, tabsHidden) {
        val fromSettings = previous is Screen.Settings || previous is Screen.SettingsPage
        previous = current
        val onTab = current == Screen.Home || current == Screen.Search || current == Screen.Library
        val leave = if (tabsHidden) fromSettings && onTab else current == Screen.EasterEgg
        if (!leave) return@LaunchedEffect
        val target = resolveAndPersistStartupScreen()
        if (target == current) return@LaunchedEffect
        navigator.state.startRoute = target
        navigator.navigate(target)
    }
}
