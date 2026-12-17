package com.healthdiary.app.data.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.PrimaryKey
import com.healthdiary.app.data.sync.newSyncId
import com.healthdiary.app.data.sync.nowMs

/**
 * 个人笔记（原「饮食笔记」，2026-10 改名并重新设计）。
 *
 * ⚠️ 表名仍是 `note`、字段名一律没动 —— 改名只改了界面文案，
 * 动的只有新增的三列。老数据升级后自动拿默认模板、没有心情，一条都不会丢。
 */
@Entity(tableName = "note")
data class NoteEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val date: String,                  // yyyy-MM-dd
    val content: String,
    val createdAt: Long = 0L,
    /** 跨设备稳定标识。见 [newSyncId] 里为什么不能用自增 id */
    @ColumnInfo(defaultValue = "''") val uid: String = newSyncId(),

    /** 最后修改时刻（epoch 毫秒）。同步按它做「新的覆盖旧的」 */
    @ColumnInfo(defaultValue = "0") val updatedAt: Long = nowMs(),

    /**
     * 卡片版式编号，0..7，对应 `NoteTemplates` 里那 8 个（见 `noteTemplateIds`）。
     *
     * `0` = 纸条（默认）。**老笔记一律落成 0**，所以升级后历史笔记长得和以前一样朴素，
     * 不会突然变成某张花哨的卡。
     */
    @ColumnInfo(defaultValue = "0") val templateId: Int = 0,

    /**
     * 纸张颜色编号，0..4，对应 `NotePapers` 里那 5 支（奶油 / 薄荷 / 雾蓝 / 淡粉 / 暖灰）。
     *
     * `0` = 奶油（默认），**老笔记一律落成它**。
     *
     * ⚠️ 这个值**只对「用纸张底色」的版式有意义**：便利贴和小票有自己的底色，
     * 它们会忽略这一列（编辑页在那两个版式下会把颜色选择行整行隐藏）。
     * 但列仍然照常存 —— 用户从便利贴切回纸条时，上一次挑的颜色要还在。
     */
    // Since v210, values >=10000 encode stamp ID and ink independently of layout.
    // Legacy paper values 0..4 remain readable. This field already travels with note sync/backup.
    @ColumnInfo(defaultValue = "0") val colorId: Int = 0,

    /**
     * 心情等级 1..5（低落 → 特别开心）。
     *
     * ⚠️ **可空，而且 null 是一个有意义的值**：它是「这条笔记没选心情」，
     * 不是「心情是第 0 级」。首页圆点条、时间线预览都靠它区分「有心情」和「没心情」。
     * 所以取值一律走 `NoteMood.byLevel()`，别在外面写 `moodLevel ?: 0`。
     */
    val moodLevel: Int? = null,

    /**
     * 小角色编号。**预留字段，当前恒为 0**，界面上还没有任何地方读它。
     *
     * 加它是因为 `res/drawable-nodpi/mascot_<id>_mood_<n>` 这套按名查找的约定
     * 需要一个稳定的编号来源；先把列留着，将来接第二个角色时不用再迁一次库。
     */
    @ColumnInfo(defaultValue = "0") val mascotId: Int = 0,

    /** App-owned relative photo paths, retained with the note and included in local backups. */
    @ColumnInfo(defaultValue = "'[]'") val photosJson: String = "[]"
)
