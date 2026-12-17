package ca.yashjani.ember.domain.fasting

import ca.yashjani.ember.domain.fasting.WindowEventType.WINDOW_CLOSES
import ca.yashjani.ember.domain.fasting.WindowEventType.WINDOW_OPENS
import java.time.DayOfWeek
import java.time.Duration
import java.time.Instant
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ScheduleCalculatorTest {
    private val zone = ZoneId.of("America/Toronto")

    private fun local(s: String): Instant = LocalDateTime.parse(s).atZone(zone).toInstant()

    private val everyDay8pm = DayOfWeek.entries.associateWith { LocalTime.of(20, 0) }

    @Test
    fun `16-8 at 8pm closes at 8pm and opens at noon next day`() {
        // Wednesday 2026-06-03 10:00.
        val events = ScheduleCalculator.upcomingEvents(everyDay8pm, 16 * 60, local("2026-06-03T10:00"), zone)
        assertEquals(local("2026-06-03T12:00"), events[0].at)
        assertEquals(WINDOW_OPENS, events[0].type)
        assertEquals(local("2026-06-03T20:00"), events[1].at)
        assertEquals(WINDOW_CLOSES, events[1].type)
    }

    @Test
    fun `events are strictly after now and sorted`() {
        val now = local("2026-06-03T20:00")
        val events = ScheduleCalculator.upcomingEvents(everyDay8pm, 16 * 60, now, zone)
        assertTrue(events.all { it.at.isAfter(now) })
        assertEquals(events.sortedBy { it.at }, events)
    }

    @Test
    fun `per-day times for shift work and rest days`() {
        val times = mapOf(DayOfWeek.MONDAY to LocalTime.of(6, 0), DayOfWeek.FRIDAY to LocalTime.of(22, 0))
        // Sunday 2026-06-07 12:00 -> next is Monday 06:00 close.
        val next = ScheduleCalculator.nextEvent(times, 14 * 60, local("2026-06-07T12:00"), zone)!!
        assertEquals(WINDOW_CLOSES, next.type)
        assertEquals(local("2026-06-08T06:00"), next.at)
    }

    @Test
    fun `a long fast started earlier still reports its opening`() {
        val times = mapOf(DayOfWeek.MONDAY to LocalTime.of(20, 0))
        // 36h from Monday 20:00 opens Wednesday 08:00; ask on Tuesday.
        val next = ScheduleCalculator.nextEvent(times, 36 * 60, local("2026-06-09T12:00"), zone)!!
        assertEquals(WINDOW_OPENS, next.type)
        assertEquals(local("2026-06-10T08:00"), next.at)
    }

    @Test
    fun `fast length is real time across DST`() {
        // Spring forward 2026-03-08: 8pm Saturday + 16h real time = 1pm Sunday wall clock.
        val times = mapOf(DayOfWeek.SATURDAY to LocalTime.of(20, 0))
        val events = ScheduleCalculator.upcomingEvents(times, 16 * 60, local("2026-03-07T21:00"), zone)
        assertEquals(local("2026-03-08T13:00"), events.first { it.type == WINDOW_OPENS }.at)
    }

    @Test
    fun `no times means no alerts`() {
        assertNull(ScheduleCalculator.nextEvent(emptyMap(), 16 * 60, Instant.now(), zone))
    }

    @Test
    fun `check-ins at 24h then every 12h`() {
        val start = Instant.parse("2026-06-01T00:00:00Z")
        assertEquals(start.plus(Duration.ofHours(24)), ScheduleCalculator.nextCheckIn(start, start.plusSeconds(3600)))
        assertEquals(start.plus(Duration.ofHours(36)), ScheduleCalculator.nextCheckIn(start, start.plus(Duration.ofHours(24))))
        assertEquals(start.plus(Duration.ofHours(48)), ScheduleCalculator.nextCheckIn(start, start.plus(Duration.ofHours(40))))
    }
}
