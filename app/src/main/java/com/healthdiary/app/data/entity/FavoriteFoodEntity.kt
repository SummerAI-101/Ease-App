package com.healthdiary.app.data.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import com.healthdiary.app.data.sync.newSyncId
import com.healthdiary.app.data.sync.nowMs

/**
 * 常吃收藏：一次「份量默认 + 整份营养快照」。
 * calories/protein/carbs/fat 对应 defaultGrams 一整份的量（从常吃加入且改克重时按 grams/defaultGrams 折算）。
 * name 唯一：收藏同名食物时更新已有记录而非新建。
 *
 * ⚠️ **`name` 上的唯一索引对同步有影响**：两台设备各自收藏了同名的「苹果」时，
 * 它们是 uid 不同的两条记录，按 uid 合并会让两条都想插进来、撞唯一约束。
 * `SyncEngine.applyFavorites` 因此改成**按名字认亲**，不是按 uid。
 */
@Entity(
    tableName = "favorite_food",
    indices = [Index(value = ["name"], unique = true)]
)
data class FavoriteFoodEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val name: String,
    val defaultGrams: Float,
    val calories: Float,
    val protein: Float,
    val carbs: Float,
    val fat: Float,
    val useCount: Int = 0,
    val lastUsedAt: Long = 0L,  // 最近使用时间戳（毫秒）

    /**
     * 收进常吃时的那一餐（`MealType` 的值）。空串 = 不知道（v41 之前的老数据）。
     *
     * 为什么收下这个字段：原型「我的常吃」顶部按**餐次**筛（全部/早餐/午餐/晚餐/加餐），
     * 而收藏本身是「一份食物」、和餐次无关。这里存的是**你把它收进常吃的那一餐**，
     * 当作「这道菜通常哪一餐吃」的近似。
     *
     * ⚠️ **老数据一律留空串**，在「全部」里照常显示、不被任何单餐命中 ——
     * 不给它编一个默认餐次冒充「它属于早餐」。要改口径就在这里改，别在筛选处兜底。
     */
    @ColumnInfo(defaultValue = "''") val meal: String = "",
    /** 跨设备稳定标识。见 [newSyncId] 里为什么不能用自增 id */
    @ColumnInfo(defaultValue = "''") val uid: String = newSyncId(),

    /** 最后修改时刻（epoch 毫秒）。同步按它做「新的覆盖旧的」 */
    @ColumnInfo(defaultValue = "0") val updatedAt: Long = nowMs()
)
