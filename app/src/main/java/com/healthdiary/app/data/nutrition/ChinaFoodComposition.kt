package com.healthdiary.app.data.nutrition

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject

data class OfficialFoodComposition(
    val id: Int,
    val name: String,
    val displayName: String,
    val aliases: List<String>,
    val group: String,
    val sourceUrl: String,
    val nutrients: List<Pair<String, String>>,
    val entry: NutritionEntry?
)

data class ChinaFoodSnapshot(val retrievedAt: String, val foods: List<OfficialFoodComposition>) {
    val calculableCount get() = foods.count { it.entry != null }
    fun search(query: String): List<OfficialFoodComposition> {
        val key = NutritionNormalizer.normalize(query)
        return if (key.isEmpty()) foods else foods.filter { food ->
            (listOf(food.name, food.id.toString()) + food.aliases).any { NutritionNormalizer.normalize(it).contains(key) }
        }
    }
}

/** The actual official snapshot, independent of the app's older reference/recipe library. */
object ChinaFoodComposition {
    private val nutrientOrder = listOf("食部", "水分", "能量", "蛋白质", "脂肪", "胆固醇", "灰分", "碳水化合物", "总膳食纤维", "胡萝卜素", "维生素A", "α-TE", "硫胺素", "核黄素", "烟酸", "维生素C", "钙", "磷", "钾", "钠", "镁", "铁", "锌", "硒", "铜", "锰", "碘", "饱和脂肪酸", "单不饱和脂肪酸", "多不饱和脂肪酸", "脂肪酸合计")
    private val mutex = Mutex()
    @Volatile private var cached: ChinaFoodSnapshot? = null
    suspend fun load(context: Context): ChinaFoodSnapshot = mutex.withLock {
        cached ?: withContext(Dispatchers.IO) {
            parse(context.assets.open("china_food_platform_snapshot.json").bufferedReader().use { it.readText() },
                context.assets.open("food_db_cn_platform.json").bufferedReader().use { it.readText() })
                .also { cached = it }
        }
    }

    internal fun parse(snapshot: String, converted: String): ChinaFoodSnapshot {
        val normalized = JSONArray(converted)
        val entries = (0 until normalized.length()).associate { index ->
            val o = normalized.getJSONObject(index)
            o.getInt("officialFoodId") to NutritionEntry(
                name = o.getString("name"), aliases = strings(o.getJSONArray("aliases")), category = o.getString("category"),
                kcalPer100g = o.getDouble("kcalPer100g").toFloat(), proteinPer100g = o.getDouble("proteinPer100g").toFloat(),
                carbPer100g = o.getDouble("carbPer100g").toFloat(), fatPer100g = o.getDouble("fatPer100g").toFloat(), source = o.getString("source"))
        }
        val root = JSONObject(snapshot)
        val raw = root.getJSONArray("foods")
        val foods = (0 until raw.length()).map { index ->
            val o = raw.getJSONObject(index)
            val id = o.getInt("id")
            val nutrients = o.getJSONObject("nutrients")
            OfficialFoodComposition(id, o.getString("name"), o.getString("displayName"), strings(o.getJSONArray("aliases")),
                o.getString("group"), "https://nlc.chinanutri.cn/fq/foodinfo/$id.html",
                nutrientOrder.map { it to nutrients.getString(it) }, entries[id])
        }
        require(foods.map { it.id }.distinct().size == foods.size)
        require(foods.size == root.getInt("foodCount") && entries.size == root.getInt("calculableCount"))
        return ChinaFoodSnapshot(root.getString("retrievedAt"), foods)
    }
    private fun strings(values: JSONArray) = (0 until values.length()).map { values.getString(it) }
}
