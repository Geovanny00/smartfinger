package com.example.smartfinger.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.smartfinger.domain.Finger
import com.example.smartfinger.domain.GestureDictionary
import com.example.smartfinger.ui.components.AnimatedFinger
import com.example.smartfinger.ui.components.HandIcon
import com.example.smartfinger.ui.components.SmartFingerLogo
import com.example.smartfinger.ui.components.palette
import com.example.smartfinger.ui.theme.Amber
import com.example.smartfinger.ui.theme.BgBottom
import com.example.smartfinger.ui.theme.BgTop
import com.example.smartfinger.ui.theme.CardBorder
import com.example.smartfinger.ui.theme.CardBottom
import com.example.smartfinger.ui.theme.CardTop
import com.example.smartfinger.ui.theme.Cyan
import com.example.smartfinger.ui.theme.Green
import com.example.smartfinger.ui.theme.Indigo
import com.example.smartfinger.ui.theme.Inset
import com.example.smartfinger.ui.theme.Red
import com.example.smartfinger.ui.theme.TextDim
import com.example.smartfinger.ui.theme.TextMuted
import com.example.smartfinger.ui.theme.TextPrimary
import com.example.smartfinger.ui.theme.TextSoft
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * Bienvenida + guía de uso. Se muestra la primera vez que se abre la app y
 * después con el botón "?" de la barra superior (en ese caso sin la bienvenida).
 */
@Composable
fun OnboardingScreen(showWelcome: Boolean, onFinish: () -> Unit) {
    var stage by rememberSaveable { mutableIntStateOf(if (showWelcome) STAGE_WELCOME else STAGE_TUTORIAL) }

    Box(
        Modifier
            .fillMaxSize()
            .drawBehind {
                drawRect(
                    Brush.radialGradient(
                        0f to BgTop,
                        0.7f to BgBottom,
                        center = Offset(size.width / 2f, 0f),
                        radius = size.maxDimension,
                    ),
                )
            },
        contentAlignment = Alignment.TopCenter,
    ) {
        AnimatedContent(
            targetState = stage,
            transitionSpec = { fadeIn(tween(450)) togetherWith fadeOut(tween(250)) },
            label = "onboardingStage",
            modifier = Modifier.widthIn(max = 600.dp),
        ) { s ->
            if (s == STAGE_WELCOME) {
                WelcomeView(onStart = { stage = STAGE_TUTORIAL }, onSkip = onFinish)
            } else {
                TutorialView(
                    onFinish = onFinish,
                    onBackFromFirst = if (showWelcome) ({ stage = STAGE_WELCOME }) else onFinish,
                )
            }
        }
    }
}

private const val STAGE_WELCOME = 0
private const val STAGE_TUTORIAL = 1

// ============================================================ Bienvenida

@Composable
private fun WelcomeView(onStart: () -> Unit, onSkip: () -> Unit) {
    // Los elementos aparecen uno tras otro.
    var shown by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { shown = true }

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .fillMaxSize()
            .safeDrawingPadding()
            .padding(horizontal = 24.dp, vertical = 16.dp),
    ) {
        // Contenido centrado; si la pantalla es pequeña, se desplaza.
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
        ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.verticalScroll(rememberScrollState()),
        ) {
        AnimatedVisibility(shown, enter = fadeIn(tween(600)) + scaleIn(tween(600), initialScale = 0.6f)) {
            GlowingLogo()
        }
        Spacer(Modifier.height(18.dp))
        AnimatedVisibility(shown, enter = fadeIn(tween(600, delayMillis = 250))) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    buildAnnotatedString {
                        withStyle(SpanStyle(color = Color(0xFFF0F6FC))) { append("SMART") }
                        withStyle(SpanStyle(color = Cyan)) { append("FINGER") }
                    },
                    fontSize = 30.sp,
                    fontWeight = FontWeight.ExtraBold,
                    letterSpacing = 3.sp,
                )
                Text(
                    "COMUNICADOR PERSONAL",
                    color = TextMuted,
                    fontSize = 12.sp,
                    letterSpacing = 2.sp,
                    fontWeight = FontWeight.SemiBold,
                )
            }
        }

        Spacer(Modifier.height(28.dp))
        AnimatedVisibility(
            shown,
            enter = fadeIn(tween(700, delayMillis = 450)) + slideInVertically(tween(700, delayMillis = 450)) { it / 3 },
        ) {
            WavingHand(Modifier.fillMaxWidth())
        }

        Spacer(Modifier.height(28.dp))
        AnimatedVisibility(shown, enter = fadeIn(tween(700, delayMillis = 700))) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    "Tus dedos hablan por ti",
                    color = TextPrimary,
                    fontSize = 26.sp,
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center,
                )
                Spacer(Modifier.height(10.dp))
                Text(
                    "Un guante que convierte los movimientos de tu mano en frases que el teléfono dice en voz alta.",
                    color = TextMuted,
                    fontSize = 15.sp,
                    lineHeight = 22.sp,
                    textAlign = TextAlign.Center,
                )
            }
        }

        }
        }

        Spacer(Modifier.height(16.dp))
        PrimaryButton("Comenzar", onStart, Modifier.fillMaxWidth())
        Spacer(Modifier.height(6.dp))
        Text(
            "Ya sé usarla, ir a la app",
            color = TextMuted,
            fontSize = 14.sp,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier
                .clip(CircleShape)
                .clickable(onClick = onSkip)
                .padding(horizontal = 16.dp, vertical = 12.dp),
        )
    }
}

@Composable
private fun GlowingLogo() {
    val pulse = rememberInfiniteTransition(label = "logo")
    val glow by pulse.animateFloat(
        0.35f, 0.8f,
        infiniteRepeatable(tween(1400, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "glow",
    )
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .size(132.dp)
            .drawBehind {
                drawCircle(
                    Brush.radialGradient(listOf(Cyan.copy(alpha = glow * 0.55f), Color.Transparent)),
                    radius = size.minDimension * 0.75f,
                )
            }
            .clip(CircleShape)
            .background(Inset)
            .border(1.5.dp, Cyan.copy(alpha = 0.3f + glow * 0.5f), CircleShape),
    ) {
        SmartFingerLogo(Modifier.fillMaxSize())
    }
}

/** Los cinco dedos se doblan uno tras otro, como una ola o un saludo. */
@Composable
private fun WavingHand(modifier: Modifier = Modifier) {
    var step by remember { mutableIntStateOf(-1) }
    LaunchedEffect(Unit) {
        while (true) {
            delay(330)
            step = (step + 1) % 9   // 5 dedos + una pausa corta con la mano abierta
        }
    }
    MiniHand(bent = Finger.entries.map { it.ordinal == step }, modifier = modifier)
}

// ============================================================ Guía paso a paso

private enum class Illustration { CONNECT, PHRASES, YES_NO, EMERGENCY, POSTURE, READY }

private data class TutorialStep(
    val tag: String,
    val accent: Color,
    val title: String,
    val body: String,
    val tips: List<String>,
    val illustration: Illustration,
)

private val tutorialSteps = listOf(
    TutorialStep(
        tag = "Conectar",
        accent = Cyan,
        title = "Conecta el guante",
        body = "El guante tiene su propia red Wi-Fi. Solo une el teléfono a ella.",
        tips = listOf(
            "Enciende el guante con el dedo índice estirado.",
            "En el Wi-Fi del teléfono elige «SmartFinger_Hub». La clave es 12345678.",
            "Si el teléfono dice que no hay Internet, toca «Mantener conexión».",
            "Arriba en la app verás un punto verde: «Conectado».",
        ),
        illustration = Illustration.CONNECT,
    ),
    TutorialStep(
        tag = "Hablar",
        accent = Green,
        title = "Dobla los dedos para hablar",
        body = "Cada forma de la mano es una frase. Mantén el gesto un segundo y el teléfono la dice en voz alta.",
        tips = listOf(
            "El medio, el anular y el meñique se combinan para formar frases.",
            "La frase aparece en grande y queda guardada en el historial.",
            "¿No la escucharon? Toca «Repetir mensaje».",
        ),
        illustration = Illustration.PHRASES,
    ),
    TutorialStep(
        tag = "Responder",
        accent = Finger.INDICE.palette.accent,
        title = "El índice dice Sí o No",
        body = "El dedo índice mide cuánto lo doblas. Así puedes responder rápido.",
        tips = listOf(
            "Dóblalo un poco: «Sí, estoy de acuerdo».",
            "Dóblalo del todo: «No, no estoy de acuerdo».",
            "Deja los demás dedos estirados.",
        ),
        illustration = Illustration.YES_NO,
    ),
    TutorialStep(
        tag = "Emergencia",
        accent = Red,
        title = "El pulgar pide ayuda",
        body = "Si doblas el pulgar, suena una alarma fuerte y la pantalla se pone roja para avisar a quien te cuida.",
        tips = listOf(
            "Mantén el pulgar doblado medio segundo para activarla.",
            "Al estirar el pulgar, la alarma se apaga.",
            "También se apaga con el botón «Silenciar alarma».",
        ),
        illustration = Illustration.EMERGENCY,
    ),
    TutorialStep(
        tag = "Postura",
        accent = Amber,
        title = "Cuida la posición de la mano",
        body = "El guante sabe cómo está tu mano, así no confunde un movimiento cualquiera con una frase.",
        tips = listOf(
            "Si bajas la mano, los dedos se ponen en pausa. Súbela para seguir.",
            "Si mueves la mano muy rápido, la app te avisa para cuidar los sensores.",
            "Con la mano cómoda, toca «Fijar posición inicial».",
        ),
        illustration = Illustration.POSTURE,
    ),
    TutorialStep(
        tag = "¡Listo!",
        accent = Indigo,
        title = "¡Ya puedes comunicarte!",
        body = "Practica unos minutos con alguien cerca. Con el tiempo los gestos salen solos.",
        tips = listOf(
            "En «Guía de gestos» tienes todas las frases.",
            "Toca el botón «?» de arriba para volver a ver esta guía.",
            "Sube el volumen del teléfono para que te escuchen bien.",
        ),
        illustration = Illustration.READY,
    ),
)

@Composable
private fun TutorialView(onFinish: () -> Unit, onBackFromFirst: () -> Unit) {
    val pager = rememberPagerState { tutorialSteps.size }
    val scope = rememberCoroutineScope()
    val page = pager.currentPage
    val last = page == tutorialSteps.lastIndex
    val accent by animateColorAsState(tutorialSteps[page].accent, tween(400), label = "accent")

    BackHandler {
        if (page > 0) scope.launch { pager.animateScrollToPage(page - 1) } else onBackFromFirst()
    }

    Column(
        Modifier
            .fillMaxSize()
            .safeDrawingPadding()
            .padding(vertical = 12.dp),
    ) {
        // Cabecera: paso actual y "Saltar".
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(horizontal = 20.dp),
        ) {
            Text(
                "PASO ${page + 1} DE ${tutorialSteps.size}",
                color = TextMuted,
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 1.5.sp,
            )
            Spacer(Modifier.weight(1f))
            if (!last) {
                Text(
                    "Saltar",
                    color = TextMuted,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier
                        .clip(CircleShape)
                        .clickable(onClick = onFinish)
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                )
            } else {
                Spacer(Modifier.height(36.dp))
            }
        }

        // Barra de progreso por segmentos.
        Row(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 8.dp),
        ) {
            tutorialSteps.indices.forEach { i ->
                val fill by animateFloatAsState(if (i <= page) 1f else 0f, tween(400), label = "seg$i")
                Box(
                    Modifier
                        .weight(1f)
                        .height(5.dp)
                        .clip(CircleShape)
                        .background(TextDim.copy(alpha = 0.35f)),
                ) {
                    Box(
                        Modifier
                            .fillMaxHeight()
                            .fillMaxWidth(fill)
                            .background(accent),
                    )
                }
            }
        }

        HorizontalPager(
            state = pager,
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
        ) { index ->
            TutorialPage(tutorialSteps[index], active = page == index)
        }

        // Navegación.
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp),
        ) {
            if (page > 0) {
                Text(
                    "← Atrás",
                    color = TextSoft,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier
                        .clip(CircleShape)
                        .clickable { scope.launch { pager.animateScrollToPage(page - 1) } }
                        .padding(horizontal = 14.dp, vertical = 14.dp),
                )
            }
            Spacer(Modifier.weight(1f))
            PrimaryButton(
                text = if (last) "Empezar a comunicar" else "Siguiente →",
                color = accent,
                onClick = {
                    if (last) onFinish() else scope.launch { pager.animateScrollToPage(page + 1) }
                },
            )
        }
    }
}

@Composable
private fun TutorialPage(step: TutorialStep, active: Boolean) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 8.dp),
    ) {
        // Escenario animado.
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .fillMaxWidth()
                .height(275.dp)
                .clip(RoundedCornerShape(24.dp))
                .background(
                    Brush.radialGradient(
                        listOf(step.accent.copy(alpha = 0.22f), CardBottom),
                        radius = 700f,
                    ),
                )
                .border(1.dp, step.accent.copy(alpha = 0.35f), RoundedCornerShape(24.dp)),
        ) {
            if (active) {
                when (step.illustration) {
                    Illustration.CONNECT -> ConnectScene()
                    Illustration.PHRASES -> PhrasesScene()
                    Illustration.YES_NO -> YesNoScene()
                    Illustration.EMERGENCY -> EmergencyScene()
                    Illustration.POSTURE -> PostureScene()
                    Illustration.READY -> ReadyScene()
                }
            }
        }

        Spacer(Modifier.height(20.dp))
        Text(
            step.tag.uppercase(),
            color = step.accent,
            fontSize = 12.sp,
            fontWeight = FontWeight.ExtraBold,
            letterSpacing = 1.5.sp,
            modifier = Modifier
                .clip(CircleShape)
                .background(step.accent.copy(alpha = 0.14f))
                .border(1.dp, step.accent.copy(alpha = 0.45f), CircleShape)
                .padding(horizontal = 12.dp, vertical = 4.dp),
        )
        Spacer(Modifier.height(12.dp))
        Text(
            step.title,
            color = TextPrimary,
            fontSize = 24.sp,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(8.dp))
        Text(
            step.body,
            color = TextMuted,
            fontSize = 15.sp,
            lineHeight = 22.sp,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(18.dp))

        Column(
            verticalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(18.dp))
                .background(Brush.verticalGradient(listOf(CardTop, CardBottom)))
                .border(1.dp, CardBorder, RoundedCornerShape(18.dp))
                .padding(16.dp),
        ) {
            step.tips.forEachIndexed { i, tip ->
                Row(verticalAlignment = Alignment.Top) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(24.dp)
                            .clip(CircleShape)
                            .background(step.accent.copy(alpha = 0.18f)),
                    ) {
                        Text("${i + 1}", color = step.accent, fontSize = 12.sp, fontWeight = FontWeight.ExtraBold)
                    }
                    Spacer(Modifier.width(12.dp))
                    Text(
                        tip,
                        color = TextSoft,
                        fontSize = 14.sp,
                        lineHeight = 20.sp,
                        modifier = Modifier.padding(top = 2.dp),
                    )
                }
            }
        }
    }
}

// ============================================================ Escenas animadas

/** Guante en miniatura: los cinco dedos de la app, de pulgar a meñique. */
@Composable
private fun MiniHand(bent: List<Boolean>, modifier: Modifier = Modifier) {
    Row(
        verticalAlignment = Alignment.Bottom,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        modifier = modifier
            .widthIn(max = 300.dp)
            .height(130.dp),
    ) {
        Finger.entries.forEachIndexed { i, finger ->
            Box(
                contentAlignment = Alignment.BottomCenter,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight(),
            ) {
                AnimatedFinger(finger, bent.getOrElse(i) { false })
            }
        }
    }
}

@Composable
private fun SpeechBubble(text: String, color: Color, modifier: Modifier = Modifier) {
    Text(
        text,
        color = Color.White,
        fontSize = 15.sp,
        fontWeight = FontWeight.Bold,
        textAlign = TextAlign.Center,
        modifier = modifier
            .clip(RoundedCornerShape(16.dp))
            .background(color.copy(alpha = 0.85f))
            .padding(horizontal = 16.dp, vertical = 8.dp),
    )
}

@Composable
private fun ConnectScene() {
    val waves = rememberInfiniteTransition(label = "wifi")
    val t by waves.animateFloat(
        0f, 1f,
        infiniteRepeatable(tween(2200, easing = LinearEasing)),
        label = "t",
    )
    // El punto "Conectado" aparece tras unas ondas.
    var connected by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        while (true) {
            connected = false
            delay(2200)
            connected = true
            delay(2600)
        }
    }

    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Box(contentAlignment = Alignment.Center, modifier = Modifier.size(150.dp)) {
            Canvas(Modifier.fillMaxSize()) {
                repeat(3) { i ->
                    val p = (t + i / 3f) % 1f
                    drawCircle(
                        Cyan.copy(alpha = (1f - p) * 0.6f),
                        radius = size.minDimension / 2f * (0.35f + 0.65f * p),
                        style = Stroke(width = 2.dp.toPx()),
                    )
                }
            }
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(64.dp)
                    .clip(CircleShape)
                    .background(Inset)
                    .border(1.5.dp, Cyan, CircleShape),
            ) {
                HandIcon(Cyan, Modifier.size(34.dp))
            }
        }
        Spacer(Modifier.height(6.dp))
        AnimatedContent(
            connected,
            transitionSpec = { fadeIn(tween(300)) togetherWith fadeOut(tween(300)) },
            label = "wifiState",
        ) { ok ->
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .clip(CircleShape)
                    .background(Inset)
                    .border(1.dp, (if (ok) Green else Cyan).copy(alpha = 0.5f), CircleShape)
                    .padding(horizontal = 14.dp, vertical = 6.dp),
            ) {
                Box(
                    Modifier
                        .size(8.dp)
                        .background(if (ok) Green else Amber, CircleShape),
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    if (ok) "Conectado" else "📶 SmartFinger_Hub",
                    color = TextSoft,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                )
            }
        }
    }
}

/** Muestra gestos reales del diccionario: se mantiene el gesto, se llena la barra y aparece la frase. */
@Composable
private fun PhrasesScene() {
    val demos = remember {
        listOf("0100", "0010", "0001", "0011").map { code ->
            // Código de 4 bits (I, M, A, Me) → dedos de pulgar a meñique.
            val bent = listOf(false) + code.map { it == '1' }
            bent to (GestureDictionary.phrases[code]?.text ?: "")
        }
    }
    var index by remember { mutableIntStateOf(0) }
    val hold = remember { Animatable(0f) }
    var showPhrase by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        while (true) {
            showPhrase = false
            hold.snapTo(0f)
            delay(350)
            hold.animateTo(1f, tween(1000, easing = LinearEasing))
            showPhrase = true
            delay(2000)
            index = (index + 1) % demos.size
        }
    }
    val (bent, phrase) = demos[index]
    val holding = hold.value > 0f && !showPhrase

    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.padding(16.dp)) {
        Box(Modifier.height(44.dp), contentAlignment = Alignment.Center) {
            androidx.compose.animation.AnimatedVisibility(visible = showPhrase, enter = fadeIn() + scaleIn(initialScale = 0.7f), exit = fadeOut()) {
                SpeechBubble("🔊 $phrase", Green.copy(alpha = 0.7f))
            }
            if (holding) {
                Text("Mantén el gesto…", color = TextMuted, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
            }
        }
        Spacer(Modifier.height(8.dp))
        MiniHand(bent = if (hold.value > 0f || showPhrase) bent else List(5) { false })
        Spacer(Modifier.height(10.dp))
        Box(
            Modifier
                .width(180.dp)
                .height(6.dp)
                .clip(CircleShape)
                .background(TextDim.copy(alpha = 0.35f)),
        ) {
            Box(
                Modifier
                    .fillMaxHeight()
                    .fillMaxWidth(hold.value)
                    .background(Green),
            )
        }
    }
}

/** Medidor del índice: un poco = Sí, del todo = No. */
@Composable
private fun YesNoScene() {
    val level = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        while (true) {
            level.animateTo(45f, tween(900, easing = FastOutSlowInEasing))
            delay(1600)
            level.animateTo(92f, tween(700, easing = FastOutSlowInEasing))
            delay(1600)
            level.animateTo(0f, tween(700))
            delay(700)
        }
    }
    val v = level.value
    val answer = when {
        v >= 65f -> "No"
        v >= 25f -> "Sí"
        else -> null
    }
    val indexColor = Finger.INDICE.palette.accent

    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.padding(16.dp)) {
        Box(Modifier.height(44.dp), contentAlignment = Alignment.Center) {
            AnimatedContent(
                answer,
                transitionSpec = { (fadeIn() + scaleIn(initialScale = 0.7f)) togetherWith fadeOut() },
                label = "answer",
            ) { a ->
                when (a) {
                    "Sí" -> SpeechBubble("👍 Sí, estoy de acuerdo", Green.copy(alpha = 0.7f))
                    "No" -> SpeechBubble("👎 No, no estoy de acuerdo", Red.copy(alpha = 0.7f))
                    else -> Text("Índice estirado", color = TextMuted, fontSize = 13.sp)
                }
            }
        }
        Spacer(Modifier.height(8.dp))
        MiniHand(bent = listOf(false, v >= 25f, false, false, false))
        Spacer(Modifier.height(12.dp))
        // Barra con las dos zonas marcadas.
        Box(
            Modifier
                .width(240.dp)
                .height(10.dp)
                .clip(CircleShape)
                .background(TextDim.copy(alpha = 0.35f)),
        ) {
            Box(
                Modifier
                    .fillMaxHeight()
                    .fillMaxWidth(v / 100f)
                    .background(Brush.horizontalGradient(listOf(indexColor, if (v >= 65f) Red else indexColor))),
            )
        }
        Row(Modifier.width(240.dp).padding(top = 4.dp)) {
            Text("estirado", color = TextDim, fontSize = 11.sp, modifier = Modifier.weight(0.25f))
            Text("un poco = Sí", color = TextMuted, fontSize = 11.sp, modifier = Modifier.weight(0.4f))
            Text("todo = No", color = TextMuted, fontSize = 11.sp, textAlign = TextAlign.End, modifier = Modifier.weight(0.35f))
        }
    }
}

@Composable
private fun EmergencyScene() {
    var alarm by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        while (true) {
            alarm = false
            delay(1300)
            alarm = true
            delay(2600)
        }
    }
    val pulse = rememberInfiniteTransition(label = "alarm")
    val p by pulse.animateFloat(
        0f, 1f,
        infiniteRepeatable(tween(700), RepeatMode.Reverse),
        label = "p",
    )

    Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) {
        if (alarm) {
            Canvas(Modifier.fillMaxSize()) {
                drawRect(Red.copy(alpha = 0.10f + 0.18f * p))
                drawCircle(
                    Brush.radialGradient(listOf(Red.copy(alpha = 0.5f), Color.Transparent)),
                    radius = size.minDimension * (0.45f + 0.1f * p),
                )
            }
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.padding(16.dp)) {
            Box(Modifier.height(44.dp), contentAlignment = Alignment.Center) {
                if (alarm) {
                    SpeechBubble(
                        "🚨 ¡Necesito ayuda urgente!",
                        Red,
                        Modifier.scale(1f + 0.05f * p),
                    )
                } else {
                    Text("Pulgar estirado: todo tranquilo", color = TextMuted, fontSize = 13.sp)
                }
            }
            Spacer(Modifier.height(8.dp))
            MiniHand(bent = listOf(alarm, false, false, false, false))
        }
    }
}

@Composable
private fun PostureScene() {
    val tilt = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        while (true) {
            delay(1200)
            tilt.animateTo(70f, tween(1100, easing = FastOutSlowInEasing))
            delay(1500)
            tilt.animateTo(0f, tween(1100, easing = FastOutSlowInEasing))
        }
    }
    val locked = tilt.value > 50f

    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.padding(16.dp)) {
        Box(contentAlignment = Alignment.Center, modifier = Modifier.size(140.dp)) {
            // Arco de 0° a 90° con la zona de pausa en rojo.
            Canvas(Modifier.fillMaxSize()) {
                val stroke = Stroke(width = 6.dp.toPx())
                drawArc(Green.copy(alpha = 0.5f), -90f, 50f, false, style = stroke)
                drawArc(Red.copy(alpha = 0.5f), -40f, 40f, false, style = stroke)
            }
            HandIcon(
                if (locked) TextMuted else Amber,
                Modifier
                    .size(70.dp)
                    .graphicsLayer { rotationZ = tilt.value },
            )
        }
        Spacer(Modifier.height(10.dp))
        val chipColor = if (locked) TextDim else Green
        Text(
            if (locked) "🔒 Mano abajo: dedos en pausa" else "✅ Mano arriba: lista para hablar",
            color = TextPrimary,
            fontSize = 13.sp,
            fontWeight = FontWeight.Bold,
            modifier = Modifier
                .clip(CircleShape)
                .background(chipColor.copy(alpha = 0.22f))
                .border(1.dp, chipColor.copy(alpha = 0.6f), CircleShape)
                .padding(horizontal = 14.dp, vertical = 6.dp),
        )
    }
}

@Composable
private fun ReadyScene() {
    val pulse = rememberInfiniteTransition(label = "ready")
    val s by pulse.animateFloat(
        0.95f, 1.08f,
        infiniteRepeatable(tween(900, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "s",
    )
    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.padding(16.dp)) {
        Text("✨", fontSize = 34.sp, modifier = Modifier.scale(s))
        Spacer(Modifier.height(6.dp))
        WavingHand()
    }
}

// ============================================================ Botón principal

@Composable
private fun PrimaryButton(text: String, onClick: () -> Unit, modifier: Modifier = Modifier, color: Color = Cyan) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .clip(CircleShape)
            .background(Brush.horizontalGradient(listOf(color, color.copy(alpha = 0.75f))))
            .clickable(onClick = onClick)
            .padding(horizontal = 26.dp, vertical = 15.dp),
    ) {
        Text(text, color = Color(0xFF06121F), fontSize = 16.sp, fontWeight = FontWeight.ExtraBold)
    }
}
