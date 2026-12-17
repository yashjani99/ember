package ca.yashjani.ember.data.db

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Update
import java.time.Instant
import kotlinx.coroutines.flow.Flow

@Dao
interface FastDao {
    @Insert
    suspend fun insert(fast: FastEntity): Long

    @Update
    suspend fun update(fast: FastEntity)

    @Delete
    suspend fun delete(fast: FastEntity)

    @Query("SELECT * FROM fasts ORDER BY startAt DESC")
    fun observeAll(): Flow<List<FastEntity>>

    @Query("SELECT * FROM fasts ORDER BY startAt ASC")
    suspend fun getAll(): List<FastEntity>

    @Query("SELECT * FROM fasts WHERE endAt IS NULL LIMIT 1")
    fun observeActive(): Flow<FastEntity?>

    @Query("SELECT * FROM fasts WHERE endAt IS NULL LIMIT 1")
    suspend fun getActive(): FastEntity?

    @Query("SELECT * FROM fasts WHERE id = :id")
    suspend fun getById(id: Long): FastEntity?

    /** Other fasts whose interval intersects [start, end). An active fast is treated as open-ended. */
    @Query(
        "SELECT * FROM fasts WHERE id != :excludeId AND startAt < :end AND (endAt IS NULL OR endAt > :start)"
    )
    suspend fun findOverlapping(start: Instant, end: Instant, excludeId: Long): List<FastEntity>

    @Query("DELETE FROM fasts")
    suspend fun deleteAll()
}
