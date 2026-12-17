package com.healthdiary.app.data.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.PrimaryKey
import com.healthdiary.app.data.sync.newSyncId
import com.healthdiary.app.data.sync.nowMs

/** 手动开销的可选分类（与饮食价格带的 正餐/饮品/零食 并存，便于同一饼图归并） */
val StandaloneExpenseCategories = listOf("正餐", "饮品", "零食", "交通", "购物", "日用", "其他")

/** 收入分类：与支出分类完全分开，避免「工资」混进支出饼图 */
val IncomeCategories = listOf("工资", "奖金", "兼职", "补贴", "红包", "报销", "理财", "其他")

/** 按收支方向取分类表（编辑弹窗、默认值用） */
fun categoriesFor(isIncome: Boolean): List<String> =
    if (isIncome) IncomeCategories else StandaloneExpenseCategories

/**
 * 手动记账条目：与饮食记录里填的「价格」相互独立。
 * 两者均可进入「每日开销」模块并合并统计；本表条目支持增/删/改。
 *
 * 收入与支出共用本表、靠 [isIncome] 区分方向：两者结构完全相同，且永远一起参与结余计算；
 * 分表要多付一倍的 DAO/投影/备份/迁移面积，换不来任何语义收益。
 */
@Entity(tableName = "expense_entry")
data class ExpenseEntryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val date: String,
    /**
     * 正数，方向由 [isIncome] 表达；全额退款后的原账单保留为 0。
     * 现有代码到处是 `amount > 0` 与 `sumOf { amount }` 的语义判断，改成负数会全面波及。
     */
    val amount: Double,
    val category: String? = null,   // 空归入「其他」（查询层 COALESCE）
    val note: String? = null,       // 备注（可空）
    val createdAt: Long = 0L,
    /**
     * 0=支出（默认，老数据/老备份），1=收入。
     * `@ColumnInfo(defaultValue)` 与 `MIGRATION_16_17` 的 `DEFAULT 0` 必须一致——
     * 显式声明后 Room 会在启动时校验，迁移 SQL 漏了 DEFAULT 会直接报错而不是静默通过。
     */
    @ColumnInfo(defaultValue = "0") val isIncome: Int = 0,

    /** 跨设备稳定标识。见 [newSyncId] 里为什么不能用自增 id */
    @ColumnInfo(defaultValue = "''") val uid: String = newSyncId(),

    /** 最后修改时刻（epoch 毫秒）。同步按它做「新的覆盖旧的」 */
    @ColumnInfo(defaultValue = "0") val updatedAt: Long = nowMs(),

    @ColumnInfo(defaultValue = "'CNY'") val currency: String = "CNY"
) {
    val isIncomeBool: Boolean get() = isIncome == 1
}
