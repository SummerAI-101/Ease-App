package com.healthdiary.app.ui.navigation

import com.healthdiary.app.util.DateUtils
import kotlinx.coroutines.flow.MutableStateFlow

/**
 * 底部导航中间那个「+」当前应该把记录写到哪一天。
 *
 * ## 为什么需要它
 *
 * 「+」长在底部导航栏里（`HealthDiaryRoot`），而**日期是各个页面自己的状态**：
 * 首页 / 饮食 / 运动各有各的「正在查看哪一天」。需求明确要求
 * 「如果正在查看其他日期，记录写入该日期，不是今天」——
 * 所以当前页面要把自己那一份日期发布到这里，「+」再读它。
 *
 * ## 约定
 *
 * - 每个主 Tab（首页/饮食/运动）在自己的日期变化时写入；
 * - 「我的」页没有日期概念，进入时**重置回今天**——否则用户从首页翻到 9/28
 *   再切到「我的」记一笔，会莫名其妙记到 9/28 去；
 * - 退出到子页面（详情页/设置页）时底部导航不显示，「+」也就无从触发，不需要清。
 *
 * 和 `DietNavigation.pendingDate` / `AddButtonState` 是同一类
 * 「跨页面的轻量信号」，都刻意用 `object + MutableStateFlow` 而不是 ViewModel——
 * 它是**导航层**的共享状态，不属于任何一页的数据。
 */
object QuickAddContext {
    /** 正在查看的日期（`yyyy-MM-dd`）。默认今天 */
    val date = MutableStateFlow(DateUtils.today())
}
