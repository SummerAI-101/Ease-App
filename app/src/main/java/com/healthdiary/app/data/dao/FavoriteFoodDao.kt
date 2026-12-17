package com.healthdiary.app.data.dao

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Update
import com.healthdiary.app.data.entity.FavoriteFoodEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface FavoriteFoodDao {
    /** 按最近使用倒序（常吃页「最近使用」） */
    @Query("SELECT * FROM favorite_food ORDER BY lastUsedAt DESC, id DESC")
    fun observeRecent(): Flow<List<FavoriteFoodEntity>>

    /** 按使用次数倒序（常吃页「最常用」） */
    @Query("SELECT * FROM favorite_food ORDER BY useCount DESC, lastUsedAt DESC, id DESC")
    fun observeFrequent(): Flow<List<FavoriteFoodEntity>>

    /** 名称唯一查询，用于收藏去重（同名更新） */
    @Query("SELECT * FROM favorite_food WHERE name = :name LIMIT 1")
    suspend fun byName(name: String): FavoriteFoodEntity?

    @Insert
    suspend fun insert(entry: FavoriteFoodEntity): Long

    @Update
    suspend fun update(entry: FavoriteFoodEntity)

    @Delete
    suspend fun delete(entry: FavoriteFoodEntity)

    @Query("DELETE FROM favorite_food")
    suspend fun clearAll()

    @Query("SELECT * FROM favorite_food")
    suspend fun getAll(): List<FavoriteFoodEntity>

    @Insert
    suspend fun insertAll(entries: List<FavoriteFoodEntity>)
}
