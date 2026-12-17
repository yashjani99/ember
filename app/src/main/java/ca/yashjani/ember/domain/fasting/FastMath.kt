package ca.yashjani.ember.domain.fasting

import ca.yashjani.ember.data.db.FastEntity
import java.time.Duration
import java.time.Instant

/** Pure fasting arithmetic. All maths is on [Instant]s, so DST and zone changes never distort it. */
object FastMath {
    /** The share of the target that counts as "on target" for streaks (plan §6). */
    const val STREAK_THRESHOLD = 0.8

    fun elapsed(start: Instant, now: Instant): Duration = Duration.between(start, now).let { if (it.isNegative) Duration.ZERO else it }

    fun progress(elapsed: Duration, targetMinutes: Int): Float =
        if (targetMinutes <= 0) 0f else (elapsed.seconds / (targetMinutes * 60.0)).toFloat()

    fun remaining(elapsed: Duration, targetMinutes: Int): Duration = Duration.ofMinutes(targetMinutes.toLong()).minus(elapsed).let {
        if (it.isNegative) Duration.ZERO else it
    }
}

/** Duration of a finished fast, or time so far for an active one. */
fun FastEntity.duration(now: Instant): Duration = FastMath.elapsed(startAt, endAt ?: now)

val FastEntity.isActive: Boolean get() = endAt == null

/** True when a finished fast reached at least 80% of its target. */
fun FastEntity.meetsStreakThreshold(): Boolean {
    val end = endAt ?: return false
    return FastMath.progress(FastMath.elapsed(startAt, end), targetMinutes) >= FastMath.STREAK_THRESHOLD
}

fun FastEntity.hitTarget(): Boolean {
    val end = endAt ?: return false
    return FastMath.progress(FastMath.elapsed(startAt, end), targetMinutes) >= 1f
}
