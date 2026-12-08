package com.example.smartfinger.domain

/** Lectura cruda del endpoint `/datos` del ESP32, ya convertida a tipos de dominio. */
data class GloveReading(
    val pulgar: Int = 0,
    val indice: Int = 0,
    /** 0 = reposo, 1 = inclinación media, 2 = inclinación alta. `null` si el firmware no lo envía. */
    val flexModo: Int? = null,
    val medio: Int = 0,
    val anular: Int = 0,
    val menique: Int = 0,
    val angulo: Float = 0f,
    val manoAbajo: Boolean = false,
    val alertaDano: Boolean = false,
    val mpuOk: Boolean = false,
    /** Lectura ADC cruda del flex (diagnóstico). `null` en firmwares que no la envían. */
    val flexCrudo: Int? = null,
) {
    /** Modo del flex; si el firmware no lo envía se deduce del porcentaje, como en la web. */
    val flexMode: Int
        get() = flexModo ?: when {
            indice > 65 -> 2
            indice >= 25 -> 1
            else -> 0
        }
}

enum class Finger(val label: String, val restLabel: String) {
    PULGAR("Pulgar", "EN ESPERA"),
    INDICE("Índice", "REPOSO"),
    MEDIO("Medio", "REPOSO"),
    ANULAR("Anular", "REPOSO"),
    MENIQUE("Meñique", "REPOSO"),
}

/** Tono visual de un texto: equivale a las clases CSS sentence-alert / warning / locked. */
enum class Tone { NORMAL, ALERT, WARNING, LOCKED }

data class MessageState(
    val sentence: String = "Esperando movimiento...",
    val sentenceTone: Tone = Tone.NORMAL,
    val status: String = "Mano en reposo",
    val statusTone: Tone = Tone.NORMAL,
)

data class FingerState(val bent: Boolean = false, val label: String)

enum class PostureStatus { NO_SENSOR, DAMAGE_RISK, LOCKED, ACTIVE }

data class PostureState(
    val status: PostureStatus = PostureStatus.ACTIVE,
    val angle: Int = 0,
)

/** Todo lo que la pantalla necesita dibujar a partir de las lecturas del guante. */
data class GloveDisplayState(
    val message: MessageState = MessageState(),
    val fingers: List<FingerState> = Finger.entries.map { FingerState(false, it.restLabel) },
    val activeCountText: String = "0 de 5 doblados",
    val fingersLocked: Boolean = false,
    /** La alarma de emergencia (pulgar) está sonando. */
    val alarmRinging: Boolean = false,
    /** Se detectó movimiento brusco: la tarjeta principal se pinta en ámbar. */
    val warningMode: Boolean = false,
    val posture: PostureState = PostureState(),
)

enum class HistoryKind { NORMAL, EMERGENCY, WARNING }

/** Efectos secundarios que el intérprete pide ejecutar (voz, sonidos, historial). */
sealed interface GloveEvent {
    data class Speak(val text: String, val force: Boolean = false) : GloveEvent
    data object SirenPulse : GloveEvent
    data object WarningBeep : GloveEvent
    data object StartAlarm : GloveEvent
    data object StopAlarm : GloveEvent
    data class AddHistory(val text: String, val kind: HistoryKind) : GloveEvent
}
