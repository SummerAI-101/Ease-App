package com.healthdiary.app.data.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import com.healthdiary.app.data.entity.PeriodRecordEntity
import kotlinx.coroutines.flow.Flow

/**
 * 周期记录（一天一条）。
 *
 * ⚠️ **本 DAO 刻意没有任何 `@Insert(onConflict = REPLACE)`**：
 * `period_record_symptom` 以 `recordId` 外键 CASCADE 指向本表，
 * 而 SQLite 的 REPLACE 语义是「先 DELETE 冲突行，再 INSERT」——
 * 那次 DELETE 会顺着 CASCADE 把当天的症状**静默清空**（不报错、结果还看着"保存成功"）。
 * 所以：新增只走普通 `@Insert`（ABORT），修改只走 [updateByDate] 的 UPDATE，
 * 永远不做「删了重插」。详见 `PeriodRecordSymptomEntity` 的类注释。
 */
@Dao
interface PeriodRecordDao {

    @Query("SELECT * FROM period_record WHERE date = :date")
    suspend fun getByDate(date: String): PeriodRecordEntity?

    /** 日历当月用 */
    @Query("SELECT * FROM period_record WHERE date BETWEEN :from AND :to ORDER BY date")
    fun observeRange(from: String, to: String): Flow<List<PeriodRecordEntity>>

    /**
     * 全量历史。预测要跨年回溯（平均周期、异常值剔除都靠它），不分页也不设时间窗——
     * 这张表一天最多一条，十年也才 3650 行。
     */
    @Query("SELECT * FROM period_record ORDER BY date")
    fun observeAll(): Flow<List<PeriodRecordEntity>>

    /** 备份导出用 */
    @Query("SELECT * FROM period_record ORDER BY date")
    suspend fun getAll(): List<PeriodRecordEntity>

    @Insert
    suspend fun insert(entry: PeriodRecordEntity): Long

    /** 备份导入用（此时表已被清空，且**必须带上原 id**——关联表的外键指着它） */
    @Insert
    suspend fun insertAll(entries: List<PeriodRecordEntity>)

    /** 改某天的可编辑字段。**只 UPDATE，绝不删了重插**——理由见类注释 */
    @Query(
        "UPDATE period_record SET flowCode = :flowCode, colorCode = :colorCode, " +
            "crampCode = :crampCode, moodCode = :moodCode, note = :note " +
            "WHERE date = :date"
    )
    suspend fun updateByDate(
        date: String,
        flowCode: String,
        colorCode: String,
        crampCode: String,
        moodCode: String?,
        note: String?
    )

    /** 「取消标记这一天」。它的症状关联由外键 CASCADE 自动清掉，这里不用管 */
    @Query("DELETE FROM period_record WHERE date = :date")
    suspend fun deleteByDate(date: String)

    @Query("DELETE FROM period_record")
    suspend fun clearAll()

    @Query("SELECT COUNT(*) FROM period_record")
    suspend fun count(): Int
}
