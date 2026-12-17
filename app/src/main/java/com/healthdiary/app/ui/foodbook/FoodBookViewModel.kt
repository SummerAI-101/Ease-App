package com.healthdiary.app.ui.foodbook

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.healthdiary.app.data.HealthRepository
import com.healthdiary.app.data.entity.FoodBookEntity
import com.healthdiary.app.data.entity.FoodRecordEntity
import com.healthdiary.app.util.DateUtils
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/** 食物本：搜索 / 分类筛选 / 点选加入今日饮食记录 */
class FoodBookViewModel(private val repo: HealthRepository) : ViewModel() {

    private val _query = MutableStateFlow("")

    /** 分类标签（去重），从现有收藏中收集 */
    val categories: StateFlow<List<String>> =
        repo.foodBookDao.observeCategories().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    /** 全部或按名称搜索（含卡片展示所需的收藏条目） */
    val entries: StateFlow<List<FoodBookEntity>> =
        _query
            .debounce(200)
            .flatMapLatest { q ->
                if (q.isBlank()) repo.foodBookDao.observeAll() else repo.foodBookDao.observeSearch(q)
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    fun setQuery(q: String) {
        _query.value = q
    }

    /** 点击食物本卡片：按份量折算后加入今日饮食记录（携带贴纸图标路径）；花费可选 */
    fun addToDiet(
        entry: FoodBookEntity,
        mealType: String,
        grams: Float,
        price: Double? = null,
        expenseCategory: String? = null,
        onResult: (Boolean) -> Unit = {}
    ) {
        if (!repo.canEditRecords()) {
            onResult(false)
            return
        }
        if (!grams.isFinite() || grams <= 0f || (price != null && (!price.isFinite() || price < 0.0))) { onResult(false); return }
        val ratio = grams / 100f
        viewModelScope.launch {
            try { repo.recordFood(
                FoodRecordEntity(
                    date = com.healthdiary.app.ui.diet.DietNavigation.visibleDate.value ?: DateUtils.today(),
                    mealType = mealType,
                    foodName = entry.name,
                    grams = grams,
                    kcal = entry.kcalPer100g * ratio,
                    protein = entry.proteinPer100g * ratio,
                    carb = entry.carbPer100g * ratio,
                    fat = entry.fatPer100g * ratio,
                    imagePath = entry.imagePath,
                    price = price,
                    expenseCategory = expenseCategory
                )
            ); onResult(true) }
            catch (cancelled: kotlinx.coroutines.CancellationException) { throw cancelled }
            catch (failure: Exception) { onResult(false) }
        }
    }

    /** 删除常吃食物中的条目。贴纸还可能被饮食记录引用。 */
    fun delete(entry: FoodBookEntity, onResult: (Boolean) -> Unit = {}) {
        if (!repo.canEditRecords()) return
        viewModelScope.launch {
            try {
                // The same image may be referenced by saved meals and collages.
                // Keep the shared asset when removing only its catalogue entry.
                repo.deleteFoodBook(entry)
                onResult(true)
            } catch (cancelled: kotlinx.coroutines.CancellationException) { throw cancelled }
            catch (failure: Exception) { onResult(false) }
        }
    }
}
