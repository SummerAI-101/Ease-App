package com.healthdiary.app.data.dao

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Update
import com.healthdiary.app.data.entity.ChatMessageEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface ChatMessageDao {

    @Insert
    suspend fun insert(message: ChatMessageEntity): Long

    /** 同步合并时按 uid 找到并替换本地消息。 */
    @Delete
    suspend fun delete(message: ChatMessageEntity)

    @Query("SELECT * FROM chat_message ORDER BY id")
    fun observeAll(): Flow<List<ChatMessageEntity>>

    /**
     * 改一条消息（确认 / 取消待确认记录后要把草稿清掉）。
     *
     * 走 `@Update` 而不是 `@Query("UPDATE ...")`：后者要手写全部列，
     * 以后实体再加一列就会静默漏掉那一列。
     */
    @Update
    suspend fun update(message: ChatMessageEntity)

    @Query("SELECT * FROM chat_message ORDER BY id")
    suspend fun getAll(): List<ChatMessageEntity>

    /** 最近 N 条（倒序取，调用方反转）——发给模型时只带最近几轮，避免上下文无限增长 */
    @Query("SELECT * FROM chat_message ORDER BY createdAt DESC, id DESC LIMIT :limit")
    suspend fun recent(limit: Int): List<ChatMessageEntity>

    @Query("SELECT * FROM chat_message WHERE role = 'user' AND createdAt >= :start AND createdAt < :end ORDER BY createdAt DESC, id DESC LIMIT 40")
    suspend fun usersInDay(start: Long, end: Long): List<ChatMessageEntity>

    @Query("SELECT * FROM chat_message WHERE role = 'user' AND createdAt >= :start AND createdAt <= :end ORDER BY createdAt DESC, id DESC LIMIT 120")
    suspend fun recentUsers(start: Long, end: Long): List<ChatMessageEntity>

    @Query("SELECT * FROM chat_message WHERE uid = :uid LIMIT 1")
    suspend fun byUid(uid: String): ChatMessageEntity?

    @Query("DELETE FROM chat_message")
    suspend fun clearAll()

    @Insert
    suspend fun insertAll(messages: List<ChatMessageEntity>)
}
