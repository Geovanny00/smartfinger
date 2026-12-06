package com.example.smartfinger.data

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import com.example.smartfinger.data.network.RetrofitInstance
import com.example.smartfinger.domain.GloveReading
import kotlinx.coroutines.CancellationException

class GloveRepository(context: Context) {

    private val connectivity = context.getSystemService(ConnectivityManager::class.java)

    @Volatile
    private var wifiNetwork: Network? = null

    private val wifiCallback = object : ConnectivityManager.NetworkCallback() {
        override fun onAvailable(network: Network) {
            wifiNetwork = network
        }

        override fun onLost(network: Network) {
            if (wifiNetwork == network) wifiNetwork = null
        }
    }

    init {
        // Escucha cualquier red Wi-Fi, aunque no tenga Internet (caso del ESP32 en modo AP).
        val request = NetworkRequest.Builder()
            .addTransportType(NetworkCapabilities.TRANSPORT_WIFI)
            .removeCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
            .build()
        runCatching { connectivity?.registerNetworkCallback(request, wifiCallback) }
    }

    val isOnWifi: Boolean get() = wifiNetwork != null

    suspend fun fetchReading(ip: String): Result<GloveReading> = safeCall {
        RetrofitInstance.getApiService(ip, wifiNetwork).getDatos().toDomain()
    }

    suspend fun calibrate(ip: String): Result<Boolean> = safeCall {
        RetrofitInstance.getApiService(ip, wifiNetwork).calibrar().ok
    }

    fun close() {
        runCatching { connectivity?.unregisterNetworkCallback(wifiCallback) }
    }

    private inline fun <T> safeCall(block: () -> T): Result<T> = try {
        Result.success(block())
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Result.failure(e)
    }
}
