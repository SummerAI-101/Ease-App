package com.healthdiary.app.data.dao

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Update
import com.healthdiary.app.data.entity.AgendaItemEntity
import kotlinx.coroutines.flow.Flow

/**
 * 今日行程的读写。
 *
 * ⚠️ 观察用的 [observeByDate] **不筛 [AgendaItemEntity.hidden]**：软删的行要参与
 * 「今天的自动项是不是已经插过了」的判断（见 `AgendaItemEntity` 的说明），
 * 筛掉它们会让被删的条目每次打开都复活一次。过滤放在 ViewModel 里。
 */
@Dao
interface AgendaItemDao {
    @Query("SELECT * FROM agenda_item WHERE id = :id")
    suspend fun find(id: Long): AgendaItemEntity?

    @Query("UPDATE agenda_item SET done = 0 WHERE refKey = :ref AND date = :date")
    suspend fun clearTaskCompletion(ref: String, date: String)

    @Query("UPDATE agenda_item SET done = 0 WHERE type = 'medicine' AND done != 0")
    suspend fun clearMedicineCompletions()

    @Query("UPDATE agenda_item SET title = :title, note = :note WHERE done = 0 AND refKey IN (SELECT 'task:' || id FROM agenda_task WHERE medicineId = :medicineId)")
    suspend fun updatePendingTaskDetails(medicineId: String, title: String, note: String)
    @Query("SELECT * FROM agenda_item WHERE date = :date ORDER BY timeHhmm, id")
    fun observeByDate(date: String): Flow<List<AgendaItemEntity>>

    @Query("UPDATE agenda_item SET done = :done, updatedAt = :updatedAt WHERE id = :id AND date = :date AND hidden = 0")
    suspend fun updateCompletion(id: Long, date: String, done: Int, updatedAt: Long)

    /** 补插前查一遍已有的 refKey（含 hidden，理由见类注释） */
    @Query("SELECT * FROM agenda_item WHERE date = :date")
    suspend fun byDate(date: String): List<AgendaItemEntity>

    /**
     * 一段日期区间内的全部行，给「未来一周」那页统计用。
     *
     * ⚠️ 同样**不筛 hidden**——一周视图的计数要减掉用户删掉的那些，
     * 筛掉的话那些天会凭空多出一件。过滤仍然放在 `AgendaPlan.entriesFor` 里。
     */
    @Query("SELECT * FROM agenda_item WHERE date BETWEEN :from AND :to ORDER BY date, timeHhmm, id")
    fun observeByRange(from: String, to: String): Flow<List<AgendaItemEntity>>

    @Insert
    suspend fun insert(item: AgendaItemEntity): Long

    @Insert
    suspend fun insertAll(items: List<AgendaItemEntity>)

    @Update
    suspend fun update(item: AgendaItemEntity)

    @Delete
    suspend fun delete(item: AgendaItemEntity)

    @Query("DELETE FROM agenda_item")
    suspend fun clearAll()

    @Query("SELECT * FROM agenda_item")
    suspend fun getAll(): List<AgendaItemEntity>
}
