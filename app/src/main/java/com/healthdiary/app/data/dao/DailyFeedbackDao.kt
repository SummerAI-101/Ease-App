package com.healthdiary.app.data.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.healthdiary.app.data.entity.DailyFeedbackEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface DailyFeedbackDao {
    @Query("SELECT * FROM daily_feedback WHERE date = :date LIMIT 1")
    fun observeByDate(date: String): Flow<DailyFeedbackEntity?>

    @Query("SELECT * FROM daily_feedback WHERE date = :date LIMIT 1")
    suspend fun getByDate(date: String): DailyFeedbackEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(feedback: DailyFeedbackEntity)

    @Query("DELETE FROM daily_feedback")
    suspend fun clearAll()

    @Query("SELECT * FROM daily_feedback")
    suspend fun getAll(): List<DailyFeedbackEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(feedbacks: List<DailyFeedbackEntity>)
}
