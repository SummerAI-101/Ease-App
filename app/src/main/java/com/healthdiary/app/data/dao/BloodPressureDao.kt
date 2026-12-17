package com.healthdiary.app.data.dao

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.healthdiary.app.data.entity.BloodPressureRecordEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface BloodPressureDao {
    @Query("SELECT * FROM blood_pressure_record ORDER BY date DESC, timeHhmm DESC, id DESC")
    fun observeAll(): Flow<List<BloodPressureRecordEntity>>

    @Query("SELECT * FROM blood_pressure_record WHERE date = :date ORDER BY timeHhmm ASC, id ASC")
    fun observeByDate(date: String): Flow<List<BloodPressureRecordEntity>>

    @Query("SELECT * FROM blood_pressure_record WHERE date BETWEEN :from AND :to ORDER BY date DESC, timeHhmm DESC, id DESC")
    fun observeByRange(from: String, to: String): Flow<List<BloodPressureRecordEntity>>

    @Query("SELECT * FROM blood_pressure_record ORDER BY date DESC, timeHhmm DESC, id DESC")
    suspend fun getAll(): List<BloodPressureRecordEntity>

    @Query("SELECT * FROM blood_pressure_record WHERE date BETWEEN :from AND :to ORDER BY date ASC, timeHhmm ASC, id ASC")
    suspend fun byRange(from: String, to: String): List<BloodPressureRecordEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(record: BloodPressureRecordEntity): Long

    @Update
    suspend fun update(record: BloodPressureRecordEntity)

    @Delete
    suspend fun delete(record: BloodPressureRecordEntity)

    @Query("DELETE FROM blood_pressure_record")
    suspend fun clearAll()
}
