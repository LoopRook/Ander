/*
 * MetroLoop (Metrolist fork), GPL-3.0.
 * T150: the system version for the "Report a bug" link, see BugReportPlatform.kt.
 */

package com.metrolist.shared.ui.metroloop

internal actual val platformOsVersion: String = System.getProperty("os.version").orEmpty()
internal actual val platformOsSdkVersion: String = platformOsVersion
