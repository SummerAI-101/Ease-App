package com.healthdiary.app.data.nutrition

import android.content.Context
import android.util.Log
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.json.JSONArray

/**
 * 内置营养库实现：从 assets 下的多份 food_db 读取常见食物（含别名、来源与份量）。
 * 首次 [lookup] 时一次性加载到内存索引（IO 线程），之后命中极快。
 *
 * 单个文件缺失/损坏只跳过该文件（[loadOne] 内 try/catch），
 * 保证新增的品牌库出问题不会把整个识别功能拖下水。
 */
class AssetNutritionDb(private val context: Context) : NutritionDb {

    private val mutex = Mutex()
    @Volatile private var index: NutritionIndex = NutritionIndex(emptyMap(), emptyList(), emptyList())
    @Volatile private var loaded = false

    private suspend fun ensureLoaded() {
        if (loaded) return
        mutex.withLock {
            if (loaded) return
            val built = withContext(Dispatchers.IO) { load() }
            index = built
            loaded = true
        }
    }

    // 文件名要一路带到 NutritionIndex.build：分类改写是按**来源文件**判定的，见那里的注释
    private fun load(): NutritionIndex =
        NutritionIndex.build(NUTRITION_ASSETS.mapNotNull { asset -> loadOne(asset)?.let { asset to it } })

    /** 读一份 assets JSON；缺失/损坏返回 null 并记日志，不影响其它文件 */
    private fun loadOne(asset: String): JSONArray? = try {
        val text = context.assets.open(asset).bufferedReader().use { it.readText() }
        JSONArray(text)
    } catch (e: Exception) {
        // 首次启动时新加的库文件可能还没打进包，属预期情况，不用错误级
        Log.w("EaseNutrition", "跳过营养库 $asset：${e::class.simpleName}: ${e.message}")
        null
    }

    override suspend fun lookup(name: String): NutritionEntry? {
        if (name.isBlank()) return null
        ensureLoaded()
        if (index.exact.isEmpty()) return null
        return withContext(Dispatchers.Default) {
            NutritionNormalizer.resolve(name, index.exact, index.candidates)
        }
    }

    override suspend fun suggest(
        name: String,
        kcalPer100g: Float?,
        category: String?,
        limit: Int
    ): List<NutritionEntry> {
        if (name.isBlank()) return emptyList()
        ensureLoaded()
        if (index.suggestPool.isEmpty()) return emptyList()
        return withContext(Dispatchers.Default) {
            NutritionSuggest.rank(name, kcalPer100g, category, index.suggestPool, limit)
        }
    }

    override suspend fun search(query: String, limit: Int): List<NutritionEntry> {
        val q = NutritionNormalizer.normalize(query)
        if (q.isEmpty()) return emptyList()
        ensureLoaded()
        if (index.candidates.isEmpty()) return emptyList()
        return withContext(Dispatchers.Default) {
            NutritionSearch.byQuery(q, index.candidates, limit)
        }
    }

    override suspend fun byCategory(category: String, limit: Int): List<NutritionEntry> {
        if (category.isBlank()) return emptyList()
        ensureLoaded()
        // allEntries 已按主名去重，这里直接顺序取前 limit 条即可
        return index.allEntries.asSequence().filter { it.category == category }.take(limit).toList()
    }

    override suspend fun all(limit: Int): List<NutritionEntry> {
        ensureLoaded()
        return index.allEntries.take(limit)
    }

    companion object {
        /**
         * 加载顺序 = 匹配优先级。基础库（食材/家常菜，按 100g）排最前，
         * 跨文件同名用 `putIfAbsent`，所以品牌库不会顶掉基础库条目。
         * 想加新库：把 JSON 丢进 assets，在这里追加一行即可（顺序决定优先级）。
         */
        val NUTRITION_ASSETS = listOf(
            "food_db_cn_platform.json", // 官网页面快照；精确匹配优先，原始缺失值不作为 0 导入
            "food_db.json",             // 食材 + 家常菜（国标成分表 + 常见做法估算），按 100g
            "food_db_ingredients.json", // 扩充食材：果蔬肉蛋水产谷物豆类坚果调味零食
            "food_db_dishes.json",      // 扩充家常菜 / 汤羹 / 面食
            "food_db_methods.json",     // 同一食材的不同做法（清炒/凉拌/红烧/干煸/炸…）——油量差异很大
            "food_db_cnfood2.json",     // 中国食物成分表补充：水产/内脏/杂豆/菌藻/调味
            "food_db_street.json",      // 夜市炸串与小吃；通用菜名优先于品牌别名
            "food_db_campus.json",      // 校园食堂、夜宵、加料小吃和饮品的示例配方
            "food_db_brands.json",      // 品牌连锁单品，按「份」
            "food_db_combos.json",      // 外卖/快餐套餐，单列整份条目
            "food_db_light.json",       // 减脂餐 / 轻食 / 代餐
            "food_db_everyday.json"     // 常见小食与组合餐，示例配方估算
        )
    }
}
