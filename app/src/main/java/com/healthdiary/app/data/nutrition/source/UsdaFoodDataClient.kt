package com.healthdiary.app.data.nutrition.source

import android.util.Log
import com.healthdiary.app.data.nutrition.NutritionEntry
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject

private const val TAG = "EaseNutri"

/**
 * USDA FoodData Central 客户端。
 *
 * ## 接口依据（2026-10-15 核对官方 API Guide）
 *
 * - 基址 `https://api.nal.usda.gov/fdc/v1/`，版本 1.0.1
 * - 鉴权：**`api_key` 查询参数**（不是 Bearer 头，和 AI 那几家不一样）
 * - 检索 `GET /foods/search?query=…&pageSize=…&api_key=…`
 * - 免费 Key 在 api.data.gov 申请；**`DEMO_KEY` 可不填 Key 试用**，限 30 次/小时、50 次/天
 * - 正常配额 1000 次/小时/IP，超了返回 **429** 并封 1 小时
 * - 数据许可 **CC0 1.0 公有领域**，可自由使用，官方只请求标注来源
 *
 * ## ⚠️ 单位
 *
 * USDA 的 `value` 已经是**每 100 g**（它固定按 100 g 报），和本项目
 * `NutritionEntry.kcalPer100g` 的口径**一致**，不需要换算。
 * 但**能量有 kcal 和 kJ 两种**：`nutrientId = 1008` 是 Energy(kcal)，
 * `1062` 是 Energy(kJ)。**只认 1008**，认错会把热量放大 4.184 倍。
 */
/**
 * 外部营养源客户端里、**引擎真正用到的那一个方法**。
 *
 * 抽出来只有一个理由：单测。真客户端要联网，而「引擎有没有去问外部源」这件事
 * 是本功能的核心行为 —— 它错了不会报错，只会安静地退回 AI 估算，
 * 用户配好的 Key 永远不被使用。没有这个接口，那条路径就永远测不到。
 *
 * 只放 [search]。`testConnection` 是设置页的事，引擎不碰。
 */
interface FoodDataClient {
    suspend fun search(name: String, limit: Int = 5): List<NutritionEntry>
}

class UsdaFoodDataClient(
    private val apiKey: String,
    private val baseUrl: String = DEFAULT_BASE_URL
) : FoodDataClient {

    companion object {
        const val DEFAULT_BASE_URL = "https://api.nal.usda.gov/fdc/v1"
        /** 官方给的试用 Key。限额极低，只够验证「通不通」 */
        const val DEMO_KEY = "DEMO_KEY"

        // USDA nutrientId（官方 nutrient list）。用 ID 而不是名字：
        // 名字有 "Energy" / "Total lipid (fat)" 等多种写法，且换语言会变
        private const val ID_ENERGY_KCAL = 1008
        private const val ID_PROTEIN = 1003
        private const val ID_CARB = 1005
        private const val ID_FAT = 1004

        private const val TIMEOUT_S = 20L
    }

    val effectiveKey: String get() = apiKey.ifBlank { DEMO_KEY }
    val isConfigured: Boolean get() = apiKey.isNotBlank()

    private val client: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(TIMEOUT_S, TimeUnit.SECONDS)
            .readTimeout(TIMEOUT_S, TimeUnit.SECONDS)
            .callTimeout(TIMEOUT_S * 2, TimeUnit.SECONDS)
            .build()
    }

    /** 一行的脱敏摘要。⚠️ **不打 Key 本身**，连前缀都不打 —— 查询参数里带着它 */
    private fun maskedForLog(): String =
        if (apiKey.isBlank()) "DEMO_KEY" else "已配置(长度=${apiKey.length})"

    /** 测试连接：拿一个最小查询探一次，只关心状态码 */
    suspend fun testConnection(): SourceStatus = withContext(Dispatchers.IO) {
        runCatching {
            val url = "$baseUrl/foods/search?query=apple&pageSize=1&api_key=${effectiveKey}"
            Log.i(TAG, "[usda] 测试连接 ${maskedForLog()}")
            client.newCall(Request.Builder().url(url).get().build()).execute().use { resp ->
                Log.i(TAG, "[usda] test HTTP ${resp.code}")
                when (resp.code) {
                    in 200..299 -> SourceStatus.OK
                    400, 401, 403 -> SourceStatus.BAD_KEY
                    429 -> SourceStatus.RATE_LIMITED
                    in 500..599 -> SourceStatus.SERVER_ERROR
                    else -> SourceStatus.SERVER_ERROR
                }
            }
        }.getOrElse {
            Log.w(TAG, "[usda] 测试连接失败: " + it::class.java.simpleName)
            SourceStatus.NETWORK
        }
    }

    /**
     * 按名字查。命不中就返回空表 —— **由调用方决定要不要落到 AI 估算**。
     *
     * @param limit 取前几条。USDA 一次能返回几十条同名食品，
     *              但本项目只需要「一条够用的」，多了反而要在候选里挑
     */
    override suspend fun search(name: String, limit: Int): List<NutritionEntry> = withContext(Dispatchers.IO) {
        if (name.isBlank()) return@withContext emptyList()
        runCatching {
            val q = java.net.URLEncoder.encode(name, "UTF-8")
            val url = "$baseUrl/foods/search?query=$q&pageSize=$limit&api_key=${effectiveKey}"
            client.newCall(Request.Builder().url(url).get().build()).execute().use { resp ->
                val text = resp.body?.string().orEmpty()
                if (!resp.isSuccessful) {
                    // 失败时留服务端原文（401/429 的说明都在里面），但**它不含 Key**
                    Log.w(TAG, "[usda] HTTP ${resp.code} ${text.take(200)}")
                    return@withContext emptyList()
                }
                parse(text)
            }
        }.getOrElse {
            Log.w(TAG, "[usda] 查询失败: " + it::class.java.simpleName)
            emptyList()
        }
    }

    /** 解析 `foods[]`。抽成 internal 纯函数是为了能单测 —— 网络没法在单测里跑 */
    internal fun parse(json: String): List<NutritionEntry> {
        val root = runCatching { JSONObject(json) }.getOrNull() ?: return emptyList()
        val foods = root.optJSONArray("foods") ?: return emptyList()
        val out = ArrayList<NutritionEntry>(foods.length())
        for (i in 0 until foods.length()) {
            val f = foods.optJSONObject(i) ?: continue
            val desc = f.optString("description").trim()
            if (desc.isEmpty()) continue

            // 一次遍历把四个值取出来。**缺任何一个就整条丢掉** ——
            // 本项目要求「每 100g 的热量/蛋白/碳水/脂肪」四项齐全，
            // 缺项只在库里存半条会让下游的 `hasNutrition` 判断和热量合计都出错
            var kcal = Float.NaN; var pro = Float.NaN; var carb = Float.NaN; var fat = Float.NaN
            val nutrients = f.optJSONArray("foodNutrients") ?: continue
            for (j in 0 until nutrients.length()) {
                val n = nutrients.optJSONObject(j) ?: continue
                val id = n.optInt("nutrientId", -1)
                // `value` 是当前单位下的数值；老接口给的是 `amount`，一并兼容
                val v = if (n.has("value")) n.optDouble("value", Double.NaN)
                        else n.optDouble("amount", Double.NaN)
                if (v.isNaN()) continue
                when (id) {
                    ID_ENERGY_KCAL -> kcal = v.toFloat()   // ⚠️ 只认 1008(kcal)，1062 是 kJ
                    ID_PROTEIN -> pro = v.toFloat()
                    ID_CARB -> carb = v.toFloat()
                    ID_FAT -> fat = v.toFloat()
                }
            }
            if (kcal.isNaN() || pro.isNaN() || carb.isNaN() || fat.isNaN()) continue
            // 负数是脏数据；热量超过 900 kcal/100g 物理上不可能（纯油脂才 ~900）
            if (kcal < 0f || pro < 0f || carb < 0f || fat < 0f || kcal > 900f) continue

            out += NutritionEntry(
                name = desc,
                aliases = listOfNotNull(f.optString("brandOwner").takeIf { it.isNotBlank() }),
                // 分类按名字粗判。USDA 自己有 foodCategory，但它是英文的长分类名，
                // 和本项目的中文分类表（主食/肉蛋奶/…）对不上，硬映射只会出错
                category = guessCategory(desc),
                kcalPer100g = kcal,
                proteinPer100g = pro,
                carbPer100g = carb,
                fatPer100g = fat,
                // 来源写清楚是美国农业部的，而且**注明是英文条目**，
                // 免得用户以为这是中国食物成分表的数据
                source = SOURCE_USDA
            )
        }
        return out
    }

    /**
     * 按名字粗分到本项目的中文分类。
     * ⚠️ 这是**尽力而为**：分错了只影响图标和筛选，不影响热量计算，
     * 所以宁可给「其他」也不要为了猜准而写一堆脆弱的规则。
     */
    private fun guessCategory(desc: String): String {
        val s = desc.lowercase()
        return when {
            listOf("milk", "cheese", "yogurt", "egg", "beef", "pork", "chicken", "fish", "meat")
                .any { s.contains(it) } -> "肉蛋奶"
            listOf("rice", "bread", "pasta", "noodle", "flour", "cereal", "oat")
                .any { s.contains(it) } -> "主食"
            listOf("bean", "tofu", "soy").any { s.contains(it) } -> "豆制品"
            listOf("apple", "banana", "orange", "berry", "fruit", "grape", "peach")
                .any { s.contains(it) } -> "水果"
            listOf("broccoli", "carrot", "spinach", "lettuce", "tomato", "vegetable", "onion")
                .any { s.contains(it) } -> "蔬菜"
            listOf("juice", "coffee", "tea", "soda", "water", "drink", "beverage")
                .any { s.contains(it) } -> "饮品"
            listOf("nut", "almond", "peanut", "walnut", "cashew").any { s.contains(it) } -> "坚果"
            listOf("oil", "butter", "salt", "sugar", "sauce").any { s.contains(it) } -> "调味"
            listOf("chip", "cookie", "candy", "cake", "snack").any { s.contains(it) } -> "零食"
            else -> "其他"
        }
    }
}

/** 来源标记。界面会照原样显示给用户 —— 数据是谁家的，不能含糊 */
const val SOURCE_USDA = "USDA FoodData Central（美国农业部 · 英文条目）"
