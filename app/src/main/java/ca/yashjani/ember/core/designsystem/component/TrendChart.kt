package ca.yashjani.ember.core.designsystem.component

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import ca.yashjani.ember.core.designsystem.theme.EmberTheme
import java.time.Duration
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

data class ChartSeries(val points: List<Pair<Instant, Double>>, val color: Color)

/**
 * Line chart over time with fasting periods drawn as soft shaded bands behind the line (plan §16),
 * so patterns between fasting and readings are visible. Purely descriptive: no thresholds, zones or
 * judgements are drawn.
 */
@Composable
fun TrendChart(
    series: List<ChartSeries>,
    bands: List<Pair<Instant, Instant>>,
    from: Instant,
    to: Instant,
    zone: ZoneId,
    description: String,
    formatValue: (Double) -> String,
    modifier: Modifier = Modifier,
    height: Dp = 220.dp
) {
    val measurer = rememberTextMeasurer()
    val labelStyle = MaterialTheme.typography.labelSmall.copy(color = MaterialTheme.colorScheme.onSurfaceVariant)
    val grid = MaterialTheme.colorScheme.outlineVariant
    val bandColor = EmberTheme.colors.fastingBand
    val surface = MaterialTheme.colorScheme.surfaceContainerLow
    val dateFormat = DateTimeFormatter.ofPattern("MMM d")

    Canvas(modifier.fillMaxWidth().height(height).semantics { contentDescription = description }) {
        val left = 48.dp.toPx()
        val bottom = 22.dp.toPx()
        val top = 8.dp.toPx()
        val right = 8.dp.toPx()
        val w = size.width - left - right
        val h = size.height - top - bottom
        val span = Duration.between(from, to).toMillis().coerceAtLeast(1).toFloat()
        fun x(t: Instant) = left + w * (Duration.between(from, t).toMillis() / span).coerceIn(0f, 1f)

        val values = series.flatMap { s -> s.points.map { it.second } }
        if (values.isEmpty()) return@Canvas
        var lo = values.min()
        var hi = values.max()
        if (hi - lo < 1e-6) {
            lo -= 1
            hi += 1
        }
        val pad = (hi - lo) * 0.12
        lo -= pad
        hi += pad
        fun y(v: Double) = top + h * (1f - ((v - lo) / (hi - lo)).toFloat())

        // Fasting bands first, behind everything.
        bands.forEach { (s, e) ->
            if (e.isAfter(from) && s.isBefore(to)) {
                val x1 = x(maxOf(s, from))
                val x2 = x(minOf(e, to))
                drawRect(bandColor, Offset(x1, top), Size((x2 - x1).coerceAtLeast(1f), h))
            }
        }
        // Three horizontal guides with labels.
        repeat(3) { i ->
            val v = lo + (hi - lo) * (i + 0.5) / 3
            val yy = y(v)
            drawLine(
                grid,
                Offset(left, yy),
                Offset(left + w, yy),
                1.dp.toPx(),
                pathEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 8f))
            )
            val text = measurer.measure(formatValue(v), labelStyle)
            drawText(text, topLeft = Offset(left - text.size.width - 6.dp.toPx(), yy - text.size.height / 2))
        }
        // Series lines + dots.
        series.forEach { s ->
            val pts = s.points.filter { !it.first.isBefore(from) && !it.first.isAfter(to) }.sortedBy { it.first }
            if (pts.size > 1) {
                val path = Path()
                pts.forEachIndexed { i, (t, v) -> if (i == 0) path.moveTo(x(t), y(v)) else path.lineTo(x(t), y(v)) }
                drawPath(path, s.color, style = Stroke(3.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
            }
            pts.forEach { (t, v) ->
                drawCircle(surface, 5.dp.toPx(), Offset(x(t), y(v)))
                drawCircle(s.color, 3.5.dp.toPx(), Offset(x(t), y(v)))
            }
        }
        // Date labels at both ends.
        val start = measurer.measure(dateFormat.format(from.atZone(zone)), labelStyle)
        val end = measurer.measure(dateFormat.format(to.atZone(zone)), labelStyle)
        drawText(start, topLeft = Offset(left, size.height - start.size.height))
        drawText(end, topLeft = Offset(left + w - end.size.width, size.height - end.size.height))
    }
}
