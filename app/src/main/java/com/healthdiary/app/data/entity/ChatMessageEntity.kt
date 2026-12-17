package com.healthdiary.app.data.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.PrimaryKey
import com.healthdiary.app.data.sync.newSyncId
import com.healthdiary.app.data.sync.nowMs

/**
 * 与 AI 的对话消息。
 *
 * ⚠️ **提问时**才会把「数据摘要 + 最近几条对话」发给用户自己配置的 AI 服务商，
 * 这一点没变；变的是**登录同步后，历史消息本身也会存到同步服务端**
 * （此前文案写的是「纯本地」）。不想让它上云就别登录账号。
 */
@Entity(tableName = "chat_message")
data class ChatMessageEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    /** "user" 或 "assistant" */
    val role: String,
    val text: String,
    val createdAt: Long = 0L,
    /**
     * 这条回答里**待用户确认的记录**（`RecordDraft` 的 JSON 数组）。
     *
     * 存在消息行上而不是另开一张表：草稿的生命周期完全跟着消息走——确认、取消、
     * 或永远不管它，都只影响这一条回答。分表要多付一份 DAO/同步/迁移的面积，
     * 还要处理「消息删了、草稿成孤儿」。
     *
     * 空串 = 这条消息没有待确认记录（普通问答，以及所有老消息）。
     */
    @ColumnInfo(defaultValue = "''") val draftJson: String = "",
    /** 跨设备稳定标识。见 [newSyncId] 里为什么不能用自增 id */
    @ColumnInfo(defaultValue = "''") val uid: String = newSyncId(),

    /** 最后修改时刻（epoch 毫秒）。同步按它做「新的覆盖旧的」 */
    @ColumnInfo(defaultValue = "0") val updatedAt: Long = nowMs()
) {
    val isUser: Boolean get() = role == "user"
}
