package com.healthdiary.app.ui.diet

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.healthdiary.app.data.BodyMetrics
import com.healthdiary.app.data.HealthRepository
import com.healthdiary.app.data.SettingsStore
import com.healthdiary.app.data.energy.EnergyService
import com.healthdiary.app.data.entity.FoodRecordEntity
import com.healthdiary.app.data.entity.ProfileEntity
import com.healthdiary.app.util.DailyAdvice
import com.healthdiary.app.util.DateUtils
import com.healthdiary.app.util.DayEnergy
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/** 每日饮食推荐（按档案目标计算，纯参考） */
data class DietAdvice(
    val target: Float,
    val items: List<DailyAdvice.MealSuggestion>,
    val note: String
)

class DietViewModel(
    private val repo: HealthRepository,
    private val settings: SettingsStore,
    private val energy: EnergyService
) : ViewModel() {

    val scrollAnchors = mutableMapOf<String,DietScrollAnchor>()
    val recordsLoadedDate = MutableStateFlow<String?>(null)

    private val _date = MutableStateFlow(DateUtils.today())
    val date: StateFlow<String> = _date.asStateFlow()

    /**
     * 当天的目标摄入 / 还可吃 / 缺口（统一口径，见 `util/DailyEnergy.kt`）。
     * ⚠️ 页面**不要**再拿 `BMR × 活动系数 − 档案缺口` 现算了：那样首页是计划缺口、
     * 这里是档案缺口，同一屏点进去两个数对不上。
     */
    val dayEnergy: StateFlow<DayEnergy?> =
        _date.flatMapLatest { energy.observe(it) }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    val nearbyEnergy = _date.flatMapLatest { date ->
        energy.observeRange(DateUtils.addDays(date, -3), DateUtils.addDays(date, 3))
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyMap())

    val recipeTarget = _date.flatMapLatest { repo.mealPlanTargetDao.observe(it) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    val records: StateFlow<List<FoodRecordEntity>> =
        _date.flatMapLatest { day -> repo.foodRecordDao.observeByDate(day).onEach { recordsLoadedDate.value=day } }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val profile: StateFlow<ProfileEntity?> =
        repo.profileDao.observe().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    /** 当前身高/体重（最新记录优先，用于建议摄入计算） */
    val metrics: StateFlow<BodyMetrics> =
        repo.currentMetrics.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), BodyMetrics(0f, 0f))

    /** 「饮食」页的每日饮食推荐：当天已“确定今日安排”则按清单拆三餐，否则用通用推荐 */
    val advice: StateFlow<DietAdvice?> =
        // 用餐时间偏好也进 combine：饮食页顶部的推荐卡与计划页显示的是同一套四餐，
        // 时间不一致的话，用户会觉得两页在说两件事
        // 第五路换成 dayEnergy（它本身就跟着 _date 走）——目标摄入回到统一口径，
        // 不再在这里拿 `档案缺口` 现算一份。
        combine(profile, metrics, settings.planTodayFlow, settings.planMealTimesFlow, dayEnergy) { p, m, plan, times, day ->
            val target = day?.targetIntake ?: 0f
            if (p == null || !m.isComplete || m.heightCm <= 0f || m.weightKg <= 0f ||
                p.age <= 0 || p.targetWeightKg <= 0f || target <= 0f
            ) {
                null
            } else {
                val today = DateUtils.today()
                val date = _date.value
                // 四餐建议只有一份来源（`MealPlan.slots`，见 [DailyAdvice.dietRecommendation]）。
                // 这里以前会读 `plan_today.foods`（计划页那份「确定今日安排」的清单）——
                // 那份清单已经下线，两个分支本来也落在同一个函数上，所以只剩一条路。
                // `mealVariant` 仍要带上，且**只认今天**：那是「今天换到第几套文案」，
                // 存的日期不是今天就该回到第 0 套，否则昨天换过的文案会飘到今天。
                val variant = if (plan.date == today && date == today) plan.mealVariant else 0
                DietAdvice(
                    target,
                    DailyAdvice.dietRecommendation(target, times, variant),
                    DailyAdvice.dietBreakdownNote(target)
                )
            }
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    fun setDate(d: String) {
        _date.value = d
    }

    suspend fun updateRecord(record: FoodRecordEntity, editLinkedExpense: Boolean = false) {
        repo.requireEditableRecords()
        require(record.id > 0 && record.foodName.isNotBlank()) { "请填写食物名称" }
        require(record.grams.isFinite() && record.grams > 0 &&
            listOf(record.kcal, record.protein, record.carb, record.fat).all { it.isFinite() && it >= 0 }) { "重量或营养数据无效" }
        check(repo.foodRecordDao.byId(record.id)?.uid == record.uid) { "这条记录已不存在，请刷新后重试" }
        repo.updateFood(record, editLinkedExpense)
    }

    fun delete(record: FoodRecordEntity) {
        if (!repo.canEditRecords()) return
        // 走仓库而不是直接 foodRecordDao.delete：删除要留下同步墓碑，
        // 否则另一台设备下次同步会把它当新记录又传回来
        viewModelScope.launch { repo.deleteFood(record) }
    }
}
