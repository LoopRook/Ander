package com.metrolist.shared.utils

import com.metrolist.shared.BuildConfig

// MetroLoop: T92: Android disables crash reporting on every build type; desktop and iOS keep upstream's rule.
internal expect val platformCrashReportingAvailable: Boolean

fun isCrashReportingAvailable(appVersion: String = BuildConfig.APP_VERSION): Boolean =
    platformCrashReportingAvailable && '+' !in appVersion
