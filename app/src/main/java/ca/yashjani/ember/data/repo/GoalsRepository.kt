package ca.yashjani.ember.data.repo

import ca.yashjani.ember.core.time.TimeSource
import ca.yashjani.ember.data.db.FastDao
import ca.yashjani.ember.data.db.GoalDao
import ca.yashjani.ember.data.db.GoalEntity
import ca.yashjani.ember.data.db.GoalType
import ca.yashjani.ember.data.db.LogDao
import ca.yashjani.ember.data.settings.SettingsRepository
import ca.yashjani.ember.data.settings.WeightUnit
import ca.yashjani.ember.domain.logs.Units
import ca.yashjani.ember.domain.rewards.Weeks
import java.util.Locale
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.math.abs
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine

data class GoalProgress(
    val type: GoalType,
    val goal: GoalEntity?,
    val current: Double,
    val fraction: Float,
    val currentLabel: String,
    val targetLabel: String
)

@Singleton
class GoalsRepository
@Inject
constructor(
    private val goalDao: GoalDao,
    private val fastDao: FastDao,
    private val logDao: LogDao,
    private val settings: SettingsRepository,
    private val rewards: RewardsRepository,
    private val time: TimeSource
) {
    fun observeProgress(): Flow<List<GoalProgress>> =
        combine(goalDao.observeAll(), fastDao.observeAll(), logDao.observeWeights(), settings.settings) { goals, fasts, weights, s ->
            val zone = time.zone()
            val now = time.now()
            val week = Weeks.startOf(now.atZone(zone).toLocalDate())
            val from = week.atStartOfDay(zone).toInstant()
            val to = week.plusWeeks(1).atStartOfDay(zone).toInstant()
            val byType = goals.associateBy { it.type }

            val hours = Weeks.fastedHours(fasts, from, to, now)
            val hoursGoal = byType[GoalType.WEEKLY_HOURS]
            val count = fasts.count { it.endAt != null && !it.endAt.isBefore(from) && it.endAt.isBefore(to) }
            val countGoal = byType[GoalType.FASTS_PER_WEEK]

            val list =
                mutableListOf(
                    GoalProgress(
                        GoalType.WEEKLY_HOURS,
                        hoursGoal,
                        hours,
                        fraction(hours, hoursGoal?.target),
                        String.format(Locale.getDefault(), "%.1fh", hours),
                        hoursGoal?.let { "${it.target.toInt()}h" } ?: "—"
                    ),
                    GoalProgress(
                        GoalType.FASTS_PER_WEEK,
                        countGoal,
                        count.toDouble(),
                        fraction(count.toDouble(), countGoal?.target),
                        "$count",
                        countGoal?.let { "${it.target.toInt()}" } ?: "—"
                    )
                )
            if (s.trackWeight) {
                val weightGoal = byType[GoalType.TARGET_WEIGHT]
                val sorted = weights.sortedBy { it.at }
                val start = sorted.firstOrNull()?.kg
                val current = sorted.lastOrNull()?.kg
                val frac =
                    if (weightGoal == null || start == null || current == null || start == weightGoal.target) {
                        0f
                    } else {
                        ((start - current) / (start - weightGoal.target)).toFloat().coerceIn(0f, 1f)
                    }
                list +=
                    GoalProgress(
                        GoalType.TARGET_WEIGHT,
                        weightGoal,
                        current ?: 0.0,
                        frac,
                        current?.let { Units.formatWeight(it, s.weightUnit) } ?: "No entries yet",
                        weightGoal?.let { Units.formatWeight(it.target, s.weightUnit) } ?: "—"
                    )
            }
            list
        }

    suspend fun setGoal(type: GoalType, target: Double, active: Boolean = true) {
        val existing = goalDao.getByType(type)
        goalDao.upsert(GoalEntity(id = existing?.id ?: 0, type = type, target = target, active = active))
        rewards.evaluate()
    }

    suspend fun clearGoal(type: GoalType) {
        goalDao.getByType(type)?.let { goalDao.upsert(it.copy(active = false)) }
    }

    /** Suggested weekly hours for a rhythm, e.g. 16:8 daily → 112h. Rounded down to a friendly number. */
    fun suggestedWeeklyHours(fastMinutes: Int): Int = ((fastMinutes / 60) * 7 / 5) * 5

    fun weightTargetToKg(value: Double, unit: WeightUnit) = Units.weightToKg(value, unit)

    private fun fraction(current: Double, target: Double?): Float =
        if (target == null || abs(target) < 1e-9) 0f else (current / target).toFloat().coerceIn(0f, 1f)
}
