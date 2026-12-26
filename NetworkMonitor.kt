package com.msnmessenger.app

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

class NetworkMonitor(context: Context) {

    private val connectivityManager =
        context.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager

    private val _networkMode = MutableStateFlow(evaluateCurrentMode())
    val networkMode: StateFlow<NetworkMode> = _networkMode.asStateFlow()

    private val callback = object : ConnectivityManager.NetworkCallback() {
        override fun onAvailable(network: Network) {
            _networkMode.value = evaluateCurrentMode()
        }

        override fun onCapabilitiesChanged(
            network: Network,
            networkCapabilities: NetworkCapabilities
        ) {
            _networkMode.value = evaluateCurrentMode()
        }

        override fun onLost(network: Network) {
            _networkMode.value = evaluateCurrentMode()
        }
    }

    fun start() {
        val request = NetworkRequest.Builder()
            .addCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
            .build()
        try {
            connectivityManager.registerNetworkCallback(request, callback)
        } catch (_: Exception) {
            _networkMode.value = evaluateCurrentMode()
        }
    }

    fun stop() {
        try {
            connectivityManager.unregisterNetworkCallback(callback)
        } catch (_: Exception) {
            // Ignorado si no estaba registrado
        }
    }

    fun evaluateCurrentMode(): NetworkMode {
        val activeNetwork = connectivityManager.activeNetwork ?: return NetworkMode.OFFLINE
        val caps = connectivityManager.getNetworkCapabilities(activeNetwork) ?: return NetworkMode.OFFLINE
        return when {
            caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) ||
                caps.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET) -> NetworkMode.WIFI
            caps.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) -> NetworkMode.CELLULAR
            else -> NetworkMode.OFFLINE
        }
    }

    fun currentCompressionProfile(): MediaCompressionProfile {
        return profileFor(_networkMode.value)
    }

    companion object {
        fun profileFor(mode: NetworkMode): MediaCompressionProfile {
            return when (mode) {
                NetworkMode.WIFI -> MediaCompressionProfile(
                    maxImageDimension = 1600,
                    webpQuality = 85,
                    maxVideoBytes = 25L * 1024L * 1024L,
                    badgeText = "Wi-Fi • Alta calidad"
                )
                NetworkMode.CELLULAR -> MediaCompressionProfile(
                    maxImageDimension = 960,
                    webpQuality = 58,
                    maxVideoBytes = 6L * 1024L * 1024L,
                    badgeText = "Datos móviles • Compresión automática"
                )
                NetworkMode.OFFLINE -> MediaCompressionProfile(
                    maxImageDimension = 960,
                    webpQuality = 58,
                    maxVideoBytes = 6L * 1024L * 1024L,
                    badgeText = "Sin red • Modo local"
                )
            }
        }
    }
}
