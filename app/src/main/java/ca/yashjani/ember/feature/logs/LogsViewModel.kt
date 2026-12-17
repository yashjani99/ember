package ca.yashjani.ember.feature.logs

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import ca.yashjani.ember.core.time.TimeSource
import ca.yashjani.ember.data.db.BpEntry
import ca.yashjani.ember.data.db.FastEntity
import ca.yashjani.ember.data.db.GlucoseContext
import ca.yashjani.ember.data.db.GlucoseEntry
import ca.yashjani.ember.data.db.WeightEntry
import ca.yashjani.ember.data.healthconnect.HealthConnectManager
import ca.yashjani.ember.data.repo.FastRepository
import ca.yashjani.ember.data.repo.LogsRepository
import ca.yashjani.ember.data.settings.SettingsRepository
import ca.yashjani.ember.data.settings.UserSettings
import dagger.hilt.android.lifecycle.HiltViewModel
import java.time.Instant
import java.time.ZoneId
import javax.inject.Inject
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class LogsUiState(
    val loaded: Boolean = false,
    val settings: UserSettings = UserSettings(),
    val weights: List<WeightEntry> = emptyList(),
    val glucose: List<GlucoseEntry> = emptyList(),
    val bp: List<BpEntry> = emptyList(),
    val fasts: List<FastEntity> = emptyList(),
    val zone: ZoneId = ZoneId.systemDefault(),
    val now: Instant = Instant.now(),
    val healthConnectAvailable: Boolean = false
)

@HiltViewModel
class LogsViewModel
@Inject
constructor(
    private val logs: LogsRepository,
    private val settings: SettingsRepository,
    fasts: FastRepository,
    private val time: TimeSource,
    val healthConnect: HealthConnectManager
) : ViewModel() {
    val state: StateFlow<LogsUiState> =
        combine(settings.settings, logs.observeWeights(), logs.observeGlucose(), logs.observeBp(), fasts.observeAll()) {
                s,
                w,
                g,
                b,
                f
            ->
            LogsUiState(true, s, w, g, b, f, time.zone(), time.now(), healthConnect.isAvailable)
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), LogsUiState())

    fun sync() = viewModelScope.launch { logs.sync() }

    fun enable(tab: LogTab) = viewModelScope.launch {
        when (tab) {
            LogTab.WEIGHT -> settings.setTracking(weight = true)
            LogTab.GLUCOSE -> settings.setTracking(glucose = true)
            LogTab.BP -> settings.setTracking(bp = true)
        }
    }

    fun addWeight(at: Instant, kg: Double) = viewModelScope.launch { logs.addWeight(at, kg) }

    fun addGlucose(at: Instant, mmol: Double, context: GlucoseContext) = viewModelScope.launch { logs.addGlucose(at, mmol, context) }

    fun addBp(at: Instant, sys: Int, dia: Int, pulse: Int?) = viewModelScope.launch { logs.addBp(at, sys, dia, pulse) }

    fun delete(entry: Any) = viewModelScope.launch {
        when (entry) {
            is WeightEntry -> logs.delete(entry)
            is GlucoseEntry -> logs.delete(entry)
            is BpEntry -> logs.delete(entry)
        }
    }

    fun setHeight(cm: Double) = viewModelScope.launch { logs.setHeight(cm) }

    fun now(): Instant = time.now()
}

enum class LogTab(val label: String) {
    WEIGHT("Weight"),
    GLUCOSE("Glucose"),
    BP("Blood pressure")
}
