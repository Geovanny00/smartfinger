package com.example.smartfinger.data.model

import com.example.smartfinger.domain.GloveReading

/** JSON que devuelve `GET /datos` en el firmware del ESP32. */
data class GloveDataDto(
    val pulgar: Int = 0,
    val indice: Int = 0,
    val flexModo: Int? = null,
    val medio: Int = 0,
    val anular: Int = 0,
    val menique: Int = 0,
    val accelX: Int = 0,
    val accelY: Int = 0,
    val accelZ: Int = 0,
    val gyroX: Int = 0,
    val gyroY: Int = 0,
    val gyroZ: Int = 0,
    val angulo: Float = 0f,
    val manoAbajo: Boolean = false,
    val alertaDano: Boolean = false,
    val mpuOk: Boolean = false,
    val flexCrudo: Int? = null,
) {
    fun toDomain() = GloveReading(
        pulgar = pulgar,
        indice = indice,
        flexModo = flexModo,
        medio = medio,
        anular = anular,
        menique = menique,
        angulo = angulo,
        manoAbajo = manoAbajo,
        alertaDano = alertaDano,
        mpuOk = mpuOk,
        flexCrudo = flexCrudo,
    )
}

data class CalibrateResponseDto(val ok: Boolean = false)
