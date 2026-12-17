package ca.yashjani.ember.data.db

import androidx.room.TypeConverter
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalTime
import kotlinx.serialization.json.Json

/** Instants are stored as epoch milliseconds (UTC); per-day start times as a small JSON object. */
class Converters {
    @TypeConverter
    fun instantToEpochMillis(value: Instant?): Long? = value?.toEpochMilli()

    @TypeConverter
    fun epochMillisToInstant(value: Long?): Instant? = value?.let(Instant::ofEpochMilli)

    @TypeConverter
    fun startTimesToJson(value: Map<DayOfWeek, LocalTime>): String =
        Json.encodeToString(value.map { (d, t) -> d.name to t.toString() }.toMap())

    @TypeConverter
    fun jsonToStartTimes(value: String): Map<DayOfWeek, LocalTime> =
        Json.decodeFromString<Map<String, String>>(value).map { (d, t) -> DayOfWeek.valueOf(d) to LocalTime.parse(t) }.toMap()

    @TypeConverter
    fun sourceToString(value: LogSource): String = value.name

    @TypeConverter
    fun stringToSource(value: String): LogSource = LogSource.valueOf(value)

    @TypeConverter
    fun contextToString(value: GlucoseContext): String = value.name

    @TypeConverter
    fun stringToContext(value: String): GlucoseContext = GlucoseContext.valueOf(value)

    @TypeConverter
    fun goalTypeToString(value: GoalType): String = value.name

    @TypeConverter
    fun stringToGoalType(value: String): GoalType = GoalType.valueOf(value)
}
