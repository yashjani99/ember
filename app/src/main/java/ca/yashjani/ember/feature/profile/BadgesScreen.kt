package ca.yashjani.ember.feature.profile

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import ca.yashjani.ember.core.designsystem.component.BadgeTile
import ca.yashjani.ember.core.designsystem.component.SectionHeader
import ca.yashjani.ember.core.designsystem.theme.Spacing
import ca.yashjani.ember.domain.rewards.BadgeCatalog
import ca.yashjani.ember.domain.rewards.BadgeCategory
import ca.yashjani.ember.feature.common.EmberTopBar

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun BadgesScreen(onBack: () -> Unit, viewModel: ProfileViewModel = hiltViewModel()) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val unlocked = state.summary.unlocked
    Column(Modifier.fillMaxSize()) {
        EmberTopBar("Badges & level", onBack = onBack)
        Column(Modifier.verticalScroll(rememberScrollState()).padding(horizontal = Spacing.lg).padding(bottom = Spacing.xxl)) {
            LevelCard(state.summary.level)
            Text(
                "${unlocked.size} of ${BadgeCatalog.all.size} unlocked",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = Spacing.md)
            )
            BadgeCategory.entries.forEach { category ->
                SectionHeader(category.label)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(Spacing.xs)) {
                    BadgeCatalog.all.filter { it.category == category }.forEach {
                        BadgeTile(it.symbol, it.title, it.description, unlocked = it.id in unlocked)
                    }
                }
            }
        }
    }
}
