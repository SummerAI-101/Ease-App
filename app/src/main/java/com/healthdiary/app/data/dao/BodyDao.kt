package com.healthdiary.app.data.dao

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.Query
import com.healthdiary.app.data.entity.BodyRecordEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface BodyDao {
    @Query("SELECT * FROM body_record ORDER BY date DESC, timeHhmm DESC, id DESC")
    fun observeAll(): Flow<List<BodyRecordEntity>>

    @Query(
        "SELECT weightKg FROM body_record WHERE date <= :date AND weightKg > 0 " +
            "AND (date < :date OR :timeHhmm IS NULL OR timeHhmm IS NULL OR timeHhmm <= :timeHhmm) " +
            "ORDER BY date DESC, timeHhmm DESC, id DESC LIMIT 1"
    )
    fun observeLatestWeightAt(date: String, timeHhmm: String? = null): Flow<Float?>

    @Query("SELECT * FROM body_record ORDER BY date ASC, timeHhmm ASC, id ASC")
    suspend fun getAllAsc(): List<BodyRecordEntity>

    @Insert
    suspend fun insert(record: BodyRecordEntity): Long

    @Query(
        "UPDATE body_record SET bodyFatPct = COALESCE(:bodyFatPct, bodyFatPct), " +
            "chestCm = COALESCE(:chestCm, chestCm), waistCm = COALESCE(:waistCm, waistCm), " +
            "updatedAt = :updatedAt WHERE id = :id AND uid = :uid"
    )
    suspend fun updateMeasurements(
        id: Long,
        uid: String,
        bodyFatPct: Float?,
        chestCm: Float?,
        waistCm: Float?,
        updatedAt: Long
    ): Int

    @Delete
    suspend fun delete(record: BodyRecordEntity)

    @Query("DELETE FROM body_record")
    suspend fun clearAll()

    @Insert
    suspend fun insertAll(records: List<BodyRecordEntity>)
}
