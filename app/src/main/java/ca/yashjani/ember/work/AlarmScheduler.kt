package ca.yashjani.ember.work

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import ca.yashjani.ember.core.time.TimeSource
import ca.yashjani.ember.data.repo.FastChangeListener
import ca.yashjani.ember.data.repo.FastRepository
import ca.yashjani.ember.data.repo.ScheduleChangeListener
import ca.yashjani.ember.data.repo.ScheduleRepository
import ca.yashjani.ember.data.settings.SettingsRepository
import ca.yashjani.ember.domain.fasting.ScheduleCalculator
import dagger.Lazy
import dagger.hilt.android.qualifiers.ApplicationContext
import java.time.Instant
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Schedules eating-window alerts and long-fast check-ins with AlarmManager (plan §9). Uses exact
 * alarms when the user allowed them and falls back to inexact (still delivered, may drift a few
 * minutes) otherwise. Only the single next alarm of each kind is ever pending.
 */
@Singleton
class AlarmScheduler
@Inject
constructor(
    @param:ApplicationContext private val context: Context,
    private val time: TimeSource,
    private val settings: SettingsRepository,
    // Lazy breaks the cycle: the repositories notify this scheduler, which reads them back.
    private val schedules: Lazy<ScheduleRepository>,
    private val fasts: Lazy<FastRepository>
) : FastChangeListener,
    ScheduleChangeListener {
    private val alarms = context.getSystemService(AlarmManager::class.java)

    val canScheduleExact: Boolean
        get() = Build.VERSION.SDK_INT < Build.VERSION_CODES.S || alarms.canScheduleExactAlarms()

    override suspend fun onFastsChanged() = rescheduleCheckIn()

    override suspend fun onScheduleChanged() = rescheduleWindow()

    suspend fun rescheduleAll() {
        rescheduleWindow()
        rescheduleCheckIn()
    }

    suspend fun rescheduleWindow() {
        val intent = pending(AlarmReceiver.ACTION_WINDOW, REQUEST_WINDOW)
        alarms.cancel(intent)
        val s = settings.current()
        if (!s.windowAlertsEnabled) return
        val schedule = schedules.get().getActive() ?: return
        val next = ScheduleCalculator.nextEvent(schedule.startTimes, schedule.fastMinutes, time.now(), time.zone()) ?: return
        set(next.at, pending(AlarmReceiver.ACTION_WINDOW, REQUEST_WINDOW, next.type.name))
    }

    suspend fun rescheduleCheckIn() {
        alarms.cancel(pending(AlarmReceiver.ACTION_CHECK_IN, REQUEST_CHECK_IN))
        val active = fasts.get().getActive()
        if (active == null) {
            Notifications.cancel(context, Notifications.ID_CHECK_IN)
            return
        }
        if (!settings.current().checkInsEnabled) return
        set(ScheduleCalculator.nextCheckIn(active.startAt, time.now()), pending(AlarmReceiver.ACTION_CHECK_IN, REQUEST_CHECK_IN))
    }

    private fun set(at: Instant, operation: PendingIntent) {
        val millis = at.toEpochMilli()
        if (canScheduleExact) {
            alarms.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, millis, operation)
        } else {
            alarms.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, millis, operation)
        }
    }

    private fun pending(action: String, requestCode: Int, eventType: String? = null): PendingIntent {
        val intent =
            Intent(context, AlarmReceiver::class.java).setAction(action).apply {
                eventType?.let { putExtra(AlarmReceiver.EXTRA_EVENT, it) }
            }
        return PendingIntent.getBroadcast(
            context,
            requestCode,
            intent,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
    }

    private companion object {
        const val REQUEST_WINDOW = 100
        const val REQUEST_CHECK_IN = 200
    }
}
