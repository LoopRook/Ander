package com.metrolist.shared.ui.settings

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import com.metrolist.shared.generated.resources.Res
import com.metrolist.shared.generated.resources.metroloop_app_icon_black_and_white
import com.metrolist.shared.generated.resources.metroloop_app_icon_blue
import com.metrolist.shared.generated.resources.metroloop_app_icon_coral_on_navy
import com.metrolist.shared.generated.resources.metroloop_app_icon_forest
import com.metrolist.shared.generated.resources.metroloop_app_icon_lilac
import com.metrolist.shared.generated.resources.metroloop_app_icon_paper
import com.metrolist.shared.generated.resources.metroloop_app_icon_red
import com.metrolist.shared.generated.resources.metroloop_app_icon_red_at_night
import com.metrolist.shared.settings.Settings
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource
import platform.Foundation.NSNotificationCenter
import platform.Foundation.NSOperationQueue
import platform.UIKit.UIApplication
import platform.UIKit.UIApplicationDidBecomeActiveNotification
import platform.UIKit.alternateIconName
import platform.UIKit.setAlternateIconName
import platform.UIKit.supportsAlternateIcons

private enum class IosAppIcon(
    val label: StringResource,
) {
    RED_AT_NIGHT(Res.string.metroloop_app_icon_red_at_night),
    RED(Res.string.metroloop_app_icon_red),
    BLACK_AND_WHITE(Res.string.metroloop_app_icon_black_and_white),
    PAPER(Res.string.metroloop_app_icon_paper),
    BLUE(Res.string.metroloop_app_icon_blue),
    FOREST(Res.string.metroloop_app_icon_forest),
    CORAL_ON_NAVY(Res.string.metroloop_app_icon_coral_on_navy),
    LILAC(Res.string.metroloop_app_icon_lilac),
    ;

    val assetName: String? get() = name.takeUnless { this == RED_AT_NIGHT }
}

private object IosAppIconSelection {
    private var changing = false

    fun sync() {
        val actualName = UIApplication.sharedApplication.alternateIconName
        // An icon name that no longer exists (a replaced Metrolist icon) shows the default icon, so the setting says so.
        val icon = IosAppIcon.entries.firstOrNull { it.assetName == actualName } ?: IosAppIcon.RED_AT_NIGHT
        Settings.shared.appIcon = icon.name
    }

    fun select(
        name: String,
        onError: () -> Unit,
    ) {
        val icon = IosAppIcon.entries.firstOrNull { it.name == name } ?: return
        val application = UIApplication.sharedApplication
        if (changing || !application.supportsAlternateIcons) return
        if (application.alternateIconName == icon.assetName) {
            sync()
            return
        }
        changing = true
        application.setAlternateIconName(icon.assetName) { error ->
            // UIKit may invoke completion away from the main thread.
            NSOperationQueue.mainQueue.addOperationWithBlock {
                changing = false
                sync()
                if (error != null) onError()
            }
        }
    }
}

/** Follows the icon iOS reports for as long as the app is open, whichever screen is showing. */
@Composable
internal fun IosAppIconSyncEffect() {
    DisposableEffect(Unit) {
        IosAppIconSelection.sync()
        val observer =
            NSNotificationCenter.defaultCenter.addObserverForName(
                UIApplicationDidBecomeActiveNotification,
                null,
                NSOperationQueue.mainQueue,
            ) { IosAppIconSelection.sync() }
        onDispose { NSNotificationCenter.defaultCenter.removeObserver(observer) }
    }
}

@Composable
actual fun rememberIosAppIconActions(onError: () -> Unit): IosAppIconActions {
    val latestError = rememberUpdatedState(onError)
    val supported = remember { UIApplication.sharedApplication.supportsAlternateIcons }
    val choices =
        if (supported) {
            IosAppIcon.entries.map { SettingsChoice(it.name, stringResource(it.label)) }
        } else {
            emptyList()
        }
    val selectedIconLabel =
        IosAppIcon.entries
            .firstOrNull { it.name == Settings.shared.appIcon }
            ?.let { stringResource(it.label) }
    return IosAppIconActions(choices, selectedIconLabel) { IosAppIconSelection.select(it) { latestError.value() } }
}
