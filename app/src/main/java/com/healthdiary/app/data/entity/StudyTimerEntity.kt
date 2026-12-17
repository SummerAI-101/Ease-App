package com.healthdiary.app.data.entity

import androidx.room.Entity
import androidx.room.PrimaryKey

/**
 * 正在跑的那次计时。**全表最多一行**（`id = 1`，见 `StudyRepository.timerFlow`）。
 *
 * ## 为什么必须落库
 *
 * 计时器不能只活在内存里：切页面、退到后台、系统把进程杀了，回来时
 * 「已经学了 23 分钟」必须还在。所以真正的状态是这张表，界面只是它的一个视图。
 *
 * ## 时长是「算」出来的，不是「累」出来的
 *
 * [accumulatedMs] 只记**已经结算过的**有效毫秒，[resumedAt] 是本段开始跑的时刻。
 * 当前这一段的时长 = `now - resumedAt`（运行时），总时长 = 两者相加。
 * 界面每秒重画的那个数字**只用于显示**，关掉界面不影响它——
 * 「每秒 UI 加 1 秒」那种写法一旦掉帧或进后台就会越走越慢，最后记下来的时长是错的。
 *
 * ## 暂停
 *
 * [paused] 为真时把 `now - resumedAt` 结算进 [accumulatedMs]，然后把 [resumedAt] 清零。
 * 暂停期间 `resumedAt = 0`，任何时刻计算都不会把暂停时间算进去。
 *
 * ## 跨日
 *
 * 只记 [startedAt]（这一段整段开始的时刻），跨日拆分在**保存时**按实际时间区间算
 * （见 `StudyTimer.finish`）。不在这里按天切段：切段要维护一张区间表，
 * 而 99% 的学习不会跨午夜，为它加一张表不划算。
 */
@Entity(tableName = "study_timer")
data class StudyTimerEntity(
    /** 恒为 1。用常量主键而不是自增：这张表就是「当前那一次」，没有历史 */
    @PrimaryKey val id: Int = SINGLETON_ID,
    /** 关联计划；0 = 不关联（直接开始学） */
    val planId: Long = 0L,
    /** 展示用：计划名或「自由学习」 */
    val title: String = "",
    /** 整段计时的开始时刻（epoch 毫秒）。**每段恢复都不改它**，跨日拆分要用 */
    val startedAt: Long = 0L,
    /** 本次开始学习那一天的 `yyyy-MM-dd`。跨日拆分的锚点 */
    val startDate: String = "",
    /** 已经结算过的有效学习毫秒（不含当前这一段） */
    val accumulatedMs: Long = 0L,
    /** 当前这一段开始跑的时刻；0 = 当前处于暂停 */
    val resumedAt: Long = 0L,
    /** 1 = 暂停中 */
    val paused: Int = 0,
    /**
     * 已经保存成学习记录了吗。防「结束」按钮被点两次造成两条记录。
     * 保存成功后置 1，界面看到它就回到首页。
     */
    val saved: Int = 0
) {
    companion object {
        const val SINGLETON_ID = 1
    }
}
