package ca.yashjani.ember.data.db

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalTime

/**
 * A fasting rhythm (plan §4). `startTimes` maps each day to when the fast usually starts; a missing
 * day is a rest day. Presets are templates; `isPreset` records whether the length matches one.
 */
@Entity(tableName = "schedules")
data class ScheduleEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val fastMinutes: Int,
    val isPreset: Boolean,
    val startTimes: Map<DayOfWeek, LocalTime>
)

enum class LogSource { MANUAL, HEALTH_CONNECT }

enum class GlucoseContext(val label: String) {
    FASTING("Fasting"),
    BEFORE_MEAL("Before a meal"),
    AFTER_MEAL("After a meal"),
    OTHER("Other")
}

@Entity(tableName = "weight_entries", indices = [Index(value = ["hcRecordId"], unique = true), Index("at")])
data class WeightEntry(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val at: Instant,
    val kg: Double,
    val source: LogSource,
    val hcRecordId: String? = null
)

@Entity(tableName = "glucose_entries", indices = [Index(value = ["hcRecordId"], unique = true), Index("at")])
data class GlucoseEntry(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val at: Instant,
    val mmolL: Double,
    val context: GlucoseContext,
    val source: LogSource,
    val hcRecordId: String? = null
)

@Entity(tableName = "bp_entries", indices = [Index(value = ["hcRecordId"], unique = true), Index("at")])
data class BpEntry(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val at: Instant,
    val systolic: Int,
    val diastolic: Int,
    val pulse: Int?,
    val source: LogSource,
    val hcRecordId: String? = null
)

@Entity(tableName = "badge_unlocks")
data class BadgeUnlock(@PrimaryKey val badgeId: String, val unlockedAt: Instant, val celebrated: Boolean = false)

enum class GoalType { WEEKLY_HOURS, FASTS_PER_WEEK, TARGET_WEIGHT }

@Entity(tableName = "goals", indices = [Index(value = ["type"], unique = true)])
data class GoalEntity(@PrimaryKey(autoGenerate = true) val id: Long = 0, val type: GoalType, val target: Double, val active: Boolean)
