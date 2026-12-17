package com.healthdiary.app.data.dao

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.Query
import com.healthdiary.app.data.entity.SleepRecordEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface SleepDao {
    @Query("SELECT * FROM sleep_record ORDER BY date DESC, id DESC")
    fun observeAll(): Flow<List<SleepRecordEntity>>

    @Query("SELECT * FROM sleep_record WHERE date BETWEEN :from AND :to ORDER BY date ASC, id ASC")
    suspend fun byRange(from: String, to: String): List<SleepRecordEntity>

    @Insert
    suspend fun insert(record: SleepRecordEntity): Long

    @Delete
    suspend fun delete(record: SleepRecordEntity)

    @Query("DELETE FROM sleep_record")
    suspend fun clearAll()

    @Query("SELECT * FROM sleep_record")
    suspend fun getAll(): List<SleepRecordEntity>

    @Insert
    suspend fun insertAll(records: List<SleepRecordEntity>)
}
