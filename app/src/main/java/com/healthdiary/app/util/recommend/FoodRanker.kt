package com.healthdiary.app.util.recommend

import com.healthdiary.app.data.nutrition.NutritionNormalizer
import kotlin.random.Random

/**
 * 筛选 + 排序 + 抽取。
 *
 * **打分是两层，不是一条加权总分**——需求里「现实可执行性优先」是压倒性的：
 * 一张 400 元的牛排，营养和蛋白可能都是满分，加权求和之后照样能排进前列。
 * 所以「能不能执行」用**出局**表达（[passes] 的 H1–H7），
 * 「营养 / 价格 / 重复 / 偏好」才用分数表达（[scoreOf]）。
 */
object FoodRanker {

    /** 「最近几天吃过」的默认去重窗口（天）。主食/蔬菜/水果/豆制品另有更短的窗口 */
    private const val RECENT_AVOID_DAYS = 3

    /**
     * 这几类天天吃也不奇怪，用 1 天窗口。
     * **不能对全部分类都取 3 天**——一周内完全不重复在真实饮食里做不到（米饭天天吃），
     * 窗口太大会把主食全灭，推荐出来的清单就不像人吃的一餐了。
     */
    private val SHORT_WINDOW_CATEGORIES = setOf("主食", "蔬菜", "水果", "豆制品")

    /** 「容易获得的食物」标签 → 实际食物名的关键词。光靠字符串包含匹配是不够的：
     *  「鸡肉」这个标签匹配不到「鸡胸肉」（中文的修饰语在前），必须给一张展开表 */
    private val TAG_KEYS: Map<String, List<String>> = mapOf(
        "米饭" to listOf("米饭", "白饭", "糙米", "盖饭", "炒饭", "饭"),
        "面条" to listOf("面条", "面", "米线", "粉", "拉面", "刀削"),
        "鸡蛋" to listOf("鸡蛋", "蛋"),
        "鸡肉" to listOf("鸡"),
        "猪肉" to listOf("猪", "排骨", "里脊", "五花", "培根", "火腿"),
        "牛肉" to listOf("牛"),
        "鱼" to listOf("鱼", "鲈", "鲫", "鳕", "鲅", "巴沙"),
        "豆腐" to listOf("豆腐", "豆干", "豆浆", "腐竹", "豆皮", "豆"),
        "青菜" to listOf("青菜", "白菜", "菠菜", "生菜", "西兰花", "油菜", "芹菜", "空心菜", "韭菜", "菜"),
        "西红柿" to listOf("西红柿", "番茄"),
        "土豆" to listOf("土豆", "马铃薯"),
        "玉米" to listOf("玉米"),
        "菌菇" to listOf("菇", "菌", "木耳", "银耳"),
        "水果" to listOf("苹果", "香蕉", "橘", "橙", "梨", "桃", "西瓜", "葡萄", "柚", "莓", "果")
    )

    /** 候选择在哪个「格子」里。用于抽取时保证结构（不能抽出「米饭+面条+馒头」） */
    private enum class Slot { COMPOSITE, STAPLE, PROTEIN, VEG }

    /** 不需要自己动手就能拿到的途径。见 [canBuyReady] */
    private val READY_MADE_CHANNELS = setOf(
        DiningMethod.CANTEEN, DiningMethod.TAKEOUT, DiningMethod.OUTSIDE
    )

    /**
     * 这个候选**能不能直接买到**（而不必自己做）。
     *
     * ⚠️ 这条决定了「需要复杂烹饪 / 需要特殊厨具」这两条避让规则要不要生效，
     * 而**不是**看候选自己有没有 COOK 标签。原因：
     * 「避开复杂烹饪」的意图是「别给我推荐**要我**费半天劲做的东西」——
     * 而一份黄焖鸡米饭、一份红烧肉是**在食堂/外卖买来的**，用户一点力气都不用花。
     * 按标签一刀切的话，名字里带「焖/烧/炒」的食堂菜会被全部滤掉——
     * 需求文档自己给的正例「食堂常见套餐」正好就是这类，会被误杀干净。
     *
     * 反过来，只勾了「自己做」的用户会被正确滤掉：他的取餐途径里没有现成的，
     * 一份红烧肉对他来说确实意味着要动手。
     */
    private fun canBuyReady(c: FoodCandidate, dining: Set<String>): Boolean = when {
        // 一个途径都没选 = 不限制，按「买得到」处理
        dining.isEmpty() -> c.channels.any { it in READY_MADE_CHANNELS }
        else -> c.channels.any { it in dining && it in READY_MADE_CHANNELS }
    }

    /**
     * 一次完整的推荐。
     *
     * @param excludeNames 归一化后的名字黑名单（「换一组」把上一轮的结果累积进来）
     * @param seed         抽取用的随机种子。同 seed + 同输入 = 同输出，便于复现问题
     * @return **永远不返回空的食物列表**（除非候选池本身是空的）——
     *         条件太紧时会按 [RelaxReason] 的顺序逐级放宽，并**如实上报放宽了什么**
     */
    fun rank(
        pool: List<FoodCandidate>,
        prefs: RecommendPrefs,
        ctx: RecommendContext,
        excludeNames: Set<String> = emptySet(),
        count: Int = 3,
        seed: Long = 0L
    ): RecommendResult {
        if (pool.isEmpty()) return RecommendResult(emptyList())

        val k = Constraints.of(prefs)
        val rnd = Random(seed)

        // ---- 逐级放宽直到凑够一餐 ----
        var relaxed = emptySet<RelaxReason>()
        var survivors = filterPool(pool, k, ctx, excludeNames, relaxed)
        var recycled = false

        if (survivors.size < count) {
            // 「换一组」点太多次会把候选耗尽。**这时清空黑名单重抽，而不是放宽条件**——
            // 语义边界是「不能突破条件」，不是「必须永远有新东西」
            if (excludeNames.isNotEmpty()) {
                survivors = filterPool(pool, k, ctx, emptySet(), relaxed)
                recycled = true
            }
            // 仍然不够：按 PRICE → AVAILABILITY → COMPLEXITY → DINING 的顺序放宽。
            // 顺序不能乱：预算是软的，就餐方式是最硬的（只勾食堂的人不该收到要他下厨的食材）
            for (reason in RELAX_LADDER) {
                if (survivors.size >= count) break
                relaxed = relaxed + reason
                survivors = filterPool(pool, k, ctx, if (recycled) emptySet() else excludeNames, relaxed)
            }
        }

        val scored = survivors
            .map { it to scoreOf(it, prefs, ctx) }
            .sortedByDescending { it.second.first }

        val picked = pickBalanced(scored, count, rnd)
        return RecommendResult(
            foods = picked,
            relaxed = relaxed.toList(),
            poolSize = survivors.size,
            recycled = recycled
        )
    }

    /** 放宽的顺序：预算 → 可获得性/长期性 → 烹饪难度 → 就餐方式 */
    private val RELAX_LADDER = listOf(
        RelaxReason.PRICE,
        RelaxReason.AVAILABILITY,
        RelaxReason.COMPLEXITY,
        RelaxReason.DINING
    )

    private fun filterPool(
        pool: List<FoodCandidate>,
        k: Constraints,
        ctx: RecommendContext,
        exclude: Set<String>,
        relaxed: Set<RelaxReason>
    ): List<FoodCandidate> = pool.filter { passes(it, k, ctx, exclude, relaxed) }

    // -----------------------------------------------------------------------
    // 硬过滤
    // -----------------------------------------------------------------------

    private class Constraints(
        val dining: Set<String>,
        val mealCap: Float?,
        val avoid: Set<String>,
        val dislikes: List<String>,
        /** 「其他要求」里写了不做饭 → 只能选能买到成品/外食的候选 */
        val noCooking: Boolean,
        /** 「不要连续两天吃一样」→ 去重窗口拉长 */
        val noRepeat: Boolean
    ) {
        companion object {
            fun of(p: RecommendPrefs) = Constraints(
                dining = p.diningMethods.toSet(),
                mealCap = FoodBudget.mealCap(p.dailyFoodBudget),
                avoid = p.avoidRules.toSet(),
                dislikes = FoodRules.parseDislikes(p.otherRequests),
                noCooking = FoodRules.wantsNoCooking(p.otherRequests),
                noRepeat = FoodRules.wantsNoRepeat(p.otherRequests)
            )
        }
    }

    /**
     * H1–H7。
     *
     * 「不喜欢的食物」与「不做饭」**故意不参与放宽**——那是用户原话写下的约束，
     * 放宽它们等于假装没听见。
     */
    private fun passes(
        c: FoodCandidate,
        k: Constraints,
        ctx: RecommendContext,
        exclude: Set<String>,
        relaxed: Set<RelaxReason>
    ): Boolean {
        val key = NutritionNormalizer.normalize(c.name)
        if (key in exclude) return false

        // H1 就餐方式：候选的可获取途径与用户选的必须有交集。
        // 空 = 不限制（用户没勾任何一项的合理语义就是「都行」）
        if (k.dining.isNotEmpty() && c.channels.none { it in k.dining }) {
            if (RelaxReason.DINING !in relaxed) return false
        }

        // 用户明说了不做饭 / 没厨房：只能要有外食途径的候选
        if (k.noCooking && c.channels.all { it == DiningMethod.SELF }) return false

        // H7 明确不喜欢
        if (k.dislikes.any { key.contains(NutritionNormalizer.normalize(it)) }) return false

        // 太贵（与预算同属价格类，一起放宽）
        if (AvoidRule.PRICEY in k.avoid && FoodTag.PREMIUM in c.tags &&
            RelaxReason.PRICE !in relaxed
        ) return false

        // H2 难买到 + H6 不便长期购买。
        // NOT_LONGTERM 只看 PERISHABLE（= 高价值生鲜 / 现做轻食沙拉），**不看 BRAND**：
        // 连锁品牌恰恰是最好长期买的，把「不方便长期购买」套到肯德基/沙县上正好搞反了
        if (RelaxReason.AVAILABILITY !in relaxed) {
            if (AvoidRule.HARD_TO_BUY in k.avoid &&
                (FoodTag.SPECIALTY in c.tags || FoodTag.IMPORTED in c.tags)
            ) return false
            if (AvoidRule.NOT_LONGTERM in k.avoid && FoodTag.PERISHABLE in c.tags) return false
        }

        // H3 复杂烹饪 + H4 特殊厨具。
        // ⚠️ 只在「这个候选确实得自己动手」时才生效——买得到的食堂菜/外卖不算，
        // 理由见 [canBuyReady]
        if (RelaxReason.COMPLEXITY !in relaxed && !canBuyReady(c, k.dining)) {
            if (AvoidRule.COMPLEX in k.avoid &&
                (FoodTag.COOK in c.tags || FoodTag.OVEN in c.tags || FoodTag.MULTI_STEP in c.tags)
            ) return false
            if (AvoidRule.TOOLS in k.avoid &&
                (FoodTag.OVEN in c.tags || FoodTag.AIR_FRYER in c.tags ||
                    FoodTag.STEAMER in c.tags || FoodTag.BLENDER in c.tags)
            ) return false
        }

        // H5 价格。估不出价（null）的**不参与本过滤**——否则用户自建的食物会全被灭掉，
        // 而那正是他最想要的。它们只在软打分里扣一点分
        if (RelaxReason.PRICE !in relaxed) {
            val cap = k.mealCap
            val price = c.priceYuan
            if (cap != null && price != null && price > cap) return false
        }
        return true
    }

    // -----------------------------------------------------------------------
    // 软打分
    // -----------------------------------------------------------------------

    /**
     * 基础分 100，各项加权后扣罚。
     *
     * 各项的权重（40/25/20/10/5）对应需求里 2–5 优先级的相对重要性；
     * 里面的阈值常量（80/400 kcal、20g 蛋白…）是**经验值，不是营养学结论**。
     */
    private fun scoreOf(
        c: FoodCandidate,
        prefs: RecommendPrefs,
        ctx: RecommendContext
    ): Pair<Float, List<String>> {
        val reasons = mutableListOf<String>()

        val nutrition = nutritionFit(c)
        val fresh = freshness(c, ctx, prefs)
        val preference = preferenceFit(c, prefs)
        val gap = gapFit(c, ctx, reasons)
        val headroom = priceHeadroom(c, prefs)

        var score = 100f + 40f * nutrition + 25f * fresh + 20f * preference + 10f * gap + 5f * headroom

        if (FoodTag.NUTRITION_UNKNOWN in c.tags) score -= 8f
        if (c.priceSource == PriceSource.UNKNOWN) score -= 3f
        if (FoodTag.HIGH_FAT_SUGAR in c.tags) score -= 15f

        // ---- 给用户看的理由 ----
        val where = when {
            DiningMethod.CANTEEN in c.channels && c.category == "食堂外卖" -> "食堂常见"
            c.source == FoodSourceKind.CUSTOM -> "你添加的"
            c.source == FoodSourceKind.FAVORITE -> "你的常吃"
            DiningMethod.SELF in c.channels && c.channels.size == 1 -> "自己做"
            DiningMethod.TAKEOUT in c.channels -> "外卖点得到"
            else -> null
        }
        if (where != null) reasons += where
        c.priceYuan?.let { reasons += "约 ${it.toInt()} 元" }
        if (c.source == FoodSourceKind.CUSTOM) reasons += "来自你的自定义食物"
        if (fresh >= 1f && ctx.recentFoodNames.isNotEmpty()) reasons += "最近没吃过"

        return score to reasons
    }

    /**
     * 营养契合度：热量越低越好（≤80 kcal/100g 满分，≥400 零分）+ 蛋白越高越好
     * （≥20g/100g 满分），高脂再扣一点。
     *
     * 0.55 / 0.45 的权重与 80 / 400 / 20 这几个数是**经验常量**，
     * 拿减脂餐的常识定的，不是营养学结论。
     */
    private fun nutritionFit(c: FoodCandidate): Float {
        val kcalScore = 1f - ((c.kcalPer100g - 80f) / 320f).coerceIn(0f, 1f)
        val proteinScore = (c.proteinPer100g / 20f).coerceIn(0f, 1f)
        val fatPenalty = ((c.fatPer100g - 15f) / 25f).coerceIn(0f, 1f) * 0.3f
        return (0.55f * kcalScore + 0.45f * proteinScore - fatPenalty).coerceIn(0f, 1f)
    }

    /**
     * 优先级 4：最近吃过就往后排。
     *
     * **「当天已安排」在这里是反过来用的**（已经排过的不再推）；
     * 它的正面用法在 [gapFit]——同一个输入正反两用，只拿去重会丢掉一半价值。
     */
    private fun freshness(c: FoodCandidate, ctx: RecommendContext, prefs: RecommendPrefs): Float {
        val key = NutritionNormalizer.normalize(c.name)
        if (key in ctx.todayPlannedNames) return 0f
        val daysAgo = ctx.recentFoodNames[key] ?: return 1f
        if (daysAgo <= 0) return 0f
        var window = if (c.category in SHORT_WINDOW_CATEGORIES) 1 else RECENT_AVOID_DAYS
        if (FoodRules.wantsNoRepeat(prefs.otherRequests)) window += 1
        return when {
            daysAgo >= window -> 1f
            daysAgo == window - 1 -> 0.4f
            else -> 0f
        }
    }

    /**
     * 优先级 5：偏好契合。
     *
     * ⚠️ 都不在时给 **0.3 而不是 0**：`availableFoods` 为空 = 不限制，
     * 此时所有候选应当同分、排序自然退化到只看营养。写成 0 的话全部候选一起归零，
     * 排序会莫名其妙地由「有没有价格」之类的东西决定。
     */
    private fun preferenceFit(c: FoodCandidate, prefs: RecommendPrefs): Float {
        val key = NutritionNormalizer.normalize(c.name)
        if (prefs.customFoods.any { NutritionNormalizer.normalize(it) == key }) return 1f
        if (prefs.availableFoods.any { matchesTag(c.name, it) }) return 0.9f
        if (c.source == FoodSourceKind.FAVORITE) return 0.8f
        if (c.source == FoodSourceKind.FOOD_BOOK) return 0.7f
        return 0.3f
    }

    /** 「容易获得的食物」标签与候选名的匹配。见 [TAG_KEYS] 里关于中文语序的注释 */
    private fun matchesTag(name: String, tag: String): Boolean {
        if (tag.isBlank()) return false
        if (name.contains(tag) || tag.contains(name)) return true
        return TAG_KEYS[tag]?.any { name.contains(it) } ?: false
    }

    /**
     * 补今天缺的：这一份吃得下（≤ 剩余热量）+0.5；蛋白还缺且这份蛋白高 +0.5。
     *
     * 这是「当前每日剩余热量」「当前营养摄入」「当天已安排」三项输入的**正面**用法。
     */
    private fun gapFit(c: FoodCandidate, ctx: RecommendContext, reasons: MutableList<String>): Float {
        var s = 0f
        if (ctx.remainingKcal > 0f && c.kcalPerServing <= ctx.remainingKcal) s += 0.5f
        if (ctx.proteinGapG > ctx.proteinTargetG * 0.2f && c.proteinPer100g >= 12f) {
            s += 0.5f
            reasons += "补蛋白"
        }
        return s
    }

    /** 便宜的更靠前。优先级 3 的主体已经在 [passes] 的 H5 里表达过了，这里只是微调 */
    private fun priceHeadroom(c: FoodCandidate, prefs: RecommendPrefs): Float {
        val cap = FoodBudget.mealCap(prefs.dailyFoodBudget) ?: return 0.5f
        val price = c.priceYuan ?: return 0.5f
        if (cap <= 0f) return 0.5f
        return (1f - price / cap).coerceIn(0f, 1f)
    }

    // -----------------------------------------------------------------------
    // 抽取
    // -----------------------------------------------------------------------

    /**
     * 按「第一项加权随机 + 其余补齐结构」抽 [count] 项。
     *
     * 结构约束是必要的：纯按分数取前 3，很可能抽出「米饭 + 面条 + 馒头」。
     * 第一项用加权随机（权重 = 分数）而不是直接取最高分，是为了让「换一组」有东西可换。
     */
    private fun pickBalanced(
        scored: List<Pair<FoodCandidate, Pair<Float, List<String>>>>,
        count: Int,
        rnd: Random
    ): List<ScoredFood> {
        if (scored.isEmpty()) return emptyList()

        val remaining = scored.map { (c, sr) ->
            ScoredFood(candidate = c, grams = c.defaultGrams, score = sr.first, reasons = sr.second)
        }.toMutableList()
        val out = mutableListOf<ScoredFood>()

        fun take(s: ScoredFood) {
            remaining.remove(s)
            out += s
        }

        // 第一项：加权随机
        val first = weightedPick(remaining, rnd) ?: return emptyList()
        take(first)

        // 后续补齐：按第一项落在哪个格子，决定还缺什么。
        // 比起「纯按分数取前 3」，这样不会抽出「米饭 + 面条 + 馒头」。
        val needed = when (slotOf(first.candidate)) {
            Slot.COMPOSITE -> listOf(Slot.VEG, Slot.VEG, Slot.PROTEIN)   // 复合菜已含主食+蛋白
            Slot.STAPLE -> listOf(Slot.PROTEIN, Slot.VEG, Slot.PROTEIN)
            Slot.PROTEIN -> listOf(Slot.STAPLE, Slot.VEG, Slot.VEG)
            Slot.VEG -> listOf(Slot.PROTEIN, Slot.STAPLE, Slot.PROTEIN)
            null -> listOf(Slot.PROTEIN, Slot.STAPLE, Slot.VEG)
        }

        for (want in needed) {
            if (out.size >= count) break
            // 同格子里取分最高的；格子空了就跳过，由后面的通用补位兜住
            val next = remaining.filter { slotOf(it.candidate) == want }
                .maxByOrNull { it.score }
                ?: continue
            take(next)
        }

        // 还差就用剩下的最高分补满（格子分得太细时会走到这里）
        while (out.size < count && remaining.isNotEmpty()) {
            val next = remaining.maxByOrNull { it.score } ?: break
            take(next)
        }
        return out
    }

    private fun weightedPick(items: List<ScoredFood>, rnd: Random): ScoredFood? {
        if (items.isEmpty()) return null
        // 分数是 100 起步的，直接当权重会让分数差异被压平（100 vs 200 = 2 倍，不是 100 倍）。
        // 取「超出基线部分」当权重，让差距真实反映出来
        val weights = items.map { (it.score - 80f).coerceAtLeast(1f) }
        val total = weights.sum()
        var r = rnd.nextFloat() * total
        items.forEachIndexed { i, s ->
            r -= weights[i]
            if (r <= 0f) return s
        }
        return items.last()
    }

    private fun slotOf(c: FoodCandidate): Slot? = when {
        c.category == "食堂外卖" -> Slot.COMPOSITE
        // 「番茄牛腩盖饭」这种名字里带饭/面/套餐的，本身已经是一餐了
        c.name.contains("盖饭") || c.name.contains("套餐") || c.name.contains("拌面") ||
            c.name.contains("炒饭") || c.name.contains("汉堡") -> Slot.COMPOSITE
        c.category == "主食" -> Slot.STAPLE
        c.category == "肉蛋奶" || c.category == "豆制品" || c.proteinPer100g >= 12f -> Slot.PROTEIN
        c.category == "蔬菜" || c.category == "水果" -> Slot.VEG
        else -> null
    }
}
