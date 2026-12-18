package uz.mylive.planner.android

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import uz.mylive.planner.core.sync.ConnectivityMonitor

/** Online = the default network can reach the internet. Drives reconnect sync (AUD-007). */
class AndroidConnectivity(context: Context) : ConnectivityMonitor {
    private val cm = context.applicationContext.getSystemService(ConnectivityManager::class.java)

    private fun NetworkCapabilities?.usable(): Boolean =
        this != null && hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) &&
            hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)

    override fun online(): Flow<Boolean> = callbackFlow {
        val callback = object : ConnectivityManager.NetworkCallback() {
            override fun onCapabilitiesChanged(network: Network, caps: NetworkCapabilities) {
                trySend(caps.usable())
            }
            override fun onLost(network: Network) {
                trySend(false)
            }
        }
        trySend(cm.getNetworkCapabilities(cm.activeNetwork).usable())
        cm.registerDefaultNetworkCallback(callback)
        awaitClose { cm.unregisterNetworkCallback(callback) }
    }.distinctUntilChanged()
}
