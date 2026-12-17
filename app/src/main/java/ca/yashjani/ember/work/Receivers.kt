package ca.yashjani.ember.work

import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationCompat
import ca.yashjani.ember.R
import ca.yashjani.ember.core.time.TimeSource
import ca.yashjani.ember.core.time.toShortString
import ca.yashjani.ember.data.repo.FastRepository
import ca.yashjani.ember.data.repo.FastValidationException
import ca.yashjani.ember.data.settings.SettingsRepository
import ca.yashjani.ember.domain.fasting.FastMath
import ca.yashjani.ember.domain.fasting.WindowEventType
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

private val receiverScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

/** Run suspend work from a receiver while keeping the process alive until it finishes. */
fun BroadcastReceiver.goAsync(block: suspend () -> Unit) {
    val pending = goAsync()
    receiverScope.launch {
        try {
            block()
        } finally {
            pending.finish()
        }
    }
}

@AndroidEntryPoint
class AlarmReceiver : BroadcastReceiver() {
    @Inject lateinit var scheduler: AlarmScheduler

    @Inject lateinit var fasts: FastRepository

    @Inject lateinit var time: TimeSource

    override fun onReceive(context: Context, intent: Intent) = goAsync {
        when (intent.action) {
            ACTION_WINDOW -> {
                val active = fasts.getActive()
                when (intent.getStringExtra(EXTRA_EVENT)?.let(WindowEventType::valueOf)) {
                    WindowEventType.WINDOW_CLOSES ->
                        if (active == null) {
                            Notifications.post(
                                context,
                                Notifications.ID_WINDOW,
                                Notifications
                                    .builder(
                                        context,
                                        Notifications.CHANNEL_WINDOW,
                                        "Eating window closing",
                                        "It's your usual time to start fasting. Tap Start when you've finished eating."
                                    ).addAction(fastAction(context, FastActionReceiver.ACTION_START, "Start fast"))
                            )
                        }

                    WindowEventType.WINDOW_OPENS ->
                        if (active != null) {
                            Notifications.post(
                                context,
                                Notifications.ID_WINDOW,
                                Notifications
                                    .builder(
                                        context,
                                        Notifications.CHANNEL_WINDOW,
                                        "Eating window open",
                                        "Nicely done — your eating window is open. End your fast whenever you're ready."
                                    ).addAction(fastAction(context, FastActionReceiver.ACTION_END, "End fast"))
                            )
                        }

                    null -> Unit
                }
                scheduler.rescheduleWindow()
            }

            ACTION_CHECK_IN -> {
                val active = fasts.getActive()
                if (active != null) {
                    val elapsed = FastMath.elapsed(active.startAt, time.now())
                    Notifications.post(
                        context,
                        Notifications.ID_CHECK_IN,
                        Notifications
                            .builder(
                                context,
                                Notifications.CHANNEL_CHECK_IN,
                                "Checking in at ${elapsed.toShortString()}",
                                "How are you feeling? Have some water. If you feel dizzy, weak or unwell, " +
                                    "it's completely fine to stop here."
                            ).addAction(fastAction(context, FastActionReceiver.ACTION_END, "End fast"))
                    )
                }
                scheduler.rescheduleCheckIn()
            }
        }
    }

    companion object {
        const val ACTION_WINDOW = "ca.yashjani.ember.action.WINDOW"
        const val ACTION_CHECK_IN = "ca.yashjani.ember.action.CHECK_IN"
        const val EXTRA_EVENT = "event"
    }
}

fun fastAction(context: Context, action: String, label: String): NotificationCompat.Action {
    val intent = Intent(context, FastActionReceiver::class.java).setAction(action)
    val pending = PendingIntent.getBroadcast(
        context,
        action.hashCode(),
        intent,
        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
    )
    return NotificationCompat.Action(R.drawable.ic_flame, label, pending)
}

/** One-tap Start / End from notifications (and the widget falls back to the same repository calls). */
@AndroidEntryPoint
class FastActionReceiver : BroadcastReceiver() {
    @Inject lateinit var fasts: FastRepository

    @Inject lateinit var settings: SettingsRepository

    override fun onReceive(context: Context, intent: Intent) = goAsync {
        try {
            when (intent.action) {
                ACTION_START -> settings.current().let { fasts.start(it.targetMinutes, it.activeScheduleId) }
                ACTION_END -> fasts.end()
            }
        } catch (_: FastValidationException) {
            // Already in the requested state (e.g. tapped twice) — nothing to do.
        }
        Notifications.cancel(context, Notifications.ID_WINDOW)
        Notifications.cancel(context, Notifications.ID_CHECK_IN)
    }

    companion object {
        const val ACTION_START = "ca.yashjani.ember.action.START_FAST"
        const val ACTION_END = "ca.yashjani.ember.action.END_FAST"
    }
}

/** Re-arms alarms after reboot, app update, clock or time-zone changes, and exact-alarm permission changes. */
@AndroidEntryPoint
class RescheduleReceiver : BroadcastReceiver() {
    @Inject lateinit var scheduler: AlarmScheduler

    @Inject lateinit var background: BackgroundScheduler

    override fun onReceive(context: Context, intent: Intent) = goAsync {
        scheduler.rescheduleAll()
        background.ensureScheduled()
    }
}
