package com.healthdiary.app.util.recommend

import com.healthdiary.app.data.nutrition.NutritionNormalizer
import com.healthdiary.app.util.AiJson
import com.healthdiary.app.util.Format
import org.json.JSONObject

/**
 * AI 增强层的**纯逻辑部分**：prompt 组装、结果解析与校验、缓存键。
 *
 * 设计前提：**AI 是增强不是依赖**。规则引擎（[RecommendEngine]）先算出完整结果并立即展示，
 * AI 在后台对这份结果做「挑选 + 起名 + 写理由」，回来了再替换。
 * 没配 Key、断网、开关关掉、返回乱码——任何一种情况下功能都完整可用，
 * 只是看到的变成规则引擎那一版。
 *
 * 调用与缓存读写放在 `WeightLossPlanViewModel` 里（那边才有 DataStore / DAO / 协程作用域）。
 */
object RecommendAi {

    /**
     * 喂给 AI 的候选清单**最多这么多条**。
     *
     * 全量给（几百上千条）会超 token，而且模型的注意力会被稀释——
     * 候选一多它就开始挑「听起来最健康」的，正好绕过了我们辛苦筛出来的现实条件。
     */
    const val SHORTLIST_LIMIT = 40

    /**
     * 输出要装下 items 数组 + 菜名 + 理由，默认的 300 tokens 会截断。
     * ⚠️ 而 [AiJson.extractObject] 是靠「首个 `{` 到末个 `}`」抠 JSON 的——
     * 被截断就拿不到闭合的 `}`，整盘失败。
     */
    const val MAX_TOKENS = 700

    /** 缓存键前缀，用于按天批量清理 */
    private const val PREFIX = "plan:"

    /**
     * 缓存键。
     *
     * ⚠️ **[round] 不能省**：少了它，「换一组」会命中同一条缓存 → 用户点了没反应 →
     * 再连点五次 → 看起来像卡死。偏好变了 [prefsHash] 自然变，不用主动清缓存。
     */
    fun cacheKey(date: String, prefs: RecommendPrefs, round: Int): String =
        "$PREFIX$date:${prefsHash(prefs)}:$round"

    /** 换一批偏好就该重新问一次 AI，所以键里要带上偏好的指纹 */
    fun prefsHash(p: RecommendPrefs): Int = listOf(
        p.diningMethods.joinToString(","),
        p.dailyFoodBudget,
        p.availableFoods.joinToString(","),
        p.customFoods.joinToString(","),
        p.avoidRules.joinToString(","),
        p.otherRequests,
        p.exerciseTypes.joinToString(","),
        p.customExercises.joinToString(","),
        p.exerciseDuration
    ).joinToString("|").hashCode()

    /** 按天清理旧缓存（数据量极小，不清也无害，只是别无限涨） */
    fun keyPrefix(date: String): String = "$PREFIX$date:"

    /**
     * 组装 prompt。
     *
     * **关键设计：AI 的选择范围就是这份候选清单**。
     * 这不是靠 prompt 里写十遍「不要推荐牛排」来约束的——那是概率约束；
     * 而是靠「清单里根本没有牛排」这个物理约束。清单由硬过滤后的存活集按分数降序截断而来。
     */
    fun buildPrompt(
        prefs: RecommendPrefs,
        ctx: RecommendContext,
        shortlist: List<ScoredFood>,
        recentNames: List<String>
    ): String {
        val dining = prefs.diningMethods.map { DiningMethod.label(it) }.ifEmpty { listOf("不限制") }
        val avoid = prefs.avoidRules.map { AvoidRule.label(it) }.ifEmpty { listOf("无") }
        val cap = FoodBudget.mealCap(prefs.dailyFoodBudget)

        val sb = StringBuilder()
        sb.append("你是减脂餐搭配助手。用户条件（硬约束，不得违反）：\n")
        sb.append("- 就餐方式：").append(dining.joinToString("、")).append('\n')
        sb.append("- 每天餐费：").append(FoodBudget.label(prefs.dailyFoodBudget))
        if (cap != null) sb.append("（单餐约 ").append(cap.toInt()).append(" 元以内）")
        sb.append('\n')
        if (prefs.availableFoods.isNotEmpty()) {
            sb.append("- 容易买到：").append(prefs.availableFoods.joinToString("、")).append('\n')
        }
        sb.append("- 必须避开：").append(avoid.joinToString("、")).append('\n')
        if (prefs.otherRequests.isNotBlank()) {
            sb.append("- 其他要求：").append(prefs.otherRequests.trim().take(120)).append('\n')
        }
        sb.append("- 今日剩余热量：约 ").append(Format.kcal(ctx.remainingKcal)).append(" kcal")
        if (ctx.proteinGapG > 0f) {
            sb.append("；蛋白质缺口：约 ").append(Format.grams(ctx.proteinGapG)).append(" g")
        }
        sb.append('\n')
        if (recentNames.isNotEmpty()) {
            sb.append("- 最近几天已吃：").append(recentNames.take(10).joinToString("、")).append('\n')
        }
        sb.append('\n')
        sb.append("从下面这份候选清单里选 3 项组成一餐（**只能从清单里选，不得新增任何东西**）：\n")

        shortlist.take(SHORTLIST_LIMIT).forEachIndexed { i, s ->
            val c = s.candidate
            sb.append(i + 1).append(". ").append(c.name)
                .append("（").append(c.category)
                .append("，").append(Format.kcal(c.kcalPer100g)).append(" kcal/100g")
                .append("，蛋白 ").append(Format.grams(c.proteinPer100g)).append("g/100g")
                .append("，参考 ").append(c.defaultGrams).append("g")
            c.priceYuan?.let { sb.append("，约 ").append(it.toInt()).append(" 元") }
            sb.append("）\n")
        }

        sb.append('\n')
        sb.append("只输出 JSON：{\"items\":[{\"name\":\"候选清单里的原名\",\"grams\":150,\"why\":\"不超过15字的理由\"}],")
        sb.append("\"mealName\":\"这一餐的名字，不超过10字\",\"reason\":\"不超过30字的总理由\"}，不要 markdown，不要解释。")
        return sb.toString()
    }

    /**
     * 解析并**校验** AI 的返回。
     *
     * 校验不过的条目直接丢掉（而不是修正成猜的值）；全丢或整体不可解析就返回 null，
     * 由调用方回落到规则引擎的结果。**不做「半 AI 半规则」的混合替换**——
     * 那样出来的清单在界面上会显得莫名其妙（一半有 AI 菜名、一半没有）。
     *
     * ⚠️ 第 2 条校验（名字必须在候选清单里）是**防跑出约束的最后一道闸**。
     * prompt 里写「只能从清单里选」是请求，这里是验证。
     */
    fun parse(text: String, shortlist: List<ScoredFood>): List<ScoredFood>? {
        val json = AiJson.extractObject(text) ?: return null
        val byKey = shortlist.associateBy { NutritionNormalizer.normalize(it.candidate.name) }

        val items = try {
            JSONObject(json).optJSONArray("items")
        } catch (_: Exception) {
            null
        } ?: return null
        if (items.length() == 0) return null

        val out = ArrayList<ScoredFood>()
        for (i in 0 until items.length()) {
            val o = items.optJSONObject(i) ?: continue
            val name = o.optString("name").trim()
            if (name.isEmpty()) continue
            // 只认清单里的名字。AI 自己编一个（哪怕更合理）也不算——
            // 那意味着它绕开了我们筛出来的现实条件
            val hit = byKey[NutritionNormalizer.normalize(name)] ?: continue

            // 克数钳制到参考份量的 0.5x–1.5x，防「米饭 500g」这种
            val grams = o.optInt("grams", hit.candidate.defaultGrams)
                .coerceIn(
                    (hit.candidate.defaultGrams * 0.5f).toInt().coerceAtLeast(10),
                    (hit.candidate.defaultGrams * 1.5f).toInt()
                )
            val why = o.optString("why").trim().take(20)
            out += hit.copy(
                grams = grams,
                reasons = (listOfNotNull(why.takeIf { it.isNotEmpty() }) + hit.reasons).take(2)
            )
        }
        if (out.isEmpty() || out.size > 5) return null
        return out
    }

    /**
     * 本地兜底/叠加用的「这一餐叫什么」。
     *
     * 规则引擎出的清单没有统一菜名（它就是三个食材），而用户看到的是一顿饭。
     * 用第一个复合菜的名字，没有就用「主食 + 蛋白」拼一个。
     */
    fun mealNameOf(foods: List<ScoredFood>): String {
        if (foods.isEmpty()) return "今日推荐"
        val composite = foods.firstOrNull {
            it.candidate.category == "食堂外卖" ||
                it.candidate.name.contains("饭") || it.candidate.name.contains("面")
        }
        if (composite != null) return composite.candidate.name
        return foods.joinToString(" + ") { it.candidate.name }
    }
}
