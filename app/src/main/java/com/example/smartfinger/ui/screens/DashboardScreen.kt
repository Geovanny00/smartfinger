package com.example.smartfinger.ui.screens

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import com.example.smartfinger.ui.components.ConnectionSettingsDialog
import com.example.smartfinger.ui.components.FingersCard
import com.example.smartfinger.ui.components.GestureGuideCard
import com.example.smartfinger.ui.components.HistoryCard
import com.example.smartfinger.ui.components.MessageCard
import com.example.smartfinger.ui.components.PostureCard
import com.example.smartfinger.ui.components.SensorChartsCard
import com.example.smartfinger.ui.components.TopBrandBar
import com.example.smartfinger.ui.theme.BgBottom
import com.example.smartfinger.ui.theme.BgEmergencyTop
import com.example.smartfinger.ui.theme.BgTop
import com.example.smartfinger.viewmodel.ConnectionStatus
import com.example.smartfinger.viewmodel.GloveViewModel

@Composable
fun DashboardScreen(viewModel: GloveViewModel) {
    val state by viewModel.uiState.collectAsState()
    var showSettings by rememberSaveable { mutableStateOf(false) }

    // La pantalla no se apaga mientras la app está abierta (el cuidador debe ver las alertas).
    val view = LocalView.current
    DisposableEffect(view) {
        view.keepScreenOn = true
        onDispose { view.keepScreenOn = false }
    }

    val topColor by animateColorAsState(
        if (state.display.alarmRinging) BgEmergencyTop else BgTop,
        animationSpec = tween(350),
        label = "bg",
    )

    Box(
        modifier = Modifier
            .fillMaxSize()
            .drawBehind {
                drawRect(
                    Brush.radialGradient(
                        0f to topColor,
                        0.7f to BgBottom,
                        center = Offset(size.width / 2f, 0f),
                        radius = size.maxDimension,
                    ),
                )
            },
        contentAlignment = Alignment.TopCenter,
    ) {
        Column(
            verticalArrangement = Arrangement.spacedBy(16.dp),
            modifier = Modifier
                .widthIn(max = 740.dp)
                .fillMaxWidth()
                .safeDrawingPadding()
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
        ) {
            TopBrandBar(
                state.connection,
                state.gloveIp,
                onOpenSettings = { showSettings = true },
                onOpenGuide = viewModel::openGuide,
            )

            MessageCard(
                display = state.display,
                voiceEnabled = state.voiceEnabled,
                isSpeaking = state.isSpeaking,
                onToggleVoice = viewModel::toggleVoice,
                onRepeat = viewModel::repeatMessage,
                onTestSound = viewModel::testSound,
                onSilence = viewModel::silenceAlarm,
            )

            FingersCard(state.display, connected = state.connection == ConnectionStatus.CONNECTED)

            SensorChartsCard(state.sensors)

            PostureCard(state.display.posture, state.calibration, viewModel::calibrate)

            GestureGuideCard()

            HistoryCard(state.history)
        }
    }

    if (showSettings) {
        ConnectionSettingsDialog(
            currentIp = state.gloveIp,
            onDismiss = { showSettings = false },
            onSave = {
                viewModel.updateGloveIp(it)
                showSettings = false
            },
        )
    }
}
