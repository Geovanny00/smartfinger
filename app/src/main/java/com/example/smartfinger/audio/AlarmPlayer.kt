package com.example.smartfinger.audio

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import kotlin.math.abs
import kotlin.math.exp

/**
 * Sirena y pitido sintetizados en PCM, con las mismas frecuencias que la versión web
 * (sierra 960/720 Hz para la sirena, triángulo 620/480 Hz para la advertencia).
 * Se reproducen por el canal de ALARMA, así suenan aunque el volumen multimedia esté bajo.
 */
class AlarmPlayer(context: Context) {

    private val vibrator: Vibrator? = context.getSystemService(Vibrator::class.java)

    private val sirenSamples = buildSiren()
    private val loopTrack: AudioTrack? = runCatching {
        // Sirena de 1 s + 50 ms de silencio = ciclo de 1,05 s, igual que el setInterval web.
        buildTrack(sirenSamples + ShortArray(SAMPLE_RATE / 20)).apply {
            setLoopPoints(0, sirenSamples.size + SAMPLE_RATE / 20, -1)
        }
    }.getOrNull()
    private val pulseTrack: AudioTrack? = runCatching { buildTrack(sirenSamples) }.getOrNull()
    private val beepTrack: AudioTrack? = runCatching { buildTrack(buildWarningBeep()) }.getOrNull()

    var isAlarmLooping: Boolean = false
        private set

    fun startAlarm() {
        if (isAlarmLooping) return
        isAlarmLooping = true
        loopTrack?.restart()
        vibrate()
    }

    fun stopAlarm() {
        isAlarmLooping = false
        runCatching { loopTrack?.stop() }
        vibrator?.cancel()
    }

    fun playSirenPulse() = pulseTrack?.restart()

    fun playWarningBeep() = beepTrack?.restart()

    fun release() {
        stopAlarm()
        listOf(loopTrack, pulseTrack, beepTrack).forEach { runCatching { it?.release() } }
    }

    private fun AudioTrack.restart() {
        runCatching {
            if (playState == AudioTrack.PLAYSTATE_PLAYING) stop()
            reloadStaticData()
            play()
        }
    }

    private fun vibrate() {
        val v = vibrator ?: return
        if (!v.hasVibrator()) return
        val pattern = longArrayOf(0, 600, 300, 600, 300)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            v.vibrate(VibrationEffect.createWaveform(pattern, 0))
        } else {
            @Suppress("DEPRECATION")
            v.vibrate(pattern, 0)
        }
    }

    private fun buildTrack(samples: ShortArray): AudioTrack =
        AudioTrack.Builder()
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_ALARM)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                    .build(),
            )
            .setAudioFormat(
                AudioFormat.Builder()
                    .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                    .setSampleRate(SAMPLE_RATE)
                    .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                    .build(),
            )
            .setTransferMode(AudioTrack.MODE_STATIC)
            .setBufferSizeInBytes(samples.size * 2)
            .build()
            .also { it.write(samples, 0, samples.size) }

    companion object {
        private const val SAMPLE_RATE = 22_050

        /** 1 s de onda de sierra alternando 960/720 Hz cada 250 ms. */
        private fun buildSiren(): ShortArray {
            val n = SAMPLE_RATE
            var phase = 0.0
            return ShortArray(n) { idx ->
                val t = idx.toDouble() / SAMPLE_RATE
                val freq = if ((t / 0.25).toInt() % 2 == 0) 960.0 else 720.0
                phase = (phase + freq / SAMPLE_RATE) % 1.0
                val saw = 2.0 * phase - 1.0
                val env = when {
                    t < 0.04 -> t / 0.04
                    t > 0.92 -> exp(-(t - 0.92) * 60)
                    else -> 1.0
                }
                (saw * env * 0.55 * Short.MAX_VALUE).toInt().toShort()
            }
        }

        /** 0,4 s de onda triangular 620 → 480 Hz con caída exponencial. */
        private fun buildWarningBeep(): ShortArray {
            val n = (SAMPLE_RATE * 0.4).toInt()
            var phase = 0.0
            return ShortArray(n) { idx ->
                val t = idx.toDouble() / SAMPLE_RATE
                val freq = if (t < 0.18) 620.0 else 480.0
                phase = (phase + freq / SAMPLE_RATE) % 1.0
                val tri = 4.0 * abs(phase - 0.5) - 1.0
                val env = if (t < 0.02) t / 0.02 else exp(-(t - 0.02) * 15)
                (tri * env * 0.6 * Short.MAX_VALUE).toInt().toShort()
            }
        }
    }
}
