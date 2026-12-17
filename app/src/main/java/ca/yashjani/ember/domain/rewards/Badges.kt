package ca.yashjani.ember.domain.rewards

import ca.yashjani.ember.data.db.FastEntity
import ca.yashjani.ember.data.db.GoalEntity
import ca.yashjani.ember.data.db.GoalType
import ca.yashjani.ember.data.db.WeightEntry
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId

enum class BadgeCategory(val label: String) {
    STREAK("Streaks"),
    MILESTONE("Milestones"),
    HABIT("Habits"),
    LOGS("Logs")
}

data class BadgeDef(val id: String, val symbol: String, val title: String, val description: String, val category: BadgeCategory)

data class RewardsInput(
    val fasts: List<FastEntity>,
    val streak: StreakResult,
    val weights: List<WeightEntry>,
    val goals: List<GoalEntity>,
    val zone: ZoneId,
    val today: LocalDate,
    val now: Instant
)

/**
 * Initial badge set (plan §6). Deliberately, nothing rewards fasting beyond 24 hours more than a
 * 24-hour fast, so the app never nudges toward risky extended fasts.
 */
object BadgeCatalog {
    val all: List<BadgeDef> =
        listOf(
            BadgeDef("streak_3", "3", "Kindling", "3-day streak", BadgeCategory.STREAK),
            BadgeDef("streak_7", "7", "Week warm", "7-day streak", BadgeCategory.STREAK),
            BadgeDef("streak_14", "14", "Steady glow", "14-day streak", BadgeCategory.STREAK),
            BadgeDef("streak_30", "30", "Hearth keeper", "30-day streak", BadgeCategory.STREAK),
            BadgeDef("streak_60", "60", "Slow burn", "60-day streak", BadgeCategory.STREAK),
            BadgeDef("streak_100", "100", "Eternal flame", "100-day streak", BadgeCategory.STREAK),
            BadgeDef("first_fast", "1st", "First light", "Finish your first fast", BadgeCategory.MILESTONE),
            BadgeDef("first_16", "16h", "Sweet sixteen", "First 16-hour fast", BadgeCategory.MILESTONE),
            BadgeDef("first_18", "18h", "Eighteen", "First 18-hour fast", BadgeCategory.MILESTONE),
            BadgeDef("first_20", "20h", "Twenty", "First 20-hour fast", BadgeCategory.MILESTONE),
            BadgeDef("first_24", "24h", "Full circle", "First 24-hour fast", BadgeCategory.MILESTONE),
            BadgeDef("hours_100", "100h", "Hundred hours", "100 hours fasted in total", BadgeCategory.MILESTONE),
            BadgeDef("hours_500", "500h", "Five hundred", "500 hours fasted in total", BadgeCategory.MILESTONE),
            BadgeDef("hours_1000", "1k h", "Thousand hours", "1,000 hours fasted in total", BadgeCategory.MILESTONE),
            BadgeDef("fasts_10", "×10", "Ten fasts", "Complete 10 fasts", BadgeCategory.MILESTONE),
            BadgeDef("fasts_50", "×50", "Fifty fasts", "Complete 50 fasts", BadgeCategory.MILESTONE),
            BadgeDef("fasts_100", "×100", "Centurion", "Complete 100 fasts", BadgeCategory.MILESTONE),
            BadgeDef("goal_weeks_4", "4wk", "Goal getter", "Hit your weekly goal in 4 different weeks", BadgeCategory.HABIT),
            BadgeDef("early_bird", "AM", "Early bird", "End 10 fasts before 9 am", BadgeCategory.HABIT),
            BadgeDef("comeback", "↺", "Comeback", "Build a new 3-day streak after a break", BadgeCategory.HABIT),
            BadgeDef("first_weight", "kg", "First weigh-in", "Log your weight once", BadgeCategory.LOGS),
            BadgeDef("weight_4_weeks", "4×", "Check-in habit", "Log weight in 4 different weeks", BadgeCategory.LOGS)
        )

    fun byId(id: String): BadgeDef? = all.firstOrNull { it.id == id }

    /** Every badge id the data currently earns. Unlocks are permanent once stored, even if data changes later. */
    fun earned(input: RewardsInput): Set<String> {
        val done = input.fasts.completed()
        val earned = mutableSetOf<String>()
        listOf(3, 7, 14, 30, 60, 100).forEach { if (input.streak.best >= it) earned += "streak_$it" }
        if (done.isNotEmpty()) earned += "first_fast"
        val longest = done.maxOfOrNull { it.hours() } ?: 0.0
        listOf(16, 18, 20, 24).forEach { if (longest >= it) earned += "first_$it" }
        val totalHours = done.sumOf { it.hours() }
        listOf(100, 500, 1000).forEach { if (totalHours >= it) earned += "hours_$it" }
        listOf(10, 50, 100).forEach { if (done.size >= it) earned += "fasts_$it" }
        if (weeksGoalHit(input) >= 4) earned += "goal_weeks_4"
        val early = done.count { it.endAt!!.atZone(input.zone).toLocalTime().isBefore(LocalTime.of(9, 0)) }
        if (early >= 10) earned += "early_bird"
        if (input.streak.hadComeback) earned += "comeback"
        if (input.weights.isNotEmpty()) earned += "first_weight"
        val weightWeeks = input.weights.map { Weeks.startOf(it.at.atZone(input.zone).toLocalDate()) }.toSet()
        if (weightWeeks.size >= 4) earned += "weight_4_weeks"
        return earned
    }

    /** Completed weeks (before this one) in which an active weekly goal was met. */
    fun weeksGoalHit(input: RewardsInput): Int {
        val hoursGoal = input.goals.firstOrNull { it.active && it.type == GoalType.WEEKLY_HOURS }
        val countGoal = input.goals.firstOrNull { it.active && it.type == GoalType.FASTS_PER_WEEK }
        if (hoursGoal == null && countGoal == null) return 0
        val done = input.fasts.completed()
        val first = done.minOfOrNull { it.startAt } ?: return 0
        var week = Weeks.startOf(first.atZone(input.zone).toLocalDate())
        val thisWeek = Weeks.startOf(input.today)
        var hits = 0
        while (week.isBefore(thisWeek)) {
            val from = week.atStartOfDay(input.zone).toInstant()
            val to = week.plusWeeks(1).atStartOfDay(input.zone).toInstant()
            val hoursOk = hoursGoal == null || Weeks.fastedHours(done, from, to, input.now) >= hoursGoal.target
            val countOk = countGoal == null || done.count { !it.endAt!!.isBefore(from) && it.endAt.isBefore(to) } >= countGoal.target
            if (hoursOk && countOk) hits++
            week = week.plusWeeks(1)
        }
        return hits
    }
}
