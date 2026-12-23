/*
 * MetroLoop (Metrolist fork), GPL-3.0.
 * T136: each opening of the recap starts at its first page.
 */

package com.metrolist.shared.ui.metroloop.recap

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.rememberSaveable

/**
 * Saves the value and not the state that holds it. Within one process Android hands back the very object that was saved, and
 * taking the old screen down would still mark that one as left.
 */
private val LeftSaver = Saver<MutableState<Boolean>, Boolean>(save = { it.value }, restore = { mutableStateOf(it) })

/**
 * Forgets what [content] saved once the story was closed. The navigator keeps a closed page's state for its forward history, so
 * the story would open again on the page it was left at, with its music already "started".
 *
 * Android saves the state of an open story before it takes the screen down, to turn it or to free memory; then nothing is marked
 * as left here, and the story comes back where it was.
 */
@Composable
internal fun FreshEachOpening(
    /** Off on Metrolist's own look, which keeps its page. */
    enabled: Boolean = true,
    content: @Composable () -> Unit,
) {
    val left = rememberSaveable(saver = LeftSaver) { mutableStateOf(false) }
    val opening = rememberSaveable { mutableIntStateOf(0) }
    remember {
        if (left.value) {
            left.value = false
            opening.intValue++
        }
        opening
    }
    DisposableEffect(enabled) { onDispose { left.value = enabled } }
    key(opening.intValue) { content() }
}
