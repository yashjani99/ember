package ca.yashjani.ember.feature.profile

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import ca.yashjani.ember.core.designsystem.component.BadgeTile
import ca.yashjani.ember.core.designsystem.component.SectionHeader
import ca.yashjani.ember.core.designsystem.theme.EmberTheme
import ca.yashjani.ember.core.designsystem.theme.Spacing
import ca.yashjani.ember.data.repo.RewardsRepository
import ca.yashjani.ember.data.repo.RewardsSummary
import ca.yashjani.ember.data.settings.SettingsRepository
import ca.yashjani.ember.domain.rewards.BadgeCatalog
import ca.yashjani.ember.domain.rewards.LevelInfo
import ca.yashjani.ember.domain.rewards.Xp
import ca.yashjani.ember.feature.common.NavRow
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn

data class ProfileUiState(val name: String? = null, val summary: RewardsSummary = RewardsSummary())

@HiltViewModel
class ProfileViewModel
@Inject
constructor(rewards: RewardsRepository, settings: SettingsRepository) : ViewModel() {
    val state: StateFlow<ProfileUiState> =
        combine(rewards.observeSummary(), settings.settings) { summary, s -> ProfileUiState(s.name, summary) }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), ProfileUiState())
}

@Composable
fun ProfileScreen(
    onOpenBadges: () -> Unit,
    onOpenGoals: () -> Unit,
    onOpenSchedule: () -> Unit,
    onOpenStages: () -> Unit,
    onOpenSettings: () -> Unit,
    viewModel: ProfileViewModel = hiltViewModel()
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(Spacing.lg)) {
        Text(state.name ?: "Your profile", style = MaterialTheme.typography.headlineMedium)
        Spacer(Modifier.height(Spacing.md))
        LevelCard(state.summary.level)

        Row(verticalAlignment = Alignment.CenterVertically) {
            SectionHeader("Badges", Modifier.weight(1f))
            TextButton(onClick = onOpenBadges) { Text("See all ${BadgeCatalog.all.size}") }
        }
        val unlocked = state.summary.unlocked
        val preview =
            BadgeCatalog.all
                .sortedWith(
                    compareByDescending<ca.yashjani.ember.domain.rewards.BadgeDef> {
                        unlocked[it.id]
                    }.thenBy { BadgeCatalog.all.indexOf(it) }
                )
                .take(6)
        Row(Modifier.horizontalScroll(rememberScrollState())) {
            preview.forEach { BadgeTile(it.symbol, it.title, it.description, unlocked = it.id in unlocked, onClick = onOpenBadges) }
        }

        SectionHeader("Your plan")
        NavRow("Goals", onOpenGoals, subtitle = "Weekly hours, fasts per week, target weight")
        NavRow("Schedule & alerts", onOpenSchedule, subtitle = "Fast length, start times, reminders")
        NavRow("Fasting stages", onOpenStages, subtitle = "What happens in your body, hour by hour")
        SectionHeader("App")
        NavRow("Settings & privacy", onOpenSettings, subtitle = "Health Connect, backup, export, app lock")
    }
}

@Composable
fun LevelCard(level: LevelInfo) {
    val animated by animateFloatAsState(level.progress, tween(if (EmberTheme.reduceMotion) 0 else 900), label = "xp")
    Surface(shape = MaterialTheme.shapes.extraLarge, color = MaterialTheme.colorScheme.primaryContainer) {
        Row(Modifier.fillMaxWidth().padding(Spacing.lg), verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier.size(72.dp).clip(CircleShape).background(Brush.linearGradient(EmberTheme.colors.ringGradient)),
                contentAlignment = Alignment.Center
            ) {
                Text("${level.level}", style = MaterialTheme.typography.headlineMedium, color = EmberTheme.colors.onButtonGradient)
            }
            Spacer(Modifier.size(Spacing.lg))
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
                Text(
                    "LEVEL ${level.level}",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onPrimaryContainer
                )
                Text(level.name, style = MaterialTheme.typography.headlineSmall, color = MaterialTheme.colorScheme.onPrimaryContainer)
                Box(
                    Modifier
                        .fillMaxWidth()
                        .height(12.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.surfaceContainerLowest)
                        .semantics {
                            contentDescription = "${level.xpIntoLevel} of ${level.xpForNextLevel} XP to ${Xp.levelName(level.level + 1)}"
                            progressBarRangeInfo = ProgressBarRangeInfo(level.progress, 0f..1f)
                        }
                ) {
                    Box(
                        Modifier
                            .fillMaxWidth(animated.coerceIn(0.02f, 1f))
                            .height(12.dp)
                            .clip(CircleShape)
                            .background(Brush.horizontalGradient(EmberTheme.colors.ringGradient))
                    )
                }
                Text(
                    "${level.xpIntoLevel} / ${level.xpForNextLevel} XP to ${Xp.levelName(level.level + 1)}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onPrimaryContainer
                )
            }
        }
    }
}
