package ca.yashjani.ember.domain.rewards

import ca.yashjani.ember.data.db.FastEntity
import ca.yashjani.ember.domain.fasting.FastMath
import ca.yashjani.ember.domain.fasting.hitTarget
import ca.yashjani.ember.domain.fasting.meetsStreakThreshold
import java.time.DayOfWeek
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.temporal.TemporalAdjusters
import kotlin.math.floor
import kotlin.math.pow
import kotlin.math.roundToLong

data class StreakResult(
    val current: Int,
    val best: Int,
    val freezesAvailable: Int,
    val freezesUsed: Int,
    /** A streak of 3+ was rebuilt after an earlier streak broke (for the Comeback badge). */
    val hadComeback: Boolean
)

/**
 * Streak rules (plan §6), designed to be kind:
 * - A day counts when a fast that reached ≥ 80% of its target *ended* that day (local date).
 * - Days fully inside a long fast (e.g. the middle day of a 36h fast) are neutral, as is today until
 *   it's over — they neither extend nor break the streak. The day a fast starts is not neutral.
 * - Every 7 counted days earns a freeze (max 2). A missed day uses a freeze instead of breaking the streak.
 */
object StreakCalculator {
    const val MAX_FREEZES = 2

    fun compute(fasts: List<FastEntity>, today: LocalDate, zone: ZoneId, now: Instant = Instant.now()): StreakResult {
        val counted = fasts.filter { it.meetsStreakThreshold() }.map { it.endAt!!.atZone(zone).toLocalDate() }.toSet()
        if (counted.isEmpty()) return StreakResult(0, 0, 0, 0, hadComeback = false)
        val neutral = mutableSetOf<LocalDate>()
        fasts.filter { it.endAt == null || it.meetsStreakThreshold() }.forEach { f ->
            // Only days strictly inside the fast: the start day must still be earned by ending a fast that day.
            var d = f.startAt.atZone(zone).toLocalDate().plusDays(1)
            val last = (f.endAt ?: now).atZone(zone).toLocalDate().minusDays(1)
            while (!d.isAfter(last)) {
                neutral += d
                d = d.plusDays(1)
            }
        }

        var streak = 0
        var best = 0
        var freezes = 0
        var used = 0
        var broke = false
        var comeback = false
        var day = counted.min()
        while (!day.isAfter(today)) {
            when {
                day in counted -> {
                    streak++
                    best = maxOf(best, streak)
                    if (streak % 7 == 0) freezes = minOf(freezes + 1, MAX_FREEZES)
                    if (broke && streak >= 3) comeback = true
                }

                day in neutral || day == today -> Unit

                streak > 0 && freezes > 0 -> {
                    freezes--
                    used++
                }

                else -> {
                    if (streak > 0) broke = true
                    streak = 0
                    freezes = 0
                }
            }
            day = day.plusDays(1)
        }
        return StreakResult(streak, best, freezes, used, comeback)
    }
}

data class LevelInfo(val level: Int, val name: String, val totalXp: Long, val xpIntoLevel: Long, val xpForNextLevel: Long) {
    val progress: Float get() = if (xpForNextLevel == 0L) 0f else xpIntoLevel.toFloat() / xpForNextLevel
}

/**
 * XP (plan §6): 10 XP per fasted hour, prorated by the minute, plus a bonus for reaching the target.
 * Level cost: going from level n to n+1 costs 150 × n^1.5 XP, which puts level 5 at about two weeks
 * of daily 16:8 (≈185 XP/day).
 */
object Xp {
    const val PER_HOUR = 10
    const val TARGET_BONUS = 25
    private val NAMES = listOf("Spark", "Flicker", "Flame", "Blaze", "Bonfire", "Inferno", "Phoenix")
    private val ROMAN = listOf("", "II", "III", "IV", "V", "VI", "VII", "VIII", "IX", "X")

    fun forFast(fast: FastEntity): Long {
        val end = fast.endAt ?: return 0
        val minutes = Duration.between(fast.startAt, end).toMinutes().coerceAtLeast(0)
        val hourly = floor(minutes * PER_HOUR / 60.0).toLong()
        return hourly + if (fast.hitTarget()) TARGET_BONUS else 0
    }

    fun total(fasts: List<FastEntity>): Long = fasts.sumOf(::forFast)

    fun costOfLevel(level: Int): Long = (150 * level.toDouble().pow(1.5)).roundToLong()

    fun levelName(level: Int): String {
        if (level <= NAMES.size) return NAMES[level - 1]
        val extra = level - NAMES.size + 1
        return "Phoenix ${ROMAN.getOrElse(extra - 1) { extra.toString() }}"
    }

    fun level(totalXp: Long): LevelInfo {
        var level = 1
        var remaining = totalXp
        while (remaining >= costOfLevel(level)) {
            remaining -= costOfLevel(level)
            level++
        }
        return LevelInfo(level, levelName(level), totalXp, remaining, costOfLevel(level))
    }
}

/** Week helpers: weeks start on Monday (ISO). */
object Weeks {
    fun startOf(date: LocalDate): LocalDate = date.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))

    /** Hours of fasting that fall inside [from, to), counting the overlap of each fast with the range. */
    fun fastedHours(fasts: List<FastEntity>, from: Instant, to: Instant, now: Instant): Double = fasts.sumOf { f ->
        val start = maxOf(f.startAt, from)
        val end = minOf(f.endAt ?: now, to)
        if (end.isAfter(start)) Duration.between(start, end).toMinutes() / 60.0 else 0.0
    }

    fun fastedHoursOn(fasts: List<FastEntity>, date: LocalDate, zone: ZoneId, now: Instant): Double =
        fastedHours(fasts, date.atStartOfDay(zone).toInstant(), date.plusDays(1).atStartOfDay(zone).toInstant(), now)
}

/** Convenience: only finished fasts. */
fun List<FastEntity>.completed(): List<FastEntity> = filter { it.endAt != null }

fun FastEntity.hours(): Double = endAt?.let { FastMath.elapsed(startAt, it).toMinutes() / 60.0 } ?: 0.0
