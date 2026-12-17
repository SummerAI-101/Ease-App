package com.healthdiary.app.data.nutrition.source

import android.util.Log
import com.healthdiary.app.data.nutrition.NutritionDb
import com.healthdiary.app.data.nutrition.NutritionEntry
import com.healthdiary.app.data.nutrition.NutritionNormalizer
import kotlinx.coroutines.CancellationException

private const val TAG = "EaseNutri"

/** Thin priority layer for Boohee, with the existing local and USDA lookup paths as fallback. */
class UnifiedNutritionEngine(
    private val local: NutritionDb,
    private val store: NutritionSourceAccess,
    private val booheeFactory: (String) -> FoodDataClient = { BooheeFoodDataClient(it) },
    private val now: () -> Long = System::currentTimeMillis,
    /** 便于单测注入假客户端（见 [FoodDataClient] 的注释）。默认按真实 USDA 建 */
    private val usdaFactory: (String) -> FoodDataClient = { UsdaFoodDataClient(it) }
) {

    /** 一条结果的来路。**界面必须显示它** —— 用户有权知道这个热量是谁给的 */
    enum class Origin(val label: String) {
        BOOHEE(SOURCE_BOOHEE),
        LOCAL("本地食物库"),
        USDA("USDA 开放数据"),
        CACHE("上次查询缓存"),
        AI("AI 估算"),
        NONE("没有匹配");
    }

    companion object {
        /**
         * 在候选里挑一条。**挑不出来就返回 null** —— 这是本函数最重要的性质。
         *
         * ⚠️ 不挑「热量最高/最低」也不挑「第一条」——USDA 的返回顺序是按相关度，
         * 但同名条目能差出几倍热量（"Milk" 可能是脱脂也可能是炼乳）。
         * 规则是**名字越接近越好**：完全同名 > 前缀命中 > 包含 > 首段词命中。
         * 同档内保持服务端给的相关度顺序（`minByOrNull` 取第一个最小值，稳定）。
         *
         * ## 为什么最后那档「对不上就不给」是必须的
         *
         * USDA 是个**英文**库，而且它的 search 是模糊检索 —— **任何**查询都会返回一堆东西。
         * 原来的实现是无条件 `sortedBy{...}.first()`：分档看着挺细，但 `else` 那档
         * 「完全不相关」也照样被选中。后果是：
         *
         * - 中文菜名「红烧肉」→ 匹配到 "Pork, cured, bacon"（都是猪肉，热量差三倍）
         * - 卡片上显示一个**正常的数字**，用户没有任何线索发现这是别人家的食物
         *
         * 所以这里加一档 `-1` 表示「够不上」，全都不够就返回 null，
         * 由调用方继续往下走（缓存 → AI 估算）。**宁可说「不知道」，也不要给一个错的数。**
         *
         * 最后一档是双向包含：查询「chicken breast」能命中
         * "Chicken, broilers, breast, meat only"（整串既不以 q 开头也不包含 q，
         * 但 q 里含它的首段词 "chicken"）。首段词要求 ≥3 字符，免得 "a"/"of" 这种词乱配。
         *
         * 做成 companion 是为了能单测 —— 实例要 `NutritionSourceStore`（需 Context），
         * 而这条规则**必须**被单测钉住：它错了不会报错，只会静默给出错的热量。
         */
        internal fun pickBest(hits: List<NutritionEntry>, query: String): NutritionEntry? {
            if (hits.isEmpty()) return null
            val q = query.lowercase().trim()
            if (q.isEmpty()) return null
            val scored = hits.map { e ->
                val n = e.name.lowercase()
                val head = n.substringBefore(',').trim()
                e to when {
                    n == q -> 0
                    n.startsWith(q) -> 1
                    n.contains(q) -> 2
                    head.length >= 3 && q.contains(head) -> 3
                    else -> -1
                }
            }
            return scored.filter { it.second >= 0 }.minByOrNull { it.second }?.first
        }
    }

    data class Resolved(
        val entry: NutritionEntry?,
        val origin: Origin,
        /** true = 所有数据源都没命中，调用方应当去走 AI 估算 */
        val needsAi: Boolean
    )

    suspend fun booheeEnabled(): Boolean = store.snapshot()[NutritionSourceId.BOOHEE]?.let {
        it.enabled && it.hasKey && !it.booheeDailyLimitReached(now())
    } == true

    suspend fun searchBoohee(query: String, limit: Int = 20): List<NutritionEntry> {
        val trimmed = query.trim()
        if (trimmed.isEmpty() || trimmed.length > 30 || limit <= 0) return emptyList()
        return withBoohee { booheeFactory(it).search(trimmed, limit) }?.getOrNull().orEmpty()
    }

    suspend fun lookupBoohee(name: String): NutritionEntry? {
        val key = NutritionNormalizer.normalize(name)
        if (key.isEmpty()) return null
        val hits = searchBoohee(name)
        return hits.firstOrNull { NutritionNormalizer.normalize(it.name) == key }
            ?: hits.firstOrNull { NutritionNormalizer.normalize(portionVariant.replace(it.name, "")) == key }
    }

    internal suspend fun booheeDetail(code: String): Result<List<BooheeNutrient>>? =
        withBoohee { BooheeFoodDataClient(it).detail(code) }

    suspend fun testBoohee(): SourceStatus {
        val result = withBoohee(test = true) { booheeFactory(it).search("苹果", 1) } ?: return SourceStatus.NO_KEY
        return (result.exceptionOrNull() as? BooheeApiException)?.status ?: SourceStatus.OK
    }

    private suspend fun <T> withBoohee(test: Boolean = false, request: suspend (String) -> T): Result<T>? {
        val id = NutritionSourceId.BOOHEE
        val state = store.snapshot()[id] ?: return null
        if (!state.hasKey || (!state.enabled && !test)) return null
        val at = now()
        if (state.booheeDailyLimitReached(at)) return Result.failure(BooheeApiException(SourceStatus.DAILY_LIMIT))
        if (!test && state.lastStatus == SourceStatus.RATE_LIMITED && at - state.lastCheckedAt in 0..30_000) return null
        val key = store.plainKey(id).ifBlank { return null }
        if (store.snapshot()[id]?.keyCipher != state.keyCipher) return null
        val result = try {
            Result.success(request(key))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(if (e is BooheeApiException) e else BooheeApiException(SourceStatus.NETWORK))
        }
        val status = (result.exceptionOrNull() as? BooheeApiException)?.status ?: SourceStatus.OK
        store.setBooheeStatus(state.keyCipher, status, now())
        val current = store.snapshot()[id] ?: return null
        if (current.keyCipher != state.keyCipher || (!current.enabled && !test)) return null
        return result
    }

    /**
     * 查一条。
     *
     * @param name 食物名（中文、英文都行，各源自己决定能不能匹配上）
     * @param allowNetwork 断网时传 false —— 直接跳过外部源，不浪费一次超时等待
     */
    suspend fun resolve(name: String, allowNetwork: Boolean = true, tryBoohee: Boolean = true): Resolved {
        val q = name.trim()
        if (q.isEmpty()) return Resolved(null, Origin.NONE, needsAi = false)

        if (allowNetwork && tryBoohee) lookupBoohee(q)?.let { return Resolved(it, Origin.BOOHEE, needsAi = false) }

        local.lookup(q)?.let { return Resolved(it, Origin.LOCAL, needsAi = false) }

        val snapshot = store.snapshot()

        // ② 外部源。逐个按启用状态问；**第一个命中的就采用**
        //
        // ⚠️ 整段包在 runCatching 里**不是为了掩盖错误**，是因为这里是「锦上添花」的一步：
        // 本地库没命中时才会走到这，而外部源挂了不该让整次识别失败 ——
        // 识别结果（菜名、克数）是 AI 给的、已经拿到了，这里只是想把热量算得更准。
        // 不包的话，一次网络抖动会把一张已经识别成功的照片整个变成错误页。
        if (allowNetwork) {
            runCatching {
                val usdaState = snapshot[NutritionSourceId.USDA]
                if (usdaState?.enabled == true) {
                    val key = store.plainKey(NutritionSourceId.USDA)
                    // 用 DEMO_KEY 也允许（用户可能只是先试试），但只有配了自己的 Key 才算「已配置」
                    val client = usdaFactory(key)
                    pickBest(client.search(q), q)?.let { best ->
                        store.putCache(cacheKey(q), best.toCached())
                        store.setStatus(NutritionSourceId.USDA, SourceStatus.OK, System.currentTimeMillis())
                        return Resolved(best, Origin.USDA, needsAi = false)
                    }
                    // ⚠️ 查不到**不算失败**，不改状态 ——
                    // 把「这条没有」记成「服务挂了」会让状态那一栏一直是红的，用户以为配置坏了
                }
            }.onFailure {
                if (it is CancellationException) throw it
                Log.w(TAG, "外部源查询失败，退回下一级: " + it::class.java.simpleName)
            }
        }

        // ③ 缓存。断网时的唯一依靠；也顺手接住「上次查到、这次没查」的抖动
        store.cachedLookup(cacheKey(q))?.let { c ->
            return Resolved(c.toEntry(), Origin.CACHE, needsAi = false)
        }

        // ④ 都没有 → 交给调用方走 AI
        return Resolved(null, Origin.NONE, needsAi = true)
    }

    private fun cacheKey(name: String) = name.lowercase().trim()

    private fun NutritionEntry.toCached() = NutritionSourceStore.CachedEntry(
        name = name, kcal = kcalPer100g, protein = proteinPer100g,
        carb = carbPer100g, fat = fatPer100g,
        category = category, source = source, at = System.currentTimeMillis()
    )

    private fun NutritionSourceStore.CachedEntry.toEntry() = NutritionEntry(
        name = name, aliases = emptyList(), category = category,
        kcalPer100g = kcal, proteinPer100g = protein, carbPer100g = carb, fatPer100g = fat,
        source = source
    )

    /** 从缓存条目还原出来的结果，来源要标成「缓存」而不是原来源 —— 用户看的是「这是哪来的」 */
    fun originLabelOf(r: Resolved): String =
        if (r.origin == Origin.CACHE) "${Origin.CACHE.label} · ${r.entry?.source.orEmpty()}"
        else r.origin.label
}

private val portionVariant = Regex("[（(](?:(?:大|中|小)(?:等大小|号|个|份)?|均值|平均值)[）)]$")
