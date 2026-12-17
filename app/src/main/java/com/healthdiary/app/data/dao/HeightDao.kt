package com.healthdiary.app.data.dao

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.Query
import com.healthdiary.app.data.entity.HeightRecordEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface HeightDao {
    @Query("SELECT * FROM height_record ORDER BY date DESC, id DESC")
    fun observeAll(): Flow<List<HeightRecordEntity>>

    @Query("SELECT * FROM height_record ORDER BY date ASC, id ASC")
    suspend fun getAllAsc(): List<HeightRecordEntity>

    @Insert
    suspend fun insert(record: HeightRecordEntity): Long

    @Delete
    suspend fun delete(record: HeightRecordEntity)

    @Query("DELETE FROM height_record")
    suspend fun clearAll()

    @Insert
    suspend fun insertAll(records: List<HeightRecordEntity>)
}
