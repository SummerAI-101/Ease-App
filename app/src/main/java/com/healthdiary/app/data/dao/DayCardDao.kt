package com.healthdiary.app.data.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.healthdiary.app.data.entity.DayCardEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface DayCardDao {

    @Query("SELECT * FROM day_card ORDER BY date DESC")
    fun observeAll(): Flow<List<DayCardEntity>>

    @Query("SELECT * FROM day_card WHERE date = :date LIMIT 1")
    suspend fun getByDate(date: String): DayCardEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(card: DayCardEntity)

    @Query("DELETE FROM day_card WHERE date = :date")
    suspend fun deleteByDate(date: String)

    @Query("SELECT * FROM day_card")
    suspend fun getAll(): List<DayCardEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(cards: List<DayCardEntity>)

    @Query("DELETE FROM day_card")
    suspend fun clearAll()
}
