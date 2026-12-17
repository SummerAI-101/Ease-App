package com.healthdiary.app.data.dao

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.Query
import com.healthdiary.app.data.entity.StoolRecordEntity
import kotlinx.coroutines.flow.Flow

/** 按日汇总的条数投影（日历上打点用） */
data class StoolDayCount(val date: String, val count: Int)

@Dao
interface StoolDao {
    @Query("SELECT * FROM stool_record WHERE date = :date ORDER BY timeHhmm, id")
    fun observeByDate(date: String): Flow<List<StoolRecordEntity>>

    @Query("SELECT * FROM stool_record ORDER BY date DESC, timeHhmm DESC, id DESC")
    fun observeAll(): Flow<List<StoolRecordEntity>>

    @Query(
        "SELECT date, COUNT(*) AS count FROM stool_record " +
            "WHERE date BETWEEN :from AND :to GROUP BY date ORDER BY date"
    )
    fun observeDayCounts(from: String, to: String): Flow<List<StoolDayCount>>

    @Insert
    suspend fun insert(entry: StoolRecordEntity): Long

    @Delete
    suspend fun delete(entry: StoolRecordEntity)

    @Query("DELETE FROM stool_record")
    suspend fun clearAll()

    @Query("SELECT * FROM stool_record")
    suspend fun getAll(): List<StoolRecordEntity>

    @Insert
    suspend fun insertAll(entries: List<StoolRecordEntity>)
}
