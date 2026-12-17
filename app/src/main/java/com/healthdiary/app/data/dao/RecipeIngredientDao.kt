package com.healthdiary.app.data.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import com.healthdiary.app.data.entity.RecipeIngredientEntity

@Dao
interface RecipeIngredientDao {
    @Query("SELECT * FROM recipe_ingredient WHERE recipeId = :recipeId ORDER BY id")
    suspend fun byRecipe(recipeId: Long): List<RecipeIngredientEntity>

    @Query("SELECT * FROM recipe_ingredient")
    suspend fun getAll(): List<RecipeIngredientEntity>

    @Query("SELECT COUNT(*) FROM recipe_ingredient")
    suspend fun count(): Int

    @Query("DELETE FROM recipe_ingredient WHERE recipeId = :recipeId")
    suspend fun clearForRecipe(recipeId: Long)

    @Query("DELETE FROM recipe_ingredient")
    suspend fun clearAll()

    @Insert
    suspend fun insert(item: RecipeIngredientEntity): Long

    @Insert
    suspend fun insertAll(items: List<RecipeIngredientEntity>)
}
