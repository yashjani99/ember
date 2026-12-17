package ca.yashjani.ember.feature.schedules

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import ca.yashjani.ember.core.designsystem.component.ButtonVariant
import ca.yashjani.ember.core.designsystem.component.PrimaryButton
import ca.yashjani.ember.core.designsystem.component.SectionHeader
import ca.yashjani.ember.core.designsystem.theme.Spacing
import ca.yashjani.ember.core.time.TimeSource
import ca.yashjani.ember.core.time.formatDayTime
import ca.yashjani.ember.data.repo.ScheduleRepository
import ca.yashjani.ember.data.settings.SettingsRepository
import ca.yashjani.ember.domain.fasting.FastingPreset
import ca.yashjani.ember.domain.fasting.ScheduleCalculator
import ca.yashjani.ember.domain.fasting.WindowEventType
import ca.yashjani.ember.feature.common.EmberTopBar
import ca.yashjani.ember.feature.common.SwitchRow
import ca.yashjani.ember.feature.common.TimePickerDialog
import ca.yashjani.ember.feature.common.rememberPermissionState
import ca.yashjani.ember.work.AlarmScheduler
import dagger.hilt.android.lifecycle.HiltViewModel
import java.time.DayOfWeek
import java.time.LocalTime
import java.time.format.TextStyle
import java.util.Locale
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class ScheduleEditorState(
    val loaded: Boolean = false,
    val fastMinutes: Int = FastingPreset.DEFAULT.fastMinutes,
    val sameEveryDay: Boolean = true,
    val everyDayTime: LocalTime = LocalTime.of(20, 0),
    val perDay: Map<DayOfWeek, LocalTime?> = DayOfWeek.entries.associateWith { LocalTime.of(20, 0) },
    val windowAlerts: Boolean = true,
    val checkIns: Boolean = true,
    val saved: Boolean = false
) {
    val startTimes: Map<DayOfWeek, LocalTime>
        get() =
            if (sameEveryDay) {
                ScheduleRepository.everyDay(everyDayTime)
            } else {
                perDay.mapNotNull { (d, t) -> t?.let { d to it } }.toMap()
            }
}

@HiltViewModel
class SchedulesViewModel
@Inject
constructor(
    private val schedules: ScheduleRepository,
    private val settings: SettingsRepository,
    private val alarms: AlarmScheduler,
    val time: TimeSource
) : ViewModel() {
    private val _state = MutableStateFlow(ScheduleEditorState())
    val state: StateFlow<ScheduleEditorState> = _state

    init {
        viewModelScope.launch {
            val s = settings.current()
            val active = schedules.getActive()
            val times = active?.startTimes.orEmpty()
            val distinct = times.values.toSet()
            _state.value =
                ScheduleEditorState(
                    loaded = true,
                    fastMinutes = active?.fastMinutes ?: s.targetMinutes,
                    sameEveryDay = times.isEmpty() || (times.size == 7 && distinct.size == 1),
                    everyDayTime = distinct.firstOrNull() ?: LocalTime.of(20, 0),
                    perDay = DayOfWeek.entries.associateWith { times[it] ?: if (times.isEmpty()) LocalTime.of(20, 0) else null },
                    windowAlerts = s.windowAlertsEnabled,
                    checkIns = s.checkInsEnabled
                )
        }
    }

    fun edit(transform: (ScheduleEditorState) -> ScheduleEditorState) = _state.update(transform)

    fun save() {
        viewModelScope.launch {
            val st = _state.value
            settings.setWindowAlerts(st.windowAlerts)
            settings.setCheckIns(st.checkIns)
            schedules.saveActive(st.fastMinutes, st.startTimes)
            alarms.rescheduleAll()
            _state.update { it.copy(saved = true) }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SchedulesScreen(onBack: () -> Unit, viewModel: SchedulesViewModel = hiltViewModel()) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val permissions = rememberPermissionState()
    var pickingDay by remember { mutableStateOf<DayOfWeek?>(null) }
    var pickingAll by remember { mutableStateOf(false) }
    LaunchedEffect(state.saved) { if (state.saved) onBack() }

    Column(Modifier.fillMaxSize()) {
        EmberTopBar("Your schedule", onBack = onBack)
        if (!state.loaded) return@Column
        Column(Modifier.verticalScroll(rememberScrollState()).padding(horizontal = Spacing.lg).padding(bottom = Spacing.xxl)) {
            SectionHeader("Fast length")
            FlowRow(horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                FastingPreset.entries.forEach { preset ->
                    FilterChip(
                        selected = state.fastMinutes == preset.fastMinutes,
                        onClick = { viewModel.edit { it.copy(fastMinutes = preset.fastMinutes) } },
                        label = { Text(preset.label) }
                    )
                }
            }
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = Spacing.sm)) {
                PrimaryButton("−", {
                    viewModel.edit { it.copy(fastMinutes = (it.fastMinutes - 60).coerceAtLeast(10 * 60)) }
                }, variant = ButtonVariant.Secondary)
                Text(
                    "${state.fastMinutes / 60} hours",
                    style = MaterialTheme.typography.headlineSmall,
                    modifier = Modifier.weight(1f).padding(horizontal = Spacing.md)
                )
                PrimaryButton("+", {
                    viewModel.edit { it.copy(fastMinutes = (it.fastMinutes + 60).coerceAtMost(48 * 60)) }
                }, variant = ButtonVariant.Secondary)
            }
            if (state.fastMinutes > 24 * 60) {
                Text(
                    "Fasts over 24 hours are extended fasts. Please talk to a doctor first, especially if you take medication.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error,
                    modifier = Modifier.padding(top = Spacing.sm)
                )
            }

            SectionHeader("When you usually start")
            SwitchRow(
                "Same time every day",
                state.sameEveryDay,
                { checked -> viewModel.edit { it.copy(sameEveryDay = checked) } },
                subtitle = "Turn off for shift work or different weekend times"
            )
            if (state.sameEveryDay) {
                TimeRow("Every day", state.everyDayTime, onClick = { pickingAll = true })
            } else {
                DayOfWeek.entries.forEach { day ->
                    val time = state.perDay[day]
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Switch(
                            checked = time != null,
                            onCheckedChange = { on ->
                                viewModel.edit { it.copy(perDay = it.perDay + (day to if (on) LocalTime.of(20, 0) else null)) }
                            }
                        )
                        Spacer(Modifier.padding(start = Spacing.sm))
                        TimeRow(
                            day.getDisplayName(TextStyle.FULL, Locale.getDefault()),
                            time,
                            onClick = { if (time != null) pickingDay = day },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
            val next = ScheduleCalculator.nextEvent(state.startTimes, state.fastMinutes, viewModel.time.now(), viewModel.time.zone())
            if (next != null) {
                Text(
                    "Next: eating window ${if (next.type == WindowEventType.WINDOW_CLOSES) "closes" else "opens"} " +
                        next.at.formatDayTime(viewModel.time.zone()),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.padding(vertical = Spacing.sm)
                )
            }

            SectionHeader("Alerts")
            SwitchRow(
                "Eating window alerts",
                state.windowAlerts,
                { v -> viewModel.edit { it.copy(windowAlerts = v) } },
                subtitle = "A nudge when your window closes and opens"
            )
            SwitchRow(
                "Long-fast check-ins",
                state.checkIns,
                { v -> viewModel.edit { it.copy(checkIns = v) } },
                subtitle = "A gentle check-in at 24 hours, then every 12 hours"
            )
            if (!permissions.notifications) {
                PermissionHint("Notifications are off, so alerts can't appear.", "Allow notifications", permissions.requestNotifications)
            }
            if (!permissions.exactAlarms) {
                PermissionHint(
                    "Precise timing is off — alerts may arrive a few minutes late.",
                    "Allow precise alerts",
                    permissions.openExactAlarmSettings
                )
            }
            Spacer(Modifier.height(Spacing.xl))
            PrimaryButton("Save schedule", viewModel::save, Modifier.fillMaxWidth())
        }
    }

    pickingDay?.let { day ->
        TimePickerDialog(
            title = day.getDisplayName(TextStyle.FULL, Locale.getDefault()),
            initial = state.perDay[day] ?: LocalTime.of(20, 0),
            onDismiss = { pickingDay = null },
            onConfirm = { t ->
                viewModel.edit { it.copy(perDay = it.perDay + (day to t)) }
                pickingDay = null
            }
        )
    }
    if (pickingAll) {
        TimePickerDialog(
            title = "Usual start time",
            initial = state.everyDayTime,
            onDismiss = { pickingAll = false },
            onConfirm = { t ->
                viewModel.edit { it.copy(everyDayTime = t) }
                pickingAll = false
            }
        )
    }
}

@Composable
private fun TimeRow(label: String, time: LocalTime?, onClick: () -> Unit, modifier: Modifier = Modifier) {
    Surface(onClick = onClick, enabled = time != null, color = MaterialTheme.colorScheme.surface, modifier = modifier.fillMaxWidth()) {
        Row(Modifier.padding(vertical = Spacing.md), verticalAlignment = Alignment.CenterVertically) {
            Text(label, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
            Text(
                time?.let { java.time.format.DateTimeFormatter.ofPattern("h:mm a").format(it) } ?: "Rest day",
                style = MaterialTheme.typography.titleMedium,
                color = if (time != null) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun PermissionHint(text: String, action: String, onClick: () -> Unit) {
    Surface(
        color = MaterialTheme.colorScheme.secondaryContainer,
        shape = MaterialTheme.shapes.medium,
        modifier = Modifier.padding(vertical = Spacing.xs)
    ) {
        Column(Modifier.padding(Spacing.md)) {
            Text(text, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSecondaryContainer)
            PrimaryButton(action, onClick, variant = ButtonVariant.Quiet, modifier = Modifier.padding(top = Spacing.sm))
        }
    }
}
