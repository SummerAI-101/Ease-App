package com.healthdiary.app.ui.favorites

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.healthdiary.app.data.HealthRepository
import com.healthdiary.app.data.entity.FavoriteFoodEntity
import com.healthdiary.app.data.entity.FoodRecordEntity
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/**
 * 我的常吃：按**餐次**筛（原型要求）+ 按克数折算加入指定餐次（同时更新使用次数与最近使用）+ 删除。
 *
 * 原来这里是「最近使用 / 最常用」的排序切换，已按原型换成餐次筛选。
 * 排序本身没丢：列表恒定按**最近使用**倒序（`observeRecent`）。
 */
class FavoritesViewModel(private val repo: HealthRepository) : ViewModel() {

    /** 餐次筛选：空串 = 全部。取值就是 `MealType` 的那几个字符串 */
    private val _mealFilter = MutableStateFlow("")
    val mealFilter: StateFlow<String> = _mealFilter.asStateFlow()

    fun setMealFilter(meal: String) {
        _mealFilter.value = meal
    }

    /** 全量（恒定按最近使用倒序）。**空态判断要用它**，不能用筛完之后的那一份 */
    val entries: StateFlow<List<FavoriteFoodEntity>> =
        repo.favoriteFoodDao.observeRecent()
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    /**
     * 界面上真正渲染的那一份：先排序、再过餐次。
     *
     * ⚠️ **只按 `meal` 这一列筛**：空串的老收藏（v42 之前的）只在「全部」里出现，
     * 不会被任何一个单餐命中 —— 不替它猜一个餐次顶上去。
     */
    val visible: StateFlow<List<FavoriteFoodEntity>> =
        combine(entries, _mealFilter) { list, meal ->
            if (meal.isBlank()) list else list.filter { it.meal == meal }
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    /**
     * 点击常吃：按 grams/defaultGrams 折算一整份营养写入该餐次（date 由入口携带），
     * 并更新该项 useCount +1 / lastUsedAt。price/expenseCategory 可选（不填即 null）。
     */
    fun addToMeal(
        entry: FavoriteFoodEntity,
        mealType: String,
        date: String,
        grams: Float,
        price: Double? = null,
        expenseCategory: String? = null
    ) {
        if (!repo.canEditRecords()) return
        val ratio = if (entry.defaultGrams > 0f) grams / entry.defaultGrams else 1f
        viewModelScope.launch {
            repo.recordFood(
                FoodRecordEntity(
                    date = date,
                    mealType = mealType,
                    foodName = entry.name,
                    grams = grams,
                    kcal = entry.calories * ratio,
                    protein = entry.protein * ratio,
                    carb = entry.carbs * ratio,
                    fat = entry.fat * ratio,
                    price = price,
                    expenseCategory = expenseCategory
                )
            )
            repo.touchFavorite(entry)
        }
    }

    fun delete(entry: FavoriteFoodEntity) {
        if (!repo.canEditRecords()) return
        // 走仓库：删除要留下同步墓碑，否则这条会从云端复活
        viewModelScope.launch { repo.deleteFavorite(entry) }
    }
}
