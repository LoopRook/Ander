/*
 * MetroLoop (Metrolist fork), GPL-3.0.
 * T150: the system version for the "Report a bug" link, see BugReportPlatform.kt.
 */

package com.metrolist.shared.ui.metroloop

import platform.UIKit.UIDevice

internal actual val platformOsVersion: String = UIDevice.currentDevice.systemVersion
internal actual val platformOsSdkVersion: String = platformOsVersion
