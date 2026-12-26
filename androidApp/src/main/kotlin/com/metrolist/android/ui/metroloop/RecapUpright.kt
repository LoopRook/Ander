/*
 * MetroLoop (Metrolist fork), GPL-3.0.
 * T136: Ander's recap is drawn for a phone held upright, so the screen stays upright while it is open (the owner's decision).
 * T148: and it stays on while the story plays.
 */

package com.metrolist.android.ui.metroloop

import android.app.Activity
import android.content.pm.ActivityInfo
import android.view.View
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.metrolist.android.extensions.findActivity
import com.metrolist.shared.ui.LocalIsTv
import com.metrolist.shared.ui.metroloop.home.LocalHomeLook
import java.util.WeakHashMap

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

/**
 * Keeps the screen on while [awake]. It asks through a view of its own: the app itself keeps the screen on for the player and for an
 * import through the window's main view (MetrolistApp), and the two must not take back what the other asked for.
 */
@Composable
internal fun RecapStaysAwake(awake: Boolean) {
    AndroidView(factory = { View(it) }, modifier = Modifier.size(0.dp)) { it.keepScreenOn = awake }
}

/** Holds the screen upright until the returned function is called, which puts back what was asked for before. */
internal fun Activity.lockUpright(): () -> Unit {
    val before = requestedOrientation
    requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
    return {
        // Under a video on the whole screen the story only takes back what it asked for; the video ends by itself.
        if (this in beforeVideo) beforeVideo[this] = before else requestedOrientation = before
    }
}

/** What a video on the whole screen goes back to when it ends. */
private val beforeVideo = WeakHashMap<Activity, Int>()

/**
 * The player's own lock, for a video on the whole screen. It only ends what it began: the player is made when the first song
 * starts, which can happen inside the story, and must not let the story's screen turn.
 */
internal fun Activity.holdSideways(hold: Boolean) {
    if (hold) {
        if (requestedOrientation != ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE) beforeVideo[this] = requestedOrientation
        requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE
    } else {
        val before = beforeVideo.remove(this) ?: ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
        if (requestedOrientation == ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE) requestedOrientation = before
    }
}
