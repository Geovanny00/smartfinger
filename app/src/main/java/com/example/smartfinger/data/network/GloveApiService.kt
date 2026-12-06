package com.example.smartfinger.data.network

import com.example.smartfinger.data.model.CalibrateResponseDto
import com.example.smartfinger.data.model.GloveDataDto
import retrofit2.http.GET

/** Endpoints que ya expone el sketch de Arduino (no requiere cambios en el ESP32). */
interface GloveApiService {
    @GET("datos")
    suspend fun getDatos(): GloveDataDto

    @GET("calibrar")
    suspend fun calibrar(): CalibrateResponseDto
}
