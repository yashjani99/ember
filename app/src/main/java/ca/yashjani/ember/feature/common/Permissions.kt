package ca.yashjani.ember.feature.common

import android.Manifest
import android.app.AlarmManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
import androidx.core.net.toUri
import androidx.lifecycle.compose.LifecycleResumeEffect

fun hasNotificationPermission(context: Context): Boolean = Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
    ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED

fun canScheduleExactAlarms(context: Context): Boolean =
    Build.VERSION.SDK_INT < Build.VERSION_CODES.S || context.getSystemService(AlarmManager::class.java).canScheduleExactAlarms()

fun exactAlarmSettingsIntent(context: Context): Intent = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
    Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM, "package:${context.packageName}".toUri())
} else {
    Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, "package:${context.packageName}".toUri())
}

/** Live permission state that refreshes when the user comes back from system settings. */
class PermissionState(
    val notifications: Boolean,
    val exactAlarms: Boolean,
    val requestNotifications: () -> Unit,
    val openExactAlarmSettings: () -> Unit
)

@Composable
fun rememberPermissionState(onNotificationResult: (Boolean) -> Unit = {}): PermissionState {
    val context = LocalContext.current
    var notifications by remember { mutableStateOf(hasNotificationPermission(context)) }
    var exact by remember { mutableStateOf(canScheduleExactAlarms(context)) }
    LifecycleResumeEffect(Unit) {
        notifications = hasNotificationPermission(context)
        exact = canScheduleExactAlarms(context)
        onPauseOrDispose { }
    }
    val launcher =
        rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
            notifications = granted
            onNotificationResult(granted)
        }
    return PermissionState(
        notifications = notifications,
        exactAlarms = exact,
        requestNotifications = {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) launcher.launch(Manifest.permission.POST_NOTIFICATIONS)
        },
        openExactAlarmSettings = { context.startActivity(exactAlarmSettingsIntent(context)) }
    )
}
