/*
 * MetroLoop (Metrolist fork), GPL-3.0.
 * T149: the "Report a bug" link in Settings > About. It opens Ander's bug form on GitHub with the app, phone and look
 * already filled in. The app sends nothing itself: the person reads the form and decides.
 */

package com.metrolist.shared.ui.metroloop

import com.metrolist.shared.deviceconnect.getDeviceModelString
import com.metrolist.shared.discord.platformOs
import com.metrolist.shared.discord.platformOsSdkVersion
import com.metrolist.shared.discord.platformOsVersion
import com.metrolist.shared.settings.HomeStyle
import io.ktor.http.encodeURLParameter

private const val NEW_ISSUE_URL = "https://github.com/LoopRook/Ander/issues/new"

// The form's file name and its field ids, in .github/ISSUE_TEMPLATE.
private const val BUG_FORM = "bug.yml"

/** The bug form's address with the fields filled in. A null or blank value leaves its field for the person. */
fun bugReportUrl(
    version: String,
    android: String?,
    device: String?,
    look: String,
): String {
    val fields =
        listOf(
            "template" to BUG_FORM,
            "version" to version,
            "android" to android,
            "device" to device,
            "look" to look,
        )
    return fields
        .filterNot { it.second.isNullOrBlank() }
        .joinToString("&", prefix = "$NEW_ISSUE_URL?") { (id, value) -> "$id=${value.orEmpty().encodeURLParameter()}" }
}

/** "16 (SDK 36)" on Android; null elsewhere, where the form's Android field does not apply. */
fun bugReportAndroid(
    os: String,
    release: String,
    sdk: String,
): String? = if (os == "Android") "$release (SDK $sdk)" else null

/** The home style as the form words it. */
fun bugReportLook(style: HomeStyle): String =
    when (style) {
        HomeStyle.HOME_A -> "Mural"
        HomeStyle.HOME_B -> "Slate"
        HomeStyle.METROLIST -> "Custom"
    }

/** The link for this phone or computer. [version] is the one About shows. */
fun currentBugReportUrl(
    version: String,
    style: HomeStyle,
): String =
    bugReportUrl(
        version = version,
        android = bugReportAndroid(platformOs, platformOsVersion, platformOsSdkVersion),
        device = getDeviceModelString(),
        look = bugReportLook(style),
    )
