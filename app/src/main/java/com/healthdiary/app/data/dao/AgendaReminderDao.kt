package com.healthdiary.app.data.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.healthdiary.app.data.entity.AgendaReminderEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface AgendaReminderDao {

    @Query("SELECT * FROM agenda_reminder")
    fun observeAll(): Flow<List<AgendaReminderEntity>>

    @Query("SELECT * FROM agenda_reminder")
    suspend fun getAll(): List<AgendaReminderEntity>

    @Query("SELECT * FROM agenda_reminder WHERE `key` = :key")
    suspend fun find(key: String): AgendaReminderEntity?

    /**
     * 设/改一条提醒。REPLACE 在这是对的 —— 这张表只有两列、没有外键指向它，
     * 「删了重建」不会有任何东西被带断。
     */
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(reminder: AgendaReminderEntity)

    @Query("DELETE FROM agenda_reminder WHERE `key` = :key")
    suspend fun delete(key: String)

    /**
     * 删掉一批自建项的提醒。**行程被删时要连带删**，
     * 否则那条 alarm 还在，到点会推一条指向已删除事项的通知。
     */
    @Query("DELETE FROM agenda_reminder WHERE `key` IN (:keys)")
    suspend fun deleteAll(keys: List<String>)

    @Query("DELETE FROM agenda_reminder")
    suspend fun clearAll()

    @Query("DELETE FROM agenda_reminder WHERE `key` NOT LIKE 'd:task:%'")
    suspend fun clearWithoutRecurringTasks()
}
