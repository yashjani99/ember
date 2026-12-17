package ca.yashjani.ember.work

import android.content.Context
import androidx.glance.appwidget.updateAll
import androidx.hilt.work.HiltWorker
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import ca.yashjani.ember.core.time.TimeSource
import ca.yashjani.ember.data.settings.SettingsRepository
import ca.yashjani.ember.feature.recap.RecapWorker
import ca.yashjani.ember.widget.EmberWidget
import dagger.assisted.Assisted
import dagger.assisted.AssistedInject
import dagger.hilt.android.qualifiers.ApplicationContext
import java.time.DayOfWeek
import java.time.Duration
import java.time.LocalTime
import java.time.temporal.TemporalAdjusters
import java.util.concurrent.TimeUnit
import javax.inject.Inject
import javax.inject.Singleton

/** Enqueues the background jobs (plan §9): widget refresh, weekly recap, weekly backup. Idempotent. */
@Singleton
class BackgroundScheduler
@Inject
constructor(
    @param:ApplicationContext private val context: Context,
    private val settings: SettingsRepository,
    private val time: TimeSource
) {
    private val work get() = WorkManager.getInstance(context)

    suspend fun ensureScheduled() {
        work.enqueueUniquePeriodicWork(
            WIDGET_REFRESH,
            ExistingPeriodicWorkPolicy.KEEP,
            PeriodicWorkRequestBuilder<WidgetRefreshWorker>(15, TimeUnit.MINUTES).build()
        )
        scheduleRecap(replace = false)
        scheduleBackup(settings.current().backupEnabled)
    }

    /** Next Sunday ~6 pm local time, as a one-off that re-arms itself after running. */
    fun scheduleRecap(replace: Boolean) {
        val zone = time.zone()
        val now = time.now().atZone(zone)
        var next = now.with(TemporalAdjusters.nextOrSame(DayOfWeek.SUNDAY)).with(LocalTime.of(18, 0))
        if (!next.isAfter(now)) next = next.plusWeeks(1)
        val delay = Duration.between(now, next)
        work.enqueueUniqueWork(
            WEEKLY_RECAP,
            if (replace) ExistingWorkPolicy.REPLACE else ExistingWorkPolicy.KEEP,
            OneTimeWorkRequestBuilder<RecapWorker>().setInitialDelay(delay.toMinutes(), TimeUnit.MINUTES).build()
        )
    }

    fun scheduleBackup(enabled: Boolean) {
        if (!enabled) {
            work.cancelUniqueWork(WEEKLY_BACKUP)
            return
        }
        val constraints =
            Constraints
                .Builder()
                .setRequiredNetworkType(NetworkType.UNMETERED)
                .setRequiresBatteryNotLow(true)
                .build()
        work.enqueueUniquePeriodicWork(
            WEEKLY_BACKUP,
            ExistingPeriodicWorkPolicy.KEEP,
            PeriodicWorkRequestBuilder<BackupWorker>(7, TimeUnit.DAYS).setConstraints(constraints).build()
        )
    }

    fun cancelAll() = work.cancelAllWork()

    companion object {
        const val WIDGET_REFRESH = "widget_refresh"
        const val WEEKLY_RECAP = "weekly_recap"
        const val WEEKLY_BACKUP = "weekly_backup"
    }
}

/** Redraws the widget ring every ~15 minutes; the timer itself ticks on its own. */
@HiltWorker
class WidgetRefreshWorker
@AssistedInject
constructor(@Assisted context: Context, @Assisted params: WorkerParameters) :
    CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        EmberWidget().updateAll(applicationContext)
        return Result.success()
    }
}
