package com.healthdiary.app.data.entity

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

/**
 * 周期记录的症状标签（**配置表，不是记录表**）——
 * 「预置 8 个 + 用户自己加」的字典，同 `expense_category` / `drink_shortcut` 的形状。
 *
 * 一天可以勾多个症状，所以关联不在本表里，而在 `period_record_symptom`（子表）。
 * 这是本项目**第一处多选**：全库既无 `@TypeConverter` 也无 CSV 列，
 * 用子表才能写出「80% 的周期里出现痛经」这类按周期聚合的统计。
 *
 * `name` 上带唯一索引：让预置补种幂等，也让备份导入不会插出两条「痛经」。
 *
 * ⚠️ `isPreset` 的行**不允许删除**（SQL 层就带 `AND isPreset = 0`，从任何入口都删不掉）——
 * 预置标签被大量历史记录引用，删了会让统计表出现一堆无名条目。
 */
@Entity(
    tableName = "period_symptom",
    indices = [Index(value = ["name"], unique = true)]
)
data class PeriodSymptomEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val name: String,
    val sortOrder: Int = 0,
    val isPreset: Boolean = false,
    val createdAt: Long = 0L
)

/**
 * 预置症状的**唯一来源**。
 *
 * 三处都要用它，且必须完全一致：
 * ① `MIGRATION_28_29`（老库升级时灌数据）
 * ② 新建库的启动补种（`seedPeriodSymptomsIfEmpty`——Room 直接建表、不走迁移，不补就没有标签）
 * ③ 备份导入后若标签表为空时的兜底
 *
 * 所以这里**只写一份**，另外两处都从它生成——分头手抄迟早会走样，
 * 而且走样了不会报错，只会默默少几个标签（同 `defaultExpenseCategories()` 的教训）。
 *
 * ⚠️ 迁移里那份是**硬编码中文字面量**（`MIGRATION_27_28` 同理）：迁移是某个时间点的快照，
 * 引用本函数会随它一起漂移，同一份旧库在不同版本上迁出不同结果。
 */
fun defaultPeriodSymptoms(): List<PeriodSymptomEntity> = listOf(
    "痛经", "腰酸", "乳房胀痛", "头痛", "情绪波动", "疲倦", "腹胀", "长痘"
).mapIndexed { index, name ->
    PeriodSymptomEntity(name = name, sortOrder = index, isPreset = true)
}
