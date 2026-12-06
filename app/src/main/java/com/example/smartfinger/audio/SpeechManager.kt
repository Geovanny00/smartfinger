package com.example.smartfinger.audio

import android.content.Context
import android.os.Bundle
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import java.util.Locale
import java.util.concurrent.atomic.AtomicInteger

/**
 * Síntesis de voz nativa de Android (equivalente a `speechSynthesis` de la web).
 * A diferencia del navegador, no necesita que el usuario toque la pantalla primero.
 */
class SpeechManager(
    context: Context,
    private val onSpeakingChanged: (Boolean) -> Unit,
    private val onProblem: (String) -> Unit,
) : TextToSpeech.OnInitListener {

    private val tts = TextToSpeech(context.applicationContext, this)
    private val ids = AtomicInteger()

    @Volatile
    private var ready = false

    @Volatile
    private var pending: String? = null

    override fun onInit(status: Int) {
        if (status != TextToSpeech.SUCCESS) {
            onProblem("No se pudo iniciar la síntesis de voz del teléfono.")
            return
        }
        val result = tts.setLanguage(Locale.forLanguageTag("es-ES")).let {
            if (it < TextToSpeech.LANG_AVAILABLE) tts.setLanguage(Locale.forLanguageTag("es")) else it
        }
        if (result < TextToSpeech.LANG_AVAILABLE) {
            onProblem("Voz en español no instalada: instálala en Ajustes › Texto a voz.")
        }
        tts.setSpeechRate(1.02f)
        tts.setPitch(1.08f)
        tts.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
            override fun onStart(utteranceId: String?) = onSpeakingChanged(true)
            override fun onDone(utteranceId: String?) = onSpeakingChanged(false)

            @Deprecated("Deprecated in Java")
            override fun onError(utteranceId: String?) = onSpeakingChanged(false)
            override fun onStop(utteranceId: String?, interrupted: Boolean) = onSpeakingChanged(false)
        })
        ready = true
        pending?.let { speak(it) }
        pending = null
    }

    fun speak(text: String) {
        if (text.isBlank()) return
        if (!ready) {
            pending = text
            return
        }
        val params = Bundle().apply { putFloat(TextToSpeech.Engine.KEY_PARAM_VOLUME, 1f) }
        tts.speak(text, TextToSpeech.QUEUE_FLUSH, params, "sf-${ids.incrementAndGet()}")
    }

    fun stop() {
        pending = null
        if (ready) tts.stop()
        onSpeakingChanged(false)
    }

    fun shutdown() {
        tts.stop()
        tts.shutdown()
    }
}
