/*
 * MetroLoop (Metrolist fork), GPL-3.0.
 * T147: whether an accessibility tool is on that needs the player's controls to stay on screen: a screen reader, switch
 * access, voice access. A password manager is an accessibility service too, but needs nothing here.
 */

package com.metrolist.android.ui.metroloop

import android.accessibilityservice.AccessibilityServiceInfo
import android.os.Build
import android.view.accessibility.AccessibilityManager
import androidx.annotation.RequiresApi
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext

/** What one accessibility service says about itself. [declaredTool] is null before Android 12, which does not say. */
internal data class AccessibilityHelper(
    val declaredTool: Boolean?,
    val feedbackType: Int,
    val flags: Int,
)

/** Before Android 12 a service that speaks, writes braille or reads the hardware buttons counts as a tool. */
internal fun needsSteadyControls(
    touchExploration: Boolean,
    helpers: List<AccessibilityHelper>,
): Boolean =
    touchExploration ||
        helpers.any {
            it.declaredTool
                ?: (it.feedbackType and SPEAKS_OR_BRAILLE != 0 || it.flags and AccessibilityServiceInfo.FLAG_REQUEST_FILTER_KEY_EVENTS != 0)
        }

private const val SPEAKS_OR_BRAILLE = AccessibilityServiceInfo.FEEDBACK_SPOKEN or AccessibilityServiceInfo.FEEDBACK_BRAILLE

private fun AccessibilityManager.helpers(): List<AccessibilityHelper> =
    getEnabledAccessibilityServiceList(AccessibilityServiceInfo.FEEDBACK_ALL_MASK).orEmpty().map {
        AccessibilityHelper(
            declaredTool = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) it.isAccessibilityTool else null,
            feedbackType = it.feedbackType,
            flags = it.flags,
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
        val stopServices = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) manager.watchServices(update) else null
        update()
        onDispose {
            manager.removeAccessibilityStateChangeListener(anyListener)
            stopServices?.invoke()
        }
    }
    return needsSteadyControls(touchExploration, helpers)
}

/** Android 13 also tells when a second service comes on. Returns what stops the watching. */
@RequiresApi(Build.VERSION_CODES.TIRAMISU)
private fun AccessibilityManager.watchServices(onChange: () -> Unit): () -> Unit {
    val listener = AccessibilityManager.AccessibilityServicesStateChangeListener { onChange() }
    addAccessibilityServicesStateChangeListener(listener)
    return { removeAccessibilityServicesStateChangeListener(listener) }
}
