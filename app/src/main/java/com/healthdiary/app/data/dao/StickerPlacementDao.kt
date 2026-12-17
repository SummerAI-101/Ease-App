package com.healthdiary.app.data.dao

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.Query
import com.healthdiary.app.data.entity.StickerPlacementEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface StickerPlacementDao {
    @Query("SELECT * FROM sticker_placement ORDER BY date DESC, id DESC")
    fun observeAll(): Flow<List<StickerPlacementEntity>>

    @Query("SELECT * FROM sticker_placement WHERE date = :date")
    suspend fun byDate(date: String): List<StickerPlacementEntity>

    @Insert
    suspend fun insert(placement: StickerPlacementEntity): Long

    @Delete
    suspend fun delete(placement: StickerPlacementEntity)

    @Query("DELETE FROM sticker_placement")
    suspend fun clearAll()

    @Query("SELECT * FROM sticker_placement")
    suspend fun getAll(): List<StickerPlacementEntity>

    @Insert
    suspend fun insertAll(placements: List<StickerPlacementEntity>)
}
