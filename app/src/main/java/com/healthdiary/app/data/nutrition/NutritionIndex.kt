package com.healthdiary.app.data.nutrition

import com.healthdiary.app.util.FoodCategory
import org.json.JSONArray

/** 内存索引：精确命中表（归一化名/别名 → 条目）+ 包含匹配用的平铺候选表。 */
class NutritionIndex(
    val exact: Map<String, NutritionEntry>,
    val candidates: List<Pair<String, NutritionEntry>>,
    /**
     * 去重后的全部条目，且**字集已预先算好**，供 [NutritionSuggest.rank] 用。
     * 预算是必要的：一次识别可能要对十几条未命中项各扫一遍全库，
     * 每遍现算 950 次字符串归一化纯属浪费。
     */
    val suggestPool: List<Pair<Set<Char>, NutritionEntry>>
) {
    /**
     * 按主名去重后的全部条目（顺序 = 文件顺序），供按分类浏览用。
     * 与 [suggestPool] 同源，区别只是这里不需要那个预先算好的字集。
     */
    val allEntries: List<NutritionEntry> = suggestPool.map { it.second }

    companion object {

        /**
         * 判定「食堂外卖」的来源文件：品牌连锁单品 + 外卖/快餐套餐。
         *
         * 这是**唯一可靠**的判据：
         * - 不能用 `servingGrams > 0` —— `food_db_light.json` 的蛋白粉 / 每日坚果 /
         *   水煮西兰花也是按份的（70 条），会被误收进外卖分类；
         * - 不能用 `source == 品牌公开营养信息（估算）` —— combos 里的盖饭套餐
         *   写的是「参考常见做法估算」，89 条里有 73 条会漏掉，
         *   而漏掉的恰好就是黄焖鸡米饭 / 沙县拌面 / 螺蛳粉这些最该进这个分类的。
         */
        val CANTEEN_TAKEOUT_FILES = setOf("food_db_brands.json", "food_db_combos.json")

        /**
         * 按**文件顺序**合并多份 JSON。同名/同别名的处理分两层：
         * - **同一文件内**后写覆盖（`=`）：方便在同一个文件里修正重复条目；
         * - **跨文件**先到先得（`putIfAbsent`）：保证排在前面的基础库
         *   （`food_db.json` 的家常菜/食材）**不会被品牌库顶掉**，
         *   比如品牌库里也有「汉堡」「薯条」时，命中仍然优先给基础库那条。
         *
         * 顺序即优先级，见 [AssetNutritionDb.NUTRITION_ASSETS]。
         *
         * @param sources 文件名（用于判定分类）+ 内容
         */
        fun build(sources: List<Pair<String, JSONArray>>): NutritionIndex {
            val byName = HashMap<String, NutritionEntry>()
            val flat = ArrayList<Pair<String, NutritionEntry>>()
            val all = LinkedHashMap<String, NutritionEntry>()
            val englishNames = HashMap<String, NutritionEntry>()
            val ambiguousEnglishNames = HashSet<String>()

            sources.forEach { (file, arr) ->
                // 单文件内允许覆盖，所以先记下本文件已写入的键
                val writtenHere = HashSet<String>()
                val ambiguousKeys = HashSet<String>()
                val official = file == "food_db_cn_platform.json"
                // 品牌库/套餐库里的 category 原本都写「其他」，装载时统一改挂到「食堂外卖」，
                // 搜索页的分类标签才筛得出它们（JSON 有 250+ 条，不值得逐条手改）
                val isCanteenTakeout = file in CANTEEN_TAKEOUT_FILES
                for (i in 0 until arr.length()) {
                    val o = arr.optJSONObject(i) ?: continue
                    val name = o.optString("name").trim()
                    if (name.isEmpty()) continue
                    val aliases = o.optJSONArray("aliases")
                        ?.let { a ->
                            (0 until a.length()).mapNotNull { idx ->
                                a.optString(idx).trim().takeIf { s -> s.isNotEmpty() }
                            }
                        }
                        ?: emptyList()
                    val entry = NutritionEntry(
                        name = name,
                        aliases = aliases,
                        category = if (isCanteenTakeout) FoodCategory.CANTEEN
                        else o.optString("category", "其他"),
                        kcalPer100g = o.optDouble("kcalPer100g", Double.NaN).toFloat(),
                        proteinPer100g = o.optDouble("proteinPer100g", Double.NaN).toFloat(),
                        carbPer100g = o.optDouble("carbPer100g", Double.NaN).toFloat(),
                        fatPer100g = o.optDouble("fatPer100g", Double.NaN).toFloat(),
                        source = o.optString("source", ""),
                        servingGrams = o.optDouble("servingGrams", 0.0).toFloat(),
                        servingLabel = o.optString("servingLabel", "").trim(),
                        brand = o.optString("brand", "").trim()
                    )
                    if (!plausiblePer100g(entry.kcalPer100g, entry.proteinPer100g,
                            entry.carbPer100g, entry.fatPer100g) ||
                        !entry.servingGrams.isFinite() || entry.servingGrams < 0f) continue
                    fun indexKey(key: String) {
                        if (official && key in ambiguousKeys) return
                        if (official && key in writtenHere && byName[key] != entry) {
                            byName.remove(key); ambiguousKeys.add(key)
                        } else put(byName, writtenHere, key, entry)
                    }
                    indexKey(NutritionNormalizer.normalize(name))
                    aliases.forEach { alias -> indexKey(NutritionNormalizer.normalize(alias)) }
                    flat += NutritionNormalizer.normalize(name) to entry
                    aliases.forEach { alias -> flat += NutritionNormalizer.normalize(alias) to entry }
                    // 按主名去重（别名不重复占位）
                    all.putIfAbsent(name, entry)
                    val english = com.healthdiary.app.util.AppCopy.exactEnglish(name)
                    if (english != name) {
                        val normalized = NutritionNormalizer.normalize(english)
                        if (normalized.isNotBlank()) {
                            flat += normalized to entry
                            if (englishNames.putIfAbsent(normalized, entry)?.name?.let { it != entry.name } == true) {
                                ambiguousEnglishNames.add(normalized)
                            }
                        }
                    }
                }
            }
            englishNames.forEach { (name, entry) ->
                if (name !in ambiguousEnglishNames) byName.putIfAbsent(name, entry)
            }
            val pool = all.values.map { NutritionSuggest.charsOf(it.name) to it }
            return NutritionIndex(byName, flat, pool)
        }

        /** 本文件内覆盖、跨文件不覆盖。 */
        private fun put(
            map: HashMap<String, NutritionEntry>,
            writtenHere: MutableSet<String>,
            key: String,
            entry: NutritionEntry
        ) {
            if (writtenHere.add(key)) map.putIfAbsent(key, entry) else map[key] = entry
        }
    }
}
