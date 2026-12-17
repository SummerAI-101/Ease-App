package com.healthdiary.app.data.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.PrimaryKey
import com.healthdiary.app.data.sync.nowMs

/**
 * 一条学习提醒的配置。
 *
 * ## 三种类型（[type]）
 *
 * - [StudyRemindType.DAILY] —— **每日固定时间**提醒去学习。可以多天重复（[weekdays]）。
 * - [StudyRemindType.PENDING_GOAL] —— **今天还没达成目标**时，在 [timeHhmm] 提醒一次。
 *   它和 DAILY 的区别是「有条件的」：今天的实际学习时长已经够了就不响
 *   （判据在 `StudyReminderReceiver` 里现查库，不是排期时算的）。
 * - [StudyRemindType.PLAN_END] —— 某个计划**结束前一天**提醒一次，[planId] 指向它。
 *
 * ## 为什么提醒也要落库
 *
 * 排期本身在 AlarmManager 里，但「用户配了什么」不能只存在闹钟里：
 * 系统升级、重启、权限被撤销都会把闹钟清掉，而用户下次打开 App 必须看到
 * 他上次设的开关还是开着的。所以配置在库里，`StudyReminder.sync` 每次按库里这份
 * **全量重排**（同 `AgendaReminder.sync` 的做法：幂等、不做增量 diff）。
 *
 * ## 重复日 [weekdays]
 *
 * 逗号分隔的 1..7（1 = 周一），空串 = 每天。
 * 用字符串而不是位掩码：这一列要能被人直接在库里读出来，位掩码读出来是 `42`。
 */
@Entity(tableName = "study_reminder")
data class StudyReminderEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    /** 见 [StudyRemindType] */
    val type: String,
    /** HH:mm */
    val timeHhmm: String = "20:00",
    /** 逗号分隔的 1..7；空串 = 每天 */
    val weekdays: String = "",
    val enabled: Int = 1,
    /** 关联计划；0 = 不关联（每日提醒和未达标提醒都不关联） */
    val planId: Long = 0L,
    /** 展示用的一句话，冗余存一份，免得列表为了显示一个名字去 join */
    val label: String = "",
    @ColumnInfo(defaultValue = "0") val updatedAt: Long = nowMs()
)

object StudyRemindType {
    const val DAILY = "daily"
    const val PENDING_GOAL = "pending"
    const val PLAN_END = "plan_end"
}
