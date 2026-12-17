package ca.yashjani.ember.data.db

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow

@Dao
interface ScheduleDao {
    @Upsert
    suspend fun upsert(schedule: ScheduleEntity): Long

    @Query("SELECT * FROM schedules WHERE id = :id")
    suspend fun getById(id: Long): ScheduleEntity?

    @Query("SELECT * FROM schedules WHERE id = :id")
    fun observeById(id: Long): Flow<ScheduleEntity?>

    @Query("SELECT * FROM schedules")
    suspend fun getAll(): List<ScheduleEntity>

    @Query("DELETE FROM schedules")
    suspend fun deleteAll()

    @Insert
    suspend fun insertAll(items: List<ScheduleEntity>)
}

@Dao
interface LogDao {
    @Insert
    suspend fun insertWeight(entry: WeightEntry): Long

    @Update
    suspend fun updateWeight(entry: WeightEntry)

    @Delete
    suspend fun deleteWeight(entry: WeightEntry)

    @Query("SELECT * FROM weight_entries ORDER BY at DESC")
    fun observeWeights(): Flow<List<WeightEntry>>

    @Query("SELECT * FROM weight_entries ORDER BY at ASC")
    suspend fun getWeights(): List<WeightEntry>

    @Query("SELECT * FROM weight_entries WHERE hcRecordId = :id")
    suspend fun weightByHcId(id: String): WeightEntry?

    @Query("DELETE FROM weight_entries WHERE hcRecordId = :id")
    suspend fun deleteWeightByHcId(id: String)

    @Insert
    suspend fun insertGlucose(entry: GlucoseEntry): Long

    @Update
    suspend fun updateGlucose(entry: GlucoseEntry)

    @Delete
    suspend fun deleteGlucose(entry: GlucoseEntry)

    @Query("SELECT * FROM glucose_entries ORDER BY at DESC")
    fun observeGlucose(): Flow<List<GlucoseEntry>>

    @Query("SELECT * FROM glucose_entries ORDER BY at ASC")
    suspend fun getGlucose(): List<GlucoseEntry>

    @Query("SELECT * FROM glucose_entries WHERE hcRecordId = :id")
    suspend fun glucoseByHcId(id: String): GlucoseEntry?

    @Query("DELETE FROM glucose_entries WHERE hcRecordId = :id")
    suspend fun deleteGlucoseByHcId(id: String)

    @Insert
    suspend fun insertBp(entry: BpEntry): Long

    @Update
    suspend fun updateBp(entry: BpEntry)

    @Delete
    suspend fun deleteBp(entry: BpEntry)

    @Query("SELECT * FROM bp_entries ORDER BY at DESC")
    fun observeBp(): Flow<List<BpEntry>>

    @Query("SELECT * FROM bp_entries ORDER BY at ASC")
    suspend fun getBp(): List<BpEntry>

    @Query("SELECT * FROM bp_entries WHERE hcRecordId = :id")
    suspend fun bpByHcId(id: String): BpEntry?

    @Query("DELETE FROM bp_entries WHERE hcRecordId = :id")
    suspend fun deleteBpByHcId(id: String)

    @Query("DELETE FROM weight_entries")
    suspend fun deleteAllWeights()

    @Query("DELETE FROM glucose_entries")
    suspend fun deleteAllGlucose()

    @Query("DELETE FROM bp_entries")
    suspend fun deleteAllBp()
}

@Dao
interface BadgeDao {
    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertIfNew(unlock: BadgeUnlock): Long

    @Query("SELECT * FROM badge_unlocks")
    fun observeAll(): Flow<List<BadgeUnlock>>

    @Query("SELECT * FROM badge_unlocks")
    suspend fun getAll(): List<BadgeUnlock>

    @Query("SELECT * FROM badge_unlocks WHERE celebrated = 0 ORDER BY unlockedAt ASC")
    fun observeUncelebrated(): Flow<List<BadgeUnlock>>

    @Query("UPDATE badge_unlocks SET celebrated = 1 WHERE badgeId = :badgeId")
    suspend fun markCelebrated(badgeId: String)

    @Query("DELETE FROM badge_unlocks")
    suspend fun deleteAll()

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(items: List<BadgeUnlock>)
}

@Dao
interface GoalDao {
    @Upsert
    suspend fun upsert(goal: GoalEntity): Long

    @Query("SELECT * FROM goals")
    fun observeAll(): Flow<List<GoalEntity>>

    @Query("SELECT * FROM goals")
    suspend fun getAll(): List<GoalEntity>

    @Query("SELECT * FROM goals WHERE type = :type")
    suspend fun getByType(type: GoalType): GoalEntity?

    @Query("DELETE FROM goals")
    suspend fun deleteAll()

    @Insert
    suspend fun insertAll(items: List<GoalEntity>)
}
