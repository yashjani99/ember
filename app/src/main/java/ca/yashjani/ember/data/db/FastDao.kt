package ca.yashjani.ember.data.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface FastDao {
    @Insert
    suspend fun insert(fast: FastEntity): Long

    @Query("SELECT * FROM fasts ORDER BY startAt DESC")
    fun observeAll(): Flow<List<FastEntity>>

    @Query("SELECT * FROM fasts WHERE id = :id")
    suspend fun getById(id: Long): FastEntity?
}
