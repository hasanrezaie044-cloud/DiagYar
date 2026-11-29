package com.diagyar.app.ui

import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.*
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.diagyar.app.core.ValueSafety
import kotlin.math.cos
import kotlin.math.sin

/** Original DiagYar semicircular cockpit gauge. All inputs sanitized via ValueSafety. */
@Composable
fun CockpitGauge(
    title: String, value: Double?, unit: String, min: Double, max: Double,
    accent: Color, modifier: Modifier = Modifier, redlineFrom: Double? = null
) {
    val hasValue = value != null && value.isFinite()
    val target = if (hasValue) ValueSafety.fraction(value!!, min, max) else 0f
    val frac by animateFloatAsState(target, tween(450), label = "gauge")
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        Box(Modifier.fillMaxWidth().aspectRatio(1.9f), contentAlignment = Alignment.BottomCenter) {
            Canvas(Modifier.fillMaxSize()) {
                val stroke = size.minDimension * 0.085f
                val inset = stroke / 2 + 6f
                val arcSize = Size(size.width - inset * 2, (size.height - inset) * 2)
                val topLeft = Offset(inset, inset)
                // Approved light-blue track
                drawArc(color = Color(0xFFDCEBFF), startAngle = 180f, sweepAngle = 180f,
                    useCenter = false, topLeft = topLeft, size = arcSize, style = Stroke(stroke, cap = StrokeCap.Round))
                // Ticks
                val cx = size.width / 2f; val cy = size.height
                val rOut = size.minDimension * 0.86f
                for (i in 0..10) {
                    val a = Math.toRadians((180 + 18.0 * i))
                    val inner = if (i % 5 == 0) 0.80f else 0.86f
                    drawLine(color = Navy.copy(alpha = 0.35f),
                        start = Offset(cx + (cos(a) * rOut * inner).toFloat(), cy + (sin(a) * rOut * inner).toFloat()),
                        end = Offset(cx + (cos(a) * rOut).toFloat(), cy + (sin(a) * rOut).toFloat()),
                        strokeWidth = if (i % 5 == 0) 3.5f else 2f, cap = StrokeCap.Round)
                }
                if (redlineFrom != null) {
                    val rf = ValueSafety.fraction(redlineFrom, min, max)
                    val ra = Math.toRadians((180 + 180f * rf).toDouble())
                    drawLine(color = StatusBad, start = Offset(cx + (cos(ra) * rOut * 0.78).toFloat(), cy + (sin(ra) * rOut * 0.78).toFloat()),
                        end = Offset(cx + (cos(ra) * rOut).toFloat(), cy + (sin(ra) * rOut).toFloat()), strokeWidth = 5f, cap = StrokeCap.Round)
                }
                // Value arc
                if (frac > 0.001f) drawArc(color = ElectricBlue, startAngle = 180f, sweepAngle = 180f * frac,
                    useCenter = false, topLeft = topLeft, size = arcSize, style = Stroke(stroke, cap = StrokeCap.Round))
                // Navy needle only when a real value exists
                if (hasValue) {
                    val angle = Math.toRadians((180 + 180f * frac).toDouble())
                    val len = size.minDimension * 0.66f
                    drawLine(color = Navy, start = Offset(cx, cy),
                        end = Offset(cx + (cos(angle) * len).toFloat(), cy + (sin(angle) * len).toFloat()),
                        strokeWidth = 5f, cap = StrokeCap.Round)
                    drawCircle(color = Navy, radius = 7f, center = Offset(cx, cy))
                }
            }
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(if (hasValue) faNum(value!!, if (unit == "V") 1 else 0) else "—",
                    style = MaterialTheme.typography.headlineLarge, fontWeight = FontWeight.ExtraBold, color = Navy)
                Text(unit, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        Text(title, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = 4.dp))
        if (!hasValue) Text("در انتظار داده", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

/** Safe sparkline: non-finite samples are dropped before any coordinate is computed. */
@Composable
fun TrendChart(values: List<Double>, color: Color, modifier: Modifier = Modifier) {
    val clean = values.filter { it.isFinite() }
    // Pulsing glow for the live head dot (cheap, single infinite transition)
    val pulse = androidx.compose.animation.core.rememberInfiniteTransition(label = "chartPulse")
    val glow by pulse.animateFloat(7f, 13f,
        androidx.compose.animation.core.infiniteRepeatable(
            androidx.compose.animation.core.tween(900),
            androidx.compose.animation.core.RepeatMode.Reverse), label = "glow")
    Canvas(modifier) {
        val pad = 10f
        val w = size.width - pad * 2; val h = size.height - pad * 2
        // Faint horizontal grid (approved dynamic chart) - always drawn
        for (i in 1..3) {
            val y = pad + h * i / 4f
            drawLine(Navy.copy(alpha = 0.07f), Offset(pad, y), Offset(pad + w, y), strokeWidth = 1.5f)
        }
        if (clean.size < 2) {
            // Standby state: flat baseline + pulsing dot, no fabricated data
            val cy = pad + h / 2f
            drawLine(color.copy(alpha = 0.45f), Offset(pad, cy), Offset(pad + w, cy), strokeWidth = 2.5f, cap = StrokeCap.Round)
            val c = Offset(size.width / 2f, cy)
            drawCircle(color.copy(alpha = 0.20f), glow, c)
            drawCircle(Color.White, 6.5f, c)
            drawCircle(color, 4.5f, c)
            return@Canvas
        }
        val min = clean.min(); val max = clean.max(); val range = (max - min).takeIf { it > 0 } ?: 1.0
        fun point(i: Int, v: Double) = Offset(pad + w * i / (clean.size - 1), pad + h * (1 - (v - min) / range).toFloat())
        // Smooth path through midpoints (quadratic smoothing, no pencil look)
        val line = androidx.compose.ui.graphics.Path()
        line.moveTo(point(0, clean[0]).x, point(0, clean[0]).y)
        for (i in 1 until clean.size) {
            val prev = point(i - 1, clean[i - 1]); val cur = point(i, clean[i])
            val mid = Offset((prev.x + cur.x) / 2f, (prev.y + cur.y) / 2f)
            line.quadraticBezierTo(prev.x, prev.y, mid.x, mid.y)
        }
        val last = point(clean.lastIndex, clean.last())
        line.lineTo(last.x, last.y)
        // Gradient area fill under the wave
        val fill = androidx.compose.ui.graphics.Path()
        fill.addPath(line)
        fill.lineTo(last.x, size.height - pad); fill.lineTo(pad, size.height - pad); fill.close()
        drawPath(fill, Brush.verticalGradient(listOf(color.copy(alpha = 0.32f), color.copy(alpha = 0.02f))))
        // Wave stroke
        drawPath(line, color, style = Stroke(3.2f, cap = StrokeCap.Round, join = androidx.compose.ui.graphics.StrokeJoin.Round))
        // Glowing live head
        drawCircle(color.copy(alpha = 0.20f), glow, last)
        drawCircle(Color.White, 6.5f, last)
        drawCircle(color, 4.5f, last)
    }
}
