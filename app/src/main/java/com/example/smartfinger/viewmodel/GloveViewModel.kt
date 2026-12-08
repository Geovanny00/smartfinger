package com.example.smartfinger.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.smartfinger.audio.AlarmPlayer
import com.example.smartfinger.audio.SpeechManager
import com.example.smartfinger.data.GloveRepository
import com.example.smartfinger.data.SettingsStore
import com.example.smartfinger.domain.GestureInterpreter
import com.example.smartfinger.domain.GloveDisplayState
import com.example.smartfinger.domain.GloveEvent
import com.example.smartfinger.domain.HistoryKind
import com.example.smartfinger.domain.SensorHistory
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

enum class ConnectionStatus { CONNECTING, CONNECTED, DISCONNECTED }
enum class CalibrationStatus { IDLE, RUNNING, DONE, NO_SENSOR, NO_CONNECTION }

data class HistoryEntry(val id: Long, val text: String, val kind: HistoryKind, val time: String)

data class GloveUiState(
    val display: GloveDisplayState = GloveDisplayState(),
    val connection: ConnectionStatus = ConnectionStatus.CONNECTING,
    val gloveIp: String = SettingsStore.DEFAULT_IP,
    val voiceEnabled: Boolean = true,
    val isSpeaking: Boolean = false,
    val calibration: CalibrationStatus = CalibrationStatus.IDLE,
    val history: List<HistoryEntry> = emptyList(),
    /** Datos de las gráficas "Sensores en vivo". */
    val sensors: SensorHistory = SensorHistory(),
    val onboarding: OnboardingMode = OnboardingMode.HIDDEN,
)

/** FIRST_RUN: bienvenida + guía. HELP: solo la guía (botón "?"). */
enum class OnboardingMode { HIDDEN, FIRST_RUN, HELP }

class GloveViewModel(app: Application) : AndroidViewModel(app) {

    private val settings = SettingsStore(app)
    private val repository = GloveRepository(app)

    private val _uiState = MutableStateFlow(
        GloveUiState(
            gloveIp = settings.gloveIp,
            voiceEnabled = settings.voiceEnabled,
            onboarding = if (settings.onboardingDone) OnboardingMode.HIDDEN else OnboardingMode.FIRST_RUN,
        ),
    )
    val uiState: StateFlow<GloveUiState> = _uiState.asStateFlow()

    private val interpreter = GestureInterpreter()
    private val alarm = AlarmPlayer(app)
    private val speech = SpeechManager(
        context = app,
        onSpeakingChanged = { speaking -> _uiState.update { it.copy(isSpeaking = speaking) } },
        onProblem = { msg -> viewModelScope.launch { addHistory("⚠️ $msg", HistoryKind.WARNING) } },
    )

    private var historyId = 0L
    private var pollingJob: Job? = null

    init {
        addHistory("Listo para comenzar a comunicarse.", HistoryKind.NORMAL, timePrefix = "Inicio • ", withSeconds = false)
        startPolling()
    }

    // ---------------------------------------------------------------- Polling

    private fun startPolling() {
        pollingJob?.cancel()
        pollingJob = viewModelScope.launch {
            var consecutiveFailures = 0
            while (isActive) {
                val ip = _uiState.value.gloveIp
                repository.fetchReading(ip)
                    .onSuccess { reading ->
                        when (_uiState.value.connection) {
                            ConnectionStatus.CONNECTING ->
                                addHistory("📡 Conectado al guante ($ip).", HistoryKind.NORMAL)
                            ConnectionStatus.DISCONNECTED ->
                                addHistory("📡 Conexión con el guante recuperada.", HistoryKind.NORMAL)
                            ConnectionStatus.CONNECTED -> Unit
                        }
                        consecutiveFailures = 0
                        val events = interpreter.process(reading)
                        _uiState.update {
                            it.copy(
                                display = interpreter.state,
                                connection = ConnectionStatus.CONNECTED,
                                sensors = it.sensors.push(reading),
                            )
                        }
                        events.forEach(::handleEvent)
                    }
                    .onFailure {
                        consecutiveFailures++
                        if (consecutiveFailures >= FAILURES_BEFORE_DISCONNECT &&
                            _uiState.value.connection != ConnectionStatus.DISCONNECTED
                        ) {
                            if (_uiState.value.connection == ConnectionStatus.CONNECTED) {
                                addHistory("📡 Se perdió la conexión con el guante.", HistoryKind.WARNING)
                            }
                            _uiState.update { it.copy(connection = ConnectionStatus.DISCONNECTED) }
                        }
                    }
                delay(POLL_INTERVAL_MS)
            }
        }
    }

    private fun handleEvent(event: GloveEvent) {
        when (event) {
            is GloveEvent.Speak -> speak(event.text, event.force)
            GloveEvent.SirenPulse -> alarm.playSirenPulse()
            GloveEvent.WarningBeep -> alarm.playWarningBeep()
            GloveEvent.StartAlarm -> alarm.startAlarm()
            GloveEvent.StopAlarm -> alarm.stopAlarm()
            is GloveEvent.AddHistory -> addHistory(event.text, event.kind)
        }
    }

    // ---------------------------------------------------------------- Acciones de la UI

    fun toggleVoice() {
        val enabled = !_uiState.value.voiceEnabled
        settings.voiceEnabled = enabled
        _uiState.update { it.copy(voiceEnabled = enabled) }
        if (enabled) speak("Voz alta activada.") else speech.stop()
    }

    fun repeatMessage() = speak(interpreter.textToRepeat, force = true)

    fun testSound() {
        alarm.playSirenPulse()
        speak("El sonido y la voz funcionan a volumen alto.", force = true)
    }

    fun silenceAlarm() {
        alarm.stopAlarm()
        interpreter.silenceAlarm()
        _uiState.update { it.copy(display = interpreter.state) }
    }

    fun calibrate() {
        if (_uiState.value.calibration != CalibrationStatus.IDLE) return
        viewModelScope.launch {
            _uiState.update { it.copy(calibration = CalibrationStatus.RUNNING) }
            // El ESP32 recalibra el flex siempre; "ok" indica si también pudo
            // fijar la postura con el MPU-6050 (igual que la página web).
            val result = repository.calibrate(_uiState.value.gloveIp)
            val status = when (result.getOrNull()) {
                true -> {
                    addHistory("🎯 Posición inicial de la mano calibrada.", HistoryKind.NORMAL)
                    CalibrationStatus.DONE
                }
                false -> {
                    addHistory("⚠️ No se pudo calibrar: sensor de postura no detectado.", HistoryKind.WARNING)
                    CalibrationStatus.NO_SENSOR
                }
                null -> CalibrationStatus.NO_CONNECTION
            }
            _uiState.update { it.copy(calibration = status) }
            delay(1_800)
            _uiState.update { it.copy(calibration = CalibrationStatus.IDLE) }
        }
    }

    fun openGuide() = _uiState.update { it.copy(onboarding = OnboardingMode.HELP) }

    fun finishOnboarding() {
        settings.onboardingDone = true
        _uiState.update { it.copy(onboarding = OnboardingMode.HIDDEN) }
    }

    fun updateGloveIp(ip: String) {
        val clean = ip.trim()
        if (clean.isEmpty() || clean == _uiState.value.gloveIp) return
        settings.gloveIp = clean
        _uiState.update { it.copy(gloveIp = clean, connection = ConnectionStatus.CONNECTING) }
        startPolling()
    }

    // ---------------------------------------------------------------- Utilidades

    private fun speak(text: String, force: Boolean = false) {
        if (!force && !_uiState.value.voiceEnabled) return
        speech.speak(text)
    }

    private fun addHistory(
        text: String,
        kind: HistoryKind,
        timePrefix: String = "",
        withSeconds: Boolean = true,
    ) {
        if (text.isBlank()) return
        val pattern = if (withSeconds) "HH:mm:ss" else "HH:mm"
        val time = timePrefix + SimpleDateFormat(pattern, Locale.getDefault()).format(Date())
        val entry = HistoryEntry(historyId++, text, kind, time)
        _uiState.update { it.copy(history = (listOf(entry) + it.history).take(MAX_HISTORY)) }
    }

    override fun onCleared() {
        pollingJob?.cancel()
        alarm.release()
        speech.shutdown()
        repository.close()
        super.onCleared()
    }

    companion object {
        /** Igual que el `setInterval(..., 250)` de la página web. */
        private const val POLL_INTERVAL_MS = 250L
        private const val FAILURES_BEFORE_DISCONNECT = 4
        private const val MAX_HISTORY = 15
    }
}
