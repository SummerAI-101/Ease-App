package com.healthdiary.app.ui.agenda

import kotlinx.coroutines.flow.MutableStateFlow

/**
 * 一次性信号：**进行程页之后顺手把「添加行程」面板打开**，日期用哪个。
 *
 * ## 为什么要有它
 *
 * 首页「今日计划」卡片底部那个「＋ 添加行程」和「明天还没有安排 ›」都要求
 * **直接开面板**，而不是只跳到行程页再让用户自己点加号。首页拿不到行程页的
 * 面板状态，所以只能靠一条跨页信号。
 *
 * 和 `ExerciseNavigation` 同一套做法：值即日期，消费掉就置回 null。
 */
object AgendaNavigation {
    /** null = 没有请求。非 null = 要打开添加面板，并且日期默认成这个值 */
    val pendingAdd = MutableStateFlow<String?>(null)

    fun requestAdd(date: String) {
        pendingAdd.value = date
    }

    fun consume() {
        pendingAdd.value = null
    }
}
