package com.healthdiary.app.data.entity

import androidx.room.Entity
import androidx.room.PrimaryKey

/**
 * 一条行程的提醒设置。**逐条独立，不是全局一个。**
 *
 * ## 为什么不往 `agenda_item` 上加一列
 *
 * 因为**自动项经常在表里没有行**。`agenda_item` 里的自动项（记录体重、今日打卡、
 * 按周几重复的运动）只在「那一天被打开看过」时才由 `AgendaSeeder` 补插；
 * 用户明天还没看过，表里就没有明天的行。设置存到那一行上，等于存进一个还不存在的地方。
 * 所以提醒**另起一张表**，挂在稳定的键上。
 *
 * ## 键的两种语义（**这是整套设计的关键**）
 *
 * | 来源 | [key] | 含义 |
 * |---|---|---|
 * | 自建项 `custom` | `"c:<id>"` | **这一天这一条**，一次性 |
 * | 自动项 `auto` | `"d:<refKey>"` | **这个习惯**，之后每天都提醒 |
 *
 * 自建项必须是「一次性」—— 用户为某天下午 3 点的「去体检」设提醒，
 * 不该明年今天再响一次。自动项反过来：为「记录体重」设了提醒，
 * 就是要每天到点提醒，绑日期反而要天天重设。
 *
 * ⚠️ `refKey` 对自建项是**空串**（见 `AgendaItemEntity`），所以自建项只能按 `id` 认，
 * 这也是两者必须分成两种键的原因。
 */
@Entity(tableName = "agenda_reminder")
data class AgendaReminderEntity(
    /** `"c:<id>"` 或 `"d:<refKey>"`。见类注释 */
    @PrimaryKey val key: String,

    /**
     * 提前多少分钟。**0 = 准时**。
     *
     * 存偏移量而不是绝对时刻：行程本身的时间改了，提醒自动跟着走 ——
     * 存绝对时间的话，用户把「吃药」从 8:00 挪到 9:00，提醒还停在 7:55。
     */
    val offsetMin: Int = 0
) {
    companion object {
        fun forCustom(itemId: Long) = "c:$itemId"
        fun forAuto(refKey: String) = "d:$refKey"

        /** 提前量的可选档位。**顺序即 UI 里的展示顺序** */
        val PRESETS = listOf(
            0 to "准时",
            5 to "提前 5 分钟",
            15 to "提前 15 分钟",
            30 to "提前 30 分钟",
            60 to "提前 1 小时"
        )
    }
}
