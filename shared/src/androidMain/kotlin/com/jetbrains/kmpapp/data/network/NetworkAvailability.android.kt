package com.jetbrains.kmpapp.data.network

import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import com.jetbrains.kmpapp.data.storage.AndroidContextProvider
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow

internal actual fun networkAvailable(): Flow<Boolean> = callbackFlow {
    val cm = AndroidContextProvider.context?.getSystemService(ConnectivityManager::class.java)
    if (cm == null) {
        trySend(true)
        close()
        return@callbackFlow
    }
    val callback = object : ConnectivityManager.NetworkCallback() {
        override fun onCapabilitiesChanged(network: Network, caps: NetworkCapabilities) {
            trySend(caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET))
        }
        override fun onLost(network: Network) {
            trySend(false)
        }
    }
    try {
        trySend(cm.activeNetwork != null)
        cm.registerDefaultNetworkCallback(callback)
    } catch (_: RuntimeException) {
        // Some ROMs deny network inspection. Normal HTTP error handling still applies.
        trySend(true)
        close()
        return@callbackFlow
    }
    awaitClose { cm.unregisterNetworkCallback(callback) }
}
