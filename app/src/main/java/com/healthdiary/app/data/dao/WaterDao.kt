package com.healthdiary.app.data.dao

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.Query
import com.healthdiary.app.data.entity.WaterLogEntity
import kotlinx.coroutines.flow.Flow

/** 按日汇总的投影 */
data class WaterDailyTotal(val date: String, val total: Int)

/**
 * 按饮品汇总的投影（统计页的占比圆环）。
 *
 * ⚠️ SQL 里的 `AS` 别名必须和这里的属性名**逐字相同**，否则 Room 只给一条警告、
 * 字段恒为 0，是那种不报错但数据全错的坑。
 */
data class DrinkShare(val drinkName: String, val totalMl: Int, val totalCaffeine: Int)

@Dao
interface WaterDao {
    @Query("SELECT * FROM water_log WHERE date = :date ORDER BY id")
    fun observeByDate(date: String): Flow<List<WaterLogEntity>>

    @Query("SELECT COALESCE(SUM(amountMl), 0) FROM water_log WHERE date = :date")
    fun observeTotalByDate(date: String): Flow<Int>

    @Query("SELECT date, COALESCE(SUM(amountMl), 0) AS total FROM water_log WHERE date BETWEEN :from AND :to GROUP BY date ORDER BY date")
    fun observeTotalsByRange(from: String, to: String): Flow<List<WaterDailyTotal>>

    /** 逐日咖啡因摄入（mg），统计页的咖啡因图表用 */
    @Query("SELECT date, COALESCE(SUM(caffeineMg), 0) AS total FROM water_log WHERE date BETWEEN :from AND :to GROUP BY date ORDER BY date")
    fun observeDailyCaffeine(from: String, to: String): Flow<List<WaterDailyTotal>>

    /** 区间内各饮品的份量与咖啡因合计，按份量倒序（占比圆环按这个顺序上色） */
    @Query(
        "SELECT drinkName, COALESCE(SUM(amountMl), 0) AS totalMl, " +
            "COALESCE(SUM(caffeineMg), 0) AS totalCaffeine FROM water_log " +
            "WHERE date BETWEEN :from AND :to GROUP BY drinkName ORDER BY totalMl DESC"
    )
    fun observeDrinkShares(from: String, to: String): Flow<List<DrinkShare>>

    /** 区间内的记录条数：为 0 时统计页整体走空态，不留白图 */
    @Query("SELECT COUNT(*) FROM water_log WHERE date BETWEEN :from AND :to")
    fun observeCountByRange(from: String, to: String): Flow<Int>

    @Insert
    suspend fun insert(entry: WaterLogEntity): Long

    @Delete
    suspend fun delete(entry: WaterLogEntity)

    @Query("DELETE FROM water_log")
    suspend fun clearAll()

    @Query("SELECT * FROM water_log")
    suspend fun getAll(): List<WaterLogEntity>

    @Insert
    suspend fun insertAll(entries: List<WaterLogEntity>)
}
