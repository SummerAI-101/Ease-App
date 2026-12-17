package com.healthdiary.app.data.dao

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Update
import com.healthdiary.app.data.entity.NoteEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface NoteDao {
    @Query("SELECT * FROM note ORDER BY createdAt DESC, id DESC")
    fun observeAll(): Flow<List<NoteEntity>>

    @Query("SELECT * FROM note ORDER BY createdAt DESC, id DESC LIMIT :limit")
    fun observeRecent(limit: Int): Flow<List<NoteEntity>>

    @Query("SELECT DISTINCT date FROM note WHERE date BETWEEN :from AND :to ORDER BY date")
    fun observeDatesInRange(from: String, to: String): Flow<List<String>>

    /** 编辑器按 id 取一条。取不到（被别的设备同步删掉、点进来之前已经删了）返回 null */
    @Query("SELECT * FROM note WHERE id = :id LIMIT 1")
    suspend fun byId(id: Long): NoteEntity?

    @Query("SELECT * FROM note WHERE date = :date ORDER BY createdAt DESC, id DESC LIMIT 1")
    suspend fun latestOn(date: String): NoteEntity?

    @Insert
    suspend fun insert(note: NoteEntity): Long

    @Update
    suspend fun update(note: NoteEntity)

    @Delete
    suspend fun delete(note: NoteEntity)

    @Query("DELETE FROM note")
    suspend fun clearAll()

    @Query("SELECT * FROM note")
    suspend fun getAll(): List<NoteEntity>

    @Insert
    suspend fun insertAll(notes: List<NoteEntity>)
}
