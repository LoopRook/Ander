/*
 * MetroLoop (Metrolist fork), GPL-3.0.
 * T147: whether an accessibility tool is on that needs the player's controls to stay on screen: a screen reader, switch
 * access, voice access. A password manager is an accessibility service too, but needs nothing here. From Android 12 on a service
 * says which of the two it is; before that nobody can tell, so any service keeps the controls.
 */

package com.metrolist.android.ui.metroloop

import android.accessibilityservice.AccessibilityServiceInfo
import android.content.Context
import android.database.ContentObserver
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.view.accessibility.AccessibilityManager
import androidx.annotation.RequiresApi
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.LifecycleResumeEffect

/** What one accessibility service says about itself. [declaredTool] is null before Android 12, which does not say. */
internal data class AccessibilityHelper(
    val declaredTool: Boolean?,
    val feedbackType: Int,
)

/** When in doubt the controls stay: a service that does not say what it is counts, and so does one that speaks or writes braille. */
internal fun needsSteadyControls(
    touchExploration: Boolean,
    helpers: List<AccessibilityHelper>,
): Boolean =
    touchExploration ||
        helpers.any { it.declaredTool != false || it.feedbackType and SPEAKS_OR_BRAILLE != 0 }

private const val SPEAKS_OR_BRAILLE = AccessibilityServiceInfo.FEEDBACK_SPOKEN or AccessibilityServiceInfo.FEEDBACK_BRAILLE

private fun AccessibilityManager.helpers(): List<AccessibilityHelper> =
    getEnabledAccessibilityServiceList(AccessibilityServiceInfo.FEEDBACK_ALL_MASK).orEmpty().map {
        AccessibilityHelper(
            declaredTool = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) it.isAccessibilityTool else null,
            feedbackType = it.feedbackType,
        )
    }

/** [needsSteadyControls] for this phone, kept up to date while a service is turned on or off. */
@Composable
internal fun rememberNeedsSteadyControls(touchExploration: Boolean): Boolean {
    val context = LocalContext.current
    val manager = remember(context) { context.getSystemService(AccessibilityManager::class.java) }
    var helpers by remember(manager) { mutableStateOf(manager?.helpers().orEmpty()) }
    DisposableEffect(manager) {
        if (manager == null) return@DisposableEffect onDispose {}
        val update = { helpers = manager.helpers() }
        val anyListener = AccessibilityManager.AccessibilityStateChangeListener { update() }
        manager.addAccessibilityStateChangeListener(anyListener)
        val stopServices =
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                manager.watchServices(update)
            } else {
                context.watchServiceSetting(update)
            }
        update()
        onDispose {
            manager.removeAccessibilityStateChangeListener(anyListener)
            stopServices()
        }
    }
    // Coming back from the settings, whatever the listeners said.
    LifecycleResumeEffect(manager) {
        helpers = manager?.helpers().orEmpty()
        onPauseOrDispose {}
    }
    return needsSteadyControls(touchExploration, helpers)
}

/**
 * Before Android 13 the system tells an app only when the first service comes on and the last one leaves, so the setting that names the
 * services is watched. The service itself starts a little after its name is written: look again then. Returns what stops the watching.
 */
internal fun Context.watchServiceSetting(onChange: () -> Unit): () -> Unit {
    val handler = Handler(Looper.getMainLooper())
    val again = Runnable { onChange() }
    val observer =
        object : ContentObserver(handler) {
            override fun onChange(selfChange: Boolean) {
                onChange()
                handler.removeCallbacks(again)
                SERVICE_START_MS.forEach { handler.postDelayed(again, it) }
            }
        }
    contentResolver.registerContentObserver(Settings.Secure.getUriFor(Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES), false, observer)
    return {
        contentResolver.unregisterContentObserver(observer)
        handler.removeCallbacks(again)
    }
}

private val SERVICE_START_MS = listOf(1_000L, 5_000L)

/** Android 13 also tells when a second service comes on. Returns what stops the watching. */
@RequiresApi(Build.VERSION_CODES.TIRAMISU)
private fun AccessibilityManager.watchServices(onChange: () -> Unit): () -> Unit {
    val listener = AccessibilityManager.AccessibilityServicesStateChangeListener { onChange() }
    addAccessibilityServicesStateChangeListener(listener)
    return { removeAccessibilityServicesStateChangeListener(listener) }
}
