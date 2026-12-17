package ca.yashjani.ember.core.designsystem.component

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import ca.yashjani.ember.core.designsystem.theme.EmberTheme
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

/**
 * The hero timer ring. Fills clockwise from 12 o'clock with a gradient sweep.
 *
 * @param progress 0f..1f (values above 1 are drawn full).
 * @param pulseKey change this to play a one-off glow pulse (used when a new stage is reached).
 * @param description TalkBack description, e.g. "14 hours 20 minutes of 16, Stage 4".
 */
@Composable
fun ProgressRing(
    progress: Float,
    description: String,
    modifier: Modifier = Modifier,
    strokeWidth: Dp = 22.dp,
    gradient: List<Color> = EmberTheme.colors.ringGradient,
    trackColor: Color = EmberTheme.colors.ringTrack,
    pulseKey: Any? = null,
    content: @Composable BoxScope.() -> Unit = {}
) {
    val reduceMotion = EmberTheme.reduceMotion
    val clamped = progress.coerceIn(0f, 1f)
    val animated by animateFloatAsState(
        targetValue = clamped,
        animationSpec = if (reduceMotion) tween(0) else spring(stiffness = Spring.StiffnessVeryLow),
        label = "ring"
    )
    val glow = remember { Animatable(0f) }
    LaunchedEffect(pulseKey) {
        if (pulseKey != null && !reduceMotion) {
            glow.snapTo(0f)
            glow.animateTo(1f, tween(450))
            glow.animateTo(0f, tween(900))
        }
    }

    Box(
        modifier =
            modifier
                .aspectRatio(1f)
                .semantics {
                    contentDescription = description
                    progressBarRangeInfo = ProgressBarRangeInfo(clamped, 0f..1f)
                }.drawBehind {
                    val stroke = strokeWidth.toPx()
                    val diameter = min(size.width, size.height) - stroke * 1.6f
                    val topLeft = Offset((size.width - diameter) / 2, (size.height - diameter) / 2)
                    val arcSize = Size(diameter, diameter)
                    drawArc(trackColor, 0f, 360f, false, topLeft, arcSize, style = Stroke(stroke))

                    val sweep = 360f * animated
                    if (sweep <= 0f) return@drawBehind
                    // Rotate so the sweep gradient (and the arc) start at 12 o'clock.
                    rotate(-90f) {
                        val brush = Brush.sweepGradient(gradient + gradient.first(), center)
                        val glowAlpha = 0.18f + 0.35f * glow.value
                        drawArc(
                            brush = brush,
                            startAngle = 0f,
                            sweepAngle = sweep,
                            useCenter = false,
                            topLeft = topLeft,
                            size = arcSize,
                            alpha = glowAlpha,
                            style = Stroke(stroke * (1.6f + 0.5f * glow.value), cap = StrokeCap.Round)
                        )
                        drawArc(
                            brush = brush,
                            startAngle = 0f,
                            sweepAngle = sweep,
                            useCenter = false,
                            topLeft = topLeft,
                            size = arcSize,
                            style = Stroke(stroke, cap = StrokeCap.Round)
                        )
                    }
                    // Bright head dot at the leading edge.
                    val radius = diameter / 2
                    val angle = Math.toRadians((sweep - 90f).toDouble())
                    val head =
                        Offset(center.x + radius * cos(angle).toFloat(), center.y + radius * sin(angle).toFloat())
                    drawCircle(Color.White, radius = stroke * 0.32f, center = head)
                },
        contentAlignment = Alignment.Center,
        content = content
    )
}
