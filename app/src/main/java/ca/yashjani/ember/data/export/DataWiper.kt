package ca.yashjani.ember.data.export

import android.content.Context
import androidx.core.app.NotificationManagerCompat
import androidx.glance.appwidget.updateAll
import ca.yashjani.ember.data.backup.BackupKeyStore
import ca.yashjani.ember.data.backup.BackupManager
import ca.yashjani.ember.data.backup.BackupResult
import ca.yashjani.ember.data.db.EmberDatabase
import ca.yashjani.ember.data.settings.SettingsRepository
import ca.yashjani.ember.widget.EmberWidget
import ca.yashjani.ember.work.AlarmScheduler
import ca.yashjani.ember.work.BackgroundScheduler
import ca.yashjani.ember.work.Notifications
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * "Delete all data" (plan §21): wipes every table, all settings, the backup key and exports, cancels
 * alarms and background work, and optionally deletes the Drive backup too. Records the app wrote to
 * Health Connect stay there (they belong to the user's Health Connect store) — the UI says so.
 */
@Singleton
class DataWiper
@Inject
constructor(
    @param:ApplicationContext private val context: Context,
    private val db: EmberDatabase,
    private val settings: SettingsRepository,
    private val backupKeys: BackupKeyStore,
    private val backup: BackupManager,
    private val exporter: DataExporter,
    private val alarms: AlarmScheduler,
    private val background: BackgroundScheduler
) {
    /** Returns null on success, or a message if the Drive backup couldn't be deleted (local data is wiped regardless). */
    suspend fun wipe(alsoDrive: Boolean): String? = withContext(Dispatchers.IO) {
        val driveProblem =
            if (alsoDrive) {
                when (val r = backup.deleteRemote()) {
                    BackupResult.Done -> null
                    is BackupResult.Failed -> r.message
                    else -> "Couldn't reach Google Drive."
                }
            } else {
                null
            }
        background.cancelAll()
        db.clearAllTables()
        settings.clear()
        backupKeys.clear()
        exporter.clearExports()
        NotificationManagerCompat.from(context).cancelAll()
        alarms.rescheduleAll()
        EmberWidget().updateAll(context)
        Notifications.createChannels(context)
        driveProblem
    }
}
