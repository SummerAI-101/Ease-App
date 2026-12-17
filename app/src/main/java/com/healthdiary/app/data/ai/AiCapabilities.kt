package com.healthdiary.app.data.ai

/**
 * 免费额度的**性质**。
 *
 * ⚠️ 这四种不能混为一谈，混了就是在骗用户：
 * - [PERMANENT] 官方明说长期免费（如 GLM-4.6V-Flash）——可以放心当主力
 * - [TRIAL] 送一笔额度，用完就没了（如百炼新用户 7000 万 token / 90 天）
 * - [PROMO] 限时优惠，官方随时改（**拿不到截止日期就写「官方未公布」**）
 * - [NONE] 要花钱
 *
 * 另外：**开源模型 ≠ 免费 API**。权重开源只意味着你能自己部署，
 * 不等于官方托管端点不收费，两者不能互相推导。
 */
enum class FreeQuotaType(val label: String) {
    NONE(""),
    PERMANENT("长期免费"),
    TRIAL("赠送额度"),
    PROMO("限时优惠")
}

/**
 * 模型可用性。
 *
 * ⚠️ [UNKNOWN] 是**默认值**，含义是「没检查过」——**绝不能当成可用**。
 * 只有真的发过一次请求并成功，才允许标 [AVAILABLE]。
 */
enum class AvailabilityStatus(val label: String) {
    UNKNOWN("未检测"),
    AVAILABLE("可用"),
    NO_KEY("尚未配置服务"),
    AUTH_FAILED("认证失败 · 检查 Key"),
    QUOTA_EXHAUSTED("额度不足"),
    RATE_LIMITED("服务暂时不可用"),
    TIMEOUT("请求超时"),
    MODEL_NOT_FOUND("模型不存在"),
    DISCONTINUED("接口已停用"),
    PROVIDER_DOWN("服务商故障"),
    NETWORK("网络异常");

    /** 用户能不能点它。未检测的允许点（不然第一次永远用不了），但界面要说明 */
    val selectable: Boolean get() = this == UNKNOWN || this == AVAILABLE
}

/**
 * 任务类型 —— 智能调度按它挑模型（§六）。
 *
 * 调度的**硬约束**（写在这里是为了让每个调用点都能看到）：
 * - [VISION_RECORD] 只能给 `vision = true` 的模型，**绝不能落到纯文本模型上**
 * - 需要结构化输出的任务只能给 `supportsStructuredOutput = true` 的模型
 * - 用户选了免费档时，**不允许**因为「免费模型失败」就悄悄换到付费模型
 */
enum class AiTaskType {
    /** 自然语言记录：饮食 / 运动 / 行程。优先便宜且稳定的 */
    TEXT_RECORD,

    /** 普通对话（问问小易）。优先高性价比 */
    CHAT,

    /** 图片识别。**必须** visual */
    VISION_RECORD,

    /** 复杂分析：周报 / 月报 / 趋势解读。可以用高性能 */
    ANALYSIS,

    /** 短文本：每日一句、单条点评。越便宜越好 */
    QUICK_TEXT
}

/**
 * 一次调用的用量与费用。
 *
 * 币种是**必填**的：不写币种的金额比没有金额更糟 —— 用户会拿它跟别家比价。
 */
data class AiUsageRecord(
    val at: Long,
    val day: String,              // yyyy-MM-dd，按天聚合用
    val providerId: String,
    val modelId: String,
    val inputTokens: Int,
    val outputTokens: Int,
    val cachedTokens: Int,
    val latencyMs: Long,
    val ok: Boolean,
    /** 估算费用，单位见 [currency]；免费模型为 0 */
    val cost: Double,
    val currency: String
)

/**
 * 一段时间的汇总。
 *
 * ⚠️ [cost] **必须和 [pricedCalls] 一起看**：单价只有少数模型查得到，
 * `pricedCalls < calls` 时那个金额只是**其中一部分调用**的费用，不是全部。
 * 直接把 `cost` 当成区间总花费显示，就是在报一个偏小的假数。
 * [currency] 为空串表示「算不出」或者「混了多种币种」——两种情况都不该显示金额。
 */
data class AiUsageSummary(
    val calls: Int = 0,
    val failed: Int = 0,
    val inputTokens: Int = 0,
    val outputTokens: Int = 0,
    val cost: Double = 0.0,
    val currency: String = "",
    /** 有确切单价、因而被计入 [cost] 的调用数 */
    val pricedCalls: Int = 0
) {
    /** 能不能安全地把 [cost] 当成「这段时间的总花费」显示 */
    val costIsComplete: Boolean get() = calls > 0 && pricedCalls == calls && currency.isNotBlank()
}

/**
 * 这条模型信息**是从哪来的** —— 决定它能不能直接给用户选。
 *
 * ⚠️ 这不是「我有多确定」的主观分级，而是**可复核的事实**：
 * 别人拿着来源能自己去核一遍。
 */
enum class ModelSource(val label: String) {
    /** 官方文档 / 官方定价页上写着 —— 可以直接给用户选 */
    OFFICIAL("官方文档"),

    /** 只在一方聚合目录或社区仓库里见到，官方文档没核到 —— 显示但打「待验证」 */
    THIRD_PARTY("第三方目录 · 待验证"),

    /** 查不到，或官方已公告停用 —— **不进选择列表** */
    UNVERIFIED("未能核实");

    val selectable: Boolean get() = this != UNVERIFIED
}

/**
 * 模型列表顶部的筛选。
 *
 * ⚠️ 前四个是**档位**（一个模型只属于一个），后两个是**能力标签 / 用户状态**
 * （一个模型可以同时有）。需求里明确要求「分类与能力标签分开管理」——
 * 混在一起的话，一个既免费又能看图的模型会在「免费」和「视觉」里各出现一次，
 * 看起来像两个不同的模型。
 */
enum class ModelFilter(val label: String) {
    ALL("全部"),
    FREE("免费"),
    LOW("低价"),
    VALUE("高性价比"),
    HIGH("高性能"),

    /** 能力标签：真的能读图。**不是档位** */
    VISION("视觉"),

    /** 用户状态：收藏。不进主分类条 */
    FAVORITE("已收藏");

    /** 对应的档位；[VISION] / [FAVORITE] / [ALL] 返回 null —— 它们不按档位筛 */
    val tier: ModelTier? get() = when (this) {
        FREE -> ModelTier.FREE
        LOW -> ModelTier.ECONOMY
        VALUE -> ModelTier.ENHANCED
        HIGH -> ModelTier.PRECISION
        else -> null
    }

    companion object {
        /** 需求点名的五个主分类，顺序也是它定的。收藏是可选的第六个，不进这一条 */
        val primary: List<ModelFilter> get() = listOf(ALL, FREE, LOW, VALUE, HIGH, VISION)
    }
}
