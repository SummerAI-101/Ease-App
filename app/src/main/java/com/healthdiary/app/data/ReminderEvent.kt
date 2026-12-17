package com.healthdiary.app.data

/** Identity describes a business occurrence, never the screen displaying it. */
data class ReminderEvent(
    val type: String,
    val recordId: String,
    val version: String,
    val createdAt: Long
) {
    val id: String get() = listOf(type, recordId, version).joinToString(":") { "${it.length}:$it" }

    companion object {
        fun similar(kind: String, first: String, second: String, createdAt: Long): ReminderEvent =
            ReminderEvent("similar.$kind", listOf(first, second).sorted().joinToString("|") { "${it.length}:$it" }, "1", createdAt)
    }
}

/**
 * 一个事件的状态。
 *
 * ⚠️ 「查看 → 已读」这条规则**只在 [ReminderState.merge] 里实现一份**：
 * 之前这里还挂过一个 `viewed(at)`，迁移到 ReminderState 之后就没有调用方了，
 * 留着等于给同一条规则留两处可能走样的实现，所以删掉。
 */
data class ReminderStatus(
    val event: ReminderEvent,
    val read: Boolean = false,
    val handled: Boolean = false,
    val completed: Boolean = false,
    val lastViewedAt: Long = 0,
    val posted: Boolean = false
)
