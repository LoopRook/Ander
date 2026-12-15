/*
 * MetroLoop (Metrolist fork), GPL-3.0.
 * T86: whether the web prefetch may use the network now. Shared code has no Data Saver or metered check; Android
 * passes this in. Data Saver on a metered network refuses; Data Saver off, or an unmetered network, allows it.
 */

package com.metrolist.android.ui.metroloop

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import com.metrolist.shared.ui.metroloop.home.webPrefetchAllowed

internal fun Context.webPrefetchAllowed(): Boolean {
    val manager = getSystemService(ConnectivityManager::class.java) ?: return false
    val dataSaver = manager.restrictBackgroundStatus == ConnectivityManager.RESTRICT_BACKGROUND_STATUS_ENABLED
    if (!dataSaver) return true
    val capabilities = manager.getNetworkCapabilities(manager.activeNetwork) ?: return false
    return webPrefetchAllowed(
        dataSaverOn = true,
        metered = !capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_NOT_METERED),
    )
}
