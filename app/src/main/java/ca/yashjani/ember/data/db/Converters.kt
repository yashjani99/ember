package ca.yashjani.ember.data.db

import androidx.room.TypeConverter
import java.time.Instant

/** Instants are stored as epoch milliseconds (UTC). */
class Converters {
    @TypeConverter
    fun instantToEpochMillis(value: Instant?): Long? = value?.toEpochMilli()

    @TypeConverter
    fun epochMillisToInstant(value: Long?): Instant? = value?.let(Instant::ofEpochMilli)
}
