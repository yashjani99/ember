package ca.yashjani.ember.feature.home

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import ca.yashjani.ember.core.designsystem.component.Confetti
import ca.yashjani.ember.core.designsystem.theme.Spacing
import ca.yashjani.ember.domain.stages.Stage
import ca.yashjani.ember.feature.stages.stageIllustration
import kotlinx.coroutines.delay

/** Gentle, non-blocking "new stage" moment: slides in, light confetti, a haptic tick, auto-hides. */
@Composable
fun StageReachedBanner(stage: Stage?, onOpen: () -> Unit, onDismiss: () -> Unit, modifier: Modifier = Modifier) {
    val haptics = LocalHapticFeedback.current
    LaunchedEffect(stage) {
        if (stage != null) {
            haptics.performHapticFeedback(HapticFeedbackType.Confirm)
            delay(7_000)
            onDismiss()
        }
    }
    Box(modifier.fillMaxWidth()) {
        if (stage != null) Confetti(key = "stage-${stage.number}", modifier = Modifier.height(260.dp))
        AnimatedVisibility(
            visible = stage != null,
            enter = slideInVertically { -it } + fadeIn(),
            exit = slideOutVertically { -it } + fadeOut()
        ) {
            val shown = stage ?: return@AnimatedVisibility
            Surface(
                onClick = {
                    onOpen()
                    onDismiss()
                },
                shape = MaterialTheme.shapes.large,
                color = MaterialTheme.colorScheme.primaryContainer,
                shadowElevation = 6.dp,
                modifier = Modifier.padding(Spacing.md).fillMaxWidth().semantics { liveRegion = LiveRegionMode.Polite }
            ) {
                Row(Modifier.padding(Spacing.md), verticalAlignment = Alignment.CenterVertically) {
                    Image(
                        painterResource(stageIllustration(shown.number)),
                        contentDescription = null,
                        modifier = Modifier.size(52.dp)
                    )
                    Spacer(Modifier.width(Spacing.md))
                    Column {
                        Text("Stage ${shown.number} unlocked", style = MaterialTheme.typography.labelMedium)
                        Text(shown.headline, style = MaterialTheme.typography.titleLarge)
                        Text("Tap to read what's happening", style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
        }
    }
}
