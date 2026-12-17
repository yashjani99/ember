package ca.yashjani.ember.feature.settings

import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.health.connect.client.PermissionController
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import ca.yashjani.ember.core.designsystem.component.SectionHeader
import ca.yashjani.ember.core.designsystem.theme.Spacing
import ca.yashjani.ember.core.time.formatDayTime
import ca.yashjani.ember.data.settings.GlucoseUnit
import ca.yashjani.ember.data.settings.WeightUnit
import ca.yashjani.ember.feature.common.EmberTopBar
import ca.yashjani.ember.feature.common.NavRow
import ca.yashjani.ember.feature.common.PassphraseField
import ca.yashjani.ember.feature.common.SwitchRow
import ca.yashjani.ember.widget.EmberWidget
import java.time.Instant
import java.time.ZoneId

@Composable
fun SettingsScreen(
    onBack: () -> Unit,
    onOpenSchedule: () -> Unit,
    onOpenPrivacy: () -> Unit,
    onOpenSources: () -> Unit,
    onOpenDesignSystem: () -> Unit,
    onWiped: () -> Unit,
    viewModel: SettingsViewModel = hiltViewModel()
) {
    val s by viewModel.state.collectAsStateWithLifecycle()
    val busy by viewModel.busy.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val snackbar = remember { SnackbarHostState() }
    var dialog by remember { mutableStateOf<String?>(null) }
    var pendingDrive by remember { mutableStateOf(PendingDriveAction.BACKUP) }

    val hcPermissions =
        rememberLauncherForActivityResult(PermissionController.createRequestPermissionResultContract()) {
            viewModel.onHealthPermissionsResult()
        }
    val consent =
        rememberLauncherForActivityResult(ActivityResultContracts.StartIntentSenderForResult()) {
            viewModel.onConsentResult(it.data, pendingDrive)
        }

    LaunchedEffect(viewModel) {
        viewModel.events.collect { e ->
            when (e) {
                is SettingsEvent.Message -> snackbar.showSnackbar(e.text)

                is SettingsEvent.Share -> context.startActivity(Intent.createChooser(e.intent, "Export Ember data"))

                is SettingsEvent.Consent -> {
                    pendingDrive = e.then
                    consent.launch(IntentSenderRequest.Builder(e.auth.intent.intentSender).build())
                }

                SettingsEvent.Wiped -> onWiped()
            }
        }
    }

    Box(Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize()) {
            EmberTopBar("Settings & privacy", onBack = onBack)
            if (busy) LinearProgressIndicator(Modifier.fillMaxWidth())
            Column(Modifier.verticalScroll(rememberScrollState()).padding(horizontal = Spacing.lg).padding(bottom = Spacing.xxxl)) {
                SectionHeader("You")
                NavRow("Name", { dialog = "name" }, value = s.name ?: "Not set")
                Row(horizontalArrangement = Arrangement.spacedBy(Spacing.sm), verticalAlignment = Alignment.CenterVertically) {
                    Text("Weight", style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                    WeightUnit.entries.forEach { u ->
                        FilterChip(s.weightUnit == u, { viewModel.setWeightUnit(u) }, { Text(u.name.lowercase()) })
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(Spacing.sm), verticalAlignment = Alignment.CenterVertically) {
                    Text("Glucose", style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                    GlucoseUnit.entries.forEach { u ->
                        FilterChip(s.glucoseUnit == u, { viewModel.setGlucoseUnit(u) }, {
                            Text(
                                if (u ==
                                    GlucoseUnit.MMOL_L
                                ) {
                                    "mmol/L"
                                } else {
                                    "mg/dL"
                                }
                            )
                        })
                    }
                }
                NavRow("Height", {
                    dialog = "height"
                }, value = s.heightCm?.let { "${it.toInt()} cm" } ?: "Not set", subtitle = "Used only to show BMI")

                SectionHeader("Optional logs")
                SwitchRow("Weight & BMI", s.trackWeight, { viewModel.setTracking(weight = it) })
                SwitchRow("Glucose", s.trackGlucose, { viewModel.setTracking(glucose = it) })
                SwitchRow("Blood pressure", s.trackBp, { viewModel.setTracking(bp = it) })
                Text(
                    "There are never reminders to log, and Ember never interprets your readings.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                SectionHeader("Health Connect")
                if (!viewModel.healthConnect.isAvailable) {
                    Text("Health Connect isn't available on this phone.", style = MaterialTheme.typography.bodyMedium)
                } else {
                    SwitchRow(
                        "Sync with Health Connect",
                        s.healthConnectEnabled,
                        { on ->
                            viewModel.setHealthConnect(on)
                            if (on) hcPermissions.launch(viewModel.healthConnect.permissionsFor(s))
                        },
                        enabled = s.tracksAnyLog,
                        subtitle = if (s.tracksAnyLog) "Reads and writes only the logs you turned on" else "Turn on a log above first"
                    )
                    if (s.healthConnectEnabled) {
                        NavRow("Review Health Connect permissions", { hcPermissions.launch(viewModel.healthConnect.permissionsFor(s)) })
                    }
                }

                SectionHeader("Schedule & reminders")
                NavRow("Schedule & alerts", onOpenSchedule)

                SectionHeader("Backup")
                SwitchRow(
                    "Weekly Google Drive backup",
                    s.backupEnabled,
                    { on -> if (on && !viewModel.hasPassphrase) dialog = "passphrase" else viewModel.setBackupEnabled(on) },
                    subtitle = "Encrypted with your passphrase, stored in a private app folder only Ember can see"
                )
                NavRow(
                    "Back up now",
                    { if (viewModel.hasPassphrase) viewModel.backupNow() else dialog = "passphrase" },
                    subtitle =
                        s.lastBackupAt?.let { "Last backup ${Instant.ofEpochMilli(it).formatDayTime(ZoneId.systemDefault())}" }
                            ?: "No backup yet"
                )
                NavRow("Restore from backup", { dialog = "restore" }, subtitle = "Replaces what's on this phone")
                NavRow("Change backup passphrase", { dialog = "passphrase" })

                SectionHeader("Your data")
                NavRow(
                    "Export as CSV",
                    viewModel::export,
                    subtitle = "Fasts, weight, glucose and blood pressure — opens in Excel or Sheets"
                )
                SwitchRow(
                    "App lock",
                    s.appLockEnabled,
                    viewModel::setAppLock,
                    subtitle = "Fingerprint, face or device PIN; hides Ember in Recents"
                )
                NavRow("Delete all data", { dialog = "delete" }, danger = true)

                SectionHeader("More")
                NavRow("Add the home-screen widget", { EmberWidget.requestPin(context) })
                NavRow("Replay the tour", viewModel::replayTour)
                NavRow("Privacy policy", onOpenPrivacy)
                NavRow("About & sources", onOpenSources)
                NavRow("Design system preview", onOpenDesignSystem)
            }
        }
        SnackbarHost(snackbar, Modifier.align(Alignment.BottomCenter))
    }

    when (dialog) {
        "name" ->
            TextDialog("What should we call you?", s.name.orEmpty(), KeyboardType.Text, onDismiss = { dialog = null }) {
                viewModel.setName(it)
                dialog = null
            }

        "height" ->
            TextDialog("Height (cm)", s.heightCm?.toInt()?.toString().orEmpty(), KeyboardType.Number, onDismiss = { dialog = null }) {
                it.toDoubleOrNull()?.takeIf { cm -> cm in 50.0..260.0 }?.let(viewModel::setHeight)
                dialog = null
            }

        "passphrase" -> PassphraseDialog(onDismiss = { dialog = null }) {
            viewModel.setPassphraseAndBackup(it)
            dialog = null
        }

        "restore" ->
            TextDialog(
                "Backup passphrase",
                "",
                KeyboardType.Password,
                secret = true,
                note = "Restoring replaces everything currently on this phone.",
                onDismiss = { dialog = null }
            ) {
                viewModel.restore(it.toCharArray())
                dialog = null
            }

        "delete" -> DeleteDialog(onDismiss = { dialog = null }) { alsoDrive ->
            viewModel.deleteAll(alsoDrive)
            dialog = null
        }
    }
}

@Composable
private fun TextDialog(
    title: String,
    initial: String,
    keyboard: KeyboardType,
    onDismiss: () -> Unit,
    secret: Boolean = false,
    note: String? = null,
    onSave: (String) -> Unit
) {
    var text by remember { mutableStateOf(initial) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                note?.let { Text(it, style = MaterialTheme.typography.bodyMedium) }
                if (secret) {
                    PassphraseField("Passphrase", { text = it })
                } else {
                    OutlinedTextField(text, { text = it }, singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = keyboard))
                }
            }
        },
        confirmButton = { TextButton(onClick = { onSave(text) }) { Text("OK") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

@Composable
private fun PassphraseDialog(onDismiss: () -> Unit, onSave: (CharArray) -> Unit) {
    var a by remember { mutableStateOf("") }
    var b by remember { mutableStateOf("") }
    val ok = a.length >= 8 && a == b
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Backup passphrase") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                Text(
                    "Your backup is encrypted with this passphrase before it leaves the phone. You'll need it to restore on a new phone. " +
                        "Ember can't recover it if you forget it.",
                    style = MaterialTheme.typography.bodyMedium
                )
                PassphraseField("Passphrase (8+ characters)", { a = it })
                PassphraseField("Repeat it", { b = it })
            }
        },
        confirmButton = { TextButton(onClick = { onSave(a.toCharArray()) }, enabled = ok) { Text("Save & back up") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

@Composable
private fun DeleteDialog(onDismiss: () -> Unit, onConfirm: (Boolean) -> Unit) {
    var alsoDrive by remember { mutableStateOf(false) }
    var typed by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Delete all data?") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                Text(
                    "This permanently deletes every fast, log, badge, goal and setting on this phone. Entries already shared with " +
                        "Health Connect stay in Health Connect.",
                    style = MaterialTheme.typography.bodyMedium
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(alsoDrive, { alsoDrive = it })
                    Text("Also delete my Google Drive backup")
                }
                OutlinedTextField(typed, { typed = it }, label = { Text("Type DELETE to confirm") }, singleLine = true)
            }
        },
        confirmButton = {
            TextButton(onClick = { onConfirm(alsoDrive) }, enabled = typed.trim().equals("DELETE", ignoreCase = true)) {
                Text("Delete everything", color = MaterialTheme.colorScheme.error)
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}
