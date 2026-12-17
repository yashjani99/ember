package ca.yashjani.ember.work

import android.content.Context
import androidx.hilt.work.HiltWorker
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import ca.yashjani.ember.data.backup.BackupManager
import ca.yashjani.ember.data.backup.BackupResult
import ca.yashjani.ember.data.settings.SettingsRepository
import dagger.assisted.Assisted
import dagger.assisted.AssistedInject

/** Weekly automatic backup. Notifies only when it fails (plan §9). */
@HiltWorker
class BackupWorker
@AssistedInject
constructor(
    @Assisted context: Context,
    @Assisted params: WorkerParameters,
    private val backup: BackupManager,
    private val settings: SettingsRepository
) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        if (!settings.current().backupEnabled) return Result.success()
        val message =
            when (val r = backup.backupNow()) {
                BackupResult.Done -> return Result.success()
                is BackupResult.Failed -> if (runAttemptCount < 3) return Result.retry() else r.message
                is BackupResult.NeedsConsent -> "Google needs you to sign in again. Open Ember → Settings → Back up now."
                BackupResult.NoPassphrase -> "Set a backup passphrase in Ember → Settings."
                else -> "Backup didn't finish."
            }
        Notifications.post(
            applicationContext,
            Notifications.ID_BACKUP,
            Notifications.builder(applicationContext, Notifications.CHANNEL_BACKUP, "Backup didn't run", message)
        )
        return Result.success()
    }
}
