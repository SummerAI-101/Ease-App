package com.healthdiary.app.data

import org.json.JSONObject

/**
 * 提醒状态的**纯逻辑**：存储键、编解码、合并。
 *
 * 从 `SettingsStore` 里抽出来的理由只有一个：这三件事都是「给定入参、算出结果」，
 * 不碰 DataStore、不碰 Context。留在 SettingsStore 里的时候，
 * 「已读与完成互不影响」「重复写入不回退」这些性质**只能靠真机点出来**；
 * 抽成 object 之后就能被普通的 JVM 单测钉死（见 docs/reminder-system-audit.md 的验证计划）。
 */
object ReminderState {

    /**
     * 存储键 = 账户归属 + 事件 id。
     *
     * 账户那一段**必须进键**：同一台机器上换了账号，同一个事件（比如同一周的回顾）
     * 是两条互不相干的状态，A 看过不该让 B 也变成已读。
     * 用「长度:内容」前缀而不是裸拼接，是为了让「空归属」和「归属里带冒号」不会撞到一起。
     */
    fun storageId(scope: String, event: ReminderEvent): String =
        "${scope.length}:$scope:${event.id}"

    fun decode(event: ReminderEvent, o: JSONObject): ReminderStatus = ReminderStatus(
        event = event.copy(createdAt = o.optLong("createdAt", event.createdAt)),
        read = o.optBoolean("read"),
        handled = o.optBoolean("handled"),
        completed = o.optBoolean("completed"),
        lastViewedAt = o.optLong("lastViewedAt"),
        posted = o.optBoolean("posted"),
    )

    fun encode(status: ReminderStatus): JSONObject = JSONObject().apply {
        put("id", status.event.id)
        put("type", status.event.type)
        put("recordId", status.event.recordId)
        put("version", status.event.version)
        put("createdAt", status.event.createdAt)
        put("read", status.read)
        put("handled", status.handled)
        put("completed", status.completed)
        put("lastViewedAt", status.lastViewedAt)
        put("posted", status.posted)
    }

    /**
     * 合并一次状态更新。
     *
     * ⚠️ 四个布尔位**一律只增不减**（`||`，不是覆盖）：生产者每次刷新都会把同一个事件
     * 再写一遍（比如列表重建），如果这里直接落新值，用户「已经看过了」的标记就会被抹掉、
     * 提醒原地复活。业务完成（`completed`）只由原业务动作驱动，同样不允许被刷新清掉。
     *
     * [view] 是唯一带副作用的：它把 `read` 推成 true，顺带推进 `lastViewedAt`。
     * [now] 由调用方传入而不是内部取 `System.currentTimeMillis()`，否则这条纯函数就没法测。
     */
    fun merge(
        event: ReminderEvent,
        previous: ReminderStatus?,
        view: Boolean = false,
        handled: Boolean = false,
        completed: Boolean = false,
        posted: Boolean = false,
        now: Long = 0L,
    ): ReminderStatus {
        val base = previous ?: ReminderStatus(event)
        return base.copy(
            // createdAt 是**首次落盘**那个值，刷新时新传入的 event 不该改它
            event = event.copy(createdAt = base.event.createdAt),
            read = base.read || view,
            handled = base.handled || handled,
            completed = base.completed || completed,
            lastViewedAt = if (view) maxOf(base.lastViewedAt, now) else base.lastViewedAt,
            posted = base.posted || posted,
        )
    }
}
