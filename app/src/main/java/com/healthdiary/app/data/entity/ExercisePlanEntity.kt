package com.healthdiary.app.data.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.PrimaryKey
import com.healthdiary.app.data.sync.newSyncId
import com.healthdiary.app.data.sync.nowMs

/**
 * 运动计划：单日（每日重复）或 一周 计划，可整体启用/停用。
 * 由系统推荐生成时 isSystem = true。
 *
 * ## 这个模块的同步单元是「一整个计划」，不是逐条
 *
 * 计划下面挂着 `exercise_plan_item`（条目）和 `exercise_plan_done`（打卡记录），
 * 三者靠**本地自增 id** 串联（`item.planId` → `plan.id`，`done.planItemId` → `item.id`），
 * 而且两个外键都是 `ON DELETE CASCADE`。这让逐条同步很难受：
 *
 * 1. 跨设备时自增 id 对不上——同步过去必须「先落父行拿新 id、再重写子行外键」，
 *    而 `exercise_plan_done` 连 id 列都没有（复合主键是 `planItemId + date`），
 *    根本没地方挂一个稳定的跨设备标识。
 * 2. 删计划/删条目时子行是 **SQLite 引擎按 CASCADE 自己删的，不经过任何 DAO 方法**，
 *    想给它们写删除墓碑都没有可拦截的钩子。
 *
 * 而计划数据量很小（几个计划、几十条条目），所以这里改成：
 * **一个计划连同它的条目和打卡记录序列化成一份 JSON，用 [uid] 当 key 整份上传/下载**。
 * 跨设备不用重映射外键，删子行绕过 DAO 也无所谓——整份文档一起换掉。
 *
 * 代价：两台设备同时改**同一个计划**会互相覆盖（整份文档 last-write-wins）。
 * 单人使用、计划编辑本身低频，这个交换划算。
 *
 * 另一个后果：子表（item/done）**不加同步列**，它们的生命周期完全跟着所属计划走。
 */
@Entity(tableName = "exercise_plan")
data class ExercisePlanEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val name: String,
    val mode: String,              // PlanMode.DAY / PlanMode.WEEK
    val isEnabled: Boolean = true,
    val isSystem: Boolean = false,
    val createdAt: Long = 0L,

    /** 跨设备稳定标识，同时是这份计划文档的同步 key。见类注释 */
    @ColumnInfo(defaultValue = "''") val uid: String = newSyncId(),

    /**
     * 最后修改时刻（epoch 毫秒）。
     *
     * ⚠️ 计划是**整份文档**同步的，所以改条目、勾打卡也要盖这个时间戳——
     * 不然「给计划加了一条运动」会被服务端当成旧数据丢掉。
     * 盖章统一走 `ExercisePlanViewModel.touchPlan()`。
     */
    @ColumnInfo(defaultValue = "0") val updatedAt: Long = nowMs()
)

/** 复制成一份**新计划**：换 uid、盖新时间戳。别用裸 `copy(id = 0)`，理由见类注释 */
fun ExercisePlanEntity.asNewPlan(): ExercisePlanEntity =
    copy(id = 0L, uid = newSyncId(), updatedAt = nowMs())
