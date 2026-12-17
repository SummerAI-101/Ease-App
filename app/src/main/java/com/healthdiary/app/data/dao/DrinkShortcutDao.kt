package com.healthdiary.app.data.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import com.healthdiary.app.data.entity.DrinkShortcutEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface DrinkShortcutDao {
    @Query("SELECT * FROM drink_shortcut ORDER BY sortOrder, slot")
    fun observeAll(): Flow<List<DrinkShortcutEntity>>

    /** 槽位上有唯一索引，REPLACE 保证同一个槽位只会有一行 */
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entry: DrinkShortcutEntity): Long

    @Query("DELETE FROM drink_shortcut WHERE slot = :slot")
    suspend fun deleteBySlot(slot: Int)

    @Query("SELECT COUNT(*) FROM drink_shortcut")
    suspend fun count(): Int

    @Query("DELETE FROM drink_shortcut")
    suspend fun clearAll()

    @Query("SELECT * FROM drink_shortcut ORDER BY sortOrder, slot")
    suspend fun getAll(): List<DrinkShortcutEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(entries: List<DrinkShortcutEntity>)
    @Transaction
    suspend fun add(name: String, volumeMl: Int, caffeineMg: Int): Long {
        val rows = getAll()
        return upsert(DrinkShortcutEntity(slot = (rows.maxOfOrNull { it.slot } ?: 0) + 1,
            name = name, volumeMl = volumeMl, caffeineMg = caffeineMg,
            sortOrder = (rows.maxOfOrNull { it.sortOrder } ?: -1) + 1, createdAt = System.currentTimeMillis()))
    }

    @Transaction
    suspend fun move(slot: Int, direction: Int) {
        val rows = getAll().toMutableList()
        val index = rows.indexOfFirst { it.slot == slot }
        if (index < 0 || index + direction !in rows.indices) return
        java.util.Collections.swap(rows, index, index + direction)
        insertAll(rows.mapIndexed { i, row -> row.copy(sortOrder = i) })
    }

    @Transaction
    suspend fun moveTo(slot: Int, targetSlot: Int) {
        val rows = getAll().toMutableList()
        val from = rows.indexOfFirst { it.slot == slot }
        val to = rows.indexOfFirst { it.slot == targetSlot }
        if (from == -1 || to == -1 || from == to) return
        rows.add(to, rows.removeAt(from))
        insertAll(rows.mapIndexed { index, row -> row.copy(sortOrder = index) })
    }

}
