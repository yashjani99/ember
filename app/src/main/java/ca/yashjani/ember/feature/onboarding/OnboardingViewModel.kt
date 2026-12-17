package ca.yashjani.ember.feature.onboarding

import android.content.Intent
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import ca.yashjani.ember.core.security.AppLockManager
import ca.yashjani.ember.data.backup.BackupManager
import ca.yashjani.ember.data.backup.BackupResult
import ca.yashjani.ember.data.backup.DriveAuth
import ca.yashjani.ember.data.backup.DriveClient
import ca.yashjani.ember.data.db.GoalType
import ca.yashjani.ember.data.healthconnect.HealthConnectManager
import ca.yashjani.ember.data.repo.GoalsRepository
import ca.yashjani.ember.data.repo.LogsRepository
import ca.yashjani.ember.data.repo.ScheduleRepository
import ca.yashjani.ember.data.settings.Experience
import ca.yashjani.ember.data.settings.SettingsRepository
import ca.yashjani.ember.data.settings.UserSettings
import ca.yashjani.ember.data.settings.WeightUnit
import ca.yashjani.ember.domain.fasting.FastingPreset
import ca.yashjani.ember.work.AlarmScheduler
import ca.yashjani.ember.work.BackgroundScheduler
import dagger.hilt.android.lifecycle.HiltViewModel
import java.time.LocalTime
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** Onboarding steps, one question per screen (plan §8). */
enum class Step {
    WELCOME,
    NAME,
    EXPERIENCE,
    RHYTHM,
    START_TIME,
    SAFETY,
    TRACK,
    HEIGHT,
    GOAL,
    PERMISSIONS,
    BACKUP,
    LOCK,
    DONE
}

/** Choices that are only saved when onboarding finishes. */
data class Draft(
    val fastMinutes: Int = FastingPreset.DEFAULT.fastMinutes,
    val startTime: LocalTime = LocalTime.of(20, 0),
    val weeklyHours: Int? = null,
    val safetyFlags: Set<Int> = emptySet()
)

sealed interface OnboardingEvent {
    data class Message(val text: String) : OnboardingEvent

    data class Consent(val auth: DriveAuth.NeedsConsent) : OnboardingEvent
}

@HiltViewModel
class OnboardingViewModel
@Inject
constructor(
    private val settings: SettingsRepository,
    private val schedules: ScheduleRepository,
    private val goals: GoalsRepository,
    private val logs: LogsRepository,
    val healthConnect: HealthConnectManager,
    private val backup: BackupManager,
    private val drive: DriveClient,
    private val alarms: AlarmScheduler,
    private val background: BackgroundScheduler,
    private val lock: AppLockManager
) : ViewModel() {
    val settingsState: StateFlow<UserSettings?> = settings.settings.stateIn(viewModelScope, SharingStarted.Eagerly, null)

    private val _draft = MutableStateFlow(Draft())
    val draft: StateFlow<Draft> = _draft

    private val _events = MutableSharedFlow<OnboardingEvent>(extraBufferCapacity = 4)
    val events: SharedFlow<OnboardingEvent> = _events

    private val _busy = MutableStateFlow(false)
    val busy: StateFlow<Boolean> = _busy

    init {
        viewModelScope.launch {
            val s = settings.current()
            _draft.value = Draft(fastMinutes = s.targetMinutes)
        }
    }

    /** Launches work and returns Unit, so these can be passed straight to click handlers. */

    private fun fire(block: suspend () -> Unit) {
        viewModelScope.launch { block() }
    }

    fun step(s: UserSettings): Step = Step.entries.getOrElse(s.onboardingStep) { Step.WELCOME }

    fun next(current: Step) = fire {
        var n = current.ordinal + 1
        if (Step.entries[n] == Step.HEIGHT && !settings.current().trackWeight) n++
        settings.setOnboardingStep(n)
    }

    fun back(current: Step) = fire {
        var n = (current.ordinal - 1).coerceAtLeast(0)
        if (Step.entries[n] == Step.HEIGHT && !settings.current().trackWeight) n--
        settings.setOnboardingStep(n)
    }

    fun setName(name: String) = fire { settings.setName(name) }

    fun setExperience(e: Experience) = fire {
        settings.setExperience(e)
        val suggested =
            when (e) {
                Experience.NEW -> FastingPreset.P13_11
                Experience.SOME -> FastingPreset.P16_8
                Experience.EXPERIENCED -> FastingPreset.P18_6
            }
        _draft.update { it.copy(fastMinutes = suggested.fastMinutes) }
    }

    fun edit(transform: (Draft) -> Draft) = _draft.update(transform)

    fun setTracking(weight: Boolean? = null, glucose: Boolean? = null, bp: Boolean? = null) =
        viewModelScope.launch { settings.setTracking(weight, glucose, bp) }

    fun setHeight(cm: Double?, unit: WeightUnit) = fire {
        settings.setWeightUnit(unit)
        cm?.let { logs.setHeight(it) }
    }

    fun enableHealthConnect() = fire { settings.setHealthConnectEnabled(true) }

    fun setAppLock(on: Boolean) = fire {
        settings.setAppLock(on)
        if (on) lock.unlock()
    }

    fun setUpBackup(passphrase: CharArray) = fire {
        _busy.value = true
        backup.setPassphrase(passphrase)
        settings.setBackupEnabled(true)
        background.scheduleBackup(true)
        handle(backup.backupNow(), "Backup is on. Your first backup is in your Drive.")
        _busy.value = false
    }

    fun restore(passphrase: CharArray) = fire {
        _busy.value = true
        val r = backup.restore(passphrase)
        _busy.value = false
        if (r == BackupResult.Done) {
            // Restored settings already contain onboarding state; make sure we land on Home.
            settings.setOnboardingDone(true)
            settings.setTourDone(true)
        }
        handle(r, "Restored — welcome back!")
    }

    fun onConsentResult(data: Intent?) = fire {
        val ok = runCatching { drive.resultFromIntent(data) }.getOrNull() is DriveAuth.Token
        _events.emit(
            OnboardingEvent.Message(
                if (ok) "Google Drive connected — tap the button again to continue." else "Google Drive wasn't connected."
            )
        )
    }

    private suspend fun handle(r: BackupResult, success: String) {
        _events.emit(
            when (r) {
                BackupResult.Done -> OnboardingEvent.Message(success)
                is BackupResult.NeedsConsent -> OnboardingEvent.Consent(r.auth)
                BackupResult.NoBackupFound -> OnboardingEvent.Message("There's no Ember backup in this Google account.")
                BackupResult.WrongPassphrase -> OnboardingEvent.Message("That passphrase doesn't match the backup.")
                BackupResult.NoPassphrase -> OnboardingEvent.Message("Set a passphrase first.")
                is BackupResult.Failed -> OnboardingEvent.Message("Backup problem: ${r.message}")
            }
        )
    }

    /** Save the rhythm, goal and finish; the tour starts on Home. */
    fun finish() = fire {
        val d = _draft.value
        schedules.saveActive(d.fastMinutes, ScheduleRepository.everyDay(d.startTime))
        d.weeklyHours?.let { goals.setGoal(GoalType.WEEKLY_HOURS, it.toDouble()) }
        if (d.safetyFlags.isNotEmpty()) settings.setSafetyNoteShown()
        settings.setTourDone(false)
        settings.setOnboardingDone(true)
        alarms.rescheduleAll()
        background.ensureScheduled()
    }

    fun suggestedWeeklyHours(minutes: Int) = goals.suggestedWeeklyHours(minutes)
}
