package com.healthdiary.app.data.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.PrimaryKey
import com.healthdiary.app.data.sync.newSyncId
import com.healthdiary.app.data.sync.nowMs

/** 可选消费分类（月度开销饼图用） */
val ExpenseCategories = listOf("正餐", "饮品", "零食")

/** 饮食记录：保存食物名与营养值快照，修改食物库不影响历史 */
@Entity(tableName = "food_record")
data class FoodRecordEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val date: String,                  // yyyy-MM-dd
    val mealType: String,              // breakfast / lunch / dinner / snack
    val foodName: String,
    val grams: Float,
    val kcal: Float,
    val protein: Float,
    val carb: Float,
    val fat: Float,
    val price: Double? = null,          // 花费（元），可选
    val expenseCategory: String? = null, // 消费分类（正餐/饮品/零食），可选
    val imagePath: String? = null,      // 贴纸/食物本图标（内部存储路径），手动添加为 null
    /**
     * 用户点「添加 / 确认加入」那一刻的时间戳（epoch millis，按本地时区解释）。
     *
     * 和 [date] 是两回事：[date] 是这条记录**算在哪一天**（可以补记昨天），
     * 这个是**操作实际发生的时间**——用来在同一分钟内区分两次操作，也是列表里显示的那个「19:28」。
     *
     * `defaultValue = "0"` 服务于两处：老库迁移（ALTER 加列必须给 DEFAULT）和旧备份导入
     * （备份里没这个键 → 0）。0 在界面上表现为**不显示时间**，不会冒出一个 1970 年。
     */
    @ColumnInfo(defaultValue = "0") val createdAt: Long = 0L,
    /** 跨设备稳定标识。见 [newSyncId] 里为什么不能用自增 id */
    @ColumnInfo(defaultValue = "''") val uid: String = newSyncId(),

    /** 最后修改时刻（epoch 毫秒）。同步按它做「新的覆盖旧的」 */
    @ColumnInfo(defaultValue = "0") val updatedAt: Long = nowMs(),
    /** Whole photographed portion. Null in older records means their saved weight is 100%. */
    @ColumnInfo(defaultValue = "NULL") val portionReferenceGrams: Float? = null,
    val booheeCode: String? = null,
    /** Additional nutrients per 100 g as returned during recognition. */
    val booheeNutrientsJson: String? = null
)

/** 复制成一条**新记录**：换 uid、盖新时间戳。别用裸 `copy(id = 0)`，理由见 [WaterLogEntity] */
fun FoodRecordEntity.asNewRecord(): FoodRecordEntity = copy(id = 0L, uid = newSyncId(), updatedAt = nowMs())

