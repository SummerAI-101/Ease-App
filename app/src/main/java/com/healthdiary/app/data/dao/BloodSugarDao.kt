package com.healthdiary.app.data.dao

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.healthdiary.app.data.entity.BloodSugarRecordEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface BloodSugarDao {
    @Query("SELECT * FROM blood_sugar_record ORDER BY date DESC, timeHhmm DESC, id DESC")
    fun observeAll(): Flow<List<BloodSugarRecordEntity>>

    @Query("SELECT * FROM blood_sugar_record WHERE date = :date ORDER BY timeHhmm ASC, id ASC")
    fun observeByDate(date: String): Flow<List<BloodSugarRecordEntity>>

    @Query("SELECT * FROM blood_sugar_record WHERE date BETWEEN :from AND :to ORDER BY date DESC, timeHhmm DESC, id DESC")
    fun observeByRange(from: String, to: String): Flow<List<BloodSugarRecordEntity>>

    @Query("SELECT * FROM blood_sugar_record ORDER BY date DESC, timeHhmm DESC, id DESC")
    suspend fun getAll(): List<BloodSugarRecordEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(record: BloodSugarRecordEntity): Long

    @Update
    suspend fun update(record: BloodSugarRecordEntity)

    @Delete
    suspend fun delete(record: BloodSugarRecordEntity)

    @Query("DELETE FROM blood_sugar_record")
    suspend fun clearAll()
}
