package ca.yashjani.ember.domain.fasting

import java.time.DayOfWeek
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId

enum class WindowEventType { WINDOW_CLOSES, WINDOW_OPENS }

/** "Eating window closes" = your fast is due to start; "opens" = it's due to end. */
data class WindowEvent(val type: WindowEventType, val at: Instant)

object ScheduleCalculator {
    /**
     * Upcoming eating-window events strictly after [from], soonest first. A fast that starts at
     * 20:00 and lasts 16h closes the window at 20:00 and reopens it at 12:00 the next day. Start
     * times are local wall-clock times; a time that falls in a DST gap moves forward (Java's rule),
     * and the fast length is always real elapsed time.
     */
    fun upcomingEvents(
        startTimes: Map<DayOfWeek, LocalTime>,
        fastMinutes: Int,
        from: Instant,
        zone: ZoneId,
        days: Int = 8
    ): List<WindowEvent> {
        if (startTimes.isEmpty() || fastMinutes <= 0) return emptyList()
        val today = from.atZone(zone).toLocalDate()
        // Start a few days back so a long fast that began earlier still yields its "opens" event.
        val firstDay = today.minusDays(2)
        return (0 until days + 2)
            .map { firstDay.plusDays(it.toLong()) }
            .flatMap { day -> eventsFor(day, startTimes, fastMinutes, zone) }
            .filter { it.at.isAfter(from) }
            .sortedBy { it.at }
    }

    fun nextEvent(startTimes: Map<DayOfWeek, LocalTime>, fastMinutes: Int, from: Instant, zone: ZoneId): WindowEvent? =
        upcomingEvents(startTimes, fastMinutes, from, zone).firstOrNull()

    private fun eventsFor(day: LocalDate, startTimes: Map<DayOfWeek, LocalTime>, fastMinutes: Int, zone: ZoneId): List<WindowEvent> {
        val time = startTimes[day.dayOfWeek] ?: return emptyList()
        val start = day.atTime(time).atZone(zone).toInstant()
        return listOf(
            WindowEvent(WindowEventType.WINDOW_CLOSES, start),
            WindowEvent(WindowEventType.WINDOW_OPENS, start.plus(Duration.ofMinutes(fastMinutes.toLong())))
        )
    }

    /** Long-fast check-ins (plan §2.7): at 24h, then every 12h. Returns the next one after [now]. */
    fun nextCheckIn(fastStart: Instant, now: Instant): Instant {
        val first = fastStart.plus(Duration.ofHours(24))
        if (first.isAfter(now)) return first
        val sinceFirst = Duration.between(first, now).toMinutes()
        val steps = sinceFirst / (12 * 60) + 1
        return first.plus(Duration.ofHours(12 * steps))
    }
}
