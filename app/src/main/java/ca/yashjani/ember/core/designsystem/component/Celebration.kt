package ca.yashjani.ember.core.designsystem.component

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import ca.yashjani.ember.core.designsystem.theme.EmberPalette
import ca.yashjani.ember.core.designsystem.theme.EmberTheme
import ca.yashjani.ember.core.designsystem.theme.Spacing
import kotlin.random.Random

private data class Particle(
    val x: Float,
    val delay: Float,
    val speed: Float,
    val drift: Float,
    val spin: Float,
    val size: Float,
    val color: Color
)

/** Lightweight confetti burst drawn on a Canvas (no animation files needed). Skipped when animations are off. */
@Composable
fun Confetti(key: Any, modifier: Modifier = Modifier) {
    if (EmberTheme.reduceMotion) return
    val palette =
        listOf(EmberPalette.Ember, EmberPalette.Sunshine, EmberPalette.Coral, EmberPalette.Mint, Color(0xFFB794F6))
    val particles =
        remember(key) {
            val random = Random(key.hashCode())
            List(90) {
                Particle(
                    x = random.nextFloat(),
                    delay = random.nextFloat() * 0.35f,
                    speed = 0.7f + random.nextFloat() * 0.6f,
                    drift = (random.nextFloat() - 0.5f) * 0.25f,
                    spin = random.nextFloat() * 720f,
                    size = 6f + random.nextFloat() * 8f,
                    color = palette[random.nextInt(palette.size)]
                )
            }
        }
    val time = remember(key) { Animatable(0f) }
    LaunchedEffect(key) { time.animateTo(1f, tween(2600, easing = LinearEasing)) }
    Canvas(modifier.fillMaxSize()) {
        val t = time.value
        particles.forEach { p ->
            val local = ((t - p.delay) / (1f - p.delay)).coerceIn(0f, 1f)
            if (local <= 0f || local >= 1f) return@forEach
            val y = -40f + (size.height + 80f) * local * p.speed
            val x = size.width * (p.x + p.drift * local)
            rotate(p.spin * local, Offset(x, y)) {
                drawRect(
                    color = p.color,
                    topLeft = Offset(x - p.size / 2, y - p.size / 4),
                    size = Size(p.size, p.size / 2),
                    alpha = 1f - local * 0.6f
                )
            }
        }
    }
}

/**
 * Full-screen celebration for badge unlocks and new stages. Tap anywhere to dismiss; it never
 * blocks anything permanently (plan §6).
 */
@Composable
fun CelebrationOverlay(symbol: String, title: String, message: String, onDismiss: () -> Unit) {
    val haptics = LocalHapticFeedback.current
    val reduceMotion = EmberTheme.reduceMotion
    val scale = remember { Animatable(if (reduceMotion) 1f else 0.6f) }
    LaunchedEffect(Unit) {
        haptics.performHapticFeedback(HapticFeedbackType.Confirm)
        if (!reduceMotion) {
            scale.animateTo(
                1f,
                spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessLow)
            )
        }
    }
    Box(
        Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.scrim.copy(alpha = 0.55f))
            .clickable(
                interactionSource = remember {
                    MutableInteractionSource()
                },
                indication = null,
                onClick = onDismiss
            ),
        contentAlignment = Alignment.Center
    ) {
        Confetti(key = title)
        Surface(
            modifier =
                Modifier
                    .padding(Spacing.xl)
                    .widthIn(max = 360.dp)
                    .graphicsLayer {
                        scaleX = scale.value
                        scaleY = scale.value
                    }.semantics { liveRegion = LiveRegionMode.Polite },
            shape = MaterialTheme.shapes.extraLarge,
            color = MaterialTheme.colorScheme.surfaceContainerLowest
        ) {
            Column(
                Modifier.padding(Spacing.xl),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(Spacing.md)
            ) {
                BadgeTile(symbol = symbol, title = "", description = "", unlocked = true)
                Text(title, style = MaterialTheme.typography.headlineSmall, textAlign = TextAlign.Center)
                Text(
                    message,
                    style = MaterialTheme.typography.bodyMedium,
                    textAlign = TextAlign.Center,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                PrimaryButton("Nice!", onDismiss)
            }
        }
    }
}
