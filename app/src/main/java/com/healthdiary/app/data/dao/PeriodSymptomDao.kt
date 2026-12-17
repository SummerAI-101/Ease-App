package com.healthdiary.app.data.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.healthdiary.app.data.entity.PeriodSymptomEntity
import kotlinx.coroutines.flow.Flow

/**
 * 症状标签字典（预置 + 自定义）。
 *
 * ⚠️ [insertAll] 用 `IGNORE` 而**不是** `REPLACE`（`drink_shortcut` 用的是 REPLACE，
 * 但那张表没有子表）。`period_record_symptom` 以 `symptomId` 外键 CASCADE 指向本表，
 * 而 REPLACE 的语义是「先 DELETE 冲突行再 INSERT」——`name` 唯一索引一冲突，
 * 就会把旧行删掉、插一个**新 id** 的行，连带把引用旧 id 的所有症状关联清空。
 * IGNORE 在 `name` 冲突时静默跳过，语义正是「补种时别重复灌」。
 */
@Dao
interface PeriodSymptomDao {

    @Query("SELECT * FROM period_symptom ORDER BY sortOrder, id")
    fun observeAll(): Flow<List<PeriodSymptomEntity>>

    @Query("SELECT * FROM period_symptom ORDER BY sortOrder, id")
    suspend fun getAll(): List<PeriodSymptomEntity>

    /** 用户新增自定义标签 */
    @Insert
    suspend fun insert(entry: PeriodSymptomEntity): Long

    /** 补种预置 / 备份导入。**必须带原 id**（备份场景），并靠唯一索引保证幂等 */
    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertAll(entries: List<PeriodSymptomEntity>)

    /**
     * 删自定义标签。⚠️ 谓词里的 `isPreset = 0` 是**故意的**：
     * 预置标签在 SQL 层就删不掉，无论从哪个入口调用。
     */
    @Query("DELETE FROM period_symptom WHERE id = :id AND isPreset = 0")
    suspend fun deleteCustom(id: Long)

    @Query("UPDATE period_symptom SET sortOrder = :order WHERE id = :id")
    suspend fun setOrder(id: Long, order: Int)

    @Query("DELETE FROM period_symptom")
    suspend fun clearAll()

    @Query("SELECT COUNT(*) FROM period_symptom")
    suspend fun count(): Int
}
