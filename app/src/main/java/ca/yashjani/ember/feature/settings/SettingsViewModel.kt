package ca.yashjani.ember.feature.settings

import android.content.Intent
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import ca.yashjani.ember.data.backup.BackupManager
import ca.yashjani.ember.data.backup.BackupResult
import ca.yashjani.ember.data.backup.DriveAuth
import ca.yashjani.ember.data.backup.DriveClient
import ca.yashjani.ember.data.export.DataExporter
import ca.yashjani.ember.data.export.DataWiper
import ca.yashjani.ember.data.healthconnect.HealthConnectManager
import ca.yashjani.ember.data.repo.LogsRepository
import ca.yashjani.ember.data.settings.GlucoseUnit
import ca.yashjani.ember.data.settings.SettingsRepository
import ca.yashjani.ember.data.settings.UserSettings
import ca.yashjani.ember.data.settings.WeightUnit
import ca.yashjani.ember.work.BackgroundScheduler
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

sealed interface SettingsEvent {
    data class Message(val text: String) : SettingsEvent

    data class Share(val intent: Intent) : SettingsEvent

    data class Consent(val auth: DriveAuth.NeedsConsent, val then: PendingDriveAction) : SettingsEvent

    data object Wiped : SettingsEvent
}

enum class PendingDriveAction { BACKUP, RESTORE_CHECK }

@HiltViewModel
class SettingsViewModel
@Inject
constructor(
    private val settings: SettingsRepository,
    private val logs: LogsRepository,
    val healthConnect: HealthConnectManager,
    private val backup: BackupManager,
    private val drive: DriveClient,
    private val exporter: DataExporter,
    private val wiper: DataWiper,
    private val background: BackgroundScheduler,
    private val lock: ca.yashjani.ember.core.security.AppLockManager
) : ViewModel() {
    val state: StateFlow<UserSettings> = settings.settings.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5_000),
        UserSettings()
    )

    private val _events = MutableSharedFlow<SettingsEvent>(extraBufferCapacity = 4)
    val events: SharedFlow<SettingsEvent> = _events

    private val _busy = MutableStateFlow(false)
    val busy: StateFlow<Boolean> = _busy

    val hasPassphrase: Boolean get() = backup.hasPassphrase

    private fun launch(block: suspend () -> Unit) = viewModelScope.launch { block() }

    fun setName(name: String) = launch { settings.setName(name) }

    fun setWeightUnit(unit: WeightUnit) = launch { settings.setWeightUnit(unit) }

    fun setGlucoseUnit(unit: GlucoseUnit) = launch { settings.setGlucoseUnit(unit) }

    fun setHeight(cm: Double) = launch { logs.setHeight(cm) }

    fun setTracking(weight: Boolean? = null, glucose: Boolean? = null, bp: Boolean? = null) =
        launch { settings.setTracking(weight, glucose, bp) }

    fun setHealthConnect(enabled: Boolean) = launch {
        settings.setHealthConnectEnabled(enabled)
        if (enabled) logs.sync()
    }

    fun onHealthPermissionsResult() = launch { logs.sync() }

    fun setAppLock(enabled: Boolean) = launch {
        settings.setAppLock(enabled)
        if (enabled) lock.unlock()
    }

    fun replayTour() = launch { settings.setTourDone(false) }

    fun setPassphraseAndBackup(passphrase: CharArray) = launch {
        _busy.value = true
        backup.setPassphrase(passphrase)
        settings.setBackupEnabled(true)
        background.scheduleBackup(true)
        _busy.value = false
        backupNow()
    }

    fun setBackupEnabled(enabled: Boolean) = launch {
        settings.setBackupEnabled(enabled)
        background.scheduleBackup(enabled)
    }

    fun backupNow() = launch {
        _busy.value = true
        report(backup.backupNow(), PendingDriveAction.BACKUP, "Backed up to your Google Drive.")
        _busy.value = false
    }

    fun restore(passphrase: CharArray) = launch {
        _busy.value = true
        report(backup.restore(passphrase), PendingDriveAction.RESTORE_CHECK, "Restored. Welcome back!")
        _busy.value = false
    }

    /** Called with the result of Google's account/consent screen. */
    fun onConsentResult(data: Intent?, then: PendingDriveAction) = launch {
        when (runCatching { drive.resultFromIntent(data) }.getOrNull()) {
            is DriveAuth.Token -> if (then ==
                PendingDriveAction.BACKUP
            ) {
                backupNow()
            } else {
                _events.emit(SettingsEvent.Message("Connected. Enter your passphrase to restore."))
            }

            else -> _events.emit(SettingsEvent.Message("Google Drive wasn't connected."))
        }
    }

    fun export() = launch {
        _events.emit(SettingsEvent.Share(exporter.exportCsv()))
    }

    fun deleteAll(alsoDrive: Boolean) = launch {
        _busy.value = true
        val problem = wiper.wipe(alsoDrive)
        _busy.value = false
        problem?.let { _events.emit(SettingsEvent.Message("Local data deleted, but the Drive backup wasn't: $it")) }
        _events.emit(SettingsEvent.Wiped)
    }

    private suspend fun report(result: BackupResult, then: PendingDriveAction, success: String) {
        val event =
            when (result) {
                BackupResult.Done -> SettingsEvent.Message(success)
                is BackupResult.NeedsConsent -> SettingsEvent.Consent(result.auth, then)
                BackupResult.NoBackupFound -> SettingsEvent.Message("There's no Ember backup in this Google account yet.")
                BackupResult.WrongPassphrase -> SettingsEvent.Message("That passphrase doesn't match this backup.")
                BackupResult.NoPassphrase -> SettingsEvent.Message("Set a backup passphrase first.")
                is BackupResult.Failed -> SettingsEvent.Message("Backup problem: ${result.message}")
            }
        _events.emit(event)
    }
}
