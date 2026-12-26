/*
 * MetroLoop (Metrolist fork), GPL-3.0.
 * T150: the system version for the "Report a bug" link. Metrolist dropped these two values from its Discord code (#6684),
 * so Ander keeps its own.
 */

package com.metrolist.shared.ui.metroloop

/** The version people know, "16" on Android. */
internal expect val platformOsVersion: String

/** The SDK number on Android, "36"; the same as [platformOsVersion] elsewhere. */
internal expect val platformOsSdkVersion: String
