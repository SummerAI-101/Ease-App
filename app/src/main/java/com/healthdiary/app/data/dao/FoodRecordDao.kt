package com.healthdiary.app.data.dao

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Update
import com.healthdiary.app.data.entity.FoodRecordEntity
import kotlinx.coroutines.flow.Flow

/** 每日花费汇总（趋势图用），total 已 COALESCE 兜底为 0 */
data class DailyExpense(val date: String, val total: Double)
data class DailyIntake(val date: String, val kcal: Double)

/** 分类花费汇总（饼图用），NULL 分类归入「其他」 */
data class CategoryExpense(val category: String, val total: Double)

/** 历史份量样本（学「用户常吃多少克」用） */
data class FoodPortionRow(val foodName: String, val grams: Float)

/**
 * 历史价位样本（推荐引擎估「这道菜大概多少钱」用）。
 * grams 一起带上是为了让调用方做**量纲守卫**：这笔价对应的是多少克，
 * 跟候选的参考份量差太远就不能拿来参考（见 `FoodCandidatePool`）。
 */
data class FoodPriceRow(val foodName: String, val price: Double?, val grams: Float)

@Dao
interface FoodRecordDao {
    @Query("SELECT date, SUM(kcal) AS kcal FROM food_record WHERE date BETWEEN :from AND :to GROUP BY date ORDER BY date")
    fun observeDailyIntake(from: String, to: String): Flow<List<DailyIntake>>

    /** 每个菜名最近一次带图记录；兼容升级前已经拍照保存的食物。 */
    @Query("SELECT * FROM food_record WHERE id IN (SELECT MAX(id) FROM food_record WHERE grams > 0 AND imagePath IS NOT NULL AND imagePath != '' GROUP BY foodName) ORDER BY id DESC")
    fun observeReusablePhotos(): Flow<List<FoodRecordEntity>>

    @Query("SELECT * FROM food_record WHERE date = :date ORDER BY id")
    fun observeByDate(date: String): Flow<List<FoodRecordEntity>>

    /**
     * 同上，但**一次性取**。给「截屏自动生成海报」那条链路用：
     * 那里是在回调里顺手捞一下当天数据，没有收集 Flow 的位置
     * （页面一离开就该结束，留着个 Flow 只是白白多占一个订阅）。
     */
    @Query("SELECT * FROM food_record WHERE date = :date ORDER BY id")
    suspend fun listByDate(date: String): List<FoodRecordEntity>

    /**
     * 某段日期内**单笔**饮食花费的平均值；一条带价格的记录都没有时返回 null。
     *
     * 用 `AVG` 而不是「总和 ÷ 天数」：这里要比的是「这一顿算不算贵」，
     * 分母应该是**笔数**而不是天数——否则一天记三顿的那天会被系统性低估，
     * 而「今天只吃了一顿贵的」反倒会被高估。
     */
    @Query(
        "SELECT AVG(price) FROM food_record " +
            "WHERE price IS NOT NULL AND date BETWEEN :from AND :to"
    )
    suspend fun averagePriceIn(from: String, to: String): Double?

    /** 当月总花费（price 不为空的记录求和） */
    @Query(
        "SELECT COALESCE(SUM(price), 0) FROM food_record " +
            "WHERE price IS NOT NULL AND date BETWEEN :from AND :to"
    )
    fun observeMonthlyExpenseTotal(from: String, to: String): Flow<Double>

    /** 按日汇总花费（趋势图） */
    @Query(
        "SELECT date, COALESCE(SUM(price), 0) AS total FROM food_record " +
            "WHERE price IS NOT NULL AND date BETWEEN :from AND :to " +
            "GROUP BY date ORDER BY date"
    )
    fun observeDailyExpenses(from: String, to: String): Flow<List<DailyExpense>>

    /** 按消费分类汇总（饼图） */
    @Query(
        "SELECT COALESCE(expenseCategory, '其他') AS category, COALESCE(SUM(price), 0) AS total " +
            "FROM food_record WHERE price IS NOT NULL AND date BETWEEN :from AND :to " +
            "GROUP BY expenseCategory ORDER BY total DESC"
    )
    fun observeCategoryExpenses(from: String, to: String): Flow<List<CategoryExpense>>

    /** 当月带花费明细（按日期倒序） */
    @Query(
        "SELECT * FROM food_record WHERE price IS NOT NULL " +
            "AND date BETWEEN :from AND :to ORDER BY date DESC, id DESC"
    )
    fun observeMonthlyExpenseRecords(from: String, to: String): Flow<List<FoodRecordEntity>>

    @Insert
    suspend fun insert(record: FoodRecordEntity): Long

    /** 某天的记录条数（当天首次记录时触发打卡写入用） */
    @Query("SELECT COUNT(*) FROM food_record WHERE date = :date")
    suspend fun countForDate(date: String): Int

    /**
     * 最近 [limit] 条带有效克数的记录，供「常吃份量」统计。
     * 只取最近若干条而不是全表：口味会变，两年前的份量不该主导今天的默认值。
     */
    @Query("SELECT foodName, grams FROM food_record WHERE grams > 0 ORDER BY id DESC LIMIT :limit")
    suspend fun recentPortions(limit: Int): List<FoodPortionRow>

    /**
     * 最近 [limit] 条**记过价**的记录，供推荐引擎估算「一份大概多少钱」。
     *
     * 用户真实记过的价，可信度远高于关键词估算表——这是唯一能拿到真价的来源。
     * 但它是「那一餐这一笔」的价，调用方必须做量纲守卫（同见 [recentPortions] 的份量语义）。
     */
    @Query(
        "SELECT foodName, price, grams FROM food_record " +
            "WHERE price IS NOT NULL ORDER BY id DESC LIMIT :limit"
    )
    suspend fun recentPrices(limit: Int): List<FoodPriceRow>

    @Delete
    suspend fun delete(record: FoodRecordEntity)

    /**
     * 按 id 取一条。
     *
     * 只给「撤销刚加的那条」用：撤销时手上只有 id（新增时回传的那个），
     * 而删除必须拿到整行 —— `HealthRepository.deleteFood` 要 `record.uid` 去写同步墓碑，
     * 光删行的话云端那份下次同步会「长回来」。
     */
    @Query("SELECT * FROM food_record WHERE id = :id")
    suspend fun byId(id: Long): FoodRecordEntity?

    /**
     * 整行覆盖更新。
     *
     * 目前只有一个调用方：「已添加」面板里加减份量。**改克数必须整行写回**，
     * 因为记录里存的是营养快照（见 [FoodRecordEntity] 的注释）——
     * 只改 grams 会让热量和克数对不上，而那个不一致**不会有任何地方报错**。
     */
    @Update
    suspend fun update(record: FoodRecordEntity)

    @Query("SELECT * FROM food_record WHERE date BETWEEN :from AND :to ORDER BY date, id")
    suspend fun byRange(from: String, to: String): List<FoodRecordEntity>

    @Query("SELECT * FROM food_record WHERE date BETWEEN :from AND :to ORDER BY date, id")
    fun observeByRange(from: String, to: String): Flow<List<FoodRecordEntity>>

    @Query("DELETE FROM food_record")
    suspend fun clearAll()

    @Query("SELECT * FROM food_record")
    suspend fun getAll(): List<FoodRecordEntity>

    @Insert
    suspend fun insertAll(records: List<FoodRecordEntity>)
}
