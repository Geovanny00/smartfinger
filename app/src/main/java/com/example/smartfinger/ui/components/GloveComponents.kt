package com.example.smartfinger.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.text.style.TextOverflow
import com.example.smartfinger.ui.theme.BgTop
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.smartfinger.domain.Finger
import com.example.smartfinger.domain.GestureDictionary
import com.example.smartfinger.domain.GloveDisplayState
import com.example.smartfinger.domain.HistoryKind
import com.example.smartfinger.domain.PostureState
import com.example.smartfinger.domain.PostureStatus
import com.example.smartfinger.domain.Tone
import com.example.smartfinger.ui.theme.Amber
import com.example.smartfinger.ui.theme.AmberPale
import com.example.smartfinger.ui.theme.AmberSoft
import com.example.smartfinger.ui.theme.Blue
import com.example.smartfinger.ui.theme.CardBorder
import com.example.smartfinger.ui.theme.CardBottom
import com.example.smartfinger.ui.theme.CardTop
import com.example.smartfinger.ui.theme.Cyan
import com.example.smartfinger.ui.theme.CyanBadge
import com.example.smartfinger.ui.theme.Green
import com.example.smartfinger.ui.theme.GreenStrong
import com.example.smartfinger.ui.theme.Indigo
import com.example.smartfinger.ui.theme.Inset
import com.example.smartfinger.ui.theme.Red
import com.example.smartfinger.ui.theme.RedPale
import com.example.smartfinger.ui.theme.RedSoft
import com.example.smartfinger.ui.theme.Slate
import com.example.smartfinger.ui.theme.TextDim
import com.example.smartfinger.ui.theme.TextMuted
import com.example.smartfinger.ui.theme.TextPrimary
import com.example.smartfinger.ui.theme.TextSoft
import com.example.smartfinger.viewmodel.CalibrationStatus
import com.example.smartfinger.viewmodel.ConnectionStatus
import com.example.smartfinger.viewmodel.HistoryEntry

// ============================================================ Piezas básicas

@Composable
fun GlassCard(
    modifier: Modifier = Modifier,
    background: Brush = Brush.verticalGradient(listOf(CardTop, CardBottom)),
    borderColor: Color = CardBorder,
    borderWidth: Dp = 1.dp,
    glowColor: Color = Color.Black.copy(alpha = 0.55f),
    glowElevation: Dp = 12.dp,
    horizontalAlignment: Alignment.Horizontal = Alignment.Start,
    content: @Composable ColumnScope.() -> Unit,
) {
    val shape = RoundedCornerShape(18.dp)
    Column(
        modifier = modifier
            .fillMaxWidth()
            .shadow(glowElevation, shape, ambientColor = glowColor, spotColor = glowColor)
            .clip(shape)
            .background(CardBottom.copy(alpha = 1f))
            .background(background)
            .border(borderWidth, borderColor, shape)
            .padding(18.dp),
        horizontalAlignment = horizontalAlignment,
        content = content,
    )
}

enum class PillStyle(val border: Color, val background: Color, val text: Color) {
    GREEN(GreenStrong, Color(0xE6171F2E), Color(0xFFDCFCE7)),
    NEUTRAL(Slate, Color(0xE6171F2E), Color(0xFFE2E8F0)),
    PURPLE(Indigo.copy(alpha = 0.45f), Color(0x59312E81), Color(0xFFE0E7FF)),
    CYAN(Cyan, Color(0xE6171F2E), Color(0xFFE0F2FE)),
    RED(Red, Color(0x8C7F1D1D), Color(0xFFFEE2E2)),
    AMBER(Amber, Color(0x7378350F), Color(0xFFFEF3C7)),
}

@Composable
fun PillButton(text: String, style: PillStyle, onClick: () -> Unit, modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .clip(CircleShape)
            .background(style.background)
            .border(1.dp, style.border, CircleShape)
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 10.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(text, color = style.text, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
    }
}

@Composable
fun StatusBadge(text: String, background: Color, textColor: Color, modifier: Modifier = Modifier) {
    Text(
        text = text,
        color = textColor,
        fontSize = 12.sp,
        fontWeight = FontWeight.ExtraBold,
        modifier = modifier
            .shadow(6.dp, CircleShape, ambientColor = background, spotColor = background)
            .clip(CircleShape)
            .background(background)
            .padding(horizontal = 12.dp, vertical = 4.dp),
    )
}

@Composable
internal fun SectionTitle(text: String) {
    Text(
        text.uppercase(),
        color = TextSoft,
        fontSize = 13.sp,
        fontWeight = FontWeight.Bold,
        letterSpacing = 1.4.sp,
    )
}

// ============================================================ Barra superior

@Composable
fun TopBrandBar(connection: ConnectionStatus, ip: String, onOpenSettings: () -> Unit, onOpenGuide: () -> Unit) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 4.dp),
    ) {
        SmartFingerLogo(Modifier.size(32.dp))
        Spacer(Modifier.width(10.dp))
        // En pantallas angostas el título se achica hasta caber, en vez de cortarse.
        var titleScale by remember { mutableStateOf(1f) }
        Text(
            buildAnnotatedString {
                withStyle(SpanStyle(color = Color(0xFFF0F6FC))) { append("SMART") }
                withStyle(SpanStyle(color = Cyan)) { append("FINGER") }
            },
            fontSize = 16.sp * titleScale,
            fontWeight = FontWeight.ExtraBold,
            letterSpacing = 1.5.sp * titleScale,
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Clip,
            onTextLayout = { if (it.hasVisualOverflow && titleScale > 0.6f) titleScale *= 0.93f },
            // El título es lo único que cede espacio: así la pastilla de conexión y
            // el botón «?» nunca quedan aplastados en pantallas angostas.
            modifier = Modifier.weight(1f),
        )
        Spacer(Modifier.width(8.dp))
        val (dot, label) = when (connection) {
            ConnectionStatus.CONNECTED -> Green to "Conectado"
            ConnectionStatus.CONNECTING -> AmberSoft to "Buscando…"
            ConnectionStatus.DISCONNECTED -> Red to "Sin conexión"
        }
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .clip(CircleShape)
                .background(Inset)
                .border(1.dp, dot.copy(alpha = 0.5f), CircleShape)
                .clickable(onClick = onOpenSettings)
                .padding(horizontal = 10.dp, vertical = 7.dp),
        ) {
            Box(
                Modifier
                    .size(8.dp)
                    .shadow(4.dp, CircleShape, spotColor = dot)
                    .background(dot, CircleShape),
            )
            Spacer(Modifier.width(6.dp))
            // Solo el estado, en una línea: la IP se consulta y cambia en ⚙.
            Text(
                label,
                color = TextSoft,
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                softWrap = false,
            )
            Spacer(Modifier.width(6.dp))
            Text("⚙", color = TextMuted, fontSize = 13.sp)
        }
        Spacer(Modifier.width(8.dp))
        // Vuelve a abrir la guía de uso: relleno celeste para que se vea siempre,
        // esté o no conectado el guante.
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(34.dp)
                .shadow(8.dp, CircleShape, spotColor = Cyan, ambientColor = Cyan)
                .clip(CircleShape)
                .background(Cyan)
                .clickable(onClick = onOpenGuide),
        ) {
            Text("?", color = BgTop, fontSize = 18.sp, fontWeight = FontWeight.Black)
        }
    }
}

// ============================================================ Mensaje principal

@Composable
fun MessageCard(
    display: GloveDisplayState,
    voiceEnabled: Boolean,
    isSpeaking: Boolean,
    onToggleVoice: () -> Unit,
    onRepeat: () -> Unit,
    onTestSound: () -> Unit,
    onSilence: () -> Unit,
) {
    val mode = when {
        display.warningMode -> CardMode.WARNING
        display.alarmRinging -> CardMode.EMERGENCY
        else -> CardMode.NORMAL
    }
    // La animación de pulso solo corre cuando hay algo urgente que mostrar.
    val pulseFactor = rememberPulse(display.alarmRinging || display.message.sentenceTone == Tone.ALERT)
    val background = when (mode) {
        CardMode.NORMAL -> Brush.radialGradient(listOf(Color(0x731E3A5F), CardBottom))
        CardMode.EMERGENCY -> Brush.radialGradient(listOf(Color(0xA6991B1B), Color(0xFA180A0E)))
        CardMode.WARNING -> Brush.radialGradient(listOf(Color(0x8C92400E), Color(0xFA18100A)))
    }
    val border = when (mode) {
        CardMode.NORMAL -> CardBorder
        CardMode.EMERGENCY -> Red
        CardMode.WARNING -> Amber
    }
    val glow = when (mode) {
        CardMode.NORMAL -> Color.Black.copy(alpha = 0.55f)
        CardMode.EMERGENCY -> Red.copy(alpha = 0.4f + 0.5f * pulseFactor)
        CardMode.WARNING -> Amber.copy(alpha = 0.5f)
    }

    GlassCard(
        background = background,
        borderColor = border,
        borderWidth = if (mode == CardMode.NORMAL) 1.dp else 2.dp,
        glowColor = glow,
        glowElevation = if (mode == CardMode.EMERGENCY) (14 + 14 * pulseFactor).dp else 12.dp,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            "LO QUE QUIERO DECIR",
            color = TextMuted,
            fontSize = 12.sp,
            fontWeight = FontWeight.SemiBold,
            letterSpacing = 2.sp,
        )
        Spacer(Modifier.height(10.dp))

        val msg = display.message
        val sentenceColor by animateColorAsState(
            when (msg.sentenceTone) {
                Tone.NORMAL -> Blue
                Tone.ALERT -> RedSoft
                Tone.WARNING -> AmberSoft
                Tone.LOCKED -> TextMuted
            },
            label = "sentenceColor",
        )
        Box(
            Modifier
                .fillMaxWidth()
                .height(96.dp),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                msg.sentence,
                color = sentenceColor,
                fontSize = 26.sp,
                lineHeight = 32.sp,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center,
                modifier = Modifier.scale(if (msg.sentenceTone == Tone.ALERT) 1f + 0.03f * pulseFactor else 1f),
            )
        }
        Text(
            msg.status,
            color = when (msg.statusTone) {
                Tone.NORMAL -> Green
                Tone.ALERT -> RedPale
                Tone.WARNING -> AmberPale
                Tone.LOCKED -> TextMuted
            },
            fontSize = 13.sp,
            fontWeight = if (msg.statusTone == Tone.NORMAL) FontWeight.SemiBold else FontWeight.Bold,
            textAlign = TextAlign.Center,
        )

        AnimatedVisibility(isSpeaking) {
            Text(
                "🔊 Hablando en voz alta...",
                color = Cyan,
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier
                    .padding(top = 10.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(Cyan.copy(alpha = 0.14f))
                    .border(1.dp, Cyan.copy(alpha = 0.5f), RoundedCornerShape(14.dp))
                    .padding(horizontal = 14.dp, vertical = 4.dp),
            )
        }

        Spacer(Modifier.height(16.dp))
        @OptIn(ExperimentalLayoutApi::class)
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterHorizontally),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.fillMaxWidth(),
        ) {
            PillButton(
                if (voiceEnabled) "🔊 Voz Alta: ON" else "🔇 Voz Alta: OFF",
                if (voiceEnabled) PillStyle.GREEN else PillStyle.NEUTRAL,
                onToggleVoice,
            )
            PillButton("🗣️ Repetir Mensaje", PillStyle.PURPLE, onRepeat)
            PillButton("🔉 Probar Sonido", PillStyle.CYAN, onTestSound)
            if (display.alarmRinging) {
                PillButton("🔇 Silenciar Alarma", PillStyle.RED, onSilence)
            }
        }

        Spacer(Modifier.height(14.dp))
        val active = display.alarmRinging
        Text(
            if (active) "¡ALARMA DE EMERGENCIA ACTIVADA!" else "ALARMA DE EMERGENCIA EN ESPERA",
            color = if (active) Color.White else TextDim,
            fontSize = 12.5.sp,
            fontWeight = FontWeight.ExtraBold,
            letterSpacing = 0.8.sp,
            modifier = Modifier
                .scale(if (active) 0.985f + 0.035f * pulseFactor else 1f)
                .clip(CircleShape)
                .background(if (active) Color(0xFFDC2626) else Color.Transparent)
                .border(1.dp, if (active) RedPale else TextDim.copy(alpha = 0.25f), CircleShape)
                .padding(horizontal = 16.dp, vertical = 6.dp),
        )
    }
}

private enum class CardMode { NORMAL, EMERGENCY, WARNING }

@Composable
private fun rememberPulse(active: Boolean): Float {
    if (!active) return 0f
    val pulse = rememberInfiniteTransition(label = "pulse")
    val factor by pulse.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(700), RepeatMode.Reverse),
        label = "pulseFactor",
    )
    return factor
}

// ============================================================ Dedos

@Composable
fun FingersCard(display: GloveDisplayState, connected: Boolean) {
    GlassCard {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
            Box(Modifier.weight(1f)) { SectionTitle("Movimiento de los dedos") }
            Spacer(Modifier.width(8.dp))
            BentCounter(display)
        }
        Spacer(Modifier.height(16.dp))

        Row(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            modifier = Modifier
                .fillMaxWidth()
                .alpha(if (display.fingersLocked) 0.42f else 1f),
        ) {
            Finger.entries.forEachIndexed { index, finger ->
                val state = display.fingers[index]
                FingerSlot(finger, state.bent, state.label, Modifier.weight(1f))
            }
        }

        Spacer(Modifier.height(14.dp))
        val led = if (connected) Green else Red
        Row(
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .clip(CircleShape)
                .background(Inset)
                .border(1.dp, Cyan.copy(alpha = 0.2f), CircleShape)
                .padding(vertical = 9.dp),
        ) {
            Box(
                Modifier
                    .size(8.dp)
                    .background(led, CircleShape),
            )
            Spacer(Modifier.width(8.dp))
            Text(
                if (connected) "GUANTE SMARTFINGER CONECTADO" else "GUANTE DESCONECTADO",
                color = TextMuted,
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 1.6.sp,
            )
        }
    }
}

/** Cinco puntos con el color de cada dedo + "2 de 5". */
@Composable
private fun BentCounter(display: GloveDisplayState) {
    val locked = display.fingersLocked
    val bent = if (locked) 0 else display.fingers.count { it.bent }
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .clip(CircleShape)
            .background(Inset)
            .border(1.dp, (if (locked) TextDim else Cyan).copy(alpha = 0.35f), CircleShape)
            .padding(horizontal = 12.dp, vertical = 6.dp),
    ) {
        Finger.entries.forEachIndexed { i, finger ->
            val on = !locked && display.fingers[i].bent
            val dot by animateColorAsState(
                if (on) finger.palette.accent else TextDim.copy(alpha = 0.35f),
                label = "dot${finger.name}",
            )
            Box(
                Modifier
                    .padding(horizontal = 2.dp)
                    .size(8.dp)
                    .background(dot, CircleShape),
            )
        }
        Spacer(Modifier.width(8.dp))
        Text(
            if (locked) "Bloqueados" else "$bent de 5",
            color = if (locked) TextMuted else TextPrimary,
            fontSize = 12.sp,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
        )
    }
}

@Composable
private fun FingerSlot(finger: Finger, bent: Boolean, label: String, modifier: Modifier = Modifier) {
    val pal = finger.palette
    val shape = RoundedCornerShape(14.dp)
    val borderColor by animateColorAsState(if (bent) pal.accent else pal.border, label = "border")
    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = modifier) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier
                .fillMaxWidth()
                .height(172.dp)
                .shadow(if (bent) 12.dp else 4.dp, shape, ambientColor = pal.glow, spotColor = pal.accent)
                .clip(shape)
                // Base opaca: evita que la sombra se transparente a través del degradado.
                .background(Color(0xFF0C101A))
                .background(Brush.verticalGradient(listOf(pal.bgTop, Color(0xF20C101A))))
                .border(1.5.dp, borderColor, shape)
                .padding(top = 12.dp),
        ) {
            Text(
                finger.label.uppercase(),
                color = pal.accent,
                fontSize = 10.sp,
                fontWeight = FontWeight.ExtraBold,
                letterSpacing = 0.6.sp,
                maxLines = 1,
            )
            Spacer(Modifier.weight(1f))
            AnimatedFinger(finger, bent)
        }
        Spacer(Modifier.height(8.dp))
        Text(
            label,
            color = if (bent) pal.accent else TextMuted,
            fontSize = 9.5.sp,
            fontWeight = if (bent) FontWeight.ExtraBold else FontWeight.Bold,
            letterSpacing = 0.5.sp,
            textAlign = TextAlign.Center,
            maxLines = 2,
        )
    }
}

// ============================================================ Postura (MPU-6050)

@Composable
fun PostureCard(posture: PostureState, calibration: CalibrationStatus, onCalibrate: () -> Unit) {
    GlassCard {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
            Box(Modifier.weight(1f)) { SectionTitle("Postura y protección") }
            when (posture.status) {
                PostureStatus.NO_SENSOR -> StatusBadge("SIN SENSOR", TextDim, Color(0xFFF8FAFC))
                PostureStatus.DAMAGE_RISK -> StatusBadge("⚠️ RIESGO SENSORES", Amber, Color(0xFF451A03))
                PostureStatus.LOCKED -> StatusBadge("🔒 BLOQUEADO", TextDim, Color(0xFFF8FAFC))
                PostureStatus.ACTIVE -> StatusBadge("POSICIÓN ACTIVA", CyanBadge, Color(0xFF082F49))
            }
        }
        Spacer(Modifier.height(12.dp))

        val (summary, color) = when (posture.status) {
            PostureStatus.NO_SENSOR -> "Sensor de postura no detectado" to TextMuted
            PostureStatus.DAMAGE_RISK -> "Movimiento brusco detectado: mueve la mano más despacio" to AmberPale
            PostureStatus.LOCKED -> "Mano abajo: sensores desactivados" to TextMuted
            PostureStatus.ACTIVE -> "Mano en posición correcta para usar los sensores" to Green
        }
        Text(summary, color = color, fontSize = 13.sp, fontWeight = FontWeight.Bold)
        Text(
            if (posture.status == PostureStatus.NO_SENSOR) {
                "Protección de postura inactiva"
            } else {
                "Desviación desde posición inicial: ${posture.angle}°"
            },
            color = TextMuted,
            fontSize = 12.sp,
            modifier = Modifier.padding(top = 6.dp),
        )
        Spacer(Modifier.height(12.dp))
        PillButton(
            when (calibration) {
                CalibrationStatus.IDLE -> "🎯 Fijar Posición Inicial"
                CalibrationStatus.RUNNING -> "⏳ Calibrando..."
                CalibrationStatus.DONE -> "✅ Posición Guardada"
                CalibrationStatus.NO_SENSOR -> "⚠️ Sin sensor de postura"
                CalibrationStatus.NO_CONNECTION -> "⚠️ Sin conexión"
            },
            PillStyle.AMBER,
            onClick = { if (calibration == CalibrationStatus.IDLE) onCalibrate() },
        )

        AnimatedVisibility(
            posture.status == PostureStatus.DAMAGE_RISK,
            enter = expandVertically(),
            exit = shrinkVertically(),
        ) {
            Text(
                "⚠️ ¡CUIDADO! Movimiento excesivo hacia los lados o adelante/atrás: puede dañar los sensores y el flex.",
                color = Color(0xFFFEF3C7),
                fontSize = 13.sp,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center,
                modifier = Modifier
                    .padding(top = 12.dp)
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(Color(0x8C9A3412))
                    .border(BorderStroke(1.5.dp, Amber), RoundedCornerShape(12.dp))
                    .padding(horizontal = 14.dp, vertical = 10.dp),
            )
        }
    }
}

// ============================================================ Guía de gestos

@Composable
fun GestureGuideCard() {
    var expanded by rememberSaveable { mutableStateOf(false) }
    GlassCard {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .clickable { expanded = !expanded },
        ) {
            Box(Modifier.weight(1f)) { SectionTitle("Guía de gestos") }
            Text(if (expanded) "Ocultar ▲" else "Ver ▼", color = Cyan, fontSize = 12.sp, fontWeight = FontWeight.Bold)
        }
        AnimatedVisibility(expanded, enter = expandVertically(), exit = shrinkVertically()) {
            Column(Modifier.padding(top = 12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    "Mantén el gesto ~1 segundo para confirmarlo. Orden: P · I · M · A · Me",
                    color = TextMuted,
                    fontSize = 12.sp,
                )
                GestureDictionary.guide.forEach { entry ->
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(if (entry.alert) Color(0x8C450A0A) else Inset)
                            .padding(horizontal = 10.dp, vertical = 8.dp),
                    ) {
                        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            Finger.entries.forEachIndexed { i, f ->
                                val on = entry.fingers[i]
                                Box(
                                    Modifier
                                        .size(12.dp)
                                        .clip(CircleShape)
                                        .background(if (on) f.palette.accent else Color.Transparent)
                                        .border(1.5.dp, f.palette.accent.copy(alpha = if (on) 1f else 0.45f), CircleShape),
                                )
                            }
                        }
                        Spacer(Modifier.width(12.dp))
                        Text(
                            entry.text,
                            color = if (entry.alert) Color(0xFFFECACA) else Color(0xFFE2E8F0),
                            fontSize = 13.sp,
                            fontWeight = if (entry.alert) FontWeight.SemiBold else FontWeight.Normal,
                        )
                    }
                }
            }
        }
    }
}

// ============================================================ Historial

@Composable
fun HistoryCard(history: List<HistoryEntry>) {
    GlassCard {
        Text(
            "MENSAJES RECIENTES",
            color = TextMuted,
            fontSize = 12.5.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = 1.2.sp,
        )
        Spacer(Modifier.height(12.dp))
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            history.forEach { HistoryRow(it) }
        }
    }
}

@Composable
private fun HistoryRow(entry: HistoryEntry) {
    val (accent, bg, fg) = when (entry.kind) {
        HistoryKind.NORMAL -> Triple(Cyan, Inset, Color(0xFFE2E8F0))
        HistoryKind.EMERGENCY -> Triple(Red, Color(0x8C450A0A), Color(0xFFFECACA))
        HistoryKind.WARNING -> Triple(Amber, Color(0x7378350F), Color(0xFFFEF3C7))
    }
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(bg),
    ) {
        Box(
            Modifier
                .width(3.dp)
                .height(40.dp)
                .background(accent),
        )
        Text(
            entry.text,
            color = fg,
            fontSize = 13.sp,
            fontWeight = if (entry.kind == HistoryKind.NORMAL) FontWeight.Normal else FontWeight.SemiBold,
            modifier = Modifier
                .weight(1f)
                .padding(horizontal = 12.dp, vertical = 10.dp),
        )
        Text(entry.time, color = TextDim, fontSize = 11.5.sp, modifier = Modifier.padding(end = 12.dp))
    }
}

// ============================================================ Ajustes de conexión

@Composable
fun ConnectionSettingsDialog(currentIp: String, onDismiss: () -> Unit, onSave: (String) -> Unit) {
    var ip by remember { mutableStateOf(currentIp) }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = CardBottom,
        titleContentColor = TextPrimary,
        textContentColor = TextSoft,
        title = { Text("Conexión con el guante") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    "1. Conecta el teléfono a la red Wi-Fi «SmartFinger_Hub» (clave 12345678).\n" +
                        "2. Si Android avisa que la red no tiene Internet, elige «Mantener conexión».\n" +
                        "3. La IP del ESP32 en modo punto de acceso es 192.168.4.1.",
                    fontSize = 13.sp,
                )
                OutlinedTextField(
                    value = ip,
                    onValueChange = { ip = it },
                    singleLine = true,
                    label = { Text("IP del guante") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri),
                )
            }
        },
        confirmButton = {
            TextButton(onClick = { onSave(ip) }) { Text("Guardar", color = Cyan) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancelar", color = TextMuted) }
        },
    )
}
