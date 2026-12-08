package com.example.smartfinger.ui.components

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.smartfinger.domain.Finger
import kotlin.math.min

/** Colores por dedo (mismas variables CSS --accent / --card-* de la web). */
data class FingerPalette(
    val accent: Color,
    val border: Color,
    val bgTop: Color,
    val glow: Color,
    val stroke: Color,
    val skinMid: Color,
)

val Finger.palette: FingerPalette
    get() = when (this) {
        Finger.PULGAR -> FingerPalette(
            Color(0xFFF87171), Color(0x8CF87171), Color(0x6B7F1D1D), Color(0x47EF4444), Color(0xFFFCA5A5), Color(0xFFD89774),
        )
        Finger.INDICE -> FingerPalette(
            Color(0xFF38BDF8), Color(0x8C38BDF8), Color(0x610C4A6E), Color(0x4038BDF8), Color(0xFF7DD3FC), Color(0xFFCFA086),
        )
        Finger.MEDIO -> FingerPalette(
            Color(0xFF4ADE80), Color(0x8C4ADE80), Color(0x6114532D), Color(0x404ADE80), Color(0xFF86EFAC), Color(0xFFC9A185),
        )
        Finger.ANULAR -> FingerPalette(
            Color(0xFFFACC15), Color(0x8CFACC15), Color(0x61713F12), Color(0x40FACC15), Color(0xFFFDE047), Color(0xFFD4A37F),
        )
        Finger.MENIQUE -> FingerPalette(
            Color(0xFFC084FC), Color(0x8CC084FC), Color(0x61581C87), Color(0x40C084FC), Color(0xFFD8B4FE), Color(0xFFCFA08C),
        )
    }

/** Dibujo vectorial del dedo: mismos paths SVG que la página del ESP32. */
private class FingerShape(
    val viewW: Float,
    val viewH: Float,
    body: String,
    nail: String,
    creases: List<String>,
    val height: Dp,
    val gradStart: Offset,
    val gradEnd: Offset,
    val bentRotationX: Float = 48f,
    val bentRotationZ: Float = 0f,
    val bentScaleY: Float = 0.56f,
    val bentShift: Dp = 6.dp,
) {
    val body: Path = parse(body)
    val nail: Path = parse(nail)
    val creases: List<Path> = creases.map(::parse)

    private companion object {
        fun parse(d: String): Path = PathParser().parsePathString(d).toPath()
    }
}

private val LONG_GRADIENT = Offset(0.15f, 0f) to Offset(0.85f, 1f)
private const val STANDARD_BODY =
    "M 21,168 C 20,130 21,92 23,56 C 24,30 28,14 40,14 C 52,14 56,30 57,56 C 59,92 60,130 59,168 Z"
private const val STANDARD_NAIL = "M 30,26 C 30,18 50,18 50,26 L 49,38 C 49,41 31,41 31,38 Z"
private val STANDARD_CREASES = listOf("M 28,64 Q 40,61 52,64", "M 26,110 Q 40,106 54,110")

private val shapes: Map<Finger, FingerShape> = mapOf(
    Finger.PULGAR to FingerShape(
        90f, 130f,
        "M 38,128 C 34,102 24,78 16,56 C 10,40 16,24 29,22 C 41,20 51,32 58,48 C 67,70 76,98 80,128 Z",
        "M 19,43 C 16,33 21,25 28,25 C 33,25 36,31 37,39 C 32,43 24,45 19,43 Z",
        listOf("M 28,68 Q 41,63 53,66"),
        height = 92.dp, gradStart = Offset(0f, 0f), gradEnd = Offset(1f, 0.8f),
        bentRotationX = 44f, bentRotationZ = -12f, bentScaleY = 0.58f, bentShift = 5.dp,
    ),
    Finger.INDICE to FingerShape(
        80f, 170f, STANDARD_BODY, STANDARD_NAIL, STANDARD_CREASES,
        height = 108.dp, gradStart = LONG_GRADIENT.first, gradEnd = LONG_GRADIENT.second,
    ),
    Finger.MEDIO to FingerShape(
        80f, 185f,
        "M 20,183 C 19,140 20,98 22,58 C 23,30 27,12 40,12 C 53,12 57,30 58,58 C 60,98 61,140 60,183 Z",
        "M 30,24 C 30,16 50,16 50,24 L 49,37 C 49,40 31,40 31,37 Z",
        listOf("M 28,68 Q 40,65 52,68", "M 26,118 Q 40,114 54,118"),
        height = 120.dp, gradStart = LONG_GRADIENT.first, gradEnd = LONG_GRADIENT.second,
    ),
    Finger.ANULAR to FingerShape(
        80f, 170f, STANDARD_BODY, STANDARD_NAIL, STANDARD_CREASES,
        height = 110.dp, gradStart = LONG_GRADIENT.first, gradEnd = LONG_GRADIENT.second,
    ),
    Finger.MENIQUE to FingerShape(
        80f, 145f,
        "M 23,143 C 22,112 23,80 25,50 C 26,28 29,14 40,14 C 51,14 54,28 55,50 C 57,80 58,112 57,143 Z",
        "M 31,25 C 31,18 49,18 49,25 L 48,35 C 48,38 32,38 32,35 Z",
        listOf("M 29,56 Q 40,53 51,56", "M 28,94 Q 40,91 52,94"),
        height = 88.dp, gradStart = LONG_GRADIENT.first, gradEnd = LONG_GRADIENT.second,
    ),
)

private val SkinLight = Color(0xFFF5C9AC)
private val NailColor = Color(0xC7FFE8D9)
private val CreaseColor = Color(0x808C5840)

/**
 * Dedo humano dibujado con Canvas. Al flexionarse se inclina hacia atrás
 * (rotationX + scaleY) con un rebote tipo `cubic-bezier(0.34, 1.45, 0.64, 1)`.
 */
@Composable
fun AnimatedFinger(finger: Finger, bent: Boolean, modifier: Modifier = Modifier) {
    val shape = shapes.getValue(finger)
    val pal = finger.palette
    val progress by animateFloatAsState(
        targetValue = if (bent) 1f else 0f,
        animationSpec = spring(dampingRatio = 0.55f, stiffness = Spring.StiffnessMediumLow),
        label = "bend-${finger.name}",
    )

    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(shape.height)
            .graphicsLayer {
                transformOrigin = TransformOrigin(0.5f, 1f)
                cameraDistance = 14f * density
                rotationX = shape.bentRotationX * progress
                rotationZ = shape.bentRotationZ * progress
                scaleY = 1f - (1f - shape.bentScaleY) * progress
                translationY = shape.bentShift.toPx() * progress
            },
    ) {
        val scale = min(size.width / shape.viewW, size.height / shape.viewH)
        val dx = (size.width - shape.viewW * scale) / 2f
        val dy = size.height - shape.viewH * scale

        // Halo de color cuando el dedo está flexionado.
        if (progress > 0.01f) {
            drawCircle(
                brush = Brush.radialGradient(
                    listOf(pal.accent.copy(alpha = 0.45f * progress.coerceIn(0f, 1f)), Color.Transparent),
                    center = Offset(size.width / 2f, size.height * 0.55f),
                    radius = size.width * 0.75f,
                ),
                radius = size.width * 0.75f,
                center = Offset(size.width / 2f, size.height * 0.55f),
            )
        }

        translate(dx, dy) {
            withTransform({ scale(scale, scale, pivot = Offset.Zero) }) {
                val skin = Brush.linearGradient(
                    0f to SkinLight,
                    0.55f to pal.skinMid,
                    1f to pal.accent.copy(alpha = 0.72f),
                    start = Offset(shape.viewW * shape.gradStart.x, shape.viewH * shape.gradStart.y),
                    end = Offset(shape.viewW * shape.gradEnd.x, shape.viewH * shape.gradEnd.y),
                )
                drawPath(shape.body, brush = skin)
                drawPath(shape.body, color = pal.stroke, style = Stroke(width = 1.6f))
                drawPath(shape.nail, color = NailColor)
                shape.creases.forEach {
                    drawPath(it, color = CreaseColor, style = Stroke(width = 1.4f, cap = StrokeCap.Round))
                }
            }
        }
    }
}

/** Icono de mano de la barra superior (path SVG de la web). */
private val handIcon: Path = PathParser().parsePathString(
    "M9 15V7.5C9 6.67 9.67 6 10.5 6C11.33 6 12 6.67 12 7.5V14M12 13V5.5C12 4.67 12.67 4 13.5 4C14.33 4 15 4.67 15 5.5V13" +
        "M15 13V6.5C15 5.67 15.67 5 16.5 5C17.33 5 18 5.67 18 6.5V14M18 14V9.5C18 8.67 18.67 8 19.5 8C20.33 8 21 8.67 21 9.5" +
        "V18.5C21 23.19 17.19 27 12.5 27H11.5C7.91 27 5 24.09 5 20.5V16.5C5 15.67 5.67 15 6.5 15C7.33 15 8 15.67 8 16.5V18",
).toPath()

/** Logo de SmartFinger (puño robótico) recortado en círculo. */
@Composable
fun SmartFingerLogo(modifier: Modifier = Modifier) {
    androidx.compose.foundation.Image(
        painter = androidx.compose.ui.res.painterResource(com.example.smartfinger.R.drawable.logo_smartfinger),
        contentDescription = "Logo de SmartFinger",
        contentScale = androidx.compose.ui.layout.ContentScale.Crop,
        modifier = modifier.clip(androidx.compose.foundation.shape.CircleShape),
    )
}

@Composable
fun HandIcon(color: Color, modifier: Modifier = Modifier) {
    Canvas(modifier) {
        val s = min(size.width, size.height) / 32f
        withTransform({ scale(s, s, pivot = Offset.Zero) }) {
            drawPath(handIcon, color = color, style = Stroke(width = 2f, cap = StrokeCap.Round))
        }
    }
}
