package ca.yashjani.ember.data.backup

import ca.yashjani.ember.data.db.BadgeUnlock
import ca.yashjani.ember.data.db.BpEntry
import ca.yashjani.ember.data.db.FastEntity
import ca.yashjani.ember.data.db.GlucoseContext
import ca.yashjani.ember.data.db.GlucoseEntry
import ca.yashjani.ember.data.db.GoalEntity
import ca.yashjani.ember.data.db.GoalType
import ca.yashjani.ember.data.db.LogSource
import ca.yashjani.ember.data.db.ScheduleEntity
import ca.yashjani.ember.data.db.WeightEntry
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalTime
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/** Everything a restore needs, in a version-tagged, schema-independent JSON form. */
@Serializable
data class Snapshot(
    val format: Int = 1,
    val createdAt: Long,
    val fasts: List<FastDto>,
    val schedules: List<ScheduleDto>,
    val weights: List<WeightDto>,
    val glucose: List<GlucoseDto>,
    val bp: List<BpDto>,
    val badges: List<BadgeDto>,
    val goals: List<GoalDto>,
    val settings: Map<String, String>
) {
    fun encode(): ByteArray = json.encodeToString(serializer(), this).toByteArray()

    companion object {
        private val json = Json { ignoreUnknownKeys = true }

        fun decode(bytes: ByteArray): Snapshot = json.decodeFromString(serializer(), bytes.decodeToString())
    }
}

@Serializable
data class FastDto(
    val id: Long,
    val start: Long,
    val end: Long?,
    val target: Int,
    val scheduleId: Long?,
    val early: Boolean,
    val note: String?
) {
    fun toEntity() = FastEntity(id, Instant.ofEpochMilli(start), end?.let(Instant::ofEpochMilli), target, scheduleId, early, note)
}

@Serializable
data class ScheduleDto(val id: Long, val name: String, val fastMinutes: Int, val isPreset: Boolean, val times: Map<String, String>) {
    fun toEntity() =
        ScheduleEntity(id, name, fastMinutes, isPreset, times.map { (d, t) -> DayOfWeek.valueOf(d) to LocalTime.parse(t) }.toMap())
}

@Serializable
data class WeightDto(val at: Long, val kg: Double, val source: String, val hcId: String?) {
    fun toEntity() = WeightEntry(at = Instant.ofEpochMilli(at), kg = kg, source = LogSource.valueOf(source), hcRecordId = hcId)
}

@Serializable
data class GlucoseDto(val at: Long, val mmol: Double, val context: String, val source: String, val hcId: String?) {
    fun toEntity() = GlucoseEntry(
        at = Instant.ofEpochMilli(at),
        mmolL = mmol,
        context = GlucoseContext.valueOf(context),
        source = LogSource.valueOf(source),
        hcRecordId = hcId
    )
}

@Serializable
data class BpDto(val at: Long, val sys: Int, val dia: Int, val pulse: Int?, val source: String, val hcId: String?) {
    fun toEntity() = BpEntry(
        at = Instant.ofEpochMilli(at),
        systolic = sys,
        diastolic = dia,
        pulse = pulse,
        source = LogSource.valueOf(source),
        hcRecordId = hcId
    )
}

@Serializable
data class BadgeDto(val id: String, val at: Long) {
    fun toEntity() = BadgeUnlock(id, Instant.ofEpochMilli(at), celebrated = true)
}

@Serializable
data class GoalDto(val type: String, val target: Double, val active: Boolean) {
    fun toEntity() = GoalEntity(type = GoalType.valueOf(type), target = target, active = active)
}

fun FastEntity.toDto() = FastDto(id, startAt.toEpochMilli(), endAt?.toEpochMilli(), targetMinutes, scheduleId, endedEarly, note)

fun ScheduleEntity.toDto() = ScheduleDto(id, name, fastMinutes, isPreset, startTimes.map { (d, t) -> d.name to t.toString() }.toMap())

fun WeightEntry.toDto() = WeightDto(at.toEpochMilli(), kg, source.name, hcRecordId)

fun GlucoseEntry.toDto() = GlucoseDto(at.toEpochMilli(), mmolL, context.name, source.name, hcRecordId)

fun BpEntry.toDto() = BpDto(at.toEpochMilli(), systolic, diastolic, pulse, source.name, hcRecordId)

fun BadgeUnlock.toDto() = BadgeDto(badgeId, unlockedAt.toEpochMilli())

fun GoalEntity.toDto() = GoalDto(type.name, target, active)
