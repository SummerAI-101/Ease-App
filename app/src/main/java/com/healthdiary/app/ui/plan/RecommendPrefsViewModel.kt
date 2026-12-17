package com.healthdiary.app.ui.plan

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.healthdiary.app.data.AppContainer
import com.healthdiary.app.data.nutrition.NutritionNormalizer
import com.healthdiary.app.util.DateUtils
import com.healthdiary.app.util.recommend.RecommendPrefs
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/**
 * 「AI 推荐设置」页。
 *
 * 所有编辑都作用在**内存里的这一份副本**上，只有点「保存推荐设置」才落盘——
 * 这样用户中途返回不会留下半套设置，也避免了每勾一下就写一次 DataStore。
 */
class RecommendPrefsViewModel(container: AppContainer) : ViewModel() {

    private val store = container.settingsStore

    /**
     * ⚠️ 初始值是 **null 而不是 `RecommendPrefs()`**。
     *
     * 默认值在「还没加载完」的那一瞬间会呈现一个**看起来真实但错误**的状态——
     * 这里就是「什么都没有勾」。用户完全可能在这一瞬间点了保存，把空值写进盘，
     * 把他原来所有的设置清光。所以加载完成前不渲染任何控件（见 Screen 里的骨架）。
     * 同样的坑在 `SettingsStore.badgeMilestoneShown` 那里已经踩过一次了。
     */
    private val _prefs = MutableStateFlow<RecommendPrefs?>(null)
    val prefs: StateFlow<RecommendPrefs?> = _prefs.asStateFlow()

    /** 当前这份是从旧偏好（「喜欢什么」）迁移来的、用户还没确认过 —— 顶部给一次提示 */
    private val _migrated = MutableStateFlow(false)
    val migrated: StateFlow<Boolean> = _migrated.asStateFlow()

    private val _saving = MutableStateFlow(false)
    val saving: StateFlow<Boolean> = _saving.asStateFlow()
    private val _saved = MutableStateFlow(false)
    val saved: StateFlow<Boolean> = _saved.asStateFlow()

    init {
        viewModelScope.launch {
            val p = store.recommendPrefsOnce()
            _prefs.value = p
            // 「没保存过」但已经有内容 = 这是迁移出来的
            _migrated.value = !p.isSet && (
                p.availableFoods.isNotEmpty() || p.diningMethods.isNotEmpty() ||
                    p.customFoods.isNotEmpty() || p.exerciseTypes.isNotEmpty() ||
                    p.customExercises.isNotEmpty()
                )
        }
    }

    /** 每次编辑后把「已保存」的状态清掉，免得按钮一直顶着「已保存 ✓」 */
    private fun edit(f: (RecommendPrefs) -> RecommendPrefs) {
        val cur = _prefs.value ?: return
        _prefs.value = f(cur)
        _saved.value = false
    }

    fun toggleDining(id: String) = edit { p ->
        p.copy(diningMethods = p.diningMethods.toggle(id))
    }

    fun setBudget(id: String) = edit { p -> p.copy(dailyFoodBudget = id) }

    fun setDuration(id: String) = edit { p -> p.copy(exerciseDuration = id) }

    fun setOtherRequests(text: String) = edit { p -> p.copy(otherRequests = text) }

    fun toggleAvoid(id: String) = edit { p ->
        p.copy(avoidRules = p.avoidRules.toggle(id))
    }

    fun toggleFood(tag: String) = edit { p ->
        p.copy(availableFoods = p.availableFoods.toggle(tag))
    }

    fun toggleExercise(tag: String) = edit { p ->
        p.copy(exerciseTypes = p.exerciseTypes.toggle(tag))
    }

    /**
     * 添加自定义食物：**同时进「全集」和「已选中」**。
     *
     * 用户是想要它才会去输的，加完不勾上等于加了个寂寞。加完之后他当然可以取消勾选
     * （那时 [customFoods] 里还在，所以还能再勾回来）。
     */
    fun addCustomFood(raw: String) {
        val name = raw.trim().take(20)
        if (name.isEmpty()) return
        edit { p ->
            if (p.customFoods.any { NutritionNormalizer.normalize(it) == NutritionNormalizer.normalize(name) }) p
            else p.copy(
                customFoods = p.customFoods + name,
                availableFoods = p.availableFoods + name
            )
        }
    }

    /**
     * 删除自定义食物。
     *
     * ⚠️ **必须同时从 [RecommendPrefs.customFoods] 和 [RecommendPrefs.availableFoods] 移除**。
     * 只做前者会「删了但还选中」，只做后者会「删除成功、重进页面它又回来了」——
     * 两个方向都不会报错，只会让用户觉得这个 App 有 bug。
     *
     * 系统预置的 14 个标签**不在 customFoods 里**，所以这里天然碰不到它们。
     */
    fun removeCustomFood(name: String) {
        val key = NutritionNormalizer.normalize(name)
        edit { p ->
            p.copy(
                customFoods = p.customFoods.filterNot { NutritionNormalizer.normalize(it) == key },
                availableFoods = p.availableFoods.filterNot { NutritionNormalizer.normalize(it) == key }
            )
        }
    }

    fun addCustomExercise(raw: String) {
        val name = raw.trim().take(20)
        if (name.isEmpty()) return
        edit { p ->
            if (p.customExercises.any { NutritionNormalizer.normalize(it) == NutritionNormalizer.normalize(name) }) p
            else p.copy(
                customExercises = p.customExercises + name,
                exerciseTypes = p.exerciseTypes + name
            )
        }
    }

    /** 同 [removeCustomFood]：两个列表都要清 */
    fun removeCustomExercise(name: String) {
        val key = NutritionNormalizer.normalize(name)
        edit { p ->
            p.copy(
                customExercises = p.customExercises.filterNot { NutritionNormalizer.normalize(it) == key },
                exerciseTypes = p.exerciseTypes.filterNot { NutritionNormalizer.normalize(it) == key }
            )
        }
    }

    /**
     * 保存并回调（调用方负责返回上一页）。
     *
     * 这里写 `savedAt = now`，它同时是「用户确认过这份设置」的标记——
     * `isSet` 为真之后 [migrated] 提示就不再出现了。
     */
    fun save(onSaved: () -> Unit) {
        val p = _prefs.value ?: return
        if (_saving.value) return
        _saving.value = true
        viewModelScope.launch {
            store.setRecommendPrefs(p.copy(savedAt = DateUtils.nowMillis()))
            _saving.value = false
            _saved.value = true
            onSaved()
        }
    }
}

/** 在列表里切换某一项的选中状态，保持原有顺序（新加的排到最后） */
private fun List<String>.toggle(id: String): List<String> =
    if (id in this) this - id else this + id
