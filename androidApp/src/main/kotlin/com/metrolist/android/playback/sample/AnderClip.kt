/*
 * MetroLoop (Metrolist fork), GPL-3.0.
 * T103: the debug-build-only AnderClip log for web clip steps. Release builds pass the silent default. No song names, ids
 * or links are ever logged.
 */

package com.metrolist.android.playback.sample

import android.os.SystemClock
import android.util.Log
import com.metrolist.android.BuildConfig
import com.metrolist.shared.ui.metroloop.home.sound.ClipTrace

internal object AnderClip {
    val trace =
        if (BuildConfig.DEBUG) {
            ClipTrace(
                nowMs = SystemClock::elapsedRealtime,
                sink = { line -> Log.d("AnderClip", line) },
            )
        } else {
            ClipTrace()
        }
}
