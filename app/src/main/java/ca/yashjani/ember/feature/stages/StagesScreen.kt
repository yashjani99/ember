package ca.yashjani.ember.feature.stages

import android.content.Intent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.core.net.toUri
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import ca.yashjani.ember.core.designsystem.component.StageCard
import ca.yashjani.ember.core.designsystem.component.StageCardState
import ca.yashjani.ember.core.designsystem.theme.Spacing
import ca.yashjani.ember.core.time.TimeSource
import ca.yashjani.ember.data.repo.FastRepository
import ca.yashjani.ember.data.settings.SettingsRepository
import ca.yashjani.ember.domain.fasting.FastMath
import ca.yashjani.ember.domain.stages.Source
import ca.yashjani.ember.domain.stages.Stage
import ca.yashjani.ember.domain.stages.StageContent
import ca.yashjani.ember.domain.stages.StageRepository
import ca.yashjani.ember.feature.common.EmberTopBar
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn

data class StagesUiState(val content: StageContent? = null, val currentStage: Int? = null, val unlockedThrough: Int = 0)

@HiltViewModel
class StagesViewModel
@Inject
constructor(
    stageRepository: StageRepository,
    fasts: FastRepository,
    settings: SettingsRepository,
    time: TimeSource
) : ViewModel() {
    val state: StateFlow<StagesUiState> =
        combine(fasts.observeActive(), settings.settings) { active, s ->
            val content = stageRepository.content
            val current = active?.let { content.stageAt(FastMath.elapsed(it.startAt, time.now())).number }
            StagesUiState(content, current, maxOf(s.maxStageReached, current ?: 0, 1))
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), StagesUiState())
}

@Composable
fun StagesScreen(initialStage: Int?, onBack: () -> Unit, viewModel: StagesViewModel = hiltViewModel()) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val content = state.content
    var expanded by rememberSaveable { mutableStateOf(initialStage) }
    val listState = rememberLazyListState()
    LaunchedEffect(content, initialStage) {
        if (content != null && initialStage != null) listState.scrollToItem((initialStage - 1).coerceAtLeast(0))
    }

    Column(Modifier.fillMaxSize()) {
        EmberTopBar("Fasting stages", onBack = onBack)
        if (content == null) return@Column
        LazyColumn(
            state = listState,
            contentPadding = PaddingValues(horizontal = Spacing.lg, vertical = Spacing.sm),
            verticalArrangement = Arrangement.spacedBy(Spacing.md)
        ) {
            items(content.stages, key = { it.number }) { stage ->
                val cardState =
                    when {
                        stage.number == state.currentStage -> StageCardState.Current
                        stage.number <= state.unlockedThrough -> StageCardState.Reached
                        else -> StageCardState.Locked
                    }
                val locked = cardState == StageCardState.Locked
                StageCard(
                    number = stage.number,
                    hourLabel = stage.hourLabel,
                    title = stage.title,
                    headline = stage.headline,
                    summary = if (locked) "Unlocks when you reach ${stage.startHour} hours. ${stage.summary}" else stage.summary,
                    illustration = stageIllustration(stage.number),
                    state = cardState,
                    expanded = expanded == stage.number,
                    onClick = { expanded = if (expanded == stage.number) null else stage.number }
                ) {
                    GoDeeper(stage, content.sourcesFor(stage))
                }
            }
            item { Footer(content.footer) }
        }
    }
}

@Composable
private fun GoDeeper(stage: Stage, sources: List<Source>) {
    val scheme = MaterialTheme.colorScheme
    Column(verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
        HorizontalDivider(color = scheme.outlineVariant)
        Text("Go deeper", style = MaterialTheme.typography.titleMedium, modifier = Modifier.semantics { heading() })
        stage.goDeeper.forEach { Text(it, style = MaterialTheme.typography.bodyMedium) }
        Text(
            "What you might feel",
            style = MaterialTheme.typography.titleMedium,
            modifier = Modifier.semantics {
                heading()
            }
        )
        stage.mightFeel.forEach { Text("• $it", style = MaterialTheme.typography.bodyMedium) }
        Text("Sources", style = MaterialTheme.typography.titleMedium, modifier = Modifier.semantics { heading() })
        sources.forEach { SourceRow(it) }
    }
}

@Composable
fun SourceRow(source: Source) {
    val context = LocalContext.current
    Surface(
        onClick = { context.startActivity(Intent(Intent.ACTION_VIEW, source.url.toUri())) },
        color = MaterialTheme.colorScheme.surfaceContainerLowest,
        shape = MaterialTheme.shapes.small
    ) {
        Row(Modifier.padding(Spacing.md)) {
            Text(
                buildAnnotatedString {
                    append(source.citation)
                    append(" ")
                    withStyle(SpanStyle(color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.SemiBold)) {
                        append("Open ↗")
                    }
                },
                style = MaterialTheme.typography.bodySmall
            )
        }
    }
}

@Composable
private fun Footer(text: String) {
    Text(
        text,
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(vertical = Spacing.lg)
    )
}
