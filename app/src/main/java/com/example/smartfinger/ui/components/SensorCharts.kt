package com.example.smartfinger.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.smartfinger.domain.Finger
import com.example.smartfinger.domain.SensorHistory
import com.example.smartfinger.ui.theme.Amber
import com.example.smartfinger.ui.theme.Cyan
import com.example.smartfinger.ui.theme.CyanBadge
import com.example.smartfinger.ui.theme.Red
import com.example.smartfinger.ui.theme.TextMuted
import com.example.smartfinger.ui.theme.TextPrimary
import kotlin.math.roundToInt

// ============================================================ Gráficas en vivo
// Equivale al panel "Comportamiento de los Sensores en Vivo" de la página web.

private data class ChartSeries(val data: List<Float>, val color: Color, val width: Dp = 2.2.dp)
private data class ChartReference(val value: Float, val color: Color)

@Composable
fun SensorChartsCard(sensors: SensorHistory) {
    GlassCard {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
            Box(Modifier.weight(1f)) { SectionTitle("Sensores en vivo") }
            StatusBadge("TIEMPO REAL", CyanBadge, Color(0xFF082F49))
        }
        Spacer(Modifier.height(14.dp))

        Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
            ChartPanel(
                title = "Flexión del dedo índice (0 % – 100 %)",
                readout = sensors.flexReadout,
                maxValue = 100f,
                gridRows = 4,
                series = listOf(ChartSeries(sensors.indice, Finger.INDICE.palette.accent, 2.5.dp)),
                references = listOf(
                    ChartReference(25f, Amber.copy(alpha = 0.55f)),
                    ChartReference(65f, Red.copy(alpha = 0.55f)),
                ),
                legend = listOf(
                    Finger.INDICE.palette.accent to "Dedo índice",
                    Amber to "Umbral medio (25 %)",
                    Red to "Umbral alto (65 %)",
                ),
                // Lectura ADC cruda: sirve para revisar el flex si no responde.
                note = sensors.last.flexCrudo?.let { "Lectura cruda del flex: $it" },
            )

            ChartPanel(
                title = "Inclinación de dedos (pulgar, medio, anular, meñique)",
                readout = sensors.tiltReadout,
                maxValue = 100f,
                gridRows = 2,
                series = listOf(
                    ChartSeries(sensors.pulgar, Finger.PULGAR.palette.accent),
                    ChartSeries(sensors.medio, Finger.MEDIO.palette.accent),
                    ChartSeries(sensors.anular, Finger.ANULAR.palette.accent),
                    ChartSeries(sensors.menique, Finger.MENIQUE.palette.accent),
                ),
                legend = listOf(Finger.PULGAR, Finger.MEDIO, Finger.ANULAR, Finger.MENIQUE)
                    .map { it.palette.accent to it.label },
            )

            ChartPanel(
                title = "Inclinación general de la mano (0° – 90°)",
                readout = "${sensors.last.angulo.roundToInt()}°",
                maxValue = 90f,
                gridRows = 3,
                series = listOf(ChartSeries(sensors.angulo, CyanBadge, 2.5.dp)),
                references = listOf(ChartReference(50f, Red.copy(alpha = 0.65f))),
                legend = listOf(CyanBadge to "Desviación de la mano", Red to "Límite de bloqueo (50°)"),
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ChartPanel(
    title: String,
    readout: String,
    maxValue: Float,
    gridRows: Int,
    series: List<ChartSeries>,
    legend: List<Pair<Color, String>>,
    references: List<ChartReference> = emptyList(),
    note: String? = null,
) {
    val shape = RoundedCornerShape(14.dp)
    Column(
        Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(Color(0xE00A0E17))
            .border(1.dp, Cyan.copy(alpha = 0.18f), shape)
            .padding(14.dp),
    ) {
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.Start),
            verticalArrangement = Arrangement.spacedBy(6.dp),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Text(
                title,
                color = TextPrimary,
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.align(Alignment.CenterVertically),
            )
            Text(
                readout,
                color = Cyan,
                fontSize = 12.sp,
                fontWeight = FontWeight.ExtraBold,
                modifier = Modifier
                    .clip(CircleShape)
                    .background(Cyan.copy(alpha = 0.12f))
                    .border(1.dp, Cyan.copy(alpha = 0.35f), CircleShape)
                    .padding(horizontal = 10.dp, vertical = 2.dp),
            )
        }
        Spacer(Modifier.height(8.dp))

        SensorChart(series, maxValue, gridRows, references)

        Spacer(Modifier.height(8.dp))
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            legend.forEach { (color, label) ->
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        Modifier
                            .size(8.dp)
                            .clip(CircleShape)
                            .background(color),
                    )
                    Spacer(Modifier.width(5.dp))
                    Text(label, color = TextMuted, fontSize = 11.sp)
                }
            }
        }
        if (note != null) {
            Text(note, color = TextMuted, fontSize = 11.sp, modifier = Modifier.padding(top = 4.dp))
        }
    }
}

@Composable
private fun SensorChart(
    series: List<ChartSeries>,
    maxValue: Float,
    gridRows: Int,
    references: List<ChartReference>,
) {
    val shape = RoundedCornerShape(10.dp)
    Canvas(
        Modifier
            .fillMaxWidth()
            .height(115.dp)
            .clip(shape)
            .background(Color(0xFF070B12))
            .border(1.dp, TextMuted.copy(alpha = 0.14f), shape),
    ) {
        val w = size.width
        val h = size.height

        // Rejilla horizontal.
        val gridColor = TextMuted.copy(alpha = 0.14f)
        for (i in 1 until gridRows) {
            val y = h / gridRows * i
            drawLine(gridColor, Offset(0f, y), Offset(w, y), strokeWidth = 1.dp.toPx())
        }

        // Umbrales en línea discontinua.
        val dash = PathEffect.dashPathEffect(floatArrayOf(5.dp.toPx(), 5.dp.toPx()))
        references.forEach { ref ->
            val y = h - (ref.value.coerceIn(0f, maxValue) / maxValue) * h
            drawLine(ref.color, Offset(0f, y), Offset(w, y), strokeWidth = 1.2.dp.toPx(), pathEffect = dash)
        }

        // Series: margen de 4 dp arriba y abajo para que la línea no se corte.
        val pad = 4.dp.toPx()
        series.forEach { s ->
            if (s.data.size < 2) return@forEach
            val stepX = w / (s.data.size - 1)
            val path = Path()
            s.data.forEachIndexed { i, v ->
                val norm = v.coerceIn(0f, maxValue) / maxValue
                val x = i * stepX
                val y = h - norm * (h - 2 * pad) - pad
                if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
            }
            drawPath(
                path,
                s.color,
                style = Stroke(width = s.width.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round),
            )
        }
    }
}
