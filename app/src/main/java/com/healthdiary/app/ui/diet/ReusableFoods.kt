package com.healthdiary.app.ui.diet

import com.healthdiary.app.data.entity.FoodBookEntity
import com.healthdiary.app.data.entity.FoodRecordEntity
import com.healthdiary.app.data.nutrition.NutritionNormalizer
import com.healthdiary.app.util.FoodCategory
import java.io.File

internal const val PersonalFoodsCategory = "我的食物"
internal const val SavedStickerCategory = "已存贴纸"

/** 按已确认的每100g数值复用；只有名称匹配才合并，不按相似菜名借用用户照片。 */
internal fun reusableFoodHits(
    book: List<FoodBookEntity>,
    photos: List<FoodRecordEntity>,
    query: String,
    category: String,
    imageAvailable: (String) -> Boolean = { File(it).isFile }
): List<FoodHit> {
    val entries = LinkedHashMap<String, FoodHit>()
    val namesByPath = (book.mapNotNull { it.imagePath?.takeIf(String::isNotBlank)?.let { path -> path to it.name } } +
        photos.mapNotNull { it.imagePath?.takeIf(String::isNotBlank)?.let { path -> path to it.foodName } })
        .groupBy({ it.first }, { it.second }).mapValues { (_, names) -> names.distinctBy(NutritionNormalizer::normalize) }
    fun composite(name: String) = name.any { it in "、，,＋+；;" } || listOf("套餐", "拼盘", "组合餐").any { it in name }
    val owners = namesByPath.mapValues { (_, names) ->
        names.filter(::composite).maxByOrNull { it.length } ?: names.singleOrNull()
    }
    fun validPhoto(name: String, path: String?): String? = path?.takeIf {
        val owner = owners[it]
        owner != null && NutritionNormalizer.normalize(owner) == NutritionNormalizer.normalize(name)
    }
    fun add(name: String, foodCategory: String, kcal: Float, protein: Float, carb: Float,
            fat: Float, path: String?, serving: Float, wholeMeal: Boolean = false) {
        val key = NutritionNormalizer.normalize(name)
        if (key.isBlank() ||
            !listOf(kcal, protein, carb, fat).all { it.isFinite() && it >= 0f }) return
        val image = (if (wholeMeal) path else validPhoto(name, path))?.takeIf { it.isNotBlank() && imageAvailable(it) }
        entries[key]?.let { saved ->
            if (saved.imagePath == null && image != null) entries[key] = saved.copy(imagePath = image)
            return
        }
        entries[key] = FoodHit(
            key = "personal:$key", name = name, category = foodCategory,
            kcalPer100g = kcal, proteinPer100g = protein, carbPer100g = carb, fatPer100g = fat,
            imagePath = image,
            source = "之前确认的食物", servingGrams = serving.takeIf { it.isFinite() && it > 0f } ?: 100f,
            servingLabel = "份"
        )
    }
    book.sortedWith(compareByDescending<FoodBookEntity> { it.createdAt }.thenByDescending { it.id })
        .forEach { add(it.name, it.category, it.kcalPer100g, it.proteinPer100g, it.carbPer100g,
            it.fatPer100g, it.imagePath, it.defaultGrams) }
    photos.forEach {
        if (!it.grams.isFinite() || it.grams <= 0f || it.imagePath.isNullOrBlank()) return@forEach
        val ratio = 100f / it.grams
        add(it.foodName, "其他", it.kcal * ratio, it.protein * ratio, it.carb * ratio,
            it.fat * ratio, it.imagePath, it.grams)
    }
    // Upgrade old shared meal photos without assigning the plate image to any ingredient.
    namesByPath.filter { (path, names) -> names.size > 1 && owners[path] == null }.forEach { (path, _) ->
        val records = photos.filter { it.imagePath == path }.distinctBy { NutritionNormalizer.normalize(it.foodName) }
        val parts = if (records.isNotEmpty()) records else book.filter { it.imagePath == path }.map { entry ->
            val grams = entry.defaultGrams
            FoodRecordEntity(date = "", mealType = "", foodName = entry.name, grams = grams,
                kcal = entry.kcalPer100g * grams / 100f, protein = entry.proteinPer100g * grams / 100f,
                carb = entry.carbPer100g * grams / 100f, fat = entry.fatPer100g * grams / 100f)
        }
        val grams = parts.sumOf { it.grams.toDouble() }.toFloat()
        if (parts.size > 1 && grams > 0f) {
            fun total(value: (FoodRecordEntity) -> Float) = parts.sumOf { value(it).toDouble() }.toFloat() * 100f / grams
            add(parts.joinToString("、") { it.foodName }, "套餐贴纸", total { it.kcal }, total { it.protein },
                total { it.carb }, total { it.fat }, path, grams, wholeMeal = true)
        }
    }
    val q = NutritionNormalizer.normalize(query)
    return entries.values.filter {
        (q.isEmpty() || NutritionNormalizer.normalize(it.name).contains(q)) &&
            (category == FoodCategory.ALL || it.category == category || (category == SavedStickerCategory && it.imagePath != null))
    }
}

/** 自定义食物仍优先；个人贴纸压过同名内置条目。key 与历史记录 id 无关。 */
internal fun mergeReusableFoodHits(base: List<FoodHit>, personal: List<FoodHit>, includePersonal: Boolean = true): List<FoodHit> {
    val out = LinkedHashMap<String, FoodHit>()
    val photosByName = personal.associateBy { NutritionNormalizer.normalize(it.name) }
    val custom = base.filter { it.isCustom }.map { food ->
        if (food.imagePath != null) food else food.copy(
            imagePath = photosByName[NutritionNormalizer.normalize(food.name)]?.imagePath)
    }
    val decoratedBase = base.map { food ->
        if (food.imagePath != null) food else food.copy(imagePath = photosByName[NutritionNormalizer.normalize(food.name)]?.imagePath)
    }
    (custom + (if (includePersonal) personal else emptyList()) + decoratedBase).forEach {
        out.putIfAbsent(NutritionNormalizer.normalize(it.name), it)
    }
    return out.values.toList()
}
