package com.healthdiary.app.data.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.PrimaryKey
import com.healthdiary.app.data.sync.newSyncId
import com.healthdiary.app.data.sync.nowMs

/**
 * 「今日行程」里的一条安排。
 *
 * ## 这一页是什么
 *
 * **「今天我准备做什么」**，不是当天记录的镜像。所以这里**没有**早餐/午餐/晚餐/加餐——
 * 那些属于饮食模块。自动出现的只有三件事，且都要用户真的开了对应功能：
 * 运动（有启用的计划）、记录体重、今日打卡。
 *
 * ## 为什么自动项也要落库
 *
 * 那三件事本来可以由记录和计划现算，不必存。但需求要求「自动生成的也能改、也能删」——
 * 用户完全可以不吃打卡、把体重挪到晚上。一旦允许改删，就必然要有个地方记住
 * 「这一条被改成了 08:30」「这一条被删了」，否则下次打开它又原样长回来。
 *
 * 所以自动项**在当天第一次用到时就地落库**（[source] = `auto`，[refKey] 是它的稳定键），
 * 之后只做「补插缺失的」：已存在的行一律不动，删掉的（[hidden] = 1）也照样占着 key，
 * 于是永远不会复活。用户新建的条目 [source] = `custom`。
 *
 * ⚠️ **「用户删掉了它」和「生成它的功能关掉了」是两回事**，不能共用 [hidden]：
 * - 删掉 = `hidden = 1`，永久生效，重开也不复活；
 * - 功能关掉 = **这一行根本不动**，渲染时按活跃 refKey 滤掉（见 `AgendaPlan.entriesFor`）。
 *
 * 混用的话，用户把「记录体重」关掉一次就等于永久删掉了它，再打开也回不来。
 *
 * ⚠️ **完成状态不在这里**（[done] 只对 custom 有意义）。
 * 自动项的「完成」一律从真实记录推导——运动看 `exercise_plan_done`、体重看
 * `body_record`、打卡看 `checkin_record`。独立存一份的话迟早和数据对不上：
 * 用户在运动页取消勾选，行程上那个勾还亮着，而且**永远没人会去修它**。
 *
 * 字段与既有各表的约定保持一致（`uid` / `updatedAt` 给将来的同步留路，
 * 虽然 v1 只存本机、没有对应的 `SyncModule`）。
 */
@Entity(tableName = "agenda_item")
data class AgendaItemEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    /** yyyy-MM-dd，**本机时区**（同 `food_record.date`，见 `DateUtils.today()`） */
    val date: String,
    /** 见 [com.healthdiary.app.util.AgendaKind] 的 id */
    val type: String,
    /** HH:mm。非法值当作没设、回落到该类别的默认时间 */
    val timeHhmm: String,
    val title: String,
    val note: String = "",
    /** `auto`（由运动计划/开关推导）或 `custom`（用户自建） */
    val source: String,
    /**
     * 自动项的稳定键，形如 `ex:<planItemId>` / `weight` / `checkin`。自建项留空。
     * 补插时靠它判断「这一条是不是已经有了」，渲染时靠它判断「生成它的功能还开着吗」。
     */
    val refKey: String = "",
    /** **只对 [source] = `custom` 有意义**。自动项的勾选状态从记录推导，不读这一列 */
    val done: Int = 0,
    /** 用户删掉的**自动项**留的一枚软删标记（防复活）。自建项是直接删行 */
    val hidden: Int = 0,

    /** 跨设备稳定标识。见 [newSyncId] 里为什么不能用自增 id */
    @ColumnInfo(defaultValue = "''") val uid: String = newSyncId(),

    /** 最后修改时刻（epoch 毫秒）。同步按它做「新的覆盖旧的」 */
    @ColumnInfo(defaultValue = "0") val updatedAt: Long = nowMs()
)
