/*
 * MetroLoop (Metrolist fork), GPL-3.0.
 * T155: the search of an opened page (History, Liked, a playlist, a podcast show) in Mural and Slate: a row in the bottom
 * bar, and the field above the keyboard while something is typed, as on Library.
 */

package com.metrolist.android.ui.metroloop

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.unit.Dp
import com.metrolist.android.LocalMiniPlayerBottomInset
import com.metrolist.shared.ui.metroloop.home.HomeLook
import com.metrolist.shared.ui.metroloop.home.bar.SearchInHomeBar
import com.metrolist.shared.ui.metroloop.home.bar.homeBarSearchRoom

/** The room the bar takes at the bottom of an opened page, with its search row where it [searches]. */
@Composable
internal fun openedPageBottom(searches: Boolean): Dp =
    LocalMiniPlayerBottomInset.current.let { if (searches) it + homeBarSearchRoom(LocalDensity.current) else it }

/** [place] is the page's own route, which is how the bar finds its row. Draw it over the page. */
@Composable
internal fun BoxScope.OpenedPageSearch(
    look: HomeLook,
    place: Any,
    hint: String,
    query: String,
    onQueryChange: (String) -> Unit,
    shown: Boolean = true,
    /** For a search asked for from a menu: it starts with the keyboard, and is over once it is empty and nothing is typed. */
    onLeave: (() -> Unit)? = null,
) {
    var typing by rememberSaveable { mutableStateOf(onLeave != null) }
    val leave by rememberUpdatedState(onLeave)
    LaunchedEffect(typing, query.isEmpty()) { if (!typing && query.isEmpty()) leave?.invoke() }
    val focus = remember { FocusRequester() }
    val focusManager = LocalFocusManager.current
    val stopTyping = {
        focusManager.clearFocus(force = true)
        typing = false
    }
    SearchInHomeBar(
        place = place,
        shown = shown && !typing,
        hint = hint,
        text = query,
        onOpen = { typing = true },
        onClear = if (query.isNotEmpty()) ({ onQueryChange("") }) else null,
    )
    // Back ends the search before it leaves the page.
    BackHandler(enabled = shown && !typing && query.isNotEmpty()) { onQueryChange("") }
    HomeSearchOverlay(
        look = look,
        typing = typing && shown,
        query = query,
        hint = hint,
        onQueryChange = onQueryChange,
        onSearch = { stopTyping() },
        onBack = {
            stopTyping()
            onQueryChange("")
        },
        onKeyboardGone = { typing = false },
        focusRequester = focus,
    )
}
