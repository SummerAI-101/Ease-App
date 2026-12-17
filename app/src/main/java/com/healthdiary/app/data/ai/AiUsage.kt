package com.healthdiary.app.data.ai

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * AI 调用的用量与费用记录器（§八）。
 *
 * ## 为什么做成 object 而不是走 AppContainer 注入
 *
 * `OpenAiClient` 在 **12 个调用点**各自 `new` 出来（`OpenAiClient(cfg.apiKey, cfg.baseUrl, cfg.model)`）。
 * 要把记录器传进去就得改这 12 处 —— 而这一批的硬要求是**不许碰到已经跑通的 AI 记录功能**。
 * 所以先用进程内单例：调用点一行不用改，记录自动发生。
 * ⚠️ 代价是**目前只在内存里**，进程重启即清空。落盘（按天/按月汇总要跨重启）
 * 放在第 3 批和成本统计界面一起做 —— 那时会把它接进 `SettingsStore` 的 DataStore。
 *
 * ## 记的是「估算费用」
 *
 * 单价只对**查过官方文档**的少数模型有值（见 `AiProviders.CapOf`）。
 * 其余模型单价是 0，于是费用的计算结果**不是 0 元，而是「不知道」** ——
 * [AiUsageSummary.cost] 因此要和 [AiUsageSummary.pricedCalls] 一起看：
 * 只有 pricedCalls == calls 时，那个金额才是这个区间的全部。
 */
object AiUsage {

    /** 内存里保留的最近条数。够看「今天/这个月」，再多就该落盘了 */
    private const val MAX_KEPT = 500

    private val _records = MutableStateFlow<List<AiUsageRecord>>(emptyList())
    val records: StateFlow<List<AiUsageRecord>> = _records.asStateFlow()

    /** baseUrl → providerId。`OpenAiClient` 只拿得到 baseUrl，靠它反查是哪一家 */
    private val providerByBaseUrl: Map<String, String> by lazy {
        AiProviders.list.filter { it.baseUrl.isNotBlank() }.associate { it.baseUrl to it.id }
    }

    /**
     * 记一次调用。[providerId] 传空时会按 [baseUrl] 反查；查不到就记 "unknown"。
     *
     * ⚠️ 这里**绝不记 API Key、绝不记请求/响应正文** ——
     * 用量统计不需要它们，而正文里是用户的饮食记录和照片。
     */
    fun record(
        at: Long,
        day: String,
        baseUrl: String,
        modelId: String,
        inputTokens: Int,
        outputTokens: Int,
        cachedTokens: Int,
        latencyMs: Long,
        ok: Boolean,
        providerId: String = ""
    ) {
        val pid = providerId.ifBlank { providerByBaseUrl[baseUrl] ?: "unknown" }
        val cost = estimateCost(pid, modelId, inputTokens, outputTokens)
        val rec = AiUsageRecord(
            at = at, day = day, providerId = pid, modelId = modelId,
            inputTokens = inputTokens, outputTokens = outputTokens, cachedTokens = cachedTokens,
            latencyMs = latencyMs, ok = ok,
            cost = cost.first, currency = cost.second
        )
        _records.value = (_records.value + rec).takeLast(MAX_KEPT)
    }

    /**
     * 估算费用 → (金额, 币种)。
     *
     * ⚠️ 单价缺失时返回 **(0.0, "未知")** —— 币种写「未知」而不是默认成人民币，
     * 是为了让界面**没法**把一个「不知道」显示成「¥0.00」。
     */
    private fun estimateCost(providerId: String, modelId: String, inTok: Int, outTok: Int): Pair<Double, String> {
        val m = AiProviders.modelOptions(providerId).firstOrNull { it.id == modelId } ?: return 0.0 to "未知"
        // 两个单价都查不到 = 算不了。只有一边有值也照样算不了（半价算出来的数是错的）
        if (m.inputPrice <= 0.0 && m.outputPrice <= 0.0) return 0.0 to "未知"
        val cost = (inTok / 1_000_000.0) * m.inputPrice + (outTok / 1_000_000.0) * m.outputPrice
        return cost to m.priceCurrency
    }

    /** 某一天（yyyy-MM-dd）的汇总 */
    fun summaryForDay(day: String): AiUsageSummary = summarize(_records.value.filter { it.day == day })

    /** 某个月（yyyy-MM）的汇总 */
    fun summaryForMonth(month: String): AiUsageSummary =
        summarize(_records.value.filter { it.day.startsWith(month) })

    private fun summarize(list: List<AiUsageRecord>): AiUsageSummary {
        if (list.isEmpty()) return AiUsageSummary()
        // 币种混用时**不加总**：人民币和美元相加是个没有意义的数
        val currencies = list.map { it.currency }.filter { it != "未知" }.distinct()
        val known = list.filter { it.currency != "未知" }
        val priced = if (currencies.size == 1) known else emptyList()
        return AiUsageSummary(
            calls = list.size,
            failed = list.count { !it.ok },
            inputTokens = list.sumOf { it.inputTokens },
            outputTokens = list.sumOf { it.outputTokens },
            cost = priced.sumOf { it.cost },
            currency = currencies.singleOrNull() ?: "",
            pricedCalls = priced.size
        )
    }

    /** 仅测试 / 诊断用 */
    fun clear() { _records.value = emptyList() }

    /** epoch millis → `yyyy-MM-dd`（本地时区）。按天聚合、按月聚合都靠它 */
    fun dayOf(epochMillis: Long): String =
        java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale.US)
            .format(java.util.Date(epochMillis))
}
