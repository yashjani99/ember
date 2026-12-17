package ca.yashjani.ember.feature.onboarding

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import ca.yashjani.ember.core.designsystem.component.PrimaryButton
import ca.yashjani.ember.core.designsystem.theme.Spacing
import ca.yashjani.ember.widget.EmberWidget
import kotlin.math.roundToInt

/** Where tour targets are on screen, registered with [tourTarget]. */
class TourTargets {
    val bounds = mutableStateMapOf<String, Rect>()
}

val LocalTourTargets = staticCompositionLocalOf { TourTargets() }

fun Modifier.tourTarget(key: String): Modifier = composed {
    val targets = LocalTourTargets.current
    onGloballyPositioned { targets.bounds[key] = it.boundsInRoot() }
}

object TourKeys {
    const val RING = "ring"
    const val STAGE = "stage"
    const val HISTORY = "tab_history"
    const val LOGS = "tab_logs"
}

private data class TourStep(val key: String?, val title: String, val body: String)

private val STEPS =
    listOf(
        TourStep(
            TourKeys.RING,
            "Your fasting ring",
            "Tap Start fast when you finish eating. The ring fills toward your goal, and you can end anytime."
        ),
        TourStep(TourKeys.STAGE, "What's happening inside", "Stage cards unlock as the hours pass. Tap one to go deeper, with sources."),
        TourStep(TourKeys.HISTORY, "Your history", "Streaks, a calendar of your fasts, and every fast you can edit."),
        TourStep(TourKeys.LOGS, "Optional logs", "Weight, glucose and blood pressure, charted next to your fasts. Never any reminders."),
        TourStep(null, "Add the widget", "Keep your ring on your home screen and start or stop a fast with one tap.")
    )

/** Spotlight coach marks with a dimmed background (plan §8). Replayable from Settings. */
@Composable
fun TourOverlay(onFinish: () -> Unit) {
    val targets = LocalTourTargets.current
    val context = LocalContext.current
    val density = LocalDensity.current
    var index by rememberSaveable { mutableIntStateOf(0) }
    val step = STEPS[index]
    val hole = step.key?.let { targets.bounds[it] }
    val scrim = Color.Black.copy(alpha = 0.72f)

    BoxWithConstraints(Modifier.fillMaxSize().pointerInput(Unit) { awaitPointerEventScope { while (true) awaitPointerEvent() } }) {
        Canvas(Modifier.fillMaxSize().graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }) {
            drawRect(scrim)
            hole?.let {
                val pad = 12.dp.toPx()
                drawRoundRect(
                    Color.Transparent,
                    topLeft = Offset(it.left - pad, it.top - pad),
                    size = androidx.compose.ui.geometry.Size(it.width + pad * 2, it.height + pad * 2),
                    cornerRadius = CornerRadius(28.dp.toPx()),
                    blendMode = BlendMode.Clear
                )
            }
        }
        val heightPx = with(density) { maxHeight.toPx() }
        val cardBelow = hole == null || hole.center.y < heightPx / 2
        val y =
            when {
                hole == null -> (heightPx * 0.35f).roundToInt()
                cardBelow -> (hole.bottom + with(density) { 24.dp.toPx() }).roundToInt()
                else -> (hole.top - with(density) { 230.dp.toPx() }).roundToInt().coerceAtLeast(0)
            }
        Surface(
            shape = MaterialTheme.shapes.extraLarge,
            color = MaterialTheme.colorScheme.surfaceContainerLowest,
            modifier =
                Modifier
                    .offset { IntOffset(0, y) }
                    .padding(horizontal = Spacing.lg)
                    .fillMaxWidth()
                    .semantics { liveRegion = LiveRegionMode.Polite }
        ) {
            Column(Modifier.padding(Spacing.lg), verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                Text(
                    "${index + 1} of ${STEPS.size}",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary
                )
                Text(step.title, style = MaterialTheme.typography.titleLarge)
                Text(step.body, style = MaterialTheme.typography.bodyMedium)
                Row(horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                    TextButton(onClick = onFinish) { Text("Skip tour") }
                    Box(Modifier.weight(1f))
                    if (index == STEPS.lastIndex) {
                        PrimaryButton("Add widget", {
                            EmberWidget.requestPin(context)
                            onFinish()
                        })
                    } else {
                        PrimaryButton("Next", { index++ })
                    }
                }
            }
        }
    }
}
