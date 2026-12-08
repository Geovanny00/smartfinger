package com.example.smartfinger.domain

/**
 * Últimas [SIZE] lecturas para las gráficas en vivo, igual que `histSensores`
 * en la página web del ESP32. Con la mano abajo los dedos se guardan en 0.
 */
data class SensorHistory(
    val indice: List<Float> = zeros(),
    val pulgar: List<Float> = zeros(),
    val medio: List<Float> = zeros(),
    val anular: List<Float> = zeros(),
    val menique: List<Float> = zeros(),
    val angulo: List<Float> = zeros(),
    /** Última lectura, para los textos junto a cada gráfica. */
    val last: GloveReading = GloveReading(),
) {
    val locked: Boolean get() = last.manoAbajo

    fun push(r: GloveReading): SensorHistory {
        fun List<Float>.add(v: Number) = drop(1) + v.toFloat()
        fun finger(v: Int) = if (r.manoAbajo) 0 else v
        return SensorHistory(
            indice = indice.add(finger(r.indice)),
            pulgar = pulgar.add(finger(r.pulgar)),
            medio = medio.add(finger(r.medio)),
            anular = anular.add(finger(r.anular)),
            menique = menique.add(finger(r.menique)),
            angulo = angulo.add(r.angulo.coerceIn(0f, 90f)),
            last = r,
        )
    }

    /** Texto del indicador del flex: "45 % • Inclinación media". */
    val flexReadout: String
        get() {
            if (locked) return "0 % • Bloqueado"
            val estado = when (last.flexMode) {
                2 -> "Inclinación alta"
                1 -> "Inclinación media"
                else -> "Reposo"
            }
            return "${last.indice} % • $estado"
        }

    /** Dedos con sensor tilt activos: "Pulgar, Medio" o "Sin inclinación". */
    val tiltReadout: String
        get() {
            if (locked) return "Sin inclinación"
            val activos = buildList {
                if (last.pulgar > 55) add("Pulgar")
                if (last.medio > 55) add("Medio")
                if (last.anular > 55) add("Anular")
                if (last.menique > 55) add("Meñique")
            }
            return activos.joinToString(", ").ifEmpty { "Sin inclinación" }
        }

    companion object {
        const val SIZE = 50
        private fun zeros() = List(SIZE) { 0f }
    }
}
