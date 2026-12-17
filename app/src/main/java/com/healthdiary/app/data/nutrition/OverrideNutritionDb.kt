package com.healthdiary.app.data.nutrition

import com.healthdiary.app.data.dao.FoodOverrideDao
import com.healthdiary.app.data.entity.FoodOverrideEntity

/**
 * “用户覆盖优先”营养库：先查 food_override（拍照成分表录的），命中即返回；
 * 未命中再回落到内置营养库（assets）。这样校正值对拍照识别/手动查询立即生效，且不破坏内置数据。
 */
class OverrideNutritionDb(
    private val overrideDao: FoodOverrideDao,
    private val fallback: NutritionDb
) : NutritionDb {

    override suspend fun lookup(name: String): NutritionEntry? {
        if (name.isBlank()) return null
        val key = NutritionNormalizer.normalize(name)
        val ov = overrideDao.getByKey(key)
        if (ov != null) return ov.toEntry()
        return fallback.lookup(name)
    }

    override suspend fun search(query: String, limit: Int): List<NutritionEntry> {
        val q = NutritionNormalizer.normalize(query)
        if (q.isEmpty()) return emptyList()
        // 用户的成分表校正值必须压过内置库：他拍的那款才是他真正吃的那个
        val mine = overrideDao.getAll().filter { it.name.contains(q) }.map { it.toEntry() }
        val taken = mine.mapTo(HashSet()) { NutritionNormalizer.normalize(it.name) }
        return (mine + fallback.search(query, limit).filter { NutritionNormalizer.normalize(it.name) !in taken })
            .take(limit)
    }

    override suspend fun byCategory(category: String, limit: Int): List<NutritionEntry> {
        val base = fallback.byCategory(category, limit)
        // 校正表不存分类（[FoodOverrideEntity] 没这一列），一律算「其他」，
        // 所以只有浏览「其他」时才需要把它们并进来
        if (category != OVERRIDE_CATEGORY) return base
        val mine = overrideDao.getAll().map { it.toEntry() }
        val taken = mine.mapTo(HashSet()) { NutritionNormalizer.normalize(it.name) }
        return (mine + base.filter { NutritionNormalizer.normalize(it.name) !in taken }).take(limit)
    }

    override suspend fun all(limit: Int): List<NutritionEntry> {
        // 与 [byCategory] 一致：校正表的条目分类统一算「其他」，所以全量里要并进来
        val mine = overrideDao.getAll().map { it.toEntry() }
        val taken = mine.mapTo(HashSet()) { NutritionNormalizer.normalize(it.name) }
        return (mine + fallback.all(limit).filter { NutritionNormalizer.normalize(it.name) !in taken })
            .take(limit)
    }

    /**
     * 直接委托给 [fallback]。用户校正表（food_override）里存的是**他自己拍成分表记下的那几样**，
     * 不是「可替代的相近食物」，拿它们来推荐没有意义。
     */
    override suspend fun suggest(
        name: String,
        kcalPer100g: Float?,
        category: String?,
        limit: Int
    ): List<NutritionEntry> = fallback.suggest(name, kcalPer100g, category, limit)
}

/** 校正表不存分类，统一归「其他」 */
private const val OVERRIDE_CATEGORY = "其他"

private fun FoodOverrideEntity.toEntry() = NutritionEntry(
    name = displayName,
    aliases = emptyList(),
    category = OVERRIDE_CATEGORY,
    kcalPer100g = kcalPer100g,
    proteinPer100g = proteinPer100g,
    carbPer100g = carbPer100g,
    fatPer100g = fatPer100g,
    source = source,
    // 成分表校正值恒按 100g 语义（用户拍的是「每100g」那栏），
    // 显式写出而不是靠默认值，避免以后加字段时语义漂移
    servingGrams = 0f,
    servingLabel = "",
    brand = ""
)
