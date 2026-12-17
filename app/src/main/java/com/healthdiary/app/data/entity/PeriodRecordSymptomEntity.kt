package com.healthdiary.app.data.entity

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index

/**
 * 某天的记录 ↔ 症状标签 的关联（多对多）。
 *
 * 复合主键 `(recordId, symptomId)`，同一天同一个症状只会有一行（重复勾选自动忽略），
 * 形状同 `exercise_plan_done` 的 `(planItemId, date)`。
 *
 * 两个外键都是 `CASCADE`：
 * - 删掉某天的记录（「取消标记」）→ 它的症状关联自动清掉；
 * - 删掉一个自定义标签 → 引用它的关联行自动清掉。
 *
 * ⚠️ **`recordId` 是复合主键的最左列，自带索引，不要再显式声明**（同 `exercise_plan_done`
 * 为什么没有 `indices`）。但 `symptomId` 不在最左，**必须显式建索引**，
 * 否则删标签时的级联查找会全表扫描。
 *
 * ⚠️ 写这张表时**绝不能用 `@Insert(onConflict = REPLACE)` 更新 `period_record`**：
 * Room 开着 `PRAGMA foreign_keys = ON`，SQLite 的 REPLACE 语义是「先 DELETE 冲突行再 INSERT」，
 * 那次 DELETE 会顺着 CASCADE 把当天的症状**静默清空**。
 * `PeriodRecordDao` 因此只用普通 `@Insert`（ABORT）+ `@Query("UPDATE ...")`。
 */
@Entity(
    tableName = "period_record_symptom",
    primaryKeys = ["recordId", "symptomId"],
    foreignKeys = [
        ForeignKey(
            entity = PeriodRecordEntity::class,
            parentColumns = ["id"],
            childColumns = ["recordId"],
            onDelete = ForeignKey.CASCADE
        ),
        ForeignKey(
            entity = PeriodSymptomEntity::class,
            parentColumns = ["id"],
            childColumns = ["symptomId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("symptomId")]
)
data class PeriodRecordSymptomEntity(
    val recordId: Long,
    val symptomId: Long
)
