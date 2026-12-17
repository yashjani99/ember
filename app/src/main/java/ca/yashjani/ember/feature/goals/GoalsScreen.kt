package ca.yashjani.ember.feature.goals

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import ca.yashjani.ember.core.designsystem.theme.EmberTheme
import ca.yashjani.ember.core.designsystem.theme.Spacing
import ca.yashjani.ember.data.db.GoalType
import ca.yashjani.ember.data.repo.GoalProgress
import ca.yashjani.ember.data.repo.GoalsRepository
import ca.yashjani.ember.data.settings.SettingsRepository
import ca.yashjani.ember.data.settings.WeightUnit
import ca.yashjani.ember.domain.logs.Units
import ca.yashjani.ember.feature.common.EmberTopBar
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class GoalsUiState(
    val goals: List<GoalProgress> = emptyList(),
    val weightUnit: WeightUnit = WeightUnit.KG,
    val suggestedHours: Int = 0
)

@HiltViewModel
class GoalsViewModel
@Inject
constructor(private val repo: GoalsRepository, settings: SettingsRepository) : ViewModel() {
    val state: StateFlow<GoalsUiState> =
        combine(repo.observeProgress(), settings.settings) { goals, s ->
            GoalsUiState(goals, s.weightUnit, repo.suggestedWeeklyHours(s.targetMinutes))
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), GoalsUiState())

    fun save(type: GoalType, value: Double, unit: WeightUnit) {
        viewModelScope.launch {
            repo.setGoal(type, if (type == GoalType.TARGET_WEIGHT) Units.weightToKg(value, unit) else value)
        }
    }

    fun clear(type: GoalType) = viewModelScope.launch { repo.clearGoal(type) }
}

private fun GoalType.title() = when (this) {
    GoalType.WEEKLY_HOURS -> "Hours fasted this week"
    GoalType.FASTS_PER_WEEK -> "Fasts this week"
    GoalType.TARGET_WEIGHT -> "Target weight"
}

@Composable
fun GoalsScreen(onBack: () -> Unit, viewModel: GoalsViewModel = hiltViewModel()) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    var editing by remember { mutableStateOf<GoalProgress?>(null) }
    Column(Modifier.fillMaxSize()) {
        EmberTopBar("Goals", onBack = onBack)
        Column(
            Modifier.verticalScroll(rememberScrollState()).padding(horizontal = Spacing.lg),
            verticalArrangement = Arrangement.spacedBy(Spacing.md)
        ) {
            Text(
                "Goals reset every Monday. Hit one and it fills right up.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            state.goals.forEach { goal -> GoalCard(goal, onEdit = { editing = goal }) }
        }
    }
    editing?.let { goal ->
        val initial =
            when {
                goal.goal == null && goal.type == GoalType.WEEKLY_HOURS -> state.suggestedHours.toString()
                goal.goal == null && goal.type == GoalType.FASTS_PER_WEEK -> "5"
                goal.goal == null -> ""
                goal.type == GoalType.TARGET_WEIGHT -> "%.1f".format(Units.weightFromKg(goal.goal.target, state.weightUnit))
                else -> goal.goal.target.toInt().toString()
            }
        GoalDialog(
            title = goal.type.title(),
            unit =
                when (goal.type) {
                    GoalType.WEEKLY_HOURS -> "hours"
                    GoalType.FASTS_PER_WEEK -> "fasts"
                    GoalType.TARGET_WEIGHT -> if (state.weightUnit == WeightUnit.KG) "kg" else "lb"
                },
            initial = initial,
            canRemove = goal.goal?.active == true,
            onDismiss = { editing = null },
            onSave = {
                viewModel.save(goal.type, it, state.weightUnit)
                editing = null
            },
            onRemove = {
                viewModel.clear(goal.type)
                editing = null
            }
        )
    }
}

@Composable
private fun GoalCard(goal: GoalProgress, onEdit: () -> Unit) {
    val active = goal.goal?.active == true
    val fill by animateFloatAsState(
        if (active) goal.fraction else 0f,
        if (EmberTheme.reduceMotion) tween(0) else spring(dampingRatio = 0.7f, stiffness = 60f),
        label = "goal"
    )
    Surface(onClick = onEdit, shape = MaterialTheme.shapes.large, color = MaterialTheme.colorScheme.surfaceContainerLow) {
        Column(Modifier.fillMaxWidth().padding(Spacing.lg), verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(goal.type.title(), style = MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f))
                Text(
                    if (active) "Edit" else "Set goal",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary
                )
            }
            if (active) {
                Text("${goal.currentLabel} of ${goal.targetLabel}", style = MaterialTheme.typography.headlineSmall)
                Box(
                    Modifier
                        .fillMaxWidth()
                        .height(16.dp)
                        .clip(CircleShape)
                        .background(EmberTheme.colors.ringTrack)
                        .semantics {
                            contentDescription = "${goal.type.title()}: ${goal.currentLabel} of ${goal.targetLabel}"
                            progressBarRangeInfo = ProgressBarRangeInfo(goal.fraction, 0f..1f)
                        }
                ) {
                    if (fill > 0f) {
                        Box(
                            Modifier
                                .fillMaxWidth(fill)
                                .height(16.dp)
                                .clip(CircleShape)
                                .background(
                                    if (goal.fraction >= 1f) {
                                        Brush.horizontalGradient(listOf(EmberTheme.colors.success, EmberTheme.colors.success))
                                    } else {
                                        Brush.horizontalGradient(EmberTheme.colors.ringGradient)
                                    }
                                )
                        )
                    }
                }
                if (goal.fraction >= 1f) {
                    Text("Goal reached — lovely work!", style = MaterialTheme.typography.labelLarge, color = EmberTheme.colors.success)
                }
            } else {
                Text(
                    "No goal set. Goals are optional.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
fun GoalDialog(
    title: String,
    unit: String,
    initial: String,
    canRemove: Boolean,
    onDismiss: () -> Unit,
    onSave: (Double) -> Unit,
    onRemove: () -> Unit
) {
    var text by remember { mutableStateOf(initial) }
    val value = text.replace(',', '.').toDoubleOrNull()
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            OutlinedTextField(
                value = text,
                onValueChange = { text = it },
                label = { Text(unit) },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal)
            )
        },
        confirmButton = { TextButton(onClick = { value?.let(onSave) }, enabled = value != null && value > 0) { Text("Save") } },
        dismissButton = {
            Row {
                if (canRemove) TextButton(onClick = onRemove) { Text("Remove") }
                TextButton(onClick = onDismiss) { Text("Cancel") }
            }
        }
    )
}
