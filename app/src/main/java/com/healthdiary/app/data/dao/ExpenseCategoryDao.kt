package com.healthdiary.app.data.dao

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import com.healthdiary.app.data.entity.CategoryColorChoices
import com.healthdiary.app.data.entity.CategoryIcons
import com.healthdiary.app.data.entity.ExpenseCategoryEntity
import com.healthdiary.app.data.entity.defaultExpenseCategories
import kotlinx.coroutines.flow.Flow

// Count ledger entries across months and currencies. Food prices are expenses only.
private const val CATEGORY_ORDER = """
    SELECT c.* FROM expense_category c
    LEFT JOIN (
        SELECT isIncome, name, SUM(n) AS uses FROM (
            SELECT isIncome, category AS name, COUNT(*) AS n FROM expense_entry
            GROUP BY isIncome, category
            UNION ALL
            SELECT 0 AS isIncome, expenseCategory AS name, COUNT(*) AS n FROM food_record
            WHERE price IS NOT NULL GROUP BY expenseCategory
        ) GROUP BY isIncome, name
    ) AS usage ON usage.isIncome = c.isIncome AND usage.name = c.name
    ORDER BY c.isIncome, COALESCE(usage.uses, 0) DESC, c.sortOrder, c.id
"""

@Dao
abstract class ExpenseCategoryDao {
    @Query(CATEGORY_ORDER)
    abstract fun observeByUsage(): Flow<List<ExpenseCategoryEntity>>

    @Query(CATEGORY_ORDER)
    abstract suspend fun getByUsage(): List<ExpenseCategoryEntity>

    @Query("SELECT * FROM expense_category ORDER BY isIncome, sortOrder, id")
    abstract fun observeAll(): Flow<List<ExpenseCategoryEntity>>

    @Query("SELECT * FROM expense_category ORDER BY isIncome, sortOrder, id")
    abstract suspend fun getAll(): List<ExpenseCategoryEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    abstract suspend fun insert(entry: ExpenseCategoryEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    abstract suspend fun insertAll(entries: List<ExpenseCategoryEntity>)

    @Update
    abstract suspend fun update(entry: ExpenseCategoryEntity)

    @Delete
    abstract suspend fun delete(entry: ExpenseCategoryEntity)

    @Query("SELECT COUNT(*) FROM expense_category")
    abstract suspend fun count(): Int

    @Query("DELETE FROM expense_category")
    abstract suspend fun clearAll()

    @Transaction
    open suspend fun ensurePresets() {
        val existing = getAll().associateBy { it.isIncome to it.name }
        val updates = defaultExpenseCategories().mapNotNull { preset ->
            val current = existing[preset.isIncome to preset.name]
            when {
                current == null -> preset
                !current.isDefault -> null
                else -> preset.copy(id = current.id).takeUnless { it == current }
            }
        }
        if (updates.isNotEmpty()) insertAll(updates)
    }

    @Transaction
    open suspend fun saveCustom(entry: ExpenseCategoryEntity) {
        val categories = getAll()
        if (entry.id != 0L) {
            check(categories.any { it.id == entry.id && !it.isDefault }) { "分类已变更，请重新打开" }
        }
        val others = categories.filter { it.id != entry.id }
        val reserved = others + defaultExpenseCategories()
        check(reserved.none { it.isIncome == entry.isIncome && it.name == entry.name }) { "已经有同名的分类了" }
        check(entry.icon in CategoryIcons.all && reserved.none { it.icon == entry.icon }) { "这个图标已被占用，请换一个" }
        check(entry.color in CategoryColorChoices && reserved.none { it.color == entry.color }) { "这个颜色已被占用，请换一个" }
        if (entry.id == 0L) {
            val lastOrder = reserved.filter { it.isIncome == entry.isIncome }.maxOf { it.sortOrder }
            insert(entry.copy(sortOrder = lastOrder + 1))
        } else {
            update(entry)
        }
    }
}
