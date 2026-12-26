/*
 * MetroLoop (Metrolist fork), GPL-3.0.
 * T150: the system version for the "Report a bug" link, see BugReportPlatform.kt.
 */

package com.metrolist.shared.ui.metroloop

import android.os.Build

internal actual val platformOsVersion: String = Build.VERSION.RELEASE
internal actual val platformOsSdkVersion: String = Build.VERSION.SDK_INT.toString()
