package com.healthdiary.app.ui.navigation

import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.withFrameNanos
import kotlinx.coroutines.flow.MutableStateFlow

/**
 * 一次性信号：**这次进首页是为了看「今日计划」那张卡**。
 *
 * 目前只有一个来源：点每日行程提醒的通知本体。首页的卡片顺序是用户可感知的
 * （今日摄入 → 今日计划 → …），提醒指向的那一条在「今日计划」里，
 * 而它经常落在首屏之下 —— 不滚过去的话，用户点完通知看到的是一屏无关的数字。
 *
 * 做成一条全局信号而不是导航参数：首页是**起始目的地**，App 冷启动时它已经在
 * 组合树里了，`LaunchedEffect(Unit)` 里那次 `navigate` 对它不产生任何新事件。
 * 带参数的深链路由在这里没有意义。
 */
object HomeFocus {

    /** 「今日计划」那张卡在首页列表里的 key。滚动定位靠它，不靠下标 —— 见 [scrollToKey] */
    const val AGENDA_KEY = "home_agenda"

    /**
     * 请求号。**0 = 没有请求**，自增即「来一次」。
     *
     * 用计数而不是布尔：连续两次点通知（中间回过首页）也要能各触发一次。
     * 消费掉之后由 [consume] 归零，否则用户下一次正常进首页会被再滚一次。
     */
    val agendaRequest = MutableStateFlow(0)

    fun requestAgenda() {
        agendaRequest.value += 1
    }

    /** 消费掉当前请求。**必须归零**，理由见 [agendaRequest] */
    fun consume() {
        agendaRequest.value = 0
    }
}

/**
 * 把 [key] 那一项滚进视野。
 *
 * ⚠️ 为什么不是「算一个下标然后 `scrollToItem(n)`」：首页那一串 `item {}` 里，
 * 有几项是**条件发射**的（试用横幅、建档引导、今日食谱），下标算不准；
 * 更要紧的是**算错了不会报错**，只会滚到一张无关的卡上。
 * 这里改成逐项往下试、拿 key 对，代价是几步 `scrollToItem`（首屏以上没几项），
 * 好处是首页怎么改都不用回来改这里。
 *
 * `withFrameNanos` 不能省：`scrollToItem` 只是**下了一帧的布局请求**，
 * 同一帧里紧接着读 `layoutInfo` 拿到的还是上一次布局的结果 —— 会一路滚到底都认不出来。
 */
suspend fun LazyListState.scrollToKey(key: String) {
    val total = layoutInfo.totalItemsCount
    if (total <= 0) return
    for (i in 0 until total) {
        scrollToItem(i)
        withFrameNanos { }
        if (layoutInfo.visibleItemsInfo.any { it.key == key }) return
    }
}
