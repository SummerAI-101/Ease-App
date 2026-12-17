package com.healthdiary.app.data.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.PrimaryKey
import com.healthdiary.app.data.sync.newSyncId
import com.healthdiary.app.data.sync.nowMs

/**
 * 喝水打卡：每次打卡一条。
 *
 * 饮品名与咖啡因都是**写入时的快照**，不是指向 `drink_shortcut` 的外键——
 * 和 `food_record.expenseCategory` 同一个理由：之后把「咖啡」改名成「美式」、
 * 或把某个快捷槽位清空，都不该回头改写历史记录（改名会让旧记录挂在一个
 * 不存在的名字上，删槽会让旧记录变成孤儿）。
 */
@Entity(tableName = "water_log")
data class WaterLogEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val date: String,                  // yyyy-MM-dd
    val amountMl: Int,
    /** 饮品名快照。老数据全是水，DEFAULT '水' 语义正好正确 */
    @ColumnInfo(defaultValue = "'水'") val drinkName: String = "水",
    /** 本次摄入的咖啡因（mg）。0 = 不含咖啡因 */
    @ColumnInfo(defaultValue = "0") val caffeineMg: Int = 0,
    /** 写入时盖章；0 = 没有时间，界面不显示（同 food_record.createdAt） */
    @ColumnInfo(defaultValue = "0") val createdAt: Long = 0L,

    /** 跨设备稳定标识。见 [newSyncId] 里为什么不能用自增 id */
    @ColumnInfo(defaultValue = "''") val uid: String = newSyncId(),

    /** 最后修改时刻（epoch 毫秒）。同步按它做「新的覆盖旧的」 */
    @ColumnInfo(defaultValue = "0") val updatedAt: Long = nowMs()
)

/**
 * 复制成一条**新记录**：换 uid、盖新时间戳。
 *
 * ⚠️ 本库「修改一条记录」的既有写法是「读出来 → 改 → `copy(id = 0)` 重新 insert」。
 * 那种地方必须换成它——`copy()` 会把旧 uid 一起带过去，而同步是按 uid 合并的，
 * 结果是「新记录覆盖了原记录」，用户会发现自己多加的那杯水把上一杯顶掉了。
 */
fun WaterLogEntity.asNewRecord(): WaterLogEntity =
    copy(id = 0L, uid = newSyncId(), updatedAt = nowMs())
