package com.healthdiary.app.data.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import com.healthdiary.app.data.entity.ScanFeedbackEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface ScanFeedbackDao {

    @Insert
    suspend fun insert(entry: ScanFeedbackEntity): Long

    @Query("SELECT * FROM scan_feedback ORDER BY id DESC")
    fun observeAll(): Flow<List<ScanFeedbackEntity>>

    @Query("SELECT * FROM scan_feedback ORDER BY id DESC")
    suspend fun getAll(): List<ScanFeedbackEntity>

    @Query("DELETE FROM scan_feedback")
    suspend fun clearAll()

    @Insert
    suspend fun insertAll(entries: List<ScanFeedbackEntity>)
}
