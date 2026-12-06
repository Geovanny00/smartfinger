package com.example.smartfinger.data.network

import android.net.Network
import okhttp3.Dns
import okhttp3.OkHttpClient
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import java.net.InetAddress
import java.util.concurrent.TimeUnit

object RetrofitInstance {

    private data class Key(val baseUrl: String, val network: Network?)

    private var cachedKey: Key? = null
    private var cachedService: GloveApiService? = null

    /**
     * Crea (o reutiliza) el cliente para la IP del guante.
     *
     * Si se pasa [network] (la red Wi-Fi "SmartFinger_Hub"), los sockets se abren
     * forzosamente por esa red. Sin esto, Android suele mandar el tráfico por los
     * datos móviles porque la red del ESP32 no tiene Internet.
     */
    @Synchronized
    fun getApiService(ipAddress: String, network: Network?): GloveApiService {
        val baseUrl = "http://${ipAddress.trim().removePrefix("http://").trimEnd('/')}/"
        val key = Key(baseUrl, network)
        cachedService?.let { if (key == cachedKey) return it }

        val client = OkHttpClient.Builder()
            .connectTimeout(2, TimeUnit.SECONDS)
            .readTimeout(3, TimeUnit.SECONDS)
            .retryOnConnectionFailure(false)
            .apply {
                if (network != null) {
                    socketFactory(network.socketFactory)
                    dns(object : Dns {
                        override fun lookup(hostname: String): List<InetAddress> =
                            network.getAllByName(hostname).toList()
                    })
                }
            }
            .build()

        val service = Retrofit.Builder()
            .baseUrl(baseUrl)
            .client(client)
            .addConverterFactory(GsonConverterFactory.create())
            .build()
            .create(GloveApiService::class.java)

        cachedKey = key
        cachedService = service
        return service
    }
}
