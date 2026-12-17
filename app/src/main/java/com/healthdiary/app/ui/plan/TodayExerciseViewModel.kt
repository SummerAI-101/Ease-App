package com.healthdiary.app.ui.plan

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.healthdiary.app.data.AppContainer
import com.healthdiary.app.util.DailyAdvice
import com.healthdiary.app.util.TodayExercisePlan
import com.healthdiary.app.util.TodayPlanEntry
import com.healthdiary.app.util.recommend.exerciseLevelFactor
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/**
 * 今日运动详情。
 *
 * 条目与勾选**全部委托给** [TodayExercisePlan]——和首页那张卡、运动页的计划卡
 * 是同一份 Room 数据、同一个副作用函数。这里一行数据逻辑都不重复实现，
 * 否则就是又造了第三套「今天练什么」。
 */
class TodayExerciseViewModel(container: AppContainer, private val date: String) : ViewModel() {

    private val repo = container.repository
    private val store = container.settingsStore

    /** 目标运动消耗：与计划页顶部那张卡同一套口径（缺口 × 0.6 夹 200–500 × 强度档位） */
    private val _targetKcal = MutableStateFlow(0f)
    val targetKcal: StateFlow<Float> = _targetKcal.asStateFlow()

    val entries: StateFlow<List<TodayPlanEntry>> =
        combine(
            repo.exercisePlanDao.observePlans(),
            repo.exercisePlanDao.observeAllItems(),
            repo.exercisePlanDao.observeDoneForDate(date),
            repo.currentMetrics
        ) { plans, items, done, m ->
            TodayExercisePlan.entries(plans, items, done, date, m.weightKg)
        }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    init {
        viewModelScope.launch {
            val profile = repo.profileDao.get() ?: return@launch
            val deficit = store.planDeficitKcal.first().takeIf { it > 0 } ?: profile.dailyDeficit
            val level = store.planExerciseLevel.first()
            _targetKcal.value =
                (DailyAdvice.exerciseTargetKcal(deficit) * exerciseLevelFactor(level)).coerceIn(100f, 700f)
        }
    }

    fun toggle(entry: TodayPlanEntry, checked: Boolean) {
        if (!repo.canEditRecords()) return
        viewModelScope.launch {
            // 用的是这一页自己的日期（首页可以翻到过去某天），不是「今天」
            TodayExercisePlan.toggle(repo, entry, date, repo.currentMetricsOnce().weightKg, checked)
        }
    }
}
