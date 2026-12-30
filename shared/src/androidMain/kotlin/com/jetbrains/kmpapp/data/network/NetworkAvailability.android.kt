package com.jetbrains.kmpapp.data.network

import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import com.jetbrains.kmpapp.data.storage.AndroidContextProvider
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow

internal actual fun networkAvailable(): Flow<ScheduleNetwork> = callbackFlow {
    val cm = AndroidContextProvider.context?.getSystemService(ConnectivityManager::class.java)
    if (cm == null) {
        trySend(ScheduleNetwork(true))
        close()
        return@callbackFlow
    }
    fun report(network: Network?, caps: NetworkCapabilities?) {
        trySend(if (network == null) ScheduleNetwork(false) else ScheduleNetwork(
            online = caps?.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) != false,
            vpn = caps?.hasTransport(NetworkCapabilities.TRANSPORT_VPN) == true,
            validated = caps?.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED) == true,
            route = network.networkHandle
        ))
    }
    fun current() {
        val active = cm.activeNetwork
        report(active, active?.let(cm::getNetworkCapabilities))
    }
    val callback = object : ConnectivityManager.NetworkCallback() {
        override fun onAvailable(network: Network) {
            // API 24–25 do not guarantee an initial onCapabilitiesChanged callback.
            if (android.os.Build.VERSION.SDK_INT < 26) current()
        }
        override fun onCapabilitiesChanged(network: Network, caps: NetworkCapabilities) {
            report(network, caps)
        }
        override fun onLost(network: Network) {
            current()
        }
    }
    try {
        current()
        cm.registerDefaultNetworkCallback(callback)
    } catch (_: RuntimeException) {
        // Some ROMs deny network inspection. Normal HTTP error handling still applies.
        trySend(ScheduleNetwork(true))
        close()
        return@callbackFlow
    }
    awaitClose { cm.unregisterNetworkCallback(callback) }
}
