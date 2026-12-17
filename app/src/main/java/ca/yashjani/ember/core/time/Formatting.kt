package ca.yashjani.ember.core.time

import java.time.Duration
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.util.Locale

/** "HH:MM:SS" with hours allowed past 24 (a 36h fast shows 36:00:00). Negative durations show 00:00:00. */
fun Duration.toClockString(): String {
    val total = seconds.coerceAtLeast(0)
    return String.format(Locale.ROOT, "%02d:%02d:%02d", total / 3600, (total % 3600) / 60, total % 60)
}

/** Compact "14h 20m" / "45m". */
fun Duration.toShortString(): String {
    val minutes = toMinutes().coerceAtLeast(0)
    val h = minutes / 60
    val m = minutes % 60
    return when {
        h == 0L -> "${m}m"
        m == 0L -> "${h}h"
        else -> "${h}h ${m}m"
    }
}

/** Screen-reader friendly "14 hours 20 minutes". */
fun Duration.toSpokenString(): String {
    val minutes = toMinutes().coerceAtLeast(0)
    val h = minutes / 60
    val m = minutes % 60
    val hours = if (h == 1L) "1 hour" else "$h hours"
    val mins = if (m == 1L) "1 minute" else "$m minutes"
    return when {
        h == 0L -> mins
        m == 0L -> hours
        else -> "$hours $mins"
    }
}

fun minutesToHoursLabel(minutes: Int): String {
    val hours = minutes / 60
    val rest = minutes % 60
    return if (rest == 0) "${hours}h" else "${hours}h ${rest}m"
}

private val timeFormatter = DateTimeFormatter.ofLocalizedTime(FormatStyle.SHORT)
private val dayTimeFormatter = DateTimeFormatter.ofPattern("EEE, MMM d · h:mm a")
private val dateFormatter = DateTimeFormatter.ofPattern("EEE, MMM d")

fun Instant.formatTime(zone: ZoneId): String = timeFormatter.format(atZone(zone))

fun Instant.formatDayTime(zone: ZoneId): String = dayTimeFormatter.format(atZone(zone))

fun Instant.formatDate(zone: ZoneId): String = dateFormatter.format(atZone(zone))
