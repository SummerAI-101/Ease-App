package com.healthdiary.app.ui.plan

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.healthdiary.app.data.AppContainer
import com.healthdiary.app.util.ActivityLevel
import com.healthdiary.app.util.DayEnergy
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch

/**
 * 「热量缺口」那张卡拆开之后的样子。
 *
 * ## 数字全部来自 `container.energy`，这一页只负责排版
 *
 * 首页那个大数是**全天总消耗 − 已摄入**，这一页存在的唯一理由就是把它解释清楚，
 * 所以两者必须是同一套口径、同一个数据源。这里读的就是首页用的那个 `EnergyService`，
 * 任何一处自己再算一遍都会让「同一屏点进去数字对不上」。
 *
 * ## 等式（口径见 `util/DailyEnergy.kt`）
 *
 * ```
 * 全天总消耗 = 基础代谢 + 全天活动消耗
 * 实际热量缺口 = 全天总消耗 − 今日摄入
 * 目标摄入   = 全天总消耗 − 每日目标缺口
 * 今日还可吃 = 目标摄入 − 已吃下     （可为负，如实显示）
 * ```
 *
 * 「全天活动消耗」那一项分两种情形，界面上必须标出来（用户分不清「896 是我记的」
 * 还是「算出来的」时，这一页就白做了）：
 * - 当天「日常」记录填了消耗 → 用记录里的值。**它已经包含当天的专项运动**，
 *   所以等式里不再单列运动，只在下面补一句「运动已含在内、不重复计入」。
 * - 没填 → 按活动水平估算 `BMR × (活动系数 − 1)`，并**加上**当天的专项运动（两行分列）。
 *
 * ⚠️ 日期是**参数**（首页翻到哪天，这里就是哪天的账），不要退回写死 `DateUtils.today()`；
 * 数据本身就是 `Flow`，所以新增 / 修改 / 删除饮食或运动记录后这一页会自己刷新，
 * 不需要退出重进。
 */
data class CalorieDetail(
    val ready: Boolean = false,
    val energy: DayEnergy = DayEnergy(),
    val activityLabel: String = ""
) {
    /** 今日热量缺口 = 全天总消耗 − 今日摄入 */
    val gap: Float get() = energy.gap

    /** 缺口为负（吃多了）时标题换成「热量盈余」；界面上的数字一律取绝对值、不带负号 */
    val gapLabel: String get() = if (gap < 0f) "热量盈余" else "热量缺口"

    /** 标题右侧那行小字：写的就是当前用的这条公式 */
    val formulaLabel: String get() = "全天总消耗 − 已摄入"
}

/** 热量详情：只读，没有任何编辑（摄入/运动的编辑各自在饮食页与运动页） */
class CalorieDetailViewModel(container: AppContainer, private val date: String) : ViewModel() {

    /**
     * `null` = 数据源还没发过第一帧（加载中）。**不要**用默认的 `CalorieDetail()` 当初始值
     * ——那会让「先完善身高、体重与年龄」在冷启动时闪一下再变成真的账。
     * 同 `HomeViewModel.Loaded` 的三态约定。
     */
    private val _state = MutableStateFlow<CalorieDetail?>(null)
    val state: StateFlow<CalorieDetail?> = _state.asStateFlow()

    init {
        viewModelScope.launch {
            combine(
                container.energy.observe(date),
                container.repository.profileDao.observe()
            ) { e, profile ->
                CalorieDetail(
                    ready = e.ready,
                    energy = e,
                    activityLabel = ActivityLevel.label(profile?.activityLevel ?: 1)
                )
            }.collect { _state.value = it }
        }
    }
}
