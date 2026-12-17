package com.healthdiary.app.ui.plan

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.healthdiary.app.data.AppContainer
import com.healthdiary.app.util.Calculations
import com.healthdiary.app.util.DateUtils
import com.healthdiary.app.util.Format
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/**
 * 体重三件套：初始（最早一条记录）/ 当前（最新记录）/ 目标（档案）。
 *
 * 首页的「已减体重」仪表、体重变化页、目标体重页都读这一份——
 * 首页那份是 `HomeViewModel` 里的同名词段，两处算法一致是**既有设计**
 * （不同路由各自持有 ViewModel 作用域），不是重复代码。
 */
data class WeightDetail(
    val ready: Boolean = false,
    val initialWeight: Float = 0f,
    val currentWeight: Float = 0f,
    val targetWeight: Float = 0f,
    val recordCount: Int = 0,
    /** 全部体重记录（升序）。「减重进度」卡用它算「近 7 天」和「预计达成」 */
    val records: List<com.healthdiary.app.data.entity.BodyRecordEntity> = emptyList()
) {
    val latestRecord get() = records.lastOrNull()

    /** 已减（负数 = 反弹） */
    val lost: Float get() = initialWeight - currentWeight

    /** 还需减（负数 = 已低于目标） */
    val remaining: Float get() = currentWeight - targetWeight

    /** 进度：初始 → 目标走了多少。0..1 */
    val progress: Float
        get() = if (initialWeight > targetWeight) {
            ((initialWeight - currentWeight) / (initialWeight - targetWeight)).coerceIn(0f, 1f)
        } else 0f

    val progressPct: Int get() = (progress * 100).toInt()
}

/** 体重详情的加载与「改目标体重」这一件事 */
class WeightDetailViewModel(container: AppContainer) : ViewModel() {

    private val app = container
    private val repo = container.repository

    private val _state = MutableStateFlow(WeightDetail())
    val state: StateFlow<WeightDetail> = _state.asStateFlow()

    private val _saving = MutableStateFlow(false)
    val saving: StateFlow<Boolean> = _saving.asStateFlow()
    private val _saved = MutableStateFlow(false)
    val saved: StateFlow<Boolean> = _saved.asStateFlow()

    init {
        load()
    }

    fun load() {
        viewModelScope.launch {
            _state.value = runCatching { compute() }.getOrElse { WeightDetail() }
        }
    }

    private suspend fun compute(): WeightDetail {
        val profile = repo.profileDao.get() ?: return WeightDetail()
        val metrics = repo.currentMetricsOnce()
        val bodies = repo.bodyDao.getAllAsc().filter { it.date <= DateUtils.today() }
        val initial = bodies.firstOrNull()?.weightKg ?: metrics.weightKg
        return WeightDetail(
            ready = true,
            initialWeight = initial,
            currentWeight = metrics.weightKg,
            targetWeight = profile.targetWeightKg,
            recordCount = bodies.size,
            records = bodies
        )
    }

    /**
     * 只改目标体重。
     *
     * ⚠️ 走的是**现成的** `saveProfileWithMetrics`，并且把身高体重原样传回去——
     * 传当前值意味着它内部的「和上次不同才写新记录」两个分支都不会命中，
     * **不会凭空多出一条体重记录**。这是「不要重复创建数据」的关键：
     * 改目标体重不该在体重历史里留下一个点。
     */
    fun saveTarget(newTarget: Float, onSaved: () -> Unit) {
        if (!repo.canEditRecords()) return
        if (_saving.value) return
        val target = newTarget.coerceIn(30f, 200f)
        _saving.value = true
        viewModelScope.launch {
            val profile = repo.profileDao.get()
            val metrics = repo.currentMetricsOnce()
            if (profile != null) {
                repo.saveProfileWithMetrics(
                    profile.copy(targetWeightKg = target),
                    enteredHeightCm = metrics.heightCm,
                    enteredWeightKg = metrics.weightKg
                )
            }
            _saving.value = false
            _saved.value = true
            load()
            onSaved()
        }
    }

    /** 目标体重的合理区间文案，给输入框旁边做提示用 */
    fun hintFor(target: Float, current: Float): String = when {
        target <= 0f -> "还没有设置目标体重"
        target >= current -> "目标不低于当前体重（不想减重的话可以设成一样的）"
        current - target > current * 0.3f -> "要减 ${Format.weight(current - target)} kg，跨度偏大，建议分阶段"
        else -> "还要减 ${Format.weight(current - target)} kg"
    }
}
