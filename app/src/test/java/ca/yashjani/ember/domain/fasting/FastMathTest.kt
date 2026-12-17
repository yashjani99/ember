package ca.yashjani.ember.domain.fasting

import ca.yashjani.ember.core.time.toClockString
import ca.yashjani.ember.core.time.toShortString
import ca.yashjani.ember.core.time.toSpokenString
import ca.yashjani.ember.testing.fast
import java.time.Duration
import java.time.LocalDateTime
import java.time.ZoneId
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class FastMathTest {
    private val toronto = ZoneId.of("America/Toronto")

    @Test
    fun `fast across spring-forward DST shows true elapsed hours`() {
        // 2026-03-08 02:00 local clocks jump to 03:00. Wall clock says 16h, real time is 15h.
        val start = LocalDateTime.parse("2026-03-07T22:00").atZone(toronto).toInstant()
        val now = LocalDateTime.parse("2026-03-08T14:00").atZone(toronto).toInstant()
        val elapsed = FastMath.elapsed(start, now)
        assertEquals(Duration.ofHours(15), elapsed)
        assertEquals("15:00:00", elapsed.toClockString())
    }

    @Test
    fun `fast across fall-back DST shows true elapsed hours`() {
        // 2026-11-01 02:00 local clocks fall back to 01:00. Wall clock says 16h, real time is 17h.
        val start = LocalDateTime.parse("2026-10-31T22:00").atZone(toronto).toInstant()
        val now = LocalDateTime.parse("2026-11-01T14:00").atZone(toronto).toInstant()
        assertEquals(Duration.ofHours(17), FastMath.elapsed(start, now))
    }

    @Test
    fun `elapsed does not depend on the device time zone`() {
        val f = fast("2026-06-01T00:00:00Z", "2026-06-01T16:30:00Z")
        assertEquals(Duration.ofMinutes(16 * 60 + 30), f.duration(f.endAt!!))
    }

    @Test
    fun `progress and remaining`() {
        val elapsed = Duration.ofHours(12)
        assertEquals(0.75f, FastMath.progress(elapsed, 16 * 60), 0.0001f)
        assertEquals(Duration.ofHours(4), FastMath.remaining(elapsed, 16 * 60))
        assertEquals(Duration.ZERO, FastMath.remaining(Duration.ofHours(20), 16 * 60))
    }

    @Test
    fun `clock never goes negative and handles more than a day`() {
        assertEquals("00:00:00", Duration.ofSeconds(-5).toClockString())
        assertEquals("36:00:05", Duration.ofSeconds(36 * 3600 + 5).toClockString())
    }

    @Test
    fun `short and spoken strings`() {
        assertEquals("14h 20m", Duration.ofMinutes(860).toShortString())
        assertEquals("45m", Duration.ofMinutes(45).toShortString())
        assertEquals("14 hours 20 minutes", Duration.ofMinutes(860).toSpokenString())
        assertEquals("1 hour", Duration.ofMinutes(60).toSpokenString())
    }

    @Test
    fun `streak threshold is 80 percent of target`() {
        assertTrue(fast("2026-06-01T00:00:00Z", "2026-06-01T12:48:00Z").meetsStreakThreshold())
        assertFalse(fast("2026-06-01T00:00:00Z", "2026-06-01T12:47:00Z").meetsStreakThreshold())
        assertTrue(fast("2026-06-01T00:00:00Z", "2026-06-01T16:00:00Z").hitTarget())
    }
}

class ResolveClockTimeTest {
    private val zone = ZoneId.of("America/Toronto")

    @Test
    fun `a time earlier today stays today and a later time means yesterday`() {
        val now = LocalDateTime.parse("2026-06-02T01:00").atZone(zone).toInstant()
        assertEquals(
            LocalDateTime.parse("2026-06-02T00:30").atZone(zone).toInstant(),
            ca.yashjani.ember.feature.home.resolveClockTime(java.time.LocalTime.of(0, 30), now, zone)
        )
        assertEquals(
            LocalDateTime.parse("2026-06-01T20:00").atZone(zone).toInstant(),
            ca.yashjani.ember.feature.home.resolveClockTime(java.time.LocalTime.of(20, 0), now, zone)
        )
    }
}
