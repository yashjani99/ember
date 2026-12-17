package ca.yashjani.ember.feature.home

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import ca.yashjani.ember.R
import ca.yashjani.ember.core.designsystem.component.ButtonVariant
import ca.yashjani.ember.core.designsystem.component.PrimaryButton
import ca.yashjani.ember.core.designsystem.component.ProgressRing
import ca.yashjani.ember.core.designsystem.component.StageCard
import ca.yashjani.ember.core.designsystem.component.StageCardState
import ca.yashjani.ember.core.designsystem.component.TimerText
import ca.yashjani.ember.core.designsystem.theme.Spacing
import ca.yashjani.ember.core.designsystem.theme.TimerTextStyle
import ca.yashjani.ember.core.time.formatDayTime
import ca.yashjani.ember.core.time.formatTime
import ca.yashjani.ember.core.time.minutesToHoursLabel
import ca.yashjani.ember.core.time.toClockString
import ca.yashjani.ember.core.time.toShortString
import ca.yashjani.ember.core.time.toSpokenString
import ca.yashjani.ember.domain.fasting.duration
import ca.yashjani.ember.domain.stages.Stage
import ca.yashjani.ember.feature.onboarding.TourKeys
import ca.yashjani.ember.feature.onboarding.tourTarget
import ca.yashjani.ember.feature.stages.stageIllustration
import java.time.Duration
import java.time.LocalTime

const val HOME_RING_TAG = "home_ring"
const val HOME_PRIMARY_BUTTON_TAG = "home_primary_button"
const val HOME_STAGE_CARD_TAG = "home_stage_card"

@Composable
fun HomeScreen(
    onOpenStages: (stageNumber: Int?) -> Unit,
    onOpenSchedules: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: HomeViewModel = hiltViewModel(),
    extraContent: @Composable () -> Unit = {}
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val haptics = LocalHapticFeedback.current
    val snackbar = remember { SnackbarHostState() }
    var confirmEnd by rememberSaveable { mutableStateOf(false) }
    var pickStart by rememberSaveable { mutableStateOf(false) }
    var pickBackdate by rememberSaveable { mutableStateOf(false) }
    var showRhythms by rememberSaveable { mutableStateOf(false) }

    var reachedStage by remember { mutableStateOf<Stage?>(null) }
    LaunchedEffect(viewModel) { viewModel.messages.collect { snackbar.showSnackbar(it) } }
    LaunchedEffect(viewModel) { viewModel.stageReached.collect { reachedStage = it } }

    Box(modifier.fillMaxSize()) {
        Column(
            Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = Spacing.lg)
                .padding(bottom = Spacing.xxl),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Header(name = state.name, rhythm = state.rhythmLabel, onRhythmClick = { showRhythms = true })
            Spacer(Modifier.height(Spacing.md))

            val active = state.active
            val stage = active?.stage
            ProgressRing(
                progress = active?.progress ?: 0f,
                description =
                    if (active == null) {
                        "Not fasting. Goal ${state.targetMinutes / 60} hours."
                    } else {
                        "${active.elapsed.toSpokenString()} of ${minutesToHoursLabel(
                            active.targetMinutes
                        ).replace("h", " hours")}" +
                            (stage?.let { ", Stage ${it.number}, ${it.headline}" } ?: "")
                    },
                pulseKey = stage?.number,
                modifier = Modifier.fillMaxWidth(0.88f).testTag(HOME_RING_TAG).tourTarget(TourKeys.RING)
            ) {
                RingCenter(state)
            }

            if (active != null) {
                Row(
                    Modifier.fillMaxWidth().padding(top = Spacing.sm),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    InfoPill(
                        label = "Started",
                        value = active.startAt.formatTime(state.zone),
                        onClick = { pickStart = true },
                        editable = true
                    )
                    InfoPill(label = "Goal at", value = active.goalAt.formatTime(state.zone))
                }
            }

            Spacer(Modifier.height(Spacing.lg))
            PrimaryButton(
                text = if (active == null) "Start fast" else "End fast",
                onClick = {
                    if (active == null) {
                        haptics.performHapticFeedback(HapticFeedbackType.Confirm)
                        viewModel.startFast()
                    } else if (active.reachedGoal) {
                        haptics.performHapticFeedback(HapticFeedbackType.Confirm)
                        viewModel.endFast()
                    } else {
                        confirmEnd = true
                    }
                },
                variant = if (active == null) ButtonVariant.Primary else ButtonVariant.Secondary,
                modifier = Modifier.fillMaxWidth().testTag(HOME_PRIMARY_BUTTON_TAG)
            )
            if (active == null) {
                TextButton(onClick = { pickBackdate = true }) { Text("Already fasting? Set when you started") }
            }

            Spacer(Modifier.height(Spacing.lg))
            if (stage != null) {
                StageCard(
                    number = stage.number,
                    hourLabel = stage.hourLabel,
                    title = stage.title,
                    headline = stage.headline,
                    summary = stage.summary,
                    illustration = stageIllustration(stage.number),
                    state = StageCardState.Current,
                    onClick = { onOpenStages(stage.number) },
                    modifier = Modifier.testTag(HOME_STAGE_CARD_TAG).tourTarget(TourKeys.STAGE)
                )
            } else {
                ExploreStagesCard(
                    lastFastText =
                        state.lastFast?.let { last ->
                            "Last fast: ${last.duration(
                                last.endAt!!
                            ).toShortString()} · ended ${last.endAt.formatDayTime(state.zone)}"
                        },
                    onClick = { onOpenStages(null) }
                )
            }
            extraContent()
        }
        SnackbarHost(snackbar, Modifier.align(Alignment.BottomCenter))
        StageReachedBanner(
            stage = reachedStage,
            onOpen = { reachedStage?.let { onOpenStages(it.number) } },
            onDismiss = { reachedStage = null },
            modifier = Modifier.align(Alignment.TopCenter)
        )
    }

    val active = state.active
    if (confirmEnd && active != null) {
        AlertDialog(
            onDismissRequest = { confirmEnd = false },
            title = { Text("End your fast now?") },
            text = {
                Text(
                    "You've fasted ${active.elapsed.toShortString()} of ${minutesToHoursLabel(
                        active.targetMinutes
                    )}. " +
                        "Ending early is completely fine — it still counts toward your totals."
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    confirmEnd = false
                    haptics.performHapticFeedback(HapticFeedbackType.Confirm)
                    viewModel.endFast()
                }) { Text("End fast") }
            },
            dismissButton = { TextButton(onClick = { confirmEnd = false }) { Text("Keep going") } }
        )
    }
    if (pickStart && active != null) {
        StartTimeSheet(
            title = "When did this fast start?",
            now = java.time.Instant.now(),
            zone = state.zone,
            targetMinutes = active.targetMinutes,
            initial = active.startAt,
            onDismiss = { pickStart = false },
            onConfirm = {
                pickStart = false
                viewModel.editStart(it)
            }
        )
    }
    if (pickBackdate) {
        StartTimeSheet(
            title = "Started earlier?",
            now = java.time.Instant.now(),
            zone = state.zone,
            targetMinutes = state.targetMinutes,
            onDismiss = { pickBackdate = false },
            onConfirm = {
                pickBackdate = false
                viewModel.startFastAt(it)
            }
        )
    }
    if (showRhythms) {
        RhythmSheet(
            currentMinutes = state.targetMinutes,
            onDismiss = { showRhythms = false },
            onPick = {
                showRhythms = false
                viewModel.chooseRhythm(it)
            },
            onBuildOwn = {
                showRhythms = false
                onOpenSchedules()
            }
        )
    }
}

@Composable
private fun Header(name: String?, rhythm: String, onRhythmClick: () -> Unit) {
    val greeting =
        when (LocalTime.now().hour) {
            in 5..11 -> "Good morning"
            in 12..17 -> "Good afternoon"
            in 18..23 -> "Good evening"
            else -> "Hello, night owl"
        }
    Row(Modifier.fillMaxWidth().padding(top = Spacing.lg), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(
                if (name != null) "$greeting, $name" else greeting,
                style = MaterialTheme.typography.headlineSmall
            )
            Text(
                "Let's keep the ember glowing.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Surface(
            onClick = onRhythmClick,
            shape = MaterialTheme.shapes.extraLarge,
            color = MaterialTheme.colorScheme.secondaryContainer
        ) {
            Text(
                "$rhythm ▾",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSecondaryContainer,
                modifier = Modifier.padding(horizontal = Spacing.lg, vertical = Spacing.md)
            )
        }
    }
}

@Composable
private fun RingCenter(state: HomeUiState) {
    BoxWithConstraints(contentAlignment = Alignment.Center) {
        val timerStyle = TimerTextStyle.copy(
            fontSize = (maxWidth.value * 0.125f).sp,
            lineHeight = (
                maxWidth.value *
                    0.14f
                ).sp
        )
        val active = state.active
        val scheme = MaterialTheme.colorScheme
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            if (active == null) {
                Text(
                    "READY WHEN YOU ARE",
                    style = MaterialTheme.typography.labelMedium,
                    color = scheme.onSurfaceVariant
                )
                Text(
                    minutesToHoursLabel(state.targetMinutes),
                    style = timerStyle,
                    color = scheme.onSurface
                )
                Text(
                    "${state.rhythmLabel} rhythm",
                    style = MaterialTheme.typography.bodyMedium,
                    color = scheme.onSurfaceVariant
                )
            } else {
                Text(
                    if (active.reachedGoal) "GOAL REACHED" else "FASTING",
                    style = MaterialTheme.typography.labelMedium,
                    color = if (active.reachedGoal) scheme.primary else scheme.onSurfaceVariant
                )
                TimerText(
                    active.elapsed.toClockString(),
                    style = timerStyle,
                    accessibilityText = active.elapsed.toSpokenString()
                )
                val over = active.elapsed.minus(Duration.ofMinutes(active.targetMinutes.toLong()))
                Text(
                    if (active.reachedGoal) {
                        "+${over.toShortString()} past your ${minutesToHoursLabel(active.targetMinutes)} goal"
                    } else {
                        "${active.remaining.toShortString()} to go"
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = scheme.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )
            }
        }
    }
}

@Composable
private fun InfoPill(label: String, value: String, onClick: (() -> Unit)? = null, editable: Boolean = false) {
    Column(
        Modifier
            .then(
                if (onClick !=
                    null
                ) {
                    Modifier.clickable(role = Role.Button, onClickLabel = "Edit start time", onClick = onClick)
                } else {
                    Modifier
                }
            )
            .padding(Spacing.sm),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            label.uppercase(),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(value, style = MaterialTheme.typography.titleMedium)
            if (editable) {
                Spacer(Modifier.size(Spacing.xs))
                Icon(painterResource(R.drawable.ic_edit), contentDescription = null, modifier = Modifier.size(16.dp))
            }
        }
    }
}

@Composable
private fun ExploreStagesCard(lastFastText: String?, onClick: () -> Unit) {
    Surface(
        onClick = onClick,
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        modifier = Modifier.fillMaxWidth().testTag(HOME_STAGE_CARD_TAG).tourTarget(TourKeys.STAGE)
    ) {
        Column(Modifier.padding(Spacing.lg), verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
            Text("What happens while you fast?", style = MaterialTheme.typography.titleLarge)
            Text(
                "Seven stages unlock as the hours pass — from digesting your last meal to your brain using ketones.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            if (lastFastText != null) {
                Text(
                    lastFastText,
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary
                )
            }
        }
    }
}
