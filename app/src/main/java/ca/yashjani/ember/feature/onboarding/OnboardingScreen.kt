package ca.yashjani.ember.feature.onboarding

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.health.connect.client.PermissionController
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import ca.yashjani.ember.R
import ca.yashjani.ember.core.designsystem.component.ButtonVariant
import ca.yashjani.ember.core.designsystem.component.Confetti
import ca.yashjani.ember.core.designsystem.component.PrimaryButton
import ca.yashjani.ember.core.designsystem.theme.EmberTheme
import ca.yashjani.ember.core.designsystem.theme.Spacing
import ca.yashjani.ember.core.time.minutesToHoursLabel
import ca.yashjani.ember.data.settings.Experience
import ca.yashjani.ember.data.settings.UserSettings
import ca.yashjani.ember.data.settings.WeightUnit
import ca.yashjani.ember.domain.fasting.FastingPreset
import ca.yashjani.ember.feature.common.PassphraseField
import ca.yashjani.ember.feature.common.SwitchRow
import ca.yashjani.ember.feature.common.TimePickerDialog
import ca.yashjani.ember.feature.common.rememberPermissionState
import ca.yashjani.ember.feature.home.PresetCard
import java.time.format.DateTimeFormatter

private val SAFETY =
    listOf(
        "I'm pregnant or breastfeeding",
        "I have diabetes or take medication that lowers blood sugar",
        "I've had an eating disorder",
        "I'm under 18"
    )

private val timeFmt = DateTimeFormatter.ofPattern("h:mm a")

@Composable
fun OnboardingScreen(viewModel: OnboardingViewModel = hiltViewModel()) {
    val settings by viewModel.settingsState.collectAsStateWithLifecycle()
    val draft by viewModel.draft.collectAsStateWithLifecycle()
    val busy by viewModel.busy.collectAsStateWithLifecycle()
    val s = settings ?: return
    val step = viewModel.step(s)
    val reduceMotion = EmberTheme.reduceMotion
    val snackbar = remember { SnackbarHostState() }
    val consent =
        rememberLauncherForActivityResult(ActivityResultContracts.StartIntentSenderForResult()) { viewModel.onConsentResult(it.data) }
    LaunchedEffect(viewModel) {
        viewModel.events.collect { e ->
            when (e) {
                is OnboardingEvent.Message -> snackbar.showSnackbar(e.text)
                is OnboardingEvent.Consent -> consent.launch(IntentSenderRequest.Builder(e.auth.intent.intentSender).build())
            }
        }
    }
    BackHandler(enabled = step != Step.WELCOME) { viewModel.back(step) }

    Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).safeDrawingPadding()) {
        Column(Modifier.fillMaxSize().padding(horizontal = Spacing.xl)) {
            TopBar(step, onBack = { viewModel.back(step) }, onSkip = { viewModel.next(step) })
            if (busy) LinearProgressIndicator(Modifier.fillMaxWidth())
            AnimatedContent(
                targetState = step,
                transitionSpec = {
                    if (reduceMotion) {
                        fadeIn() togetherWith fadeOut()
                    } else {
                        val forward = targetState.ordinal > initialState.ordinal
                        (slideInHorizontally { if (forward) it / 2 else -it / 2 } + fadeIn()) togetherWith
                            (slideOutHorizontally { if (forward) -it / 2 else it / 2 } + fadeOut())
                    }
                },
                label = "onboarding",
                modifier = Modifier.weight(1f)
            ) { current ->
                Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(vertical = Spacing.lg)) {
                    StepContent(current, s, draft, viewModel)
                }
            }
        }
        SnackbarHost(snackbar, Modifier.align(Alignment.BottomCenter))
    }
}

@Composable
private fun TopBar(step: Step, onBack: () -> Unit, onSkip: () -> Unit) {
    val skippable = step in setOf(Step.NAME, Step.SAFETY, Step.TRACK, Step.HEIGHT, Step.GOAL, Step.PERMISSIONS, Step.BACKUP, Step.LOCK)
    Row(Modifier.fillMaxWidth().padding(top = Spacing.sm), verticalAlignment = Alignment.CenterVertically) {
        if (step != Step.WELCOME && step != Step.DONE) {
            IconButton(onClick = onBack) { Icon(painterResource(R.drawable.ic_back), contentDescription = "Back") }
        } else {
            Spacer(Modifier.size(48.dp))
        }
        // Progress dots.
        Row(
            Modifier.weight(1f).semantics { contentDescription = "Step ${step.ordinal + 1} of ${Step.entries.size}" },
            horizontalArrangement = Arrangement.Center
        ) {
            Step.entries.forEach { s ->
                val active = s.ordinal <= step.ordinal
                Box(
                    Modifier
                        .padding(2.dp)
                        .size(if (s == step) 10.dp else 6.dp)
                        .clip(CircleShape)
                        .background(if (active) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant)
                )
            }
        }
        if (skippable) TextButton(onClick = onSkip) { Text("Skip") } else Spacer(Modifier.size(48.dp))
    }
}

@Composable
private fun Title(text: String, sub: String? = null) {
    Text(text, style = MaterialTheme.typography.headlineMedium)
    sub?.let {
        Spacer(Modifier.height(Spacing.sm))
        Text(it, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
    Spacer(Modifier.height(Spacing.xl))
}

@Composable
private fun ColumnScope.Continue(text: String = "Continue", enabled: Boolean = true, onClick: () -> Unit) {
    Spacer(Modifier.weight(1f))
    Spacer(Modifier.height(Spacing.xl))
    PrimaryButton(text, onClick, Modifier.fillMaxWidth(), enabled = enabled)
}

@Composable
private fun ColumnScope.StepContent(step: Step, s: UserSettings, draft: Draft, vm: OnboardingViewModel) {
    val next = { vm.next(step) }
    when (step) {
        Step.WELCOME -> {
            val scale = remember { Animatable(0.4f) }
            val reduce = EmberTheme.reduceMotion
            LaunchedEffect(Unit) {
                if (reduce) scale.snapTo(1f) else scale.animateTo(1f, spring(Spring.DampingRatioMediumBouncy, Spring.StiffnessLow))
            }
            Spacer(Modifier.height(Spacing.xxl))
            Image(
                painterResource(R.drawable.splash_icon),
                contentDescription = null,
                modifier =
                    Modifier
                        .size(160.dp)
                        .clip(CircleShape)
                        .align(Alignment.CenterHorizontally)
                        .graphicsLayer {
                            scaleX = scale.value
                            scaleY = scale.value
                        }
            )
            Spacer(Modifier.height(Spacing.xl))
            Text(
                "Hi! Welcome to Ember.",
                style = MaterialTheme.typography.headlineLarge,
                modifier = Modifier.align(Alignment.CenterHorizontally)
            )
            Text(
                "Let's set up your fasting rhythm. It takes about a minute.",
                style = MaterialTheme.typography.bodyLarge,
                textAlign = TextAlign.Center,
                modifier = Modifier.align(Alignment.CenterHorizontally)
            )
            Continue("Let's go", onClick = next)
        }

        Step.NAME -> {
            var name by remember { mutableStateOf(s.name.orEmpty()) }
            Title("What should we call you?", "Totally optional — it's just for a friendly hello.")
            OutlinedTextField(name, { name = it }, label = { Text("Your name") }, singleLine = true, modifier = Modifier.fillMaxWidth())
            Continue {
                vm.setName(name)
                next()
            }
        }

        Step.EXPERIENCE -> {
            Title("Have you fasted before?", "We'll suggest a rhythm that fits.")
            listOf(
                Experience.NEW to ("I'm new" to "Start gently and build up."),
                Experience.SOME to ("A bit" to "I've skipped breakfast or tried 16:8."),
                Experience.EXPERIENCED to ("Experienced" to "Fasting is part of my routine.")
            ).forEach { (e, text) ->
                ChoiceCard(text.first, text.second, s.experience == e) { vm.setExperience(e) }
            }
            Continue(enabled = s.experience != null, onClick = next)
        }

        Step.RHYTHM -> {
            Title("Pick your rhythm", "The first number is hours fasting, the second is your eating window. You can change it anytime.")
            Column(verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                FastingPreset.entries.filter { it != FastingPreset.H36 }.forEach { p ->
                    PresetCard(p, selected = draft.fastMinutes == p.fastMinutes, onClick = {
                        vm.edit { it.copy(fastMinutes = p.fastMinutes) }
                    })
                }
            }
            Text(
                "Want different times on different days, or a longer fast? Build your own schedule later in Profile → Schedule.",
                style = MaterialTheme.typography.bodySmall,
                modifier = Modifier.padding(top = Spacing.sm)
            )
            Continue(onClick = next)
        }

        Step.START_TIME -> {
            var picking by remember { mutableStateOf(false) }
            val end = draft.startTime.plusMinutes(draft.fastMinutes.toLong())
            Title("When do you usually start fasting?", "Usually right after your last meal of the day.")
            Surface(onClick = { picking = true }, shape = MaterialTheme.shapes.large, color = MaterialTheme.colorScheme.primaryContainer) {
                Column(Modifier.fillMaxWidth().padding(Spacing.xl), horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(timeFmt.format(draft.startTime), style = MaterialTheme.typography.displayMedium)
                    Text("Tap to change", style = MaterialTheme.typography.labelLarge)
                }
            }
            Spacer(Modifier.height(Spacing.md))
            Text(
                "Your fast: ${timeFmt.format(draft.startTime)} → ${timeFmt.format(end)}. " +
                    "Eating window: ${timeFmt.format(end)} – ${timeFmt.format(draft.startTime)}.",
                style = MaterialTheme.typography.bodyLarge
            )
            Text(
                "Shift worker? You can set different times for each day in Profile → Schedule.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Continue(onClick = next)
            if (picking) {
                TimePickerDialog("Usual start time", draft.startTime, onDismiss = { picking = false }) { t ->
                    vm.edit { it.copy(startTime = t) }
                    picking = false
                }
            }
        }

        Step.SAFETY -> {
            Title("A quick safety check", "Tick anything that applies. This stays private and isn't saved.")
            SAFETY.forEachIndexed { i, text ->
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(i in draft.safetyFlags, { on ->
                        vm.edit {
                            it.copy(
                                safetyFlags = if (on) {
                                    it.safetyFlags + i
                                } else {
                                    it.safetyFlags -
                                        i
                                }
                            )
                        }
                    })
                    Text(text, style = MaterialTheme.typography.bodyLarge)
                }
            }
            if (draft.safetyFlags.isNotEmpty()) {
                Surface(
                    color = MaterialTheme.colorScheme.secondaryContainer,
                    shape = MaterialTheme.shapes.medium,
                    modifier = Modifier.padding(top = Spacing.md)
                ) {
                    Text(
                        "Thanks for telling us. Fasting can affect you differently, so please talk to your doctor before you start. " +
                            "You're welcome to keep going — Ember will be here.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                        modifier = Modifier.padding(Spacing.md)
                    )
                }
            }
            Continue(onClick = next)
        }

        Step.TRACK -> {
            Title("Want to track anything else?", "All optional, all quiet — no reminders, ever.")
            SwitchRow("Weight & BMI", s.trackWeight, { vm.setTracking(weight = it) })
            SwitchRow("Blood glucose", s.trackGlucose, { vm.setTracking(glucose = it) })
            SwitchRow("Blood pressure", s.trackBp, { vm.setTracking(bp = it) })
            Continue(onClick = next)
        }

        Step.HEIGHT -> {
            var unit by remember { mutableStateOf(s.weightUnit) }
            var height by remember { mutableStateOf(s.heightCm?.toInt()?.toString().orEmpty()) }
            Title("A couple of details for weight", "Height is only used to show BMI. It's never judged.")
            Row(horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                WeightUnit.entries.forEach { u ->
                    FilterChip(unit == u, { unit = u }, {
                        Text(
                            if (u ==
                                WeightUnit.KG
                            ) {
                                "Kilograms"
                            } else {
                                "Pounds"
                            }
                        )
                    })
                }
            }
            Spacer(Modifier.height(Spacing.md))
            OutlinedTextField(
                height,
                { height = it },
                label = { Text("Height in cm (optional)") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                modifier = Modifier.fillMaxWidth()
            )
            val cm = height.toDoubleOrNull()
            cm?.let {
                Text("≈ ${(it / 2.54 / 12).toInt()} ft ${((it / 2.54) % 12).toInt()} in", style = MaterialTheme.typography.bodySmall)
            }
            Continue(enabled = height.isBlank() || (cm != null && cm in 50.0..260.0)) {
                vm.setHeight(cm, unit)
                next()
            }
        }

        Step.GOAL -> {
            val suggested = vm.suggestedWeeklyHours(draft.fastMinutes)
            val hours = draft.weeklyHours ?: suggested
            Title(
                "Set a weekly goal?",
                "Based on ${minutesToHoursLabel(draft.fastMinutes)} fasts, about $suggested hours a week is a good target."
            )
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.md)) {
                PrimaryButton("−", { vm.edit { it.copy(weeklyHours = (hours - 5).coerceAtLeast(5)) } }, variant = ButtonVariant.Secondary)
                Text("$hours h / week", style = MaterialTheme.typography.headlineMedium)
                PrimaryButton("+", { vm.edit { it.copy(weeklyHours = (hours + 5).coerceAtMost(160)) } }, variant = ButtonVariant.Secondary)
            }
            Continue("Set goal") {
                vm.edit { it.copy(weeklyHours = hours) }
                next()
            }
        }

        Step.PERMISSIONS -> {
            val permissions = rememberPermissionState()
            val hc = rememberLauncherForActivityResult(PermissionController.createRequestPermissionResultContract()) { }
            Title("A few permissions", "Each one is optional, and here's exactly why we'd like it.")
            PermissionRow(
                "Notifications",
                "So we can tell you when your eating window opens and closes.",
                permissions.notifications,
                permissions.requestNotifications
            )
            PermissionRow(
                "Precise alarms",
                "So alerts arrive on the minute instead of a little late.",
                permissions.exactAlarms,
                permissions.openExactAlarmSettings
            )
            if (s.tracksAnyLog && vm.healthConnect.isAvailable) {
                PermissionRow(
                    "Health Connect",
                    "To share the logs you turned on with your other health apps.",
                    s.healthConnectEnabled
                ) {
                    vm.enableHealthConnect()
                    hc.launch(vm.healthConnect.permissionsFor(s.copy(healthConnectEnabled = true)))
                }
            }
            Continue(onClick = next)
        }

        Step.BACKUP -> {
            var dialog by remember { mutableStateOf<String?>(null) }
            Title("Back up to Google Drive?", "Encrypted with a passphrase only you know, saved in a private app folder in your own Drive.")
            PrimaryButton("Connect now", { dialog = "setup" }, Modifier.fillMaxWidth(), variant = ButtonVariant.Secondary)
            Spacer(Modifier.height(Spacing.sm))
            PrimaryButton("Restore an existing backup", { dialog = "restore" }, Modifier.fillMaxWidth(), variant = ButtonVariant.Quiet)
            if (s.backupEnabled) {
                Text(
                    "Backup is on ✓",
                    style = MaterialTheme.typography.titleMedium,
                    color = EmberTheme.colors.success,
                    modifier = Modifier.padding(top = Spacing.md)
                )
            }
            Continue(if (s.backupEnabled) "Continue" else "Maybe later", onClick = next)
            when (dialog) {
                "setup" -> PassphraseDialog(confirm = true, onDismiss = { dialog = null }) {
                    vm.setUpBackup(it)
                    dialog = null
                }

                "restore" -> PassphraseDialog(confirm = false, onDismiss = { dialog = null }) {
                    vm.restore(it)
                    dialog = null
                }
            }
        }

        Step.LOCK -> {
            Title("Lock Ember?", "Ask for your fingerprint, face or PIN when opening the app, and hide it in Recents.")
            PrimaryButton(
                if (s.appLockEnabled) "App lock is on ✓" else "Turn on app lock",
                {
                    vm.setAppLock(!s.appLockEnabled)
                },
                Modifier.fillMaxWidth(),
                variant = ButtonVariant.Secondary
            )
            Continue(if (s.appLockEnabled) "Continue" else "Maybe later", onClick = next)
        }

        Step.DONE -> {
            Box(Modifier.fillMaxWidth().height(320.dp)) {
                Confetti(key = "done")
                Column(Modifier.align(Alignment.Center), horizontalAlignment = Alignment.CenterHorizontally) {
                    Image(
                        painterResource(R.drawable.splash_icon),
                        contentDescription = null,
                        modifier = Modifier.size(120.dp).clip(CircleShape)
                    )
                    Spacer(Modifier.height(Spacing.lg))
                    Text(
                        "You're all set${s.name?.let {
                            ", $it"
                        } ?: ""}!",
                        style = MaterialTheme.typography.headlineLarge,
                        textAlign = TextAlign.Center
                    )
                    Text(
                        "Your ${minutesToHoursLabel(draft.fastMinutes)} rhythm starts at ${timeFmt.format(draft.startTime)}.",
                        style = MaterialTheme.typography.bodyLarge,
                        textAlign = TextAlign.Center
                    )
                }
            }
            Continue("Take me home", onClick = { vm.finish() })
        }
    }
}

@Composable
private fun ChoiceCard(title: String, body: String, selected: Boolean, onClick: () -> Unit) {
    Surface(
        onClick = onClick,
        shape = MaterialTheme.shapes.large,
        color = if (selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerLow,
        modifier = Modifier.fillMaxWidth().padding(vertical = Spacing.xs)
    ) {
        Column(Modifier.padding(Spacing.lg)) {
            Text(title, style = MaterialTheme.typography.titleLarge)
            Text(body, style = MaterialTheme.typography.bodyMedium)
        }
    }
}

@Composable
private fun PermissionRow(title: String, why: String, granted: Boolean, onRequest: () -> Unit) {
    Row(Modifier.fillMaxWidth().padding(vertical = Spacing.sm), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f).padding(end = Spacing.md)) {
            Text(title, style = MaterialTheme.typography.titleMedium)
            Text(why, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        if (granted) {
            Text("On ✓", style = MaterialTheme.typography.labelLarge, color = EmberTheme.colors.success)
        } else {
            PrimaryButton("Allow", onRequest, variant = ButtonVariant.Secondary)
        }
    }
}

@Composable
private fun PassphraseDialog(confirm: Boolean, onDismiss: () -> Unit, onSave: (CharArray) -> Unit) {
    var a by remember { mutableStateOf("") }
    var b by remember { mutableStateOf("") }
    val ok = if (confirm) a.length >= 8 && a == b else a.isNotEmpty()
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (confirm) "Choose a backup passphrase" else "Backup passphrase") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                if (confirm) {
                    Text(
                        "You'll need it to restore on a new phone. Ember can't recover it if you forget it.",
                        style = MaterialTheme.typography.bodyMedium
                    )
                }
                PassphraseField("Passphrase", { a = it })
                if (confirm) {
                    PassphraseField("Repeat it", { b = it })
                }
            }
        },
        confirmButton = {
            TextButton(onClick = { onSave(a.toCharArray()) }, enabled = ok) { Text(if (confirm) "Save & back up" else "Restore") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}
