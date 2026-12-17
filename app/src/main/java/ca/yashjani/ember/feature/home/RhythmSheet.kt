package ca.yashjani.ember.feature.home

import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.SheetValue
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.unit.dp
import ca.yashjani.ember.core.designsystem.component.ButtonVariant
import ca.yashjani.ember.core.designsystem.component.PrimaryButton
import ca.yashjani.ember.core.designsystem.theme.EmberTheme
import ca.yashjani.ember.core.designsystem.theme.Spacing
import ca.yashjani.ember.domain.fasting.FastingPreset

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RhythmSheet(currentMinutes: Int, onDismiss: () -> Unit, onPick: (Int) -> Unit, onBuildOwn: () -> Unit) {
    val sheetState = rememberBottomSheetState(SheetValue.Hidden, setOf(SheetValue.Hidden, SheetValue.Expanded))
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheetState) {
        Column(
            Modifier
                .verticalScroll(rememberScrollState())
                .navigationBarsPadding()
                .padding(horizontal = Spacing.xl, vertical = Spacing.sm),
            verticalArrangement = Arrangement.spacedBy(Spacing.sm)
        ) {
            Text("Pick your rhythm", style = MaterialTheme.typography.headlineSmall)
            FastingPreset.entries.forEach { preset ->
                PresetCard(preset, selected = preset.fastMinutes == currentMinutes, onClick = {
                    onPick(preset.fastMinutes)
                })
            }
            PrimaryButton("Build my own schedule", onBuildOwn, Modifier.fillMaxWidth(), variant = ButtonVariant.Quiet)
        }
    }
}

@Composable
fun PresetCard(preset: FastingPreset, selected: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val shape = MaterialTheme.shapes.medium
    Surface(
        onClick = onClick,
        shape = shape,
        color = if (selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerLow,
        modifier =
            modifier
                .fillMaxWidth()
                .then(
                    if (selected) {
                        Modifier.border(
                            2.dp,
                            Brush.horizontalGradient(EmberTheme.colors.ringGradient),
                            shape
                        )
                    } else {
                        Modifier
                    }
                )
    ) {
        Column(Modifier.padding(Spacing.lg)) {
            Text(preset.label, style = MaterialTheme.typography.titleLarge)
            Text(
                preset.blurb,
                style = MaterialTheme.typography.bodyMedium,
                color = if (selected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
