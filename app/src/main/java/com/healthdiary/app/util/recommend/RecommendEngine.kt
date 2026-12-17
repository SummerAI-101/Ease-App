package com.healthdiary.app.util.recommend

import com.healthdiary.app.data.entity.FavoriteFoodEntity
import com.healthdiary.app.data.entity.FoodBookEntity
import com.healthdiary.app.data.entity.FoodEntity
import com.healthdiary.app.data.nutrition.NutritionDb
import com.healthdiary.app.data.nutrition.NutritionEntry
import com.healthdiary.app.data.nutrition.NutritionNormalizer

/**
 * 推荐引擎入口：把候选池、打分排序、运动匹配串起来。
 *
 * 这是「AI 推荐」的**主路径**——它全部在本地算，不需要网络、不需要 API Key。
 * AI 只是叠在它上面的润色层（见 `ui/plan/PlanRecommendAi`）：
 * 规则的先出结果并立即展示，AI 回来了再替换。AI 挂了功能也完整。
 *
 * 引擎本身不碰 Room / DataStore / Android：数据由 ViewModel 读好传进来，
 * 这样才能脱离设备单测（见 `verify/` 下的脚本）。
 */
object RecommendEngine {

    /**
     * @param nutritionDb  用来给自定义食物查真实营养；查不到就标成「营养未知」而不是丢掉
     * @param excludeNames 「换一组」累积的黑名单（归一化后的名字）
     * @param seed         随机种子。同 seed + 同输入 = 同输出，方便复现「用户说这次推得不对」
     */
    suspend fun recommend(
        prefs: RecommendPrefs,
        ctx: RecommendContext,
        seedFoods: List<FoodEntity>,
        assetEntries: List<NutritionEntry>,
        foodBook: List<FoodBookEntity>,
        favorites: List<FavoriteFoodEntity>,
        nutritionDb: NutritionDb? = null,
        excludeNames: Set<String> = emptySet(),
        seed: Long = 0L,
        count: Int = 3
    ): RecommendResult {
        val pool = FoodCandidatePool.build(
            prefs = prefs,
            seedFoods = seedFoods,
            assetEntries = assetEntries,
            foodBook = foodBook,
            favorites = favorites,
            portionHabits = ctx.portionHabits,
            priceHistory = ctx.priceHistory,
            nutritionDb = nutritionDb
        )

        val foodResult = FoodRanker.rank(
            pool = pool,
            prefs = prefs,
            ctx = ctx,
            excludeNames = excludeNames,
            count = count,
            seed = seed
        )

        // ⚠️ 这里**不再算运动**：今日运动来自运动计划（`exercise_plan`），
        // 由 [com.healthdiary.app.util.TodayExercisePlan] 统一给，
        // 和首页「今日运动计划」是同一份数据。这个引擎只负责「吃什么」。
        return foodResult
    }

    /** 供「换一组」累积黑名单用：把上一次给出的候选名归一化 */
    fun keysOf(foods: List<ScoredFood>): Set<String> =
        foods.map { NutritionNormalizer.normalize(it.candidate.name) }.toSet()
}
