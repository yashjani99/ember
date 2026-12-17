package ca.yashjani.ember.core.designsystem.component

import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.SelectableDates
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZoneOffset

/**
 * Two-step date → time picker that returns an [Instant] in [zone]. Future dates are disabled
 * because fasts can't start or end in the future.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DateTimePickerDialog(
    title: String,
    initial: Instant,
    zone: ZoneId,
    onDismiss: () -> Unit,
    onConfirm: (Instant) -> Unit,
    allowFuture: Boolean = false
) {
    val initialLocal = initial.atZone(zone)
    var pickedDate by remember { mutableStateOf<LocalDate?>(null) }
    val today = LocalDate.now(zone)

    if (pickedDate == null) {
        val dateState =
            rememberDatePickerState(
                initialSelectedDateMillis = initialLocal.toLocalDate().atStartOfDay(
                    ZoneOffset.UTC
                ).toInstant().toEpochMilli(),
                selectableDates =
                    object : SelectableDates {
                        override fun isSelectableDate(utcTimeMillis: Long): Boolean = allowFuture ||
                            !Instant.ofEpochMilli(utcTimeMillis).atZone(ZoneOffset.UTC).toLocalDate().isAfter(today)
                    }
            )
        DatePickerDialog(
            onDismissRequest = onDismiss,
            confirmButton = {
                TextButton(onClick = {
                    dateState.selectedDateMillis?.let {
                        pickedDate = Instant.ofEpochMilli(it).atZone(ZoneOffset.UTC).toLocalDate()
                    }
                }) { Text("Next") }
            },
            dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
        ) {
            DatePicker(state = dateState, title = { Text(title, modifier = androidx.compose.ui.Modifier) })
        }
    } else {
        val timeState = rememberTimePickerState(initialLocal.hour, initialLocal.minute)
        AlertDialog(
            onDismissRequest = onDismiss,
            title = { Text(title) },
            text = { TimePicker(state = timeState) },
            confirmButton = {
                TextButton(onClick = {
                    val date = pickedDate ?: return@TextButton
                    onConfirm(date.atTime(LocalTime.of(timeState.hour, timeState.minute)).atZone(zone).toInstant())
                }) { Text("Save") }
            },
            dismissButton = { TextButton(onClick = { pickedDate = null }) { Text("Back") } }
        )
    }
}
