package ca.yashjani.ember.feature.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import ca.yashjani.ember.core.time.TimeSource
import ca.yashjani.ember.data.db.FastEntity
import ca.yashjani.ember.data.repo.FastRepository
import ca.yashjani.ember.data.repo.FastValidationException
import ca.yashjani.ember.data.repo.ScheduleRepository
import ca.yashjani.ember.data.settings.SettingsRepository
import ca.yashjani.ember.domain.fasting.FastMath
import ca.yashjani.ember.domain.fasting.FastingPreset
import ca.yashjani.ember.domain.stages.Stage
import ca.yashjani.ember.domain.stages.StageRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import java.time.Duration
import java.time.Instant
import java.time.ZoneId
import javax.inject.Inject
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.mapNotNull
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class ActiveFastUi(
    val id: Long,
    val startAt: Instant,
    val targetMinutes: Int,
    val elapsed: Duration,
    val progress: Float,
    val remaining: Duration,
    val stage: Stage?
) {
    val reachedGoal: Boolean get() = progress >= 1f
    val goalAt: Instant get() = startAt.plus(Duration.ofMinutes(targetMinutes.toLong()))
}

data class HomeUiState(
    val loading: Boolean = true,
    val name: String? = null,
    val targetMinutes: Int = FastingPreset.DEFAULT.fastMinutes,
    val active: ActiveFastUi? = null,
    val lastFast: FastEntity? = null,
    val zone: ZoneId = ZoneId.systemDefault(),
    val stages: List<Stage> = emptyList()
) {
    val rhythmLabel: String
        get() = FastingPreset.entries.firstOrNull { it.fastMinutes == targetMinutes }?.label
            ?: "${targetMinutes / 60}h custom"
}

@HiltViewModel
class HomeViewModel
@Inject
constructor(
    private val fasts: FastRepository,
    private val settings: SettingsRepository,
    private val time: TimeSource,
    private val stageRepository: StageRepository
) : ViewModel() {
    private val _messages = MutableSharedFlow<String>(extraBufferCapacity = 4)
    val messages: SharedFlow<String> = _messages

    /** Emits "now" once a second, aligned to the wall-clock second so the digits tick together. */
    private val ticker: Flow<Instant> =
        flow {
            while (true) {
                val now = time.now()
                emit(now)
                delay(1000 - now.toEpochMilli() % 1000)
            }
        }

    val state: StateFlow<HomeUiState> =
        combine(fasts.observeActive(), fasts.observeAll(), settings.settings, ticker) { active, all, s, now ->
            val stages = stageRepository.stages()
            HomeUiState(
                loading = false,
                name = s.name,
                targetMinutes = s.targetMinutes,
                active =
                    active?.let {
                        val elapsed = FastMath.elapsed(it.startAt, now)
                        ActiveFastUi(
                            id = it.id,
                            startAt = it.startAt,
                            targetMinutes = it.targetMinutes,
                            elapsed = elapsed,
                            progress = FastMath.progress(elapsed, it.targetMinutes),
                            remaining = FastMath.remaining(elapsed, it.targetMinutes),
                            stage = stageRepository.stageAt(elapsed)
                        )
                    },
                lastFast = all.firstOrNull { it.endAt != null },
                zone = time.zone(),
                stages = stages
            )
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), HomeUiState())

    private val _stageReached = MutableSharedFlow<Stage>(extraBufferCapacity = 1)

    /** Fires once per stage per fast when a new stage (2+) is reached, for a gentle celebration. */
    val stageReached: SharedFlow<Stage> = _stageReached

    init {
        viewModelScope.launch {
            state
                .mapNotNull { s -> s.active?.let { a -> a.stage?.let { a.id to it } } }
                .distinctUntilChanged()
                .collect { (fastId, stage) ->
                    settings.recordStageReached(stage.number)
                    val last = settings.current().celebratedStageKey
                    val lastNumber =
                        last?.takeIf { it.startsWith("$fastId:") }?.substringAfter(':')?.toIntOrNull() ?: 0
                    if (stage.number >= 2 && stage.number > lastNumber) {
                        settings.setCelebratedStageKey("$fastId:${stage.number}")
                        // Only celebrate live transitions, not the first stage seen when a long fast is reopened.
                        if (lastNumber > 0 || stage.number == 2) _stageReached.emit(stage)
                    }
                }
        }
    }

    fun startFast() = launchCatching {
        fasts.start(
            targetMinutes = settings.current().targetMinutes,
            scheduleId = settings.current().activeScheduleId
        )
    }

    fun endFast() = launchCatching { fasts.end() }

    fun editStart(newStart: Instant) = launchCatching {
        val active = fasts.getActive() ?: return@launchCatching
        fasts.edit(active.id, newStart, null)
        _messages.emit("Start time updated")
    }

    /** Start a fast that began earlier (user forgot to tap). */
    fun startFastAt(startAt: Instant) = launchCatching {
        fasts.start(settings.current().targetMinutes, settings.current().activeScheduleId, startAt)
    }

    fun chooseRhythm(minutes: Int) = launchCatching {
        settings.setActiveSchedule(null, minutes)
        if (fasts.getActive() != null) fasts.changeActiveTarget(minutes)
    }

    private fun launchCatching(block: suspend () -> Unit) {
        viewModelScope.launch {
            try {
                block()
            } catch (e: FastValidationException) {
                _messages.emit(e.reason.message)
            }
        }
    }
}
