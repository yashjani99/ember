package ca.yashjani.ember.domain.rewards

import ca.yashjani.ember.data.db.FastEntity
import ca.yashjani.ember.data.db.GoalEntity
import ca.yashjani.ember.data.db.GoalType
import ca.yashjani.ember.data.db.LogSource
import ca.yashjani.ember.data.db.WeightEntry
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class RewardsTest {
    private val zone = ZoneId.of("America/Toronto")

    /** A fast starting at [start] local time lasting [hours] (target 16h unless given). */
    private fun f(start: String, hours: Double, targetHours: Int = 16): FastEntity {
        val s = LocalDateTime.parse(start).atZone(zone).toInstant()
        return FastEntity(
            startAt = s,
            endAt = s.plus(Duration.ofMinutes((hours * 60).toLong())),
            targetMinutes = targetHours * 60,
            scheduleId = null,
            endedEarly = hours < targetHours,
            note = null
        )
    }

    /** Daily 16h fasts starting at 20:00 on each date in the inclusive range. */
    private fun daily(from: String, to: String, hours: Double = 16.0): List<FastEntity> {
        val out = mutableListOf<FastEntity>()
        var d = LocalDate.parse(from)
        while (!d.isAfter(LocalDate.parse(to))) {
            out += f("${d}T20:00", hours)
            d = d.plusDays(1)
        }
        return out
    }

    private fun streak(fasts: List<FastEntity>, today: String) =
        StreakCalculator.compute(fasts, LocalDate.parse(today), zone, LocalDate.parse(today).atTime(12, 0).atZone(zone).toInstant())

    @Test
    fun `midnight-spanning fasts count on the day they end`() {
        // Starts Jun 1 20:00, ends Jun 2 12:00 → counts for Jun 2.
        val r = streak(daily("2026-06-01", "2026-06-03"), "2026-06-04")
        assertEquals(3, r.current)
        assertEquals(3, r.best)
    }

    @Test
    fun `today does not break the streak before it is over`() {
        val r = streak(daily("2026-06-01", "2026-06-02"), "2026-06-04")
        // Ended Jun 2 and Jun 3; Jun 4 (today) is still open.
        assertEquals(2, r.current)
    }

    @Test
    fun `a missed day breaks the streak`() {
        val r = streak(daily("2026-06-01", "2026-06-02") + daily("2026-06-05", "2026-06-05"), "2026-06-06")
        assertEquals(1, r.current)
        assertEquals(2, r.best)
    }

    @Test
    fun `ending below 80 percent does not extend the streak`() {
        val fasts = daily("2026-06-01", "2026-06-01") + listOf(f("2026-06-02T20:00", 12.0)) // 75% of 16h
        val r = streak(fasts, "2026-06-03")
        assertEquals(1, r.best)
    }

    @Test
    fun `ending at exactly 80 percent still counts`() {
        val fasts = daily("2026-06-01", "2026-06-01") + listOf(f("2026-06-02T20:00", 12.8))
        assertEquals(2, streak(fasts, "2026-06-03").current)
    }

    @Test
    fun `a freeze earned after 7 days protects one missed day`() {
        // Counted Jun 2..Jun 8 (7 days), miss Jun 9, counted Jun 10.
        val fasts = daily("2026-06-01", "2026-06-07") + daily("2026-06-09", "2026-06-09")
        val r = streak(fasts, "2026-06-11")
        assertEquals(8, r.current)
        assertEquals(1, r.freezesUsed)
        assertEquals(0, r.freezesAvailable)
    }

    @Test
    fun `without a freeze two missed days break the streak`() {
        val fasts = daily("2026-06-01", "2026-06-07") + daily("2026-06-10", "2026-06-10")
        val r = streak(fasts, "2026-06-12")
        assertEquals(1, r.current)
        assertEquals(7, r.best)
    }

    @Test
    fun `16h fasts every other day do not keep a streak alive`() {
        // Fasts start Jun 1, 3, 5, 7 → end Jun 2, 4, 6, 8; Jun 3, 5, 7 have no fast ending.
        val fasts = listOf("01", "03", "05", "07").map { f("2026-06-${it}T20:00", 16.0) }
        val r = streak(fasts, "2026-06-09")
        assertEquals(1, r.best)
    }

    @Test
    fun `36-hour fasts keep the streak through the day in between`() {
        // Mon 20:00 → Wed 08:00, Wed 20:00 → Fri 08:00: Tue and Thu are neutral.
        val fasts = listOf(f("2026-06-01T20:00", 36.0, 36), f("2026-06-03T20:00", 36.0, 36))
        assertEquals(2, streak(fasts, "2026-06-06").current)
    }

    @Test
    fun `comeback is detected after a broken streak is rebuilt`() {
        val fasts = daily("2026-06-01", "2026-06-02") + daily("2026-06-10", "2026-06-12")
        assertTrue(streak(fasts, "2026-06-14").hadComeback)
        assertFalse(streak(daily("2026-06-01", "2026-06-05"), "2026-06-07").hadComeback)
    }

    @Test
    fun `xp is 10 per hour prorated plus a target bonus`() {
        assertEquals(160L + Xp.TARGET_BONUS, Xp.forFast(f("2026-06-01T20:00", 16.0)))
        assertEquals(125L, Xp.forFast(f("2026-06-01T20:00", 12.5)))
        // 59 minutes → 9.83 XP rounds down.
        assertEquals(9L, Xp.forFast(f("2026-06-01T20:00", 59.0 / 60)))
    }

    @Test
    fun `level curve puts level 5 at about two weeks of 16-8`() {
        val perDay = Xp.forFast(f("2026-06-01T20:00", 16.0))
        val toLevel5 = (1..4).sumOf { Xp.costOfLevel(it) }
        val days = toLevel5.toDouble() / perDay
        assertTrue("days=$days", days in 12.0..16.0)
        assertEquals(5, Xp.level(toLevel5).level)
        assertEquals(4, Xp.level(toLevel5 - 1).level)
        assertEquals("Spark", Xp.level(0).name)
        assertEquals("Bonfire", Xp.levelName(5))
        assertEquals("Phoenix II", Xp.levelName(8))
    }

    private fun input(
        fasts: List<FastEntity>,
        today: String,
        weights: List<WeightEntry> = emptyList(),
        goals: List<GoalEntity> = emptyList()
    ): RewardsInput {
        val t = LocalDate.parse(today)
        val now = t.atTime(12, 0).atZone(zone).toInstant()
        return RewardsInput(fasts, StreakCalculator.compute(fasts, t, zone, now), weights, goals, zone, t, now)
    }

    @Test
    fun `badges unlock from seeded history`() {
        val fasts = daily("2026-06-01", "2026-06-10") + listOf(f("2026-06-12T08:00", 24.0, 24))
        val earned = BadgeCatalog.earned(input(fasts, "2026-06-14"))
        assertTrue(
            earned.containsAll(
                listOf("first_fast", "first_16", "first_18", "first_20", "first_24", "fasts_10", "streak_3", "streak_7", "hours_100")
            )
        )
        assertFalse("streak_14" in earned)
        assertFalse("first_fast_36" in earned)
    }

    @Test
    fun `no badge rewards going past 24 hours`() {
        val ids = BadgeCatalog.all.map { it.id }
        assertTrue(ids.none { it.contains("36") || it.contains("48") || it.contains("72") })
    }

    @Test
    fun `early bird needs 10 fasts ending before 9am`() {
        // 20:00 + 12h = 08:00 next day.
        val early = daily("2026-06-01", "2026-06-10", hours = 12.0)
        assertTrue("early_bird" in BadgeCatalog.earned(input(early, "2026-06-20")))
        assertFalse("early_bird" in BadgeCatalog.earned(input(early.take(9), "2026-06-20")))
    }

    @Test
    fun `weight badges`() {
        val w = { d: String ->
            WeightEntry(at = LocalDate.parse(d).atTime(8, 0).atZone(zone).toInstant(), kg = 80.0, source = LogSource.MANUAL)
        }
        val four = listOf(w("2026-06-01"), w("2026-06-08"), w("2026-06-15"), w("2026-06-22"))
        val earned = BadgeCatalog.earned(input(emptyList(), "2026-06-25", weights = four))
        assertTrue("first_weight" in earned && "weight_4_weeks" in earned)
    }

    @Test
    fun `weekly goal weeks are counted only for finished weeks`() {
        // 16h every day for 5 full weeks starting Monday Jun 1 → 112h/week.
        val fasts = daily("2026-06-01", "2026-07-05")
        val goals = listOf(GoalEntity(type = GoalType.WEEKLY_HOURS, target = 100.0, active = true))
        val inp = input(fasts, "2026-07-06", goals = goals)
        assertTrue(BadgeCatalog.weeksGoalHit(inp) >= 4)
        assertTrue("goal_weeks_4" in BadgeCatalog.earned(inp))
    }

    @Test
    fun `fasted hours per day counts only the overlap`() {
        val fast = f("2026-06-01T20:00", 16.0)
        assertEquals(4.0, Weeks.fastedHoursOn(listOf(fast), LocalDate.parse("2026-06-01"), zone, Instant.now()), 0.01)
        assertEquals(12.0, Weeks.fastedHoursOn(listOf(fast), LocalDate.parse("2026-06-02"), zone, Instant.now()), 0.01)
    }
}
