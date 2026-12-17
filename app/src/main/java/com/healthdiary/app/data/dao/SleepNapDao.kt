package com.healthdiary.app.data.dao

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.Update
import androidx.room.Query
import com.healthdiary.app.data.entity.SleepNapEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface SleepNapDao {
    @Query("SELECT * FROM sleep_nap ORDER BY date DESC, id DESC")
    fun observeAll(): Flow<List<SleepNapEntity>>

    @Query("SELECT * FROM sleep_nap WHERE date BETWEEN :from AND :to ORDER BY date ASC, id ASC")
    suspend fun byRange(from: String, to: String): List<SleepNapEntity>

    @Insert
    suspend fun insert(record: SleepNapEntity): Long

    @Update
    suspend fun update(record: SleepNapEntity)

    @Delete
    suspend fun delete(record: SleepNapEntity)

    @Query("DELETE FROM sleep_nap")
    suspend fun clearAll()

    @Query("SELECT * FROM sleep_nap")
    suspend fun getAll(): List<SleepNapEntity>

    @Insert
    suspend fun insertAll(records: List<SleepNapEntity>)
}
