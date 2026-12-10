package app.cobre.tv

import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import android.os.Build
import android.os.Handler
import android.os.Looper
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.callbackFlow

internal data class TvNetworkStatus(val network: Network?, val label: String) {
    val available: Boolean get() = network != null
}

private fun networkStatus(network: Network?, transport: NetworkCapabilities?): TvNetworkStatus =
    TvNetworkStatus(network, when {
        network == null -> "Sem rede"
        transport?.hasTransport(NetworkCapabilities.TRANSPORT_VPN) == true -> "VPN"
        transport?.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) == true -> "Wi-Fi"
        transport?.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET) == true -> "Cabo de rede"
        else -> "Rede ativa"
    })

internal fun observeTvNetwork(manager: ConnectivityManager) = callbackFlow {
    fun snapshot(): TvNetworkStatus {
        val active = manager.activeNetwork
        return networkStatus(active, active?.let(manager::getNetworkCapabilities))
    }
    if (Build.VERSION.SDK_INT >= 24) {
        val lock = Any()
        var state = snapshot()
        val callback = object : ConnectivityManager.NetworkCallback() {
            override fun onAvailable(network: Network) {
                synchronized(lock) {
                    if (state.network != network) {
                        state = networkStatus(network, null)
                        trySend(state)
                    }
                }
            }
            override fun onCapabilitiesChanged(network: Network, capabilities: NetworkCapabilities) {
                synchronized(lock) {
                    if (state.network == network) {
                        state = networkStatus(network, capabilities)
                        trySend(state)
                    }
                }
            }
            override fun onLost(network: Network) {
                synchronized(lock) {
                    if (state.network == network) {
                        state = networkStatus(null, null)
                        trySend(state)
                    }
                }
            }
        }
        synchronized(lock) {
            manager.registerDefaultNetworkCallback(callback)
            state = snapshot()
            trySend(state)
        }
        awaitClose { manager.unregisterNetworkCallback(callback) }
    } else {
        val handler = Handler(Looper.getMainLooper())
        val update = Runnable { trySend(snapshot()) }
        val callback = object : ConnectivityManager.NetworkCallback() {
            override fun onAvailable(network: Network) { handler.postDelayed(update, 100) }
            override fun onLost(network: Network) { handler.postDelayed(update, 100) }
            override fun onCapabilitiesChanged(network: Network, capabilities: NetworkCapabilities) { handler.postDelayed(update, 100) }
        }
        manager.registerNetworkCallback(NetworkRequest.Builder().addCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET).build(), callback)
        handler.post(update)
        awaitClose {
            manager.unregisterNetworkCallback(callback)
            handler.removeCallbacks(update)
        }
    }
}
