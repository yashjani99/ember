package ca.yashjani.ember.data.repo

import ca.yashjani.ember.data.db.ScheduleDao
import ca.yashjani.ember.data.db.ScheduleEntity
import ca.yashjani.ember.data.settings.SettingsRepository
import ca.yashjani.ember.domain.fasting.FastingPreset
import java.time.DayOfWeek
import java.time.LocalTime
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map

/** Reacts to rhythm changes (alarms reschedule). */
fun interface ScheduleChangeListener {
    suspend fun onScheduleChanged()
}

/** The user's active rhythm: fast length plus usual start time per day. */
@Singleton
class ScheduleRepository
@Inject
constructor(
    private val dao: ScheduleDao,
    private val settings: SettingsRepository,
    private val listeners: Set<@JvmSuppressWildcards ScheduleChangeListener>
) {
    @OptIn(ExperimentalCoroutinesApi::class)
    fun observeActive(): Flow<ScheduleEntity?> = settings.settings
        .map { it.activeScheduleId }
        .distinctUntilChanged()
        .flatMapLatest { id -> if (id == null) flowOf(null) else dao.observeById(id) }

    suspend fun getActive(): ScheduleEntity? = settings.current().activeScheduleId?.let { dao.getById(it) }

    /** Save the active schedule (creating it the first time) and make it the default for new fasts. */
    suspend fun saveActive(fastMinutes: Int, startTimes: Map<DayOfWeek, LocalTime>): ScheduleEntity {
        val preset = FastingPreset.entries.firstOrNull { it.fastMinutes == fastMinutes }
        val existing = getActive()
        val schedule =
            ScheduleEntity(
                id = existing?.id ?: 0,
                name = preset?.label ?: "Custom ${fastMinutes / 60}h",
                fastMinutes = fastMinutes,
                isPreset = preset != null,
                startTimes = startTimes
            )
        val id = dao.upsert(schedule).let { if (it == -1L) schedule.id else it }
        settings.setActiveSchedule(id, fastMinutes)
        notifyChanged()
        return schedule.copy(id = id)
    }

    /** Change only the fast length (e.g. from the rhythm picker), keeping start times. */
    suspend fun setFastMinutes(minutes: Int) {
        val active = getActive()
        if (active == null) {
            settings.setTargetMinutes(minutes)
            notifyChanged()
        } else {
            saveActive(minutes, active.startTimes)
        }
    }

    suspend fun notifyChanged() {
        listeners.forEach { it.onScheduleChanged() }
    }

    companion object {
        fun everyDay(time: LocalTime): Map<DayOfWeek, LocalTime> = DayOfWeek.entries.associateWith { time }
    }
}
