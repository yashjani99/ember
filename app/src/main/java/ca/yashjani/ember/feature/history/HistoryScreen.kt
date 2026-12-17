package ca.yashjani.ember.feature.history

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import ca.yashjani.ember.R
import ca.yashjani.ember.core.designsystem.component.ButtonVariant
import ca.yashjani.ember.core.designsystem.component.DateTimePickerDialog
import ca.yashjani.ember.core.designsystem.component.EmptyState
import ca.yashjani.ember.core.designsystem.component.LogEntrySheet
import ca.yashjani.ember.core.designsystem.component.PrimaryButton
import ca.yashjani.ember.core.designsystem.component.SectionHeader
import ca.yashjani.ember.core.designsystem.component.StatChip
import ca.yashjani.ember.core.designsystem.theme.EmberTheme
import ca.yashjani.ember.core.designsystem.theme.Spacing
import ca.yashjani.ember.core.time.TimeSource
import ca.yashjani.ember.core.time.formatDayTime
import ca.yashjani.ember.core.time.minutesToHoursLabel
import ca.yashjani.ember.core.time.toShortString
import ca.yashjani.ember.data.db.FastEntity
import ca.yashjani.ember.data.repo.FastRepository
import ca.yashjani.ember.data.repo.FastValidationException
import ca.yashjani.ember.data.repo.RewardsRepository
import ca.yashjani.ember.data.repo.RewardsSummary
import ca.yashjani.ember.domain.fasting.duration
import ca.yashjani.ember.domain.fasting.meetsStreakThreshold
import ca.yashjani.ember.domain.rewards.Weeks
import dagger.hilt.android.lifecycle.HiltViewModel
import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.util.Locale
import javax.inject.Inject
import kotlin.math.roundToInt
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class HistoryUiState(
    val loaded: Boolean = false,
    val fasts: List<FastEntity> = emptyList(),
    val summary: RewardsSummary = RewardsSummary(),
    val zone: ZoneId = ZoneId.systemDefault(),
    val now: Instant = Instant.now(),
    val error: String? = null
)

@HiltViewModel
class HistoryViewModel
@Inject
constructor(private val repo: FastRepository, rewards: RewardsRepository, private val time: TimeSource) :
    ViewModel() {
    private val error = MutableStateFlow<String?>(null)

    val state: StateFlow<HistoryUiState> =
        combine(repo.observeAll(), rewards.observeSummary(), error) { fasts, summary, err ->
            HistoryUiState(true, fasts, summary, time.zone(), time.now(), err)
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), HistoryUiState())

    fun edit(fast: FastEntity, start: Instant, end: Instant?, onDone: () -> Unit) {
        viewModelScope.launch {
            try {
                repo.edit(fast.id, start, end)
                error.value = null
                onDone()
            } catch (e: FastValidationException) {
                error.value = e.reason.message
            }
        }
    }

    fun delete(fast: FastEntity, onDone: () -> Unit) {
        viewModelScope.launch {
            repo.delete(fast.id)
            onDone()
        }
    }

    fun clearError() {
        error.value = null
    }
}

@Composable
fun HistoryScreen(viewModel: HistoryViewModel = hiltViewModel()) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    var month by rememberSaveable { mutableStateOf(YearMonth.now().toString()) }
    var editing by remember { mutableStateOf<FastEntity?>(null) }
    if (!state.loaded) return

    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(horizontal = Spacing.lg, vertical = Spacing.lg)) {
        item {
            Text("History", style = MaterialTheme.typography.headlineMedium)
            Spacer(Modifier.size(Spacing.md))
            val s = state.summary
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                StatChip(
                    "${s.streak.current}",
                    if (s.streak.freezesAvailable > 0) "day streak · ${s.streak.freezesAvailable} freeze" else "day streak",
                    accent = true
                )
                StatChip("${s.streak.best}", "best streak")
                StatChip("${s.totalHours.roundToInt()}h", "fasted in total")
                StatChip("${s.totalFasts}", "fasts")
            }
        }
        item {
            SectionHeader("Calendar")
            HeatMapCalendar(
                month = YearMonth.parse(month),
                fasts = state.fasts,
                zone = state.zone,
                now = state.now,
                onMonthChange = { month = it.toString() }
            )
        }
        item { SectionHeader("Your fasts") }
        val done = state.fasts.filter { it.endAt != null }
        if (done.isEmpty()) {
            item {
                EmptyState(
                    illustration = R.drawable.empty_history,
                    title = "No fasts yet",
                    body = "Finished fasts appear here. Start one from Home whenever you're ready."
                )
            }
        }
        items(done, key = { it.id }) { fast ->
            FastRow(fast, state.zone, onClick = { editing = fast })
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        }
    }

    editing?.let { fast ->
        EditFastSheet(
            fast = fast,
            zone = state.zone,
            error = state.error,
            onDismiss = {
                editing = null
                viewModel.clearError()
            },
            onSave = { s, e -> viewModel.edit(fast, s, e) { editing = null } },
            onDelete = { viewModel.delete(fast) { editing = null } }
        )
    }
}

@Composable
private fun FastRow(fast: FastEntity, zone: ZoneId, onClick: () -> Unit) {
    val end = fast.endAt ?: return
    val onTarget = fast.meetsStreakThreshold()
    Surface(onClick = onClick, color = MaterialTheme.colorScheme.surface) {
        Row(Modifier.fillMaxWidth().padding(vertical = Spacing.md), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(end.formatDayTime(zone), style = MaterialTheme.typography.titleMedium)
                Text(
                    "Goal ${minutesToHoursLabel(fast.targetMinutes)} · ${if (onTarget) "on target" else "a shorter one"}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Text(
                fast.duration(end).toShortString(),
                style = MaterialTheme.typography.titleLarge,
                color = if (onTarget) EmberTheme.colors.success else MaterialTheme.colorScheme.onSurface
            )
        }
    }
}

@Composable
private fun HeatMapCalendar(month: YearMonth, fasts: List<FastEntity>, zone: ZoneId, now: Instant, onMonthChange: (YearMonth) -> Unit) {
    val ramp = EmberTheme.colors.heatmap
    val today = now.atZone(zone).toLocalDate()
    val locale = Locale.getDefault()
    Surface(shape = MaterialTheme.shapes.large, color = MaterialTheme.colorScheme.surfaceContainerLow) {
        Column(Modifier.padding(Spacing.md)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = { onMonthChange(month.minusMonths(1)) }) {
                    Icon(painterResource(R.drawable.ic_chevron_right), "Previous month", Modifier.rotate(180f))
                }
                Text(
                    month.format(DateTimeFormatter.ofPattern("MMMM yyyy", locale)),
                    style = MaterialTheme.typography.titleLarge,
                    modifier = Modifier.weight(1f),
                    textAlign = TextAlign.Center
                )
                IconButton(onClick = { onMonthChange(month.plusMonths(1)) }, enabled = month < YearMonth.from(today)) {
                    Icon(painterResource(R.drawable.ic_chevron_right), "Next month")
                }
            }
            Row {
                java.time.DayOfWeek.entries.forEach {
                    Text(
                        it.getDisplayName(TextStyle.NARROW, locale),
                        Modifier.weight(1f),
                        textAlign = TextAlign.Center,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            val first = month.atDay(1)
            val lead = first.dayOfWeek.value - 1
            val cells = lead + month.lengthOfMonth()
            val rows = (cells + 6) / 7
            repeat(rows) { r ->
                Row {
                    repeat(7) { c ->
                        val index = r * 7 + c - lead
                        Box(Modifier.weight(1f).aspectRatio(1f).padding(3.dp), contentAlignment = Alignment.Center) {
                            if (index in 0 until month.lengthOfMonth()) {
                                val date: LocalDate = month.atDay(index + 1)
                                val hours = if (date.isAfter(today)) 0.0 else Weeks.fastedHoursOn(fasts, date, zone, now)
                                val level =
                                    when {
                                        hours <= 0.01 -> 0
                                        hours < 8 -> 1
                                        hours < 13 -> 2
                                        hours < 16 -> 3
                                        else -> 4
                                    }
                                val color: Color = ramp[level]
                                Box(
                                    Modifier
                                        .fillMaxSize()
                                        .clip(CircleShape)
                                        .background(color)
                                        .then(
                                            if (date ==
                                                today
                                            ) {
                                                Modifier.border(2.dp, MaterialTheme.colorScheme.primary, CircleShape)
                                            } else {
                                                Modifier
                                            }
                                        )
                                        .semantics {
                                            contentDescription = "${date.format(DateTimeFormatter.ofPattern("MMMM d", locale))}: " +
                                                if (hours > 0) "${hours.roundToInt()} hours fasted" else "no fasting"
                                        },
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        "${index + 1}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (level >= 3) Color.White else MaterialTheme.colorScheme.onSurface
                                    )
                                }
                            }
                        }
                    }
                }
            }
            Row(Modifier.padding(top = Spacing.sm), verticalAlignment = Alignment.CenterVertically) {
                Text("Less", style = MaterialTheme.typography.labelSmall)
                ramp.forEach { Box(Modifier.padding(horizontal = 2.dp).size(12.dp).clip(CircleShape).background(it)) }
                Text("16h+", style = MaterialTheme.typography.labelSmall)
            }
        }
    }
}

@Composable
private fun EditFastSheet(
    fast: FastEntity,
    zone: ZoneId,
    error: String?,
    onDismiss: () -> Unit,
    onSave: (Instant, Instant?) -> Unit,
    onDelete: () -> Unit
) {
    var start by remember { mutableStateOf(fast.startAt) }
    var end by remember { mutableStateOf(fast.endAt) }
    var picking by remember { mutableStateOf<String?>(null) }
    var confirmDelete by remember { mutableStateOf(false) }
    LogEntrySheet(title = "Edit fast", onDismiss = onDismiss, onSave = { onSave(start, end) }, saveEnabled = true) {
        Surface(onClick = { picking = "start" }, shape = MaterialTheme.shapes.medium, color = MaterialTheme.colorScheme.surfaceContainer) {
            Column(Modifier.fillMaxWidth().padding(Spacing.md)) {
                Text("Started", style = MaterialTheme.typography.labelMedium)
                Text(start.formatDayTime(zone), style = MaterialTheme.typography.titleMedium)
            }
        }
        end?.let { e ->
            Surface(onClick = {
                picking = "end"
            }, shape = MaterialTheme.shapes.medium, color = MaterialTheme.colorScheme.surfaceContainer) {
                Column(Modifier.fillMaxWidth().padding(Spacing.md)) {
                    Text("Ended", style = MaterialTheme.typography.labelMedium)
                    Text(e.formatDayTime(zone), style = MaterialTheme.typography.titleMedium)
                }
            }
        }
        error?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodyMedium) }
        if (confirmDelete) {
            Text("Delete this fast? This can't be undone.", style = MaterialTheme.typography.bodyMedium)
            Row {
                TextButton(onClick = { confirmDelete = false }) { Text("Keep it") }
                TextButton(onClick = onDelete) { Text("Delete", color = MaterialTheme.colorScheme.error) }
            }
        } else {
            PrimaryButton("Delete fast", { confirmDelete = true }, variant = ButtonVariant.Danger, modifier = Modifier.fillMaxWidth())
        }
    }
    when (picking) {
        "start" ->
            DateTimePickerDialog("Fast started", start, zone, onDismiss = { picking = null }, onConfirm = {
                start = it
                picking = null
            })

        "end" ->
            DateTimePickerDialog("Fast ended", end ?: Instant.now(), zone, onDismiss = { picking = null }, onConfirm = {
                end = it
                picking = null
            })
    }
}
