package ca.yashjani.ember.data.db

import androidx.room.Entity
import androidx.room.PrimaryKey
import java.time.Instant

/** A single fast (plan §4). All times are UTC instants; `endAt == null` means in progress. */
@Entity(tableName = "fasts")
data class FastEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val startAt: Instant,
    val endAt: Instant?,
    val targetMinutes: Int,
    val scheduleId: Long?,
    val endedEarly: Boolean,
    val note: String?
)
