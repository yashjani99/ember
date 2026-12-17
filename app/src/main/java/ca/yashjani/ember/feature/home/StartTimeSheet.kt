package ca.yashjani.ember.feature.home

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import ca.yashjani.ember.core.designsystem.component.ButtonVariant
import ca.yashjani.ember.core.designsystem.component.DateTimePickerDialog
import ca.yashjani.ember.core.designsystem.component.LogEntrySheet
import ca.yashjani.ember.core.designsystem.component.PrimaryButton
import ca.yashjani.ember.core.designsystem.theme.EmberTheme
import ca.yashjani.ember.core.designsystem.theme.Spacing
import ca.yashjani.ember.core.time.formatDayTime
import ca.yashjani.ember.core.time.minutesToHoursLabel
import ca.yashjani.ember.core.time.toShortString
import ca.yashjani.ember.feature.common.TimePickerDialog
import java.time.Duration
import java.time.Instant
import java.time.LocalTime
import java.time.ZoneId

/**
 * "My fast started earlier": pick how long ago (quick chips) or the exact clock time, and the
 * already-fasted part counts toward the goal straight away.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun StartTimeSheet(
    title: String,
    now: Instant,
    zone: ZoneId,
    targetMinutes: Int,
    onDismiss: () -> Unit,
    onConfirm: (Instant) -> Unit,
    initial: Instant? = null
) {
    var start by remember { mutableStateOf(initial ?: now.minus(Duration.ofHours(1))) }
    var pickTime by remember { mutableStateOf(false) }
    var pickDay by remember { mutableStateOf(false) }
    val done = Duration.between(start, now)
    val valid = !start.isAfter(now)

    LogEntrySheet(title = title, onDismiss = onDismiss, onSave = { onConfirm(start) }, saveEnabled = valid, saveLabel = "Save start time") {
        Text("How long ago did you start?", style = MaterialTheme.typography.titleMedium)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
            listOf(30L, 60L, 120L, 180L, 240L, 300L, 360L, 480L, 600L, 720L).forEach { minutes ->
                val chip = now.minus(Duration.ofMinutes(minutes))
                FilterChip(
                    selected = Duration.between(start, chip).abs().toMinutes() < 1,
                    onClick = { start = chip },
                    label = { Text(if (minutes < 60) "${minutes}m ago" else "${minutes / 60}h ago") }
                )
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
            PrimaryButton("Pick a time", { pickTime = true }, variant = ButtonVariant.Secondary)
            PrimaryButton("Different day…", { pickDay = true }, variant = ButtonVariant.Quiet)
        }
        Text("Started ${start.formatDayTime(zone)}", style = MaterialTheme.typography.titleLarge)
        Text(
            if (valid) {
                "${done.toShortString()} already done toward your ${minutesToHoursLabel(targetMinutes)} goal."
            } else {
                "That's in the future — pick an earlier time."
            },
            style = MaterialTheme.typography.bodyMedium,
            color = if (valid) EmberTheme.colors.success else MaterialTheme.colorScheme.error
        )
    }

    if (pickTime) {
        TimePickerDialog(
            title = "Started at",
            initial = start.atZone(zone).toLocalTime(),
            onDismiss = { pickTime = false },
            onConfirm = { time ->
                start = resolveClockTime(time, now, zone)
                pickTime = false
            }
        )
    }
    if (pickDay) {
        DateTimePickerDialog("When did you start?", start, zone, onDismiss = { pickDay = false }, onConfirm = {
            start = it
            pickDay = false
        })
    }
}

/** A clock time today, or yesterday if that time hasn't happened yet today (e.g. "8 pm" picked at 1 am). */
fun resolveClockTime(time: LocalTime, now: Instant, zone: ZoneId): Instant {
    val date = now.atZone(zone).toLocalDate()
    val today = date.atTime(time).atZone(zone).toInstant()
    return if (today.isAfter(now)) date.minusDays(1).atTime(time).atZone(zone).toInstant() else today
}
