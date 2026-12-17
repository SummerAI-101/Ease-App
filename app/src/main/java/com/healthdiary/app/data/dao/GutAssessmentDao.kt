package com.healthdiary.app.data.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import com.healthdiary.app.data.entity.GutAssessmentEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface GutAssessmentDao {
    @Query("SELECT * FROM gut_assessment ORDER BY date DESC, id DESC")
    fun observeAll(): Flow<List<GutAssessmentEntity>>

    /** 最近一次评测结果（评测入口页顶部展示用） */
    @Query("SELECT * FROM gut_assessment ORDER BY date DESC, id DESC LIMIT 1")
    suspend fun latestOnce(): GutAssessmentEntity?

    @Insert
    suspend fun insert(entry: GutAssessmentEntity): Long

    @Query("DELETE FROM gut_assessment")
    suspend fun clearAll()

    @Query("SELECT * FROM gut_assessment")
    suspend fun getAll(): List<GutAssessmentEntity>

    @Insert
    suspend fun insertAll(entries: List<GutAssessmentEntity>)
}
