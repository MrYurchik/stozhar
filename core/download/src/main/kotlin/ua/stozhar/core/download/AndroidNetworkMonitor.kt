package ua.stozhar.core.download

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities

/**
 * [NetworkMonitor] backed by `ConnectivityManager`.
 *
 * Wi-Fi and Ethernet both count as [NetworkStatus.WIFI]; an unmetered
 * non-cellular connection (for example an unmetered hotspot) also counts as
 * Wi-Fi so the Wi-Fi-only toggle never blocks a free connection. A metered
 * connection that is not Wi-Fi is [NetworkStatus.CELLULAR].
 */
class AndroidNetworkMonitor(
    context: Context,
) : NetworkMonitor {
    private val connectivityManager: ConnectivityManager? =
        context.applicationContext.getSystemService(ConnectivityManager::class.java)

    override fun current(): NetworkStatus {
        val capabilities =
            connectivityManager?.let { manager ->
                manager.activeNetwork?.let { network -> manager.getNetworkCapabilities(network) }
            }
        return when {
            capabilities == null -> NetworkStatus.NONE
            !capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) -> NetworkStatus.NONE
            capabilities.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) -> NetworkStatus.WIFI
            capabilities.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET) -> NetworkStatus.WIFI
            capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_NOT_METERED) -> NetworkStatus.WIFI
            else -> NetworkStatus.CELLULAR
        }
    }
}
