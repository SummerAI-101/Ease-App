package com.healthdiary.app.data.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import com.healthdiary.app.data.sync.newSyncId
import com.healthdiary.app.data.sync.nowMs

/**
 * 一条学习记录 —— 知行模块的核心数据，统计和日历全部由它算出来。
 *
 * ## 为什么 [planId] 可以为空
 *
 * 需求明确要求「即使用户没有创建学习计划，也必须可以直接记录学习」。
 * 所以计划是**可选**的归属，不是前置条件。
 * [planId] 为 0 表示「没关联计划」（用 0 而不是 null：Room 的可空外键要多一层判空，
 * 而这里的「没有」只有一个含义）。
 *
 * ⚠️ **计划被删除时这条记录不删**（见 `StudyRepository.deletePlan`）：
 * 它把 [planId] 清成 0、留下 [planName] 这份快照。
 * 于是「删了计划但学习成果还在」在界面上仍然读得出「当时学的是哪门」。
 *
 * ## 时长只有一列
 *
 * [minutes] 是**实际学习时长**（分钟）。没有「计划时长」这一列：
 * 计划时长属于计划（`StudyPlanEntity.dailyMinutes`），记录里存的是真实发生的量。
 * 两者混在一列里正是「算不清到底学了多久」的根源。
 *
 * ## 索引
 *
 * `date` 是几乎每个查询（今日/本周/本月/日历/连续天数）的入口，[planId] 是计划详情的入口
 * ——两个都建索引。学习记录是这几张表里唯一会长到几千行的表。
 */
@Entity(
    tableName = "study_record",
    indices = [Index("date"), Index("planId")]
)
data class StudyRecordEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    /** yyyy-MM-dd，**本机时区** */
    val date: String,
    /** 关联计划；0 = 没有关联计划。计划删除时会被清成 0，记录本身保留 */
    val planId: Long = 0L,
    /**
     * 当时的计划名/学习对象（快照）。
     * 计划还在时界面优先显示计划的当前名字，计划没了就用这一份。
     */
    val planName: String = "",
    /** 分类名（同 `StudyPlanEntity.category` 的约定：存名字，不存 id） */
    val category: String = "",
    /** HH:mm，空串 = 没填 */
    val startHhmm: String = "",
    /** HH:mm，空串 = 没填。[minutes] 才是权威时长，这两个只是给人看的 */
    val endHhmm: String = "",
    /** **实际学习时长**（分钟）。> 0 是硬约束，保存前校验 */
    val minutes: Int,
    /** 这次学了什么（必填） */
    val content: String,
    /** 章节 / 知识点，可选 */
    val chapter: String = "",
    /** 心得笔记，可选 */
    val note: String = "",
    /** 来源：`manual` 手动记的 / `timer` 计时器记的。统计里两者一视同仁，**不重复计** */
    val source: String = "manual",

    @ColumnInfo(defaultValue = "''") val uid: String = newSyncId(),
    val createdAt: Long = nowMs(),
    @ColumnInfo(defaultValue = "0") val updatedAt: Long = nowMs()
)

/** 来源常量。放在实体旁边，免得各处写字面量写错一个字就筛不出来 */
object StudySource {
    const val MANUAL = "manual"
    const val TIMER = "timer"
}
