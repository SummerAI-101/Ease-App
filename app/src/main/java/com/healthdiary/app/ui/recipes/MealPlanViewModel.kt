package com.healthdiary.app.ui.recipes

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.healthdiary.app.data.AppContainer
import com.healthdiary.app.data.mealplan.MealPlan
import com.healthdiary.app.data.mealplan.MealPlanCatalog
import com.healthdiary.app.data.mealplan.MealPlanCatalogLoader
import com.healthdiary.app.data.mealplan.MealPlanSchedule
import com.healthdiary.app.data.mealplan.MealPlanScene
import com.healthdiary.app.data.mealplan.starterPlan
import com.healthdiary.app.data.mealplan.buildCustomMealPlan
import com.healthdiary.app.data.mealplan.savedCustomMenus
import com.healthdiary.app.util.Calculations
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.CancellationException

/** 分类筛选里「全部」那一档。数据文件里没有这个分类，是 UI 自己加的 */
const val CATEGORY_ALL = "全部"
internal const val CATEGORY_PERSONAL = "我的定制"

/** Catalog and scheduling use the same menu servings. */
class MealPlanViewModel(private val container: AppContainer) : ViewModel() {

    private val repo = container.repository
    private val settings = container.settingsStore

    /** 内置方案数据。读不到就是 null，页面显示空态，不崩 */
    val catalog: MealPlanCatalog? = MealPlanCatalogLoader.load(container.appContext)

    fun findPlan(id: String): MealPlan? = MealPlanCatalogLoader.findPlan(container.appContext, id)

    val personalPlans: StateFlow<List<MealPlan>> = settings.customMealPlans
        .map { raw -> savedCustomMenus(raw).mapNotNull { menu -> catalog?.buildCustomMealPlan(menu) }.asReversed() }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val routineBurn: StateFlow<Float?> = combine(repo.profileDao.observe(), repo.currentMetrics) { profile, metrics ->
        if (profile == null || profile.age < 18 || profile.gender !in listOf("男", "女") || !metrics.isComplete) {
            null
        } else {
            val bmr = Calculations.bmr(metrics.weightKg, metrics.heightCm, profile.age, profile.gender)
            Calculations.tdee(bmr, profile.activityLevel).takeIf { it.isFinite() && it > 0f }
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    private val _query = MutableStateFlow("")
    val query: StateFlow<String> = _query.asStateFlow()

    private val _category = MutableStateFlow(CATEGORY_ALL)
    val category: StateFlow<String> = _category.asStateFlow()

    /** 方案列表只按搜索和主题筛选，周期直接显示在各方案卡片上。 */
    val plans: StateFlow<List<MealPlan>> = combine(_query, _category) { q, c ->
        val all = catalog?.plans.orEmpty()
        all.filter { p ->
            (c == CATEGORY_ALL || p.category == c) &&
                (q.isBlank() || p.name.contains(q, true) || p.tags.any { it.contains(q, true) })
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), catalog?.plans.orEmpty())

    /** 分类标签。数据文件里出现过哪些就显示哪些，另加最前面的「全部」 */
    val categories: List<String> = listOf(CATEGORY_ALL, CATEGORY_PERSONAL) + catalog?.categories.orEmpty()

    val recommendedPlan: StateFlow<MealPlan?> = combine(
        settings.healthSetupPlan, repo.profileDao.observe(), repo.currentMetrics
    ) { chosenId, profile, metrics ->
        val weightLoss = profile?.let { it.age >= 18 && it.targetWeightKg > 0f && it.targetWeightKg < metrics.weightKg } == true
        val scene = MealPlanScene.entries.firstOrNull { chosenId == it.balanced || chosenId == it.weightLoss }
            ?: MealPlanScene.HOME
        catalog?.starterPlan(weightLoss, scene)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), catalog?.starterPlan(false))

    /**
     * 当前进行中的方案 id；null = 没有。
     *
     * 套用前要问一句「当前有进行中的食谱，替换后未吃的计划餐会被清除（已吃的记录保留）」，
     * 判据就是它。
     */
    val activePlanId: StateFlow<String?> = repo.observeRecipeReference()
        .map { it?.planId }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    /** 套用是否成功，给页面弹提示用 */
    private val _applied = MutableStateFlow<String?>(null)
    val applied: StateFlow<String?> = _applied.asStateFlow()

    /** 刚停止使用的方案名，给页面弹轻提示用 */
    private val _stopped = MutableStateFlow<String?>(null)
    val stopped: StateFlow<String?> = _stopped.asStateFlow()

    private val _error = MutableStateFlow<String?>(null)
    val error = _error.asStateFlow()
    private var changingSchedule = false

    fun setQuery(q: String) { _query.value = q }

    fun setCategory(c: String) { _category.value = c }

    fun clearApplied() { _applied.value = null }

    fun clearStopped() { _stopped.value = null }
    fun clearError() { _error.value = null }

    fun apply(plan: MealPlan, startDate: String) {
        changeSchedule("食谱套用失败，请重试") {
            repo.setRecipeReference(MealPlanSchedule.targets(plan, startDate))
            _applied.value = plan.name
        }
    }

    fun stopUsing(plan: MealPlan) {
        changeSchedule("食谱更新失败，请重试") {
            repo.clearRecipeReference(plan.id)
            _stopped.value = plan.name
        }
    }

    private fun changeSchedule(errorMessage: String, change: suspend () -> Unit) {
        if (changingSchedule) return
        changingSchedule = true
        viewModelScope.launch {
            try {
                change()
            } catch (cancel: CancellationException) {
                throw cancel
            } catch (_: Exception) {
                _error.value = errorMessage
            } finally {
                changingSchedule = false
            }
        }
    }
}

/** 详情页底部那行固定小字。**每一页都显示**，不是可关的提示 */
const val MEAL_PLAN_DISCLAIMER = "热量为估算值，仅供参考，不能替代医生或营养师的建议"
