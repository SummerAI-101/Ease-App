package com.healthdiary.app.data.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.healthdiary.app.data.entity.GymCheckinEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface GymCheckinDao {

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(entry: GymCheckinEntity)

    @Query("SELECT * FROM gym_checkin WHERE date = :date LIMIT 1")
    suspend fun getByDate(date: String): GymCheckinEntity?

    @Query("DELETE FROM gym_checkin WHERE date = :date")
    suspend fun deleteByDate(date: String)

    @Query("SELECT * FROM gym_checkin ORDER BY date")
    fun observeAll(): Flow<List<GymCheckinEntity>>

    @Query("SELECT * FROM gym_checkin ORDER BY date")
    suspend fun getAll(): List<GymCheckinEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(entries: List<GymCheckinEntity>)

    @Query("DELETE FROM gym_checkin")
    suspend fun clearAll()
}
