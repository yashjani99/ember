package ca.yashjani.ember.feature.designsystem

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import ca.yashjani.ember.R
import ca.yashjani.ember.core.designsystem.component.BadgeTile
import ca.yashjani.ember.core.designsystem.component.ButtonVariant
import ca.yashjani.ember.core.designsystem.component.CelebrationOverlay
import ca.yashjani.ember.core.designsystem.component.EmptyState
import ca.yashjani.ember.core.designsystem.component.LogEntrySheet
import ca.yashjani.ember.core.designsystem.component.PrimaryButton
import ca.yashjani.ember.core.designsystem.component.ProgressRing
import ca.yashjani.ember.core.designsystem.component.SectionHeader
import ca.yashjani.ember.core.designsystem.component.StageCard
import ca.yashjani.ember.core.designsystem.component.StageCardState
import ca.yashjani.ember.core.designsystem.component.StatChip
import ca.yashjani.ember.core.designsystem.component.TimerText
import ca.yashjani.ember.core.designsystem.theme.EmberPalette
import ca.yashjani.ember.core.designsystem.theme.EmberTheme
import ca.yashjani.ember.core.designsystem.theme.Spacing
import ca.yashjani.ember.feature.common.EmberTopBar

/** A living catalogue of the design system for review on device (plan §7, Phase 1). */
@Composable
fun DesignSystemScreen(onBack: () -> Unit) {
    var progress by remember { mutableFloatStateOf(0.68f) }
    var pulse by remember { mutableIntStateOf(0) }
    var expanded by remember { mutableStateOf(false) }
    var showSheet by remember { mutableStateOf(false) }
    var celebrate by remember { mutableStateOf(false) }

    Box(Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize()) {
            EmberTopBar(title = "Design system", onBack = onBack)
            Column(
                Modifier
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = Spacing.lg)
                    .padding(bottom = Spacing.xxxl)
            ) {
                SectionHeader("Colour")
                val scheme = MaterialTheme.colorScheme
                val swatches =
                    listOf(
                        "Ember" to EmberPalette.Ember,
                        "Sunshine" to EmberPalette.Sunshine,
                        "Coral" to EmberPalette.Coral,
                        "Plum" to EmberPalette.Plum,
                        "Mint" to EmberPalette.Mint,
                        "Primary" to scheme.primary,
                        "Surface" to scheme.surfaceContainer,
                        "Success" to EmberTheme.colors.success
                    )
                Row(
                    Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(Spacing.sm)
                ) {
                    swatches.forEach { (name, color) -> Swatch(name, color) }
                }

                SectionHeader("Type")
                Text("Display · 45", style = MaterialTheme.typography.displayMedium)
                Text("Headline · 28", style = MaterialTheme.typography.headlineMedium)
                Text("Title · 22", style = MaterialTheme.typography.titleLarge)
                Text("Body · 16 — Inter for reading comfort.", style = MaterialTheme.typography.bodyLarge)
                Text("LABEL · 12", style = MaterialTheme.typography.labelMedium)

                SectionHeader("Progress ring")
                ProgressRing(
                    progress = progress,
                    description = "Sample ring at ${(progress * 100).toInt()} percent",
                    pulseKey = pulse.takeIf { it > 0 },
                    modifier = Modifier.fillMaxWidth(0.8f).align(Alignment.CenterHorizontally)
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text("ELAPSED", style = MaterialTheme.typography.labelMedium)
                        TimerText("14:05:09")
                        Text("1h 55m to go", style = MaterialTheme.typography.bodyMedium)
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                    PrimaryButton("−", {
                        progress = (progress - 0.15f).coerceAtLeast(0f)
                    }, variant = ButtonVariant.Secondary)
                    PrimaryButton("+", {
                        progress = (progress + 0.15f).coerceAtMost(1f)
                    }, variant = ButtonVariant.Secondary)
                    PrimaryButton("Pulse", { pulse++ }, variant = ButtonVariant.Quiet)
                }

                SectionHeader("Buttons")
                Column(verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                    PrimaryButton("Start fast", {}, Modifier.fillMaxWidth())
                    PrimaryButton("Secondary", {}, Modifier.fillMaxWidth(), variant = ButtonVariant.Secondary)
                    PrimaryButton("Quiet", {}, Modifier.fillMaxWidth(), variant = ButtonVariant.Quiet)
                    PrimaryButton("End fast", {}, Modifier.fillMaxWidth(), variant = ButtonVariant.Danger)
                }

                SectionHeader("Stat chips")
                Row(horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                    StatChip("7", "day streak", accent = true)
                    StatChip("112h", "this month")
                    StatChip("Lv 4", "Blaze")
                }

                SectionHeader("Stage cards")
                Column(verticalArrangement = Arrangement.spacedBy(Spacing.md)) {
                    StageCard(
                        number = 4,
                        hourLabel = "12–16 h",
                        title = "Metabolic switch begins",
                        headline = "Fat becomes the main fuel",
                        summary = "Your liver's sugar stores are running low, so your body leans harder on fat.",
                        illustration = R.drawable.stage_4_switch,
                        state = StageCardState.Current,
                        onClick = { expanded = !expanded },
                        expanded = expanded
                    ) {
                        Text("Go deeper content expands here.", style = MaterialTheme.typography.bodyMedium)
                    }
                    StageCard(
                        number = 3,
                        hourLabel = "8–12 h",
                        title = "Glycogen drawdown",
                        headline = "Running on stored sugar",
                        summary = "Your liver releases its stored glucose to keep blood sugar steady.",
                        illustration = R.drawable.stage_3_glycogen,
                        state = StageCardState.Reached
                    )
                    StageCard(
                        number = 6,
                        hourLabel = "24–36 h",
                        title = "Ketosis deepens",
                        headline = "Brain starts using ketones",
                        summary = "Unlocks as you reach this stage.",
                        illustration = R.drawable.stage_6_brain,
                        state = StageCardState.Locked
                    )
                }

                SectionHeader("Badges")
                Row(Modifier.horizontalScroll(rememberScrollState())) {
                    BadgeTile("7", "Week warm", "7-day streak", unlocked = true)
                    BadgeTile("16h", "Sweet sixteen", "First 16h fast", unlocked = true)
                    BadgeTile("100", "Centurion", "100 fasts", unlocked = false)
                }

                SectionHeader("Sheets, empty states, celebration")
                Row(horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                    PrimaryButton("Log sheet", { showSheet = true }, variant = ButtonVariant.Secondary)
                    PrimaryButton("Celebrate", { celebrate = true }, variant = ButtonVariant.Secondary)
                }
                EmptyState(
                    illustration = R.drawable.empty_history,
                    title = "No fasts yet",
                    body = "Your first fast will show up here."
                )
                Spacer(Modifier.height(Spacing.xl))
            }
        }

        if (showSheet) {
            var value by remember { mutableStateOf("72.4") }
            LogEntrySheet(
                title = "Log weight",
                onDismiss = { showSheet = false },
                onSave = { showSheet = false },
                saveEnabled = value.isNotBlank()
            ) {
                OutlinedTextField(value = value, onValueChange = { value = it }, label = { Text("Weight (kg)") })
            }
        }
        if (celebrate) {
            CelebrationOverlay(
                symbol = "7",
                title = "Week warm!",
                message = "Seven days in a row. That's a real rhythm.",
                onDismiss = { celebrate = false }
            )
        }
    }
}

@Composable
private fun Swatch(name: String, color: Color) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Box(
            Modifier
                .size(56.dp)
                .clip(MaterialTheme.shapes.small)
                .background(color)
        )
        Spacer(Modifier.width(Spacing.xs))
        Text(name, style = MaterialTheme.typography.labelSmall)
    }
}
