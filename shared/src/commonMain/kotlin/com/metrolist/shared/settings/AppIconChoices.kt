/*
 * MetroLoop (Metrolist fork), GPL-3.0.
 * T95: the launcher icon choices in Settings. The list is in branding/logo/logo.json; a test keeps the two in step.
 */

package com.metrolist.shared.settings

object AppIconChoices {
    /** The icon a fresh install shows, and what any stored value this version does not know resolves to. */
    const val DEFAULT = "RED_AT_NIGHT"

    /** In the order the picker shows them. */
    val ids =
        listOf(
            "RED_AT_NIGHT",
            "RED",
            "BLACK_AND_WHITE",
            "PAPER",
            "BLUE",
            "FOREST",
            "CORAL_ON_NAVY",
            "LILAC",
        )

    /**
     * The choice a stored preference stands for. Metrolist's icons (ORIGINAL, AURUM_DARK, ...) no longer exist: a
     * setting or backup that still names one gets the default icon instead of nothing.
     */
    fun resolve(stored: String?): String = stored?.takeIf { it in ids } ?: DEFAULT
}
