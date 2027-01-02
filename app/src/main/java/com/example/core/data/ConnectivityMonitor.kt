package com.example.core.data

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import com.example.core.diagnostics.AppErrorLogger
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.distinctUntilChanged

class ConnectivityMonitor(context: Context) {
    private val appContext = context.applicationContext
    private val cm = appContext.getSystemService(ConnectivityManager::class.java)

    val isOnline: Flow<Boolean> = callbackFlow {
        fun checkNow(): Boolean {
            val network = cm?.activeNetwork ?: return false
            val caps = cm.getNetworkCapabilities(network) ?: return false
            return caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) &&
                caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)
        }

        trySend(checkNow())

        val callback = object : ConnectivityManager.NetworkCallback() {
            override fun onAvailable(network: Network) {
                trySend(checkNow())
            }

            override fun onLost(network: Network) {
                trySend(checkNow())
            }

            override fun onUnavailable() {
                trySend(false)
            }

            override fun onCapabilitiesChanged(network: Network, networkCapabilities: NetworkCapabilities) {
                // Always verify active network state so background/secondary networks cannot falsely flip offline.
                val defaultValid = networkCapabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) &&
                    networkCapabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)
                trySend(defaultValid || checkNow())
            }
        }

        var registered = false
        try {
            cm?.registerDefaultNetworkCallback(callback)
            registered = cm != null
        } catch (e: Exception) {
            AppErrorLogger.logWarning("NETWORK", "Failed to register connectivity callback", "ConnectivityMonitor", e)
        }
        awaitClose {
            if (!registered) return@awaitClose
            try {
                cm?.unregisterNetworkCallback(callback)
            } catch (e: Exception) {
                AppErrorLogger.logWarning("NETWORK", "Failed to unregister connectivity callback", "ConnectivityMonitor", e)
            }
        }
    }.distinctUntilChanged()
}
