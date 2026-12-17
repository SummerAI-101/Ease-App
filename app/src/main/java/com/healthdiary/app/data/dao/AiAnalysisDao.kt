package com.healthdiary.app.data.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.healthdiary.app.data.entity.AiAnalysisEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface AiAnalysisDao {

    @Query("SELECT * FROM ai_analysis WHERE cacheKey = :key LIMIT 1")
    suspend fun getByKey(key: String): AiAnalysisEntity?

    @Query("SELECT * FROM ai_analysis WHERE cacheKey LIKE :prefix || '%' ORDER BY generatedAt DESC")
    fun observeByPrefix(prefix: String): Flow<List<AiAnalysisEntity>>

    @Query("SELECT * FROM ai_analysis WHERE cacheKey LIKE 'report%' OR cacheKey LIKE 'weekly:%' ORDER BY generatedAt DESC")
    fun observeReportAnalyses(): Flow<List<AiAnalysisEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(entry: AiAnalysisEntity)

    /** 按类型前缀清理（如 `weekly:`），换窗口后可清掉不再需要的旧分析 */
    @Query("DELETE FROM ai_analysis WHERE cacheKey LIKE :prefix || '%'")
    suspend fun deleteByPrefix(prefix: String)

    @Query("DELETE FROM ai_analysis WHERE cacheKey = :key")
    suspend fun deleteByKey(key: String)

    @Query("SELECT * FROM ai_analysis")
    suspend fun getAll(): List<AiAnalysisEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(entries: List<AiAnalysisEntity>)

    @Query("DELETE FROM ai_analysis")
    suspend fun clearAll()
}
