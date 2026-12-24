/*
 * MetroLoop (Metrolist fork), GPL-3.0.
 * T114: the search field of Mural and Slate, right above the keyboard while something is being typed.
 */

package com.metrolist.android.ui.metroloop

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.unit.dp
import com.metrolist.android.LocalMiniPlayerBottomInset
import com.metrolist.shared.ui.metroloop.home.HomeLook
import com.metrolist.shared.ui.metroloop.home.bar.HomeSearchField

/**
 * Takes the keyboard as soon as [typing] starts. When the keyboard is put away, [onKeyboardGone] hands the search back to
 * the bar's row; with a hardware keyboard there is nothing to put away and the field stays until it is left.
 */
@Composable
internal fun BoxScope.HomeSearchOverlay(
    look: HomeLook,
    typing: Boolean,
    query: String,
    hint: String,
    onQueryChange: (String) -> Unit,
    onSearch: (String) -> Unit,
    onBack: () -> Unit,
    onKeyboardGone: () -> Unit,
    focusRequester: FocusRequester,
    onMicrophone: (() -> Unit)? = null,
    sideways: Boolean = false, // MetroLoop: T138
) {
    val ime = with(LocalDensity.current) { WindowInsets.ime.getBottom(this).toDp() }
    val keyboard = LocalSoftwareKeyboardController.current
    val keyboardShown = ime > 0.dp
    val latestGone by rememberUpdatedState(onKeyboardGone)
    var keyboardSeen by remember(typing) { mutableStateOf(false) }
    // The keyboard takes the first Back itself; this one is for a hardware keyboard, and for the moment in between.
    BackHandler(enabled = typing, onBack = onKeyboardGone)
    LaunchedEffect(typing, keyboardShown) {
        if (!typing) return@LaunchedEffect
        if (keyboardShown) {
            keyboardSeen = true
        } else if (keyboardSeen) {
            latestGone()
        }
    }
    AnimatedVisibility(
        visible = typing,
        enter = fadeIn(),
        exit = fadeOut(),
        modifier =
            Modifier
                .align(Alignment.BottomCenter)
                .padding(start = 12.dp, end = 12.dp, bottom = maxOf(ime, LocalMiniPlayerBottomInset.current) + 8.dp),
    ) {
        LaunchedEffect(typing) {
            if (typing) {
                focusRequester.requestFocus()
                keyboard?.show()
            }
        }
        HomeSearchField(
            look = look,
            query = query,
            hint = hint,
            onQueryChange = onQueryChange,
            onSearch = onSearch,
            onBack = onBack,
            focusRequester = focusRequester,
            onMicrophone = onMicrophone,
            sideways = sideways,
        )
    }
}
