package com.healthdiary.app.data.dao

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Update
import com.healthdiary.app.data.entity.ExpenseEntryEntity
import kotlinx.coroutines.flow.Flow

/**
 * 手动记账条目 DAO：独立于饮食价格（food_record.price）。
 * 趋势/饼图复用 FoodRecordDao 的 DailyExpense / CategoryExpense 投影类型。
 *
 * ⚠️ 本表同时存收入与支出，靠 `isIncome` 列区分方向。
 * 所有区间查询把 `isIncome` 作为**必填参数且不给默认值**——
 * 这样任何漏改的调用点都是编译错误，而不是静默把收入算进开销、让报表数字翻倍。
 * （反向注意：`FoodRecordDao` 里所有 `price` 查询**不要**加这个过滤，饮食价格恒为支出。）
 */
@Dao
interface ExpenseDao {

    @Query("SELECT * FROM expense_entry WHERE id = :id LIMIT 1")
    suspend fun byId(id: Long): ExpenseEntryEntity?

    @Query("SELECT * FROM expense_entry WHERE uid = :uid LIMIT 1")
    suspend fun byUid(uid: String): ExpenseEntryEntity?

    @Insert
    suspend fun insert(entry: ExpenseEntryEntity): Long

    @Update
    suspend fun update(entry: ExpenseEntryEntity)

    @Delete
    suspend fun delete(entry: ExpenseEntryEntity)

    /** currency=null reads the shared ledger, including records created before currency switching. */
    /** 区间内指定方向的全部条目（按日期倒序），供模块/编辑列表用 */
    @Query(
        "SELECT * FROM expense_entry WHERE date BETWEEN :from AND :to AND isIncome = :isIncome AND (:currency IS NULL OR currency = :currency) " +
            "ORDER BY date DESC, id DESC"
    )
    fun observeByRange(from: String, to: String, isIncome: Int, currency: String? = "CNY"): Flow<List<ExpenseEntryEntity>>

    /** 区间内指定方向的全部条目（suspend，供报表/表格一次性读取） */
    @Query(
        "SELECT * FROM expense_entry WHERE date BETWEEN :from AND :to AND isIncome = :isIncome AND (:currency IS NULL OR currency = :currency) " +
            "ORDER BY date, id"
    )
    suspend fun byRange(from: String, to: String, isIncome: Int, currency: String? = "CNY"): List<ExpenseEntryEntity>

    @Query("SELECT * FROM expense_entry WHERE date BETWEEN :from AND :to AND isIncome = :isIncome AND currency = 'CNY' " +
        "AND amount >= :minimum AND amount < :maximum ORDER BY date DESC, createdAt DESC")
    suspend fun paymentCandidates(from: String, to: String, minimum: Double, maximum: Double, isIncome: Int = 0): List<ExpenseEntryEntity>

    /** 区间总金额（指定方向） */
    @Query(
        "SELECT COALESCE(SUM(amount), 0) FROM expense_entry " +
            "WHERE date BETWEEN :from AND :to AND isIncome = :isIncome AND (:currency IS NULL OR currency = :currency)"
    )
    fun observeTotal(from: String, to: String, isIncome: Int, currency: String? = "CNY"): Flow<Double>

    /** 按日汇总（趋势图），与饮食价格合并展示 */
    @Query(
        "SELECT date, COALESCE(SUM(amount), 0) AS total FROM expense_entry " +
            "WHERE date BETWEEN :from AND :to AND isIncome = :isIncome AND (:currency IS NULL OR currency = :currency) " +
            "GROUP BY date ORDER BY date"
    )
    fun observeDailyTotals(from: String, to: String, isIncome: Int, currency: String? = "CNY"): Flow<List<DailyExpense>>

    /** 按分类汇总（饼图），NULL 归「其他」 */
    @Query(
        "SELECT COALESCE(category, '其他') AS category, COALESCE(SUM(amount), 0) AS total " +
            "FROM expense_entry WHERE date BETWEEN :from AND :to AND isIncome = :isIncome AND (:currency IS NULL OR currency = :currency) " +
            "GROUP BY COALESCE(category, '其他') ORDER BY total DESC"
    )
    fun observeCategoryTotals(from: String, to: String, isIncome: Int, currency: String? = "CNY"): Flow<List<CategoryExpense>>

    // 以下与方向无关，保持不变（备份/清空必须同时覆盖收入与支出）

    @Query("DELETE FROM expense_entry")
    suspend fun clearAll()

    @Query("SELECT * FROM expense_entry")
    suspend fun getAll(): List<ExpenseEntryEntity>

    /**
     * 有多少条记录在用这个分类名（**不区分收支方向**）。
     * 删除自定义分类前拿它提示用户影响面。
     *
     * 注意这里查的是 `category` **字符串**而不是外键——记录里存的就是名字，
     * 所以删掉分类不会让记录失效，只是它的颜色/图标回退成默认灰。
     */
    @Query("SELECT COUNT(*) FROM expense_entry WHERE COALESCE(category, '其他') = :name")
    suspend fun countByCategory(name: String): Int

    @Insert
    suspend fun insertAll(entries: List<ExpenseEntryEntity>)
}
