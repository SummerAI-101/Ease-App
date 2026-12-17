package com.healthdiary.app.data.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.PrimaryKey

/**
 * 「计划餐」：一键套用食谱方案之后，某天某餐**该吃什么**——而且是**还没吃**的那一份。
 *
 * ## 为什么单独一张表，而不是给 `food_record` 加一个 planned 列
 *
 * 摄入统计全部走 `food_record` **全表扫**（`FoodRecordDao.byRange` / `observeByRange`，
 * 被日报 / 周报 / 首页 / AI 反馈 / 收据 / 每日评估等十几处调用），**没有任何过滤条件**。
 * 加列就得在那十几处逐个补 WHERE —— 漏掉一个就静默把计划餐算进摄入，
 * 属于「不报错、但数字全错」那类最难查的坑。放独立表则**天然零侵入**：现有统计一行都不用改。
 *
 * 表里只存**没吃的**：点「已吃」会在同一个事务里写一条 [FoodRecordEntity] 并把这行删掉。
 * 所以「替换方案时清掉未吃的、保留已吃的」这句话，落地就是 `DELETE WHERE planId = ?`
 * —— 已吃的早就不在这张表里了。
 *
 * ## 为什么 planId / startDate / dayIndex 冗余在每一行
 *
 * 让「进行中的是哪套、从哪天开始、今天是第几天」**从任意一行都能直接算出来**，
 * 于是不需要第二处状态，也就不可能出现「状态说第 3 天、行数据说第 5 天」这种对不上。
 * 代价是冗余 —— 单机单人场景下，冗余比双份状态便宜得多。
 *
 * ## 刻意**不加** uid
 *
 * 这是**本机进行中的临时状态**，不上云（归 `SyncScope.deviceGlobal`）：
 * 换手机后「进行中的食谱」没了，但已经吃掉的饮食记录照常同步。
 * 也因此**不进备份** —— 恢复一份三天前的备份却把过期的计划餐带回来，只会更困惑。
 */
@Entity(tableName = "planned_meal")
data class PlannedMealEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    /** 这一餐算在哪天，yyyy-MM-dd */
    val date: String,
    /** 方案里的第几天，1 起 */
    val dayIndex: Int,
    /** 哪套方案（`meal_plans.json` 里的 id） */
    val planId: String,
    /** 这套方案从哪天开始（冗余，见类注释） */
    val startDate: String,
    /** MealType：breakfast / lunch / dinner / snack */
    val mealType: String,
    val foodName: String,
    val grams: Float,
    /**
     * 营养值是这一餐实际安排份量的绝对值，
     * 口径与 [FoodRecordEntity] 完全一致 —— 点「已吃」时直接搬过去，不用再算一遍。
     */
    val kcal: Float,
    val protein: Float,
    val carb: Float,
    val fat: Float,
    @ColumnInfo(defaultValue = "0") val createdAt: Long = 0L
)
