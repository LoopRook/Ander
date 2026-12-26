// MetroLoop (Metrolist fork), GPL-3.0.
package com.metrolist.shared.ui.metroloop.recap

import android.content.Context
import android.media.AudioManager
import android.view.accessibility.AccessibilityManager
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import com.metrolist.shared.youtube.playback.AndroidContextProvider

// Android refuses the audio focus during a phone call, but not during a call in another app; the audio mode knows both.
internal actual fun isPhoneBusy(): Boolean {
    val audio = AndroidContextProvider.applicationContext.getSystemService(Context.AUDIO_SERVICE) as AudioManager
    return audio.mode != AudioManager.MODE_NORMAL
}

// T148: the same question as the player's (AndroidPlayerPlatform).
@Composable
internal actual fun isScreenReaderOn(): Boolean {
    val context = LocalContext.current
    val manager = remember(context) { context.getSystemService(AccessibilityManager::class.java) }
    var on by remember(manager) { mutableStateOf(manager?.isTouchExplorationEnabled == true) }
    DisposableEffect(manager) {
        val listener = AccessibilityManager.TouchExplorationStateChangeListener { on = it }
        manager?.addTouchExplorationStateChangeListener(listener)
        on = manager?.isTouchExplorationEnabled == true
        onDispose { manager?.removeTouchExplorationStateChangeListener(listener) }
    }
    return on
}
