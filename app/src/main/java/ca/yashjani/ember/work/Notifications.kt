package ca.yashjani.ember.work

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import ca.yashjani.ember.MainActivity
import ca.yashjani.ember.R

/** Notification channels (plan §9). There is deliberately no ongoing "fasting" notification. */
object Notifications {
    const val CHANNEL_WINDOW = "eating_window"
    const val CHANNEL_CHECK_IN = "check_ins"
    const val CHANNEL_RECAP = "weekly_recap"
    const val CHANNEL_BACKUP = "backup"

    const val ID_WINDOW = 1001
    const val ID_CHECK_IN = 1002
    const val ID_RECAP = 1003
    const val ID_BACKUP = 1004

    const val EXTRA_OPEN = "ca.yashjani.ember.OPEN"
    const val OPEN_RECAP = "recap"

    fun createChannels(context: Context) {
        val manager = context.getSystemService(NotificationManager::class.java)
        manager.createNotificationChannels(
            listOf(
                NotificationChannel(CHANNEL_WINDOW, "Eating window", NotificationManager.IMPORTANCE_DEFAULT).apply {
                    description = "When your eating window opens and closes"
                },
                NotificationChannel(CHANNEL_CHECK_IN, "Long-fast check-ins", NotificationManager.IMPORTANCE_DEFAULT).apply {
                    description = "A gentle check-in at 24 hours and every 12 hours after"
                },
                NotificationChannel(CHANNEL_RECAP, "Weekly recap", NotificationManager.IMPORTANCE_LOW).apply {
                    description = "Your week in fasting, every Sunday evening"
                },
                NotificationChannel(CHANNEL_BACKUP, "Backup problems", NotificationManager.IMPORTANCE_LOW).apply {
                    description = "Only shown when a Google Drive backup fails"
                }
            )
        )
    }

    fun canPost(context: Context): Boolean = (
        Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED
        ) &&
        NotificationManagerCompat.from(context).areNotificationsEnabled()

    fun openAppIntent(context: Context, open: String? = null): PendingIntent {
        val intent =
            Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
                open?.let { putExtra(EXTRA_OPEN, it) }
            }
        return PendingIntent.getActivity(
            context,
            open?.hashCode() ?: 0,
            intent,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
    }

    fun builder(context: Context, channel: String, title: String, text: String): NotificationCompat.Builder = NotificationCompat
        .Builder(context, channel)
        .setSmallIcon(R.drawable.ic_flame)
        .setColor(0xFFC2410C.toInt())
        .setContentTitle(title)
        .setContentText(text)
        .setStyle(NotificationCompat.BigTextStyle().bigText(text))
        .setContentIntent(openAppIntent(context))
        .setAutoCancel(true)

    /** Posts if allowed; silently skips when notifications are off (the user chose that). */
    fun post(context: Context, id: Int, builder: NotificationCompat.Builder) {
        if (!canPost(context)) return
        try {
            NotificationManagerCompat.from(context).notify(id, builder.build())
        } catch (_: SecurityException) {
            // Permission revoked between the check and the post.
        }
    }

    fun cancel(context: Context, id: Int) = NotificationManagerCompat.from(context).cancel(id)
}
