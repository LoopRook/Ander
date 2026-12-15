/*
 * MetroLoop (Metrolist fork), GPL-3.0.
 * T86: the app's Data Saver decision, kept pure so both Android and the tests use the same rule.
 */

package com.metrolist.shared.ui.metroloop.home

/** Prefetch is refused only when Data Saver is on and the active network is metered. */
fun webPrefetchAllowed(
    dataSaverOn: Boolean,
    metered: Boolean,
): Boolean = !dataSaverOn || !metered
