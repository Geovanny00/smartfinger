package com.example.smartfinger

import com.example.smartfinger.domain.GloveReading
import com.example.smartfinger.domain.SensorHistory
import org.junit.Assert.assertEquals
import org.junit.Test

class SensorHistoryTest {

    @Test
    fun keepsLastFiftySamples() {
        var h = SensorHistory()
        repeat(60) { h = h.push(GloveReading(indice = it)) }
        assertEquals(SensorHistory.SIZE, h.indice.size)
        assertEquals(59f, h.indice.last())
        assertEquals(10f, h.indice.first())
    }

    @Test
    fun handDownRecordsFingersAsZeroButKeepsAngle() {
        val h = SensorHistory().push(GloveReading(pulgar = 100, indice = 80, angulo = 120f, manoAbajo = true))
        assertEquals(0f, h.pulgar.last())
        assertEquals(0f, h.indice.last())
        assertEquals(90f, h.angulo.last())
        assertEquals("0 % • Bloqueado", h.flexReadout)
        assertEquals("Sin inclinación", h.tiltReadout)
    }

    @Test
    fun readoutsMatchWebPage() {
        val h = SensorHistory().push(GloveReading(indice = 45, flexModo = 1, pulgar = 100, menique = 100))
        assertEquals("45 % • Inclinación media", h.flexReadout)
        assertEquals("Pulgar, Meñique", h.tiltReadout)
        // Sin flexModo se deduce del porcentaje, como en la web.
        assertEquals("70 % • Inclinación alta", SensorHistory().push(GloveReading(indice = 70)).flexReadout)
    }
}
