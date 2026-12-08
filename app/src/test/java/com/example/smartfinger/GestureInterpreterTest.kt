package com.example.smartfinger

import com.example.smartfinger.domain.GestureInterpreter
import com.example.smartfinger.domain.GloveEvent
import com.example.smartfinger.domain.GloveReading
import com.example.smartfinger.domain.Tone
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class GestureInterpreterTest {

    private var now = 100_000L
    private val interpreter = GestureInterpreter { now }

    private val rest = GloveReading(mpuOk = true)

    /** Envía la misma lectura n veces y devuelve todos los eventos producidos. */
    private fun feed(r: GloveReading, times: Int): List<GloveEvent> =
        (1..times).flatMap { interpreter.process(r) }

    @Test
    fun combinationIsConfirmedOnlyAfterStableReadings() {
        val medio = rest.copy(medio = 100)
        assertTrue(feed(medio, 4).isEmpty())
        val events = interpreter.process(medio)
        assertTrue(GloveEvent.Speak("Estoy bien, no te preocupes.") in events)
        assertEquals("Estoy bien, no te preocupes.", interpreter.state.message.sentence)
        // Mantener el gesto no repite la frase.
        assertTrue(feed(medio, 10).isEmpty())
    }

    @Test
    fun alertPhrasePlaysSirenPulse() {
        val events = feed(GloveReading(mpuOk = true, indice = 90, flexModo = 2, medio = 100), 5)
        assertTrue(GloveEvent.SirenPulse in events)
        assertEquals("Siento dolor y molestia física.", interpreter.state.message.sentence)
        assertEquals(Tone.ALERT, interpreter.state.message.sentenceTone)
    }

    @Test
    fun indexFlexAloneMeansYesOrNo() {
        feed(rest.copy(indice = 40, flexModo = 1), 5)
        assertEquals("Sí, estoy de acuerdo.", interpreter.state.message.sentence)
        feed(rest.copy(indice = 90, flexModo = 2), 5)
        assertEquals("No, no estoy de acuerdo.", interpreter.state.message.sentence)
    }

    @Test
    fun flexModeFallsBackToPercentageWhenMissing() {
        feed(rest.copy(indice = 30, flexModo = null), 5)
        assertEquals("Sí, estoy de acuerdo.", interpreter.state.message.sentence)
    }

    @Test
    fun thumbTriggersAlarmAndReleasingStopsIt() {
        val thumb = rest.copy(pulgar = 100)
        assertTrue(interpreter.process(thumb).isEmpty())
        val events = interpreter.process(thumb)
        assertTrue(GloveEvent.StartAlarm in events)
        assertTrue(interpreter.state.alarmRinging)
        assertTrue(feed(thumb, 5).none { it == GloveEvent.StartAlarm })

        assertTrue(GloveEvent.StopAlarm in interpreter.process(rest))
        assertFalse(interpreter.state.alarmRinging)
    }

    @Test
    fun releasingThumbWhileIndexFlexedStopsAlarm() {
        feed(rest.copy(pulgar = 100, indice = 40, flexModo = 1), 2)
        assertTrue(interpreter.state.alarmRinging)
        val events = interpreter.process(rest.copy(indice = 40, flexModo = 1))
        assertTrue(GloveEvent.StopAlarm in events)
        assertFalse(interpreter.state.alarmRinging)
    }

    @Test
    fun silencedAlarmDoesNotRetriggerUntilThumbReleased() {
        val thumb = rest.copy(pulgar = 100)
        feed(thumb, 2)
        interpreter.silenceAlarm()
        assertFalse(interpreter.state.alarmRinging)
        assertTrue(feed(thumb, 5).none { it == GloveEvent.StartAlarm })
        interpreter.process(rest)
        assertTrue(GloveEvent.StartAlarm in feed(thumb, 2))
    }

    @Test
    fun fourFingersWithoutThumbAskForFood() {
        val four = GloveReading(mpuOk = true, pulgar = 0, indice = 90, flexModo = 2, medio = 100, anular = 100, menique = 100)
        val events = feed(four, 5)
        assertTrue(events.none { it == GloveEvent.StartAlarm })
        assertEquals("Por favor, necesito alimentarme.", interpreter.state.message.sentence)
    }

    @Test
    fun allFiveFingersTriggerEmergency() {
        val all = GloveReading(mpuOk = true, pulgar = 100, indice = 90, flexModo = 2, medio = 100, anular = 100, menique = 100)
        val events = feed(all, 5)
        assertTrue(GloveEvent.StartAlarm in events)
    }

    @Test
    fun handDownLocksSensorsAndStopsAlarm() {
        feed(rest.copy(pulgar = 100), 2)
        val events = interpreter.process(rest.copy(pulgar = 100, manoAbajo = true))
        assertTrue(GloveEvent.StopAlarm in events)
        assertTrue(interpreter.state.fingersLocked)
        assertEquals(Tone.LOCKED, interpreter.state.message.sentenceTone)
        assertTrue(interpreter.state.fingers.all { it.label == "BLOQUEADO" })

        interpreter.process(rest)
        assertEquals("Sensores listos", interpreter.state.message.status)
    }

    @Test
    fun damageWarningHasCooldown() {
        val brusco = rest.copy(alertaDano = true)
        assertTrue(GloveEvent.WarningBeep in interpreter.process(brusco))
        now += 3_000
        assertTrue(interpreter.process(brusco).isEmpty())
        now += 3_500
        assertTrue(GloveEvent.WarningBeep in interpreter.process(brusco))
        assertTrue(interpreter.state.warningMode)
        interpreter.process(rest)
        assertFalse(interpreter.state.warningMode)
    }

    @Test
    fun comboWithEmptyPhraseSaysNothing() {
        val events = feed(GloveReading(mpuOk = true, indice = 90, flexModo = 2, anular = 100, menique = 100), 6)
        assertTrue(events.none { it is GloveEvent.Speak })
    }
}
