package ca.yashjani.ember.data.repo

import ca.yashjani.ember.core.time.TimeSource
import ca.yashjani.ember.data.db.BadgeDao
import ca.yashjani.ember.data.db.BadgeUnlock
import ca.yashjani.ember.data.db.FastDao
import ca.yashjani.ember.data.db.GoalDao
import ca.yashjani.ember.data.db.LogDao
import ca.yashjani.ember.domain.rewards.BadgeCatalog
import ca.yashjani.ember.domain.rewards.LevelInfo
import ca.yashjani.ember.domain.rewards.RewardsInput
import ca.yashjani.ember.domain.rewards.StreakCalculator
import ca.yashjani.ember.domain.rewards.StreakResult
import ca.yashjani.ember.domain.rewards.Xp
import ca.yashjani.ember.domain.rewards.completed
import ca.yashjani.ember.domain.rewards.hours
import java.time.Instant
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

data class RewardsSummary(
    val streak: StreakResult = StreakResult(0, 0, 0, 0, false),
    val level: LevelInfo = Xp.level(0),
    val unlocked: Map<String, Instant> = emptyMap(),
    val totalHours: Double = 0.0,
    val totalFasts: Int = 0
)

/** Streaks, XP/levels and badge unlocks (plan §6). Unlocks are stored once and never revoked. */
@Singleton
class RewardsRepository
@Inject
constructor(
    private val fastDao: FastDao,
    private val logDao: LogDao,
    private val goalDao: GoalDao,
    private val badgeDao: BadgeDao,
    private val time: TimeSource
) : FastChangeListener {
    private val mutex = Mutex()

    fun observeSummary(): Flow<RewardsSummary> = combine(fastDao.observeAll(), badgeDao.observeAll()) { fasts, badges ->
        val zone = time.zone()
        val now = time.now()
        val done = fasts.completed()
        RewardsSummary(
            streak = StreakCalculator.compute(fasts, now.atZone(zone).toLocalDate(), zone, now),
            level = Xp.level(Xp.total(done)),
            unlocked = badges.associate { it.badgeId to it.unlockedAt },
            totalHours = done.sumOf { it.hours() },
            totalFasts = done.size
        )
    }

    fun observeUncelebrated(): Flow<List<BadgeUnlock>> = badgeDao.observeUncelebrated()

    suspend fun markCelebrated(badgeId: String) = badgeDao.markCelebrated(badgeId)

    /** Check the data and store any newly earned badges (they then appear as celebrations). */
    suspend fun evaluate() = mutex.withLock {
        val zone = time.zone()
        val now = time.now()
        val today = now.atZone(zone).toLocalDate()
        val fasts = fastDao.getAll()
        val input =
            RewardsInput(
                fasts = fasts,
                streak = StreakCalculator.compute(fasts, today, zone, now),
                weights = logDao.getWeights(),
                goals = goalDao.getAll(),
                zone = zone,
                today = today,
                now = now
            )
        val already = badgeDao.getAll().map { it.badgeId }.toSet()
        BadgeCatalog.earned(input).minus(already).forEach { id ->
            badgeDao.insertIfNew(BadgeUnlock(badgeId = id, unlockedAt = now, celebrated = false))
        }
    }

    /** Badges earned by data that existed before this feature shouldn't all celebrate at once. */
    suspend fun evaluateSilently() {
        evaluate()
        badgeDao.getAll().filterNot { it.celebrated }.forEach { badgeDao.markCelebrated(it.badgeId) }
    }

    override suspend fun onFastsChanged() = evaluate()
}
