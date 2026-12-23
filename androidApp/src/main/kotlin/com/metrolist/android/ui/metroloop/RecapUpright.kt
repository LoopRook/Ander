/*
 * MetroLoop (Metrolist fork), GPL-3.0.
 * T136: Ander's recap is drawn for a phone held upright, so the screen stays upright while it is open (the owner's decision).
 */

package com.metrolist.android.ui.metroloop

import android.app.Activity
import android.content.pm.ActivityInfo
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.ui.platform.LocalContext
import com.metrolist.android.extensions.findActivity
import com.metrolist.shared.ui.LocalIsTv
import com.metrolist.shared.ui.metroloop.home.LocalHomeLook

/** Only for Ander's own story: Metrolist's Wrapped has a layout for each way, and a TV does not turn. */
@Composable
internal fun RecapStaysUpright() {
    val activity = LocalContext.current.findActivity()
    val lock = LocalHomeLook.current != null && !LocalIsTv.current
    DisposableEffect(activity, lock) {
        val unlock = if (lock) activity?.lockUpright() else null
        onDispose { unlock?.invoke() }
    }
}

/** Holds the screen upright until the returned function is called, which puts back what was asked for before. */
internal fun Activity.lockUpright(): () -> Unit {
    val before = requestedOrientation
    requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
    return { requestedOrientation = before }
}

/**
 * The player's own lock, for a video on the whole screen. It only ends what it began: the player is made when the first song
 * starts, which can happen inside the story, and must not let the story's screen turn.
 */
internal fun Activity.holdSideways(hold: Boolean) {
    if (hold) {
        requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE
    } else if (requestedOrientation == ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE) {
        requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
    }
}
