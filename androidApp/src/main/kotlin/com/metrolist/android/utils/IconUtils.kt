/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.metrolist.android.utils

import android.content.ComponentName
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.annotation.DrawableRes
import com.metrolist.android.R
import com.metrolist.shared.generated.resources.Res
import com.metrolist.shared.generated.resources.metroloop_app_icon_black_and_white
import com.metrolist.shared.generated.resources.metroloop_app_icon_blue
import com.metrolist.shared.generated.resources.metroloop_app_icon_coral_on_navy
import com.metrolist.shared.generated.resources.metroloop_app_icon_forest
import com.metrolist.shared.generated.resources.metroloop_app_icon_lilac
import com.metrolist.shared.generated.resources.metroloop_app_icon_paper
import com.metrolist.shared.generated.resources.metroloop_app_icon_red
import com.metrolist.shared.generated.resources.metroloop_app_icon_red_at_night
import com.metrolist.shared.settings.AppIconChoices
import com.metrolist.shared.settings.Settings
import org.jetbrains.compose.resources.StringResource

private const val MANIFEST_PACKAGE = "com.metrolist.android"

/**
 * Launcher entries of the icons that were replaced. They stay in the manifest, switched off, so a phone that had one
 * of them on when the app updated still has a launcher entry; [IconUtils.setIcon] switches them off again. The list
 * is branding/logo/logo.json "legacyAliases"; a test compares the two. Never remove a name.
 */
private val LEGACY_ALIAS_NAMES =
    listOf(
        "MainActivityArcticHaze",
        "MainActivityAurumDark",
        "MainActivityAurumLight",
        "MainActivityHazeDark",
        "MainActivityLeapDark",
        "MainActivityPrideSpectrum",
        "MainActivityLavenderLeap",
        "MainActivityMetromallow",
        "MainActivityPrideSpecial",
        "MainActivityDynamicBg",
        "MainActivityKayeStatic",
        "MainActivityZenithBlack",
        "MainActivityZenithWhite",
        "MainActivityGradient",
        "MainActivityGradientLight",
        "MainActivityTrainBlack",
        "MainActivityTrainWhite",
        "MainActivityDefault",
        "MainActivityDynamic",
    )

/** The choices are generated from branding/logo/logo.json; the ids match [AppIconChoices.ids]. */
enum class AppIcon(
    val aliasName: String,
    val labelRes: StringResource,
    @DrawableRes val previewRes: Int,
    @DrawableRes val previewBackgroundRes: Int,
    val enabledByDefault: Boolean = false,
) {
    RED_AT_NIGHT(
        aliasName = "MainActivityOriginal",
        labelRes = Res.string.metroloop_app_icon_red_at_night,
        previewRes = R.drawable.logo_red_at_night_foreground,
        previewBackgroundRes = R.drawable.logo_red_at_night_background,
        enabledByDefault = true,
    ),
    RED(
        aliasName = "MainActivityRed",
        labelRes = Res.string.metroloop_app_icon_red,
        previewRes = R.drawable.logo_red_foreground,
        previewBackgroundRes = R.drawable.logo_red_background,
    ),
    BLACK_AND_WHITE(
        aliasName = "MainActivityBlackAndWhite",
        labelRes = Res.string.metroloop_app_icon_black_and_white,
        previewRes = R.drawable.logo_black_and_white_foreground,
        previewBackgroundRes = R.drawable.logo_black_and_white_background,
    ),
    PAPER(
        aliasName = "MainActivityPaper",
        labelRes = Res.string.metroloop_app_icon_paper,
        previewRes = R.drawable.logo_paper_foreground,
        previewBackgroundRes = R.drawable.logo_paper_background,
    ),
    BLUE(
        aliasName = "MainActivityBlue",
        labelRes = Res.string.metroloop_app_icon_blue,
        previewRes = R.drawable.logo_blue_foreground,
        previewBackgroundRes = R.drawable.logo_blue_background,
    ),
    FOREST(
        aliasName = "MainActivityForest",
        labelRes = Res.string.metroloop_app_icon_forest,
        previewRes = R.drawable.logo_forest_foreground,
        previewBackgroundRes = R.drawable.logo_forest_background,
    ),
    CORAL_ON_NAVY(
        aliasName = "MainActivityCoralOnNavy",
        labelRes = Res.string.metroloop_app_icon_coral_on_navy,
        previewRes = R.drawable.logo_coral_on_navy_foreground,
        previewBackgroundRes = R.drawable.logo_coral_on_navy_background,
    ),
    LILAC(
        aliasName = "MainActivityLilac",
        labelRes = Res.string.metroloop_app_icon_lilac,
        previewRes = R.drawable.logo_lilac_foreground,
        previewBackgroundRes = R.drawable.logo_lilac_background,
    ),
    ;

    companion object {
        /** Any stored value that is not one of the choices (an old Metrolist icon name too) gives the default icon. */
        fun fromPreference(value: String?): AppIcon = valueOf(AppIconChoices.resolve(value))
    }
}

object IconUtils {
    @Synchronized
    fun syncWithPreference(context: Context) {
        val icon = AppIcon.fromPreference(Settings.shared.appIcon)
        setIcon(context, icon)
        // A setting or restored backup that names a replaced icon is rewritten, so Settings shows what is on.
        if (Settings.shared.appIcon != icon.name) Settings.shared.appIcon = icon.name
    }

    @Synchronized
    fun setIcon(
        context: Context,
        icon: AppIcon,
    ) {
        val pm = context.packageManager
        val changes =
            buildList {
                // Enabling comes first, so the launcher never loses its last entry before Android 13.
                val selectedComponent = icon.componentName(context)
                if (!pm.isEnabled(selectedComponent, icon.enabledByDefault)) {
                    add(selectedComponent to PackageManager.COMPONENT_ENABLED_STATE_ENABLED)
                }
                AppIcon.entries.filterNot { it == icon }.forEach { other ->
                    val component = other.componentName(context)
                    if (pm.isEnabled(component, other.enabledByDefault)) {
                        add(component to PackageManager.COMPONENT_ENABLED_STATE_DISABLED)
                    }
                }
                LEGACY_ALIAS_NAMES.forEach { aliasName ->
                    val component = ComponentName(context, "$MANIFEST_PACKAGE.$aliasName")
                    // A name that this install does not know throws, and is skipped.
                    if (runCatching { pm.isEnabled(component, enabledByDefault = false) }.getOrDefault(false)) {
                        add(component to PackageManager.COMPONENT_ENABLED_STATE_DISABLED)
                    }
                }
            }
        if (changes.isEmpty()) return
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            // One atomic change, so the launcher never sees two icons.
            pm.setComponentEnabledSettings(
                changes.map { (component, state) ->
                    PackageManager.ComponentEnabledSetting(component, state, PackageManager.DONT_KILL_APP)
                },
            )
        } else {
            changes.forEach { (component, state) ->
                pm.setComponentEnabledSetting(component, state, PackageManager.DONT_KILL_APP)
            }
        }
    }

    private fun AppIcon.componentName(context: Context) = ComponentName(context, "$MANIFEST_PACKAGE.$aliasName")

    private fun PackageManager.isEnabled(
        component: ComponentName,
        enabledByDefault: Boolean,
    ): Boolean =
        when (getComponentEnabledSetting(component)) {
            PackageManager.COMPONENT_ENABLED_STATE_ENABLED -> true
            PackageManager.COMPONENT_ENABLED_STATE_DEFAULT -> enabledByDefault
            else -> false
        }
}
