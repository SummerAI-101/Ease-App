package com.healthdiary.app.data.foodscan

import org.json.JSONArray
import org.json.JSONObject

/**
 * 解析结果：把「模型输出格式不对」与「图里确实没有食物」分开。
 *
 * 这两件事以前共用一条空列表，UI 也只能显示同一句「无法准确识别」——
 * 于是「配了文本模型（DeepSeek/Kimi 无视觉）」「max_tokens 截断 JSON」「返回散文」
 * 全部伪装成「模型认不出食物」，用户无从分辨是配置问题还是能力问题。
 */
sealed interface ParseResult {
    /** 拿不到可解析的 JSON 结构：非 JSON、被截断、缺 foods 键 */
    object Malformed : ParseResult
    /** 解析成功；[foods] 为空表示模型明确回了「图里没有食物」 */
    data class Parsed(val foods: List<ScannedFood>) : ParseResult
}

/**
 * 容错解析 AI 返回的食物 JSON。
 * 可容忍：markdown 代码围栏、前后解释文字、个别条目字段缺失/异常。
 * 从不抛出——任何异常都回落成「能解析多少是多少 / 空」。
 */
object FoodScanJsonParser {

    private const val MAX_FOODS = 12
    private const val MAX_GRAMS = 3000f

    /** 兼容老调用点：只关心食物列表时用这个（格式异常与没认出都返回空列表）。 */
    fun parse(raw: String): List<ScannedFood> =
        (parseDetailed(raw) as? ParseResult.Parsed)?.foods ?: emptyList()

    /** 需要区分失败原因时用这个。 */
    fun parseDetailed(raw: String): ParseResult {
        if (raw.isBlank()) return ParseResult.Malformed
        val payload = extractJsonPayload(raw) ?: return ParseResult.Malformed
        return try {
            val foods = if (payload.startsWith("[")) {
                parseFoodArray(JSONArray(payload))
            } else {
                // 缺 foods 键 = 模型没按约定输出，算格式异常而不是「没认出食物」
                val arr = JSONObject(payload).optJSONArray("foods") ?: return ParseResult.Malformed
                parseFoodArray(arr)
            }
            ParseResult.Parsed(foods)
        } catch (_: Exception) {
            ParseResult.Malformed
        }
    }

    private fun parseFoodArray(arr: JSONArray): List<ScannedFood> {
        val out = ArrayList<ScannedFood>()
        for (i in 0 until arr.length()) {
            if (out.size >= MAX_FOODS) break
            try {
                val o = arr.optJSONObject(i) ?: continue
                parseFood(o)?.let { out += it }
            } catch (_: Exception) {
                // 单条坏了不影响整盘
            }
        }
        return out
    }

    private fun parseFood(o: JSONObject): ScannedFood? {
        val name = o.optString("name").trim()
        if (name.isEmpty()) return null

        // 主估值：grams_estimate；缺省时用范围中值；仍没有则保留为 0（菜名仍列出，等用户补份量，
        // 不因模型没给克数就整条丢弃——避免多菜套餐被砍成“只剩一个”）
        var grams = optFloat(o, "grams_estimate", -1f)
        val gMin = optFloatOrNull(o, "grams_min")?.coerceIn(0f, MAX_GRAMS)
        val gMax = optFloatOrNull(o, "grams_max")?.coerceIn(0f, MAX_GRAMS)
        if (grams <= 0f && gMin != null && gMax != null && gMax >= gMin) {
            grams = (gMin + gMax) / 2f
        }
        if (grams <= 0f) grams = 0f
        grams = grams.coerceIn(0f, MAX_GRAMS)

        // 区间只在两端齐全且顺序正常时才展示；单边值 UI 本来也不显示，
        // 而 min>max 会渲染成颠倒的「估 200–100g」，必须置空
        val hasRange = gMin != null && gMax != null && gMin <= gMax
        val min = if (hasRange) gMin else null
        val max = if (hasRange) gMax else null

        val confidence = optFloat(o, "confidence", 0.5f).coerceIn(0.05f, 1f)
        val per100g = parsePer100g(o.optJSONObject("nutrition_per_100g"))
        val category = o.optString("category").trim().takeIf { it.isNotEmpty() }
        val note = o.optString("note").trim().takeIf { it.isNotEmpty() }

        val sizeHint = o.optString("size_hint").trim().takeIf { it.isNotEmpty() }

        // 模型偶尔会按「份」描述份量而不是克数，保留下来供 UI 提示
        val servingLabel = o.optString("serving_label").trim().takeIf { it.isNotEmpty() }
        val servingGrams = optFloatOrNull(o, "serving_grams")?.coerceIn(0f, MAX_GRAMS)?.takeIf { it > 0f }

        return ScannedFood(
            name = name,
            category = category,
            gramsEstimate = grams,
            gramsMin = min,
            gramsMax = max,
            confidence = confidence,
            per100g = per100g,
            note = note,
            sizeHint = sizeHint,
            servingLabel = servingLabel,
            servingGrams = servingGrams,
            photoRegion = parseRegion(o, "photo_box"),
            cooking = o.optJSONObject("cooking_per_100g")?.let { cooking ->
                val oil = optFloatOrNull(cooking, "oil_g")?.takeIf { it.isFinite() && it in 0f..30f }
                val carb = optFloatOrNull(cooking, "seasoning_carb_g")?.takeIf { it.isFinite() && it in 0f..25f }
                if (oil == null && carb == null) null else CookingAdditions(oil ?: 0f, carb ?: 0f)
            }
        )
    }

    private fun parseRegion(o: JSONObject, key: String): FoodPhotoRegion? =
        o.optJSONArray(key)?.takeIf { it.length() == 4 }?.let {
            FoodPhotoRegion(it.optDouble(0).toFloat(), it.optDouble(1).toFloat(),
                it.optDouble(2).toFloat(), it.optDouble(3).toFloat()).takeIf(FoodPhotoRegion::isValid)
        }

    /** AI 营养兜底：存在且 kcal 合理才返回；否则 null */
    private fun parsePer100g(o: JSONObject?): Per100g? {
        if (o == null) return null
        val kcal = optFloat(o, "kcal", -1f)
        if (kcal <= 0f) return null
        return Per100g(
            kcal = kcal,
            protein = optFloat(o, "protein", 0f).coerceIn(0f, 100f),
            carb = optFloat(o, "carb", 0f).coerceIn(0f, 100f),
            fat = optFloat(o, "fat", 0f).coerceIn(0f, 100f),
            estimated = o.optBoolean("estimated", true)
        )
    }

    private fun optFloat(o: JSONObject, key: String, default: Float): Float =
        o.optDouble(key, default.toDouble()).toFloat()

    private fun optFloatOrNull(o: JSONObject, key: String): Float? =
        if (o.has(key) && !o.isNull(key)) o.optDouble(key, Double.NaN).toFloat().takeIf { !it.isNaN() } else null

    /**
     * 取首个 { 到末个 } 的子串，容忍围栏与前后正文。
     * 没有对象时退回找裸数组（个别模型会直接回 [{"name":...}]）。
     */
    private fun extractJsonPayload(raw: String): String? {
        val start = raw.indexOf('{')
        val end = raw.lastIndexOf('}')
        if (start >= 0 && end > start) return raw.substring(start, end + 1)
        val aStart = raw.indexOf('[')
        val aEnd = raw.lastIndexOf(']')
        if (aStart >= 0 && aEnd > aStart) return raw.substring(aStart, aEnd + 1)
        return null
    }
}
