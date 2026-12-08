package com.example.smartfinger.domain

import kotlin.math.roundToInt

/**
 * Port 1:1 de `procesarLecturas()` de la página web del ESP32.
 *
 * Recibe una lectura cada ~250 ms, mantiene los contadores de estabilidad y
 * devuelve los eventos (voz, alarma, historial) que la app debe ejecutar.
 * No depende de Android, por lo que se prueba con tests unitarios normales.
 */
class GestureInterpreter(private val clock: () -> Long = System::currentTimeMillis) {

    var state: GloveDisplayState = GloveDisplayState()
        private set

    private var ultimaOracion = ""
    private var mensajeActualMostrado = ""
    private var combinacionAnterior = "0000"
    private var contadorEstable = 0
    private var contadorPulgarEstable = 0
    private var emergenciaDisparada = false
    private var estabaBloqueado = false
    private var ultimoAvisoDanoMs: Long? = null

    /** Texto para el botón "Repetir mensaje". */
    val textToRepeat: String
        get() = mensajeActualMostrado.ifBlank { ultimaOracion }
            .ifBlank { "Aún no se ha enviado ningún mensaje." }

    /** Botón "Silenciar alarma": apaga el sonido sin rearmar hasta soltar el pulgar. */
    fun silenceAlarm() {
        state = state.copy(alarmRinging = false)
    }

    fun process(r: GloveReading): List<GloveEvent> {
        val events = mutableListOf<GloveEvent>()
        var s = state.copy(
            posture = postureOf(r),
            fingersLocked = r.mpuOk && r.manoAbajo,
        )

        // 1. Movimiento brusco: aviso y no se interpreta nada.
        if (r.alertaDano) {
            s = s.copy(
                warningMode = true,
                message = MessageState(
                    "⚠️ ¡Cuidado! Mover mucho la mano puede dañar los sensores.", Tone.WARNING,
                    "Reduce el movimiento hacia los lados o adelante/atrás", Tone.WARNING,
                ),
            )
            contadorEstable = 0
            contadorPulgarEstable = 0
            val ahora = clock()
            val ultimo = ultimoAvisoDanoMs
            if (ultimo == null || ahora - ultimo > COOLDOWN_AVISO_DANO_MS) {
                ultimoAvisoDanoMs = ahora
                events += GloveEvent.WarningBeep
                events += GloveEvent.Speak("Cuidado, mover mucho la mano puede dañar los sensores.")
                events += GloveEvent.AddHistory(
                    "⚠️ Movimiento excesivo: riesgo de dañar los sensores.", HistoryKind.WARNING,
                )
            }
            state = s
            return events
        }
        s = s.copy(warningMode = false)

        // 2. Mano abajo: sensores bloqueados.
        if (r.manoAbajo) {
            if (emergenciaDisparada) {
                s = stopAlarm(s, events)
                emergenciaDisparada = false
            }
            contadorPulgarEstable = 0
            contadorEstable = 0
            combinacionAnterior = "00000"
            state = s.copy(
                fingers = Finger.entries.map { FingerState(false, "BLOQUEADO") },
                activeCountText = "🔒 Sensores Bloqueados",
                message = MessageState(
                    "Mano abajo — Sensores bloqueados", Tone.LOCKED,
                    "Vuelve a la posición inicial para usar los dedos", Tone.LOCKED,
                ),
            )
            estabaBloqueado = true
            return events
        } else if (estabaBloqueado) {
            estabaBloqueado = false
            s = s.copy(message = MessageState("Esperando movimiento...", Tone.NORMAL, "Sensores listos", Tone.NORMAL))
        }

        // 3. Binarización de los dedos.
        val flexPct = r.indice
        val flexModo = r.flexMode
        val p = if (r.pulgar > 55) 1 else 0
        val i = if (flexModo > 0) 1 else 0
        val m = if (r.medio > 55) 1 else 0
        val a = if (r.anular > 55) 1 else 0
        val me = if (r.menique > 55) 1 else 0

        val etiquetaIndice = when (flexModo) {
            2 -> "ALTO"
            1 -> "MEDIO"
            else -> "DOBLADO"
        }
        s = s.copy(
            fingers = listOf(
                FingerState(p == 1, if (p == 1) "¡EMERGENCIA!" else Finger.PULGAR.restLabel),
                FingerState(i == 1, if (i == 1) etiquetaIndice else "REPOSO"),
                FingerState(m == 1, if (m == 1) "DOBLADO" else "REPOSO"),
                FingerState(a == 1, if (a == 1) "DOBLADO" else "REPOSO"),
                FingerState(me == 1, if (me == 1) "DOBLADO" else "REPOSO"),
            ),
            activeCountText = "${p + i + m + a + me} / 5 Doblados",
        )

        // Al soltar el pulgar se apaga la alarma, también si el índice sigue
        // flexionado (antes la alarma quedaba sonando en ese caso).
        if (p == 0 && emergenciaDisparada) {
            s = stopAlarm(s, events)
            s = s.copy(message = s.message.copy(statusTone = Tone.NORMAL))
            combinacionAnterior = ""
            emergenciaDisparada = false
            contadorPulgarEstable = 0
        }

        // 4. Solo el flex del índice: Sí (media) / No (alta).
        if (flexModo > 0 && p == 0 && m == 0 && a == 0 && me == 0) {
            val gesto = if (flexModo == 1) "FLEX_1" else "FLEX_2"
            if (gesto == combinacionAnterior) contadorEstable++ else {
                combinacionAnterior = gesto
                contadorEstable = 0
            }
            if (contadorEstable == UMBRAL_CONFIRMACION) {
                val frase = if (flexModo == 1) GestureDictionary.FLEX_MEDIO_PHRASE else GestureDictionary.FLEX_ALTO_PHRASE
                val status = if (flexModo == 1) {
                    "Índice inclinación media ($flexPct%) — Opción 1"
                } else {
                    "Índice inclinación alta ($flexPct%) — Opción 2"
                }
                s = s.copy(message = MessageState(frase, Tone.NORMAL, status, Tone.NORMAL))
                mensajeActualMostrado = frase
                if (frase != ultimaOracion) {
                    events += GloveEvent.Speak(frase)
                    events += GloveEvent.AddHistory("🗣️ $frase", HistoryKind.NORMAL)
                    ultimaOracion = frase
                }
            }
            state = s
            return events
        }

        // 5. Pulgar: alarma de emergencia.
        val combCinco = "$p$i$m$a$me"
        val combCuatro = "$i$m$a$me"

        if (combCinco == "11111") {
            if (emergenciaDisparada) {
                s = stopAlarm(s, events)
                emergenciaDisparada = false
            }
            contadorPulgarEstable = 0
        } else if (p == 1) {
            contadorPulgarEstable++
            if (contadorPulgarEstable >= UMBRAL_PULGAR && !emergenciaDisparada) {
                emergenciaDisparada = true
                s = s.copy(
                    alarmRinging = true,
                    message = MessageState(
                        "¡ALERTA DE EMERGENCIA! ¡NECESITO AYUDA URGENTE!", Tone.ALERT,
                        "Aviso urgente activado", Tone.ALERT,
                    ),
                )
                mensajeActualMostrado = "Alerta de emergencia. Necesito ayuda urgente."
                events += GloveEvent.StartAlarm
                events += GloveEvent.Speak("¡Alerta de emergencia! Necesito ayuda urgente.")
                events += GloveEvent.AddHistory("🚨 ¡Alerta de emergencia activada!", HistoryKind.EMERGENCY)
            }
            state = s
            return events
        } else {
            contadorPulgarEstable = 0
        }

        // 6. Combinación de 4 bits (o la especial de 5).
        val combActual = if (combCinco == "11111") combCinco else combCuatro
        if (combActual == combinacionAnterior) contadorEstable++ else {
            combinacionAnterior = combActual
            contadorEstable = 0
        }

        if (contadorEstable == UMBRAL_CONFIRMACION) {
            val item = GestureDictionary.phrases[combActual] ?: GestureDictionary.unknown
            when {
                combActual == "0000" -> {
                    s = s.copy(message = MessageState())
                    ultimaOracion = ""
                }
                item.text.isBlank() -> {
                    s = s.copy(message = s.message.copy(status = "Mano en reposo", statusTone = Tone.NORMAL))
                    ultimaOracion = ""
                }
                else -> {
                    s = s.copy(
                        message = MessageState(
                            item.text, if (item.alert) Tone.ALERT else Tone.NORMAL,
                            "Mensaje listo", Tone.NORMAL,
                        ),
                    )
                    mensajeActualMostrado = item.text
                    if (item.alert) events += GloveEvent.SirenPulse
                    if (item.speak && item.text != ultimaOracion) {
                        events += GloveEvent.Speak(item.text)
                        events += GloveEvent.AddHistory(
                            "🗣️ ${item.text}", if (item.alert) HistoryKind.EMERGENCY else HistoryKind.NORMAL,
                        )
                        ultimaOracion = item.text
                    }
                }
            }
        }

        state = s
        return events
    }

    private fun stopAlarm(s: GloveDisplayState, events: MutableList<GloveEvent>): GloveDisplayState {
        events += GloveEvent.StopAlarm
        return s.copy(alarmRinging = false)
    }

    private fun postureOf(r: GloveReading): PostureState = PostureState(
        status = when {
            !r.mpuOk -> PostureStatus.NO_SENSOR
            r.alertaDano -> PostureStatus.DAMAGE_RISK
            r.manoAbajo -> PostureStatus.LOCKED
            else -> PostureStatus.ACTIVE
        },
        angle = r.angulo.roundToInt(),
    )

    companion object {
        /** Lecturas idénticas consecutivas (≈1,25 s a 250 ms) para confirmar una frase. */
        const val UMBRAL_CONFIRMACION = 4
        const val UMBRAL_PULGAR = 2
        const val COOLDOWN_AVISO_DANO_MS = 6_000L
    }
}
