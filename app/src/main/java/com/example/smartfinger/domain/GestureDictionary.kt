package com.example.smartfinger.domain

data class Phrase(val text: String, val speak: Boolean, val alert: Boolean)

/**
 * Diccionario binario de 4 bits (Índice, Medio, Anular, Meñique) + la combinación
 * especial de 5 dedos. Es el mismo que usa la página web alojada en el ESP32.
 */
object GestureDictionary {

    val phrases: Map<String, Phrase> = linkedMapOf(
        "0000" to Phrase("En reposo / Esperando...", speak = false, alert = false),
        "1000" to Phrase("Sí, estoy de acuerdo.", speak = true, alert = false),
        "0100" to Phrase("Necesito alimentarme.", speak = true, alert = false),
        "0010" to Phrase("Tengo sed, por favor dame agua.", speak = true, alert = false),
        "0001" to Phrase("Necesito ir al baño, por favor ayúdame.", speak = true, alert = false),
        "1100" to Phrase("Siento dolor y molestia física.", speak = true, alert = true),
        "1010" to Phrase("Tengo dificultad para respirar.", speak = true, alert = true),
        "1001" to Phrase("Tengo mareo / Me siento con náuseas.", speak = true, alert = false),
        "0110" to Phrase("Por favor, ayúdame a cambiar de postura.", speak = true, alert = false),
        "0011" to Phrase("Tengo frío, por favor arrópame.", speak = true, alert = false),
        "0101" to Phrase("Tengo mucho calor, enciende la ventilación.", speak = true, alert = false),
        "1110" to Phrase("Quiero descansar y dormir un rato.", speak = true, alert = false),
        "0111" to Phrase("Por favor, apaga o baja las luces.", speak = true, alert = false),
        "1011" to Phrase("", speak = false, alert = false),
        "1101" to Phrase("Por favor, llama a mi familiar o cuidador.", speak = true, alert = true),
        "1111" to Phrase("HOLA, ¿Cómo estas?", speak = true, alert = false),
        "11111" to Phrase("Necesito comer o alimentarme.", speak = true, alert = false),
    )

    const val FLEX_MEDIO_PHRASE = "Sí, estoy de acuerdo."
    const val FLEX_ALTO_PHRASE = "No, no estoy de acuerdo."

    val unknown = Phrase("Movimiento no reconocido", speak = false, alert = false)

    /** Entrada de la guía de gestos que se muestra en la app. */
    data class GuideEntry(val code: String, val fingers: List<Boolean>, val text: String, val alert: Boolean)

    /**
     * Gestos realmente alcanzables con el guante. Se omiten "0000" (reposo), "1000"
     * (el flex del índice solo se interpreta como Sí/No) y "1011" (sin frase).
     */
    val guide: List<GuideEntry> = buildList {
        add(GuideEntry("10000", bits("10000"), "¡Alarma de emergencia! (mantener el pulgar)", alert = true))
        add(GuideEntry("0·flex", bits("01000"), "Índice a media flexión → $FLEX_MEDIO_PHRASE", alert = false))
        add(GuideEntry("0·FLEX", bits("01000"), "Índice flexionado al máximo → $FLEX_ALTO_PHRASE", alert = false))
        phrases.filter { (code, p) -> code.length == 4 && code != "0000" && code != "1000" && p.text.isNotBlank() }
            .forEach { (code, p) -> add(GuideEntry(code, bits("0$code"), p.text, p.alert)) }
        phrases["11111"]?.let { add(GuideEntry("11111", bits("11111"), it.text, it.alert)) }
    }

    private fun bits(code: String) = code.map { it == '1' }
}
