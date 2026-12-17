package com.healthdiary.app.data.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.PrimaryKey
import com.healthdiary.app.data.sync.newSyncId
import com.healthdiary.app.data.sync.nowMs

/**
 * 「知行」的一个学习计划。
 *
 * ## 和运动计划（`exercise_plan`）没有任何关系
 *
 * 两张表结构像、名字像，但**刻意不复用**：学习时长不进运动统计、学习记录不写进
 * `exercise_record`（需求写死的）。合成一张表的收益是省一张表，代价是每个查询都要
 * 多带一个「这是不是学习」的谓词，漏一处就把两边算混——而那种错不会报错，只会
 * 让用户的运动时长悄悄变大。
 *
 * ## 分类存名字，不存 id
 *
 * [category] 存的是分类名（如 `英语`），不是外键。
 * 建一张 `study_category` 表、让记录引用它的 id 会更「规范」，但那样一删分类就有两种
 * 坏结果：要么历史记录变成孤儿（查不出分类名），要么得写一套级联规则。
 * 需求明确要求「删除分类后历史数据不得丢失或崩溃」——**存名字天然满足这一条**：
 * 分类删了，那条记录仍然写着「当时学的是英语」。
 * 代价是重命名分类不会回填历史记录，这是有意的：记录记的是当时的事实。
 *
 * ## 状态
 *
 * [paused] 为真时不再生成待学任务，但历史记录和统计一概照旧。
 * **没有「删除」状态**：删除是真的删行（见 `StudyRepository.deletePlan`，
 * 它会先把关联记录的 `planId` 清空而不是连带删掉）。
 */
@Entity(tableName = "study_plan")
data class StudyPlanEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val name: String,
    /** 分类名。内置分类见 `StudyCategory.presets`，用户可自定义 */
    val category: String = "",
    /** 这个计划要达成什么。一句话，展示在卡片和详情里 */
    val goal: String = "",
    /** 每日目标时长（**分钟**）。统计里「计划时长」一律指它，实际学了多久看记录 */
    val dailyMinutes: Int = 30,
    /** yyyy-MM-dd（本机时区，同 `food_record.date`） */
    val startDate: String,
    /** 结束日期，空串 = 不限。空串而不是 null：这一列的语义就是「没有结束日期」 */
    val endDate: String = "",
    /**
     * 重复周期，见 [com.healthdiary.app.util.StudyRepeat]。
     * `daily` = 天天；`weekly` = 每周固定几天（见 [repeatDays]）；`custom` = 自定义日期
     */
    val repeat: String = "daily",
    /**
     * `repeat = weekly` 时生效：**周几**，逗号分隔的 1..7（1 = 周一）。
     * 空串 = 没设，等同于每天。
     */
    val repeatDays: String = "",
    /**
     * `repeat = custom` 时生效：**具体日期**列表，逗号分隔的 `yyyy-MM-dd`。
     * 需求里的「自定义重复日期」就是这一档——它不是周期，是点名的几天。
     */
    val customDates: String = "",
    val paused: Int = 0,
    val note: String = "",

    /** 跨设备稳定标识。见 [newSyncId] 里为什么不能用自增 id */
    @ColumnInfo(defaultValue = "''") val uid: String = newSyncId(),

    /** 创建时刻（epoch 毫秒）。「最近添加」这类排序读它 */
    val createdAt: Long = nowMs(),

    /** 最后修改时刻（epoch 毫秒） */
    @ColumnInfo(defaultValue = "0") val updatedAt: Long = nowMs()
)
