package com.healthdiary.app.data.ai

import org.json.JSONObject
import kotlin.math.abs

/**
 * 「食物库里没有这条，让 AI 按每 100 克估一个」——**纯文本**的营养估算。
 *
 * ## 为什么已经有拍照识别了还要这个
 *
 * 拍照那条路（`AiFoodScanner`）里其实**已经有** AI 估算营养的能力（识别不出本地营养值时用
 * AI 兜底）。但它的入口只有相机，而用户大多数时候是「我知道我吃了什么，就是库里没有」——
 * 打几个字比拍一张照片快得多。所以这里补的是**文字搜索这条路**：
 * 搜不到 → 让 AI 估 → 预填进「新建自定义食物」弹窗 → 用户确认后才入库。
 *
 * ## 为什么一定要用户确认
 *
 * 和「小易」、拍照识别同一条原则：**AI 产出不直接落库**。估错了直接进食物库和当天摄入，
 * 用户未必看得出来；而估错在这件事上是常态——同一道菜各家做法差一倍很正常。
 * 确认卡里那几个数字是可改的，改完再存，错的那部分由用户兜住。
 *
 * ⚠️ 这里**只负责 提示词 + 解析**，不碰网络。发请求由调用方用现成的 `OpenAiClient` 做。
 */
object FoodEstimate {
    /** 小易的自动补全必须拿到全部四项；缺字段不能当成已知的 0。 */
    fun parseComplete(raw: String): Value? {
        val json = com.healthdiary.app.util.AiJson.extractObject(AiText.stripThinking(raw)) ?: return null
        val obj = runCatching { JSONObject(json) }.getOrNull() ?: return null
        val keys = listOf("kcal_per_100g", "protein_per_100g", "carb_per_100g", "fat_per_100g")
        if (!keys.all { obj.optDouble(it, Double.NaN).let { n -> n.isFinite() && n >= 0.0 } }) return null
        return parse(raw)
    }


    /** AI 估出来的一条，单位一律是**每 100 克可食部分**（和 `FoodEntity` 的口径一致） */
    data class Value(
        val name: String,
        val category: String,
        val kcalPer100g: Float,
        val proteinPer100g: Float,
        val carbPer100g: Float,
        val fatPer100g: Float
    )

    /** 兜底分类：模型给不出或者是空的时候用。取的是食物库既有的分类名 */
    private const val FALLBACK_CATEGORY = "其他"

    /** 每 100 克的热量上限。纯油脂约 900，超过这个数一定是模型算错了 */
    private const val MAX_KCAL_PER_100G = 900.0

    fun prompt(name: String): String = """
        你是食物营养助手。用户的食物库里没有「$name」这一条，需要你给出它**每 100 克可食部分**的营养估计。

        要求：
        1. 只输出一个 JSON 对象，不要任何解释、前言、感谢语，也不要 markdown 代码块。
        2. 单位一律是每 100 克可食部分：kcal（千卡）、protein（克）、carb（克）、fat（克）。
        3. name 用中文常用叫法；连锁快餐、饮品、外卖品牌的食物请带上品牌名
           （如「麦当劳巨无霸」「瑞幸生椰拿铁」），店里没有品牌的就按普通菜名写。
        4. category 从 主食/肉蛋奶/蔬菜/水果/豆制品/饮品/零食/坚果/调味/其他 里选一个。
        5. 给**大众常见做法**的中间值，不要给极端值。同一道菜各地做法差别很大时按最常见的那种算；
           熟食和成品菜按入口状态估算，计入烹调中实际吃到的油、裹粉、调味糖和芡汁；
           易混淆的食材要照名称注明的清蒸、煎炒、油炸等做法计算。
           三项宏量营养素加起来不应超过 100 克，蛋白质+碳水+脂肪折算的热量也不应明显超过 kcal。
        6. 如果你**根本不知道这是什么**（不是食物、或者是你看不懂的词），就输出 {}，
           不要为了填满字段而编一个数字出来——用户会照着你的数字记账。

        输出示例：
        {"name":"麻婆豆腐","category":"豆制品","kcal_per_100g":150,"protein_per_100g":9,"carb_per_100g":5,"fat_per_100g":10.5}
    """.trimIndent()

    /**
     * 解析模型返回。
     *
     * 容错三件事，都是踩过的坑：
     * - 模型爱把答案包在 ```json 围栏里，甚至前面还带一段思考（[AiText.stripThinking] 先削掉）；
     * - 前后可能还有一句客套话，所以**取第一个 `{` 到最后一个 `}`**，而不是整段当 JSON 解；
     * - 数值可能越界或缺失，一律夹到合理范围，**缺 kcal 直接判失败**（那是这条记录的核心）。
     *
     * 返回 null = 模型没给出可用的估计（包括它按第 6 条返回 `{}` 的情况），
     * 调用方给一句「AI 没估出来，你手动填一下」就行，不必区分原因。
     */
    fun parse(raw: String): Value? {
        val cleaned = AiText.stripThinking(raw)
        val start = cleaned.indexOf('{')
        val end = cleaned.lastIndexOf('}')
        if (start < 0 || end <= start) return null

        val o = runCatching { JSONObject(cleaned.substring(start, end + 1)) }.getOrNull() ?: return null

        val name = o.optString("name").trim().takeIf { it.isNotEmpty() } ?: return null

        // kcal 是这条记录的核心，缺失或非正数就当没估出来——不要拿 0 去填，
        // 那会让用户以为「AI 说这个食物没热量」
        val kcal = o.optDouble("kcal_per_100g", Double.NaN)
        if (kcal.isNaN() || kcal <= 0.0) return null

        return Value(
            name = name,
            category = o.optString("category").trim().takeIf { it.isNotEmpty() } ?: FALLBACK_CATEGORY,
            kcalPer100g = kcal.coerceAtMost(MAX_KCAL_PER_100G).toFloat(),
            proteinPer100g = macro(o.optDouble("protein_per_100g", 0.0)),
            carbPer100g = macro(o.optDouble("carb_per_100g", 0.0)),
            fatPer100g = macro(o.optDouble("fat_per_100g", 0.0))
        )
    }

    /**
     * 单项宏量营养素夹到 0..100 克。
     *
     * 每 100 克里**不可能**装着超过 100 克的某一种营养素；模型偶尔会输出 120 这种数，
     * 放着不管会让确认卡里出现一眼假的值，也会把克数换算算歪。
     * 非数（NaN）按 0 处理——缺一项总比整条丢掉好，用户还能自己补。
     */
    private fun macro(v: Double): Float = when {
        v.isNaN() || abs(v) > 1e6 -> 0f
        v <= 0.0 -> 0f
        v >= 100.0 -> 100f
        else -> v.toFloat()
    }
}
