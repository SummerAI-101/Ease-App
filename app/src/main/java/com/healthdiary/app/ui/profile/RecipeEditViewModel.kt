package com.healthdiary.app.ui.profile

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.healthdiary.app.data.HealthRepository
import com.healthdiary.app.data.entity.FoodEntity
import com.healthdiary.app.data.entity.RecipeEntity
import com.healthdiary.app.data.entity.RecipeIngredientEntity
import com.healthdiary.app.util.DateUtils
import com.healthdiary.app.util.Format
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

/** 菜谱编辑器中的配料（UI 模型，引用食物库营养值 + 用量） */
data class EditableIngredient(
    val foodId: Long,
    val foodName: String,
    val kcalPer100g: Float,
    val proteinPer100g: Float,
    val carbPer100g: Float,
    val fatPer100g: Float,
    val grams: Float,
    val key: String = java.util.UUID.randomUUID().toString()
)

class RecipeEditViewModel(private val repo: HealthRepository) : ViewModel() {

    private val _query = MutableStateFlow("")
    val foodResults: StateFlow<List<FoodEntity>> =
        _query
            .debounce(200)
            .flatMapLatest { q ->
                if (q.isBlank()) repo.foodDao.observeAll() else repo.foodDao.observeSearch(q)
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    fun setQuery(q: String) {
        _query.value = q
    }

    private var original: RecipeEntity? = null
    suspend fun load(id: Long): Pair<RecipeEntity, List<EditableIngredient>> {
        val recipe = repo.recipeDao.getAll().firstOrNull { it.id == id } ?: error("这份菜谱已不存在")
        val foods = repo.foodDao.getAll().associateBy { it.id }
        val savedIngredients = repo.recipeIngredientDao.byRecipe(id)
        check(savedIngredients.isNotEmpty() || recipe.ingredients.isBlank()) { "原菜谱缺少结构化食材，无法安全编辑；原数据已保留。" }
        val rows = savedIngredients.map { row ->
            val food = foods[row.foodId] ?: error("食材库已变化 暂时无法安全编辑；原菜谱已保留")
            EditableIngredient(food.id, food.name, food.kcalPer100g, food.proteinPer100g, food.carbPer100g, food.fatPer100g, row.grams)
        }
        original = recipe
        return recipe to rows
    }

    /** 保存菜谱：整体热量/蛋白/碳水/脂肪按配料×用量自动计算 */
    fun save(name: String, steps: String, ingredients: List<EditableIngredient>, onResult: (Boolean, String?) -> Unit) {
        if (!repo.canEditRecords()) return
        if (name.isBlank() || ingredients.isEmpty() || ingredients.any { !it.grams.isFinite() || it.grams <= 0f }) {
            onResult(false, "请填写名称 · 并核对每项食材的份量")
            return
        }
        viewModelScope.launch {
            try {
                val kcal = ingredients.sumOf { (it.kcalPer100g * it.grams / 100f).toDouble() }
                val protein = ingredients.sumOf { (it.proteinPer100g * it.grams / 100f).toDouble() }.toFloat()
                val carb = ingredients.sumOf { (it.carbPer100g * it.grams / 100f).toDouble() }.toFloat()
                val fat = ingredients.sumOf { (it.fatPer100g * it.grams / 100f).toDouble() }.toFloat()
                val text = ingredients.joinToString("\n") { it.foodName + " " + Format.num(it.grams, 0) + "g" }
                val recipe = original?.copy(name = name.trim(), ingredients = text, steps = steps.trim(), kcal = kcal.roundToInt(), protein = protein, carb = carb, fat = fat)
                    ?: RecipeEntity(name = name.trim(), ingredients = text, steps = steps.trim(), kcal = kcal.roundToInt(), protein = protein, carb = carb, fat = fat, createdAt = DateUtils.nowMillis())
                repo.saveRecipeWithIngredients(recipe, ingredients.map { RecipeIngredientEntity(recipeId = recipe.id, foodId = it.foodId, grams = it.grams) })
                onResult(true, null)
            } catch (e: kotlinx.coroutines.CancellationException) { throw e }
            catch (_: Exception) { onResult(false, "保存失败 · 填写内容已保留") }
        }
    }
}
