// MetroLoop (Metrolist fork), GPL-3.0.
package com.metrolist.shared.ui.metroloop.recap

import android.content.Context
import android.media.AudioManager
import com.metrolist.shared.youtube.playback.AndroidContextProvider

// Android refuses the audio focus during a phone call, but not during a call in another app; the audio mode knows both.
internal actual fun isPhoneBusy(): Boolean {
    val audio = AndroidContextProvider.applicationContext.getSystemService(Context.AUDIO_SERVICE) as AudioManager
    return audio.mode != AudioManager.MODE_NORMAL
}
