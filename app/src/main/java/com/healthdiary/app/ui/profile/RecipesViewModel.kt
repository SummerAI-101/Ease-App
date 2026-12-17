package com.healthdiary.app.ui.profile

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.healthdiary.app.data.HealthRepository
import com.healthdiary.app.data.entity.RecipeEntity
import com.healthdiary.app.util.DateUtils
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class RecipesViewModel(private val repo: HealthRepository) : ViewModel() {

    val recipes: StateFlow<List<RecipeEntity>> =
        repo.observePersonalRecipes().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    fun toggleFavorite(recipe: RecipeEntity) {
        if (!repo.canEditRecords()) return
        // 走 repo.updateRecipe：改收藏要盖同步时间戳，否则改动同步不出去
        viewModelScope.launch { repo.updateRecipe(recipe.copy(isFavorite = !recipe.isFavorite)) }
    }

    fun delete(recipe: RecipeEntity) {
        if (!repo.canEditRecords()) return
        // 走仓库而不是直接 recipeDao.delete：删除要留下同步墓碑，否则菜谱会从云端复活
        viewModelScope.launch { repo.deleteRecipe(recipe) }
    }

    fun add(name: String, ingredients: String, steps: String, kcal: Int) {
        if (!repo.canEditRecords()) return
        val trimmed = name.trim()
        if (trimmed.isEmpty()) return
        viewModelScope.launch {
            repo.recipeDao.insert(
                RecipeEntity(
                    name = trimmed,
                    ingredients = ingredients.trim(),
                    steps = steps.trim(),
                    kcal = kcal,
                    createdAt = DateUtils.nowMillis()
                )
            )
        }
    }
}
